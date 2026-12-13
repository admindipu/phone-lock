package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val MobiDarkColorScheme = darkColorScheme(
    primary = MetallicGold,
    onPrimary = ObsidianBlack,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = BrushedGoldLight,
    secondary = SilverSecondary,
    onSecondary = ObsidianBlack,
    secondaryContainer = ElevatedCarbon,
    onSecondaryContainer = IvoryPrimary,
    tertiary = CobaltInfo,
    onTertiary = ObsidianBlack,
    tertiaryContainer = CobaltSurface,
    onTertiaryContainer = IvoryPrimary,
    background = ObsidianBlack,
    onBackground = IvoryPrimary,
    surface = MatteCharcoal,
    onSurface = IvoryPrimary,
    surfaceVariant = GraphiteSurface,
    onSurfaceVariant = SilverSecondary,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = MatteCharcoal,
    surfaceContainer = GraphiteSurface,
    surfaceContainerHigh = ElevatedCarbon,
    surfaceContainerHighest = SubtleBorder,
    outline = SubtleBorder,
    outlineVariant = ElevatedCarbon,
    error = CrimsonOverdue,
    onError = IvoryPrimary,
    errorContainer = CrimsonSurface,
    onErrorContainer = CrimsonOverdue
)

val MobiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MobiWorldTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = MobiDarkColorScheme,
        typography = MobiTypography,
        shapes = MobiShapes,
        content = content
    )
}
