package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ImagineWorldColorScheme = darkColorScheme(
    primary = SolarGold,
    onPrimary = SkyObsidian,
    primaryContainer = GoldContainer,
    onPrimaryContainer = BrightAmber,
    secondary = EmeraldBlueprint,
    onSecondary = SkyObsidian,
    secondaryContainer = TealContainer,
    onSecondaryContainer = MintGlow,
    tertiary = CoralFlare,
    onTertiary = IceWhite,
    tertiaryContainer = CoralContainer,
    onTertiaryContainer = CoralFlare,
    background = SkyObsidian,
    onBackground = IceWhite,
    surface = TwilightNavy,
    onSurface = IceWhite,
    surfaceVariant = SurfaceSlate,
    onSurfaceVariant = CoolSilver,
    surfaceContainerHigh = SurfaceElevated,
    outline = MistBorder,
    outlineVariant = SurfaceElevated,
    error = DangerRed,
    onError = IceWhite,
)

private val ImagineWorldShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun ImagineWorldTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ImagineWorldColorScheme,
        typography = AppTypography,
        shapes = ImagineWorldShapes,
        content = content
    )
}
