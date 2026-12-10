package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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
import com.example.milkinsideabagofmilkphotoeditor.core.render.ZoomTransform
import com.example.milkinsideabagofmilkphotoeditor.ui.components.drawPixelCircle
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelUnit
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.MotionTokens
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.SharedKeys
import com.example.milkinsideabagofmilkphotoeditor.ui.motion.sharedBoundsIfAvailable
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * GL preview of the edit plus the comparison tools:
 * - press & hold: cross-fade to the original,
 * - [splitMode]: draggable before/after divider (wipes in/out when toggled),
 * plus zoom: pinch with two fingers (also pans), drag with one finger to pan while zoomed,
 * double tap to zoom in / back out.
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
    SideEffect { renderer.setFilter(state.filter, state.values, state.edit.presetId ?: state.filter.id) }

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

    // --- Zoom state ---
    var zoom by remember(projectId) { mutableStateOf(ZoomTransform.Identity) }
    // Keep it valid if the box or the photo size changes (e.g. rotation).
    LaunchedEffect(fit) { zoom = zoom.clamped(fit, boxSize.width, boxSize.height) }
    LaunchedEffect(renderer) { snapshotFlow { zoom }.collect { renderer.setZoom(it) } }
    var zoomAnimation by remember { mutableStateOf<Job?>(null) }
    fun animateZoomTo(target: ZoomTransform) {
        zoomAnimation?.cancel()
        val from = zoom
        zoomAnimation = scope.launch {
            animate(0f, 1f, animationSpec = MotionTokens.emphasized(MotionTokens.Duration.MEDIUM)) { t, _ ->
                zoom = ZoomTransform(
                    from.scale + (target.scale - from.scale) * t,
                    from.offsetX + (target.offsetX - from.offsetX) * t,
                    from.offsetY + (target.offsetY - from.offsetY) * t,
                )
            }
        }
    }
    val shown = zoom.apply(fit)

    Box(
        modifier
            .sharedBoundsIfAvailable(SharedKeys.projectImage(projectId))
            .clipToBounds()
            .onSizeChanged { boxSize = it }
            .pointerInput(splitMode, fit) {
                if (fit.isEmpty) return@pointerInput
                val box = boxSize
                fun moveSplit(x: Float) = scope.launch {
                    val r = zoom.apply(fit)
                    split.snapTo(((x - r.left) / r.width).coerceIn(0.001f, 1f))
                }
                // Previous tap, to detect double taps across gestures.
                var lastTapTime = 0L
                var lastTapPosition = Offset.Zero

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    zoomAnimation?.cancel()
                    val slop = viewConfiguration.touchSlop
                    var multiTouch = false
                    var dragged = false
                    var travel = Offset.Zero
                    var upTime = down.uptimeMillis
                    // Short delay so a pinch or a double tap doesn't flash the original.
                    val holdJob = if (splitMode) null else scope.launch {
                        delay(HOLD_DELAY_MS)
                        holding = true
                    }
                    fun stopHolding() {
                        holdJob?.cancel()
                        holding = false
                    }
                    if (splitMode) moveSplit(down.position.x)

                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            if (!multiTouch) {
                                multiTouch = true
                                stopHolding()
                            }
                            val focus = event.calculateCentroid(useCurrent = false)
                            if (focus != Offset.Unspecified) {
                                val pan = event.calculatePan()
                                zoom = zoom.transformed(
                                    fit, box.width, box.height,
                                    event.calculateZoom(), focus.x, focus.y, pan.x, pan.y,
                                )
                            }
                            event.changes.forEach { it.consume() }
                        } else if (pressed.size == 1) {
                            val change = pressed.first()
                            val delta = change.positionChange()
                            if (!dragged) {
                                travel += delta
                                dragged = travel.getDistance() > slop
                            }
                            if (splitMode && !multiTouch) {
                                moveSplit(change.position.x)
                                change.consume()
                            } else if (dragged && zoom.isZoomed) {
                                stopHolding()
                                zoom = zoom.transformed(
                                    fit, box.width, box.height, 1f, 0f, 0f, delta.x, delta.y,
                                )
                                change.consume()
                            }
                        }
                        event.changes.firstOrNull()?.let { upTime = it.uptimeMillis }
                    } while (event.changes.any { it.pressed })
                    stopHolding()

                    // A clean tap: check for a double tap.
                    if (!splitMode && !multiTouch && !dragged) {
                        val isDouble = upTime - lastTapTime < viewConfiguration.doubleTapTimeoutMillis &&
                            (down.position - lastTapPosition).getDistance() < slop * 4
                        if (isDouble) {
                            lastTapTime = 0L
                            animateZoomTo(
                                if (zoom.isZoomed) {
                                    ZoomTransform.Identity
                                } else {
                                    ZoomTransform.Identity.transformed(
                                        fit, box.width, box.height,
                                        ZoomTransform.DOUBLE_TAP_SCALE, down.position.x, down.position.y,
                                    )
                                },
                            )
                        } else {
                            lastTapTime = upTime
                            lastTapPosition = down.position
                        }
                    }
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

        if (split.value > 0f && !shown.isEmpty) {
            SplitDivider(shown, boxSize, split.value)
        }
    }
}

@Composable
private fun SplitDivider(photo: FitRect, box: IntSize, split: Float) {
    val accent = MilkTheme.colors.accent
    // Visible part of the (possibly zoomed) photo.
    val top = max(photo.top, 0)
    val bottom = min(photo.bottom, box.height)
    val left = max(photo.left, 0)
    val rightMargin = max(box.width - photo.right, 0)
    Canvas(Modifier.fillMaxSize()) {
        val p = PixelUnit.roundToPx().coerceAtLeast(1).toFloat()
        // Snap to the UI pixel grid so the divider reads as pixel art.
        val x = ((photo.left + photo.width * split) / p).roundToInt() * p
        val cy = (((top + bottom) / 2f) / p).roundToInt() * p
        val height = (bottom - top).toFloat()
        drawRect(Color.Black, Offset(x - p * 1.5f, top.toFloat()), Size(p * 3, height))
        drawRect(Color.White, Offset(x - p / 2f, top.toFloat()), Size(p, height))
        drawPixelCircle(Offset(x, cy), 10, p, Color.White, outline = Color.Black)
        drawPixelCircle(Offset(x, cy), 8, p, accent)
    }
    val labelAlpha = (split * 6f).coerceIn(0f, 1f)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = labelAlpha }) {
        CompareLabel("ANTES", Modifier.offset { IntOffset(left, top) })
        CompareLabel(
            "DESPUÉS",
            Modifier.align(Alignment.TopEnd).offset { IntOffset(-rightMargin, top) },
        )
    }
}

/** Press time before the original is shown, so pinches and double taps don't flash it. */
private const val HOLD_DELAY_MS = 120L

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
