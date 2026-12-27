package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val SuperSnakeColorScheme = darkColorScheme(
    primary = JadePrimary,
    onPrimary = ForestObsidian,
    primaryContainer = JadeDark,
    onPrimaryContainer = IvoryText,
    secondary = AmberGold,
    onSecondary = ForestObsidian,
    secondaryContainer = AmberDeep,
    onSecondaryContainer = IvoryText,
    tertiary = GlacialCyan,
    onTertiary = ForestObsidian,
    tertiaryContainer = GlacialDeep,
    onTertiaryContainer = IvoryText,
    error = TerracottaCoral,
    onError = IvoryText,
    errorContainer = CoralDark,
    onErrorContainer = IvoryText,
    background = ForestObsidian,
    onBackground = IvoryText,
    surface = ForestDeep,
    onSurface = IvoryText,
    surfaceVariant = ForestSurface,
    onSurfaceVariant = IvoryMuted,
    surfaceContainerHigh = ForestSurfaceHigh,
    outline = ForestOutline
)

private val SuperSnakeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun SuperSnakeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SuperSnakeColorScheme,
        typography = SuperSnakeTypography,
        shapes = SuperSnakeShapes,
        content = content
    )
}
