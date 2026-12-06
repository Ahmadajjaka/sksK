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
    val primaryButtonBg: Color,
    val primaryButtonFg: Color,
    val softMintBg: Color,
    val ringSecondaryAccent: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val textPrimary: Color,
    val textSecondary: Color
)

private val DarkExtendedColors = MamoExtendedColors(
    isDark = true,
    backgroundTop = CosmicSpaceTop,
    backgroundBottom = CosmicSpaceBottom,
    glassSurface = Color(0xB8132040),
    glassSurfaceElevated = Color(0xD81A2A52),
    glassBorder = CyanMintAccent.copy(alpha = 0.28f),
    goldAccent = LavenderBlueAccent,
    goldBright = CyanMintAccent,
    primaryButtonBg = CyanMintAccent,
    primaryButtonFg = Color(0xFF061B1A),
    softMintBg = Color(0x283BE3BF),
    ringSecondaryAccent = LavenderBlueAccent,
    success = CyanMintAccent,
    warning = AmberWarning,
    danger = CrimsonUrgent,
    textPrimary = CosmicTextPrimary,
    textSecondary = CosmicTextSecondary
)

private val LightExtendedColors = MamoExtendedColors(
    isDark = false,
    backgroundTop = BotanicalIvoryTop,
    backgroundBottom = BotanicalIvoryBottom,
    glassSurface = BotanicalCardWhite.copy(alpha = 0.94f),
    glassSurfaceElevated = BotanicalCardElevated,
    glassBorder = EmeraldBorderTint,
    goldAccent = EmeraldPrimary,
    goldBright = EmeraldPrimary,
    primaryButtonBg = EmeraldPrimary,
    primaryButtonFg = PureWhite,
    softMintBg = SoftMintSurface,
    ringSecondaryAccent = EmeraldVibrant,
    success = EmeraldSuccess,
    warning = Color(0xFFD97706),
    danger = Color(0xFFDC2626),
    textPrimary = CharcoalForest,
    textSecondary = SageMuted
)

val DeepEmeraldSplashColors = MamoExtendedColors(
    isDark = true,
    backgroundTop = Color(0xFF0B3C31),
    backgroundBottom = EmeraldSplashBottom,
    glassSurface = Color(0x66124A3E),
    glassSurfaceElevated = Color(0x88155547),
    glassBorder = EmeraldMintBright.copy(alpha = 0.35f),
    goldAccent = EmeraldMintBright,
    goldBright = EmeraldMintBright,
    primaryButtonBg = EmeraldPrimary,
    primaryButtonFg = PureWhite,
    softMintBg = Color(0x3356D8B4),
    ringSecondaryAccent = EmeraldVibrant,
    success = EmeraldMintBright,
    warning = AmberWarning,
    danger = Color(0xFFFCA5A5),
    textPrimary = Color(0xFFF4FBF8),
    textSecondary = Color(0xFFB3D5CA)
)

val LocalMamoColors = staticCompositionLocalOf { LightExtendedColors }

private val MamoDarkColorScheme = darkColorScheme(
    primary = CyanMintAccent,
    onPrimary = Color(0xFF071A19),
    primaryContainer = Color(0xFF183059),
    onPrimaryContainer = CyanMintAccent,
    secondary = LavenderBlueAccent,
    onSecondary = CosmicSpaceTop,
    secondaryContainer = Color(0xFF1D2C52),
    onSecondaryContainer = CosmicTextPrimary,
    tertiary = CyanMintAccent,
    onTertiary = CosmicSpaceTop,
    background = CosmicSpaceTop,
    onBackground = CosmicTextPrimary,
    surface = Color(0xFF121E3D),
    onSurface = CosmicTextPrimary,
    surfaceVariant = Color(0xFF19284F),
    onSurfaceVariant = CosmicTextSecondary,
    outline = CyanMintAccent.copy(alpha = 0.35f),
    error = CrimsonUrgent,
    onError = PureWhite
)

private val MamoLightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = PureWhite,
    primaryContainer = SoftMintSurface,
    onPrimaryContainer = EmeraldDeep,
    secondary = EmeraldVibrant,
    onSecondary = PureWhite,
    secondaryContainer = SoftMintChip,
    onSecondaryContainer = CharcoalForest,
    tertiary = EmeraldPrimary,
    onTertiary = PureWhite,
    background = BotanicalIvoryTop,
    onBackground = CharcoalForest,
    surface = BotanicalCardElevated,
    onSurface = CharcoalForest,
    surfaceVariant = SoftMintSurface,
    onSurfaceVariant = SageMuted,
    outline = EmeraldBorderTint,
    error = Color(0xFFDC2626),
    onError = PureWhite
)

val MamoShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun MamoLifeTheme(
    darkTheme: Boolean = false,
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
