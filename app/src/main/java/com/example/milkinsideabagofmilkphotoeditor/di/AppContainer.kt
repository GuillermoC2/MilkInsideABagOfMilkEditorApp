package com.example.milkinsideabagofmilkphotoeditor.di

import android.content.Context
import com.example.milkinsideabagofmilkphotoeditor.core.gl.ShaderLibrary
import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageExporter
import com.example.milkinsideabagofmilkphotoeditor.core.image.ImageLoader
import com.example.milkinsideabagofmilkphotoeditor.core.render.OffscreenRenderer
import com.example.milkinsideabagofmilkphotoeditor.data.preset.FilePresetRepository
import com.example.milkinsideabagofmilkphotoeditor.data.preset.PresetRepository
import com.example.milkinsideabagofmilkphotoeditor.data.project.FileProjectRepository
import com.example.milkinsideabagofmilkphotoeditor.data.project.PhotoImporter
import com.example.milkinsideabagofmilkphotoeditor.data.project.ProjectRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Manual dependency container (one per process). Simple on purpose; can be replaced by Hilt
 * later without changing the classes it builds.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Outlives screens: used for work that must finish after leaving one (final autosave). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val shaderLibrary = ShaderLibrary(appContext.assets)
    val imageLoader = ImageLoader(appContext)
    val imageExporter = ImageExporter(appContext)
    val offscreenRenderer = OffscreenRenderer(shaderLibrary)
    val projectRepository: ProjectRepository = FileProjectRepository(appContext.filesDir, imageLoader)
    val presetRepository: PresetRepository = FilePresetRepository(appContext.filesDir)
    val photoImporter = PhotoImporter(imageLoader, offscreenRenderer, projectRepository)
}
