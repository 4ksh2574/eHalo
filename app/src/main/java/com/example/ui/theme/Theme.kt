package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val HaloDarkColorScheme = darkColorScheme(
    primary = HaloTealPrimary,
    onPrimary = HaloTealOnPrimary,
    primaryContainer = HaloTealContainer,
    onPrimaryContainer = HaloTealOnContainer,
    secondary = HaloMintSecondary,
    onSecondary = HaloTealOnPrimary,
    secondaryContainer = HaloMintContainer,
    onSecondaryContainer = HaloMintOnContainer,
    tertiary = HaloCyanSpO2,
    onTertiary = HaloPitchBlack,
    tertiaryContainer = HaloCyanContainer,
    onTertiaryContainer = HaloTextPrimaryDark,
    background = HaloPitchBlack,
    onBackground = HaloTextPrimaryDark,
    surface = HaloSurfaceDark,
    onSurface = HaloTextPrimaryDark,
    surfaceVariant = HaloSurfaceContainerDark,
    onSurfaceVariant = HaloTextSecondaryDark,
    surfaceContainerLowest = HaloPitchBlack,
    surfaceContainerLow = HaloSurfaceDark,
    surfaceContainer = HaloSurfaceContainerDark,
    surfaceContainerHigh = HaloSurfaceContainerHighDark,
    surfaceContainerHighest = HaloSurfaceBorderDark,
    outline = HaloSurfaceBorderDark,
    outlineVariant = HaloSurfaceContainerHighDark,
    error = HaloCoralHeart,
    onError = HaloPitchBlack,
    errorContainer = HaloCoralContainer,
    onErrorContainer = HaloTextPrimaryDark,
)

private val HaloLightColorScheme = lightColorScheme(
    primary = HaloLightTealPrimary,
    onPrimary = HaloLightTealOnPrimary,
    primaryContainer = HaloLightTealContainer,
    onPrimaryContainer = HaloLightTealOnContainer,
    secondary = HaloLightMintSecondary,
    onSecondary = HaloLightTealOnPrimary,
    secondaryContainer = HaloLightTealContainer,
    onSecondaryContainer = HaloLightTealOnContainer,
    tertiary = HaloCyanSpO2,
    onTertiary = HaloLightSurface,
    background = HaloLightBackground,
    onBackground = HaloLightTextPrimary,
    surface = HaloLightSurface,
    onSurface = HaloLightTextPrimary,
    surfaceVariant = HaloLightSurfaceVariant,
    onSurfaceVariant = HaloLightTextSecondary,
    surfaceContainerLowest = HaloLightSurface,
    surfaceContainerLow = HaloLightBackground,
    surfaceContainer = HaloLightSurface,
    surfaceContainerHigh = HaloLightSurfaceVariant,
    surfaceContainerHighest = HaloLightOutline,
    outline = HaloLightOutline,
    outlineVariant = HaloLightSurfaceVariant,
    error = HaloLightError,
    onError = HaloLightSurface,
)

val HaloShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

enum class ThemeMode {
    AMOLED_DARK,
    LIGHT,
    SYSTEM,
}

@Composable
fun HaloCompanionTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) HaloDarkColorScheme else HaloLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = HaloTypography,
        shapes = HaloShapes,
        content = content,
    )
}
