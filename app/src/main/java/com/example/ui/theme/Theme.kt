package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val OmegaDarkColorScheme = darkColorScheme(
    primary = ElectricLime,
    onPrimary = ObsidianBg,
    primaryContainer = ElectricLimeDim,
    onPrimaryContainer = ElectricLime,
    secondary = PlatinumText,
    onSecondary = ObsidianBg,
    secondaryContainer = GraphiteCard,
    onSecondaryContainer = CrispText,
    tertiary = EmeraldProfit,
    onTertiary = ObsidianBg,
    tertiaryContainer = EmeraldDim,
    onTertiaryContainer = EmeraldProfit,
    error = RoseRisk,
    onError = CrispText,
    errorContainer = RoseDim,
    onErrorContainer = RoseRisk,
    background = ObsidianBg,
    onBackground = CrispText,
    surface = GraphiteSurface,
    onSurface = CrispText,
    surfaceVariant = GraphiteCard,
    onSurfaceVariant = PlatinumText,
    outline = GraphiteBorder,
    outlineVariant = GraphiteElevated,
)

private val OmegaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun OmegaPrimeTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = OmegaDarkColorScheme,
        typography = Typography,
        shapes = OmegaShapes,
        content = content,
    )
}
