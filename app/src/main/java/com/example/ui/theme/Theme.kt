package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val FerroDarkColorScheme = darkColorScheme(
    primary = FerroOrange,
    onPrimary = Color(0xFF140900),
    primaryContainer = FerroOrangeContainer,
    onPrimaryContainer = FerroOnOrangeContainer,
    secondary = Color(0xFF94A3B8),
    onSecondary = CharcoalDeep,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = SteelTextPrimary,
    tertiary = StatusSky,
    onTertiary = CharcoalDeep,
    tertiaryContainer = StatusSkyBg,
    onTertiaryContainer = Color(0xFFBAE6FD),
    background = CharcoalDeep,
    onBackground = SteelTextPrimary,
    surface = CharcoalSurface,
    onSurface = SteelTextPrimary,
    surfaceVariant = CharcoalElevated,
    onSurfaceVariant = SteelTextSecondary,
    surfaceContainerLowest = CharcoalDeep,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalElevated,
    surfaceContainerHigh = Color(0xFF282F3A),
    surfaceContainerHighest = Color(0xFF323A46),
    outline = CharcoalBorder,
    outlineVariant = Color(0xFF262C36),
    error = StatusCrimson,
    onError = Color.White,
    errorContainer = StatusCrimsonBg,
    onErrorContainer = Color(0xFFFCA5A5)
)

private val FerroLightColorScheme = lightColorScheme(
    primary = FerroOrangeDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDD5),
    onPrimaryContainer = Color(0xFF7C2D12),
    secondary = Color(0xFF374151),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE5E7EB),
    onSecondaryContainer = SlateInk,
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = ConcreteBg,
    onBackground = SlateInk,
    surface = ConcreteSurface,
    onSurface = SlateInk,
    surfaceVariant = ConcreteVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = ConcreteSurface,
    surfaceContainerLow = Color(0xFFF9FAFB),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE2E5EB),
    outline = Color(0xFFD1D5DB),
    outlineVariant = Color(0xFFE5E7EB),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B)
)

val FerroShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun FerroRutaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FerroDarkColorScheme else FerroLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = FerroTypography,
        shapes = FerroShapes,
        content = content
    )
}
