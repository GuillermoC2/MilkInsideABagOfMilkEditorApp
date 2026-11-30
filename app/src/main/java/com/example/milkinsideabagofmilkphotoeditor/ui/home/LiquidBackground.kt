package com.example.milkinsideabagofmilkphotoeditor.ui.home

import android.provider.Settings
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.milkinsideabagofmilkphotoeditor.appContainer
import com.example.milkinsideabagofmilkphotoeditor.core.render.LiquidBackgroundRenderer
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.MilkPalette
import com.example.milkinsideabagofmilkphotoeditor.ui.theme.PixelUnit

/** How dark the pattern is: 0 = full logo colours, 1 = plain background. */
private const val BackgroundDim = 0.78f

/**
 * Slowly flowing, wavy pixel pattern in the logo's colours, darkened so it doesn't saturate the
 * screen. Only used by the home screen. Pauses with the lifecycle, and shows a still frame when
 * system animations are turned off.
 */
@Composable
fun LiquidBackground(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val pixelPx = with(LocalDensity.current) { PixelUnit.roundToPx().coerceAtLeast(1) }
    val renderer = remember(pixelPx) {
        LiquidBackgroundRenderer(
            context.appContainer.shaderLibrary,
            pixelPx,
            LiquidBackgroundRenderer.Colors(
                fill = MilkPalette.LogoTeal.rgb(),
                line = MilkPalette.LogoPink.rgb(),
                background = MilkPalette.Background.rgb(),
                dim = BackgroundDim,
            ),
        )
    }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(renderer, lifecycle) {
        val animationsOn = Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) > 0f
        renderer.setAnimated(animationsOn)
        val observer = LifecycleEventObserver { _, _ ->
            renderer.setRunning(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            renderer.release()
        }
    }
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false // shows the Compose background until the first frame
                surfaceTextureListener = renderer
            }
        },
        modifier = modifier,
    )
}

private fun Color.rgb() = floatArrayOf(red, green, blue)
