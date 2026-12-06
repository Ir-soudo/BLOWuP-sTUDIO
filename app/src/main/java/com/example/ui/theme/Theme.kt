package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val BlowUpDarkColorScheme = darkColorScheme(
    primary = BlowPink,
    onPrimary = Color(0xFF23051E),
    primaryContainer = BlowPinkDeep,
    onPrimaryContainer = Color(0xFFFFD8F4),
    secondary = BlowViolet,
    onSecondary = Color(0xFF140B38),
    secondaryContainer = BlowVioletDeep,
    onSecondaryContainer = Color(0xFFE5DFFF),
    tertiary = ViralEmerald,
    onTertiary = Color(0xFF042619),
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = StudioSurface,
    surfaceContainer = StudioSurfaceElevated,
    surfaceContainerHigh = StudioSurfaceHigh,
    outline = StudioOutline,
    outlineVariant = Color(0xFF29253B),
    error = ViralCoral,
    onError = Color(0xFF2D0612)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

val BrandGradientBrush = Brush.linearGradient(
    colors = listOf(BlowPink, BlowViolet)
)

@Composable
fun BlowUpStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BlowUpDarkColorScheme,
        typography = StudioTypography,
        shapes = StudioShapes,
        content = content
    )
}
