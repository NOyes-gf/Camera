package com.example.ui.camera

import android.app.Application
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PhotoRepository
import com.example.model.AspectRatioOption
import com.example.model.CapturedPhoto
import com.example.model.FilterPreset
import com.example.model.FlashOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executor

data class CameraUiState(
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val hasBackCamera: Boolean = true,
    val hasFrontCamera: Boolean = false,
    val hasFlashUnit: Boolean = false,
    val flashOption: FlashOption = FlashOption.OFF,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val showGrid: Boolean = true,
    val selectedFilter: FilterPreset = FilterPreset.ORIGINAL,
    val filterIntensity: Float = 1f,
    val isFilterTrayExpanded: Boolean = true,
    val zoomRatio: Float = 1f,
    val minZoomRatio: Float = 1f,
    val maxZoomRatio: Float = 4f,
    val isCapturing: Boolean = false,
    val shutterFlashTrigger: Long = 0L,
    val latestPhoto: CapturedPhoto? = null,
    val savedBannerPhoto: CapturedPhoto? = null,
    val cameraError: String? = null,
)

class CameraViewModel(
    application: Application,
    private val repository: PhotoRepository,
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private var bannerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.photos.collect { photos ->
                _uiState.update { state ->
                    state.copy(latestPhoto = photos.firstOrNull())
                }
            }
        }
    }

    fun updateCameraCapabilities(
        hasBack: Boolean,
        hasFront: Boolean,
        hasFlash: Boolean,
        resolvedLensFacing: Int,
    ) {
        _uiState.update {
            it.copy(
                hasBackCamera = hasBack,
                hasFrontCamera = hasFront,
                hasFlashUnit = hasFlash,
                lensFacing = resolvedLensFacing,
                cameraError = if (!hasBack && !hasFront) {
                    "No camera available on this device."
                } else {
                    null
                },
            )
        }
    }

    fun updateFlashAvailability(hasFlash: Boolean) {
        _uiState.update { it.copy(hasFlashUnit = hasFlash) }
    }

    fun updateZoomBounds(minZoom: Float, maxZoom: Float, currentZoom: Float) {
        _uiState.update {
            it.copy(
                minZoomRatio = minZoom,
                maxZoomRatio = maxZoom.coerceAtLeast(minZoom),
                zoomRatio = currentZoom.coerceIn(minZoom, maxZoom.coerceAtLeast(minZoom)),
            )
        }
    }

    fun setZoomRatio(ratio: Float) {
        _uiState.update {
            it.copy(zoomRatio = ratio.coerceIn(it.minZoomRatio, it.maxZoomRatio))
        }
    }

    fun toggleLensFacing() {
        _uiState.update { state ->
            val target = if (state.lensFacing == CameraSelector.LENS_FACING_BACK) {
                if (state.hasFrontCamera) CameraSelector.LENS_FACING_FRONT else state.lensFacing
            } else {
                if (state.hasBackCamera) CameraSelector.LENS_FACING_BACK else state.lensFacing
            }
            state.copy(lensFacing = target, zoomRatio = 1f)
        }
    }

    fun cycleFlash() {
        _uiState.update { it.copy(flashOption = it.flashOption.next()) }
    }

    fun cycleAspectRatio() {
        _uiState.update { it.copy(aspectRatio = it.aspectRatio.next()) }
    }

    fun toggleGrid() {
        _uiState.update { it.copy(showGrid = !it.showGrid) }
    }

    fun toggleFilterTray() {
        _uiState.update { it.copy(isFilterTrayExpanded = !it.isFilterTrayExpanded) }
    }

    fun selectFilter(preset: FilterPreset) {
        _uiState.update { it.copy(selectedFilter = preset) }
    }

    fun setFilterIntensity(intensity: Float) {
        _uiState.update { it.copy(filterIntensity = intensity.coerceIn(0f, 1f)) }
    }

    fun setCameraError(message: String?) {
        _uiState.update { it.copy(cameraError = message) }
    }

    fun dismissSavedBanner() {
        bannerJob?.cancel()
        _uiState.update { it.copy(savedBannerPhoto = null) }
    }

    fun capturePhoto(imageCapture: ImageCapture, executor: Executor) {
        val currentState = _uiState.value
        if (currentState.isCapturing) return

        _uiState.update {
            it.copy(
                isCapturing = true,
                shutterFlashTrigger = it.shutterFlashTrigger + 1L,
                cameraError = null,
            )
        }

        val capturedFilter = currentState.selectedFilter
        val capturedIntensity = currentState.filterIntensity
        val capturedRatio = currentState.aspectRatio
        val isFront = currentState.lensFacing == CameraSelector.LENS_FACING_FRONT

        imageCapture.takePicture(
            executor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rotationDegrees = image.imageInfo.rotationDegrees
                    val bitmap = try {
                        image.toBitmap()
                    } catch (t: Throwable) {
                        null
                    } finally {
                        image.close()
                    }

                    if (bitmap == null) {
                        _uiState.update {
                            it.copy(
                                isCapturing = false,
                                cameraError = "Unable to decode captured image.",
                            )
                        }
                        return
                    }

                    viewModelScope.launch {
                        runCatching {
                            repository.saveCapturedBitmap(
                                rawBitmap = bitmap,
                                rotationDegrees = rotationDegrees,
                                isFrontCamera = isFront,
                                aspectRatio = capturedRatio,
                                filterPreset = capturedFilter,
                                intensity = capturedIntensity,
                            )
                        }.onSuccess { saved ->
                            bitmap.recycle()
                            _uiState.update {
                                it.copy(
                                    isCapturing = false,
                                    savedBannerPhoto = saved,
                                )
                            }
                            scheduleBannerDismiss()
                        }.onFailure { err ->
                            bitmap.recycle()
                            _uiState.update {
                                it.copy(
                                    isCapturing = false,
                                    cameraError = err.localizedMessage ?: "Failed to save photo.",
                                )
                            }
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    _uiState.update {
                        it.copy(
                            isCapturing = false,
                            cameraError = exception.localizedMessage ?: "Photo capture failed.",
                        )
                    }
                }
            },
        )
    }

    private fun scheduleBannerDismiss() {
        bannerJob?.cancel()
        bannerJob = viewModelScope.launch {
            delay(3500L)
            _uiState.update { it.copy(savedBannerPhoto = null) }
        }
    }
}
