package com.example.milkinsideabagofmilkphotoeditor.data.preset

import com.example.milkinsideabagofmilkphotoeditor.filters.model.FilterDefinition
import kotlinx.serialization.Serializable

/**
 * A named snapshot of one filter's slider values, saved by the user ("my configurations").
 * Presets are global (shared by every photo), not part of a project.
 *
 * @property values the filter's values when it was saved. Always read them through
 *   [FilterDefinition.resolve], so presets saved before a parameter existed keep working.
 */
@Serializable
data class FilterPreset(
    val id: String,
    val name: String,
    val filterId: String,
    val values: Map<String, Float>,
    val createdAt: Long,
) {
    companion object {
        const val MAX_NAME_LENGTH = 24

        /** Trims and limits a user-typed name; returns null if nothing is left. */
        fun cleanName(raw: String): String? =
            raw.trim().replace(Regex("\\s+"), " ").take(MAX_NAME_LENGTH).trim().ifEmpty { null }
    }
}
