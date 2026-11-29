package com.example.milkinsideabagofmilkphotoeditor.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.floor
import kotlin.math.max

/**
 * Rectangle whose corners are cut as a pixel-art staircase instead of being rounded.
 *
 * ```
 *    ██████████        steps = 2, each step = [pixel] wide and tall
 *  ██████████████
 *  ██████████████
 * ```
 * @param steps    number of stair steps per corner (0 = plain rectangle).
 * @param pixel    size of one "pixel" of the staircase.
 * @param top      cut the top corners.
 * @param bottom   cut the bottom corners.
 */
@Immutable
class PixelShape(
    private val steps: Int = 2,
    private val pixel: Dp = PixelUnit,
    private val top: Boolean = true,
    private val bottom: Boolean = true,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val p = with(density) { pixel.toPx() }
        // Never cut more than a third of the smallest side (tiny elements stay readable).
        val n = max(0, minOf(steps, floor(minOf(size.width, size.height) / (3 * p)).toInt()))
        val w = size.width
        val h = size.height
        val path = Path()
        if (n == 0) {
            path.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, w, h))
            return Outline.Generic(path)
        }
        val t = if (top) n else 0
        val b = if (bottom) n else 0
        // Start at top-left, after the staircase, and walk clockwise.
        path.moveTo(t * p, 0f)
        path.lineTo(w - t * p, 0f)
        for (i in t downTo 1) {                       // top-right staircase: down, then right
            path.lineTo(w - i * p, (t - i + 1) * p)
            path.lineTo(w - (i - 1) * p, (t - i + 1) * p)
        }
        path.lineTo(w, h - b * p)
        for (i in 1..b) {                             // bottom-right
            path.lineTo(w - i * p, h - (b - i + 1) * p)
            path.lineTo(w - i * p, h - (b - i) * p)
        }
        path.lineTo(b * p, h)
        for (i in b downTo 1) {                       // bottom-left: up, then left
            path.lineTo(i * p, h - (b - i + 1) * p)
            path.lineTo((i - 1) * p, h - (b - i + 1) * p)
        }
        path.lineTo(0f, t * p)
        for (i in 1..t) {                             // top-left
            path.lineTo(i * p, (t - i + 1) * p)
            path.lineTo(i * p, (t - i) * p)
        }
        path.close()
        return Outline.Generic(path)
    }

    override fun equals(other: Any?) = other is PixelShape && other.steps == steps &&
        other.pixel == pixel && other.top == top && other.bottom == bottom

    override fun hashCode() = ((steps * 31 + pixel.hashCode()) * 31 + top.hashCode()) * 31 + bottom.hashCode()
}

/** Size of one "pixel" of the UI (borders, staircase steps, shadows). */
val PixelUnit = 3.dp

/** Shape tokens: every surface uses pixel staircase corners. */
@Immutable
data class MilkShapes(
    val small: Shape = PixelShape(steps = 1),
    val medium: Shape = PixelShape(steps = 2),
    val large: Shape = PixelShape(steps = 3, pixel = 4.dp),
    /** Buttons, chips, tabs. */
    val pill: Shape = PixelShape(steps = 2),
    /** Bottom sheet: only the top corners are cut. */
    val sheet: Shape = PixelShape(steps = 3, pixel = 4.dp, bottom = false),
    /** Width of borders and offset of hard drop shadows. */
    val pixel: Dp = PixelUnit,
)

/** Spacing tokens (4 dp grid). */
@Immutable
data class MilkSpacing(
    val xs: Dp = 4.dp,
    val s: Dp = 8.dp,
    val m: Dp = 12.dp,
    val l: Dp = 16.dp,
    val xl: Dp = 24.dp,
    val xxl: Dp = 32.dp,
)
