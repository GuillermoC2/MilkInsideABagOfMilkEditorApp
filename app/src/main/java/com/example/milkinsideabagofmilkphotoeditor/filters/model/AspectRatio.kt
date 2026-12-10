package com.example.milkinsideabagofmilkphotoeditor.filters.model

import kotlin.math.roundToInt

/** Area of an image to keep, in pixels. */
data class CropRect(val left: Int, val top: Int, val width: Int, val height: Int)

/**
 * Output proportions of an edit. The photo is cropped around its centre to [width]:[height];
 * [ORIGINAL] keeps the whole photo. Stored in [EditState] by [id], so renaming or removing an
 * entry never breaks saved projects (unknown ids fall back to [ORIGINAL]).
 */
enum class AspectRatio(val id: String, val label: String, val width: Int, val height: Int) {
    ORIGINAL("original", "Original", 0, 0),
    SQUARE("1:1", "1:1", 1, 1),
    PORTRAIT_4_5("4:5", "4:5", 4, 5),
    PORTRAIT_3_4("3:4", "3:4", 3, 4),
    STORY("9:16", "9:16", 9, 16),
    LANDSCAPE_4_3("4:3", "4:3", 4, 3),
    WIDE("16:9", "16:9", 16, 9);

    /** Centred crop of an image of [imageWidth] x [imageHeight] to this ratio. */
    fun crop(imageWidth: Int, imageHeight: Int): CropRect {
        if (this == ORIGINAL || imageWidth <= 0 || imageHeight <= 0) {
            return CropRect(0, 0, imageWidth, imageHeight)
        }
        val target = width.toFloat() / height
        return if (imageWidth.toFloat() / imageHeight > target) {
            // Too wide: keep the full height, trim the sides.
            val w = (imageHeight * target).roundToInt().coerceIn(1, imageWidth)
            CropRect((imageWidth - w) / 2, 0, w, imageHeight)
        } else {
            // Too tall: keep the full width, trim top and bottom.
            val h = (imageWidth / target).roundToInt().coerceIn(1, imageHeight)
            CropRect(0, (imageHeight - h) / 2, imageWidth, h)
        }
    }

    companion object {
        fun fromId(id: String?): AspectRatio = entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}
