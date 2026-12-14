package com.example.ui.camera

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.RenderEffect
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridOff
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.model.FilterMatrixMath
import com.example.model.FilterPreset
import com.example.model.FlashOption
import com.example.ui.components.FilterIntensitySlider
import com.example.ui.components.FilterPresetStrip
import kotlinx.coroutines.delay
import java.io.File
import java.util.concurrent.Executors
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit,
    onEditCapturedPhoto: (String) -> Unit,
    onEditExternalUri: (String) -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        permissionRequestedOnce = true
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        uri?.let { onEditExternalUri(it.toString()) }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        hasCameraPermission =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionRequestedOnce = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission) {
        val activity = context as? android.app.Activity
        val permanentlyDenied = permissionRequestedOnce && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.CAMERA,
            )

        CameraPermissionScreen(
            permanentlyDenied = permanentlyDenied,
            onRequestPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onOpenSettings = {
                val intent = Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null),
                )
                context.startActivity(intent)
            },
            onPickExistingPhoto = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onOpenGallery = onOpenGallery,
            hasExistingPhotos = uiState.latestPhoto != null,
        )
        return
    }

    CameraCaptureWorkspace(
        viewModel = viewModel,
        uiState = uiState,
        onOpenGallery = onOpenGallery,
        onEditCapturedPhoto = onEditCapturedPhoto,
        onPickExistingPhoto = {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
    )
}

