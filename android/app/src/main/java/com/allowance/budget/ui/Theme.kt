package com.allowance.budget.ui

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.allowance.budget.Money
import kotlin.math.max
import kotlin.math.min

// The web version's latte palette as a Material 3 colour scheme, used when wallpaper colours are off
// (or on Android 11 and older, which has none).
private val LatteLight = lightColorScheme(
    primary = Color(0xFFB08968), onPrimary = Color.White,
    primaryContainer = Color(0xFFF1E5D8), onPrimaryContainer = Color(0xFF8A6444),
    secondary = Color(0xFF8A7766), onSecondary = Color.White,
    secondaryContainer = Color(0xFFF1E5D8), onSecondaryContainer = Color(0xFF4A3B30),
    tertiary = Color(0xFF4C8A5D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4F2E7), onTertiaryContainer = Color(0xFF2F5D3B),
    background = Color(0xFFF6EFE7), onBackground = Color(0xFF4A3B30),
    surface = Color(0xFFF6EFE7), onSurface = Color(0xFF4A3B30),
    surfaceVariant = Color(0xFFEBDFD2), onSurfaceVariant = Color(0xFF766453),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFBF6),
    surfaceContainer = Color(0xFFFBF5EE), surfaceContainerHigh = Color(0xFFF4ECE3), surfaceContainerHighest = Color(0xFFEFE5DA),
    outline = Color(0xFF8F7C6A), outlineVariant = Color(0xFFEBDFD2),
    error = Color(0xFFB54C47), onError = Color.White, errorContainer = Color(0xFFFBE1DF), onErrorContainer = Color(0xFF7A2E2A),
    inverseSurface = Color(0xFF4A3B30), inverseOnSurface = Color(0xFFF6EFE7), inversePrimary = Color(0xFFDDBB9C),
)
private val LatteDark = darkColorScheme(
    primary = Color(0xFFCBA383), onPrimary = Color(0xFF2A1F17),
    primaryContainer = Color(0xFF3A2E25), onPrimaryContainer = Color(0xFFDDBB9C),
    secondary = Color(0xFFB19F8E), onSecondary = Color(0xFF2A1F17),
    secondaryContainer = Color(0xFF3A2E25), onSecondaryContainer = Color(0xFFF2E7DB),
    tertiary = Color(0xFFA9D9B5), onTertiary = Color(0xFF173321),
    tertiaryContainer = Color(0xFF25332A), onTertiaryContainer = Color(0xFFC9EBD1),
    background = Color(0xFF1D1814), onBackground = Color(0xFFF2E7DB),
    surface = Color(0xFF1D1814), onSurface = Color(0xFFF2E7DB),
    surfaceVariant = Color(0xFF3B3129), onSurfaceVariant = Color(0xFFB19F8E),
    surfaceContainerLowest = Color(0xFF17120F), surfaceContainerLow = Color(0xFF28211C),
    surfaceContainer = Color(0xFF2C2520), surfaceContainerHigh = Color(0xFF342C26), surfaceContainerHighest = Color(0xFF3D342D),
    outline = Color(0xFF9A8979), outlineVariant = Color(0xFF3B3129),
    error = Color(0xFFF4B1AC), onError = Color(0xFF4A1512), errorContainer = Color(0xFF402624), onErrorContainer = Color(0xFFFBE1DF),
    inverseSurface = Color(0xFFF2E7DB), inverseOnSurface = Color(0xFF1D1814), inversePrimary = Color(0xFF8A6444),
)

/** The colour themes, by hue. Latte is the original palette above; the others turn its hue (same as the web). */
val COLOR_PRESETS = listOf("latte" to 27f, "sage" to 140f, "ocean" to 205f, "lavender" to 262f, "rose" to 345f, "matcha" to 78f)

/** The hue of a colours setting: a preset name, or "h:<0-359>" for a custom colour. */
fun colorHue(colors: String): Float? =
    COLOR_PRESETS.firstOrNull { it.first == colors }?.second
        ?: if (colors.startsWith("h:")) colors.removePrefix("h:").toFloatOrNull()?.coerceIn(0f, 359f) else null

/** The bright colour themes: the buttons are exactly this colour. */
val VIVID_PRESETS = listOf(
    "red" to Color(0xFFFF1A1A), "orange" to Color(0xFFFF7A00), "yellow" to Color(0xFFFFE600), "lime" to Color(0xFF39FF14),
    "cyan" to Color(0xFF00E5FF), "blue" to Color(0xFF1F6BFF), "violet" to Color(0xFF9B30FF), "pink" to Color(0xFFFF1E8E),
)

/** Hue 0-360, saturation and value 0-1. */
data class Hsv(val h: Float, val s: Float, val v: Float) {
    fun color() = Color.hsv(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))
    /** How a custom colour is saved: "hsv:<0-360>,<0-100>,<0-100>". Kept as HSV so grey or black doesn't lose its hue. */
    fun key() = "hsv:${Math.round(h)},${Math.round(s * 100)},${Math.round(v * 100)}"
}

