package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LocalMilkColors = staticCompositionLocalOf { MilkColors() }
private val LocalMilkTypography = staticCompositionLocalOf { MilkTypography() }
private val LocalMilkShapes = staticCompositionLocalOf { MilkShapes() }
private val LocalMilkSpacing = staticCompositionLocalOf { MilkSpacing() }

/**
 * App theme. Provides the Milk design tokens and maps them onto Material 3 so stock components
 * (dialogs, snackbars) match. Access tokens with `MilkTheme.colors`, `MilkTheme.typography`…
 */
@Composable
fun MilkTheme(
    colors: MilkColors = MilkColors(),
    typography: MilkTypography = MilkTypography(),
    shapes: MilkShapes = MilkShapes(),
    spacing: MilkSpacing = MilkSpacing(),
    content: @Composable () -> Unit,
) {
    val scheme = darkColorScheme(
        primary = colors.accent,
        onPrimary = colors.onAccent,
        background = colors.background,
        onBackground = colors.content,
        surface = colors.surface,
        onSurface = colors.content,
        surfaceContainerHigh = colors.surfaceHigh,
        onSurfaceVariant = colors.contentMuted,
        outline = colors.outline,
        error = colors.danger,
    )
    CompositionLocalProvider(
        LocalMilkColors provides colors,
        LocalMilkTypography provides typography,
        LocalMilkShapes provides shapes,
        LocalMilkSpacing provides spacing,
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** Re-themes a subtree with another accent (used to animate the colour per filter). */
@Composable
fun ProvideAccent(accent: Color, content: @Composable () -> Unit) {
    val colors = MilkTheme.colors.copy(accent = accent)
    MilkTheme(colors, MilkTheme.typography, MilkTheme.shapes, MilkTheme.spacing, content)
}

object MilkTheme {
    val colors: MilkColors
        @Composable @ReadOnlyComposable get() = LocalMilkColors.current
    val typography: MilkTypography
        @Composable @ReadOnlyComposable get() = LocalMilkTypography.current
    val shapes: MilkShapes
        @Composable @ReadOnlyComposable get() = LocalMilkShapes.current
    val spacing: MilkSpacing
        @Composable @ReadOnlyComposable get() = LocalMilkSpacing.current
}
