package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelUnit
import kotlin.math.ceil
import kotlin.math.roundToInt

/*
 * Pixel-art building blocks shared by all components. Everything is drawn on a grid of
 * PixelUnit-sized squares so the whole UI reads as one low-res image.
 */

/**
 * Hard (unblurred) drop shadow, offset down-right like classic 8-bit UIs.
 * Put it BEFORE any clip in the modifier chain.
 */
fun Modifier.pixelShadow(shape: Shape, color: Color, offset: Dp = PixelUnit): Modifier =
    if (offset == 0.dp) this else drawBehind {
        val o = offset.toPx()
        val outline = shape.createOutline(size, layoutDirection, this)
        translate(o, o) { drawOutline(outline, color) }
    }

/** 4×4 Bayer thresholds (0..1), the same ordered dither the Milk Inside filter uses. */
private val Bayer4 = floatArrayOf(0f, 8f, 2f, 10f, 12f, 4f, 14f, 6f, 3f, 11f, 1f, 9f, 15f, 7f, 13f, 5f)
    .map { (it + 0.5f) / 16f }

/**
 * A strip that fades from transparent (top) to [color] (bottom) with an ordered dither,
 * the pixel-art equivalent of a gradient. Use it as a soft edge between two surfaces.
 */
@Composable
fun DitherEdge(color: Color, modifier: Modifier = Modifier, rows: Int = 4, pixel: Dp = PixelUnit, flip: Boolean = false) {
    Canvas(modifier.fillMaxWidth().height(pixel * rows)) {
        val p = pixel.roundToPx().coerceAtLeast(1).toFloat()
        val cols = ceil(size.width / p).toInt()
        for (r in 0 until rows) {
            val density = (r + 1f) / (rows + 1f)
            val y = if (flip) (rows - 1 - r) * p else r * p
            for (c in 0 until cols) {
                if (Bayer4[(c and 3) + (r and 3) * 4] < density) {
                    drawRect(color, Offset(c * p, y), Size(p, p))
                }
            }
        }
    }
}

/** Pixel circle masks ('#' = filled). Index = diameter in pixels. */
private val CircleMasks: Map<Int, List<String>> = mapOf(
    8 to listOf(
        "..####..",
        ".######.",
        "########",
        "########",
        "########",
        "########",
        ".######.",
        "..####..",
    ),
    10 to listOf(
        "...####...",
        ".########.",
        ".########.",
        "##########",
        "##########",
        "##########",
        "##########",
        ".########.",
        ".########.",
        "...####...",
    ),
    12 to listOf(
        "....####....",
        "..########..",
        ".##########.",
        ".##########.",
        "############",
        "############",
        "############",
        "############",
        ".##########.",
        ".##########.",
        "..########..",
        "....####....",
    ),
)

/**
 * Draws a pixel-art circle of [diameter] pixels (8, 10 or 12) of size [pixel] centred on
 * [center], with an optional 1-pixel [outline] around it.
 */
fun DrawScope.drawPixelCircle(
    center: Offset,
    diameter: Int,
    pixel: Float,
    color: Color,
    outline: Color? = null,
) {
    val mask = CircleMasks[diameter] ?: error("Unsupported pixel circle diameter $diameter")
    val left = (center.x - diameter * pixel / 2f).roundToInt().toFloat()
    val top = (center.y - diameter * pixel / 2f).roundToInt().toFloat()
    fun fill(dx: Float, dy: Float, c: Color) {
        mask.forEachIndexed { y, row ->
            var x = 0
            while (x < row.length) {
                if (row[x] == '#') {
                    val start = x
                    while (x < row.length && row[x] == '#') x++
                    drawRect(c, Offset(left + start * pixel + dx, top + y * pixel + dy), Size((x - start) * pixel, pixel))
                } else x++
            }
        }
    }
    if (outline != null) {
        fill(-pixel, 0f, outline); fill(pixel, 0f, outline)
        fill(0f, -pixel, outline); fill(0f, pixel, outline)
    }
    fill(0f, 0f, color)
}

/** Three blocks blinking in sequence: a pixel replacement for the circular spinner. */
@Composable
fun PixelLoader(modifier: Modifier = Modifier, color: Color = MilkTheme.colors.accent, block: Dp = 9.dp) {
    val t = rememberInfiniteTransition(label = "loader")
    val phase by t.animateFloat(
        initialValue = 0f, targetValue = 3f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(block / 2)) {
        repeat(3) { i ->
            val on = phase.toInt() == i
            Box(Modifier.size(block).background(if (on) color else color.copy(alpha = 0.3f)))
        }
    }
}
