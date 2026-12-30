package com.glia.exampleapp.ui.components

import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ColorPickerTest {

    @Test
    fun `hexDigits keeps only the hex digits, in upper case`() {
        assertEquals("FF00AA", hexDigits("#ff 00-aa"))
        assertEquals("12", hexDigits("1xyz2"))
    }

    @Test
    fun `spectrum goes from white to black and through the hues`() {
        assertEquals(Color.WHITE, spectrumColor(x = 0.7f, y = 0f))
        assertEquals(Color.BLACK, spectrumColor(x = 0.7f, y = 1f))
        assertEquals(Color.RED, spectrumColor(x = 0f, y = 0.5f))
        assertEquals(Color.RED, spectrumColor(x = 1f, y = 0.5f))
        assertEquals(Color.BLUE, spectrumColor(x = 2 / 3f, y = 0.5f))
    }

    @Test
    fun `spectrumPosition finds the color again`() {
        val position = spectrumPosition(Color.BLUE)

        assertEquals(Color.BLUE, spectrumColor(position.x, position.y))
    }
}
