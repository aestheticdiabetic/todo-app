package app.todo.adhd.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import app.todo.adhd.R
import app.todo.adhd.data.Repo

/** One colour theme. Every screen and both widgets draw from the chosen one. */
data class Palette(
    val name: String,
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val line: Color,
    val text: Color,
    val muted: Color,
    val accent: Color,
    val onAccent: Color,
    val soft: Color,
    val contour: Color,
)

object Palettes {
    val all = listOf(
        Palette("Indigo", Color(0xFF15132B), Color(0xFF1E1B3D), Color(0xFF2A2650), Color(0xFF332F5C),
            Color(0xFFEEECFA), Color(0xFFA7A3CC), Color(0xFFA493FF), Color(0xFF15132B), Color(0xFF2C2760), Color(0xFF252249)),
        Palette("Deep sea", Color(0xFF0C1820), Color(0xFF13232D), Color(0xFF1B303D), Color(0xFF243C4B),
            Color(0xFFE8F1F5), Color(0xFF9AB3C0), Color(0xFF5CC6EA), Color(0xFF0C1820), Color(0xFF163545), Color(0xFF16283A)),
        Palette("Plum", Color(0xFF1A1120), Color(0xFF24182B), Color(0xFF31223A), Color(0xFF3D2D47),
            Color(0xFFF4ECF6), Color(0xFFBCA7C5), Color(0xFFE6A1EE), Color(0xFF1A1120), Color(0xFF3A2344), Color(0xFF2C1E34)),
        Palette("Moss", Color(0xFF121914), Color(0xFF1A241D), Color(0xFF243027), Color(0xFF2E3B31),
            Color(0xFFEDF1EA), Color(0xFFA6B5A6), Color(0xFFDCC772), Color(0xFF121914), Color(0xFF272F1F), Color(0xFF26332A)),
        Palette("Glacier", Color(0xFF0E171E), Color(0xFF16232D), Color(0xFF1F2F3B), Color(0xFF293C4A),
            Color(0xFFE9F1F4), Color(0xFF9DB2BE), Color(0xFF93D6D3), Color(0xFF0E171E), Color(0xFF183139), Color(0xFF1E2E3A)),
        Palette("Ember", Color(0xFF181311), Color(0xFF231C18), Color(0xFF2E2520), Color(0xFF3B3029),
            Color(0xFFF4EEE9), Color(0xFFBBAA9C), Color(0xFFF2A74E), Color(0xFF181311), Color(0xFF34261B), Color(0xFF2E241F)),
    )

    fun byName(name: String?): Palette = all.firstOrNull { it.name == name } ?: all.first()

    /** The saved choice. Safe to call before the UI exists (widgets use it). */
    fun saved(): Palette = byName(Repo.prefs().getString("theme", null))
}

/**
 * Quiet background tints that mark OpenAthlete sessions in the list, so they stand apart from ordinary
 * tasks without a badge. Each hue is only washed lightly over the theme background, so it works on all six themes.
 */
object SessionTint {
    fun hue(tag: String?): Color? = when (tag) {
        null -> null
        "Run", "Trail run", "Walk" -> Color(0xFF62C9A5)
        "Gym" -> Color(0xFFE58C7C)
        "Ride" -> Color(0xFF6FA8E8)
        "Swim" -> Color(0xFF5CC6EA)
        "Race" -> Color(0xFFE5C46B)
        else -> Color(0xFF9AA5B1)
    }

    /** [base] with the session's hue washed over it at [strength] (0–1), or null for ordinary tasks. */
    fun over(tag: String?, base: Color, strength: Float = 0.13f): Color? =
        hue(tag)?.copy(alpha = strength)?.compositeOver(base)
}

/** Current colours. Reading these inside a composable redraws it when the theme changes. */
object C {
    var p by mutableStateOf(Palettes.all.first())

    val Bg get() = p.bg
    val Surface get() = p.surface
    val Surface2 get() = p.surface2
    val Track get() = p.line
    val Outline get() = p.muted.copy(alpha = 0.55f)
    val Ink get() = p.text
    val Muted get() = p.muted
    val Accent get() = p.accent
    val OnAccent get() = p.onAccent
    val AccentText get() = p.accent
    val Chip get() = p.soft
    val Soft get() = p.soft
    val Contour get() = p.contour
    val DoneText get() = p.muted
    val Amber = Color(0xFFFFB870)
    val AmberBg = Color(0xFF3D2A14)

    fun load() { p = Palettes.saved() }

    fun choose(palette: Palette) {
        p = palette
        Repo.prefs().edit().putString("theme", palette.name).apply()
    }
}

@OptIn(ExperimentalTextApi::class)
private fun lexend(weight: Int) = Font(
    R.font.lexend, FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Lexend = FontFamily(lexend(300), lexend(400), lexend(500), lexend(600), lexend(700), lexend(800))

private val typography: Typography = Typography().let { t ->
    Typography(
        displayLarge = t.displayLarge.copy(fontFamily = Lexend),
        displayMedium = t.displayMedium.copy(fontFamily = Lexend),
        displaySmall = t.displaySmall.copy(fontFamily = Lexend),
        headlineLarge = t.headlineLarge.copy(fontFamily = Lexend),
        headlineMedium = t.headlineMedium.copy(fontFamily = Lexend),
        headlineSmall = t.headlineSmall.copy(fontFamily = Lexend),
        titleLarge = t.titleLarge.copy(fontFamily = Lexend),
        titleMedium = t.titleMedium.copy(fontFamily = Lexend),
        titleSmall = t.titleSmall.copy(fontFamily = Lexend),
        bodyLarge = t.bodyLarge.copy(fontFamily = Lexend),
        bodyMedium = t.bodyMedium.copy(fontFamily = Lexend),
        bodySmall = t.bodySmall.copy(fontFamily = Lexend),
        labelLarge = t.labelLarge.copy(fontFamily = Lexend),
        labelMedium = t.labelMedium.copy(fontFamily = Lexend),
        labelSmall = t.labelSmall.copy(fontFamily = Lexend),
    )
}

@Composable
fun TodoTheme(content: @Composable () -> Unit) {
    val p = C.p
    val scheme = remember(p) {
        darkColorScheme(
            primary = p.accent,
            onPrimary = p.onAccent,
            primaryContainer = p.soft,
            onPrimaryContainer = p.accent,
            secondary = p.accent,
            onSecondary = p.onAccent,
            secondaryContainer = p.soft,
            onSecondaryContainer = p.text,
            background = p.bg,
            onBackground = p.text,
            surface = p.surface,
            onSurface = p.text,
            surfaceVariant = p.surface2,
            onSurfaceVariant = p.muted,
            surfaceContainer = p.surface,
            surfaceContainerHigh = p.surface2,
            surfaceContainerHighest = p.surface2,
            surfaceContainerLow = p.surface,
            surfaceContainerLowest = p.bg,
            outline = p.muted,
            outlineVariant = p.line,
        )
    }
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}
