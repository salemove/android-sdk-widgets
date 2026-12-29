package com.glia.exampleapp.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.glia.exampleapp.R
import com.glia.widgets.authentication.Authentication

/**
 * Stores [GliaConfiguration] in the default shared preferences.
 *
 * The site, queue, region and JWT fall back to the values from `local.properties`. A value equal to that
 * fallback is not saved, so a rebuild with other values still takes effect.
 */
class ConfigurationRepository(private val context: Context) {

    private val preferences: SharedPreferences =
        context.getSharedPreferences("${context.packageName}_preferences", Context.MODE_PRIVATE)

    fun load(): GliaConfiguration {
        val defaults = GliaConfiguration()
        val savedEnvironment = string(ENVIRONMENT, context.getString(R.string.glia_region))
        val environment = environmentFrom(savedEnvironment)

        return GliaConfiguration(
            environment = environment,
            customEnvironmentUrl = if (environment == Environment.CUSTOM) savedEnvironment else "",
            siteId = string(SITE_ID, context.getString(R.string.site_id)),
            companyName = string(COMPANY_NAME, defaults.companyName),
            manualLocaleOverride = string(MANUAL_LOCALE_OVERRIDE, defaults.manualLocaleOverride),
            suppressPushPermission = preferences.getBoolean(SUPPRESS_PUSH_PERMISSION, defaults.suppressPushPermission),
            isBubbleInsideAppEnabled = preferences.getBoolean(BUBBLE_INSIDE_APP, defaults.isBubbleInsideAppEnabled),
            isBubbleOutsideAppEnabled = preferences.getBoolean(BUBBLE_OUTSIDE_APP, defaults.isBubbleOutsideAppEnabled),
            themeColors = themeColors(),
            useRemoteConfiguration = preferences.getBoolean(USE_REMOTE_CONFIGURATION, defaults.useRemoteConfiguration),
            remoteConfiguration = RemoteConfiguration.fromTitle(preferences.getString(REMOTE_CONFIGURATION, null)),
            useDefaultQueue = preferences.getBoolean(USE_DEFAULT_QUEUE, defaults.useDefaultQueue),
            queueId = string(QUEUE_ID, context.getString(R.string.glia_queue_id)),
            visitorContextAssetId = string(CONTEXT_ASSET_ID, defaults.visitorContextAssetId),
            isAutoConfigureEnabled = preferences.getBoolean(AUTO_CONFIGURE, defaults.isAutoConfigureEnabled),
            authenticationBehavior = when (preferences.getString(AUTHENTICATION_BEHAVIOR, null)) {
                BEHAVIOR_FORBIDDEN -> Authentication.Behavior.FORBIDDEN_DURING_ENGAGEMENT
                BEHAVIOR_ALLOWED -> Authentication.Behavior.ALLOWED_DURING_ENGAGEMENT
                else -> defaults.authenticationBehavior
            },
            stopPushOnDeauthenticate = preferences.getBoolean(STOP_PUSH_ON_DEAUTH, defaults.stopPushOnDeauthenticate),
            authToken = string(AUTH_TOKEN, "").ifEmpty { context.getString(R.string.glia_jwt) }
        )
    }

    private fun themeColors(): ThemeColors {
        if (!preferences.getBoolean(OLD_THEME_COLORS_SWITCH, true)) return ThemeColors()
        return ThemeColor.entries.fold(ThemeColors()) { colors, color ->
            colors.with(color, PaletteColor.fromPrefValue(preferences.getString(color.prefKey, null)))
        }
    }

