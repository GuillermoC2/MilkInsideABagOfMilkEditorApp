package com.example.milkinsideabagofmilkphotoeditor.core.render

import android.opengl.GLES30
import com.example.milkinsideabagofmilkphotoeditor.core.gl.FullscreenQuad
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlFramebuffer
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlProgram
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlTexture
import com.example.milkinsideabagofmilkphotoeditor.core.gl.ShaderLibrary
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.PassScale
import com.example.milkinsideabagofmilkphotoeditor.filters.model.SampleFilter
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Executes the passes of a [FilterDefinition] on the current GL context.
 * Generic: it knows nothing about specific filters, it only uploads built-in uniforms plus one
 * float uniform per filter parameter. Must only be used on its GL thread.
 */
class FilterPipeline(private val shaders: ShaderLibrary) {
    private val quad = FullscreenQuad()
    private val programs = HashMap<String, GlProgram>()
    private val targets = ArrayList<GlFramebuffer?>()

    /** Final framebuffer of the last [render] call (null if it was released since). */
    private var lastOutput: GlFramebuffer? = null
    private var snapshot: GlFramebuffer? = null
    private var transitionTarget: GlFramebuffer? = null

    /**
     * Renders [filter] applied to [source] at [outWidth]×[outHeight].
     * @param flipForReadback render the last pass upside down so `readBitmap()` gets Bitmap row order.
     * @return framebuffer with the result. Owned by the pipeline; valid until the next call.
     */
    fun render(
        source: GlTexture,
        filter: FilterDefinition,
        values: Map<String, Float>,
        outWidth: Int,
        outHeight: Int,
        seed: Float = DEFAULT_SEED,
        flipForReadback: Boolean = false,
    ): GlFramebuffer {
        val refScale = min(outWidth, outHeight) / REFERENCE_SHORT_SIDE
        var prev = source
        var blockPx = 1f
        val last = filter.passes.lastIndex

        filter.passes.forEachIndexed { index, pass ->
            var w = outWidth
            var h = outHeight
            val scale = pass.scale
            if (scale is PassScale.Pixelated) {
                val size = values[scale.paramId] ?: filter.param(scale.paramId)?.default ?: 0f
                val requested = max(1f, size * refScale)
                w = max(1, ceil(outWidth / requested).toInt())
                h = max(1, ceil(outHeight / requested).toInt())
                // Real block size after rounding, so later passes align exactly to the blocks.
                blockPx = outWidth.toFloat() / w
            }

            val target = target(index, w, h)
            target.bind()
            val program = program(pass.fragmentShader)
            program.use()

            source.bind(0)
            program.setInt("uSource", 0)
            prev.bind(1)
            program.setInt("uPrev", 1)
            program.setVec2("uSourceSize", source.width.toFloat(), source.height.toFloat())
            program.setVec2("uResolution", w.toFloat(), h.toFloat())
            program.setVec2("uOutSize", outWidth.toFloat(), outHeight.toFloat())
            program.setFloat("uRefScale", refScale)
            program.setFloat("uBlockPx", blockPx)
            program.setFloat("uSeed", seed)
            program.setFloat("uFlipY", if (flipForReadback && index == last) -1f else 1f)
            for (p in filter.params) program.setFloat(p.uniform, values[p.id] ?: p.default)

            quad.draw()
            target.texture.setFilter(linear = pass.outputFilter == SampleFilter.LINEAR)
            prev = target.texture
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return targets[last]!!.also { lastOutput = it }
    }

    /**
     * Copies the last rendered output into an internal snapshot, to be used as the "from" image
     * of [transition]. Call it BEFORE rendering the new filter. Returns false if there is nothing
     * to snapshot.
     */
    fun snapshotLastOutput(): Boolean {
        val src = lastOutput ?: return false
        val snap = snapshot?.takeIf { it.width == src.width && it.height == src.height }
            ?: GlFramebuffer(src.width, src.height).also { snapshot?.release(); snapshot = it }
        GLES30.glBindFramebuffer(GLES30.GL_READ_FRAMEBUFFER, src.id)
        GLES30.glBindFramebuffer(GLES30.GL_DRAW_FRAMEBUFFER, snap.id)
        GLES30.glBlitFramebuffer(
            0, 0, src.width, src.height, 0, 0, snap.width, snap.height,
            GLES30.GL_COLOR_BUFFER_BIT, GLES30.GL_NEAREST,
        )
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return true
    }

    /**
     * Glitch/pixel transition from the snapshot to [to] (see transition_glitch.frag).
     * Returns [to] unchanged if there is no compatible snapshot (e.g. the view was resized).
     */
    fun transition(to: GlFramebuffer, progress: Float, seed: Float): GlFramebuffer {
        val from = snapshot ?: return to
        if (from.width != to.width || from.height != to.height) return to
        val target = transitionTarget?.takeIf { it.width == to.width && it.height == to.height }
            ?: GlFramebuffer(to.width, to.height).also { transitionTarget?.release(); transitionTarget = it }
        target.bind()
        val program = program(TRANSITION_SHADER)
        program.use()
        from.texture.bind(0)
        program.setInt("uFrom", 0)
        to.texture.bind(1)
        program.setInt("uTo", 1)
        program.setVec2("uResolution", to.width.toFloat(), to.height.toFloat())
        program.setFloat("uRefScale", min(to.width, to.height) / REFERENCE_SHORT_SIDE)
        program.setFloat("uProgress", progress)
        program.setFloat("uSeed", seed)
        program.setFloat("uFlipY", 1f)
        quad.draw()
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return target
    }

    /**
     * Draws [result] into the default framebuffer (the window) inside [rect], with the
     * before/after comparison applied. [rect] uses top-left origin like Android views and may
     * extend past the view (zoom): only its visible part is rasterised.
     */
    fun present(
        result: GlFramebuffer,
        source: GlTexture,
        rect: FitRect,
        viewWidth: Int,
        viewHeight: Int,
        split: Float,
        originalMix: Float,
    ) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewWidth, viewHeight)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val left = max(rect.left, 0)
        val top = max(rect.top, 0)
        val right = min(rect.right, viewWidth)
        val bottom = min(rect.bottom, viewHeight)
        if (right <= left || bottom <= top) return
        GLES30.glViewport(left, viewHeight - bottom, right - left, bottom - top)

