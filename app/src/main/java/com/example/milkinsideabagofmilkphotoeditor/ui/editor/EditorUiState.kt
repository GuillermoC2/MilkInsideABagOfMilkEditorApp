package com.example.milkinsideabagofmilkphotoeditor.ui.editor

import android.graphics.Bitmap
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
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
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val isExporting: Boolean = false,
) {
    /** Active filter. */
    val filter: FilterDefinition = FilterRegistry.get(edit.filterId)

    /** Complete values of the active filter (defaults filled in). */
    val values: Map<String, Float> = edit.valuesFor(filter)
}

/** User intents of the editor (implemented by [EditorViewModel]; fake it in previews/tests). */
interface EditorActions {
    fun selectFilter(filter: FilterDefinition)
    fun selectGroup(group: ParamGroup)
    fun changeParam(paramId: String, value: Float)
    fun finishParamChange()
    fun resetParam(paramId: String)
    fun resetFilter()
    fun undo()
    fun redo()
}

sealed interface EditorEvent {
    data object ExportSucceeded : EditorEvent
    data object ExportFailed : EditorEvent
}