    // Commits at once, because the app may restart its process right after a save.
    fun save(configuration: GliaConfiguration): Unit = preferences.edit(commit = true) {
        val environment = when (configuration.environment) {
            Environment.CUSTOM -> configuration.customEnvironmentUrl
            else -> configuration.environment.name.lowercase()
        }
        putUnlessDefault(ENVIRONMENT, environment, context.getString(R.string.glia_region))
        putUnlessDefault(SITE_ID, configuration.siteId, context.getString(R.string.site_id))
        putUnlessDefault(QUEUE_ID, configuration.queueId, context.getString(R.string.glia_queue_id))
        putUnlessDefault(AUTH_TOKEN, configuration.authToken, context.getString(R.string.glia_jwt))
        putString(COMPANY_NAME, configuration.companyName)
        putString(MANUAL_LOCALE_OVERRIDE, configuration.manualLocaleOverride)
        putBoolean(SUPPRESS_PUSH_PERMISSION, configuration.suppressPushPermission)
        putBoolean(BUBBLE_INSIDE_APP, configuration.isBubbleInsideAppEnabled)
        putBoolean(BUBBLE_OUTSIDE_APP, configuration.isBubbleOutsideAppEnabled)
        remove(OLD_THEME_COLORS_SWITCH)
        ThemeColor.entries.forEach { putString(it.prefKey, configuration.themeColors[it].prefValue) }
        putBoolean(USE_REMOTE_CONFIGURATION, configuration.useRemoteConfiguration)
        putString(REMOTE_CONFIGURATION, configuration.remoteConfiguration.title)
        putBoolean(USE_DEFAULT_QUEUE, configuration.useDefaultQueue)
        putString(CONTEXT_ASSET_ID, configuration.visitorContextAssetId)
        putBoolean(AUTO_CONFIGURE, configuration.isAutoConfigureEnabled)
        putString(
            AUTHENTICATION_BEHAVIOR,
            when (configuration.authenticationBehavior) {
                Authentication.Behavior.FORBIDDEN_DURING_ENGAGEMENT -> BEHAVIOR_FORBIDDEN
                Authentication.Behavior.ALLOWED_DURING_ENGAGEMENT -> BEHAVIOR_ALLOWED
            }
        )
        putBoolean(STOP_PUSH_ON_DEAUTH, configuration.stopPushOnDeauthenticate)
    }

    private fun string(key: String, default: String): String = preferences.getString(key, null) ?: default

    private fun SharedPreferences.Editor.putUnlessDefault(key: String, value: String, default: String) {
        if (value == default) remove(key) else putString(key, value)
    }

    companion object {
        private const val ENVIRONMENT = "environment"
        private const val SITE_ID = "site_id"
        private const val QUEUE_ID = "queue_id"
        private const val AUTH_TOKEN = "auth_token"
        private const val COMPANY_NAME = "company_name"
        private const val MANUAL_LOCALE_OVERRIDE = "manual_locale_override"
        private const val SUPPRESS_PUSH_PERMISSION = "suppress_p_n_during_auth"
        private const val BUBBLE_INSIDE_APP = "enable_bubble_inside_app"
        private const val BUBBLE_OUTSIDE_APP = "enable_bubble_outside_app"
        private const val USE_REMOTE_CONFIGURATION = "use_remote_configuration"
        private const val REMOTE_CONFIGURATION = "remote_configuration"
        private const val USE_DEFAULT_QUEUE = "use_default_queues"
        private const val CONTEXT_ASSET_ID = "context_asset_id"
        private const val AUTO_CONFIGURE = "auto_configure"
        private const val AUTHENTICATION_BEHAVIOR = "authentication_behavior"
        private const val STOP_PUSH_ON_DEAUTH = "stop_push_on_deauth"

        // The previous test app could turn its saved colors off without removing them.
        private const val OLD_THEME_COLORS_SWITCH = "remote_theme_toggle"
        private const val BEHAVIOR_FORBIDDEN = "forbidden_during_engagement"
        private const val BEHAVIOR_ALLOWED = "allowed_during_engagement"

        /** Any value that is not a predefined environment is the domain of a custom one. */
        fun environmentFrom(value: String): Environment =
            Environment.entries.find { it != Environment.CUSTOM && it.name.equals(value, ignoreCase = true) }
                ?: Environment.CUSTOM
    }
}
