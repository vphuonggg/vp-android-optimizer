package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val TelemetryDarkColorScheme = darkColorScheme(
    primary = CyberCyan,
    onPrimary = InkDark,
    primaryContainer = CyberCyanDark,
    onPrimaryContainer = CyberCyanSoft,
    secondary = PulseEmerald,
    onSecondary = InkDark,
    secondaryContainer = PulseEmeraldDark,
    onSecondaryContainer = PulseEmeraldSoft,
    tertiary = ThermalAmber,
    onTertiary = InkDark,
    tertiaryContainer = ThermalAmberDark,
    onTertiaryContainer = ThermalAmber,
    error = ThermalCrimson,
    onError = InkPrimary,
    errorContainer = ThermalCrimsonDark,
    onErrorContainer = ThermalCrimson,
    background = CarbonBg,
    onBackground = InkPrimary,
    surface = SlateSurface,
    onSurface = InkPrimary,
    surfaceVariant = SlateSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CarbonBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateSurfaceElevated,
    surfaceContainerHigh = SlateSurfaceHighest,
    outline = SlateBorder,
    outlineVariant = SlateSurfaceHighest
)

private val TelemetryLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightSurface,
    secondary = LightSecondary,
    onSecondary = LightSurface,
    tertiary = ThermalAmber,
    error = ThermalCrimson,
    background = LightBg,
    onBackground = LightInk,
    surface = LightSurface,
    onSurface = LightInk,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightInkSecondary
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ToiUuMayTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) TelemetryDarkColorScheme else TelemetryLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = AppShapes,
        content = content
    )
}
