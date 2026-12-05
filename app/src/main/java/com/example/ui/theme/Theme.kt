package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EasyAreaLightColorScheme = lightColorScheme(
    primary = IndigoPrimary,
    onPrimary = SurfaceWhite,
    primaryContainer = IndigoLightContainer,
    onPrimaryContainer = IndigoDark,
    secondary = CyanAccent,
    onSecondary = SurfaceWhite,
    secondaryContainer = SkyTint,
    onSecondaryContainer = SlateInk900,
    tertiary = EmeraldSuccess,
    onTertiary = SurfaceWhite,
    tertiaryContainer = EmeraldSoft,
    onTertiaryContainer = SlateInk900,
    background = SlateBackground,
    onBackground = SlateInk900,
    surface = SurfaceWhite,
    onSurface = SlateInk900,
    surfaceVariant = SlateSurfaceVariant,
    onSurfaceVariant = SlateInk600,
    surfaceTint = IndigoPrimary,
    surfaceBright = SurfaceWhite,
    surfaceDim = SlateSurfaceVariant,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = SlateSurfaceLow,
    surfaceContainer = SlateBackground,
    surfaceContainerHigh = SlateSurfaceVariant,
    surfaceContainerHighest = SlateSurfaceHigh,
    outline = SlateBorder,
    outlineVariant = SlateBorder,
    inverseSurface = SlateInk800,
    inverseOnSurface = SurfaceWhite,
    inversePrimary = IndigoLightContainer,
    scrim = SlateInk900.copy(alpha = 0.25f),
    error = RoseDanger,
    onError = SurfaceWhite,
    errorContainer = RoseSoft,
    onErrorContainer = RoseDanger,
)

private val EasyAreaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

val DaylightScreenBrush: Brush
    get() = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFF2F6FF),
            SlateBackground,
            SlateBackground,
        )
    )

val DaylightHeroBrush: Brush
    get() = Brush.linearGradient(
        colors = listOf(
            SurfaceWhite,
            IndigoSoft,
            SkySoft,
        )
    )

val DaylightIndigoHeaderBrush: Brush
    get() = Brush.horizontalGradient(
        colors = listOf(
            IndigoPrimary,
            IndigoBright,
        )
    )

@Composable
fun EasyAreaTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = EasyAreaLightColorScheme,
        typography = AppTypography,
        shapes = EasyAreaShapes,
        content = content,
    )
}
