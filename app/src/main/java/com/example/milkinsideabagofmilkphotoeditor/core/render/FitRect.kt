package com.example.milkinsideabagofmilkphotoeditor.core.render

import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Rectangle (top-left origin, pixels) where an image is drawn inside a box keeping its aspect
 * ratio ("contain"). Shared by the GL preview and the Compose overlays (compare divider) so both
 * agree on where the photo is.
 */
data class FitRect(val left: Int, val top: Int, val width: Int, val height: Int) {
    val right get() = left + width
    val bottom get() = top + height
    val isEmpty get() = width <= 0 || height <= 0

    companion object {
        val Empty = FitRect(0, 0, 0, 0)

        fun contain(imageWidth: Int, imageHeight: Int, boxWidth: Int, boxHeight: Int): FitRect {
            if (imageWidth <= 0 || imageHeight <= 0 || boxWidth <= 0 || boxHeight <= 0) return Empty
            val scale = min(boxWidth.toFloat() / imageWidth, boxHeight.toFloat() / imageHeight)
            val w = (imageWidth * scale).roundToInt().coerceIn(1, boxWidth)
            val h = (imageHeight * scale).roundToInt().coerceIn(1, boxHeight)
            return FitRect((boxWidth - w) / 2, (boxHeight - h) / 2, w, h)
        }
    }
}
