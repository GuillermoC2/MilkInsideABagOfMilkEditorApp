package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme

/** Horizontal list of filters, each previewed on the user's own photo. */
@Composable
fun FilterCarousel(
    filters: List<FilterDefinition>,
    selectedId: String,
    thumbnails: Map<String, ImageBitmap>,
    onSelect: (FilterDefinition) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = MilkTheme.spacing.l),
        horizontalArrangement = Arrangement.spacedBy(MilkTheme.spacing.m),
    ) {
        items(filters, key = { it.id }) { filter ->
            FilterCard(
                filter = filter,
                selected = filter.id == selectedId,
                thumbnail = thumbnails[filter.id],
                onClick = { onSelect(filter) },
            )
        }
    }
}

@Composable
private fun FilterCard(
    filter: FilterDefinition,
    selected: Boolean,
    thumbnail: ImageBitmap?,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val accent = Color(filter.accentArgb)
    val scale by animateFloatAsState(if (selected) 1f else 0.9f, MotionTokens.bouncy(), label = "scale")
    val borderColor by animateColorAsState(
        if (selected) accent else Color.Transparent, MotionTokens.emphasized(), label = "border",
    )
    val labelColor by animateColorAsState(
        if (selected) MilkTheme.colors.content else MilkTheme.colors.contentMuted,
        MotionTokens.emphasized(), label = "label",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .pressScale(interaction, 0.92f)
            .clickable(interaction, indication = null, role = Role.Tab, onClick = onClick),
    ) {
        Box(
            Modifier
                .size(76.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .border(2.dp, borderColor, MilkTheme.shapes.medium)
                .clip(MilkTheme.shapes.medium)
                .background(MilkTheme.colors.surfaceHigh),
        ) {
            Crossfade(thumbnail, animationSpec = MotionTokens.emphasized(), label = "thumb") { bmp ->
                if (bmp != null) {
                    Image(bmp, filter.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.18f)))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(filter.name, style = MilkTheme.typography.caption, color = labelColor)
    }
}
