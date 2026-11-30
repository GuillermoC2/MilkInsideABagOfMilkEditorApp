package com.example.milkinsideabagofmilkphotoeditor.core.render

import kotlin.math.roundToInt

/**
 * Pinch-zoom of the preview: [scale] around the centre of the box, then moved by
 * ([offsetX], [offsetY]) pixels. Shared by the GL preview and the Compose overlays so both agree
 * on where the (zoomed) photo is.
 */
data class ZoomTransform(val scale: Float = 1f, val offsetX: Float = 0f, val offsetY: Float = 0f) {

    val isZoomed get() = scale > 1.001f

    /** Where [fit] (the unzoomed "contain" rect) ends up on screen. May extend past the box. */
    fun apply(fit: FitRect): FitRect {
        if (fit.isEmpty || !isZoomed) return fit
        val w = (fit.width * scale).roundToInt()
        val h = (fit.height * scale).roundToInt()
        val cx = fit.left + fit.width / 2f + offsetX
        val cy = fit.top + fit.height / 2f + offsetY
        return FitRect((cx - w / 2f).roundToInt(), (cy - h / 2f).roundToInt(), w, h)
    }

    /**
     * Zooms by [factor] keeping the photo point under [focusX],[focusY] under the fingers, which
     * also moved by [panX],[panY]. The result is [clamped].
     */
    fun transformed(
        fit: FitRect,
        boxWidth: Int,
        boxHeight: Int,
        factor: Float,
        focusX: Float,
        focusY: Float,
        panX: Float = 0f,
        panY: Float = 0f,
    ): ZoomTransform {
        if (fit.isEmpty) return this
        val newScale = (scale * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val z = newScale / scale
        // Centre of the photo in box coordinates, before and after.
        val cx = boxWidth / 2f + offsetX
        val cy = boxHeight / 2f + offsetY
        val ncx = focusX + panX - (focusX - cx) * z
        val ncy = focusY + panY - (focusY - cy) * z
        return ZoomTransform(newScale, ncx - boxWidth / 2f, ncy - boxHeight / 2f)
            .clamped(fit, boxWidth, boxHeight)
    }

    /** Keeps the photo covering the box (or centred along an axis where it is smaller). */
    fun clamped(fit: FitRect, boxWidth: Int, boxHeight: Int): ZoomTransform {
        if (fit.isEmpty || !isZoomed) return Identity
        // The fit rect is centred in the box, so offsets are relative to the box centre too.
        fun limit(size: Float, box: Int, offset: Float): Float {
            val slack = (size - box) / 2f
            return if (slack <= 0f) 0f else offset.coerceIn(-slack, slack)
        }
        return ZoomTransform(
            scale,
            limit(fit.width * scale, boxWidth, offsetX),
            limit(fit.height * scale, boxHeight, offsetY),
        )
    }

    companion object {
        val Identity = ZoomTransform()
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 6f

        /** Zoom applied by a double tap. */
        const val DOUBLE_TAP_SCALE = 2.5f
    }
}
