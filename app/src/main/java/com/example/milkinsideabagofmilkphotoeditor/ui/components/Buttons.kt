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
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelUnit

/** Icons are PixelIconGrid x PixelIconGrid pixels (see tools/pixel_icons). */
private const val PixelIconGrid = 9

/**
 * Pixel-art icon. One icon pixel = [PixelUnit] rounded to whole device pixels, so every pixel is
 * the same size and its edges fall exactly on the screen grid (a plain 24dp Icon would scale the
 * grid by a fractional factor and blur/unevenly size the pixels).
 */
@Composable
fun PixelIcon(@DrawableRes icon: Int, contentDescription: String?, tint: Color, modifier: Modifier = Modifier) {
    val size = with(LocalDensity.current) {
        (PixelUnit.roundToPx().coerceAtLeast(1) * PixelIconGrid).toDp()
    }
    Icon(painterResource(icon), contentDescription, tint = tint, modifier = modifier.size(size))
}

/** Squash on press, bounce back on release. Reusable on any clickable. */
@Composable
fun Modifier.pressScale(interaction: MutableInteractionSource, pressedScale: Float = 0.9f): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) pressedScale else 1f, MotionTokens.bouncy(), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}

/**
 * Pixel icon button. Pressing pushes it down onto its hard shadow (no smooth scaling: pixels
 * snap). [active] fills it with the accent colour (e.g. compare mode on).
 */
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
    val pressed by interaction.collectIsPressedAsState()
    val colors = MilkTheme.colors
    val shape = MilkTheme.shapes.small
    val px = MilkTheme.shapes.pixel
    val tint by animateColorAsState(
        if (enabled) colors.content else colors.contentMuted.copy(alpha = 0.35f),
        MotionTokens.emphasized(), label = "tint",
    )
    val bg by animateColorAsState(
        if (active) colors.accent else Color.Transparent, MotionTokens.emphasized(), label = "bg",
    )
    val down = pressed && enabled
    Box(
        modifier
            .size(44.dp)
            .offset(y = if (down) px else 0.dp)
            .pixelShadow(shape, if (active && !down) colors.accentMuted else Color.Transparent)
            .clip(shape)
            .background(if (down && !active) colors.surfaceHigh else bg)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PixelIcon(icon, contentDescription, tint)
    }
}

/**
 * Large pixel button with icon + label and a hard drop shadow; it sinks onto the shadow while
 * pressed. [filled] = accent background, otherwise outlined.
 */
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
    val pressed by interaction.collectIsPressedAsState()
    val colors = MilkTheme.colors
    val shape = MilkTheme.shapes.pill
    val px = MilkTheme.shapes.pixel
    // Both palette accents are dark enough for light text.
    val content = colors.content
    val down = pressed && enabled
    Row(
        modifier
            .height(56.dp)
            .offset(x = if (down) px else 0.dp, y = if (down) px else 0.dp)
            .pixelShadow(shape, if (filled) colors.accentMuted else colors.shadow, offset = if (down) 0.dp else px)
            .clip(shape)
            .then(
                if (filled) Modifier.background(colors.accent)
                else Modifier.background(colors.surface).border(px, colors.outline, shape)
            )
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        PixelIcon(icon, null, content)
        Spacer(Modifier.width(10.dp))
        Text(text, style = MilkTheme.typography.title, color = content)
    }
}
