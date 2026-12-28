package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.AppFontStyle
import com.example.data.model.AppMotionLevel

@Immutable
data class GlassTokens(
    val isDark: Boolean,
    val enableBlur: Boolean,
    val cardSurface: Color,
    val cardBorderTop: Color,
    val cardBorderBottom: Color,
    val pillBarBackground: Color,
    val pillBarBorder: Color,
    val pillCapsuleFill: Color,
    val pillCapsuleBorder: Color,
    val pillActiveContent: Color,
    val pillInactiveContent: Color,
    val divider: Color,
    val orbTop: Color,
    val orbMid: Color,
    val orbBottom: Color,
    val accent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cardBorderBrush: Brush = Brush.linearGradient(listOf(cardBorderTop, cardBorderBottom)),
    val capsuleRestFillBrush: Brush = Brush.verticalGradient(listOf(pillCapsuleFill, Color.Transparent, pillCapsuleFill)),
    val capsuleRestBorderBrush: Brush = Brush.verticalGradient(
        listOf(pillCapsuleBorder, Color(0x38FFFFFF), pillCapsuleBorder.copy(alpha = 0.78f))
    )
)

private val LightGlassTokens = GlassTokens(
    isDark = false,
    enableBlur = true,
    cardSurface = LightGlassSurface,
    cardBorderTop = LightGlassBorderTop,
    cardBorderBottom = LightGlassBorderBottom,
    pillBarBackground = Color(0xBD8592A8),
    pillBarBorder = Color(0x66FFFFFF),
    pillCapsuleFill = Color(0x1CFFFFFF),
    pillCapsuleBorder = Color(0xC8FFFFFF),
    pillActiveContent = Color(0xFFFFFFFF),
    pillInactiveContent = Color(0xDDF4F7FF),
    divider = LightDivider,
    orbTop = LightOrbTop,
    orbMid = LightOrbMid,
    orbBottom = LightOrbBottom,
    accent = KgBlue,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary
)

private val DarkGlassTokens = GlassTokens(
    isDark = true,
    enableBlur = true,
    cardSurface = DarkGlassSurface,
    cardBorderTop = DarkGlassBorderTop,
    cardBorderBottom = DarkGlassBorderBottom,
    pillBarBackground = Color(0xCC1B243B),
    pillBarBorder = Color(0x36FFFFFF),
    pillCapsuleFill = Color(0x18FFFFFF),
    pillCapsuleBorder = Color(0xB8FFFFFF),
    pillActiveContent = Color(0xFFFFFFFF),
    pillInactiveContent = Color(0xB8D0DBF0),
    divider = DarkDivider,
    orbTop = DarkOrbTop,
    orbMid = DarkOrbMid,
    orbBottom = DarkOrbBottom,
    accent = KgBlueDarkMode,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary
)

val LocalGlassTokens = staticCompositionLocalOf { LightGlassTokens }

private val KgLightColorScheme = lightColorScheme(
    primary = KgBlue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7FF),
    onPrimaryContainer = Color(0xFF0A2463),
    secondary = CatPurple,
    onSecondary = Color.White,
    background = LightOrbMid,
    onBackground = LightTextPrimary,
    surface = Color(0xFFF6F8FE),
    onSurface = LightTextPrimary,
    surfaceVariant = Color(0xFFE7ECF7),
    onSurfaceVariant = LightTextSecondary,
    error = CatRed,
    onError = Color.White
)

private val KgDarkColorScheme = darkColorScheme(
    primary = KgBlueDarkMode,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1A2F66),
    onPrimaryContainer = Color(0xFFD8E4FF),
    secondary = Color(0xFFB388FF),
    onSecondary = Color(0xFF1C0C3E),
    background = DarkOrbMid,
    onBackground = DarkTextPrimary,
    surface = Color(0xFF121A30),
    onSurface = DarkTextPrimary,
    surfaceVariant = Color(0xFF1E2945),
    onSurfaceVariant = DarkTextSecondary,
    error = Color(0xFFFF6B6B),
    onError = Color.White
)

private val KgShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KgManagerTheme(
    darkTheme: Boolean,
    enableGlassBlur: Boolean,
    fontStyle: AppFontStyle,
    motionLevel: AppMotionLevel = AppMotionLevel.LUXURY,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) KgDarkColorScheme else KgLightColorScheme
    val glassTokens = remember(darkTheme, enableGlassBlur) {
        val baseTokens = if (darkTheme) DarkGlassTokens else LightGlassTokens
        baseTokens.copy(
            enableBlur = enableGlassBlur,
            cardSurface = if (enableGlassBlur) {
                baseTokens.cardSurface
            } else {
                if (darkTheme) DarkGlassSurfaceSolid else LightGlassSurfaceSolid
            }
        )
    }
    val typography = remember(fontStyle) { buildKgTypography(fontStyle) }

    CompositionLocalProvider(
        LocalGlassTokens provides glassTokens,
        LocalMotionLevel provides motionLevel
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = KgShapes,
            content = content
        )
    }
}
