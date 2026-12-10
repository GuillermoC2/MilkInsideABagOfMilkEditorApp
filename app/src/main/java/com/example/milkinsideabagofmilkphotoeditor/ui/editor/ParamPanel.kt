package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.filters.model.AspectRatio
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamGroup
import com.example.milkinsideabagofmilkphotoeditor.ui.components.ParamSlider
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlin.math.roundToInt

/**
 * Control panel generated from the filter definition: one tab per [ParamGroup] present in the
 * filter with one [ParamSlider] per parameter (no per-filter UI code is needed), plus a
 * framing tab with the aspect ratios.
 */
@Composable
fun ParamPanel(
    filter: FilterDefinition,
    values: Map<String, Float>,
    tabs: List<EditorTab>,
    selectedTab: EditorTab,
    onTabSelected: (EditorTab) -> Unit,
    onValueChange: (paramId: String, value: Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onResetParam: (paramId: String) -> Unit,
    aspect: AspectRatio,
    /** Width / height of the uncropped photo, drawn as the "Original" ratio. */
    originalRatio: Float,
    onAspectSelected: (AspectRatio) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        PanelTabs(
            tabs = tabs,
            selected = selectedTab,
            onSelect = onTabSelected,
            modifier = Modifier.fillMaxWidth().padding(horizontal = MilkTheme.spacing.m),
        )
        Spacer(Modifier.height(MilkTheme.spacing.s))

        Box(Modifier.fillMaxWidth().height(PANEL_HEIGHT)) {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    val dir = if (tabs.indexOf(targetState) > tabs.indexOf(initialState)) 1 else -1
                    (slideInHorizontally(MotionTokens.enter()) { it / 5 * dir } + fadeIn(MotionTokens.enter()))
                        .togetherWith(
                            slideOutHorizontally(MotionTokens.exit()) { -it / 5 * dir } + fadeOut(MotionTokens.exit())
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "groupContent",
            ) { tab ->
                if (tab is EditorTab.Frame) {
                    AspectPicker(aspect, originalRatio, onAspectSelected, Modifier.fillMaxSize())
                    return@AnimatedContent
                }
                val group = (tab as EditorTab.Params).group
                Column(
                    verticalArrangement = Arrangement.spacedBy(MilkTheme.spacing.xs),
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
                ) {
                    filter.params.filter { it.group == group }.forEach { param ->
                        ParamSlider(
                            param = param,
                            value = values[param.id] ?: param.default,
                            onValueChange = { onValueChange(param.id, it) },
                            onValueChangeFinished = onValueChangeFinished,
                            onReset = { onResetParam(param.id) },
                        )
                    }
                    Spacer(Modifier.height(MilkTheme.spacing.l))
                }
            }
        }
    }
}

/** Pixel text tabs with a block indicator (filter's muted colour) that slides to the selected one. */
@Composable
private fun PanelTabs(
    tabs: List<EditorTab>,
    selected: EditorTab,
    onSelect: (EditorTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    // x / width in px of each tab, measured after layout.
    val bounds = remember { mutableStateMapOf<EditorTab, Pair<Float, Float>>() }
    val target = bounds[selected]
    val x by animateFloatAsState(target?.first ?: 0f, MotionTokens.snappy(), label = "tabX")
    val w by animateFloatAsState(target?.second ?: 0f, MotionTokens.snappy(), label = "tabW")
    val density = LocalDensity.current

    Box(modifier.horizontalScroll(rememberScrollState())) {
        if (target != null) {
            Box(
                Modifier
                    .offset { IntOffset(x.roundToInt(), 0) }
                    .width(with(density) { w.toDp() })
                    .height(TAB_HEIGHT)
                    .clip(MilkTheme.shapes.pill)
                    .background(MilkTheme.colors.accentMuted),
            )
        }
        Row {
            tabs.forEach { tab ->
                val color by animateColorAsState(
                    if (tab == selected) MilkTheme.colors.content else MilkTheme.colors.contentMuted,
                    MotionTokens.emphasized(), label = "tabColor",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .onPlaced { c -> bounds[tab] = c.positionInParent().x to c.size.width.toFloat() }
                        .height(TAB_HEIGHT)
                        .clip(MilkTheme.shapes.pill)
                        .clickable(role = Role.Tab) { onSelect(tab) }
                        .padding(horizontal = 9.dp),
                ) {
                    Text(tab.label, style = MilkTheme.typography.tab, color = color)
                }
            }
        }
    }
}

private val TAB_HEIGHT = 40.dp
private val PANEL_HEIGHT = 236.dp
