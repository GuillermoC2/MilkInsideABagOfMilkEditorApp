package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.util.Log
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.toRoute
import com.example.milkinsideabagofmilkphotoeditor.MilkApp
import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageLoader
import com.example.milkinsideabagofmilkphotoeditor.data.project.EditProject
import com.example.milkinsideabagofmilkphotoeditor.data.project.PhotoImporter
import com.example.milkinsideabagofmilkphotoeditor.di.AppContainer
import com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditHistory
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamGroup
import com.example.milkinsideabagofmilkphotoeditor.ui.navigation.Destination
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min

/**
 * Editor logic. The edit itself is just an [EditState] (filter id + float maps), so live slider
 * updates, undo/redo and autosave are all cheap state swaps; the GL preview re-renders from it.
 */
class EditorViewModel(
    private val projectId: String,
    private val container: AppContainer,
) : ViewModel(), EditorActions {

    private val repository = container.projectRepository
    private val renderer = container.offscreenRenderer

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var project: EditProject? = null
    private var history = EditHistory(_state.value.edit)
    private var saveJob: Job? = null
    private var dirty = false

    init {
        viewModelScope.launch { load() }
    }

    // ------------------------------------------------------------------ intents

    override fun selectFilter(filter: FilterDefinition) {
        if (filter.id == _state.value.edit.filterId) return
        commit(_state.value.edit.withFilter(filter.id))
    }

    override fun selectGroup(group: ParamGroup) = _state.update { it.copy(selectedGroup = group) }

    /** Live update while dragging: re-renders but does not create an undo step yet. */
    override fun changeParam(paramId: String, value: Float) {
        _state.update { s -> s.copy(edit = s.edit.withValue(s.filter, paramId, value)) }
    }

    /** Drag finished: record one undo step and autosave. */
    override fun finishParamChange() = commit(_state.value.edit)

    override fun resetParam(paramId: String) {
        val s = _state.value
        val default = s.filter.param(paramId)?.default ?: return
        commit(s.edit.withValue(s.filter, paramId, default))
    }

    override fun resetFilter() {
        val s = _state.value
        commit(s.edit.reset(s.filter))
    }

    override fun undo() = applyFromHistory(history.undo())

    override fun redo() = applyFromHistory(history.redo())

    /** Renders the original at full resolution and saves it to the device gallery. */
    fun export() {
        if (_state.value.isExporting || _state.value.isLoading) return
        _state.update { it.copy(isExporting = true) }
        viewModelScope.launch {
            val s = _state.value
            val result = runCatching {
                val maxSide = min(PhotoImporter.MAX_IMAGE_SIDE, renderer.maxTextureSize())
                val full = container.imageLoader.decode(repository.originalFile(projectId), maxSide)
                val rendered = try {
                    renderer.render(full, s.filter, s.values)
                } finally {
                    full.recycle()
                }
                try {
                    container.imageExporter.saveToGallery(rendered, exportName())
                } finally {
                    rendered.recycle()
                }
            }
            result.exceptionOrNull()?.let { Log.e(TAG, "Export failed", it) }
            _state.update { it.copy(isExporting = false) }
            _events.send(if (result.isSuccess) EditorEvent.ExportSucceeded else EditorEvent.ExportFailed)
        }
    }

    override fun onCleared() {
        // Leaving the editor: flush pending changes on a scope that outlives this ViewModel.
        saveJob?.cancel()
        if (dirty) container.appScope.launch { save() }
    }

    // ------------------------------------------------------------------ internals

    private suspend fun load() {
        val p = repository.load(projectId)
        if (p == null) {
            _state.update { it.copy(isLoading = false, loadFailed = true) }
            return
        }
        project = p
        val preview = runCatching {
            container.imageLoader.decode(repository.originalFile(projectId), PREVIEW_MAX_SIDE)
        }.getOrElse {
            Log.e(TAG, "Cannot decode original", it)
            _state.update { s -> s.copy(isLoading = false, loadFailed = true) }
            return
        }
        // Projects may reference a filter that no longer exists: fall back to the default one.
        val edit = p.edit.copy(filterId = FilterRegistry.get(p.edit.filterId).id)
        history = EditHistory(edit)
        _state.update {
            val filter = FilterRegistry.get(edit.filterId)
            it.copy(
                isLoading = false,
                preview = preview,
                imageWidth = preview.width,
                imageHeight = preview.height,
                edit = edit,
                selectedGroup = it.selectedGroup.takeIf { g -> g in filter.groups() } ?: filter.groups().first(),
            )
        }
        renderFilterThumbnails(_state.value.filters)
    }

    private fun commit(edit: EditState) {
        history.push(edit)
        _state.update { s ->
            val filter = FilterRegistry.get(edit.filterId)
            s.copy(
                edit = edit,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                selectedGroup = s.selectedGroup.takeIf { it in filter.groups() } ?: filter.groups().first(),
            )
        }
        scheduleSave()
    }

    private fun applyFromHistory(edit: EditState) {
        _state.update { s ->
            val filter = FilterRegistry.get(edit.filterId)
            s.copy(
                edit = edit,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                selectedGroup = s.selectedGroup.takeIf { it in filter.groups() } ?: filter.groups().first(),
            )
        }
        scheduleSave()
    }

    private fun scheduleSave() {
        dirty = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            save()
            renderFilterThumbnails(listOf(_state.value.filter))
        }
    }

    /** Persists the current edit and refreshes the gallery thumbnail. */
    private suspend fun save() = withContext(NonCancellable) {
        val p = project ?: return@withContext
        val s = _state.value
        val preview = s.preview ?: return@withContext
        val updated = p.copy(
            updatedAt = System.currentTimeMillis(),
            edit = s.edit,
            filterVersions = s.edit.valuesByFilter.keys.associateWith { FilterRegistry.get(it).version } +
                (s.filter.id to s.filter.version),
        )
        runCatching {
            val thumb = container.photoImporter.renderThumbnail(preview, s.filter, s.values)
            repository.save(updated, thumb)
            thumb.recycle()
            project = updated
            dirty = false
        }.onFailure { Log.e(TAG, "Autosave failed", it) }
    }

    /** Small real previews of each filter on this photo, with that filter's current values. */
    private suspend fun renderFilterThumbnails(filters: List<FilterDefinition>) {
        val preview = _state.value.preview ?: return
        val small = ImageLoader.scaledCopy(preview, FILTER_THUMB_SIDE)
        try {
            val edit = _state.value.edit
            val bitmaps = renderer.renderVariants(small, filters.map { it to edit.valuesFor(it) })
            val images = filters.zip(bitmaps).associate { (f, b) -> f.id to b.asImageBitmap() }
            _state.update { it.copy(filterThumbnails = it.filterThumbnails + images) }
        } catch (t: Throwable) {
            Log.e(TAG, "Filter thumbnails failed", t)
        } finally {
            if (small !== preview) small.recycle()
        }
    }

    private fun exportName(): String =
        "milk_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.ROOT).format(Date())

    companion object {
        private const val TAG = "EditorViewModel"
        private const val PREVIEW_MAX_SIDE = 2048
        private const val FILTER_THUMB_SIDE = 220
        private const val AUTOSAVE_DELAY_MS = 700L

        val Factory = viewModelFactory {
            initializer {
                val app = this[APPLICATION_KEY] as MilkApp
                val route = createSavedStateHandle().toRoute<Destination.Editor>()
                EditorViewModel(route.projectId, app.container)
            }
        }
    }
}