@Composable
private fun CameraCaptureWorkspace(
    viewModel: CameraViewModel,
    uiState: CameraUiState,
    onOpenGallery: () -> Unit,
    onEditCapturedPhoto: (String) -> Unit,
    onPickExistingPhoto: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val captureExecutor = remember { Executors.newSingleThreadExecutor() }
    DisposableEffect(Unit) {
        onDispose { captureExecutor.shutdown() }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var focusTapOffset by remember { mutableStateOf<Offset?>(null) }

    val shutterFlashAlpha = remember { Animatable(0f) }
    LaunchedEffect(uiState.shutterFlashTrigger) {
        if (uiState.shutterFlashTrigger > 0L) {
            shutterFlashAlpha.snapTo(0.75f)
            shutterFlashAlpha.animateTo(0f, animationSpec = tween(180))
        }
    }

    LaunchedEffect(focusTapOffset) {
        if (focusTapOffset != null) {
            delay(1100L)
            focusTapOffset = null
        }
    }

    // Bind CameraX whenever lensFacing changes
    LaunchedEffect(uiState.lensFacing, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        cameraProviderFuture.addListener(
            {
                try {
                    val cameraProvider = cameraProviderFuture.get()
                    val hasBack = cameraProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                    val hasFront = cameraProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)

                    if (!hasBack && !hasFront) {
                        viewModel.updateCameraCapabilities(
                            hasBack = false,
                            hasFront = false,
                            hasFlash = false,
                            resolvedLensFacing = uiState.lensFacing,
                        )
                        return@addListener
                    }

                    val resolvedLens = when {
                        uiState.lensFacing == CameraSelector.LENS_FACING_BACK && hasBack ->
                            CameraSelector.LENS_FACING_BACK
                        uiState.lensFacing == CameraSelector.LENS_FACING_FRONT && hasFront ->
                            CameraSelector.LENS_FACING_FRONT
                        hasBack -> CameraSelector.LENS_FACING_BACK
                        else -> CameraSelector.LENS_FACING_FRONT
                    }

                    val cameraSelector = CameraSelector.Builder()
                        .requireLensFacing(resolvedLens)
                        .build()

                    val previewUseCase = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }

                    val captureUseCase = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(uiState.flashOption.toCameraXFlashMode())
                        .build()

                    cameraProvider.unbindAll()
                    val camera = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        cameraSelector,
                        previewUseCase,
                        captureUseCase,
                    )

                    boundCamera = camera
                    imageCapture = captureUseCase

                    val zoomState = camera.cameraInfo.zoomState.value
                    viewModel.updateCameraCapabilities(
                        hasBack = hasBack,
                        hasFront = hasFront,
                        hasFlash = camera.cameraInfo.hasFlashUnit(),
                        resolvedLensFacing = resolvedLens,
                    )
                    if (zoomState != null) {
                        viewModel.updateZoomBounds(
                            minZoom = zoomState.minZoomRatio,
                            maxZoom = zoomState.maxZoomRatio,
                            currentZoom = zoomState.zoomRatio,
                        )
                    }
                } catch (t: Throwable) {
                    viewModel.setCameraError(t.localizedMessage ?: "Failed to start camera.")
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    // Keep flash mode synchronized without rebinding camera
    LaunchedEffect(uiState.flashOption, imageCapture) {
        imageCapture?.flashMode = uiState.flashOption.toCameraXFlashMode()
    }

    // Keep zoom ratio synchronized
    LaunchedEffect(uiState.zoomRatio, boundCamera) {
        boundCamera?.cameraControl?.setZoomRatio(uiState.zoomRatio)
    }

    val animatedRatio by animateFloatAsState(
        targetValue = uiState.aspectRatio.ratioValue,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "aspect_ratio",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Top HUD Bar
        CameraTopHud(
            flashOption = uiState.flashOption,
            hasFlashUnit = uiState.hasFlashUnit,
            aspectRatioLabel = uiState.aspectRatio.label,
            showGrid = uiState.showGrid,
            onCycleFlash = viewModel::cycleFlash,
            onCycleAspectRatio = viewModel::cycleAspectRatio,
            onToggleGrid = viewModel::toggleGrid,
            onPickExistingPhoto = onPickExistingPhoto,
        )

        // Viewfinder Stage
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            val containerRatio = if (maxHeight.value > 0f) maxWidth.value / maxHeight.value else 0.75f
            val frameModifier = if (containerRatio > animatedRatio) {
                Modifier
                    .fillMaxHeight()
                    .aspectRatio(animatedRatio)
            } else {
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(animatedRatio)
            }

            Box(
                modifier = frameModifier
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color.Black)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(22.dp),
                    )
                    .pointerInput(boundCamera) {
                        detectTapGestures { offset ->
                            val camera = boundCamera ?: return@detectTapGestures
                            focusTapOffset = offset
                            val factory = previewView.meteringPointFactory
                            val point = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(point).build()
                            camera.cameraControl.startFocusAndMetering(action)
                        }
                    }
                    .pointerInput(boundCamera, uiState.minZoomRatio, uiState.maxZoomRatio) {
                        detectTransformGestures { _, _, zoomChange, _ ->
                            if (zoomChange != 1f) {
                                viewModel.setZoomRatio(uiState.zoomRatio * zoomChange)
                            }
                        }
                    },
            ) {
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier.fillMaxSize(),
                    update = { view ->
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            val cf = FilterMatrixMath.toAndroidColorFilter(
                                preset = uiState.selectedFilter,
                                intensity = uiState.filterIntensity,
                            )
                            view.setRenderEffect(
                                cf?.let { RenderEffect.createColorFilterEffect(it) },
                            )
                        }
                    },
                )

                // Fallback tint overlay on API < 31 so live filter mood is still visible
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S &&
                    uiState.selectedFilter != FilterPreset.ORIGINAL
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                uiState.selectedFilter.swatchColor.copy(
                                    alpha = 0.14f * uiState.filterIntensity,
                                ),
                            ),
                    )
                }

                // Rule of thirds composition grid
                if (uiState.showGrid) {
                    CompositionGridOverlay(modifier = Modifier.fillMaxSize())
                }

                // Focus reticle indicator
                focusTapOffset?.let { tap ->
                    FocusReticle(
                        offset = tap,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }

                // Shutter flash pulse
                if (shutterFlashAlpha.value > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = shutterFlashAlpha.value)),
                    )
                }

                // Active filter pill badge in top-left of viewfinder
                if (uiState.selectedFilter != FilterPreset.ORIGINAL) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.56f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(uiState.selectedFilter.swatchColor),
                            )
                            Text(
                                text = stringResource(uiState.selectedFilter.labelRes),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                            )
                        }
                    }
                }

                // Zoom indicator pill
                if (uiState.maxZoomRatio > 1.25f) {
                    ZoomPillControls(
                        currentZoom = uiState.zoomRatio,
                        maxZoom = uiState.maxZoomRatio,
                        onSelectZoom = viewModel::setZoomRatio,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 12.dp),
                    )
                }

                // Saved photo quick-edit floating toast
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.savedBannerPhoto != null,
                    enter = fadeIn() + slideInVertically { -it / 2 },
                    exit = fadeOut() + slideOutVertically { -it / 2 },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp),
                ) {
                    uiState.savedBannerPhoto?.let { saved ->
                        SavedPhotoPill(
                            filterPreset = FilterPreset.fromId(saved.filterId),
                            onEdit = {
                                viewModel.dismissSavedBanner()
                                onEditCapturedPhoto(saved.id)
                            },
                            onDismiss = viewModel::dismissSavedBanner,
                        )
                    }
                }

                // Camera error banner if camera unavailable
                uiState.cameraError?.let { errorMsg ->
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(20.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = errorMsg,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onError,
                                textAlign = TextAlign.Center,
                            )
                            Button(
                                onClick = onPickExistingPhoto,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.background,
                                    contentColor = MaterialTheme.colorScheme.onBackground,
                                ),
                            ) {
                                Text(stringResource(R.string.action_import_without_camera))
                            }
                        }
                    }
                }
            }
        }

        // Bottom Filter & Shutter Control Deck
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 600.dp)
                .padding(bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            AnimatedVisibility(
                visible = uiState.isFilterTrayExpanded,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(150)),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    FilterPresetStrip(
                        selectedFilter = uiState.selectedFilter,
                        onSelectFilter = viewModel::selectFilter,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (uiState.selectedFilter != FilterPreset.ORIGINAL) {
                        FilterIntensitySlider(
                            intensity = uiState.filterIntensity,
                            onIntensityChange = viewModel::setFilterIntensity,
                        )
                    } else {
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }

            ShutterControlDeck(
                latestPhoto = uiState.latestPhoto,
                isCapturing = uiState.isCapturing,
                canFlipCamera = uiState.hasBackCamera && uiState.hasFrontCamera,
                isFilterTrayExpanded = uiState.isFilterTrayExpanded,
                hasActiveFilter = uiState.selectedFilter != FilterPreset.ORIGINAL,
                onOpenGallery = onOpenGallery,
                onCapture = {
                    val capture = imageCapture ?: return@ShutterControlDeck
                    viewModel.capturePhoto(capture, captureExecutor)
                },
                onFlipCamera = viewModel::toggleLensFacing,
                onToggleFilterTray = viewModel::toggleFilterTray,
            )
        }
    }
}

