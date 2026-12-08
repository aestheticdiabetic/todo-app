package app.todo.adhd.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object C {
    val Bg = Color(0xFF14122B)
    val Surface = Color(0xFF221F45)
    val Surface2 = Color(0xFF2A2650)
    val Track = Color(0xFF34305E)
    val Outline = Color(0xFF5E5894)
    val Ink = Color(0xFFF1EFFF)
    val Muted = Color(0xFFABA6D6)
    val Accent = Color(0xFF6C5CE7)
    val AccentText = Color(0xFFB9AEFF)
    val Chip = Color(0xFF2E2860)
    val Amber = Color(0xFFFFB870)
    val AmberBg = Color(0xFF3D2A14)
    val DoneText = Color(0xFF8A84B8)
}

private val scheme = darkColorScheme(
    primary = C.Accent,
    onPrimary = Color.White,
    primaryContainer = C.Chip,
    onPrimaryContainer = C.AccentText,
    secondary = C.AccentText,
    background = C.Bg,
    onBackground = C.Ink,
    surface = C.Surface,
    onSurface = C.Ink,
    surfaceVariant = C.Surface2,
    onSurfaceVariant = C.Muted,
    surfaceContainer = C.Surface,
    surfaceContainerHigh = C.Surface2,
    surfaceContainerHighest = C.Surface2,
    surfaceContainerLow = C.Surface,
    outline = C.Outline,
    outlineVariant = C.Track,
)

@Composable
fun TodoTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, content = content)
}