        val program = program(ShaderLibrary.PRESENT)
        program.use()
        source.bind(0)
        program.setInt("uSource", 0)
        result.texture.bind(1)
        program.setInt("uPrev", 1)
        program.setFloat("uSplit", split)
        program.setFloat("uOriginalMix", originalMix)
        program.setFloat("uFlipY", 1f)
        // Visible part → photo UVs (GL convention: v grows upwards from the photo's bottom edge).
        program.setVec2(
            "uUvOffset",
            (left - rect.left).toFloat() / rect.width,
            (rect.bottom - bottom).toFloat() / rect.height,
        )
        program.setVec2(
            "uUvScale",
            (right - left).toFloat() / rect.width,
            (bottom - top).toFloat() / rect.height,
        )
        quad.draw()
    }

    /** Frees the intermediate targets (e.g. after a large export). */
    fun trimTargets() {
        targets.forEach { it?.release() }
        targets.clear()
        lastOutput = null
        snapshot?.release(); snapshot = null
        transitionTarget?.release(); transitionTarget = null
    }

    fun release() {
        trimTargets()
        programs.values.forEach { it.release() }
        programs.clear()
        quad.release()
    }

    private fun program(fragment: String): GlProgram = programs.getOrPut(fragment) {
        GlProgram(shaders.source(ShaderLibrary.VERTEX), shaders.source(fragment), fragment)
    }

    private fun target(index: Int, width: Int, height: Int): GlFramebuffer {
        while (targets.size <= index) targets.add(null)
        val existing = targets[index]
        if (existing != null && existing.width == width && existing.height == height) return existing
        if (existing != null && existing === lastOutput) lastOutput = null
        existing?.release()
        return GlFramebuffer(width, height).also { targets[index] = it }
    }

    companion object {
        /** Effects sized in "pixels" are defined at this short-side resolution. */
        const val REFERENCE_SHORT_SIDE = 1080f

        /** Fixed seed so grain is identical in preview, thumbnails and export. */
        const val DEFAULT_SEED = 7f

        const val TRANSITION_SHADER = "transition_glitch.frag"
    }
}
