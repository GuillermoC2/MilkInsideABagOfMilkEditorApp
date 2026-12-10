package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.graphics.Bitmap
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
import com.example.milkinsideabagofmilkphotoeditor.data.preset.FilterPreset
import com.example.milkinsideabagofmilkphotoeditor.data.project.EditProject
import com.example.milkinsideabagofmilkphotoeditor.data.project.PhotoImporter
import com.example.milkinsideabagofmilkphotoeditor.di.AppContainer
import com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry
import com.example.milkinsideabagofmilkphotoeditor.filters.model.AspectRatio
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditHistory
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.ui.navigation.Destination
import kotlinx.coroutines.CancellationException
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
    private val presetRepository = container.presetRepository

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _events = Channel<EditorEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    private var project: EditProject? = null
    private var history = EditHistory(_state.value.edit)
    private var saveJob: Job? = null
    private var thumbnailsJob: Job? = null

    /** Uncropped original, downscaled for the preview; [EditorUiState.preview] is cut from it. */
    private var source: Bitmap? = null
    private var dirty = false

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { observePresets() }
    }

    // ------------------------------------------------------------------ intents

    override fun selectFilter(filter: FilterDefinition) {
        val edit = _state.value.edit
        if (filter.id == edit.filterId && edit.presetId == null) return
        commit(_state.value.edit.withFilter(filter.id))
    }

    override fun selectTab(tab: EditorTab) = _state.update { it.copy(selectedTab = tab) }

    override fun selectAspect(ratio: AspectRatio) {
        val edit = _state.value.edit
        if (edit.aspectRatio != ratio) commit(edit.withAspect(ratio))
    }

    /** Live update while dragging: re-renders but does not create an undo step yet. */
    override fun changeParam(paramId: String, value: Float) {
        _state.update { s -> s.copy(edit = s.edit.withValue(s.filter, paramId, value)) }
    }

    /** Drag finished: record one undo step and autosave. */
    override fun finishParamChange() = commit(_state.value.edit)

    override fun resetParam(paramId: String) {
        val s = _state.value
        val default = s.defaults[paramId] ?: return
        commit(s.edit.withValue(s.filter, paramId, default))
    }

    override fun resetFilter() {
        val s = _state.value
        commit(s.edit.reset(s.defaults))
    }

    override fun savePreset(name: String) {
        val clean = FilterPreset.cleanName(name) ?: return
        val s = _state.value
        viewModelScope.launch {
            runCatching { presetRepository.add(clean, s.filter.id, s.values) }
                .onFailure { Log.e(TAG, "Saving preset failed", it) }
        }
    }

    /**
     * Selects a saved configuration as its own look: the base filter's values are not touched,
     * and slider changes made afterwards only affect this configuration.
     */
    override fun applyPreset(preset: FilterPreset) {
        val edit = _state.value.edit
        if (edit.presetId == preset.id) return
        val filter = FilterRegistry.all.firstOrNull { it.id == preset.filterId } ?: return
        commit(edit.withPreset(filter, preset.id, preset.values))
    }

    override fun renamePreset(id: String, name: String) {
        val clean = FilterPreset.cleanName(name) ?: return
        viewModelScope.launch {
            runCatching { presetRepository.rename(id, clean) }
                .onFailure { Log.e(TAG, "Renaming preset failed", it) }
        }
    }

    override fun deletePreset(id: String) {
        viewModelScope.launch {
            runCatching { presetRepository.delete(id) }
                .onFailure { Log.e(TAG, "Deleting preset failed", it) }
        }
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
                val full = cropTo(
                    container.imageLoader.decode(repository.originalFile(projectId), maxSide),
                    s.edit.aspectRatio,
                    recycleSource = true,
                )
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
        source = runCatching {
            container.imageLoader.decode(repository.originalFile(projectId), PREVIEW_MAX_SIDE)
        }.getOrElse {
            Log.e(TAG, "Cannot decode original", it)
            _state.update { s -> s.copy(isLoading = false, loadFailed = true) }
            return
        }
        // Projects may reference a filter that no longer exists: fall back to the default one.
        val edit = p.edit.copy(filterId = FilterRegistry.get(p.edit.filterId).id)
        history = EditHistory(edit)
        _state.update { it.copy(isLoading = false) }
        show(edit)
    }

    private suspend fun observePresets() {
        runCatching { presetRepository.ensureLoaded() }.onFailure { Log.e(TAG, "Loading presets failed", it) }
        val known = FilterRegistry.all.map { it.id }.toSet()
        presetRepository.presets.collect { all ->
            // Presets of a filter removed in a later version are kept on disk but hidden.
            val presets = all.filter { it.filterId in known }
            val ids = presets.map { it.id }.toSet()
            _state.update { s ->
                s.copy(presets = presets, presetThumbnails = s.presetThumbnails.filterKeys { it in ids })
            }
            renderPresetThumbnails()
        }
    }

    private fun commit(edit: EditState) {
        history.push(edit)
        show(edit)
        scheduleSave()
    }

    private fun applyFromHistory(edit: EditState) {
        show(edit)
        scheduleSave()
    }

    /**
     * Makes [edit] the visible one. When its aspect ratio changes, the preview is re-cropped from
     * [source] and every carousel thumbnail is re-rendered with the new framing.
     */
    private fun show(edit: EditState) {
        val current = _state.value
        val reframe = current.preview == null || current.edit.aspectRatio != edit.aspectRatio
        val preview = if (reframe) source?.let { cropTo(it, edit.aspectRatio) } else current.preview
        _state.update { s ->
            val tabs = EditorTab.forFilter(FilterRegistry.get(edit.filterId))
            s.copy(
                edit = edit,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                selectedTab = s.selectedTab.takeIf { it in tabs } ?: tabs.first(),
                preview = preview,
                imageWidth = preview?.width ?: s.imageWidth,
                imageHeight = preview?.height ?: s.imageHeight,
                originalRatio = source?.let { it.width.toFloat() / it.height } ?: s.originalRatio,
            )
        }
        if (reframe && preview != null) {
            thumbnailsJob?.cancel()
            thumbnailsJob = viewModelScope.launch {
                renderFilterThumbnails(_state.value.filters)
                renderPresetThumbnails(all = true)
            }
        }
    }

    /**
     * [bitmap] cropped around its centre to [ratio] (the bitmap itself for the original ratio).
     * With [recycleSource], [bitmap] is recycled if a new one was created.
     */
    private fun cropTo(bitmap: Bitmap, ratio: AspectRatio, recycleSource: Boolean = false): Bitmap {
        val r = ratio.crop(bitmap.width, bitmap.height)
        return ImageLoader.cropped(bitmap, r.left, r.top, r.width, r.height).also {
            if (recycleSource && it !== bitmap) bitmap.recycle()
        }
    }

    private fun scheduleSave() {
        dirty = true
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(AUTOSAVE_DELAY_MS)
            save()
            val s = _state.value
            if (s.edit.presetId == null) renderFilterThumbnails(listOf(s.filter))
            else renderPresetThumbnails(onlyId = s.edit.presetId)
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
            // Only clean if nothing changed while saving; otherwise a later save is still pending.
            if (_state.value.edit == s.edit) dirty = false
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
            // Framing changed while rendering: these show the old crop, a newer render follows.
            if (_state.value.preview !== preview) return
            _state.update { it.copy(filterThumbnails = it.filterThumbnails + images) }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Filter thumbnails failed", t)
        } finally {
            if (small !== preview) small.recycle()
        }
    }

    /**
     * Previews of saved configurations, with their values in this photo's edit (or their saved
     * values if not used here yet). By default only those without a preview; [onlyId] re-renders
     * one and [all] every one.
     */
    private suspend fun renderPresetThumbnails(onlyId: String? = null, all: Boolean = false) {
        val s = _state.value
        val preview = s.preview ?: return
        val missing = when {
            onlyId != null -> s.presets.filter { it.id == onlyId }
            all -> s.presets
            else -> s.presets.filter { it.id !in s.presetThumbnails }
        }
        if (missing.isEmpty()) return
        val small = ImageLoader.scaledCopy(preview, FILTER_THUMB_SIDE)
        try {
            val variants = missing.map { p ->
                val filter = FilterRegistry.get(p.filterId)
                filter to (s.edit.presetValues(filter, p.id) ?: filter.resolve(p.values))
            }
            val bitmaps = renderer.renderVariants(small, variants)
            val images = missing.zip(bitmaps).associate { (p, b) -> p.id to b.asImageBitmap() }
            if (_state.value.preview !== preview) return
            _state.update { st ->
                val ids = st.presets.map { it.id }.toSet()
                st.copy(presetThumbnails = (st.presetThumbnails + images).filterKeys { it in ids })
            }
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            Log.e(TAG, "Preset thumbnails failed", t)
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
