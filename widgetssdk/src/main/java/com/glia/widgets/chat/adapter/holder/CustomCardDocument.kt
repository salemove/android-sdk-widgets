package com.glia.widgets.chat.adapter.holder

import android.webkit.WebResourceResponse

/**
 * The page a custom card runs in. The SDK answers requests for [HOST] itself, so nothing goes to the network.
 *
 * The card is served as a response, not loaded as a string, because the rules that limit it must be response headers.
 * A rule written into the HTML can come after card script.
 */
internal class CustomCardDocument {
    // The WebView asks for the response on a background thread.
    @Volatile
    var html: String = ""

    fun response(): WebResourceResponse =
        WebResourceResponse("text/html", "UTF-8", 200, "OK", HEADERS, html.byteInputStream())

    companion object {
        // `.invalid` is reserved and never resolves, so this cannot clash with a real host.
        const val HOST: String = "glia-card.invalid"

        /**
         * `form-action` is listed because `shouldOverrideUrlLoading` never sees POST submissions. `frame-src` blocks
         * every iframe except `about:srcdoc` and `about:blank`.
         *
         * `sandbox` without `allow-same-origin` gives the card no origin, so it has no storage or cookies and sends no
         * referrer.
         */
        private const val CONTENT_POLICY: String = "frame-src 'none'; form-action 'none'; " +
            "sandbox allow-scripts allow-forms allow-popups allow-top-navigation-by-user-activation"
        private val HEADERS: Map<String, String> = mapOf("Content-Security-Policy" to CONTENT_POLICY)
    }
}
