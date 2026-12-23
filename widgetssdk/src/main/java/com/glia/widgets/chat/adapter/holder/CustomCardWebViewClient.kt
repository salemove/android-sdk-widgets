package com.glia.widgets.chat.adapter.holder

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG

/**
 * Loads custom cards into the WebView, and keeps each card inside it.
 *
 * A card can leave the app only on a visitor tap of an `http`, `https`, `tel` or `mailto` link.
 *
 * Neither the card's own document nor its iframes ever navigate. Script-initiated navigation,
 * redirects and every other scheme are ignored. Only iframes may load `about:` pages, so `srcdoc` works.
 */
internal class CustomCardWebViewClient(
    private val cardDocument: CustomCardDocument,
    private val onLinkTapped: (context: Context, uri: Uri) -> Unit
) : WebViewClient() {

    fun load(view: WebView, html: String) {
        cardDocument.html = html
        view.loadUrl("https://${CustomCardDocument.HOST}/")
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        if (request.isForMainFrame && request.url.host == CustomCardDocument.HOST) cardDocument.response() else null

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val scheme = request.url.scheme?.lowercase()

        if (scheme == SCHEME_ABOUT && !request.isForMainFrame) return false

        // Relative links resolve against the card's own URL, which leads nowhere outside the card.
        val isRelativeLink = request.url.host == CustomCardDocument.HOST

        val opensExternally = request.isForMainFrame &&
            scheme in EXTERNAL_SCHEMES &&
            !isRelativeLink &&
            request.hasGesture() &&
            !request.isRedirect

        if (opensExternally) {
            onLinkTapped(view.context, request.url)
        } else {
            // Never log the URL: it is operator-controlled and may contain PII.
            Logger.w(
                TAG,
                "Blocked custom card navigation",
                mapOf(
                    "scheme" to (scheme ?: "none"),
                    "mainFrame" to request.isForMainFrame.toString(),
                    "gesture" to request.hasGesture().toString()
                )
            )
        }
        // Neither the card document nor its iframes navigate.
        return true
    }

    private companion object {
        const val SCHEME_ABOUT: String = "about"
        val EXTERNAL_SCHEMES: Set<String> = setOf("http", "https", "tel", "mailto")
    }
}
