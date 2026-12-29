package com.vijay.aiphone.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object VijayColors {
    val NavyBackground = Color(0xFF070C1A)
    val NavySurface = Color(0xFF0E162B)
    val NavySurfaceElevated = Color(0xFF15203C)
    val NavyBorder = Color(0xFF233258)

    val ElectricBlue = Color(0xFF3B82F6)
    val ElectricBlueSoft = Color(0xFF60A5FA)
    val VioletAccent = Color(0xFF8B5CF6)
    val CyanGlow = Color(0xFF22D3EE)

    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)

    val Success = Color(0xFF22C55E)
    val Warning = Color(0xFFF59E0B)
    val Danger = Color(0xFFEF4444)
    val Info = Color(0xFF38BDF8)
}

private val VijayDarkColorScheme = darkColorScheme(
    primary = VijayColors.ElectricBlue,
    onPrimary = Color.White,
    secondary = VijayColors.VioletAccent,
    onSecondary = Color.White,
    tertiary = VijayColors.CyanGlow,
    background = VijayColors.NavyBackground,
    onBackground = VijayColors.TextPrimary,
    surface = VijayColors.NavySurface,
    onSurface = VijayColors.TextPrimary,
    surfaceVariant = VijayColors.NavySurfaceElevated,
    onSurfaceVariant = VijayColors.TextSecondary,
    outline = VijayColors.NavyBorder,
    error = VijayColors.Danger,
    onError = Color.White,
)

private val VijayTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun VijayAiPhoneTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VijayDarkColorScheme,
        typography = VijayTypography,
        content = content,
    )
}
