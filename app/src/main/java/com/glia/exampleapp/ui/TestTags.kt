package com.glia.exampleapp.ui

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId

/**
 * Shows the test tags below this modifier as resource IDs, so Appium and the `android` CLI find them. Every window
 * needs it: the activity, each dialog and each menu.
 */
fun Modifier.exposeTestTags(): Modifier = semantics { testTagsAsResourceId = true }

/**
 * The IDs in [Main], [Authentication], [Settings], [VisitorInfo] and [SensitiveData] match the accessibility
 * identifiers of the iOS GliaTestApp, so change them in both apps. [AndroidOnly] has no iOS counterpart.
 */
object TestTags {
    object Main {
        const val SCREEN = "screen_main"
        const val CONFIGURE = "main_configure_sdk_button"
        const val CONFIGURE_LOADING = "main_configure_sdk_button_loading"
        const val SETTINGS = "main_settings_button"
        const val ACTIONS_MENU = "main_actions_menu"
        const val VISITOR_INFO = "main_visitorInfo_button"
        const val SENSITIVE_DATA = "main_sensitiveData_button"
        const val RESUME = "main_resume_button"
        const val CHAT = "main_chat_button"
        const val AUDIO = "main_audio_button"
        const val VIDEO = "main_video_button"
        const val SECURE_MESSAGING = "main_secure_messaging_button"
        const val TOGGLE_AUTHENTICATE = "main_toggle_authenticate_button"
        const val REFRESH_TOKEN = "main_refresh_access_token_button"
        const val ENTRY_WIDGET_SHEET = "main_entry_widget_sheet_button"
        const val ENTRY_WIDGET_EMBEDDED = "main_entry_widget_embedded_button"
        const val VISITOR_CODE_ALERT = "main_visitor_code_alert_button"
        const val VISITOR_CODE_EMBEDDED = "main_visitor_code_embedded_view_button"
    }

    object Authentication {
        const val ID_TOKEN = "authentication_id_token_textfield"
        const val REFRESH_TOKEN = "authentication_refresh_token_textfield"
        const val ACCESS_TOKEN = "authentication_access_token_textfield"
        const val CREATE = "create_authentication_alert_button"
        const val REFRESH = "refresh_token_alert_refresh_button"
        const val CANCEL = "cancel_authentication_alert_button"
    }

    object Settings {
        const val DONE = "screen_settings_barButtonItem_done"
        const val ENVIRONMENT = "settings_environment_picker"
        const val ENVIRONMENT_CUSTOM = "settings_environment_custom_segment"
        const val CUSTOM_ENVIRONMENT_URL = "settings_custom_environment_url_textfield"
        const val SITE_ID = "settings_siteId_textfield"
        const val COMPANY_NAME = "settings_companyName_textfield"
        const val USE_DEFAULT_QUEUE = "settings_use_default_queue_switch"
        const val QUEUE_ID = "settings_queueId_textfield"
        const val VISITOR_CONTEXT_ASSET_ID = "settings_visitor_context_assetId_textfield"
        const val MANUAL_LOCALE_OVERRIDE = "settings_manual_locale_override_textfield"
        const val AUTO_CONFIGURE = "settings_auto_configure_switch"
        const val AUTHENTICATION_BEHAVIOR = "settings_authentication_behavior_picker"
        const val SUPPRESS_PUSH_PERMISSION = "settings_suppress_push_permission_switch"
        const val STOP_PUSH_ON_DEAUTH = "settings_stop_push_on_deauth_switch"
        const val USE_REMOTE_CONFIG = "settings_use_remote_config_switch"
        const val REMOTE_CONFIG = "settings_remote_config_picker"
    }

    object VisitorInfo {
        const val CANCEL = "visitor_info_cancel_button"
        const val SAVE = "visitor_info_save_button"
        const val NAME = "visitor_info_name_field"
        const val EMAIL = "visitor_info_email_field"
        const val PHONE = "visitor_info_phone_field"
        const val NOTES_REPLACE = "visitor_info_notes_method_1"
        const val NOTES_APPEND = "visitor_info_notes_method_0"
        const val NOTES = "visitor_info_notes_field"
        const val ATTRIBUTES_REPLACE = "visitor_info_custom_attribute_method_1"
        const val ATTRIBUTES_MERGE = "visitor_info_custom_attribute_method_0"
        const val ADD_ATTRIBUTE = "visitor_info_add_custom_attribute_button"

        fun attributeKey(index: Int): String = "visitor_info_custom_attribute_key_input_$index"
        fun attributeValue(index: Int): String = "visitor_info_custom_attribute_value_input_$index"
    }

    object SensitiveData {
        const val MESSAGE = "sensitiveData_message"
        const val CLOSE = "sensitiveData_close"
    }

    object AndroidOnly {
        const val NO_ENGAGEMENT = "menu_no_engagement"
        const val ENGAGEMENT_ONGOING = "menu_engagement_ongoing"
        const val PAUSE_LIVE_OBSERVATION = "lo_pause"
        const val RESUME_LIVE_OBSERVATION = "lo_resume"
        const val REQUEST_PUSH_PERMISSION = "request_push_notifications_permission"
        const val LEGACY_ACTIVITY = "menu_open_legacy_activity"
        const val CLEAR_SESSION = "main_clear_session_button"
        const val END_ENGAGEMENT = "main_end_engagement_button"
        const val CLEAR_TOKEN = "clear_authentication_alert_button"
        const val ALERT_OK = "alert_ok_button"
        const val RESTART = "restart_alert_restart_button"
        const val SETTINGS_CANCEL = "screen_settings_barButtonItem_cancel"
        const val QUEUE_LIST = "settings_queue_list_button"
        const val QUEUE_PICKER_DONE = "queue_picker_done_button"
        const val BUBBLE_INSIDE_APP = "settings_bubble_inside_app_switch"
        const val BUBBLE_OUTSIDE_APP = "settings_bubble_outside_app_switch"
        const val COLOR_PICKER_RESET = "color_picker_reset_button"
        const val COLOR_PICKER_CLOSE = "color_picker_close_button"
        const val COLOR_PICKER_GRID_TAB = "color_picker_grid_segment"
        const val COLOR_PICKER_SPECTRUM_TAB = "color_picker_spectrum_segment"
        const val COLOR_PICKER_SLIDERS_TAB = "color_picker_sliders_segment"
        const val COLOR_PICKER_GRID = "color_picker_grid"
        const val COLOR_PICKER_SPECTRUM = "color_picker_spectrum"
        const val COLOR_PICKER_RED = "color_picker_red_slider"
        const val COLOR_PICKER_GREEN = "color_picker_green_slider"
        const val COLOR_PICKER_BLUE = "color_picker_blue_slider"
        const val COLOR_PICKER_OPACITY = "color_picker_opacity_slider"
        const val COLOR_PICKER_HEX = "color_picker_hex_textfield"
        const val EXTERNAL_ID = "visitor_info_external_id_field"

        fun themeColor(name: String): String = "settings_theme_color_$name"
    }
}
