package com.LGRemote.plus

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Cambia de perfil y permite buscar el código correcto de un botón probando valores. */
@Composable
fun SettingsDialog(
    store: CodeStore,
    profile: IrProfile,
    onProfileChange: (IrProfile) -> Unit,
    onTest: (RemoteKey, Int) -> Unit,
    status: String,
    onDismiss: () -> Unit,
) {
    var key by remember { mutableStateOf(RemoteKey.POWER) }
    // Cambia al guardar, para que el selector y el buscador muestren el mismo valor.
    var revision by remember { mutableIntStateOf(0) }
    val autoDj = remember(profile, revision) { store.command(profile, RemoteKey.AUTO_DJ) }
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

                Text("Código IR de AUTO DJ")
                Text("Prueba cada uno y marca el que funcione.", fontSize = 12.sp)
                AUTO_DJ_VARIANTS.forEach { variant ->
                    Column {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = variant == autoDj,
                                    role = Role.RadioButton,
                                    onClick = {
                                        store.save(profile, RemoteKey.AUTO_DJ, variant)
                                        revision++
                                    },
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = variant == autoDj, onClick = null)
                            Text("  0x%02X".format(variant))
                        }
                        OutlinedButton(
                            onClick = { onTest(RemoteKey.AUTO_DJ, variant) },
                            Modifier.fillMaxWidth(),
                        ) { Text("Probar AUTO DJ ahora") }
                    }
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
