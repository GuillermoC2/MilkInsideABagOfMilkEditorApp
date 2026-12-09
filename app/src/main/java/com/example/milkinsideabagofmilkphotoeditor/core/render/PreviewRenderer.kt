package com.example.milkinsideabagofmilkphotoeditor.core.render

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import com.example.milkinsideabagofmilkphotoeditor.core.gl.EglCore
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlFramebuffer
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlTexture
import com.example.milkinsideabagofmilkphotoeditor.core.gl.ShaderLibrary
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/**
 * Real-time preview: renders the filter into a [TextureView] on a dedicated GL thread.
 *
 * Public methods are called from the main thread and are cheap: they swap an immutable
 * [FrameParams] snapshot and queue one redraw (redraws coalesce, so dragging a slider
 * at 120 Hz never piles up work). The GL context lives as long as this object, so the photo
 * texture survives the TextureView being detached/reattached (e.g. during animations).
 *
 * Switching to another look (a filter or a saved configuration, see [setFilter]'s lookId) plays a
 * glitch/pixel transition (transition_glitch.frag) from the last frame of the old look to the new
 * one, animated on the GL thread's Choreographer.
 */
class PreviewRenderer(private val shaders: ShaderLibrary) : TextureView.SurfaceTextureListener {

    /** What to draw. Replaced atomically from the main thread, read on the GL thread. */
    private data class FrameParams(
        val filter: FilterDefinition? = null,
        val values: Map<String, Float> = emptyMap(),
        val lookId: String? = null,
        val split: Float = 0f,
        val originalMix: Float = 0f,
        val zoom: ZoomTransform = ZoomTransform.Identity,
    )

    /** Inputs of the last filter render; while they don't change (e.g. pinching) it is reused. */
    private data class RenderKey(
        val filter: FilterDefinition,
        val values: Map<String, Float>,
        val width: Int,
        val height: Int,
    )

    private val thread = HandlerThread("MilkPreviewGL").apply { start() }
    private val glHandler = Handler(thread.looper)
    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile private var frame = FrameParams()
    private val renderQueued = AtomicBoolean(false)

    /** Invoked on the main thread once the first frame of a newly set image is on screen. */
    var onFirstFrame: (() -> Unit)? = null

    /** Duration of the filter-change transition; 0 disables it. */
    @Volatile var transitionMillis: Long = 500L

    // ---- GL thread state ----
    private var egl: EglCore? = null
    private var pbuffer: EGLSurface? = null
    private var window: EGLSurface? = null
    private var pipeline: FilterPipeline? = null
    private var source: GlTexture? = null
    private var viewWidth = 0
    private var viewHeight = 0
    private var firstFrameDelivered = false
    private var lastLookId: String? = null
    private var renderedKey: RenderKey? = null
    private var rendered: GlFramebuffer? = null
    private var transitionStart = NO_TRANSITION
    private var transitionSeed = 0f
    private var choreographer: Choreographer? = null
    private var animationFrameScheduled = false

    init {
        glHandler.post {
            val core = EglCore()
            egl = core
            pbuffer = core.createPbufferSurface().also { core.makeCurrent(it) }
            pipeline = FilterPipeline(shaders)
        }
    }

    // ---------------------------------------------------------------- main-thread API

    /** Uploads the photo to draw. The bitmap must stay valid (not recycled) until uploaded. */
    fun setImage(bitmap: Bitmap) {
        glHandler.post {
            makeCurrent()
            source?.release()
            source = GlTexture.fromBitmap(bitmap, mipmaps = true)
            firstFrameDelivered = false
            renderedKey = null
            lastLookId = null // a new photo appears without transition
            transitionStart = NO_TRANSITION
            drawFrame()
        }
    }

    /**
     * @param lookId identifies what the user selected; changing it plays the transition. Defaults
     *   to the filter id; saved configurations pass their own id, since they share their base
     *   filter but are a different look.
     */
    fun setFilter(filter: FilterDefinition, values: Map<String, Float>, lookId: String = filter.id) {
        frame = frame.copy(filter = filter, values = values, lookId = lookId)
        requestRender()
    }

    /** @param split 0..1 position of the before/after divider (0 = off). */
    fun setCompare(split: Float, originalMix: Float) {
        if (split == frame.split && originalMix == frame.originalMix) return
        frame = frame.copy(split = split, originalMix = originalMix)
        requestRender()
    }

