package com.example.milkinsideabagofmilkphotoeditor.core.gl

import android.graphics.Bitmap
import android.opengl.GLES30
import android.opengl.GLUtils

/** 2D RGBA8 texture. */
class GlTexture private constructor(val id: Int, val width: Int, val height: Int) {

    fun bind(unit: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
    }

    /** Sets min/mag filtering ([linear] = bilinear, otherwise nearest). */
    fun setFilter(linear: Boolean) {
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, id)
        val f = if (linear) GLES30.GL_LINEAR else GLES30.GL_NEAREST
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, f)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, f)
    }

    fun release() = GLES30.glDeleteTextures(1, intArrayOf(id), 0)

    companion object {
        /**
         * Uploads a software ARGB_8888 bitmap (row 0 ends up at t = 0, i.e. "top first").
         * With [mipmaps] the pipeline can box-average any block size with textureLod().
         */
        fun fromBitmap(bitmap: Bitmap, mipmaps: Boolean = true): GlTexture {
            require(bitmap.config == Bitmap.Config.ARGB_8888) { "Bitmap must be ARGB_8888" }
            val tex = create(bitmap.width, bitmap.height)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.id)
            GLUtils.texImage2D(GLES30.GL_TEXTURE_2D, 0, bitmap, 0)
            if (mipmaps) {
                GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D)
                GLES30.glTexParameteri(
                    GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR,
                )
            }
            return tex
        }

        /** Empty texture used as render target. */
        fun empty(width: Int, height: Int): GlTexture {
            val tex = create(width, height)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.id)
            GLES30.glTexImage2D(
                GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA8, width, height, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null,
            )
            return tex
        }

        private fun create(width: Int, height: Int): GlTexture {
            val ids = IntArray(1)
            GLES30.glGenTextures(1, ids, 0)
            val tex = GlTexture(ids[0], width, height)
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex.id)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
            GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
            return tex
        }
    }
}
