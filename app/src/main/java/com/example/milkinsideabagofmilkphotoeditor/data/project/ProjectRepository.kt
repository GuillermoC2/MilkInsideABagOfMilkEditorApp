package com.example.milkinsideabagofmilkphotoeditor.data.project

import android.graphics.Bitmap
import kotlinx.coroutines.flow.StateFlow
import java.io.File

/**
 * Storage of the internal gallery. The UI only talks to this interface, so the file based
 * implementation can be swapped (e.g. for Room) without touching screens.
 */
interface ProjectRepository {
    /** All projects, most recently edited first. */
    val projects: StateFlow<List<ProjectSummary>>

    suspend fun refresh()

    /** Creates a project from an already decoded, upright [original]. */
    suspend fun create(original: Bitmap, project: EditProject, thumbnail: Bitmap)

    suspend fun load(id: String): EditProject?

    /** Persists [project] (and its new [thumbnail] if given). */
    suspend fun save(project: EditProject, thumbnail: Bitmap?)

    suspend fun delete(id: String)

    fun originalFile(id: String): File

    fun thumbnailFile(id: String): File
}
