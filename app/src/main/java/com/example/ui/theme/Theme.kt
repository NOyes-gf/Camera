package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val LumaCamDarkColorScheme = darkColorScheme(
    primary = AmberPrism,
    onPrimary = OnAccentDark,
    primaryContainer = CoralShutter,
    onPrimaryContainer = OnAccentDark,
    secondary = CyanOptic,
    onSecondary = OnAccentDark,
    secondaryContainer = DarkroomSurfaceHighest,
    onSecondaryContainer = InkPrimary,
    tertiary = CoralShutter,
    onTertiary = OnAccentDark,
    background = DarkroomBackground,
    onBackground = InkPrimary,
    surface = DarkroomSurface,
    onSurface = InkPrimary,
    surfaceVariant = DarkroomSurfaceElevated,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = DarkroomBackground,
    surfaceContainerLow = DarkroomSurface,
    surfaceContainer = DarkroomSurfaceElevated,
    surfaceContainerHigh = DarkroomSurfaceHighest,
    outline = HairlineOutline,
    outlineVariant = HairlineOutline,
    error = ErrorCrimson,
    onError = OnAccentDark,
)

private val LumaCamShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun LumaCamTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = LumaCamDarkColorScheme,
        typography = LumaCamTypography,
        shapes = LumaCamShapes,
        content = content,
    )
}
