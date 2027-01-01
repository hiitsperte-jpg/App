package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val PlasmaDarkColorScheme = darkColorScheme(
    primary = BreezeCyan,
    onPrimary = OnBreezeCyan,
    primaryContainer = BreezeCyanContainer,
    onPrimaryContainer = TextPrimary,
    secondary = DebianCrimson,
    onSecondary = TextPrimary,
    secondaryContainer = DebianCrimsonContainer,
    onSecondaryContainer = OnDebianCrimson,
    tertiary = LinuxEmerald,
    onTertiary = PlasmaVoid,
    tertiaryContainer = LinuxEmeraldContainer,
    onTertiaryContainer = TextPrimary,
    background = PlasmaObsidian,
    onBackground = TextPrimary,
    surface = PlasmaSurfaceLow,
    onSurface = TextPrimary,
    surfaceVariant = PlasmaSurface,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PlasmaVoid,
    surfaceContainerLow = PlasmaSurfaceLow,
    surfaceContainer = PlasmaSurface,
    surfaceContainerHigh = PlasmaSurfaceHigh,
    surfaceContainerHighest = PlasmaSurfaceHighest,
    outline = PlasmaOutline,
    outlineVariant = PlasmaOutlineVariant,
    error = BreezeCoral,
    onError = TextPrimary,
    errorContainer = BreezeCoralContainer,
    onErrorContainer = TextPrimary
)

private val PlasmaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun NativeLinuxTheme(
    content: @Composable () -> Unit
) {
    // Intentionally locked to the dark KDE Plasma workstation aesthetic requested by the user
    MaterialTheme(
        colorScheme = PlasmaDarkColorScheme,
        typography = NativeLinuxTypography,
        shapes = PlasmaShapes,
        content = content
    )
}
