package com.example.milkinsideabagofmilkphotoeditor.data.project

import android.graphics.Bitmap
import android.util.Log
import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * One folder per project under `filesDir/projects/<id>/`:
 * - `original.jpg` upright original, long side <= 4096
 * - `edit.json`    [EditProject] (filter + all slider values)
 * - `thumb.jpg`    small render for the gallery grid
 */
class FileProjectRepository(
    filesDir: File,
    private val imageLoader: ImageLoader,
    private val json: Json = DefaultJson,
) : ProjectRepository {

    private val root = File(filesDir, "projects")
    private val mutex = Mutex()
    private val _projects = MutableStateFlow<List<ProjectSummary>>(emptyList())
    override val projects: StateFlow<List<ProjectSummary>> = _projects.asStateFlow()

    override suspend fun refresh() = withContext(Dispatchers.IO) {
        mutex.withLock { _projects.value = scan() }
    }

    override suspend fun create(original: Bitmap, project: EditProject, thumbnail: Bitmap) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                dir(project.id).mkdirs()
                imageLoader.saveJpeg(original, originalFile(project.id), quality = 95)
                writeProject(project, thumbnail)
                _projects.value = scan()
            }
        }
    }

    override suspend fun load(id: String): EditProject? = withContext(Dispatchers.IO) {
        mutex.withLock { readProject(id) }
    }

    override suspend fun save(project: EditProject, thumbnail: Bitmap?) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                if (!dir(project.id).exists()) return@withLock // deleted meanwhile
                writeProject(project, thumbnail)
                _projects.value = scan()
            }
        }
    }

    override suspend fun delete(id: String) {
        withContext(Dispatchers.IO) {
            mutex.withLock {
                dir(id).deleteRecursively()
                _projects.value = scan()
            }
        }
    }

    override fun originalFile(id: String) = File(dir(id), "original.jpg")

    override fun thumbnailFile(id: String) = File(dir(id), "thumb.jpg")

    private fun dir(id: String): File {
        require(id.matches(ID_PATTERN)) { "Invalid project id" }
        return File(root, id)
    }

    private fun projectFile(id: String) = File(dir(id), "edit.json")

    private suspend fun writeProject(project: EditProject, thumbnail: Bitmap?) {
        thumbnail?.let { imageLoader.saveJpeg(it, thumbnailFile(project.id), quality = 88) }
        val file = projectFile(project.id)
        val tmp = File(file.parentFile, "edit.json.tmp")
        tmp.writeText(json.encodeToString(EditProject.serializer(), project))
        // Write-then-rename so a crash never leaves a truncated edit.json.
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private fun readProject(id: String): EditProject? {
        val file = projectFile(id)
        if (!file.exists()) return null
        return runCatching { json.decodeFromString(EditProject.serializer(), file.readText()) }
            .onFailure { Log.w(TAG, "Corrupt project $id", it) }
            .getOrNull()
    }

    private fun scan(): List<ProjectSummary> {
        val dirs = root.listFiles { f -> f.isDirectory && f.name.matches(ID_PATTERN) }
            ?: return emptyList()
        return dirs.mapNotNull { d ->
            val p = readProject(d.name) ?: return@mapNotNull null
            // The thumbnail is cropped like the edit, so the grid card takes the cropped proportions.
            val crop = p.edit.aspectRatio.crop(p.width, p.height)
            ProjectSummary(p.id, thumbnailFile(p.id), p.updatedAt, crop.width, crop.height)
        }.sortedByDescending { it.updatedAt }
    }

    companion object {
        private const val TAG = "FileProjectRepository"
        private val ID_PATTERN = Regex("[A-Za-z0-9_-]{1,64}")

        val DefaultJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
            prettyPrint = true
        }
    }
}
