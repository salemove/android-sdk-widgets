package com.glia.widgets.chat.adapter.holder

import android.webkit.WebResourceResponse
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG

/**
 * The page a custom card runs in. The SDK answers requests for [HOST] itself, so nothing goes to the network.
 *
 * The card is served as a response, not loaded as a string, because the rules that limit it must be response headers.
 * A rule written into the HTML can come after card script, and [CONNECTION_ALLOWLIST] works only as a header.
 *
 * @param allowedHosts hosts the card may load images from and send requests to. Anything that is not a plain host name
 * is dropped, because the value becomes part of the headers.
 */
internal class CustomCardDocument(allowedHosts: List<String>) {
    private val headers: Map<String, String> = headers(allowedHosts)

    // The WebView asks for the response on a background thread.
    @Volatile
    var html: String = ""

    fun response(): WebResourceResponse =
        WebResourceResponse("text/html", "UTF-8", 200, "OK", headers, html.byteInputStream())

    private fun headers(allowedHosts: List<String>): Map<String, String> {
        val (hosts, invalid) = allowedHosts.map(String::lowercase).partition(HOST_NAME::matches)
        if (invalid.isNotEmpty()) {
            Logger.w(TAG, "Ignored invalid custom card hosts", mapOf("count" to invalid.size.toString()))
        }

        return mapOf(
            CONTENT_SECURITY_POLICY to contentPolicy(hosts),
            CONNECTION_ALLOWLIST to connectionAllowlist(hosts)
        )
    }

    /**
     * `form-action` is listed because `default-src` does not cover it, and `shouldOverrideUrlLoading` never sees POST
     * submissions. Iframes stay blocked, except `about:srcdoc` and `about:blank`, which inherit this policy.
     *
     * `sandbox` without `allow-same-origin` gives the card no origin, so it has no storage or cookies and
     * sends no referrer.
     */
    private fun contentPolicy(hosts: List<String>): String {
        val origins = hosts.joinToString("") { " https://$it" }
        val requests = if (hosts.isEmpty()) "" else " connect-src$origins;"
        return "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src data:$origins;" +
            "$requests form-action 'none'; " +
            "sandbox allow-scripts allow-forms allow-popups allow-top-navigation-by-user-activation"
    }

    /**
     * Blocks what the content policy cannot: WebRTC, `preconnect` and `dns-prefetch`. WebView older than 152
     * ignores this header.
     *
     * Redirects are allowed here because the content policy already checks where they lead.
     */
    private fun connectionAllowlist(hosts: List<String>): String =
        if (hosts.isEmpty()) "()" else hosts.joinToString(" ", "(", "); redirects=allow") { "\"https://$it\"" }

    companion object {
        // `.invalid` is reserved and never resolves, so this cannot clash with a real host.
        const val HOST: String = "glia-card.invalid"

        private const val CONTENT_SECURITY_POLICY: String = "Content-Security-Policy"
        private const val CONNECTION_ALLOWLIST: String = "Connection-Allowlist"
        private val HOST_NAME: Regex = "[a-z0-9]([a-z0-9-]*[a-z0-9])?".let { label -> Regex("$label(\\.$label)*") }
    }
}
