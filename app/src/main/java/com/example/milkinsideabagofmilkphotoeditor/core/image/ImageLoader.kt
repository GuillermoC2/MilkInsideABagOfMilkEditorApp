package com.example.milkinsideabagofmilkphotoeditor.core.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Decodes photos into software ARGB_8888 bitmaps ready for GL upload:
 * - subsampled while decoding (never decodes a 50 MP photo at full size),
 * - EXIF orientation applied, so pixels are always upright,
 * - long side capped to `maxSide`.
 */
class ImageLoader(private val context: Context) {

    suspend fun decode(uri: Uri, maxSide: Int): Bitmap = withContext(Dispatchers.IO) {
        decodeStream(maxSide) {
            context.contentResolver.openInputStream(uri) ?: throw IOException("Cannot open $uri")
        }
    }

    suspend fun decode(file: File, maxSide: Int): Bitmap = withContext(Dispatchers.IO) {
        decodeStream(maxSide) { file.inputStream() }
    }

    suspend fun saveJpeg(bitmap: Bitmap, file: File, quality: Int = 95) = withContext(Dispatchers.IO) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        FileOutputStream(tmp).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) { "JPEG encode failed" }
        }
        // Atomic replace so a crash never leaves a half written file.
        if (!tmp.renameTo(file)) {
            file.delete()
            check(tmp.renameTo(file)) { "Cannot write $file" }
        }
    }

    private fun decodeStream(maxSide: Int, open: () -> InputStream): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open().use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Unsupported image")

        val orientation = runCatching {
            open().use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL,
                )
            }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(max(bounds.outWidth, bounds.outHeight), maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        var bitmap = open().use { BitmapFactory.decodeStream(it, null, options) }
            ?: throw IOException("Cannot decode image")

        if (bitmap.config != Bitmap.Config.ARGB_8888) {
            bitmap = bitmap.copy(Bitmap.Config.ARGB_8888, false).also { bitmap.recycle() }
        }
        bitmap = applyOrientation(bitmap, orientation)
        return scaleDown(bitmap, maxSide)
    }

    companion object {
        /** Largest power of two that keeps the long side >= [maxSide] (final resize is exact). */
        fun sampleSize(longSide: Int, maxSide: Int): Int {
            var sample = 1
            while (longSide / (sample * 2) >= maxSide) sample *= 2
            return sample
        }

        /** Downscales to [maxSide] and RECYCLES the input if a new bitmap was created. */
        fun scaleDown(bitmap: Bitmap, maxSide: Int): Bitmap =
            scaledCopy(bitmap, maxSide).also { if (it !== bitmap) bitmap.recycle() }

        /**
         * Returns a copy whose long side is at most [maxSide]; the input is left untouched.
         * Returns the input itself when it is already small enough (check identity before recycling).
         */
        fun scaledCopy(bitmap: Bitmap, maxSide: Int): Bitmap {
            val longSide = max(bitmap.width, bitmap.height)
            if (longSide <= maxSide) return bitmap
            val scale = maxSide.toFloat() / longSide
            val w = max(1, (bitmap.width * scale).roundToInt())
            val h = max(1, (bitmap.height * scale).roundToInt())
            return Bitmap.createScaledBitmap(bitmap, w, h, true)
        }

        /**
         * Returns the area [left], [top], [width] x [height] of [bitmap] as a new bitmap; the input is
         * left untouched. Returns the input itself when the area is the whole image.
         */
        fun cropped(bitmap: Bitmap, left: Int, top: Int, width: Int, height: Int): Bitmap =
            if (left == 0 && top == 0 && width == bitmap.width && height == bitmap.height) bitmap
            else Bitmap.createBitmap(bitmap, left, top, width, height)

        private fun applyOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
            val m = Matrix()
            when (orientation) {
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> m.postScale(-1f, 1f)
                ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> m.postScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> { m.postRotate(90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
                ExifInterface.ORIENTATION_TRANSVERSE -> { m.postRotate(-90f); m.postScale(-1f, 1f) }
                ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(-90f)
                else -> return bitmap
            }
            return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, m, true).also {
                if (it !== bitmap) bitmap.recycle()
            }
        }
    }
}
