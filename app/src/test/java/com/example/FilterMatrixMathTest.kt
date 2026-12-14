package com.example

import com.example.model.AspectRatioOption
import com.example.model.FilterMatrixMath
import com.example.model.FilterPreset
import com.example.model.FlashOption
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterMatrixMathTest {

    @Test
    fun `original preset produces identity matrix`() {
        val values = FilterMatrixMath.buildMatrixValues(
            preset = FilterPreset.ORIGINAL,
            intensity = 1f,
            brightness = 0f,
            contrast = 1f,
        )
        assertEquals(20, values.size)
        assertEquals(1f, values[0], 0.001f)
        assertEquals(0f, values[1], 0.001f)
        assertEquals(1f, values[6], 0.001f)
        assertEquals(1f, values[12], 0.001f)
        assertEquals(1f, values[18], 0.001f)
    }

    @Test
    fun `zero intensity blends back to identity`() {
        val values = FilterMatrixMath.buildMatrixValues(
            preset = FilterPreset.NOIR,
            intensity = 0f,
            brightness = 0f,
            contrast = 1f,
        )
        assertEquals(1f, values[0], 0.001f)
        assertEquals(0f, values[1], 0.001f)
        assertEquals(1f, values[6], 0.001f)
        assertEquals(1f, values[12], 0.001f)
    }

    @Test
    fun `half intensity interpolates midway between identity and preset`() {
        val fullNoir = FilterPreset.NOIR.matrixValues
        val half = FilterMatrixMath.buildMatrixValues(
            preset = FilterPreset.NOIR,
            intensity = 0.5f,
        )
        val expectedR0 = 1f + (fullNoir[0] - 1f) * 0.5f
        assertEquals(expectedR0, half[0], 0.001f)
    }

    @Test
    fun `brightness and contrast transform matrix diagonal and offsets`() {
        val adjusted = FilterMatrixMath.buildMatrixValues(
            preset = FilterPreset.ORIGINAL,
            intensity = 1f,
            brightness = 0.1f,
            contrast = 1.2f,
        )
        assertEquals(1.2f, adjusted[0], 0.001f)
        assertEquals(1.2f, adjusted[6], 0.001f)
        assertEquals(1.2f, adjusted[12], 0.001f)
        val expectedOffset = (-0.5f * 1.2f + 0.5f) * 255f + (0.1f * 255f)
        assertEquals(expectedOffset, adjusted[4], 0.01f)
    }

    @Test
    fun `flash and aspect ratio cycle through all options`() {
        assertEquals(FlashOption.ON, FlashOption.OFF.next())
        assertEquals(FlashOption.AUTO, FlashOption.ON.next())
        assertEquals(FlashOption.OFF, FlashOption.AUTO.next())

        assertEquals(AspectRatioOption.RATIO_16_9, AspectRatioOption.RATIO_4_3.next())
        assertEquals(AspectRatioOption.RATIO_1_1, AspectRatioOption.RATIO_16_9.next())
        assertEquals(AspectRatioOption.RATIO_4_3, AspectRatioOption.RATIO_1_1.next())
    }
}
