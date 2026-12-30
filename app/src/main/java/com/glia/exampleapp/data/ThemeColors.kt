package com.glia.exampleapp.data

import androidx.annotation.ColorInt
import androidx.annotation.ColorRes
import androidx.annotation.RawRes
import com.glia.exampleapp.R
import org.json.JSONObject
import com.glia.widgets.R as SdkR

/**
 * @property jsonKey the key in the `globalColors` object of the SDK's JSON config.
 * @property defaultColor what the SDK uses when no color is selected. Null when it has no default.
 */
enum class ThemeColor(val title: String, val jsonKey: String, val prefKey: String, @param:ColorRes val defaultColor: Int?) {
    PRIMARY("Primary", "primary", "brand_primary_color", SdkR.color.glia_primary_color),
    SECONDARY("Secondary", "secondary", "brand_secondary_color", null),
    BASE_NORMAL("Base Normal", "baseNormal", "base_normal_color", SdkR.color.glia_normal_color),
    BASE_LIGHT("Base Light", "baseLight", "base_light_color", SdkR.color.glia_light_color),
    BASE_DARK("Base Dark", "baseDark", "base_dark_color", SdkR.color.glia_dark_color),
    BASE_SHADE("Base Shade", "baseShade", "base_shade_color", SdkR.color.glia_shade_color),
    SYSTEM_NEGATIVE("System Negative", "systemNegative", "system_negative_color", SdkR.color.glia_negative_color),
    BACKGROUND("Background", "background", "background_color", SdkR.color.glia_chat_background_color)
}

/** The colors that replace the defaults of the SDK, as ARGB. */
data class ThemeColors(private val selected: Map<ThemeColor, Int> = emptyMap()) {

    /** Null when the SDK default applies. */
    @ColorInt
    operator fun get(color: ThemeColor): Int? = selected[color]

    fun with(color: ThemeColor, @ColorInt value: Int?): ThemeColors =
        ThemeColors(if (value == null) selected - color else selected + (color to value))

    /** Adds the selected colors to [base]. A color that [base] already has wins, as a remote config does on iOS. */
    fun toJson(base: String? = null): String? {
        if (selected.isEmpty()) return base

        val json = JSONObject(base ?: "{}")
        val globalColors = json.optJSONObject("globalColors") ?: JSONObject()
        selected.forEach { (color, value) ->
            if (!globalColors.has(color.jsonKey)) globalColors.put(color.jsonKey, value.toHexColor())
        }
        return json.put("globalColors", globalColors).toString()
    }
}

/** `#AARRGGBB`, the format of the SDK's JSON config. */
fun Int.toHexColor(): String = "#%08X".format(this)

enum class RemoteConfiguration(val title: String, @param:RawRes val resId: Int?) {
    NONE("None", null),
    GLOBAL_COLORS("global_colors_unified_config", R.raw.global_colors_unified_config),
    SAMPLE("sample_unified_config", R.raw.sample_unified_config);

    companion object {
        fun fromTitle(title: String?): RemoteConfiguration = entries.find { it.title == title } ?: NONE
    }
}
