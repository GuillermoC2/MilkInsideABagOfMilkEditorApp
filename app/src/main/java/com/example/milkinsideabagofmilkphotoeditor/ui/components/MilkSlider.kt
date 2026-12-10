package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelShape
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Visual style of a [MilkSlider] track. */
sealed interface SliderTrackStyle {
    /** Filled from the start. */
    data object Linear : SliderTrackStyle

    /** Filled from [originFraction] (the neutral value) towards the thumb. */
    data class Bipolar(val originFraction: Float) : SliderTrackStyle

    /** Whole track painted with blocks of the hue spectrum between [fromHue] and [toHue] degrees. */
    data class Hue(val fromHue: Float, val toHue: Float) : SliderTrackStyle
}

/** Thumb diameter in UI pixels; the track is exactly as tall, so it fully contains the thumb. */
private const val THUMB_PIXELS = 10

/**
 * Pixel-art slider drawn on a Canvas (no Material), on a grid of [PixelUnit] squares:
 * - the track is as tall as the thumb circle, with staircase corners;
 * - the filled part and the thumb use the filter's accent colour, the empty track its muted
 *   colour, so the slider re-tints with Milk Inside / Milk Outside;
 * - the thumb is outlined in black with a 1-pixel highlight, moves in whole UI pixels and grows
 *   one pixel ring while dragged.
 *
 * Interaction is *relative*: dragging anywhere moves the value by the drag distance instead of
 * jumping to the finger, which gives precise control on small screens. Double tap = reset.
 *
 * @param fraction current position 0..1.
 * @param onFractionChange new position requested by the user (unsanitised 0..1).
 */
@Composable
fun MilkSlider(
    fraction: Float,
    onFractionChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    style: SliderTrackStyle = SliderTrackStyle.Linear,
    onDragStart: () -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDoubleTap: () -> Unit = {},
    fillColor: Color = MilkTheme.colors.accent,
    trackColor: Color = MilkTheme.colors.accentMuted,
    thumbColor: Color = MilkTheme.colors.accent,
    outlineColor: Color = MilkTheme.colors.shadow,
) {
    var dragging by remember { mutableStateOf(false) }
    val currentFraction by rememberUpdatedState(fraction)
    val onChange by rememberUpdatedState(onFractionChange)
    val onStart by rememberUpdatedState(onDragStart)
    val onEnd by rememberUpdatedState(onDragEnd)
    val onReset by rememberUpdatedState(onDoubleTap)

    // Follows the finger 1:1 while dragging; glides when the value changes externally
    // (undo, reset, switching filter).
    val animated = remember { Animatable(fraction) }
    LaunchedEffect(fraction, dragging) {
        if (dragging) animated.snapTo(fraction) else animated.animateTo(fraction, MotionTokens.smooth())
    }
    val shown = if (dragging) fraction else animated.value
    val trackShape = remember { PixelShape(steps = 3) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(PixelUnit * (THUMB_PIXELS + 4))
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { onReset() })
            }
            .pointerInput(Unit) {
                var position = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        dragging = true
                        position = currentFraction
                        onStart()
                    },
                    onDragEnd = { dragging = false; onEnd() },
                    onDragCancel = { dragging = false; onEnd() },
                    onHorizontalDrag = { change, dx ->
                        change.consume()
                        val usable = size.width - THUMB_PIXELS * PixelUnit.roundToPx().coerceAtLeast(1).toFloat()
                        position = (position + dx / max(usable, 1f)).coerceIn(0f, 1f)
                        onChange(position)
                    },
                )
            },
    ) {
        // Whole device pixels: fractional sizes antialias the edges of adjacent squares into dark seams.
        val p = PixelUnit.roundToPx().coerceAtLeast(1).toFloat()
        val th = THUMB_PIXELS * p
        val trackTop = ((size.height - th) / 2f / p).roundToInt() * p
        val trackSize = Size(size.width, th)
        val cy = trackTop + th / 2f
        val radius = th / 2f
        // Thumb centre moves along whole pixels and never leaves the track.
        val rawX = radius + (size.width - th) * shown.coerceIn(0f, 1f)
        val x = (rawX / p).roundToInt() * p

        val outline = trackShape.createOutline(trackSize, layoutDirection, this)
        val trackPath = Path().apply { addOutline(outline); translate(Offset(0f, trackTop)) }

        clipPath(trackPath) {
            when (style) {
                is SliderTrackStyle.Hue -> {
                    // Blocks of 2 UI pixels, each one flat colour.
                    val block = 2 * p
                    var bx = 0f
                    while (bx < size.width) {
                        val f = (bx + block / 2f) / size.width
                        val h = style.fromHue + (style.toHue - style.fromHue) * f
                        drawRect(Color.hsv(((h % 360f) + 360f) % 360f, 0.85f, 0.9f), Offset(bx, trackTop), Size(block, th))
                        bx += block
                    }
                }
                else -> {
                    drawRect(trackColor, Offset(0f, trackTop), trackSize)
                    val origin = when (style) {
                        is SliderTrackStyle.Bipolar -> ((radius + (size.width - th) * style.originFraction) / p).roundToInt() * p
                        else -> 0f
                    }
                    val start = min(origin, x)
                    val end = if (style is SliderTrackStyle.Bipolar) max(origin, x) else x + radius
                    clipRect(left = start, right = end) {
                        drawRect(fillColor, Offset(0f, trackTop), trackSize)
                        // Bevel: 1px highlight on top, 1px shade at the bottom.
                        drawRect(Color.White.copy(alpha = 0.22f), Offset(0f, trackTop), Size(size.width, p))
                        drawRect(Color.Black.copy(alpha = 0.25f), Offset(0f, trackTop + th - p), Size(size.width, p))
                    }
                    if (style is SliderTrackStyle.Bipolar) {
                        drawRect(Color.White.copy(alpha = 0.3f), Offset(origin - p / 2f, trackTop + p), Size(p, th - 2 * p))
                    }
                }
            }
        }

        // Thumb: pixel circle in the accent colour, black outline; one ring bigger while dragging.
        val diameter = if (dragging) THUMB_PIXELS + 2 else THUMB_PIXELS
        drawPixelCircle(Offset(x, cy), diameter, p, thumbColor, outline = outlineColor)
        if (style is SliderTrackStyle.Hue) {
            val h = style.fromHue + (style.toHue - style.fromHue) * shown
            drawPixelCircle(Offset(x, cy), 8, p, Color.hsv(((h % 360f) + 360f) % 360f, 0.85f, 0.9f))
        }
        // Pixel-art shine: an L of light pixels in the upper-left quadrant.
        val r = diameter / 2 * p
        val shine = lerp(thumbColor, Color.White, 0.45f)
        drawRect(shine, Offset(x - r + 2 * p, cy - r + 2 * p), Size(2 * p, p))
        drawRect(shine, Offset(x - r + 2 * p, cy - r + 3 * p), Size(p, p))
    }
}
