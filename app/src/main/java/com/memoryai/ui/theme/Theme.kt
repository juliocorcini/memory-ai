package com.memoryai.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable

private val StitchLightColorScheme = lightColorScheme(
    primary = StitchColors().primary,
    onPrimary = StitchColors().onPrimary,
    primaryContainer = StitchColors().primaryContainer,
    onPrimaryContainer = StitchColors().onPrimaryContainer,
    inversePrimary = StitchColors().inversePrimary,
    secondary = StitchColors().secondary,
    secondaryContainer = StitchColors().secondaryContainer,
    tertiary = StitchColors().tertiary,
    tertiaryContainer = StitchColors().tertiaryContainer,
    background = StitchColors().surface,
    onBackground = StitchColors().onSurface,
    surface = StitchColors().surface,
    onSurface = StitchColors().onSurface,
    surfaceVariant = StitchColors().surfaceVariant,
    onSurfaceVariant = StitchColors().onSurfaceVariant,
    error = StitchColors().error,
    errorContainer = StitchColors().errorContainer,
    outline = StitchColors().outline,
    outlineVariant = StitchColors().outlineVariant,
    inverseSurface = StitchColors().inverseSurface,
    inverseOnSurface = StitchColors().inverseOnSurface,
    surfaceTint = StitchColors().surfaceTint
)

@Composable
fun MemoryAITheme(
    content: @Composable () -> Unit
) {
    val stitchColors = StitchColors()
    val stitchTypography = StitchTypography()
    val stitchSpacing = StitchSpacing()
    val stitchShapes = StitchShapes()

    CompositionLocalProvider(
        LocalStitchColors provides stitchColors,
        LocalStitchTypography provides stitchTypography,
        LocalStitchSpacing provides stitchSpacing,
        LocalStitchShapes provides stitchShapes
    ) {
        MaterialTheme(
            colorScheme = StitchLightColorScheme,
            content = content
        )
    }
}

object StitchTheme {
    val colors: StitchColors
        @Composable @ReadOnlyComposable
        get() = LocalStitchColors.current

    val typography: StitchTypography
        @Composable @ReadOnlyComposable
        get() = LocalStitchTypography.current

    val spacing: StitchSpacing
        @Composable @ReadOnlyComposable
        get() = LocalStitchSpacing.current

    val shapes: StitchShapes
        @Composable @ReadOnlyComposable
        get() = LocalStitchShapes.current
}
