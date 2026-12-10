package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ChessDarkColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = ObsidianBg,
    primaryContainer = Color(0xFF0A324D),
    onPrimaryContainer = Color(0xFFB8F2FF),
    secondary = ElectricPurple,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF2B1C54),
    onSecondaryContainer = Color(0xFFE2D4FF),
    tertiary = ClassBest,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = TextPrimaryDark,
    surface = DeepNavySurface,
    onSurface = TextPrimaryDark,
    surfaceVariant = NavySurfaceVariant,
    onSurfaceVariant = TextSecondaryDark,
    outline = OutlineDark,
    outlineVariant = Color(0xFF1D2842),
    error = ClassBlunder,
    onError = Color.White
)

private val ChessLightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD8F3FF),
    onPrimaryContainer = Color(0xFF002E45),
    secondary = SecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEDE4FF),
    onSecondaryContainer = Color(0xFF2A0F66),
    tertiary = Color(0xFF16A34A),
    onTertiary = Color.White,
    background = LightBg,
    onBackground = TextPrimaryLight,
    surface = LightSurface,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = TextSecondaryLight,
    outline = OutlineLight,
    outlineVariant = Color(0xFFE2E8F0),
    error = ClassBlunder,
    onError = Color.White
)

val ChessShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Immutable
data class ChessExtendedColors(
    val glassSurface: Color,
    val glassBorder: Color,
    val glassBorderSecondary: Color,
    val isDark: Boolean
)

val LocalChessColors = staticCompositionLocalOf {
    ChessExtendedColors(
        glassSurface = GlassCardDark,
        glassBorder = GlassBorderBlue,
        glassBorderSecondary = GlassBorderPurple,
        isDark = true
    )
}

@Composable
fun ChessAnalyzerTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ChessDarkColorScheme else ChessLightColorScheme
    val extendedColors = if (darkTheme) {
        ChessExtendedColors(
            glassSurface = GlassCardDark,
            glassBorder = GlassBorderBlue,
            glassBorderSecondary = GlassBorderPurple,
            isDark = true
        )
    } else {
        ChessExtendedColors(
            glassSurface = GlassCardLight,
            glassBorder = Color(0x550284C7),
            glassBorderSecondary = Color(0x557C3AED),
            isDark = false
        )
    }

    CompositionLocalProvider(LocalChessColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ChessTypography,
            shapes = ChessShapes,
            content = content
        )
    }
}