@Composable
private fun CameraTopHud(
    flashOption: FlashOption,
    hasFlashUnit: Boolean,
    aspectRatioLabel: String,
    showGrid: Boolean,
    onCycleFlash: () -> Unit,
    onCycleAspectRatio: () -> Unit,
    onToggleGrid: () -> Unit,
    onPickExistingPhoto: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
        shape = RoundedCornerShape(50),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .widthIn(max = 520.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onCycleFlash,
                enabled = hasFlashUnit,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("flash_button"),
            ) {
                Icon(
                    imageVector = when (flashOption) {
                        FlashOption.OFF -> Icons.Rounded.FlashOff
                        FlashOption.ON -> Icons.Rounded.FlashOn
                        FlashOption.AUTO -> Icons.Rounded.FlashAuto
                    },
                    contentDescription = stringResource(R.string.cd_flash_mode),
                    tint = if (!hasFlashUnit) {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                    } else if (flashOption != FlashOption.OFF) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                )
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onCycleAspectRatio)
                    .minimumInteractiveComponentSize()
                    .testTag("aspect_ratio_button"),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = aspectRatioLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            IconButton(
                onClick = onToggleGrid,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("grid_button"),
            ) {
                Icon(
                    imageVector = if (showGrid) Icons.Outlined.GridOn else Icons.Outlined.GridOff,
                    contentDescription = stringResource(R.string.cd_grid_toggle),
                    tint = if (showGrid) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }

            IconButton(
                onClick = onPickExistingPhoto,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("pick_photo_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.action_pick_photo),
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun ShutterControlDeck(
    latestPhoto: com.example.model.CapturedPhoto?,
    isCapturing: Boolean,
    canFlipCamera: Boolean,
    isFilterTrayExpanded: Boolean,
    hasActiveFilter: Boolean,
    onOpenGallery: () -> Unit,
    onCapture: () -> Unit,
    onFlipCamera: () -> Unit,
    onToggleFilterTray: () -> Unit,
) {
    var flipRotation by remember { mutableFloatStateOf(0f) }
    val animatedRotation by animateFloatAsState(
        targetValue = flipRotation,
        animationSpec = tween(320, easing = FastOutSlowInEasing),
        label = "camera_flip_rotation",
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Gallery Thumbnail Button
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(
                    width = 1.5.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = RoundedCornerShape(14.dp),
                )
                .clickable(onClick = onOpenGallery)
                .testTag("gallery_button"),
            contentAlignment = Alignment.Center,
        ) {
            if (latestPhoto != null) {
                AsyncImage(
                    model = File(latestPhoto.displayPath),
                    contentDescription = stringResource(R.string.cd_open_gallery),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_open_gallery),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        // Filter Tray Toggle
        IconButton(
            onClick = onToggleFilterTray,
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (isFilterTrayExpanded || hasActiveFilter) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                )
                .testTag("toggle_filters_button"),
        ) {
            Icon(
                imageVector = if (hasActiveFilter) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome,
                contentDescription = stringResource(R.string.cd_toggle_filters),
                tint = if (isFilterTrayExpanded || hasActiveFilter) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }

        // Tactile Shutter Button
        ShutterButton(
            isCapturing = isCapturing,
            onClick = onCapture,
        )

        // Spacer balance or Flip Camera
        Spacer(modifier = Modifier.width(8.dp))

        IconButton(
            onClick = {
                flipRotation += 180f
                onFlipCamera()
            },
            enabled = canFlipCamera,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .testTag("switch_camera_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.FlipCameraAndroid,
                contentDescription = stringResource(R.string.cd_switch_camera),
                tint = if (canFlipCamera) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                },
                modifier = Modifier
                    .size(26.dp)
                    .rotate(animatedRotation),
            )
        }
    }
}

@Composable
private fun ShutterButton(
    isCapturing: Boolean,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed || isCapturing) 0.88f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "shutter_scale",
    )

    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .border(3.dp, Color.White.copy(alpha = 0.92f), CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = !isCapturing,
                onClick = onClick,
            )
            .padding(6.dp)
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(scale)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary,
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (isCapturing) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@Composable
private fun CompositionGridOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val lineColor = Color.White.copy(alpha = 0.24f)
        val strokeWidth = 1.dp.toPx()

        val thirdW = size.width / 3f
        val thirdH = size.height / 3f

        for (i in 1..2) {
            drawLine(
                color = lineColor,
                start = Offset(thirdW * i, 0f),
                end = Offset(thirdW * i, size.height),
                strokeWidth = strokeWidth,
            )
            drawLine(
                color = lineColor,
                start = Offset(0f, thirdH * i),
                end = Offset(size.width, thirdH * i),
                strokeWidth = strokeWidth,
            )
        }
    }
}

@Composable
private fun FocusReticle(
    offset: Offset,
    modifier: Modifier = Modifier,
) {
    val sizePx = 64.dp
    Box(
        modifier = modifier
            .offset {
                IntOffset(
                    x = (offset.x - sizePx.toPx() / 2f).roundToInt(),
                    y = (offset.y - sizePx.toPx() / 2f).roundToInt(),
                )
            }
            .size(sizePx)
            .border(
                width = 1.75.dp,
                color = MaterialTheme.colorScheme.primary,
                shape = CircleShape,
            ),
    )
}

@Composable
private fun ZoomPillControls(
    currentZoom: Float,
    maxZoom: Float,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets = remember(maxZoom) {
        buildList {
            add(1f)
            if (maxZoom >= 2f) add(2f)
            if (maxZoom >= 4f) add(4f)
        }
    }
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            presets.forEach { target ->
                val isClosest = kotlin.math.abs(currentZoom - target) < 0.35f
                Surface(
                    color = if (isClosest) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onSelectZoom(target) },
                ) {
                    Text(
                        text = if (isClosest) {
                            String.format(java.util.Locale.US, "%.1fx", currentZoom)
                        } else {
                            "${target.toInt()}x"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isClosest) MaterialTheme.colorScheme.onPrimary else Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedPhotoPill(
    filterPreset: FilterPreset,
    onEdit: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        shape = RoundedCornerShape(50),
        tonalElevation = 6.dp,
        modifier = Modifier.semantics(mergeDescendants = true) {},
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = stringResource(
                    R.string.photo_saved_toast,
                    stringResource(filterPreset.labelRes),
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onEdit)
                    .testTag("edit_saved_photo_button"),
            ) {
                Text(
                    text = stringResource(R.string.action_edit_last),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                )
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(28.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun CameraPermissionScreen(
    permanentlyDenied: Boolean,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onPickExistingPhoto: () -> Unit,
    onOpenGallery: () -> Unit,
    hasExistingPhotos: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.surface,
                    ),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(40.dp),
                )
            }

            Text(
                text = stringResource(R.string.permission_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )

            Text(
                text = stringResource(
                    if (permanentlyDenied) R.string.permission_denied_permanently else R.string.permission_rationale,
                ),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Button(
                onClick = if (permanentlyDenied) onOpenSettings else onRequestPermission,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("grant_camera_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Text(
                    text = stringResource(
                        if (permanentlyDenied) R.string.action_open_settings else R.string.action_grant_camera,
                    ),
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            OutlinedButton(
                onClick = onPickExistingPhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("import_photo_button"),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.action_import_without_camera),
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (hasExistingPhotos) {
                OutlinedButton(
                    onClick = onOpenGallery,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Text(
                        text = stringResource(R.string.gallery_title),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

private fun FlashOption.toCameraXFlashMode(): Int = when (this) {
    FlashOption.OFF -> ImageCapture.FLASH_MODE_OFF
    FlashOption.ON -> ImageCapture.FLASH_MODE_ON
    FlashOption.AUTO -> ImageCapture.FLASH_MODE_AUTO
}
