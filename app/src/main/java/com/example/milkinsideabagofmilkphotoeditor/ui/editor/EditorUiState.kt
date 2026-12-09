package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import com.example.milkinsideabagofmilkphotoeditor.data.preset.FilterPreset
import com.example.milkinsideabagofmilkphotoeditor.filters.library.FilterRegistry
import com.example.milkinsideabagofmilkphotoeditor.filters.model.EditState
import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import com.example.milkinsideabagofmilkphotoeditor.filters.model.ParamGroup

@Immutable
data class EditorUiState(
    val isLoading: Boolean = true,
    val loadFailed: Boolean = false,
    /** Downscaled original (<= 2048 px) uploaded to the GL preview. */
    val preview: Bitmap? = null,
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val filters: List<FilterDefinition> = FilterRegistry.all,
    val edit: EditState = EditState(FilterRegistry.default.id),
    val selectedGroup: ParamGroup = ParamGroup.COLOR,
    val filterThumbnails: Map<String, ImageBitmap> = emptyMap(),
    /** Saved configurations whose filter still exists, in carousel order. */
    val presets: List<FilterPreset> = emptyList(),
    /** Preview of each preset on this photo, keyed by preset id. */
    val presetThumbnails: Map<String, ImageBitmap> = emptyMap(),
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isExporting: Boolean = false,
) {
    /** Active filter. */
    val filter: FilterDefinition = FilterRegistry.get(edit.filterId)

    /** Saved configuration selected right now (null for a plain filter, or if it was deleted). */
    val activePreset: FilterPreset? = edit.presetId?.let { id -> presets.firstOrNull { it.id == id } }

    /** Complete values of the active look (defaults filled in). */
    val values: Map<String, Float> = edit.activeValues(filter)

    /** What "reset" goes back to: the saved values of a configuration, else the filter defaults. */
    val defaults: Map<String, Float> = activePreset?.let { filter.resolve(it.values) } ?: filter.defaults()
}

/** User intents of the editor (implemented by [EditorViewModel]; fake it in previews/tests). */
interface EditorActions {
    fun selectFilter(filter: FilterDefinition)
    fun selectGroup(group: ParamGroup)
    fun changeParam(paramId: String, value: Float)
    fun finishParamChange()
    fun resetParam(paramId: String)
    fun resetFilter()
    /** Saves the active filter with its current values as a named configuration. */
    fun savePreset(name: String)
    fun applyPreset(preset: FilterPreset)
    fun renamePreset(id: String, name: String)
    fun deletePreset(id: String)
    fun undo()
    fun redo()
}

sealed interface EditorEvent {
    data object ExportSucceeded : EditorEvent
    data object ExportFailed : EditorEvent
}
