package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val InkabiLightColors = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = InkWhite,
    primaryContainer = NavyTint,
    onPrimaryContainer = NavyDeep,
    secondary = GoldPrimary,
    onSecondary = InkWhite,
    secondaryContainer = GoldSoft,
    onSecondaryContainer = NavyDeep,
    tertiary = NavyLight,
    onTertiary = InkWhite,
    background = SurfaceCanvas,
    onBackground = TextPrimary,
    surface = SurfaceElevated,
    onSurface = TextPrimary,
    surfaceVariant = NavyTint,
    onSurfaceVariant = TextSecondary,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
    error = ErrorCrimson,
    onError = InkWhite,
    errorContainer = ErrorContainer,
    onErrorContainer = ErrorCrimson
)

private val InkabiDarkColors = darkColorScheme(
    primary = GoldBright,
    onPrimary = NavyDeep,
    primaryContainer = NavyMedium,
    onPrimaryContainer = InkWhite,
    secondary = GoldPrimary,
    onSecondary = NavyDeep,
    secondaryContainer = NavyLight,
    onSecondaryContainer = GoldSoft,
    background = NavyDeep,
    onBackground = InkWhite,
    surface = NavyPrimary,
    onSurface = InkWhite,
    surfaceVariant = NavyMedium,
    onSurfaceVariant = GoldSoft,
    outline = NavyLight,
    error = ErrorContainer,
    onError = ErrorCrimson
)

val InkabiShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun InkabiMathTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) InkabiDarkColors else InkabiLightColors,
        typography = InkabiTypography,
        shapes = InkabiShapes,
        content = content
    )
}
