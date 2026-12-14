package com.example.ui.editor

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.scale
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.CapturedPhoto
import com.example.model.FilterMatrixMath
import com.example.model.FilterPreset
import com.example.ui.components.FilterIntensitySlider
import com.example.ui.components.FilterPresetStrip
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    viewModel: EditorViewModel,
    photoId: String?,
    externalUri: String?,
    onBack: () -> Unit,
    onDeletePhoto: (CapturedPhoto) -> Unit,
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedStudioTab by remember { mutableIntStateOf(0) } // 0 = Filters, 1 = Adjust
    var showDeleteDialog by remember { mutableStateOf(false) }

    LaunchedEffect(photoId, externalUri) {
        when {
            photoId != null -> viewModel.loadCapturedPhoto(photoId)
            externalUri != null -> viewModel.loadExternalUri(externalUri)
        }
    }

    LaunchedEffect(uiState.savedSuccessMessage) {
        uiState.savedSuccessMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSavedMessage()
        }
    }

    LaunchedEffect(uiState.shareUri) {
        uiState.shareUri?.let { uri ->
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/jpeg"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, context.getString(R.string.cd_share_photo)))
            viewModel.consumeShareUri()
        }
    }

    val thumbnailBitmap: Bitmap? = remember(uiState.sourceBitmap) {
        uiState.sourceBitmap?.let { bmp ->
            val maxThumb = 140
            val longEdge = maxOf(bmp.width, bmp.height)
            if (longEdge <= maxThumb) bmp else {
                val ratio = maxThumb.toFloat() / longEdge
                bmp.scale(
                    (bmp.width * ratio).roundToInt().coerceAtLeast(1),
                    (bmp.height * ratio).roundToInt().coerceAtLeast(1),
                )
            }
        }
    }

    if (showDeleteDialog && uiState.capturedPhoto != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.delete_confirm_title)) },
            text = { Text(stringResource(R.string.delete_confirm_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val toDelete = uiState.capturedPhoto!!
                        showDeleteDialog = false
                        onDeletePhoto(toDelete)
                        onBack()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.action_delete),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(R.string.editor_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    val hasChanges = uiState.selectedFilter != FilterPreset.ORIGINAL ||
                        uiState.brightness != 0f ||
                        uiState.contrast != 1f
                    if (hasChanges) {
                        IconButton(
                            onClick = viewModel::resetAdjustments,
                            modifier = Modifier.testTag("editor_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = null,
                            )
                        }
                    }
                    if (uiState.capturedPhoto != null) {
                        IconButton(
                            onClick = { showDeleteDialog = true },
                            modifier = Modifier.testTag("editor_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_photo),
                            )
                        }
                    }
                    IconButton(
                        onClick = viewModel::prepareShare,
                        enabled = uiState.sourceBitmap != null,
                        modifier = Modifier.testTag("editor_share_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.cd_share_photo),
                        )
                    }
                    Button(
                        onClick = viewModel::saveFilteredCopy,
                        enabled = uiState.sourceBitmap != null && !uiState.isSaving,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("editor_save_button"),
                    ) {
                        if (uiState.isSaving) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.action_save_copy),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Photo Preview Canvas
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    uiState.isLoading -> {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }

                    uiState.errorMessage != null -> {
                        Text(
                            text = uiState.errorMessage ?: stringResource(R.string.editor_error_load),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }

                    uiState.sourceBitmap != null -> {
                        val activeBitmap = uiState.sourceBitmap!!
                        val imageBitmap = remember(activeBitmap) { activeBitmap.asImageBitmap() }
                        val colorFilter = remember(
                            uiState.selectedFilter,
                            uiState.intensity,
                            uiState.brightness,
                            uiState.contrast,
                            uiState.isComparingOriginal,
                        ) {
                            if (uiState.isComparingOriginal) {
                                null
                            } else {
                                ColorFilter.colorMatrix(
                                    FilterMatrixMath.toComposeColorMatrix(
                                        preset = uiState.selectedFilter,
                                        intensity = uiState.intensity,
                                        brightness = uiState.brightness,
                                        contrast = uiState.contrast,
                                    ),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black)
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(20.dp),
                                )
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            viewModel.setComparingOriginal(true)
                                            tryAwaitRelease()
                                            viewModel.setComparingOriginal(false)
                                        },
                                    )
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                bitmap = imageBitmap,
                                contentDescription = stringResource(uiState.selectedFilter.labelRes),
                                contentScale = ContentScale.Fit,
                                colorFilter = colorFilter,
                                modifier = Modifier.fillMaxSize(),
                            )

                            Surface(
                                color = Color.Black.copy(alpha = 0.58f),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Compare,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = if (uiState.isComparingOriginal) {
                                            stringResource(R.string.comparing_original_badge)
                                        } else {
                                            stringResource(R.string.action_compare_original)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Studio Controls
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                tonalElevation = 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    // Tab Switcher
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(50))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StudioTabPill(
                            selected = selectedStudioTab == 0,
                            label = "Filters",
                            icon = Icons.Rounded.AutoAwesome,
                            onClick = { selectedStudioTab = 0 },
                            modifier = Modifier.testTag("studio_tab_filters"),
                        )
                        StudioTabPill(
                            selected = selectedStudioTab == 1,
                            label = "Adjust",
                            icon = Icons.Rounded.Tune,
                            onClick = { selectedStudioTab = 1 },
                            modifier = Modifier.testTag("studio_tab_adjust"),
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (selectedStudioTab == 0) {
                        FilterPresetStrip(
                            selectedFilter = uiState.selectedFilter,
                            onSelectFilter = viewModel::selectFilter,
                            previewBitmap = thumbnailBitmap,
                        )
                        if (uiState.selectedFilter != FilterPreset.ORIGINAL) {
                            FilterIntensitySlider(
                                intensity = uiState.intensity,
                                onIntensityChange = viewModel::setIntensity,
                            )
                        } else {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            AdjustmentSliderRow(
                                label = stringResource(R.string.adjustment_brightness),
                                value = uiState.brightness,
                                valueRange = -0.35f..0.35f,
                                displayValue = "${(uiState.brightness * 100).roundToInt()}",
                                onValueChange = viewModel::setBrightness,
                            )
                            AdjustmentSliderRow(
                                label = stringResource(R.string.adjustment_contrast),
                                value = uiState.contrast,
                                valueRange = 0.65f..1.45f,
                                displayValue = "${((uiState.contrast - 1f) * 100).roundToInt()}",
                                onValueChange = viewModel::setContrast,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioTabPill(
    selected: Boolean,
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        shape = RoundedCornerShape(50),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@Composable
private fun AdjustmentSliderRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    displayValue: String,
    onValueChange: (Float) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(72.dp),
        )
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
        Text(
            text = displayValue,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(34.dp),
        )
    }
}
