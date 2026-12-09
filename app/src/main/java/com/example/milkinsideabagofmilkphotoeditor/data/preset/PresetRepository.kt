package com.example.milkinsideabagofmilkphotoeditor.data.preset

import android.util.Log
import com.example.milkinsideabagofmilkphotoeditor.data.project.FileProjectRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** Saved filter configurations. The UI only talks to this interface. */
interface PresetRepository {
    /** Every preset, oldest first (new ones appear at the end of the carousel). */
    val presets: StateFlow<List<FilterPreset>>

    /** Reads the presets from disk the first time; later calls do nothing. */
    suspend fun ensureLoaded()

    suspend fun add(name: String, filterId: String, values: Map<String, Float>): FilterPreset

    suspend fun rename(id: String, name: String)

    suspend fun delete(id: String)
}

/** Stores all presets in one small JSON file: `filesDir/presets.json`. */
class FilePresetRepository(
    filesDir: File,
    private val json: Json = FileProjectRepository.DefaultJson,
) : PresetRepository {

    @Serializable
    private data class PresetFile(val presets: List<FilterPreset> = emptyList(), val schemaVersion: Int = 1)

    private val file = File(filesDir, "presets.json")
    private val mutex = Mutex()
    private var loaded = false
    private val _presets = MutableStateFlow<List<FilterPreset>>(emptyList())
    override val presets: StateFlow<List<FilterPreset>> = _presets.asStateFlow()

    override suspend fun ensureLoaded() = withContext(Dispatchers.IO) {
        mutex.withLock { loadLocked() }
    }

    override suspend fun add(name: String, filterId: String, values: Map<String, Float>): FilterPreset =
        mutate { list ->
            val preset = FilterPreset(
                id = UUID.randomUUID().toString(),
                name = name,
                filterId = filterId,
                values = values,
                createdAt = System.currentTimeMillis(),
            )
            (list + preset) to preset
        }

    override suspend fun rename(id: String, name: String) = mutate { list ->
        list.map { if (it.id == id) it.copy(name = name) else it } to Unit
    }

    override suspend fun delete(id: String) = mutate { list -> list.filterNot { it.id == id } to Unit }

    private suspend fun <T> mutate(block: (List<FilterPreset>) -> Pair<List<FilterPreset>, T>): T =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                loadLocked()
                val (updated, result) = block(_presets.value)
                write(updated)
                _presets.value = updated
                result
            }
        }

    private fun loadLocked() {
        if (loaded) return
        loaded = true
        if (!file.exists()) return
        _presets.value = runCatching { json.decodeFromString(PresetFile.serializer(), file.readText()).presets }
            .onFailure { Log.w(TAG, "Corrupt presets file", it) }
            .getOrDefault(emptyList())
    }

    private fun write(list: List<FilterPreset>) {
        val tmp = File(file.parentFile, "presets.json.tmp")
        tmp.writeText(json.encodeToString(PresetFile.serializer(), PresetFile(list)))
        // Write-then-rename so a crash never leaves a truncated file.
        if (!tmp.renameTo(file)) {
            file.delete()
            tmp.renameTo(file)
        }
    }

    private companion object {
        const val TAG = "FilePresetRepository"
    }
}
