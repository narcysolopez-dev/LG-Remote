package com.LGRemote.plus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.os.SystemClock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Cambia de perfil y permite buscar el código correcto de un botón probando valores. */
@Composable
fun SettingsDialog(
    store: CodeStore,
    profile: IrProfile,
    onProfileChange: (IrProfile) -> Unit,
    onScan: suspend (Int) -> Boolean,
    onTest: (RemoteKey, Int) -> Unit,
    status: String,
    onDismiss: () -> Unit,
) {
    var key by remember { mutableStateOf(RemoteKey.POWER) }
    // Cambia al guardar, para que el selector y el buscador muestren el mismo valor.
    var revision by remember { mutableIntStateOf(0) }
    var scannerOpen by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var command by remember(key, profile, revision) {
        mutableIntStateOf(store.command(profile, key) ?: 0)
    }
    var note by remember(key, profile) { mutableStateOf("") }

    fun step(delta: Int) {
        command = (command + delta) and 0xFF
        note = ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } },
        title = { Text("Ajustes") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Si el equipo no responde a ningún botón, cambia de perfil.")
                IrProfile.entries.forEach {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = it == profile, onClick = { onProfileChange(it) })
                        Text(it.label)
                    }
                }

                OutlinedButton(onClick = { scannerOpen = true }, Modifier.fillMaxWidth()) {
                    Text("Escáner de código AUTO DJ")
                }
                if (scannerOpen) {
                    AutoDjScanner(store, profile, onScan, onSaved = {
                        revision++
                        note = "AUTO DJ guardado: 0x%02X".format(it)
                    }, onClose = { scannerOpen = false })
                }
                Text(status, fontSize = 12.sp)

                Text("Buscar el código de un botón")
                OutlinedButton(onClick = { menuOpen = true }, Modifier.fillMaxWidth()) {
                    Text(key.label)
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    RemoteKey.entries.forEach {
                        DropdownMenuItem(
                            text = { Text(it.label) },
                            onClick = {
                                key = it
                                menuOpen = false
                            },
                        )
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { step(-16) }) { Text("−16") }
                    TextButton(onClick = { step(-1) }) { Text("−1") }
                    Text("0x%02X".format(command), fontSize = 20.sp)
                    TextButton(onClick = { step(1) }) { Text("+1") }
                    TextButton(onClick = { step(16) }) { Text("+16") }
                }
                Button(onClick = { onTest(key, command) }, Modifier.fillMaxWidth()) {
                    Text("Probar")
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = {
                        store.save(profile, key, command)
                        revision++
                        note = "Guardado"
                    }) { Text("Guardar") }
                    TextButton(onClick = {
                        store.reset(profile, key)
                        revision++
                        note = "Restaurado"
                    }) { Text("Restaurar") }
                }
                Text(note.ifEmpty { status }, fontSize = 12.sp)
            }
        },
    )
}

@Composable
private fun AutoDjScanner(
    store: CodeStore,
    profile: IrProfile,
    send: suspend (Int) -> Boolean,
    onSaved: (Int) -> Unit,
    onClose: () -> Unit,
) {
    val codes = remember(profile) {
        val assigned = RemoteKey.entries.filter { it != RemoteKey.AUTO_DJ }
            .mapNotNull { store.command(profile, it) }.toSet()
        (0..255).filterNot { it in assigned }
    }
    val scope = rememberCoroutineScope()
    var index by remember { mutableIntStateOf(0) }
    var job by remember { mutableStateOf<Job?>(null) }
    var running by remember { mutableStateOf(false) }
    var tested by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Apunta al equipo y pausa cuando aparezca AUTO DJ.") }

    fun pause() {
        job?.cancel()
        job = null
        running = false
    }

    fun close() {
        pause()
        onClose()
    }

    fun move(delta: Int) {
        pause()
        index = (index + delta + codes.size) % codes.size
        tested = false
        message = "Código seleccionado"
    }

    AlertDialog(
        onDismissRequest = { close() },
        confirmButton = { TextButton(onClick = { close() }) { Text("Cerrar") } },
        title = { Text("Escáner de código AUTO DJ") },
        text = {
            val focused = LocalWindowInfo.current.isWindowFocused
            val feedback = LocalHapticFeedback.current
            LaunchedEffect(focused) { if (!focused) pause() }

            fun start(auto: Boolean) {
                if (!focused || job != null) return
                running = auto
                job = scope.launch(start = kotlinx.coroutines.CoroutineStart.LAZY) {
                    // Al reanudar continúa con el siguiente comando.
                    var advance = auto && tested
                    repeat(if (auto) codes.size else 1) {
                        if (advance) index = (index + 1) % codes.size
                        val started = SystemClock.elapsedRealtime()
                        tested = false
                        message = "Enviando…"
                        feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        if (!send(codes[index])) {
                            message = "No se pudo emitir la señal IR."
                            running = false
                            job = null
                            return@launch
                        }
                        tested = true
                        message = "Enviado: 0x%02X".format(codes[index])
                        if (auto && it < codes.lastIndex) {
                            advance = true
                            delay((1200L - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(1L))
                        }
                    }
                    if (auto) message = "Escaneo completo"
                    running = false
                    job = null
                }
                job?.start()
            }

            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(profile.label, fontSize = 13.sp)
                Text("0x%02X".format(codes[index]), fontSize = 40.sp, lineHeight = 48.sp)
                Text(message, fontSize = 13.sp)
                Button(
                    onClick = { if (running) pause() else start(true) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = running || job == null,
                ) { Text(if (running) "Pausar escaneo" else "Iniciar escaneo") }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { move(-1) }) { Text("Anterior (-1)") }
                    TextButton(onClick = { move(1) }) { Text("Siguiente (+1)") }
                }
                OutlinedButton(onClick = { start(false) }, Modifier.fillMaxWidth(),
                    enabled = job == null) { Text("Enviar actual") }
                Button(onClick = {
                    pause()
                    val command = codes[index]
                    store.save(profile, RemoteKey.AUTO_DJ, command)
                    onSaved(command)
                    message = "Guardado: 0x%02X".format(command)
                }, modifier = Modifier.fillMaxWidth()) { Text("Guardar este código para AUTO DJ") }
                Text("Se omiten los comandos asignados. Otros códigos pueden activar funciones inesperadas.",
                    fontSize = 12.sp)
            }
        },
    )
}