fun parseHsv(colors: String): Hsv? {
    if (!colors.startsWith("hsv:")) return null
    val n = colors.removePrefix("hsv:").split(",").map { it.toFloatOrNull() ?: return null }
    if (n.size != 3) return null
    return Hsv(n[0].coerceIn(0f, 360f), (n[1] / 100f).coerceIn(0f, 1f), (n[2] / 100f).coerceIn(0f, 1f))
}

fun toHsv(c: Color): Hsv {
    val hi = max(c.red, max(c.green, c.blue))
    val d = hi - min(c.red, min(c.green, c.blue))
    val h = when {
        d == 0f -> 0f
        hi == c.red -> 60f * (((c.green - c.blue) / d + 6f) % 6f)
        hi == c.green -> 60f * ((c.blue - c.red) / d + 2f)
        else -> 60f * ((c.red - c.green) / d + 4f)
    }
    return Hsv(h, if (hi == 0f) 0f else d / hi, hi)
}

/** The exact colour behind a bright theme or a custom colour; null for the others. */
fun seedColor(colors: String): Color? = VIVID_PRESETS.firstOrNull { it.first == colors }?.second ?: parseHsv(colors)?.color()

/** WCAG contrast between two solid colours, 1 to 21. */
fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + 0.05f
    val y = b.luminance() + 0.05f
    return max(x, y) / min(x, y)
}

/** [c], moved towards white or black only as far as it takes to reach a contrast of [least] on [on]. */
fun readable(c: Color, on: Color, least: Float): Color {
    if (contrast(c, on) >= least) return c
    val to = if (on.luminance() < 0.18f) Color.White else Color.Black
    for (i in 1..40) lerp(c, to, i / 40f).let { if (contrast(it, on) >= least) return it }
    return to
}

/** Black or white, whichever reads better as text on [c] (white wins when both are fine). */
fun textOn(c: Color): Color = if (contrast(Color.White, c) >= 3.5f) Color.White else Color(0xFF141414)

/** A scheme built around one exact colour. It's only adjusted where it would vanish into the background. */
private fun seedScheme(seed: Color, dark: Boolean): ColorScheme {
    val hsv = toHsv(seed)
    // A greyish pick gets greyish surfaces, a colourful one the same tint as the other themes.
    val base = hueScheme(hsv.h, dark, (hsv.s * hsv.v / 0.4f).coerceIn(0f, 1f))
    val primary = readable(seed, base.surface, 1.3f)
    val soft = primary.copy(alpha = if (dark) 0.26f else 0.18f).compositeOver(base.surface)
    val onSoft = readable(primary, soft, 4.5f)
    return base.copy(
        primary = primary, onPrimary = textOn(primary), primaryContainer = soft, onPrimaryContainer = onSoft,
        secondaryContainer = soft, onSecondaryContainer = base.onSurface, inversePrimary = readable(primary, base.inverseSurface, 4.5f),
    )
}

/** The full black theme (AMOLED): the background is pure black, and what sits on it is a step lighter. */
private fun ColorScheme.fullBlack(): ColorScheme {
    fun darker(c: Color) = lerp(c, Color.Black, 0.3f)
    return copy(
        background = Color.Black, surface = Color.Black, surfaceContainerLowest = Color.Black,
        surfaceContainerLow = darker(surfaceContainerLow), surfaceContainer = darker(surfaceContainer),
        surfaceContainerHigh = darker(surfaceContainerHigh), surfaceContainerHighest = darker(surfaceContainerHighest),
    )
}

/**
 * A Material colour scheme with Latte's saturation and lightness turned to hue [h] (www/index.html paletteVars).
 * [k] scales the saturation, down to plain greys at 0.
 */
