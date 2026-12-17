package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ArenaDarkColorScheme = darkColorScheme(
    primary = RoyalGold,
    onPrimary = MidnightObsidian,
    primaryContainer = DeepGold,
    onPrimaryContainer = TextPrimary,
    secondary = ElectricEmerald,
    onSecondary = MidnightObsidian,
    secondaryContainer = DeepEmerald,
    onSecondaryContainer = MintGlow,
    tertiary = NeonCyan,
    onTertiary = MidnightObsidian,
    background = MidnightObsidian,
    onBackground = TextPrimary,
    surface = DeepNavy,
    onSurface = TextPrimary,
    surfaceVariant = CardIndigo,
    onSurfaceVariant = TextSecondary,
    surfaceContainer = CardIndigo,
    surfaceContainerHigh = ElevatedSlate,
    outline = BorderSlate,
    error = CrimsonFlare,
    onError = TextPrimary
)

private val ArenaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun KhelArenaTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ArenaDarkColorScheme,
        typography = AppTypography,
        shapes = ArenaShapes,
        content = content
    )
}
