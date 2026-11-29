package com.example.milkinsideabagofmilkphotoeditor.core.render

import android.graphics.Bitmap
import android.opengl.EGLSurface
import android.opengl.GLES30
import com.example.milkinsideabagofmilkphotoeditor.core.gl.EglCore
import com.example.milkinsideabagofmilkphotoeditor.core.gl.GlTexture
import com.example.milkinsideabagofmilkphotoeditor.core.gl.ShaderLibrary
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors

/**
 * Renders filters into Bitmaps without a view: filter thumbnails, gallery thumbnails and
 * full-resolution export. Uses the same [FilterPipeline] as the preview, so the result is
 * pixel-for-pixel the same look. All GL work runs serially on one dedicated thread.
 */
class OffscreenRenderer(private val shaders: ShaderLibrary) {
    private val dispatcher = Executors.newSingleThreadExecutor { r ->
        Thread(r, "MilkOffscreenGL").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    // GL thread only
    private var egl: EglCore? = null
    private var surface: EGLSurface? = null
    private var pipeline: FilterPipeline? = null
    private var cachedMaxTextureSize = 0

    /** GL_MAX_TEXTURE_SIZE of the device (images are capped to it). */
    suspend fun maxTextureSize(): Int = onGl {
        if (cachedMaxTextureSize == 0) {
            val v = IntArray(1)
            GLES30.glGetIntegerv(GLES30.GL_MAX_TEXTURE_SIZE, v, 0)
            cachedMaxTextureSize = v[0]
        }
        cachedMaxTextureSize
    }

    /** Renders one image. Output defaults to the source size (export). */
    suspend fun render(
        source: Bitmap,
        filter: FilterDefinition,
        values: Map<String, Float>,
        outWidth: Int = source.width,
        outHeight: Int = source.height,
    ): Bitmap = renderVariants(source, listOf(filter to values), outWidth, outHeight).single()

    /** Renders several filter variants of the same image, uploading it only once. */
    suspend fun renderVariants(
        source: Bitmap,
        variants: List<Pair<FilterDefinition, Map<String, Float>>>,
        outWidth: Int = source.width,
        outHeight: Int = source.height,
    ): List<Bitmap> = onGl { pipe ->
        val texture = GlTexture.fromBitmap(source, mipmaps = true)
        try {
            variants.map { (filter, values) ->
                pipe.render(texture, filter, values, outWidth, outHeight, flipForReadback = true)
                    .readBitmap()
            }
        } finally {
            texture.release()
            // Do not keep 4K render targets around after an export.
            if (outWidth.toLong() * outHeight > LARGE_TARGET_PIXELS) pipe.trimTargets()
        }
    }

    private suspend fun <T> onGl(block: (FilterPipeline) -> T): T = withContext(dispatcher) {
        val pipe = pipeline ?: run {
            val core = EglCore()
            val pb = core.createPbufferSurface()
            core.makeCurrent(pb)
            egl = core
            surface = pb
            FilterPipeline(shaders).also { pipeline = it }
        }
        block(pipe)
    }

    private companion object {
        const val LARGE_TARGET_PIXELS = 2_000_000L
    }
}