private fun hueScheme(h: Float, dark: Boolean, k: Float = 1f): ColorScheme {
    fun hsl(h: Float, s: Int, l: Int) = Color.hsl(((h % 360f) + 360f) % 360f, s * k / 100f, l / 100f)
    return if (!dark) {
        val bg = hsl(h, 47, 94); val ink = hsl(h, 21, 24); val muted = hsl(h, 18, 40); val line = hsl(h, 39, 87)
        val soft = hsl(h, 48, 90)
        lightColorScheme(
            primary = hsl(h, 31, 55), onPrimary = Color.White, primaryContainer = soft, onPrimaryContainer = hsl(h, 34, 40),
            secondary = muted, onSecondary = Color.White, secondaryContainer = soft, onSecondaryContainer = ink,
            tertiary = Color(0xFF4C8A5D), onTertiary = Color.White, tertiaryContainer = Color(0xFFE4F2E7), onTertiaryContainer = Color(0xFF2F5D3B),
            background = bg, onBackground = ink, surface = bg, onSurface = ink, surfaceVariant = line, onSurfaceVariant = muted,
            surfaceContainerLowest = Color.White, surfaceContainerLow = hsl(h, 100, 98), surfaceContainer = hsl(h, 60, 96),
            surfaceContainerHigh = hsl(h, 40, 92), surfaceContainerHighest = hsl(h, 35, 89),
            outline = hsl(h, 15, 49), outlineVariant = line,
            error = Color(0xFFB54C47), onError = Color.White, errorContainer = Color(0xFFFBE1DF), onErrorContainer = Color(0xFF7A2E2A),
            inverseSurface = ink, inverseOnSurface = bg, inversePrimary = hsl(h, 50, 74),
        )
    } else {
        val bg = hsl(h, 18, 10); val ink = hsl(h, 48, 90); val muted = hsl(h, 20, 63); val line = hsl(h, 18, 20)
        val soft = hsl(h, 22, 19); val onAccent = hsl(h, 29, 13)
        darkColorScheme(
            primary = hsl(h, 41, 65), onPrimary = onAccent, primaryContainer = soft, onPrimaryContainer = hsl(h, 50, 74),
            secondary = muted, onSecondary = onAccent, secondaryContainer = soft, onSecondaryContainer = ink,
            tertiary = Color(0xFFA9D9B5), onTertiary = Color(0xFF173321), tertiaryContainer = Color(0xFF25332A), onTertiaryContainer = Color(0xFFC9EBD1),
            background = bg, onBackground = ink, surface = bg, onSurface = ink, surfaceVariant = line, onSurfaceVariant = muted,
            surfaceContainerLowest = hsl(h, 18, 8), surfaceContainerLow = hsl(h, 18, 13), surfaceContainer = hsl(h, 17, 15),
            surfaceContainerHigh = hsl(h, 16, 18), surfaceContainerHighest = hsl(h, 14, 22),
            outline = hsl(h, 12, 54), outlineVariant = line,
            error = Color(0xFFF4B1AC), onError = Color(0xFF4A1512), errorContainer = Color(0xFF402624), onErrorContainer = Color(0xFFFBE1DF),
            inverseSurface = ink, inverseOnSurface = bg, inversePrimary = hsl(h, 34, 40),
        )
    }
}

/** Colours for the three money states: fill (rings, dots), soft (backgrounds), ink (text). */
@Immutable
data class MoneyColors(val fill: Color, val soft: Color, val ink: Color)

@Immutable
data class StateColors(val safe: MoneyColors, val danger: MoneyColors, val debt: MoneyColors) {
    fun of(m: Money) = when (m) { Money.Safe -> safe; Money.Danger -> danger; Money.Debt -> debt }
}

private val StateLight = StateColors(
    safe = MoneyColors(Color(0xFF93C5A0), Color(0xFFE4F2E7), Color(0xFF4C8A5D)),
    danger = MoneyColors(Color(0xFFF3B37C), Color(0xFFFDEBD9), Color(0xFFB4692B)),
    debt = MoneyColors(Color(0xFFEC9590), Color(0xFFFBE1DF), Color(0xFFB54C47)),
)
private val StateDark = StateColors(
    safe = MoneyColors(Color(0xFF94C9A1), Color(0xFF25332A), Color(0xFFA9D9B5)),
    danger = MoneyColors(Color(0xFFF2B784), Color(0xFF3D2E20), Color(0xFFF6C79D)),
    debt = MoneyColors(Color(0xFFEE9C97), Color(0xFF402624), Color(0xFFF4B1AC)),
)

fun stateColors(dark: Boolean) = if (dark) StateDark else StateLight

/** The colour scheme for a colours setting (Setup > Appearance > Colors). Also used by the home screen widgets. */
fun appColorScheme(ctx: Context, colors: String, dark: Boolean, black: Boolean = false): ColorScheme {
    val hue = colorHue(colors)
    val seed = seedColor(colors)
    val scheme = when {
        seed != null -> seedScheme(seed, dark)
        colors == "dynamic" && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        hue != null && colors != "latte" -> hueScheme(hue, dark)
        dark -> LatteDark
        else -> LatteLight
    }
    return if (black && dark) scheme.fullBlack() else scheme
}

val LocalStateColors = staticCompositionLocalOf { StateLight }
val LocalDark = staticCompositionLocalOf { false }
/** The full black (AMOLED) theme is on. */
val LocalBlack = staticCompositionLocalOf { false }
/** The accent colour for text and icons: the primary colour, adjusted where it would be hard to read. */
val LocalAccentInk = staticCompositionLocalOf { Color.Unspecified }

private val base = Typography()
private val AppTypography = base.copy(
    displaySmall = base.displaySmall.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    headlineMedium = base.headlineMedium.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp),
)

@Composable
fun AllowanceTheme(colors: String, theme: String, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val black = dark && theme == "black"
    val scheme = appColorScheme(LocalContext.current, colors, dark, black)
    CompositionLocalProvider(
        LocalStateColors provides stateColors(dark), LocalDark provides dark, LocalBlack provides black,
        LocalAccentInk provides readable(scheme.primary, scheme.surfaceContainerHigh, 4.5f),
    ) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography) {
            // Text and icons take this colour unless told otherwise. Without it they'd be black, even in dark mode.
            CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
        }
    }
}
