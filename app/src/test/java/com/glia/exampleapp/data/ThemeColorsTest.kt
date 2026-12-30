package com.glia.exampleapp.data

import android.graphics.Color
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThemeColorsTest {

    @Test
    fun `toJson returns the base when no color is selected`() {
        assertNull(ThemeColors().toJson())
        assertEquals("{}", ThemeColors().toJson("{}"))
        assertNull(ThemeColors().with(ThemeColor.PRIMARY, Color.RED).with(ThemeColor.PRIMARY, null).toJson())
    }

    @Test
    fun `toJson contains only the selected colors, with their opacity`() {
        val json = JSONObject(ThemeColors().with(ThemeColor.BASE_DARK, 0x80FECD00.toInt()).toJson().orEmpty())

        assertEquals("""{"globalColors":{"baseDark":"#80FECD00"}}""", json.toString())
    }

    @Test
    fun `toJson keeps the colors of the base`() {
        val colors = ThemeColors()
            .with(ThemeColor.PRIMARY, Color.RED)
            .with(ThemeColor.SECONDARY, Color.WHITE)

        val json = JSONObject(colors.toJson("""{"globalColors":{"primary":"#000000"},"other":1}""").orEmpty())

        assertEquals("#000000", json.getJSONObject("globalColors").getString("primary"))
        assertEquals("#FFFFFFFF", json.getJSONObject("globalColors").getString("secondary"))
        assertEquals(1, json.getInt("other"))
    }
}
