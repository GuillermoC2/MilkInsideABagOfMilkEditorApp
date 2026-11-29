package com.example.milkinsideabagofmilkphotoeditor.filters.model

import kotlin.math.max
import kotlin.math.min

/**
 * HSV colour (h in degrees 0..360, s and v in 0..1). Pure Kotlin so filter definitions stay
 * testable on the JVM. Uses the same model as `hsv2rgb` in the shaders.
 */
data class Hsv(val h: Float, val s: Float, val v: Float) {

    /** Back to 0..255 RGB (same formula as the shader). */
    fun toRgb(): Triple<Int, Int, Int> {
        fun channel(n: Float): Int {
            val k = ((n + h / 60f) % 6f + 6f) % 6f
            val f = (minOf(k, 4f - k, 1f)).coerceIn(0f, 1f)
            return Math.round(255f * v * (1f - s * f))
        }
        return Triple(channel(5f), channel(3f), channel(1f))
    }

    companion object {
        fun fromArgb(argb: Long): Hsv {
            val r = ((argb shr 16) and 0xFF) / 255f
            val g = ((argb shr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            val d = mx - mn
            val h = when {
                d == 0f -> 0f
                mx == r -> 60f * (((g - b) / d) % 6f)
                mx == g -> 60f * ((b - r) / d + 2f)
                else -> 60f * ((r - g) / d + 4f)
            }.let { if (it < 0f) it + 360f else it }
            return Hsv(h, if (mx == 0f) 0f else d / mx, mx)
        }
    }
}
