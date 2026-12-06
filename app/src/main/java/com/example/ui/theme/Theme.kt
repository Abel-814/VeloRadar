package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TelemetryColorScheme = darkColorScheme(
    primary = TelemetryCyan,
    onPrimary = RadarObsidian,
    primaryContainer = TelemetryCyanContainer,
    onPrimaryContainer = TelemetryCyan,
    secondary = TelemetryAmber,
    onSecondary = RadarObsidian,
    secondaryContainer = TelemetryAmberContainer,
    onSecondaryContainer = TelemetryAmber,
    tertiary = TelemetryEmerald,
    onTertiary = RadarObsidian,
    tertiaryContainer = TelemetryEmeraldContainer,
    onTertiaryContainer = TelemetryEmerald,
    error = TelemetryCrimson,
    onError = TextPrimary,
    errorContainer = TelemetryCrimsonContainer,
    onErrorContainer = TelemetryCrimson,
    background = RadarObsidian,
    onBackground = TextPrimary,
    surface = RadarSlate,
    onSurface = TextPrimary,
    surfaceVariant = RadarSurfaceHigh,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = RadarSlate,
    surfaceContainer = RadarSurfaceHigh,
    surfaceContainerHigh = RadarSurfaceHighest,
    outline = RadarOutline,
    outlineVariant = RadarOutlineVariant
)

val VeloRadarShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun VeloRadarTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = TelemetryColorScheme,
        typography = VeloRadarTypography,
        shapes = VeloRadarShapes,
        content = content
    )
}
