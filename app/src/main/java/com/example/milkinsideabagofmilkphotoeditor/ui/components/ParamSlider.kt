package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterParam
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamKind
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlin.math.abs

/**
 * Slider row generated from a [FilterParam]: label, formatted value and a [MilkSlider] styled
 * after the parameter kind. Snaps magnetically (with a haptic tick) to the default value.
 */
@Composable
fun ParamSlider(
    param: FilterParam,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val isDefault = value == param.default
    val valueColor by animateColorAsState(
        // Accent lightened so dark palette colours stay readable as text.
        if (isDefault) MilkTheme.colors.contentMuted else lerp(MilkTheme.colors.accent, Color.White, 0.45f),
        MotionTokens.emphasized(), label = "valueColor",
    )
    val style = remember(param) {
        when (param.kind) {
            ParamKind.LINEAR -> SliderTrackStyle.Linear
            ParamKind.BIPOLAR -> SliderTrackStyle.Bipolar(param.fraction(0f))
            ParamKind.HUE -> SliderTrackStyle.Hue(param.min, param.max)
        }
    }
    val defaultFraction = param.fraction(param.default)
    val reset by rememberUpdatedState {
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        onReset()
    }

    Column(modifier.padding(horizontal = MilkTheme.spacing.l)) {
        // Double tap on the name/value row (like on the slider) = back to the default value.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { reset() }) }
                .padding(horizontal = 2.dp),
        ) {
            Text(param.label, style = MilkTheme.typography.label, color = MilkTheme.colors.content)
            Spacer(Modifier.weight(1f))
            Text(param.format(value), style = MilkTheme.typography.value, color = valueColor)
        }
        MilkSlider(
            fraction = param.fraction(value),
            onFractionChange = { f ->
                // Magnetic default: within 1.5 % of the default value, stick to it.
                val snapped = if (abs(f - defaultFraction) < SNAP_DISTANCE) defaultFraction else f
                val newValue = param.valueAt(snapped)
                if (newValue != value) {
                    if (newValue == param.default) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                    onValueChange(newValue)
                }
            },
            style = style,
            onDragEnd = onValueChangeFinished,
            onDoubleTap = { reset() },
        )
    }
}

private const val SNAP_DISTANCE = 0.015f
