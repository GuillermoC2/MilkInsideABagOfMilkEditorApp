package com.example.milkinsideabagofmilkphotoeditor.filters.model

import kotlinx.serialization.Serializable

/**
 * Everything needed to reproduce an edit: the active filter and the values of every filter
 * the user has touched (switching filters back and forth keeps each one's tweaks).
 * This is what undo/redo, autosave and export work with.
 */
@Serializable
data class EditState(
    val filterId: String,
    val valuesByFilter: Map<String, Map<String, Float>> = emptyMap(),
) {
    fun valuesFor(filter: FilterDefinition): Map<String, Float> =
        filter.resolve(valuesByFilter[filter.id].orEmpty())

    fun withValue(filter: FilterDefinition, paramId: String, value: Float): EditState {
        val current = valuesFor(filter).toMutableMap()
        val param = filter.param(paramId) ?: return this
        current[paramId] = param.sanitize(value)
        return copy(valuesByFilter = valuesByFilter + (filter.id to current))
    }

    fun withFilter(filterId: String): EditState = copy(filterId = filterId)

    fun reset(filter: FilterDefinition): EditState =
        copy(valuesByFilter = valuesByFilter + (filter.id to filter.defaults()))
}
