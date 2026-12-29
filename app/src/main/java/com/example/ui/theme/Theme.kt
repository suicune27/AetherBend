package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AetherColorScheme = darkColorScheme(
    primary = AetherGold,
    onPrimary = ObsidianVoid,
    primaryContainer = BasaltSurfaceElevated,
    onPrimaryContainer = AetherGoldBright,
    secondary = WaterPrimary,
    onSecondary = ObsidianVoid,
    secondaryContainer = WaterContainer,
    onSecondaryContainer = WaterGlow,
    tertiary = FirePrimary,
    onTertiary = TextPrimary,
    tertiaryContainer = FireContainer,
    onTertiaryContainer = FireGlow,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = BasaltSurface,
    onSurface = TextPrimary,
    surfaceVariant = BasaltSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StoneBorder,
    outlineVariant = BasaltSurfaceElevated,
    error = ErrorCoral,
    onError = ObsidianVoid,
)

private val AetherShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun AetherbendTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = AetherColorScheme,
        typography = Typography,
        shapes = AetherShapes,
        content = content,
    )
}
