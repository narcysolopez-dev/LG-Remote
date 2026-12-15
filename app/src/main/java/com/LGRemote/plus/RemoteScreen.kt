package com.LGRemote.plus

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Un solo hilo para que las tramas nunca se solapen. */
private val irDispatcher = Dispatchers.IO.limitedParallelism(1)
private const val HOLD_DELAY_MS = 240L

@Composable
fun RemoteScreen(transmitter: LgIrTransmitter, store: CodeStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf(store.profile) }
    var status by remember { mutableStateOf("Apunta el teléfono al equipo") }
    var sentCount by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }

    // Envía una trama completa. Devuelve false si no hay código o no se pudo emitir.
    suspend fun transmit(label: String, command: Int): Boolean {
        val ok = withContext(irDispatcher) { transmitter.send(profile, command) }
        if (ok) {
            sentCount++
            status = "Enviado: $label (0x%02X)".format(command)
        } else {
            status = "No se pudo emitir la señal IR"
        }
        return ok
    }

    fun press(key: RemoteKey) {
        vibrate(context)
        val command = store.command(profile, key)
        if (command == null) {
            status = "${key.label}: sin código. Búscalo en Ajustes."
            showSettings = true
            return
        }
        scope.launch { transmit(key.label, command) }
    }

    suspend fun hold(key: RemoteKey) {
        val interval = when (key) {
            RemoteKey.VOLUME_UP, RemoteKey.VOLUME_DOWN -> 110L
            RemoteKey.PREVIOUS, RemoteKey.NEXT -> 180L
            else -> return
        }
        val activeProfile = profile
        val command = store.command(activeProfile, key) ?: return
        val label = key.label.substringAfter(" / ")
        val continuous = "Enviado: $label (Continuo)"
        delay(HOLD_DELAY_MS)
        try {
            while (kotlinx.coroutines.currentCoroutineContext().isActive) {
                val started = SystemClock.elapsedRealtime()
                // Cada trama completa identifica la tecla, incluso en saltos de pista.
                val ok = withContext(irDispatcher) {
                    ensureActive()
                    transmitter.send(activeProfile, command)
                }
                if (ok) {
                    sentCount++
                    status = continuous
                } else {
                    status = "No se pudo emitir la señal IR"
                }
                // Contar el tiempo ocupado por ConsumerIrManager dentro del intervalo.
                delay((interval - (SystemClock.elapsedRealtime() - started)).coerceAtLeast(1L))
            }
        } finally {
            if (status == continuous) status = "Enviado: $label (0x%02X)".format(command)
        }
    }

    val button: @Composable (RemoteKey, Modifier, Int?, String, Color) -> Unit =
        { key, modifier, icon, text, color ->
            RemoteButton(key, modifier, icon, text, color, onPress = { press(key) }, onHold = { hold(key) })
        }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Header(sentCount, status) { showSettings = true }

        if (!transmitter.hasEmitter) {
            Text(
                "Este teléfono no tiene emisor infrarrojo. La app no puede controlar el equipo.",
                color = Color.Black,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Warning)
                    .padding(12.dp),
            )
        }

        ButtonRow {
            button(RemoteKey.POWER, cell(), R.drawable.ic_power, "POWER", PowerRed)
            button(RemoteKey.SLEEP, cell(), null, "SLEEP", ButtonSurface)
            button(RemoteKey.EJECT, cell(), R.drawable.ic_eject, "OPEN/CLOSE", ButtonSurface)
        }
        ButtonRow {
            button(RemoteKey.FUNCTION, cell(), null, "F\nFUNCTION", Accent)
            button(RemoteKey.SOUND_EFFECT, cell(), null, "SOUND\nEFFECT", ButtonSurface)
            button(RemoteKey.INFO, cell(), null, "INFO", ButtonSurface)
        }
        ButtonRow {
            button(RemoteKey.REPEAT, cell(), null, "REPEAT", ButtonSurface)
            button(RemoteKey.PROGRAM, cell(), null, "PROGRAM\nMEMO.", ButtonSurface)
            button(RemoteKey.AUTO_DJ, cell(), null, "AUTO DJ", ButtonSurface)
            button(RemoteKey.REC, cell(), null, "● REC", ButtonSurface)
        }
        ButtonRow {
            button(RemoteKey.PREVIOUS, cell(), R.drawable.ic_previous, "TUNING −", ButtonSurface)
            button(RemoteKey.PLAY_PAUSE, cell(), R.drawable.ic_play_pause, "PLAY", Accent)
            button(RemoteKey.STOP, cell(), R.drawable.ic_stop, "STOP", ButtonSurface)
            button(RemoteKey.NEXT, cell(), R.drawable.ic_next, "TUNING +", ButtonSurface)
        }
        ButtonRow {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                button(RemoteKey.FOLDER_UP, Modifier.fillMaxWidth(), null, "▲\nFOLDER/PRESET", ButtonSurface)
                button(RemoteKey.FOLDER_DOWN, Modifier.fillMaxWidth(), null, "FOLDER/PRESET\n▼", ButtonSurface)
            }
            button(RemoteKey.MUTE, cell().padding(top = 37.dp), R.drawable.ic_mute, "MUTE", ButtonSurface)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                button(RemoteKey.VOLUME_UP, Modifier.fillMaxWidth(), null, "VOL +", ButtonSurface)
                button(RemoteKey.VOLUME_DOWN, Modifier.fillMaxWidth(), null, "VOL −", ButtonSurface)
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    if (showSettings) {
        SettingsDialog(
            store = store,
            profile = profile,
            onProfileChange = {
                profile = it
                store.profile = it
            },
            onScan = { command -> transmit(RemoteKey.AUTO_DJ.label, command) },
            onTest = { key, command ->
                vibrate(context)
                scope.launch { transmit(key.label, command) }
            },
            status = status,
            onDismiss = { showSettings = false },
        )
    }
}

