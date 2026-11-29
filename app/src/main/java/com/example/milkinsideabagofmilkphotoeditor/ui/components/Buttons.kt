package com.example.milkinsideabagofmilkphotoeditor.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme

/** Squash on press, bounce back on release. Reusable on any clickable. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.9f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, MotionTokens.bouncy(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

@Composable
fun MilkIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    active: Boolean = false,
) {
    val interaction = remember { MutableInteractionSource() }
    val tint by animateColorAsState(
        when {
            !enabled -> MilkTheme.colors.contentMuted.copy(alpha = 0.35f)
            active -> MilkTheme.colors.onAccent
            else -> MilkTheme.colors.content
        },
        MotionTokens.emphasized(), label = "tint",
    )
    val bg by animateColorAsState(
        if (active) MilkTheme.colors.accent else Color.Transparent,
        MotionTokens.emphasized(), label = "bg",
    )
    Box(
        modifier
            .size(44.dp)
            .pressScale(interaction)
            .clip(MilkTheme.shapes.pill)
            .background(bg)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Large pill button with icon + label. [filled] = accent background, otherwise outlined. */
@Composable
fun MilkPillButton(
    text: String,
    @DrawableRes icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    filled: Boolean = true,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val colors = MilkTheme.colors
    val content = if (filled) colors.onAccent else colors.content
    Row(
        modifier
            .height(56.dp)
            .pressScale(interaction, pressedScale = 0.94f)
            .clip(MilkTheme.shapes.pill)
            .then(
                if (filled) Modifier.background(colors.accent)
                else Modifier.border(1.dp, colors.outline, MilkTheme.shapes.pill).background(colors.surface)
            )
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        Icon(painterResource(icon), null, tint = content, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(text, style = MilkTheme.typography.title, color = content)
    }
}
