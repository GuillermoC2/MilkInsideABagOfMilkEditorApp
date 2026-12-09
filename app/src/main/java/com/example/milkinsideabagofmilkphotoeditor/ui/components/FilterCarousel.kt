package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.R
import com.example.milkinsideabagofmilkphotoeditor.data.preset.FilterPreset
import com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme

private val CardSize = 76.dp

/**
 * Horizontal list of filters, then the user's saved configurations, then a "+" box that saves
 * the current one. Every card is previewed on the user's own photo.
 */
@Composable
fun FilterCarousel(
    filters: List<FilterDefinition>,
    selectedId: String,
    thumbnails: Map<String, ImageBitmap>,
    onSelect: (FilterDefinition) -> Unit,
    presets: List<FilterPreset>,
    activePresetId: String?,
    presetThumbnails: Map<String, ImageBitmap>,
    onApplyPreset: (FilterPreset) -> Unit,
    onPresetOptions: (FilterPreset) -> Unit,
    onAddPreset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    // A preset was just saved: scroll so the new card (and the "+" after it) is visible.
    val lastCount = remember { mutableIntStateOf(-1) }
    LaunchedEffect(presets.size) {
        if (lastCount.intValue in 0 until presets.size) {
            listState.animateScrollToItem(filters.size + 1 + presets.size) // +1: the separator
        }
        lastCount.intValue = presets.size
    }

    LazyRow(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = MilkTheme.spacing.l),
        horizontalArrangement = Arrangement.spacedBy(MilkTheme.spacing.m),
    ) {
        items(filters, key = { it.id }) { filter ->
            CarouselCard(
                label = filter.name,
                accent = Color(filter.theme.accent),
                accentMuted = Color(filter.theme.accentMuted),
                selected = filter.id == selectedId,
                thumbnail = thumbnails[filter.id],
                onClick = { onSelect(filter) },
            )
        }
        item(key = "separator") { CarouselSeparator() }
        items(presets, key = { "preset:" + it.id }) { preset ->
            val theme = FilterRegistry.get(preset.filterId).theme
            CarouselCard(
                label = preset.name,
                accent = Color(theme.accent),
                accentMuted = Color(theme.accentMuted),
                selected = preset.id == activePresetId,
                thumbnail = presetThumbnails[preset.id],
                onClick = { onApplyPreset(preset) },
                onLongClick = { onPresetOptions(preset) },
                limitLabel = true,
                modifier = Modifier.animateItem(),
            )
        }
        item(key = "add") {
            AddPresetCard(onAddPreset, Modifier.animateItem())
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CarouselCard(
    label: String,
    accent: Color,
    accentMuted: Color,
    selected: Boolean,
    thumbnail: ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    limitLabel: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val haptics = LocalHapticFeedback.current
    val px = MilkTheme.shapes.pixel
    val shape = MilkTheme.shapes.medium
    // Selected card is lifted onto a hard shadow in the filter's own colours.
    val lift by animateDpAsState(if (selected) px * 2 else 0.dp, MotionTokens.snappy(), label = "lift")
    val borderColor by animateColorAsState(
        if (selected) accent else MilkTheme.colors.outline, MotionTokens.emphasized(), label = "border",
    )
    val labelColor by animateColorAsState(
        if (selected) MilkTheme.colors.content else MilkTheme.colors.contentMuted,
        MotionTokens.emphasized(), label = "label",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(top = px * 2, end = px * 2)
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
                onLongClick = onLongClick?.let { longClick ->
                    {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        longClick()
                    }
                },
            ),
    ) {
        Box(
            Modifier
                .size(CardSize)
                .offset(x = -lift, y = -lift)
                .pixelShadow(shape, accentMuted, offset = lift)
                .clip(shape)
                .background(MilkTheme.colors.surfaceHigh)
                .border(px, borderColor, shape),
        ) {
            Crossfade(thumbnail, animationSpec = MotionTokens.emphasized(), label = "thumb") { bmp ->
                if (bmp != null) {
                    Image(
                        bmp, label,
                        contentScale = ContentScale.Crop,
                        filterQuality = FilterQuality.None, // keep the filter's pixels crisp
                        modifier = Modifier.fillMaxSize().padding(px),
                    )
                } else {
                    Box(Modifier.fillMaxSize().background(accentMuted))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            label,
            style = MilkTheme.typography.caption,
            color = labelColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = if (limitLabel) Modifier.width(CardSize + px * 2) else Modifier,
        )
    }
}

/** One-pixel vertical line between the built-in filters and the user's saved configurations. */
@Composable
private fun CarouselSeparator() {
    val px = MilkTheme.shapes.pixel
    Box(
        Modifier
            .padding(top = px * 2, end = px * 2) // same top as the cards, so it lines up with them
            .width(px)
            .height(CardSize)
            .background(MilkTheme.colors.neutral.copy(alpha = 0.6f)),
    )
}

/** Empty box with a grey pixel border and a "+" in the middle: saves the current configuration. */
@Composable
private fun AddPresetCard(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val px = MilkTheme.shapes.pixel
    val shape = MilkTheme.shapes.medium
    val grey = MilkTheme.colors.neutral
    val label = stringResource(R.string.preset_add)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .padding(top = px * 2, end = px * 2)
            .clickable(interaction, indication = null, role = Role.Button, onClickLabel = label, onClick = onClick),
    ) {
        Box(
            Modifier
                .size(CardSize)
                .offset(y = if (pressed) px else 0.dp) // pixels snap down while pressed
                .clip(shape)
                .background(if (pressed) MilkTheme.colors.surfaceHigh else Color.Transparent)
                .border(px, grey, shape),
            contentAlignment = Alignment.Center,
        ) {
            PixelPlus(grey)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MilkTheme.typography.caption, color = MilkTheme.colors.contentMuted)
    }
}

/** A "+" drawn on the pixel grid: 8 pixels long, 2 thick. */
@Composable
private fun PixelPlus(color: Color) {
    val px = MilkTheme.shapes.pixel
    Canvas(Modifier.size(px * 8)) {
        val p = px.toPx()
        drawRect(color, Offset(3 * p, 0f), Size(2 * p, 8 * p))
        drawRect(color, Offset(0f, 3 * p), Size(8 * p, 2 * p))
    }
}
