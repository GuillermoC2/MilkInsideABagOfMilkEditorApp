package com.example.milkinsideabagofmilkphotoeditor.data.project

import android.graphics.Bitmap
import android.net.Uri
import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageLoader
import com.example.milkinsideabagofmilkphotoeditor.core.render.OffscreenRenderer
import com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import java.util.UUID
import kotlin.math.min

/** Turns a picked/captured photo into a new gallery project, and renders project thumbnails. */
class PhotoImporter(
    private val imageLoader: ImageLoader,
    private val renderer: OffscreenRenderer,
    private val repository: ProjectRepository,
) {
    /** Decodes [uri] (EXIF rotated, <= 4096 px), stores it and returns the new project id. */
    suspend fun import(uri: Uri): String {
        val maxSide = min(MAX_IMAGE_SIDE, renderer.maxTextureSize())
        val original = imageLoader.decode(uri, maxSide)
        try {
            val now = System.currentTimeMillis()
            val filter = FilterRegistry.default
            val project = EditProject(
                id = UUID.randomUUID().toString(),
                createdAt = now,
                updatedAt = now,
                width = original.width,
                height = original.height,
                edit = EditState(filterId = filter.id),
                filterVersions = mapOf(filter.id to filter.version),
            )
            val thumb = renderThumbnail(original, filter, filter.defaults())
            repository.create(original, project, thumb)
            thumb.recycle()
            return project.id
        } finally {
            original.recycle()
        }
    }

    /** Small render used in the gallery grid. [source] can be any size; it is not modified. */
    suspend fun renderThumbnail(
        source: Bitmap,
        filter: FilterDefinition,
        values: Map<String, Float>,
    ): Bitmap {
        val small = ImageLoader.scaledCopy(source, THUMBNAIL_SIDE)
        return try {
            renderer.render(small, filter, values)
        } finally {
            if (small !== source) small.recycle()
        }
    }

    companion object {
        /** Photos are HD up to ~4K; larger inputs are downscaled to this long side. */
        const val MAX_IMAGE_SIDE = 4096
        const val THUMBNAIL_SIDE = 512
    }
}
