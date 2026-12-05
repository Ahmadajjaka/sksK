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

@Immutable
data class MamoExtendedColors(
    val isDark: Boolean,
    val backgroundTop: Color,
    val backgroundBottom: Color,
    val glassSurface: Color,
    val glassSurfaceElevated: Color,
    val glassBorder: Color,
    val goldAccent: Color,
    val goldBright: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val DarkExtendedColors = MamoExtendedColors(
    isDark = true,
    backgroundTop = DarkNavy,
    backgroundBottom = Color(0xFF0A101B),
    glassSurface = MidnightBlue.copy(alpha = 0.72f),
    glassSurfaceElevated = DeepSlate.copy(alpha = 0.80f),
    glassBorder = ChampagneGold.copy(alpha = 0.34f),
    goldAccent = ChampagneGold,
    goldBright = BrightChampagne,
    success = EmeraldSuccess,
    warning = AmberWarning,
    danger = CrimsonUrgent,
    textPrimary = Ivory,
    textSecondary = SoftGray
)

private val LightExtendedColors = MamoExtendedColors(
    isDark = false,
    backgroundTop = Ivory,
    backgroundBottom = Color(0xFFEDE8DC),
    glassSurface = PureWhite.copy(alpha = 0.86f),
    glassSurfaceElevated = WarmIvorySurface.copy(alpha = 0.95f),
    glassBorder = ChampagneGold.copy(alpha = 0.45f),
    goldAccent = BronzeGold,
    goldBright = ChampagneGold,
    success = EmeraldMuted,
    warning = Color(0xFFB45309),
    danger = Color(0xFFDC2626),
    textPrimary = DarkNavy,
    textSecondary = MutedSlate
)

val LocalMamoColors = staticCompositionLocalOf { DarkExtendedColors }

private val MamoDarkColorScheme = darkColorScheme(
    primary = ChampagneGold,
    onPrimary = DarkNavy,
    primaryContainer = MidnightBlue,
    onPrimaryContainer = BrightChampagne,
    secondary = BrightChampagne,
    onSecondary = DarkNavy,
    secondaryContainer = DeepSlate,
    onSecondaryContainer = Ivory,
    tertiary = EmeraldSuccess,
    onTertiary = DarkNavy,
    background = DarkNavy,
    onBackground = Ivory,
    surface = MidnightBlue,
    onSurface = Ivory,
    surfaceVariant = DeepSlate,
    onSurfaceVariant = SoftGray,
    outline = ChampagneGold.copy(alpha = 0.38f),
    error = CrimsonUrgent,
    onError = PureWhite
)

private val MamoLightColorScheme = lightColorScheme(
    primary = BronzeGold,
    onPrimary = PureWhite,
    primaryContainer = Color(0xFFF2E6CE),
    onPrimaryContainer = DarkNavy,
    secondary = MidnightBlue,
    onSecondary = PureWhite,
    secondaryContainer = Color(0xFFE7E2D6),
    onSecondaryContainer = DarkNavy,
    tertiary = EmeraldMuted,
    onTertiary = PureWhite,
    background = Ivory,
    onBackground = DarkNavy,
    surface = PureWhite,
    onSurface = DarkNavy,
    surfaceVariant = Color(0xFFEFECE3),
    onSurfaceVariant = MutedSlate,
    outline = ChampagneGold.copy(alpha = 0.55f),
    error = Color(0xFFDC2626),
    onError = PureWhite
)

val MamoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MamoLifeTheme(
    darkTheme: Boolean = true,
    fontScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) MamoDarkColorScheme else MamoLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalMamoColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildMamoTypography(fontScale),
            shapes = MamoShapes,
            content = content
        )
    }
}
