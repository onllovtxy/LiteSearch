package com.litesearch.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.litesearch.app.data.AppThemePreset
import com.litesearch.app.data.UiStylePreset

private val LightColors = lightColorScheme(
    primary = Color(0xFF16171A),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF525866),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F6F8),
    onBackground = Color(0xFF141518),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF141518),
    surfaceVariant = Color(0xFFEEEEF1),
    onSurfaceVariant = Color(0xFF646975),
    outline = Color(0xFFE4E5EA),
    outlineVariant = Color(0xFFECEEF2),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFF3F4F6),
    onPrimary = Color(0xFF111215),
    secondary = Color(0xFFA1A7B3),
    onSecondary = Color(0xFF111215),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF17191E),
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF23262E),
    onSurfaceVariant = Color(0xFF9AA1AE),
    outline = Color(0xFF2A2E37),
    outlineVariant = Color(0xFF22252D),
    error = Color(0xFFF87171),
    onError = Color(0xFF111215)
)

private val MinimalTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        fontWeight = FontWeight.Normal,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun LiteSearchTheme(
    themePreset: AppThemePreset = AppThemePreset.MINIMAL,
    uiStyle: UiStylePreset = UiStylePreset.NATIVE,
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = when (themePreset) {
        AppThemePreset.MINIMAL -> if (darkTheme) DarkColors else LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = MinimalTypography,
        content = content
    )
}
