package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp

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
        primaryContainer = colors.accentMuted,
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
        // Stock Material components (dialogs, snackbars) also get pixel fonts and pixel corners.
        val materialType = Typography(
            headlineSmall = typography.title.copy(fontSize = 18.sp),
            titleMedium = typography.title,
            bodyLarge = typography.body,
            bodyMedium = typography.body,
            labelLarge = typography.title.copy(fontSize = 13.sp),
        )
        // Material needs corner-based shapes: a small diagonal cut is the closest to pixel corners.
        val cut = CutCornerShape(shapes.pixel)
        val materialShapes = Shapes(extraSmall = cut, small = cut, medium = cut, large = cut, extraLarge = cut)
        MaterialTheme(colorScheme = scheme, typography = materialType, shapes = materialShapes, content = content)
    }
}

/** Re-themes a subtree with a filter's colours (the editor animates them on filter change). */
@Composable
fun ProvideFilterColors(
    accent: Color,
    accentMuted: Color,
    background: Color,
    surface: Color,
    surfaceHigh: Color,
    content: @Composable () -> Unit,
) {
    val colors = MilkTheme.colors.copy(
        accent = accent, accentMuted = accentMuted,
        background = background, surface = surface, surfaceHigh = surfaceHigh,
        scrim = background.copy(alpha = 0.7f),
    )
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
