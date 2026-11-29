package com.example.milkinsideabagofmilkphotoeditor.filters.library

import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition

/**
 * Every filter available in the app, in carousel order.
 * To add a filter: create its [FilterDefinition] (e.g. reusing [MilkPipeline] with new
 * [MilkDefaults], or with its own shaders in `assets/shaders/`) and append it here.
 */
object FilterRegistry {
    val all: List<FilterDefinition> = listOf(
        MilkInsideFilter,
        MilkOutsideFilter,
    )

    val default: FilterDefinition get() = all.first()

    private val byId = all.associateBy { it.id }

    /** Unknown ids (e.g. a filter removed in a later version) fall back to [default]. */
    fun get(id: String): FilterDefinition = byId[id] ?: default
}
