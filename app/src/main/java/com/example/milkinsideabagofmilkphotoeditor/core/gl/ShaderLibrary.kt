package com.example.milkinsideabagofmilkphotoeditor.core.gl

import android.content.res.AssetManager
import java.util.concurrent.ConcurrentHashMap

/**
 * Loads GLSL sources from `assets/shaders/` and caches the text.
 * Thread-safe; compiled programs are per GL context and live in the pipelines.
 */
class ShaderLibrary(private val assets: AssetManager) {
    private val cache = ConcurrentHashMap<String, String>()

    fun source(name: String): String = cache.getOrPut(name) {
        assets.open("shaders/$name").bufferedReader().use { it.readText() }
    }

    companion object {
        const val VERTEX = "fullscreen.vert"
        const val PRESENT = "present.frag"
    }
}
