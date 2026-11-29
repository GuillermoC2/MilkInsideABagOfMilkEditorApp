package com.example.milkinsideabagofmilkphotoeditor.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation routes. */
sealed interface Destination {
    @Serializable
    data object Home : Destination

    /**
     * @param thumbnailKey cache key of the gallery thumbnail, so the editor can show it instantly
     *   (from memory) while the full image loads, making the shared transition seamless.
     */
    @Serializable
    data class Editor(val projectId: String, val thumbnailKey: String? = null) : Destination
}
