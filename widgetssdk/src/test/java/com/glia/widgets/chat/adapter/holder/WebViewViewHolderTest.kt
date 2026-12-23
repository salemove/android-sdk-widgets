package com.glia.widgets.chat.adapter.holder

import android.net.Uri
import android.view.LayoutInflater
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.widget.FrameLayout
import androidx.test.core.app.ApplicationProvider
import com.glia.widgets.R
import com.glia.widgets.chat.adapter.CustomCardMessage
import com.glia.widgets.chat.adapter.WebViewCardAdapter
import com.glia.widgets.helper.Logger
import io.mockk.every
import io.mockk.mockk
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class WebViewViewHolderTest {

    private lateinit var holder: WebViewViewHolder
    private lateinit var webView: WebView

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
        holder = WebViewViewHolder(FrameLayout(ApplicationProvider.getApplicationContext()))
        webView = holder.itemView.findViewById(R.id.web_view)
    }

    @Test
    fun `card WebView cannot access local files or content providers`() {
        assertFalse(webView.settings.allowFileAccess)
        assertFalse(webView.settings.allowContentAccess)
    }

    @Test
    fun `card WebView runs scripts, which the calls need`() {
        assertTrue(webView.settings.javaScriptEnabled)
    }

    @Test
    fun `card WebView cannot open new windows`() {
        assertFalse(webView.settings.javaScriptCanOpenWindowsAutomatically)
        assertFalse(webView.settings.supportMultipleWindows())
    }

    @Test
    fun `card WebView uses the gesture-gated client`() {
        assertTrue(shadowOf(webView).webViewClient is CustomCardWebViewClient)
    }

    @Test
    fun `bind serves the card HTML followed by the call functions`() {
        val html = boundResponse(holder).data.readBytes().toString(Charsets.UTF_8)

        assertTrue(html.startsWith("$CARD_HTML<script"))
        assertTrue(html.contains("function sendResponse"))
    }

    @Test
    fun `adapter passes the allowed hosts to the card`() {
        val hosts = listOf("images.example.com")
        val parent = FrameLayout(ApplicationProvider.getApplicationContext())

        val holder = WebViewCardAdapter(hosts)
            .onCreateViewHolder(parent, LayoutInflater.from(parent.context), WebViewCardAdapter.WEB_VIEW_TYPE)

        assertEquals(CustomCardDocument(hosts).response().responseHeaders, boundResponse(holder).responseHeaders)
    }

    /** Binds a card and answers the request the WebView then makes for it. */
    private fun boundResponse(holder: CustomCardViewHolder): WebResourceResponse {
        holder.bind(message(CARD_HTML)) { _, _ -> }
        val webView = holder.itemView as WebView
        val request = mockk<WebResourceRequest> {
            every { url } returns Uri.parse(shadowOf(webView).lastLoadedUrl)
            every { isForMainFrame } returns true
        }
        return requireNotNull(shadowOf(webView).webViewClient.shouldInterceptRequest(webView, request))
    }

    private fun message(html: String): CustomCardMessage =
        CustomCardMessage(id = "id", metadata = JSONObject().put("html", html), selectedOption = null)

    private companion object {
        const val CARD_HTML: String = "<p>hi</p>"
    }
}
