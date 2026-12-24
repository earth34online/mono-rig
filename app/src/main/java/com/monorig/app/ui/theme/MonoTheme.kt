package com.monorig.app.ui.theme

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.monorig.app.domain.model.ThemeMode

@Immutable
data class MonoPalette(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val inverseBg: Color,
    val inverseText: Color,
    val error: Color,
    val warning: Color,
    val drop: Color,
    val rise: Color
)

private fun lightPalette(strictMono: Boolean) = MonoPalette(
    isDark = false,
    bg = Color(0xFFFFFFFF),
    surface = Color(0xFFFAFAFA),
    surfaceElevated = Color(0xFFF4F4F5),
    border = Color(0xFFE4E4E7),
    textPrimary = Color(0xFF09090B),
    textSecondary = Color(0xFF52525B),
    textMuted = Color(0xFFA1A1AA),
    inverseBg = Color(0xFF09090B),
    inverseText = Color(0xFFFFFFFF),
    error = if (strictMono) Color(0xFF09090B) else Color(0xFFB91C1C),
    warning = if (strictMono) Color(0xFF3F3F46) else Color(0xFFB45309),
    drop = if (strictMono) Color(0xFF09090B) else Color(0xFF15803D),
    rise = if (strictMono) Color(0xFF52525B) else Color(0xFFB91C1C)
)

private fun darkPalette(strictMono: Boolean) = MonoPalette(
    isDark = true,
    bg = Color(0xFF000000),
    surface = Color(0xFF0D0D0D),
    surfaceElevated = Color(0xFF171717),
    border = Color(0xFF262626),
    textPrimary = Color(0xFFFAFAFA),
    textSecondary = Color(0xFFA1A1AA),
    textMuted = Color(0xFF71717A),
    inverseBg = Color(0xFFFAFAFA),
    inverseText = Color(0xFF09090B),
    error = if (strictMono) Color(0xFFFAFAFA) else Color(0xFFF87171),
    warning = if (strictMono) Color(0xFFD4D4D8) else Color(0xFFFBBF24),
    drop = if (strictMono) Color(0xFFFAFAFA) else Color(0xFF4ADE80),
    rise = if (strictMono) Color(0xFFA1A1AA) else Color(0xFFF87171)
)

val LocalMonoPalette = staticCompositionLocalOf { lightPalette(false) }

val TabularNumberStyle = TextStyle(
    fontFeatureSettings = "tnum",
    fontWeight = FontWeight.Bold
)

private val MonoTypography = Typography(
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    bodySmall = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Normal, lineHeight = 15.sp),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.2.sp)
)

@Composable
fun MonoRigTheme(
    themeMode: ThemeMode,
    strictMonochrome: Boolean,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) darkPalette(strictMonochrome) else lightPalette(strictMonochrome)
    val colorScheme = if (useDark) {
        darkColorScheme(
            primary = palette.inverseBg,
            onPrimary = palette.inverseText,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error
        )
    } else {
        lightColorScheme(
            primary = palette.inverseBg,
            onPrimary = palette.inverseText,
            background = palette.bg,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.border,
            error = palette.error
        )
    }

    CompositionLocalProvider(LocalMonoPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MonoTypography,
            content = content
        )
    }
}
