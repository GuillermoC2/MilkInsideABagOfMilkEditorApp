package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.filters.model.AspectRatio
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlin.math.max
import kotlin.math.roundToInt

/** Row of aspect ratio cards; each one shows its proportions as a pixel rectangle. */
@Composable
fun AspectPicker(
    selected: AspectRatio,
    originalRatio: Float,
    onSelect: (AspectRatio) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(MilkTheme.spacing.s),
        modifier = modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = MilkTheme.spacing.l, vertical = MilkTheme.spacing.s),
    ) {
        AspectRatio.entries.forEach { ratio ->
            val shape = if (ratio == AspectRatio.ORIGINAL) originalRatio
            else ratio.width.toFloat() / ratio.height
            AspectCard(ratio.label, shape, ratio == selected, onClick = { onSelect(ratio) })
        }
    }
}

@Composable
private fun AspectCard(label: String, ratio: Float, selected: Boolean, onClick: () -> Unit) {
    val colors = MilkTheme.colors
    val px = MilkTheme.shapes.pixel
    val shape = MilkTheme.shapes.medium
    val border by animateColorAsState(
        if (selected) colors.accent else colors.outline, MotionTokens.emphasized(), label = "aspectBorder",
    )
    val ink by animateColorAsState(
        if (selected) colors.accent else colors.contentMuted, MotionTokens.emphasized(), label = "aspectInk",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.selectable(
            selected = selected,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            role = Role.RadioButton,
            onClick = onClick,
        ),
    ) {
        Box(
            Modifier
                .size(CARD_SIZE)
                .clip(shape)
                .background(if (selected) colors.surfaceHigh else Color.Transparent)
                .border(px, border, shape),
            contentAlignment = Alignment.Center,
        ) {
            RatioGlyph(ratio, ink, filled = selected)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MilkTheme.typography.caption,
            color = if (selected) colors.content else colors.contentMuted,
        )
    }
}

/** Rectangle with the given width / height on the pixel grid, at most [GLYPH_PIXELS] wide or tall. */
@Composable
private fun RatioGlyph(ratio: Float, color: Color, filled: Boolean) {
    val px = MilkTheme.shapes.pixel
    Canvas(Modifier.size(px * GLYPH_PIXELS)) {
        // Whole device pixels, so the outline has no antialiased seams.
        val p = px.roundToPx().coerceAtLeast(1).toFloat()
        val w = if (ratio >= 1f) GLYPH_PIXELS else max(3, (GLYPH_PIXELS * ratio).roundToInt())
        val h = if (ratio >= 1f) max(3, (GLYPH_PIXELS / ratio).roundToInt()) else GLYPH_PIXELS
        val left = ((GLYPH_PIXELS - w) / 2) * p
        val top = ((GLYPH_PIXELS - h) / 2) * p
        if (filled) {
            drawRect(color, Offset(left, top), Size(w * p, h * p))
        } else {
            drawRect(color, Offset(left, top), Size(w * p, p))
            drawRect(color, Offset(left, top + (h - 1) * p), Size(w * p, p))
            drawRect(color, Offset(left, top), Size(p, h * p))
            drawRect(color, Offset(left + (w - 1) * p, top), Size(p, h * p))
        }
    }
}

private const val GLYPH_PIXELS = 10
private val CARD_SIZE = 56.dp
