package com.glia.exampleapp.data

import androidx.annotation.RawRes
import com.glia.exampleapp.R
import org.json.JSONObject

/** @property prefValue the value in the saved preferences, so do not change it. */
enum class PaletteColor(val title: String, val prefValue: String, val argb: Long?) {
    DEFAULT("Default", "default", null),
    BLUE("Blue", "blue", 0xFF4DD0E1),
    GREY("Grey", "grey", 0xFF607D8B),
    RED("Red", "red", 0xFFFF1744),
    BLACK("Black", "black", 0xFF000000),
    WHITE("White", "white", 0xFFFFFFFF),
    DARK_GRAYISH_BLUE("Dark Grayish Blue", "dark_grayish_blue", 0xFF6C7683),
    PURE_YELLOW("Pure Yellow", "pure_yellow", 0xFFFECD00),
    DARK_CYAN("Dark Cyan", "dark_cyan", 0xFF00748B),
    VERY_DARK_BLUE("Very Dark Blue", "very_dark_blue", 0xFF1A1446),
    VERY_DARK_GRAYISH_BLUE("Very Dark Grayish Blue", "very_dark_grayish_blue", 0xFF333741),
    VERY_LIGHT_GRAY("Very Light Gray", "very_light_gray", 0xFFE6E6E6);

    companion object {
        fun fromPrefValue(value: String?): PaletteColor = entries.find { it.prefValue == value } ?: DEFAULT
    }
}

/** @property jsonKey the key in the `globalColors` object of the SDK's JSON config. */
enum class ThemeColor(val title: String, val jsonKey: String, val prefKey: String) {
    PRIMARY("Primary", "primary", "brand_primary_color"),
    SECONDARY("Secondary", "secondary", "brand_secondary_color"),
    BASE_NORMAL("Base Normal", "baseNormal", "base_normal_color"),
    BASE_LIGHT("Base Light", "baseLight", "base_light_color"),
    BASE_DARK("Base Dark", "baseDark", "base_dark_color"),
    BASE_SHADE("Base Shade", "baseShade", "base_shade_color"),
    SYSTEM_NEGATIVE("System Negative", "systemNegative", "system_negative_color"),
    BACKGROUND("Background", "background", "background_color")
}

data class ThemeColors(private val selected: Map<ThemeColor, PaletteColor> = emptyMap()) {

    operator fun get(color: ThemeColor): PaletteColor = selected[color] ?: PaletteColor.DEFAULT

    fun with(color: ThemeColor, value: PaletteColor): ThemeColors =
        ThemeColors(if (value == PaletteColor.DEFAULT) selected - color else selected + (color to value))

    /** Adds the selected colors to [base]. A color that [base] already has wins, as a remote config does on iOS. */
    fun toJson(base: String? = null): String? {
        if (selected.isEmpty()) return base

        val json = JSONObject(base ?: "{}")
        val globalColors = json.optJSONObject("globalColors") ?: JSONObject()
        selected.forEach { (color, value) ->
            if (!globalColors.has(color.jsonKey)) globalColors.put(color.jsonKey, "#%08X".format(value.argb))
        }
        return json.put("globalColors", globalColors).toString()
    }
}

enum class RemoteConfiguration(val title: String, @param:RawRes val resId: Int?) {
    NONE("None", null),
    GLOBAL_COLORS("global_colors_unified_config", R.raw.global_colors_unified_config),
    SAMPLE("sample_unified_config", R.raw.sample_unified_config);

    companion object {
        fun fromTitle(title: String?): RemoteConfiguration = entries.find { it.title == title } ?: NONE
    }
}
