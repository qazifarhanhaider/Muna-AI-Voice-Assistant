package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MunaDarkColorScheme = darkColorScheme(
    primary = NeonViolet,
    onPrimary = TextPrimary,
    primaryContainer = MidnightIndigo,
    onPrimaryContainer = BrightViolet,
    secondary = ElectricBlue,
    onSecondary = ObsidianVoid,
    secondaryContainer = DeepCosmicPurple,
    onSecondaryContainer = ElectricBlue,
    tertiary = MagentaGlow,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextPrimary,
    surface = DeepCosmicPurple,
    onSurface = TextPrimary,
    surfaceVariant = GlassSurface,
    onSurfaceVariant = TextSecondary,
    outline = GlassBorder,
    error = CoralError,
    onError = ObsidianVoid
)

val MunaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

@Composable
fun MunaAiTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MunaDarkColorScheme,
        typography = MunaTypography,
        shapes = MunaShapes,
        content = content
    )
}
