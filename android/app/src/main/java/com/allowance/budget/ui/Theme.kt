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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.allowance.budget.Money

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
    surfaceVariant = Color(0xFFEBDFD2), onSurfaceVariant = Color(0xFF8A7766),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFFFBF6),
    surfaceContainer = Color(0xFFFBF5EE), surfaceContainerHigh = Color(0xFFF4ECE3), surfaceContainerHighest = Color(0xFFEFE5DA),
    outline = Color(0xFFB4A291), outlineVariant = Color(0xFFEBDFD2),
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
    outline = Color(0xFF7D6E61), outlineVariant = Color(0xFF3B3129),
    error = Color(0xFFF4B1AC), onError = Color(0xFF4A1512), errorContainer = Color(0xFF402624), onErrorContainer = Color(0xFFFBE1DF),
    inverseSurface = Color(0xFFF2E7DB), inverseOnSurface = Color(0xFF1D1814), inversePrimary = Color(0xFF8A6444),
)

/** The colour themes, by hue. Latte is the original palette above; the others turn its hue (same as the web). */
val COLOR_PRESETS = listOf("latte" to 27f, "sage" to 140f, "ocean" to 205f, "lavender" to 262f, "rose" to 345f, "matcha" to 78f)

/** The hue of a colours setting: a preset name, or "h:<0-359>" for a custom colour. */
fun colorHue(colors: String): Float? =
    COLOR_PRESETS.firstOrNull { it.first == colors }?.second
        ?: if (colors.startsWith("h:")) colors.removePrefix("h:").toFloatOrNull()?.coerceIn(0f, 359f) else null

private fun hsl(h: Float, s: Int, l: Int) = Color.hsl(((h % 360f) + 360f) % 360f, s / 100f, l / 100f)

/** A Material colour scheme with Latte's saturation and lightness turned to hue [h] (www/index.html paletteVars). */
private fun hueScheme(h: Float, dark: Boolean): ColorScheme = if (!dark) {
    val bg = hsl(h, 47, 94); val ink = hsl(h, 21, 24); val muted = hsl(h, 15, 47); val line = hsl(h, 39, 87)
    val soft = hsl(h, 48, 90)
    lightColorScheme(
        primary = hsl(h, 31, 55), onPrimary = Color.White, primaryContainer = soft, onPrimaryContainer = hsl(h, 34, 40),
        secondary = muted, onSecondary = Color.White, secondaryContainer = soft, onSecondaryContainer = ink,
        tertiary = Color(0xFF4C8A5D), onTertiary = Color.White, tertiaryContainer = Color(0xFFE4F2E7), onTertiaryContainer = Color(0xFF2F5D3B),
        background = bg, onBackground = ink, surface = bg, onSurface = ink, surfaceVariant = line, onSurfaceVariant = muted,
        surfaceContainerLowest = Color.White, surfaceContainerLow = hsl(h, 100, 98), surfaceContainer = hsl(h, 60, 96),
        surfaceContainerHigh = hsl(h, 40, 92), surfaceContainerHighest = hsl(h, 35, 89),
        outline = hsl(h, 15, 64), outlineVariant = line,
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
        outline = hsl(h, 12, 44), outlineVariant = line,
        error = Color(0xFFF4B1AC), onError = Color(0xFF4A1512), errorContainer = Color(0xFF402624), onErrorContainer = Color(0xFFFBE1DF),
        inverseSurface = ink, inverseOnSurface = bg, inversePrimary = hsl(h, 34, 40),
    )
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
fun appColorScheme(ctx: Context, colors: String, dark: Boolean): ColorScheme {
    val hue = colorHue(colors)
    return when {
        colors == "dynamic" && Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        hue != null && colors != "latte" -> hueScheme(hue, dark)
        dark -> LatteDark
        else -> LatteLight
    }
}

val LocalStateColors = staticCompositionLocalOf { StateLight }
val LocalDark = staticCompositionLocalOf { false }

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
fun AllowanceTheme(colors: String, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val scheme = appColorScheme(LocalContext.current, colors, dark)
    CompositionLocalProvider(LocalStateColors provides stateColors(dark), LocalDark provides dark) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography) {
            // Text and icons take this colour unless told otherwise. Without it they'd be black, even in dark mode.
            CompositionLocalProvider(LocalContentColor provides scheme.onSurface, content = content)
        }
    }
}
