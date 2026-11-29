package com.example.milkinsideabagofmilkphotoeditor.data.project

import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import kotlinx.serialization.Serializable
import java.io.File

/**
 * A photo in the internal gallery, stored as `edit.json` next to its original image.
 * Only the original + the [EditState] are stored, so the edit stays fully re-editable.
 *
 * @property filterVersions version of each filter when it was last saved, to allow migrating
 *   values if a filter's parameters change meaning in a future version.
 */
@Serializable
data class EditProject(
    val id: String,
    val createdAt: Long,
    val updatedAt: Long,
    val width: Int,
    val height: Int,
    val edit: EditState,
    val filterVersions: Map<String, Int> = emptyMap(),
    val schemaVersion: Int = SCHEMA_VERSION,
) {
    companion object {
        const val SCHEMA_VERSION = 1
    }
}

/** Lightweight item for the gallery grid. */
data class ProjectSummary(
    val id: String,
    val thumbnail: File,
    val updatedAt: Long,
    val width: Int,
    val height: Int,
)
