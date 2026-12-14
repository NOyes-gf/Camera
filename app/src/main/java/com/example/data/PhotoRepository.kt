package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import com.example.model.AspectRatioOption
import com.example.model.CapturedPhoto
import com.example.model.FilterMatrixMath
import com.example.model.FilterPreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToInt

class PhotoRepository(private val context: Context) {

    private val capturesDir: File by lazy {
        File(context.filesDir, "captures").apply { mkdirs() }
    }

    private val indexFile: File by lazy {
        File(capturesDir, "index.json")
    }

    private val _photos = MutableStateFlow<List<CapturedPhoto>>(emptyList())
    val photos: StateFlow<List<CapturedPhoto>> = _photos.asStateFlow()

    init {
        _photos.value = readIndexSync()
    }

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _photos.value = readIndexSync()
    }

    suspend fun saveCapturedBitmap(
        rawBitmap: Bitmap,
        rotationDegrees: Int,
        isFrontCamera: Boolean,
        aspectRatio: AspectRatioOption,
        filterPreset: FilterPreset,
        intensity: Float,
    ): CapturedPhoto = withContext(Dispatchers.IO) {
        val oriented = orientAndScaleBitmap(
            bitmap = rawBitmap,
            rotationDegrees = rotationDegrees,
            mirrorHorizontally = isFrontCamera,
            maxDimension = 2048,
        )
        val cropped = cropToAspectRatio(oriented, aspectRatio)
        if (oriented !== rawBitmap && oriented !== cropped) {
            oriented.recycle()
        }

        val timestamp = System.currentTimeMillis()
        val id = "LC_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(timestamp))}"

        val sourceFile = File(capturesDir, "${id}_source.jpg")
        FileOutputStream(sourceFile).use { out ->
            cropped.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }

        val filtered = applyFilterToBitmap(
            source = cropped,
            preset = filterPreset,
            intensity = intensity,
            brightness = 0f,
            contrast = 1f,
        )
        if (cropped !== filtered) {
            cropped.recycle()
        }

        val displayFile = File(capturesDir, "$id.jpg")
        FileOutputStream(displayFile).use { out ->
            filtered.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }

        val mediaUri = exportBitmapToMediaStore(filtered, "$id.jpg")
        filtered.recycle()

        val photo = CapturedPhoto(
            id = id,
            displayPath = displayFile.absolutePath,
            sourcePath = sourceFile.absolutePath,
            mediaUriString = mediaUri?.toString(),
            filterId = filterPreset.id,
            timestampMillis = timestamp,
        )

        val updated = listOf(photo) + readIndexSync()
        writeIndexSync(updated)
        _photos.value = updated
        photo
    }

    suspend fun saveEditedBitmap(
        sourceBitmap: Bitmap,
        filterPreset: FilterPreset,
        intensity: Float,
        brightness: Float,
        contrast: Float,
    ): CapturedPhoto = withContext(Dispatchers.IO) {
        val scaledSource = downscaleIfNeeded(sourceBitmap, maxDimension = 2048)
        val timestamp = System.currentTimeMillis()
        val id = "LC_EDIT_${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date(timestamp))}"

        val sourceFile = File(capturesDir, "${id}_source.jpg")
        FileOutputStream(sourceFile).use { out ->
            scaledSource.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }

        val filtered = applyFilterToBitmap(
            source = scaledSource,
            preset = filterPreset,
            intensity = intensity,
            brightness = brightness,
            contrast = contrast,
        )
        if (scaledSource !== sourceBitmap && scaledSource !== filtered) {
            scaledSource.recycle()
        }

        val displayFile = File(capturesDir, "$id.jpg")
        FileOutputStream(displayFile).use { out ->
            filtered.compress(Bitmap.CompressFormat.JPEG, 94, out)
        }

        val mediaUri = exportBitmapToMediaStore(filtered, "$id.jpg")
        filtered.recycle()

        val photo = CapturedPhoto(
            id = id,
            displayPath = displayFile.absolutePath,
            sourcePath = sourceFile.absolutePath,
            mediaUriString = mediaUri?.toString(),
            filterId = filterPreset.id,
            timestampMillis = timestamp,
        )
        val updated = listOf(photo) + readIndexSync()
        writeIndexSync(updated)
        _photos.value = updated
        photo
    }

    suspend fun deletePhoto(photo: CapturedPhoto) = withContext(Dispatchers.IO) {
        File(photo.displayPath).delete()
        File(photo.sourcePath).delete()
        photo.mediaUriString?.let { uriStr ->
            runCatching {
                context.contentResolver.delete(Uri.parse(uriStr), null, null)
            }
        }
        val updated = readIndexSync().filterNot { it.id == photo.id }
        writeIndexSync(updated)
        _photos.value = updated
    }

    suspend fun loadBitmapFromPathOrUri(pathOrUri: String, maxDimension: Int = 2048): Bitmap? =
        withContext(Dispatchers.IO) {
            runCatching {
                val raw = if (pathOrUri.startsWith("content://") || pathOrUri.startsWith("file://")) {
                    val uri = Uri.parse(pathOrUri)
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } else {
                    BitmapFactory.decodeFile(pathOrUri)
                }
                raw?.let { downscaleIfNeeded(it, maxDimension) }
            }.getOrNull()
        }

    suspend fun prepareShareUri(
        bitmap: Bitmap,
        preset: FilterPreset,
        intensity: Float,
        brightness: Float,
        contrast: Float,
    ): Uri? = withContext(Dispatchers.IO) {
        runCatching {
            val sharedDir = File(context.cacheDir, "shared").apply { mkdirs() }
            val outFile = File(sharedDir, "lumacam_share_${System.currentTimeMillis()}.jpg")
            val filtered = applyFilterToBitmap(bitmap, preset, intensity, brightness, contrast)
            FileOutputStream(outFile).use { out ->
                filtered.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
            if (filtered !== bitmap) {
                filtered.recycle()
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outFile,
            )
        }.getOrNull()
    }

    fun getPhotoById(id: String): CapturedPhoto? =
        _photos.value.firstOrNull { it.id == id }

    private fun applyFilterToBitmap(
        source: Bitmap,
        preset: FilterPreset,
        intensity: Float,
        brightness: Float,
        contrast: Float,
    ): Bitmap {
        val colorFilter = FilterMatrixMath.toAndroidColorFilter(
            preset = preset,
            intensity = intensity,
            brightness = brightness,
            contrast = contrast,
        ) ?: return source

        val output = Bitmap.createBitmap(
            source.width,
            source.height,
            Bitmap.Config.ARGB_8888,
        )
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.colorFilter = colorFilter
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return output
    }

    private fun orientAndScaleBitmap(
        bitmap: Bitmap,
        rotationDegrees: Int,
        mirrorHorizontally: Boolean,
        maxDimension: Int,
    ): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        val scale = if (longEdge > maxDimension) maxDimension.toFloat() / longEdge else 1f
        val needsTransform = rotationDegrees != 0 || mirrorHorizontally || scale < 1f
        if (!needsTransform) return bitmap

        val matrix = Matrix().apply {
            if (scale < 1f) {
                postScale(scale, scale)
            }
            if (rotationDegrees != 0) {
                postRotate(rotationDegrees.toFloat())
            }
            if (mirrorHorizontally) {
                postScale(-1f, 1f)
            }
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun downscaleIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longEdge
        val targetWidth = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val targetHeight = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return bitmap.scale(targetWidth, targetHeight)
    }

    private fun cropToAspectRatio(bitmap: Bitmap, aspectRatio: AspectRatioOption): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val targetRatio = if (w >= h) {
            1f / aspectRatio.ratioValue
        } else {
            aspectRatio.ratioValue
        }
        val currentRatio = w.toFloat() / h.toFloat()
        if (kotlin.math.abs(currentRatio - targetRatio) < 0.02f) return bitmap

        val cropWidth: Int
        val cropHeight: Int
        if (currentRatio > targetRatio) {
            cropHeight = h
            cropWidth = min(w, (h * targetRatio).roundToInt())
        } else {
            cropWidth = w
            cropHeight = min(h, (w / targetRatio).roundToInt())
        }
        val startX = ((w - cropWidth) / 2).coerceAtLeast(0)
        val startY = ((h - cropHeight) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(bitmap, startX, startY, cropWidth, cropHeight)
    }

    private fun exportBitmapToMediaStore(bitmap: Bitmap, displayName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return null
        }
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LumaCam")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 94, out)
            }
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.getOrElse {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    private fun readIndexSync(): List<CapturedPhoto> {
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(indexFile.readText())
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val displayPath = obj.optString("displayPath")
                    if (displayPath.isNotEmpty() && File(displayPath).exists()) {
                        add(
                            CapturedPhoto(
                                id = obj.getString("id"),
                                displayPath = displayPath,
                                sourcePath = obj.optString("sourcePath", displayPath),
                                mediaUriString = obj.optString("mediaUriString").takeIf { it.isNotBlank() },
                                filterId = obj.optString("filterId", FilterPreset.ORIGINAL.id),
                                timestampMillis = obj.optLong("timestampMillis", 0L),
                            ),
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeIndexSync(list: List<CapturedPhoto>) {
        val array = JSONArray()
        list.forEach { photo ->
            array.put(
                JSONObject().apply {
                    put("id", photo.id)
                    put("displayPath", photo.displayPath)
                    put("sourcePath", photo.sourcePath)
                    put("mediaUriString", photo.mediaUriString ?: "")
                    put("filterId", photo.filterId)
                    put("timestampMillis", photo.timestampMillis)
                },
            )
        }
        indexFile.writeText(array.toString())
    }
}
