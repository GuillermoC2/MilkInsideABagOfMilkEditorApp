package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.example.milkinsideabagofmilkphotoeditor.appContainer
import com.example.milkinsideabagofmilkphotoeditor.core.render.FitRect
import com.example.milkinsideabagofmilkphotoeditor.core.render.PreviewRenderer
import com.example.milkinsideabagofmilkphotoeditor.ui.components.drawPixelCircle
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelUnit
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.SharedKeys
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.sharedBoundsIfAvailable
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * GL preview of the edit plus the comparison tools:
 * - press & hold: cross-fade to the original,
 * - [splitMode]: draggable before/after divider (wipes in/out when toggled).
 * The gallery thumbnail is shown underneath until the first GL frame, then the GL view fades in.
 */
@Composable
fun EditorPreview(
    state: EditorUiState,
    projectId: String,
    thumbnailKey: String?,
    splitMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val renderer = remember {
        PreviewRenderer(context.appContainer.shaderLibrary).apply {
            transitionMillis = MotionTokens.Duration.FILTER_TRANSITION.toLong()
        }
    }
    var glVisible by remember { mutableStateOf(false) }
    DisposableEffect(renderer) {
        renderer.onFirstFrame = { glVisible = true }
        onDispose { renderer.release() }
    }

    val preview = state.preview
    LaunchedEffect(preview) { if (preview != null) renderer.setImage(preview) }
    // Every recomposition with new values pushes them to the GL thread (cheap, coalesced).
    SideEffect { renderer.setFilter(state.filter, state.values) }

    // --- Comparison state ---
    var holding by remember { mutableStateOf(false) }
    val originalMix = animateFloatAsState(
        if (holding) 1f else 0f, MotionTokens.emphasized(MotionTokens.Duration.SHORT), label = "originalMix",
    )
    val split = remember { Animatable(0f) }
    LaunchedEffect(splitMode) {
        split.animateTo(if (splitMode) 0.5f else 0f, MotionTokens.emphasized(MotionTokens.Duration.LONG))
    }
    // Feed animations to GL without recomposing.
    LaunchedEffect(renderer) {
        snapshotFlow { split.value to originalMix.value }.collect { (s, m) -> renderer.setCompare(s, m) }
    }

    val glAlpha by animateFloatAsState(
        if (glVisible) 1f else 0f, MotionTokens.emphasized(MotionTokens.Duration.MEDIUM), label = "glAlpha",
    )
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val fit = FitRect.contain(state.imageWidth, state.imageHeight, boxSize.width, boxSize.height)
    val scope = rememberCoroutineScope()

    Box(
        modifier
            .sharedBoundsIfAvailable(SharedKeys.projectImage(projectId))
            .onSizeChanged { boxSize = it }
            .pointerInput(splitMode, fit) {
                if (splitMode && !fit.isEmpty) {
                    fun move(x: Float) = scope.launch {
                        split.snapTo(((x - fit.left) / fit.width).coerceIn(0.001f, 1f))
                    }
                    detectDragGestures(
                        onDragStart = { move(it.x) },
                        onDrag = { change, _ -> change.consume(); move(change.position.x) },
                    )
                } else {
                    detectTapGestures(onPress = {
                        holding = true
                        tryAwaitRelease()
                        holding = false
                    })
                }
            },
    ) {
        if (glAlpha < 1f) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(context.appContainer.projectRepository.thumbnailFile(projectId))
                    .apply { thumbnailKey?.let { memoryCacheKey(it) } }
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        AndroidView(
            factory = { ctx ->
                TextureView(ctx).apply {
                    isOpaque = false
                    surfaceTextureListener = renderer
                }
            },
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = glAlpha },
        )

        if (split.value > 0f && !fit.isEmpty) {
            SplitDivider(fit, split.value)
        }
    }
}

@Composable
private fun SplitDivider(fit: FitRect, split: Float) {
    val accent = MilkTheme.colors.accent
    Canvas(Modifier.fillMaxSize()) {
        val p = PixelUnit.toPx()
        // Snap to the UI pixel grid so the divider reads as pixel art.
        val x = ((fit.left + fit.width * split) / p).roundToInt() * p
        val cy = ((fit.top + fit.height / 2f) / p).roundToInt() * p
        drawRect(Color.Black, Offset(x - p * 1.5f, fit.top.toFloat()), Size(p * 3, fit.height.toFloat()))
        drawRect(Color.White, Offset(x - p / 2f, fit.top.toFloat()), Size(p, fit.height.toFloat()))
        drawPixelCircle(Offset(x, cy), 10, p, Color.White, outline = Color.Black)
        drawPixelCircle(Offset(x, cy), 8, p, accent)
    }
    val labelAlpha = (split * 6f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = labelAlpha }) {
        CompareLabel("ANTES", Modifier.offset { IntOffset(fit.left, fit.top) })
        CompareLabel(
            "DESPUÉS",
            // The fit rect is centred, so its right margin equals fit.left.
            Modifier.align(Alignment.TopEnd).offset { IntOffset(-fit.left, fit.top) },
        )
    }
}

@Composable
private fun CompareLabel(text: String, modifier: Modifier) {
    Text(
        text,
        style = MilkTheme.typography.caption,
        color = Color.White,
        modifier = modifier
            .padding(10.dp)
            .clip(MilkTheme.shapes.pill)
            .background(Color(0x66000000))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Fading hint shown once the preview is ready. */
@Composable
fun CompareHint(visible: Boolean, text: String, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MotionTokens.enter()),
        exit = fadeOut(MotionTokens.exit(MotionTokens.Duration.LONG)),
        modifier = modifier,
    ) {
        CompareLabel(text, Modifier)
    }
}