@Composable
private fun Header(sentCount: Int, status: String, onSettings: () -> Unit) {
    var lit by remember { mutableStateOf(false) }
    LaunchedEffect(sentCount) {
        if (sentCount > 0) {
            lit = true
            delay(150)
            lit = false
        }
    }
    val ledColor by animateColorAsState(
        targetValue = if (lit) PowerRed else ButtonSurface,
        animationSpec = tween(if (lit) 0 else 200),
        label = "led",
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(ledColor))
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text("LG Remote", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(status, color = TextMuted, fontSize = 12.sp)
        }
        TextButton(onClick = onSettings) { Text("Ajustes", color = TextPrimary) }
    }
}

@Composable
private fun ButtonRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

private fun RowScope.cell(): Modifier = Modifier.weight(1f)

private fun Modifier.continuousPress(
    key: RemoteKey,
    setPressed: (Boolean) -> Unit,
    press: () -> Unit,
    hold: suspend () -> Unit,
): Modifier = pointerInput(key) {
    coroutineScope {
        val gestureScope = this
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume()
            setPressed(true)
            press()
            val repetition = gestureScope.launch { hold() }
            try {
                // Seguir solo el dedo inicial y respetar la cancelación del scroll.
                while (true) {
                    val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                    val p = change.position
                    if (change.isConsumed || p.x < 0f || p.y < 0f ||
                        p.x >= size.width || p.y >= size.height) break
                    if (!change.pressed) {
                        change.consume()
                        break
                    }
                    val finalEvent = awaitPointerEvent(PointerEventPass.Final)
                    if (finalEvent.changes.any { it.id == down.id && it.isConsumed }) break
                }
            } finally {
                repetition.cancel()
                setPressed(false)
            }
        }
    }
}

@Composable
private fun RemoteButton(
    key: RemoteKey,
    modifier: Modifier,
    @DrawableRes icon: Int?,
    text: String,
    color: Color,
    onPress: () -> Unit,
    onHold: suspend () -> Unit,
    height: Dp = 68.dp,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val currentPress by rememberUpdatedState(onPress)
    val currentHold by rememberUpdatedState(onHold)

    var held by remember(key) { mutableStateOf(false) }
    val touch = if (key.repeats) {
        Modifier.continuousPress(key, { held = it }, { currentPress() }, { currentHold() })
    } else {
        Modifier.clickable(interactionSource = interaction, indication = null) { currentPress() }
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(if (held || pressed) Accent.copy(alpha = 0.6f) else color)
            .semantics {
                contentDescription = key.label
                // TalkBack no genera eventos de presión: enviar un pulso.
                if (key.repeats) onClick { currentPress(); true }
            }
            .then(touch),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (icon != null) {
                Icon(painterResource(icon), null, Modifier.size(26.dp), tint = Color.White)
            }
            Text(
                text,
                color = TextPrimary,
                fontSize = if (icon == null) 12.sp else 9.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun vibrate(context: Context) {
    @Suppress("DEPRECATION")
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        vibrator.vibrate(VibrationEffect.createOneShot(30, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(30)
    }
}