    fun setZoom(zoom: ZoomTransform) {
        if (zoom == frame.zoom) return
        frame = frame.copy(zoom = zoom)
        requestRender()
    }

    fun requestRender() {
        if (renderQueued.compareAndSet(false, true)) {
            glHandler.post {
                renderQueued.set(false)
                drawFrame()
            }
        }
    }

    fun release() {
        onFirstFrame = null
        glHandler.post {
            pipeline?.release()
            source?.release()
            egl?.let { core ->
                window?.let { core.destroySurface(it) }
                pbuffer?.let { core.destroySurface(it) }
                core.release()
            }
            rendered = null; renderedKey = null
            pipeline = null; source = null; window = null; pbuffer = null; egl = null
        }
        thread.quitSafely()
    }

    // ---------------------------------------------------------------- TextureView callbacks

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        glHandler.post {
            val core = egl ?: return@post
            window = core.createWindowSurface(surface)
            viewWidth = width
            viewHeight = height
            drawFrame()
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        glHandler.post {
            viewWidth = width
            viewHeight = height
            drawFrame()
        }
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        // The GL thread must stop using the surface before the TextureView releases it.
        val done = CountDownLatch(1)
        val posted = glHandler.post {
            window?.let { w ->
                makeCurrentPbuffer()
                egl?.destroySurface(w)
            }
            window = null
            done.countDown()
        }
        if (posted) done.await(500, TimeUnit.MILLISECONDS)
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    // ---------------------------------------------------------------- GL thread

    private fun makeCurrent() {
        val core = egl ?: return
        (window ?: pbuffer)?.let { core.makeCurrent(it) }
    }

    private fun makeCurrentPbuffer() {
        val core = egl ?: return
        pbuffer?.let { core.makeCurrent(it) }
    }

    private fun drawFrame() {
        val core = egl ?: return
        val w = window ?: return
        val pipe = pipeline ?: return
        val src = source ?: return
        val params = frame
        val filter = params.filter ?: return

        val fit = FitRect.contain(src.width, src.height, viewWidth, viewHeight)
        if (fit.isEmpty) return
        // Unzoomed, the filter runs at on-screen size (cheap while dragging sliders). Zoomed, it
        // runs at the photo's own resolution so details stay sharp. Effects are sized relative to
        // the output, so both look the same.
        val zoomed = params.zoom.isZoomed
        val outW = if (zoomed) max(fit.width, src.width) else fit.width
        val outH = if (zoomed) max(fit.height, src.height) else fit.height
        try {
            core.makeCurrent(w)
            val now = SystemClock.uptimeMillis()
            val previousLook = lastLookId
            val look = params.lookId ?: filter.id
            if (previousLook != null && previousLook != look && transitionMillis > 0 &&
                pipe.snapshotLastOutput()
            ) {
                transitionStart = now
                transitionSeed = (now % 997L).toFloat()
            }
            lastLookId = look

            val key = RenderKey(filter, params.values, outW, outH)
            val cached = rendered
            var result = if (cached != null && key == renderedKey) {
                cached
            } else {
                pipe.render(src, filter, params.values, outW, outH).also {
                    rendered = it
                    renderedKey = key
                }
            }
            if (transitionStart != NO_TRANSITION) {
                val progress = (now - transitionStart).toFloat() / transitionMillis
                if (progress >= 1f) {
                    transitionStart = NO_TRANSITION
                } else {
                    result = pipe.transition(result, progress, transitionSeed)
                    scheduleAnimationFrame()
                }
            }
            pipe.present(
                result, src, params.zoom.apply(fit), viewWidth, viewHeight,
                params.split, params.originalMix,
            )
            core.swapBuffers(w)
        } catch (t: Throwable) {
            Log.e(TAG, "Preview frame failed", t)
            return
        }
        if (!firstFrameDelivered) {
            firstFrameDelivered = true
            mainHandler.post { onFirstFrame?.invoke() }
        }
    }

    /** Redraws on the next vsync while a transition is running (GL thread). */
    private fun scheduleAnimationFrame() {
        if (animationFrameScheduled) return
        animationFrameScheduled = true
        val c = choreographer ?: Choreographer.getInstance().also { choreographer = it }
        c.postFrameCallback {
            animationFrameScheduled = false
            drawFrame()
        }
    }

    private companion object {
        const val TAG = "PreviewRenderer"
        const val NO_TRANSITION = -1L
    }
}
