package com.example.milkinsideabagofmilkphotoeditor.core.image

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Saves finished images into the device gallery (Pictures/MilkEditor).
 * PNG (lossless) by default: the Milk looks are flat palette colours with 1 px dithering,
 * which JPEG would smear into off-palette colours and ringing.
 */
class ImageExporter(private val context: Context) {

    /** Android 9 and older need WRITE_EXTERNAL_STORAGE to write into Pictures/. */
    val needsLegacyWritePermission: Boolean get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    suspend fun saveToGallery(bitmap: Bitmap, displayName: String, format: ExportFormat = ExportFormat.PNG): Uri =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveMediaStore(bitmap, displayName, format)
            else saveLegacy(bitmap, displayName, format)
        }

    private fun saveMediaStore(bitmap: Bitmap, name: String, format: ExportFormat): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.${format.extension}")
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/$ALBUM")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore insert failed")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                check(bitmap.compress(format.compressFormat, format.quality, out)) { "Encode failed" }
            } ?: throw IOException("Cannot open $uri")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            return uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private fun saveLegacy(bitmap: Bitmap, name: String, format: ExportFormat): Uri {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), ALBUM)
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Cannot create $dir")
        val file = File(dir, "$name.${format.extension}")
        file.outputStream().use { out ->
            check(bitmap.compress(format.compressFormat, format.quality, out)) { "Encode failed" }
        }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(format.mimeType), null)
        return Uri.fromFile(file)
    }

    private companion object {
        const val ALBUM = "MilkEditor"
    }
}

enum class ExportFormat(
    val compressFormat: Bitmap.CompressFormat,
    val quality: Int,
    val extension: String,
    val mimeType: String,
) {
    PNG(Bitmap.CompressFormat.PNG, 100, "png", "image/png"),
    JPEG(Bitmap.CompressFormat.JPEG, 95, "jpg", "image/jpeg"),
}
