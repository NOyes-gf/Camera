package com.example.ui

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.data.PhotoRepository
import com.example.ui.camera.CameraViewModel
import com.example.ui.editor.EditorViewModel
import com.example.ui.gallery.GalleryViewModel

class LumaCamViewModelFactory(
    private val application: Application,
    private val repository: PhotoRepository,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(CameraViewModel::class.java) ->
            CameraViewModel(application, repository) as T
        modelClass.isAssignableFrom(GalleryViewModel::class.java) ->
            GalleryViewModel(repository) as T
        modelClass.isAssignableFrom(EditorViewModel::class.java) ->
            EditorViewModel(application, repository) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
