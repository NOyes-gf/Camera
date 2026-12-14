package com.example.ui.editor

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PhotoRepository
import com.example.model.CapturedPhoto
import com.example.model.FilterPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditorUiState(
    val sourceBitmap: Bitmap? = null,
    val capturedPhoto: CapturedPhoto? = null,
    val selectedFilter: FilterPreset = FilterPreset.ORIGINAL,
    val intensity: Float = 1f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,
    val isComparingOriginal: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val savedSuccessMessage: String? = null,
    val shareUri: Uri? = null,
)

class EditorViewModel(
    application: Application,
    private val repository: PhotoRepository,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    fun loadCapturedPhoto(photoId: String) {
        val photo = repository.getPhotoById(photoId)
        if (photo == null) {
            _uiState.update {
                it.copy(isLoading = false, errorMessage = "Photo not found.")
            }
            return
        }
        val initialPreset = FilterPreset.fromId(photo.filterId)
        _uiState.update {
            it.copy(
                isLoading = true,
                capturedPhoto = photo,
                selectedFilter = initialPreset,
                intensity = 1f,
                brightness = 0f,
                contrast = 1f,
                errorMessage = null,
                savedSuccessMessage = null,
            )
        }
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromPathOrUri(photo.sourcePath, maxDimension = 1800)
                ?: repository.loadBitmapFromPathOrUri(photo.displayPath, maxDimension = 1800)
            _uiState.update {
                if (bitmap != null) {
                    it.copy(sourceBitmap = bitmap, isLoading = false)
                } else {
                    it.copy(isLoading = false, errorMessage = "Could not load image.")
                }
            }
        }
    }

    fun loadExternalUri(uriString: String) {
        _uiState.update {
            it.copy(
                isLoading = true,
                capturedPhoto = null,
                selectedFilter = FilterPreset.ORIGINAL,
                intensity = 1f,
                brightness = 0f,
                contrast = 1f,
                errorMessage = null,
                savedSuccessMessage = null,
            )
        }
        viewModelScope.launch {
            val bitmap = repository.loadBitmapFromPathOrUri(uriString, maxDimension = 1800)
            _uiState.update {
                if (bitmap != null) {
                    it.copy(sourceBitmap = bitmap, isLoading = false)
                } else {
                    it.copy(isLoading = false, errorMessage = "Could not load selected image.")
                }
            }
        }
    }

    fun selectFilter(preset: FilterPreset) {
        _uiState.update { it.copy(selectedFilter = preset, savedSuccessMessage = null) }
    }

    fun setIntensity(value: Float) {
        _uiState.update { it.copy(intensity = value.coerceIn(0f, 1f), savedSuccessMessage = null) }
    }

    fun setBrightness(value: Float) {
        _uiState.update { it.copy(brightness = value.coerceIn(-0.35f, 0.35f), savedSuccessMessage = null) }
    }

    fun setContrast(value: Float) {
        _uiState.update { it.copy(contrast = value.coerceIn(0.65f, 1.45f), savedSuccessMessage = null) }
    }

    fun resetAdjustments() {
        _uiState.update {
            it.copy(
                selectedFilter = FilterPreset.ORIGINAL,
                intensity = 1f,
                brightness = 0f,
                contrast = 1f,
                savedSuccessMessage = null,
            )
        }
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
    }

    fun saveFilteredCopy() {
        val state = _uiState.value
        val bitmap = state.sourceBitmap ?: return
        if (state.isSaving) return

        _uiState.update { it.copy(isSaving = true, errorMessage = null, savedSuccessMessage = null) }
        viewModelScope.launch {
            runCatching {
                repository.saveEditedBitmap(
                    sourceBitmap = bitmap,
                    filterPreset = state.selectedFilter,
                    intensity = state.intensity,
                    brightness = state.brightness,
                    contrast = state.contrast,
                )
            }.onSuccess { savedPhoto ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        capturedPhoto = savedPhoto,
                        savedSuccessMessage = "Filtered photo saved to Gallery",
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = err.localizedMessage ?: "Failed to save filtered photo.",
                    )
                }
            }
        }
    }

    fun prepareShare() {
        val state = _uiState.value
        val bitmap = state.sourceBitmap ?: return
        viewModelScope.launch {
            val uri = repository.prepareShareUri(
                bitmap = bitmap,
                preset = state.selectedFilter,
                intensity = state.intensity,
                brightness = state.brightness,
                contrast = state.contrast,
            )
            _uiState.update { it.copy(shareUri = uri) }
        }
    }

    fun consumeShareUri() {
        _uiState.update { it.copy(shareUri = null) }
    }

    fun clearSavedMessage() {
        _uiState.update { it.copy(savedSuccessMessage = null) }
    }
}
