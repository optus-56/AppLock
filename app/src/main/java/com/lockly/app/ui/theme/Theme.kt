package com.lockly.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LocklyColorScheme = darkColorScheme(
    primary = AccentLavender,
    onPrimary = Color(0xFF12121A),
    primaryContainer = LocklySurfaceHigh,
    onPrimaryContainer = TextPrimary,
    secondary = AccentLavender,
    onSecondary = Color(0xFF12121A),
    secondaryContainer = LocklySurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = AccentIce,
    onTertiary = Color(0xFF12121A),
    background = LocklyBlack,
    onBackground = TextPrimary,
    surface = LocklySurface,
    onSurface = TextPrimary,
    surfaceVariant = LocklySurfaceElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = LocklyBlack,
    surfaceContainerLow = LocklyNearBlack,
    surfaceContainer = LocklySurface,
    surfaceContainerHigh = LocklySurfaceElevated,
    surfaceContainerHighest = LocklySurfaceHigh,
    outline = LocklyOutline,
    outlineVariant = LocklyOutlineSoft,
    error = DangerRose,
    onError = Color(0xFF2A1014),
    errorContainer = Color(0xFF331419),
    onErrorContainer = Color(0xFFFFD9DE),
    scrim = Color.Black,
)

val LocklyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun LocklyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LocklyColorScheme,
        typography = LocklyTypography,
        shapes = LocklyShapes,
        content = content,
    )
}
