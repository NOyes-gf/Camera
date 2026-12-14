package com.example.model

import androidx.annotation.StringRes
import com.example.R

enum class FlashOption(@param:StringRes val labelRes: Int) {
    OFF(R.string.flash_off),
    ON(R.string.flash_on),
    AUTO(R.string.flash_auto);

    fun next(): FlashOption = when (this) {
        OFF -> ON
        ON -> AUTO
        AUTO -> OFF
    }
}

enum class AspectRatioOption(val label: String, val ratioValue: Float) {
    RATIO_4_3("4:3", 3f / 4f),
    RATIO_16_9("16:9", 9f / 16f),
    RATIO_1_1("1:1", 1f);

    fun next(): AspectRatioOption = when (this) {
        RATIO_4_3 -> RATIO_16_9
        RATIO_16_9 -> RATIO_1_1
        RATIO_1_1 -> RATIO_4_3
    }
}

data class CapturedPhoto(
    val id: String,
    val displayPath: String,
    val sourcePath: String,
    val mediaUriString: String?,
    val filterId: String,
    val timestampMillis: Long,
)
