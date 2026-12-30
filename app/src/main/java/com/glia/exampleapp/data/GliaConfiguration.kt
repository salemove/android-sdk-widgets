package com.glia.exampleapp.data

import android.content.Context
import com.glia.widgets.GliaWidgetsConfig
import com.glia.widgets.Region
import com.glia.widgets.authentication.Authentication

enum class Environment(val title: String) {
    BETA("Beta"),
    US("US"),
    EU("EU"),
    CUSTOM("Custom")
}

/** Everything the Settings screen edits. */
data class GliaConfiguration(
    val environment: Environment = Environment.BETA,
    val customEnvironmentUrl: String = "",
    val siteId: String = "",
    val companyName: String = "",
    val manualLocaleOverride: String = "",
    val suppressPushPermission: Boolean = false,
    val isBubbleInsideAppEnabled: Boolean = true,
    val isBubbleOutsideAppEnabled: Boolean = true,
    val themeColors: ThemeColors = ThemeColors(),
    val useRemoteConfiguration: Boolean = false,
    val remoteConfiguration: RemoteConfiguration = RemoteConfiguration.NONE,

    // The values below do not go to `GliaWidgets.init`, so they apply without a restart.
    val useDefaultQueue: Boolean = false,
    val queueId: String = "",
    val visitorContextAssetId: String = "",
    val isAutoConfigureEnabled: Boolean = true,
    val authenticationBehavior: Authentication.Behavior = Authentication.Behavior.ALLOWED_DURING_ENGAGEMENT,
    val stopPushOnDeauthenticate: Boolean = false,
    val authToken: String = ""
) {
    /** Null makes the SDK use the default queue of the site. */
    val selectedQueueId: String? get() = queueId.takeUnless { useDefaultQueue || it.isBlank() }

    val region: Region
        get() = when (environment) {
            Environment.BETA -> Region.Custom("beta")
            Environment.US -> Region.US
            Environment.EU -> Region.EU
            Environment.CUSTOM -> Region.Custom(customEnvironmentUrl)
        }

    fun toWidgetsConfig(context: Context): GliaWidgetsConfig = GliaWidgetsConfig.Builder()
        .setContext(context)
        .setSiteId(siteId)
        .setRegion(region)
        .setCompanyName(companyName)
        .enableBubbleOutsideApp(isBubbleOutsideAppEnabled)
        .enableBubbleInsideApp(isBubbleInsideAppEnabled)
        .setUiJsonRemoteConfig(themeJson(context))
        .setManualLocaleOverride(manualLocaleOverride.ifBlank { null })
        .setSuppressPushNotificationsPermissionRequestDuringAuthentication(suppressPushPermission)
        .build()

    /** The SDK initializes once per process, so a change in its config needs a new process. */
    fun needsRestartAfter(applied: GliaConfiguration): Boolean = this != applied.copy(
        useDefaultQueue = useDefaultQueue,
        queueId = queueId,
        visitorContextAssetId = visitorContextAssetId,
        isAutoConfigureEnabled = isAutoConfigureEnabled,
        authenticationBehavior = authenticationBehavior,
        stopPushOnDeauthenticate = stopPushOnDeauthenticate,
        authToken = authToken
    )

    private fun themeJson(context: Context): String? {
        val file = remoteConfiguration.takeIf { useRemoteConfiguration }?.resId ?: return themeColors.toJson()
        return themeColors.toJson(base = context.resources.openRawResource(file).bufferedReader().use { it.readText() })
    }
}
