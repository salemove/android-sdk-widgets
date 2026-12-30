package com.glia.exampleapp.data

import android.net.Uri

/**
 * `glia://widgets/settings` opens the Settings screen. The other link configures the app, and the acceptance tests use it:
 *
 * `glia://widgets/secret?site_id=&queue_id=&visitor_context_asset_id=&base_domain=&environment=&suppress_pn_permission_dialog=`
 *
 * A missing parameter keeps the saved value. The region comes from `base_domain`, then from `environment`, and
 * without both it is the acceptance environment.
 */
object DeepLink {
    private const val SECRET_PATH = "secret"
    private const val SETTINGS_PATH = "settings"
    private const val ACCEPTANCE_DOMAIN = "at.samo.io"

    fun isSettings(uri: Uri): Boolean = !uri.isOpaque && uri.lastPathSegment == SETTINGS_PATH

    /** Returns [current] with the values of [uri], or null when the link is not supported. */
    fun apply(uri: Uri, current: GliaConfiguration): GliaConfiguration? {
        if (uri.isOpaque || uri.lastPathSegment != SECRET_PATH) return null

        val region = uri.parameter("base_domain") ?: uri.parameter("environment") ?: ACCEPTANCE_DOMAIN
        val environment = ConfigurationRepository.environmentFrom(region)
        val queueId = uri.parameter("queue_id")

        return current.copy(
            environment = environment,
            customEnvironmentUrl = if (environment == Environment.CUSTOM) region else "",
            siteId = uri.parameter("site_id") ?: current.siteId,
            queueId = queueId ?: current.queueId,
            useDefaultQueue = current.useDefaultQueue && queueId == null,
            // The acceptance tests send an empty value to clear the asset ID of the previous test.
            visitorContextAssetId = uri.getQueryParameter("visitor_context_asset_id") ?: current.visitorContextAssetId,
            suppressPushPermission = uri.getQueryParameter("suppress_pn_permission_dialog")?.toBooleanStrictOrNull()
                ?: current.suppressPushPermission
        )
    }

    private fun Uri.parameter(name: String): String? = getQueryParameter(name)?.ifBlank { null }
}
