package com.example.model

import android.graphics.ColorMatrixColorFilter
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorMatrix
import com.example.R

enum class FilterPreset(
    val id: String,
    @param:StringRes val labelRes: Int,
    val swatchColor: Color,
    val matrixValues: FloatArray,
) {
    ORIGINAL(
        id = "original",
        labelRes = R.string.filter_original,
        swatchColor = Color(0xFF9AA3B2),
        matrixValues = floatArrayOf(
            1f, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, 1f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    VIVID(
        id = "vivid",
        labelRes = R.string.filter_vivid,
        swatchColor = Color(0xFFFF6B4A),
        matrixValues = floatArrayOf(
            1.28f, -0.10f, -0.05f, 0f, -8f,
            -0.06f, 1.24f, -0.06f, 0f, -8f,
            -0.05f, -0.10f, 1.28f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    WARM(
        id = "warm",
        labelRes = R.string.filter_warm,
        swatchColor = Color(0xFFFFAD42),
        matrixValues = floatArrayOf(
            1.14f, 0.05f, -0.02f, 0f, 14f,
            0.02f, 1.04f, -0.02f, 0f, 6f,
            -0.04f, -0.02f, 0.86f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    COOL(
        id = "cool",
        labelRes = R.string.filter_cool,
        swatchColor = Color(0xFF5CE1E6),
        matrixValues = floatArrayOf(
            0.88f, 0.0f, 0.06f, 0f, -8f,
            0.02f, 1.02f, 0.08f, 0f, 2f,
            0.06f, 0.08f, 1.18f, 0f, 14f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    NOIR(
        id = "noir",
        labelRes = R.string.filter_noir,
        swatchColor = Color(0xFF4C525E),
        matrixValues = floatArrayOf(
            0.39f, 0.76f, 0.19f, 0f, -26f,
            0.39f, 0.76f, 0.19f, 0f, -26f,
            0.39f, 0.76f, 0.19f, 0f, -26f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    VINTAGE(
        id = "vintage",
        labelRes = R.string.filter_vintage,
        swatchColor = Color(0xFFD9986A),
        matrixValues = floatArrayOf(
            1.08f, 0.12f, 0.02f, 0f, 10f,
            0.05f, 0.98f, 0.04f, 0f, 8f,
            -0.02f, 0.06f, 0.78f, 0f, 14f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    FADE(
        id = "fade",
        labelRes = R.string.filter_fade,
        swatchColor = Color(0xFFB4A9C4),
        matrixValues = floatArrayOf(
            0.86f, 0.06f, 0.04f, 0f, 20f,
            0.04f, 0.86f, 0.06f, 0f, 20f,
            0.06f, 0.04f, 0.88f, 0f, 24f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    SEPIA(
        id = "sepia",
        labelRes = R.string.filter_sepia,
        swatchColor = Color(0xFFB37E4C),
        matrixValues = floatArrayOf(
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
    EMERALD(
        id = "emerald",
        labelRes = R.string.filter_emerald,
        swatchColor = Color(0xFF47C799),
        matrixValues = floatArrayOf(
            0.84f, 0.08f, -0.04f, 0f, -6f,
            0.04f, 1.12f, 0.04f, 0f, 4f,
            -0.02f, 0.10f, 0.98f, 0f, 8f,
            0f, 0f, 0f, 1f, 0f,
        ),
    );

    companion object {
        fun fromId(id: String?): FilterPreset =
            entries.firstOrNull { it.id == id } ?: ORIGINAL
    }
}

object FilterMatrixMath {
    private val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    fun buildMatrixValues(
        preset: FilterPreset,
        intensity: Float = 1f,
        brightness: Float = 0f,
        contrast: Float = 1f,
    ): FloatArray {
        val t = intensity.coerceIn(0f, 1f)
        val blended = FloatArray(20) { index ->
            identity[index] + (preset.matrixValues[index] - identity[index]) * t
        }

        if (brightness != 0f || contrast != 1f) {
            val c = contrast.coerceIn(0.6f, 1.5f)
            val translate = (-0.5f * c + 0.5f) * 255f + (brightness.coerceIn(-0.4f, 0.4f) * 255f)
            val adjust = floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            )
            // Post-concat: result = adjust * blended (applied after blended)
            return concatMatrices(adjust, blended)
        }
        return blended
    }

    private fun concatMatrices(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(20)
        for (row in 0 until 4) {
            val r = row * 5
            for (col in 0 until 4) {
                out[r + col] =
                    a[r] * b[col] +
                    a[r + 1] * b[5 + col] +
                    a[r + 2] * b[10 + col] +
                    a[r + 3] * b[15 + col]
            }
            out[r + 4] =
                a[r] * b[4] +
                a[r + 1] * b[9] +
                a[r + 2] * b[14] +
                a[r + 3] * b[19] +
                a[r + 4]
        }
        return out
    }

    fun toComposeColorMatrix(
        preset: FilterPreset,
        intensity: Float = 1f,
        brightness: Float = 0f,
        contrast: Float = 1f,
    ): ColorMatrix = ColorMatrix(buildMatrixValues(preset, intensity, brightness, contrast))

    fun toAndroidColorFilter(
        preset: FilterPreset,
        intensity: Float = 1f,
        brightness: Float = 0f,
        contrast: Float = 1f,
    ): ColorMatrixColorFilter? {
        if (preset == FilterPreset.ORIGINAL && brightness == 0f && contrast == 1f) return null
        if (intensity <= 0.01f && brightness == 0f && contrast == 1f) return null
        return ColorMatrixColorFilter(buildMatrixValues(preset, intensity, brightness, contrast))
    }
}
