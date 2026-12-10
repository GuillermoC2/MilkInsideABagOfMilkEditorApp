package com.example.milkinsideabagofmilkphotoeditor.filters.model

import kotlinx.serialization.Serializable

/**
 * Everything needed to reproduce an edit: the active look and the values of every look
 * the user has touched (switching back and forth keeps each one's tweaks).
 * This is what undo/redo, autosave and export work with.
 *
 * A look is either a plain filter ([presetId] = null) or a saved configuration built on
 * [filterId]. Saved configurations are independent looks: their values live in
 * [valuesByPreset], never in the base filter's [valuesByFilter].
 */
@Serializable
data class EditState(
    val filterId: String,
    val valuesByFilter: Map<String, Map<String, Float>> = emptyMap(),
    /** Saved configuration selected instead of the plain filter, if any. */
    val presetId: String? = null,
    /** Values of each saved configuration used in this edit (copied from it when first selected). */
    val valuesByPreset: Map<String, Map<String, Float>> = emptyMap(),
    /** [AspectRatio.id] of the output crop. */
    val aspect: String = AspectRatio.ORIGINAL.id,
) {
    val aspectRatio: AspectRatio get() = AspectRatio.fromId(aspect)

    fun withAspect(ratio: AspectRatio): EditState = copy(aspect = ratio.id)

    /** Values of the plain filter [filter] (not of any saved configuration). */
    fun valuesFor(filter: FilterDefinition): Map<String, Float> =
        filter.resolve(valuesByFilter[filter.id].orEmpty())

    /** Values of saved configuration [presetId] in this edit, or null if it was never selected. */
    fun presetValues(filter: FilterDefinition, presetId: String): Map<String, Float>? =
        valuesByPreset[presetId]?.let(filter::resolve)

    /** Values of the active look; [filter] must be the filter of [filterId]. */
    fun activeValues(filter: FilterDefinition): Map<String, Float> =
        presetId?.let { presetValues(filter, it) } ?: valuesFor(filter)

    fun withValue(filter: FilterDefinition, paramId: String, value: Float): EditState {
        val param = filter.param(paramId) ?: return this
        val current = activeValues(filter).toMutableMap()
        current[paramId] = param.sanitize(value)
        return withActiveValues(current)
    }

    /** Selects the plain filter [filterId]. */
    fun withFilter(filterId: String): EditState = copy(filterId = filterId, presetId = null)

    /**
     * Selects saved configuration [presetId] (built on [filter]). The first time, its [savedValues]
     * are copied into this edit; afterwards the tweaks made here are kept, like with filters.
     */
    fun withPreset(filter: FilterDefinition, presetId: String, savedValues: Map<String, Float>): EditState =
        copy(
            filterId = filter.id,
            presetId = presetId,
            valuesByPreset = if (presetId in valuesByPreset) valuesByPreset
            else valuesByPreset + (presetId to filter.resolve(savedValues)),
        )

    /** Sets every value of the active look to [defaults]. */
    fun reset(defaults: Map<String, Float>): EditState = withActiveValues(defaults)

    private fun withActiveValues(values: Map<String, Float>): EditState = when (val id = presetId) {
        null -> copy(valuesByFilter = valuesByFilter + (filterId to values))
        else -> copy(valuesByPreset = valuesByPreset + (id to values))
    }
}
