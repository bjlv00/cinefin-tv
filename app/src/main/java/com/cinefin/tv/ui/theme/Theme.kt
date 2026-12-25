package com.cinefin.tv.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Nocturnal cinema palette designed for dark living-room viewing:
 * low luminance, zero neon glare, soft warm parchment text, and muted
 * champagne-gold focus highlights that stand out gently without dazzling.
 */
object CinefinColors {
    val Background = Color(0xFF060608)
    val Surface = Color(0xFF0D0E12)
    val SurfaceElevated = Color(0xFF15171D)
    val SurfaceHighlight = Color(0xFF1E2028)
    val Border = Color(0xFF262830)

    // Warm muted champagne-amber accent (low blue light, night-friendly)
    val Accent = Color(0xFFC4A26F)
    val AccentFocus = Color(0xFFDEC08F)
    val AccentDim = Color(0xFF8F754E)
    val AccentSoft = Color(0x24C4A26F)
    val AccentGlow = Color(0x40C4A26F)

    // Warm parchment text (avoids harsh pure-white bloom at night)
    val TextPrimary = Color(0xFFDCD6CB)
    val TextSecondary = Color(0xFF948E84)
    val TextMuted = Color(0xFF635F58)
    val TextOnAccent = Color(0xFF120F0A)

    val Danger = Color(0xFFC46468)
    val Gold = Color(0xFFC8A55C)
}

private val CinefinColorScheme = darkColorScheme(
    primary = CinefinColors.Accent,
    onPrimary = CinefinColors.TextOnAccent,
    secondary = CinefinColors.AccentDim,
    onSecondary = CinefinColors.TextOnAccent,
    background = CinefinColors.Background,
    onBackground = CinefinColors.TextPrimary,
    surface = CinefinColors.Surface,
    onSurface = CinefinColors.TextPrimary,
    surfaceVariant = CinefinColors.SurfaceElevated,
    onSurfaceVariant = CinefinColors.TextSecondary,
    error = CinefinColors.Danger,
    onError = CinefinColors.TextPrimary,
    outline = CinefinColors.Border
)

val CinefinTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.8).sp,
        color = CinefinColors.TextPrimary
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.4).sp,
        color = CinefinColors.TextPrimary
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        color = CinefinColors.TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = CinefinColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        color = CinefinColors.TextPrimary
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = CinefinColors.TextSecondary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = CinefinColors.TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp,
        color = CinefinColors.TextPrimary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
        color = CinefinColors.TextSecondary
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        letterSpacing = 1.2.sp,
        color = CinefinColors.Accent
    )
)

@Composable
fun CinefinTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CinefinColorScheme,
        typography = CinefinTypography,
        content = content
    )
}
