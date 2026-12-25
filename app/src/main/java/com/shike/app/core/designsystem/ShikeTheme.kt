package com.shike.app.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

@Immutable
data class ShikeColors(
    val canvas: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val hairline: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentSage: Color,
    val accentSageSoft: Color,
    val accentAmber: Color,
    val accentAmberSoft: Color,
    val accentVault: Color,
    val accentVaultSoft: Color,
    val danger: Color,
    val isDark: Boolean,
)

val LightShikeColors = ShikeColors(
    canvas = Color(0xFFFBF9F5),
    surface = Color(0xFFF4EFE6),
    surfaceElevated = Color(0xFFFDFBF7),
    hairline = Color(0xFFE7E0D3),
    textPrimary = Color(0xFF2C2925),
    textSecondary = Color(0xFF7A7368),
    textTertiary = Color(0xFFA79F93),
    accentSage = Color(0xFF6B8370),
    accentSageSoft = Color(0xFFE9EFEA),
    accentAmber = Color(0xFFB88652),
    accentAmberSoft = Color(0xFFF5ECE0),
    accentVault = Color(0xFF6E6578),
    accentVaultSoft = Color(0xFFEEEBF2),
    danger = Color(0xFFB65A4F),
    isDark = false,
)

val ParchmentShikeColors = ShikeColors(
    canvas = Color(0xFFF6EFE2),
    surface = Color(0xFFECE2CE),
    surfaceElevated = Color(0xFFFAF4E8),
    hairline = Color(0xFFDCD0BA),
    textPrimary = Color(0xFF2B241C),
    textSecondary = Color(0xFF716556),
    textTertiary = Color(0xFF9E907E),
    accentSage = Color(0xFF5D7663),
    accentSageSoft = Color(0xFFE1E8DF),
    accentAmber = Color(0xFFA8743E),
    accentAmberSoft = Color(0xFFEFE2CE),
    accentVault = Color(0xFF665C71),
    accentVaultSoft = Color(0xFFE7E1EC),
    danger = Color(0xFFA94F44),
    isDark = false,
)

val DarkShikeColors = ShikeColors(
    canvas = Color(0xFF1A1816),
    surface = Color(0xFF24211E),
    surfaceElevated = Color(0xFF2C2824),
    hairline = Color(0xFF36312C),
    textPrimary = Color(0xFFEBE5DB),
    textSecondary = Color(0xFF9E968A),
    textTertiary = Color(0xFF6E675E),
    accentSage = Color(0xFF849F8A),
    accentSageSoft = Color(0xFF253028),
    accentAmber = Color(0xFFCCA06E),
    accentAmberSoft = Color(0xFF33291F),
    accentVault = Color(0xFF9A90A6),
    accentVaultSoft = Color(0xFF2B2730),
    danger = Color(0xFFD47A6F),
    isDark = true,
)

val LocalShikeColors = staticCompositionLocalOf { LightShikeColors }

val ShikeTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = 0.5.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.3.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 26.sp,
        letterSpacing = 0.2.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.15.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.3.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.3.sp,
    ),
)

@Composable
fun ShikeTheme(
    themePreference: String = "SYSTEM",
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val shikeColors = when (themePreference) {
        "PAPER_LIGHT" -> LightShikeColors
        "PARCHMENT" -> ParchmentShikeColors
        "DARK_INK" -> DarkShikeColors
        else -> if (darkTheme) DarkShikeColors else LightShikeColors
    }
    val useDark = shikeColors.isDark
    val materialScheme = if (useDark) {
        darkColorScheme(
            primary = shikeColors.accentSage,
            onPrimary = Color(0xFF141815),
            secondary = shikeColors.accentAmber,
            background = shikeColors.canvas,
            onBackground = shikeColors.textPrimary,
            surface = shikeColors.surface,
            onSurface = shikeColors.textPrimary,
            surfaceVariant = shikeColors.surfaceElevated,
            onSurfaceVariant = shikeColors.textSecondary,
            outline = shikeColors.hairline,
            error = shikeColors.danger,
        )
    } else {
        lightColorScheme(
            primary = shikeColors.accentSage,
            onPrimary = Color(0xFFFBF9F5),
            secondary = shikeColors.accentAmber,
            background = shikeColors.canvas,
            onBackground = shikeColors.textPrimary,
            surface = shikeColors.surface,
            onSurface = shikeColors.textPrimary,
            surfaceVariant = shikeColors.surfaceElevated,
            onSurfaceVariant = shikeColors.textSecondary,
            outline = shikeColors.hairline,
            error = shikeColors.danger,
        )
    }

    CompositionLocalProvider(LocalShikeColors provides shikeColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = ShikeTypography,
            content = content,
        )
    }
}

object Shike {
    val colors: ShikeColors
        @Composable get() = LocalShikeColors.current
}
