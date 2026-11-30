package com.example.milkinsideabagofmilkphotoeditor.core.render

import android.graphics.SurfaceTexture
import android.opengl.EGLSurface
import android.opengl.GLES30
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.TextureView
import com.example.milkinsideabagofmilkphotoeditor.core.gl.EglCore
import com.example.milkinsideabagofmilkphotoeditor.core.gl.FullscreenQuad
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlFramebuffer
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlProgram
import com.example.milkinsideabagofmilkphotoeditor.core.gl.ShaderLibrary
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * Animated home-screen background (assets/shaders/home_background.frag) drawn into a
 * [TextureView] on its own GL thread.
 *
 * The shader runs at one texel per UI pixel ([pixelPx] screen pixels) into a small framebuffer,
 * which is then blown up with nearest filtering: crisp pixel art and very cheap to render.
 * The motion is slow, so it is capped at [FRAME_INTERVAL_MS] (~30 fps) to save battery.
 */
class LiquidBackgroundRenderer(
    private val shaders: ShaderLibrary,
    private val pixelPx: Int,
    private val colors: Colors,
) : TextureView.SurfaceTextureListener {

    /** sRGB 0..1 pattern colours, plus how much they are pulled towards [background]. */
    data class Colors(val fill: FloatArray, val line: FloatArray, val background: FloatArray, val dim: Float)

    private val thread = HandlerThread("MilkBackgroundGL").apply { start() }
    private val glHandler = Handler(thread.looper)

    // ---- GL thread state ----
    private var egl: EglCore? = null
    private var window: EGLSurface? = null
    private var quad: FullscreenQuad? = null
    private var program: GlProgram? = null
    private var target: GlFramebuffer? = null
    private var viewWidth = 0
    private var viewHeight = 0
    private var running = false
    private var animate = true
    private var lastFrameMs = 0L
    private val seed = Random.nextFloat() * 100f to Random.nextFloat() * 100f
    private val startMs = SystemClock.uptimeMillis()

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!running || !animate) return
            val now = frameTimeNanos / 1_000_000
            if (now - lastFrameMs >= FRAME_INTERVAL_MS) {
                lastFrameMs = now
                drawFrame()
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    /** Starts/stops the animation (e.g. with the lifecycle). Stopped, the last frame stays. */
    fun setRunning(run: Boolean) {
        glHandler.post {
            if (run == running) return@post
            running = run
            if (run) {
                drawFrame()
                if (animate) Choreographer.getInstance().postFrameCallback(frameCallback)
            } else {
                Choreographer.getInstance().removeFrameCallback(frameCallback)
            }
        }
    }

    /** false = draw a single still frame (system animations turned off). */
    fun setAnimated(enabled: Boolean) {
        glHandler.post {
            animate = enabled
            if (!enabled) Choreographer.getInstance().removeFrameCallback(frameCallback)
            else if (running) Choreographer.getInstance().postFrameCallback(frameCallback)
        }
    }

    fun release() {
        glHandler.post {
            running = false
            Choreographer.getInstance().removeFrameCallback(frameCallback)
            releaseGl()
        }
        thread.quitSafely()
    }

    // ---------------------------------------------------------------- TextureView callbacks

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        glHandler.post {
            try {
                val core = egl ?: EglCore().also { egl = it }
                window = core.createWindowSurface(surface).also { core.makeCurrent(it) }
                if (quad == null) quad = FullscreenQuad()
                if (program == null) {
                    program = GlProgram(
                        shaders.source(ShaderLibrary.VERTEX), shaders.source(SHADER), SHADER,
                    )
                }
                viewWidth = width
                viewHeight = height
                drawFrame()
            } catch (t: Throwable) {
                Log.e(TAG, "Background GL setup failed", t)
                releaseGl()
            }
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
                egl?.let { core ->
                    core.makeCurrent(pbuffer ?: core.createPbufferSurface().also { pbuffer = it })
                    core.destroySurface(w)
                }
            }
            window = null
            done.countDown()
        }
        if (posted) done.await(500, TimeUnit.MILLISECONDS)
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    // ---------------------------------------------------------------- GL thread

    private var pbuffer: EGLSurface? = null

    private fun drawFrame() {
        val core = egl ?: return
        val w = window ?: return
        val prog = program ?: return
        val q = quad ?: return
        if (viewWidth <= 0 || viewHeight <= 0) return
        try {
            core.makeCurrent(w)
            val lw = (viewWidth + pixelPx - 1) / pixelPx
            val lh = (viewHeight + pixelPx - 1) / pixelPx
            val fb = target?.takeIf { it.width == lw && it.height == lh }
                ?: GlFramebuffer(lw, lh).also { target?.release(); target = it }

            fb.bind()
            prog.use()
            prog.setFloat("uFlipY", 1f)
            prog.setVec2("uResolution", lw.toFloat(), lh.toFloat())
            // Wrapped so float precision never degrades, however long the screen stays open.
            prog.setFloat("uTime", ((SystemClock.uptimeMillis() - startMs) % TIME_WRAP_MS) / 1000f)
            prog.setVec2("uSeed", seed.first, seed.second)
            prog.setVec3("uFill", colors.fill)
            prog.setVec3("uLine", colors.line)
            prog.setVec3("uBackground", colors.background)
            prog.setFloat("uDim", colors.dim)
            q.draw()

            // Blow the small image up to the window, top-aligned, without filtering.
            GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, fb.id)
            GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, 0)
            GLES30.glBlitFramebuffer(
                0, 0, lw, lh,
                0, viewHeight - lh * pixelPx, lw * pixelPx, viewHeight,
                GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST,
            )
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            core.swapBuffers(w)
        } catch (t: Throwable) {
            Log.e(TAG, "Background frame failed", t)
        }
    }

    private fun releaseGl() {
        val core = egl ?: return
        try {
            (window ?: pbuffer ?: core.createPbufferSurface().also { pbuffer = it }).let { core.makeCurrent(it) }
            target?.release()
            program?.release()
            quad?.release()
            window?.let { core.destroySurface(it) }
            pbuffer?.let { core.destroySurface(it) }
        } catch (t: Throwable) {
            Log.e(TAG, "Background GL release failed", t)
        }
        core.release()
        target = null; program = null; quad = null; window = null; pbuffer = null; egl = null
    }

    private companion object {
        const val TAG = "LiquidBackground"
        const val SHADER = "home_background.frag"
        const val FRAME_INTERVAL_MS = 30L
        const val TIME_WRAP_MS = 3_600_000L
    }
}
