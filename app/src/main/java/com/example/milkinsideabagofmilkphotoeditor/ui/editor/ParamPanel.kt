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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.R
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamGroup
import com.example.milkinsideabagofmilkphotoeditor.ui.components.MilkIconButton
import com.example.milkinsideabagofmilkphotoeditor.ui.components.ParamSlider
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlin.math.roundToInt

/**
 * Slider panel generated from the filter definition: one tab per [ParamGroup] present in the
 * filter and one [ParamSlider] per parameter. No per-filter UI code is needed.
 */
@Composable
fun ParamPanel(
    filter: FilterDefinition,
    values: Map<String, Float>,
    selectedGroup: ParamGroup,
    onGroupSelected: (ParamGroup) -> Unit,
    onValueChange: (paramId: String, value: Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    onResetParam: (paramId: String) -> Unit,
    onResetAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(start = MilkTheme.spacing.l, end = MilkTheme.spacing.s),
        ) {
            GroupTabs(
                groups = filter.groups(),
                selected = selectedGroup,
                onSelect = onGroupSelected,
                modifier = Modifier.weight(1f),
            )
            MilkIconButton(
                icon = R.drawable.ic_reset,
                contentDescription = stringResource(R.string.action_reset),
                onClick = onResetAll,
                enabled = values != filter.defaults(),
            )
        }
        Spacer(Modifier.height(MilkTheme.spacing.s))

        Box(Modifier.fillMaxWidth().height(PANEL_HEIGHT)) {
            AnimatedContent(
                targetState = selectedGroup,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(MotionTokens.enter()) { it / 5 * dir } + fadeIn(MotionTokens.enter()))
                        .togetherWith(
                            slideOutHorizontally(MotionTokens.exit()) { -it / 5 * dir } + fadeOut(MotionTokens.exit())
                        )
                        .using(SizeTransform(clip = false))
                },
                label = "groupContent",
            ) { group ->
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

/** Text tabs with a pill indicator that slides (spring) to the selected one. */
@Composable
private fun GroupTabs(
    groups: List<ParamGroup>,
    selected: ParamGroup,
    onSelect: (ParamGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    // x / width in px of each tab, measured after layout.
    val bounds = remember { mutableStateMapOf<ParamGroup, Pair<Float, Float>>() }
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
                    .background(MilkTheme.colors.accent.copy(alpha = 0.2f)),
            )
        }
        Row {
            groups.forEach { group ->
                val color by animateColorAsState(
                    if (group == selected) MilkTheme.colors.accent else MilkTheme.colors.contentMuted,
                    MotionTokens.emphasized(), label = "tabColor",
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .onPlaced { c -> bounds[group] = c.positionInParent().x to c.size.width.toFloat() }
                        .height(TAB_HEIGHT)
                        .clip(MilkTheme.shapes.pill)
                        .clickable(role = Role.Tab) { onSelect(group) }
                        .padding(horizontal = 14.dp),
                ) {
                    Text(group.label, style = MilkTheme.typography.label, color = color)
                }
            }
        }
    }
}

private val TAB_HEIGHT = 34.dp
private val PANEL_HEIGHT = 236.dp
