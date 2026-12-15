package com.LGRemote.plus

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.geometry.Offset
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
import androidx.compose.foundation.interaction.PressInteraction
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
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Un solo hilo para que las tramas nunca se solapen. */
private val irDispatcher = Dispatchers.IO.limitedParallelism(1)
private const val HOLD_DELAY_MS = 400L

@Composable
fun RemoteScreen(transmitter: LgIrTransmitter, store: CodeStore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var profile by remember { mutableStateOf(store.profile) }
    var status by remember { mutableStateOf("Apunta el teléfono al equipo") }
    var sentCount by remember { mutableIntStateOf(0) }
    var showNumbers by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }

    // Envía una trama completa. Devuelve false si no hay código o no se pudo emitir.
    suspend fun transmit(label: String, command: Int, numeric: Boolean = false): Boolean {
        val ok = withContext(irDispatcher) { transmitter.send(profile, command) }
        if (ok) {
            sentCount++
            status = if (numeric) "Enviado: $label" else "Enviado: $label (0x%02X)".format(command)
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

    suspend fun hold() {
        delay(HOLD_DELAY_MS)
        while (true) {
            if (withContext(irDispatcher) { transmitter.sendRepeat(profile) }) sentCount++
            delay(LgIrEncoder.FRAME_PERIOD_MS - 12) // la trama corta dura ~12 ms
        }
    }

    val button: @Composable (RemoteKey, Modifier, Int?, String, Color) -> Unit =
        { key, modifier, icon, text, color ->
            RemoteButton(key, modifier, icon, text, color, onPress = { press(key) }, onHold = { hold() })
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
        val shape = RoundedCornerShape(18.dp)
        Row(
            Modifier.fillMaxWidth().height(68.dp).clip(shape).background(ButtonSurface)
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
                .clickable {
                    vibrate(context)
                    showNumbers = true
                },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Canvas(Modifier.size(22.dp)) {
                for (row in 0..3) for (col in -1..1) {
                    if (row < 3 || col == 0) {
                        drawCircle(Color.White, 1.7.dp.toPx(),
                            center + Offset(col * 5.5.dp.toPx(), (row - 1.5f) * 5.5.dp.toPx()))
                    }
                }
            }
            Text("0-9", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(4.dp))
    }

    if (showNumbers) {
        NumberSheet(onDismiss = { showNumbers = false }) { label, command ->
            scope.launch { transmit(label, command, numeric = true) }
        }
    }

    if (showSettings) {
        SettingsDialog(
            store = store,
            profile = profile,
            onProfileChange = {
                profile = it
                store.profile = it
            },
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

    // Los botones repetibles disparan al presionar y siguen hasta soltar.
    if (key.repeats) {
        LaunchedEffect(interaction) {
            interaction.interactions.filterIsInstance<PressInteraction>().collectLatest {
                if (it is PressInteraction.Press) {
                    currentPress()
                    currentHold()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(if (pressed) Accent.copy(alpha = 0.6f) else color)
            .semantics {
                contentDescription = key.label
                // TalkBack no genera eventos de presión: enviar un pulso.
                if (key.repeats) onClick { currentPress(); true }
            }
            .clickable(interactionSource = interaction, indication = null) {
                if (!key.repeats) currentPress()
            },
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

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun NumberSheet(onDismiss: () -> Unit, send: (String, Int) -> Unit) {
    val context = LocalContext.current
    var digits by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf(false) }

    fun confirm(command: Int) {
        vibrate(context)
        send(if (digits.isEmpty()) "ENTER" else "$digits (ENTER)", command)
        confirmed = true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Background,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(digits.takeLast(10).ifEmpty { "—" }, color = TextPrimary, fontSize = 36.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text("Ir a pista (USB/CD) o emisora memorizada", color = TextMuted,
                fontSize = 13.sp, textAlign = TextAlign.Center)
            for (row in listOf("123", "456", "789", "B0E")) {
                ButtonRow {
                    for (key in row) {
                        val label = when (key) {
                            'B' -> "BORRAR"
                            'E' -> "ENTER"
                            else -> key.toString()
                        }
                        val tap: () -> Unit = {
                            when (key) {
                                'E' -> confirm(0x44)
                                'B' -> {
                                    vibrate(context)
                                    digits = digits.dropLast(1)
                                    confirmed = false
                                }
                                else -> {
                                    vibrate(context)
                                    digits = if (confirmed) label else digits + label
                                    confirmed = false
                                    send(digits, 0x10 + key.digitToInt())
                                }
                            }
                        }
                        val action = if (key == 'E') {
                            Modifier.combinedClickable(
                                onClick = tap,
                                onLongClickLabel = "Confirmar con código alternativo",
                                onLongClick = { confirm(0x28) },
                            )
                        } else Modifier.clickable(onClick = tap)
                        Box(
                            cell().height(68.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (key == 'E') Color(0xFF971FFD) else ButtonSurface)
                                .then(action),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold,
                                fontSize = if (key.isDigit()) 22.sp else 12.sp)
                        }
                    }
                }
            }
        }
    }
}
