package com.LGRemote.plus

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Accent = Color(0xFF971FFD)
val PowerRed = Color(0xFFE5294E)
val Background = Color(0xFF0E0D13)
val ButtonSurface = Color(0xFF1D1B26)
val TextPrimary = Color(0xFFF2F0F7)
val TextMuted = Color(0xFF9C97AD)
val Warning = Color(0xFFFFC857)

private val Colors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    background = Background,
    onBackground = TextPrimary,
    surface = ButtonSurface,
    onSurface = TextPrimary,
    onSurfaceVariant = TextMuted,
)

@Composable
fun LgRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, content = content)
}
