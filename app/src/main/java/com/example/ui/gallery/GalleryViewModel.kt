package com.example.ui.gallery

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PhotoRepository
import com.example.model.CapturedPhoto
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class GalleryViewModel(
    private val repository: PhotoRepository,
) : ViewModel() {

    val photos: StateFlow<List<CapturedPhoto>> = repository.photos

    fun refresh() {
        viewModelScope.launch {
            repository.refresh()
        }
    }

    fun deletePhoto(photo: CapturedPhoto) {
        viewModelScope.launch {
            repository.deletePhoto(photo)
        }
    }
}
