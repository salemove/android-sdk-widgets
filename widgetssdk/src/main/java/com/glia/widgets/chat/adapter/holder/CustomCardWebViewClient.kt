package com.glia.widgets.chat.adapter.holder

import android.content.Context
import android.graphics.Bitmap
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
 * A card can open an `http`, `https`, `tel` or `mailto` link, or send a [CustomCardEvent], only on visitor input.
 *
 * `hasGesture` is the browser's own record of a tap, key press, dropdown choice or screen reader click. It covers about
 * 5 seconds and one navigation. A touch listener would miss all of these except the tap, and would count a drag.
 *
 * Neither the card's own document nor its iframes ever navigate. Navigation without visitor input,
 * redirects and every other scheme are ignored. Only iframes may load `about:` pages, so `srcdoc` works.
 */
internal class CustomCardWebViewClient(
    private val cardDocument: CustomCardDocument,
    private val onLinkTapped: (context: Context, uri: Uri) -> Unit,
    private val onCardEvent: (uri: Uri) -> Unit
) : WebViewClient() {

    private var loadCount: Int = 0

    // Set until the last loaded card replaces the previous one, which keeps running until then.
    private var loadingUrl: String? = null

    fun load(view: WebView, html: String) {
        cardDocument.html = html
        // Every card gets its own URL, so onPageStarted can tell which one started.
        val url = "https://${CustomCardDocument.HOST}/${++loadCount}"
        loadingUrl = url
        view.loadUrl(url)
    }

    override fun onPageStarted(view: WebView, url: String?, favicon: Bitmap?) {
        if (url == loadingUrl) loadingUrl = null
    }

    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
        if (request.isForMainFrame && request.url.host == CustomCardDocument.HOST) cardDocument.response() else null

    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
        val scheme = request.url.scheme?.lowercase()

        if (scheme == SCHEME_ABOUT && !request.isForMainFrame) return false

        val isVisitorInput = request.isForMainFrame && request.hasGesture() && !request.isRedirect

        // The previous card must not answer for the next one. Its navigation also cancelled the load, so load again.
        val url = loadingUrl
        if (url != null && isVisitorInput) {
            view.loadUrl(url)
            return true
        }

        // Relative links resolve against the card's own URL, which leads nowhere outside the card.
        val isRelativeLink = request.url.host == CustomCardDocument.HOST

        if (isVisitorInput && scheme in EXTERNAL_SCHEMES && !isRelativeLink) {
            onLinkTapped(view.context, request.url)
        } else if (isVisitorInput && scheme == CustomCardEvent.SCHEME) {
            onCardEvent(request.url)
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
