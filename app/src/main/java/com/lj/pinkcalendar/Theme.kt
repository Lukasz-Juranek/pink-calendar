package com.lj.pinkcalendar

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/** [bar] is the strong band behind the status bar, [head] the light bars, [body] the page with [flower]s on it. */
data class Palette(
    @StringRes val name: Int, val bar: Color, val head: Color, val body: Color, val flower: Color, val accent: Color,
)

val Palettes = listOf(
    Palette(R.string.palette_pink, Color(0xFFE0939D), Color(0xFFF9E8EC), Color(0xFFE9C7CC), Color(0xFFE2AFB7), Color(0xFFCF4A64)),
    Palette(R.string.palette_lavender, Color(0xFFB49AD0), Color(0xFFF1EAF8), Color(0xFFD9CBE8), Color(0xFFC5B0DC), Color(0xFF7E4FA8)),
    Palette(R.string.palette_peach, Color(0xFFEBA988), Color(0xFFFDEEE6), Color(0xFFF3D3C3), Color(0xFFEBBCA5), Color(0xFFC2532F)),
    Palette(R.string.palette_mint, Color(0xFF86BBAE), Color(0xFFE6F3F0), Color(0xFFC2DFD8), Color(0xFFA5CEC4), Color(0xFF2F7D6C)),
)

val LocalPalette = staticCompositionLocalOf { Palettes[0] }

// The same in every palette, because these colours carry meaning.
val PeriodRed = Color(0xFFE38977)
val PeriodLight = Color(0xFFF0AEA2)
val PeriodHeavy = Color(0xFFD3695A)
val DotRed = Color(0xFFE16671)
val Violet = Color(0xFF7B4A98)
val RingViolet = Color(0xFFA172B0)
val HeartPink = Color(0xFFD9359A)
val TemperatureYellow = Color(0xFFFFE9A8)
val Ink = Color(0xFF423C42)
val InkSoft = Color(0xFF756B73)
val CycleDayInk = Color(0xFFA62A4B)
val Track = Color(0xFFE4E9ED)
val Hairline = Color(0xFFE7E1E5)

val BannerStart = Color(0xFFC9C3E6)
val BannerEnd = Color(0xFF93AEDC)

// Checked for colour-blind separation and contrast on white.
val ChartRed = Color(0xFFD9536A)
val ChartViolet = Color(0xFF8A5BB0)

// Plain texts set their own size, so the default style must not force a line height on them.
private val Type = Typography().run { copy(bodyLarge = bodyLarge.copy(letterSpacing = 0.sp, lineHeight = TextUnit.Unspecified)) }

/** For drawings with text inside, which have no room to grow with the phone's font size. */
@Composable
fun FixedText(max: Float = 1f, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density, minOf(d.fontScale, max)), content = content)
}

@Composable
fun CalendarTheme(palette: Int, content: @Composable () -> Unit) {
    val p = Palettes.getOrElse(palette) { Palettes[0] }
    val scheme = lightColorScheme(
        primary = p.accent, onPrimary = Color.White,
        primaryContainer = p.bar, onPrimaryContainer = Ink,
        secondary = p.accent, onSecondary = Color.White,
        secondaryContainer = p.body, onSecondaryContainer = Ink,
        background = Color.White, onBackground = Ink,
        surface = Color.White, onSurface = Ink, onSurfaceVariant = InkSoft,
        surfaceVariant = p.head, surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
        surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = p.head,
        outline = Color(0xFF8D8189), outlineVariant = Hairline, surfaceTint = Color.White,
    )
    CompositionLocalProvider(LocalPalette provides p) { MaterialTheme(scheme, typography = Type, content = content) }
}
