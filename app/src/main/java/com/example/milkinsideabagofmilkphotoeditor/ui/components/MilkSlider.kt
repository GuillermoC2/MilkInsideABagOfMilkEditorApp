package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlin.math.max
import kotlin.math.min

/** Visual style of a [MilkSlider] track. */
sealed interface SliderTrackStyle {
    /** Filled from the start. */
    data object Linear : SliderTrackStyle

    /** Filled from [originFraction] (the neutral value) towards the thumb. */
    data class Bipolar(val originFraction: Float) : SliderTrackStyle

    /** Whole track painted with the hue spectrum between [fromHue] and [toHue] degrees. */
    data class Hue(val fromHue: Float, val toHue: Float) : SliderTrackStyle
}

/**
 * Fully custom slider drawn on a Canvas (no Material), so its look can be changed freely.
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
    accent: Color = MilkTheme.colors.accent,
    trackColor: Color = MilkTheme.colors.sliderTrack,
    thumbColor: Color = MilkTheme.colors.content,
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

    val trackHeight by animateDpAsState(if (dragging) 6.dp else 3.dp, MotionTokens.snappy(), label = "track")
    val thumbRadius by animateDpAsState(if (dragging) 11.dp else 8.dp, MotionTokens.bouncy(), label = "thumb")

    // Hue gradient is rebuilt only when the range changes.
    val hueBrush = remember(style) {
        (style as? SliderTrackStyle.Hue)?.let { hue ->
            Brush.horizontalGradient(List(13) { i ->
                val h = hue.fromHue + (hue.toHue - hue.fromHue) * i / 12f
                Color.hsv(((h % 360f) + 360f) % 360f, 0.85f, 1f)
            })
        }
    }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(36.dp)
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
                        val usable = size.width - 2 * thumbRadius.toPx()
                        position = (position + dx / max(usable, 1f)).coerceIn(0f, 1f)
                        onChange(position)
                    },
                )
            },
    ) {
        val r = thumbRadius.toPx()
        val th = trackHeight.toPx()
        val left = r
        val right = size.width - r
        val cy = size.height / 2
        val x = left + (right - left) * shown.coerceIn(0f, 1f)
        val corner = CornerRadius(th / 2)

        // Track
        if (hueBrush != null) {
            drawRoundRect(hueBrush, Offset(left, cy - th / 2), Size(right - left, th), corner)
        } else {
            drawRoundRect(trackColor, Offset(left, cy - th / 2), Size(right - left, th), corner)
            val origin = when (style) {
                is SliderTrackStyle.Bipolar -> left + (right - left) * style.originFraction
                else -> left
            }
            val start = min(origin, x)
            val end = max(origin, x)
            if (end - start > 0.5f) {
                drawRoundRect(accent, Offset(start, cy - th / 2), Size(end - start, th), corner)
            }
            if (style is SliderTrackStyle.Bipolar) {
                // Tick at the neutral value
                drawCircle(trackColor.copy(alpha = 0.9f), radius = th, center = Offset(origin, cy))
            }
        }

        // Thumb (halo + body)
        drawCircle(accent.copy(alpha = if (dragging) 0.25f else 0f), radius = r * 1.9f, center = Offset(x, cy))
        drawCircle(thumbColor, radius = r, center = Offset(x, cy))
        if (hueBrush != null) {
            val hue = (style as SliderTrackStyle.Hue).let { it.fromHue + (it.toHue - it.fromHue) * shown }
            drawCircle(Color.hsv(((hue % 360f) + 360f) % 360f, 0.85f, 1f), radius = r * 0.6f, center = Offset(x, cy))
        }
    }
}
