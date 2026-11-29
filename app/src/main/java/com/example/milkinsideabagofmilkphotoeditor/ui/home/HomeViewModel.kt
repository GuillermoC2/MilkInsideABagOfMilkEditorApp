package com.example.milkinsideabagofmilkphotoeditor.ui.home

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.milkinsideabagofmilkphotoeditor.MilkApp
import com.example.milkinsideabagofmilkphotoeditor.data.project.PhotoImporter
import com.example.milkinsideabagofmilkphotoeditor.data.project.ProjectRepository
import com.example.milkinsideabagofmilkphotoeditor.data.project.ProjectSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import java.io.File

sealed interface HomeEvent {
    data class OpenProject(val projectId: String) : HomeEvent
    data object ImportFailed : HomeEvent
}

class HomeViewModel(
    private val repository: ProjectRepository,
    private val importer: PhotoImporter,
) : ViewModel() {

    val projects: StateFlow<List<ProjectSummary>> = repository.projects

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _events = Channel<HomeEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch { repository.refresh() }
    }

    /**
     * Imports a picked or captured photo as a new project and opens it.
     * @param tempFile camera capture to delete once imported.
     */
    fun import(uri: Uri, tempFile: File? = null) {
        if (_importing.value) return
        _importing.value = true
        viewModelScope.launch {
            runCatching { importer.import(uri) }
                .onSuccess { _events.send(HomeEvent.OpenProject(it)) }
                .onFailure {
                    Log.e(TAG, "Import failed", it)
                    _events.send(HomeEvent.ImportFailed)
                }
            tempFile?.delete()
            _importing.value = false
        }
    }

    fun delete(projectId: String) {
        viewModelScope.launch { repository.delete(projectId) }
    }

    companion object {
        private const val TAG = "HomeViewModel"

        val Factory = viewModelFactory {
            initializer {
                val container = (this[APPLICATION_KEY] as MilkApp).container
                HomeViewModel(container.projectRepository, container.photoImporter)
            }
        }
    }
}
