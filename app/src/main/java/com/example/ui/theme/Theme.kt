package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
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
data class SemanticColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val leave: Color,
    val leaveContainer: Color,
    val onLeaveContainer: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val heroAccent: Color,
    val cardBorder: Color
)

private val LightSemanticColors = SemanticColors(
    success = EmeraldSuccess,
    successContainer = EmeraldBgLight,
    onSuccessContainer = EmeraldTextLight,
    warning = AmberGold,
    warningContainer = AmberBgLight,
    onWarningContainer = AmberTextLight,
    leave = IndigoLeave,
    leaveContainer = IndigoBgLight,
    onLeaveContainer = IndigoTextLight,
    dangerContainer = RoseBgLight,
    onDangerContainer = RoseTextLight,
    heroStart = TealPrimary,
    heroEnd = SlateDark,
    heroAccent = AmberGlow,
    cardBorder = SlateBorderLight
)

private val DarkSemanticColors = SemanticColors(
    success = Color(0xFF34D399),
    successContainer = EmeraldBgDark,
    onSuccessContainer = EmeraldTextDark,
    warning = AmberGlow,
    warningContainer = AmberBgDark,
    onWarningContainer = AmberTextDark,
    leave = Color(0xFF818CF8),
    leaveContainer = IndigoBgDark,
    onLeaveContainer = IndigoTextDark,
    dangerContainer = RoseBgDark,
    onDangerContainer = RoseTextDark,
    heroStart = Color(0xFF115E59),
    heroEnd = Color(0xFF0B1120),
    heroAccent = AmberGlow,
    cardBorder = SlateBorderDark
)

val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealLightContainer,
    onPrimaryContainer = TealOnLightContainer,
    secondary = AmberGold,
    onSecondary = Color.White,
    secondaryContainer = AmberBgLight,
    onSecondaryContainer = AmberTextLight,
    tertiary = IndigoLeave,
    onTertiary = Color.White,
    tertiaryContainer = IndigoBgLight,
    onTertiaryContainer = IndigoTextLight,
    background = SlateBgLight,
    onBackground = SlateTextLight,
    surface = SlateCardLight,
    onSurface = SlateTextLight,
    surfaceVariant = Color(0xFFEBF0F4),
    onSurfaceVariant = SlateMutedLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE8EEF3),
    surfaceContainerHighest = Color(0xFFDFE7EE),
    outline = Color(0xFFCBD5E1),
    outlineVariant = SlateBorderLight,
    error = RoseDanger,
    onError = Color.White,
    errorContainer = RoseBgLight,
    onErrorContainer = RoseTextLight
)

private val DarkColorScheme = darkColorScheme(
    primary = TealBright,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = TealDarkContainer,
    onPrimaryContainer = Color(0xFF5EEAD4),
    secondary = AmberGlow,
    onSecondary = Color(0xFF451A03),
    secondaryContainer = AmberBgDark,
    onSecondaryContainer = AmberTextDark,
    tertiary = Color(0xFF818CF8),
    onTertiary = Color(0xFF1E1B4B),
    tertiaryContainer = IndigoBgDark,
    onTertiaryContainer = IndigoTextDark,
    background = SlateSurfaceDark,
    onBackground = Color(0xFFF8FAFC),
    surface = SlateCardDark,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF273449),
    onSurfaceVariant = SlateMutedDark,
    surfaceContainerLowest = Color(0xFF0B1120),
    surfaceContainerLow = Color(0xFF151F32),
    surfaceContainer = SlateCardDark,
    surfaceContainerHigh = Color(0xFF263348),
    surfaceContainerHighest = Color(0xFF334155),
    outline = Color(0xFF475569),
    outlineVariant = SlateBorderDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = RoseBgDark,
    onErrorContainer = RoseTextDark
)

val AppShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object AppTheme {
    val semantic: SemanticColors
        @Composable get() = LocalSemanticColors.current
}

@Composable
fun MyToolsProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
