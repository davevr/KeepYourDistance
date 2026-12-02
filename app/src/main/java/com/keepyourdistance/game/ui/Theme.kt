package com.keepyourdistance.game.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** App palette. Restrained: warm paper, ink, one accent. Colour is reserved for the numbers. */
data class KydColors(
    val dark: Boolean,
    val bg: Color,
    val surface: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val cellEmpty: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val gold: Color,
    val good: Color,
)

val LightColors = KydColors(
    dark = false,
    bg = Color(0xFFF6F3EC), surface = Color(0xFFFFFFFF), ink = Color(0xFF1D2430), muted = Color(0xFF6C7380),
    line = Color(0xFFE2DDD2), cellEmpty = Color(0xFFE9E4D9), accent = Color(0xFF2E5C8A), onAccent = Color.White,
    danger = Color(0xFFC8402F), gold = Color(0xFFD99A1E), good = Color(0xFF2F8F63),
)
val DarkColors = KydColors(
    dark = true,
    bg = Color(0xFF13161B), surface = Color(0xFF1C2028), ink = Color(0xFFECEEF2), muted = Color(0xFF99A1AE),
    line = Color(0xFF2B313B), cellEmpty = Color(0xFF242932), accent = Color(0xFF8DB9E8), onAccent = Color(0xFF10202F),
    danger = Color(0xFFF0806E), gold = Color(0xFFF2B84B), good = Color(0xFF6CC6A1),
)

val LocalKyd = staticCompositionLocalOf { LightColors }
val LocalNumberColors = staticCompositionLocalOf { NumberColors(false, false) }

val Serif = FontFamily.Serif

/**
 * Every number has one consistent colour. 1 is deliberately quiet (it covers about half of any good
 * board), higher numbers are more vivid. The digit is always drawn, so colour is never the only cue.
 */
class NumberColors(private val dark: Boolean, private val colorBlind: Boolean) {
    private val standard = longArrayOf(
        0xFFD5DBE5, // 1  cool grey
        0xFF7FB7E6, // 2  sky
        0xFFF2B84B, // 3  amber
        0xFF6CC6A1, // 4  mint
        0xFFEE7F6D, // 5  coral
        0xFFA68AE0, // 6  violet
        0xFF4FB8C4, // 7  teal
        0xFFF08FB3, // 8  pink
        0xFFB5C94F, // 9  lime
        0xFFE0915A, // 10 clay
        0xFF6F8FE8, // 11 indigo
        0xFFC97FD0, // 12 orchid
        0xFF58B36B, // 13 green
        0xFF9AA5B8, // 14 slate
        0xFFE06C8C, // 15 rose
        0xFFCDB96A, // 16 sand
    )

    // Okabe–Ito colour-blind-safe set, extended with light/dark variants that differ in lightness.
    private val safe = longArrayOf(
        0xFFD9D9D9, 0xFF56B4E9, 0xFFE69F00, 0xFF009E73, 0xFFD55E00, 0xFFCC79A7, 0xFFF0E442, 0xFF0072B2,
        0xFF8C8C8C, 0xFFA6D8F5, 0xFFF5CF7A, 0xFF66C9AD, 0xFFEB9A66, 0xFFE6B5D0, 0xFFF8F1A0, 0xFF5FA8D6,
    )

    fun tile(value: Int): Color {
        val table = if (colorBlind) safe else standard
        val base = Color(table[(value - 1).mod(table.size)])
        val cycled = if (value > table.size) lerp(base, Color.Black, 0.25f) else base
        return if (dark && value == 1 && !colorBlind) Color(0xFF3B4453)
        else if (dark) lerp(cycled, Color.Black, 0.08f) else cycled
    }

    fun onTile(value: Int): Color = if (tile(value).luminance() > 0.36f) Color(0xFF18202B) else Color(0xFFF4F6F9)

    /** A stronger version of the tile colour for outlines and rings. */
    fun strong(value: Int): Color {
        val t = tile(value)
        return if (dark) lerp(t, Color.White, 0.25f) else lerp(t, Color.Black, 0.38f)
    }

    private fun lerp(a: Color, b: Color, f: Float) = androidx.compose.ui.graphics.lerp(a, b, f)
}

@Composable
fun KydTheme(themeMode: Int, colorBlind: Boolean, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        1 -> false
        2 -> true
        else -> isSystemInDarkTheme()
    }
    val c = if (dark) DarkColors else LightColors
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.cellEmpty, onSurfaceVariant = c.muted,
        outline = c.line, error = c.danger, surfaceContainerHigh = c.surface, surfaceContainer = c.surface,
        surfaceContainerLow = c.surface, secondaryContainer = c.cellEmpty, onSecondaryContainer = c.ink,
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, background = c.bg, onBackground = c.ink,
        surface = c.surface, onSurface = c.ink, surfaceVariant = c.cellEmpty, onSurfaceVariant = c.muted,
        outline = c.line, error = c.danger, surfaceContainerHigh = c.surface, surfaceContainer = c.surface,
        surfaceContainerLow = c.surface, secondaryContainer = c.cellEmpty, onSecondaryContainer = c.ink,
    )
    val base = Typography()
    val typography = base.copy(
        displaySmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 34.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 32.sp),
        headlineSmall = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
        titleLarge = TextStyle(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 26.sp),
        titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
        labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.8.sp),
    )
    CompositionLocalProvider(LocalKyd provides c, LocalNumberColors provides NumberColors(dark, colorBlind)) {
        MaterialTheme(colorScheme = scheme, typography = typography, content = content)
    }
}
