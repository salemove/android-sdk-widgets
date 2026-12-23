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
import org.junit.Assert.assertNull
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
    private val responses: MutableList<Pair<String, String>> = mutableListOf()
    private val actions: MutableList<String> = mutableListOf()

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
    fun `card script gets no JavaScript interface, which would work without visitor input`() {
        assertNull(shadowOf(webView).getJavascriptInterface("Glia"))
    }

    @Test
    fun `bind serves the card HTML followed by the call functions`() {
        val response = boundResponse(holder)

        assertEquals(CARD_HTML + CustomCardEvent.SCRIPT, response.data.readBytes().toString(Charsets.UTF_8))
        assertEquals(CustomCardDocument(emptyList()).response().responseHeaders, response.responseHeaders)
    }

    @Test
    fun `adapter passes the allowed hosts to the card`() {
        val hosts = listOf("images.example.com")
        val parent = FrameLayout(ApplicationProvider.getApplicationContext())

        val holder = WebViewCardAdapter(hosts)
            .onCreateViewHolder(parent, LayoutInflater.from(parent.context), WebViewCardAdapter.WEB_VIEW_TYPE)

        assertEquals(CustomCardDocument(hosts).response().responseHeaders, boundResponse(holder).responseHeaders)
    }

    @Test
    fun `response event on visitor input reaches only the response callback`() {
        send("response/OK/ok_value", hasGesture = true)

        assertEquals(listOf("OK" to "ok_value"), responses)
        assertEquals(emptyList<String>(), actions)
    }

    @Test
    fun `action event on visitor input reaches only the action callback`() {
        send("action/open", hasGesture = true)

        assertEquals(listOf("open"), actions)
        assertEquals(emptyList<Pair<String, String>>(), responses)
    }

    @Test
    fun `events without visitor input and malformed events reach no callback`() {
        send("response/OK/ok_value", hasGesture = false)
        send("action/open", hasGesture = false)
        send("response/OK", hasGesture = true)

        assertEquals(emptyList<Pair<String, String>>(), responses)
        assertEquals(emptyList<String>(), actions)
    }

    @Test
    fun `action callback that throws does not crash the app`() {
        send("action/open", hasGesture = true) {
            actions += it
            error("unexpected action")
        }

        assertEquals(listOf("open"), actions)
    }

    private fun send(
        event: String,
        hasGesture: Boolean,
        onAction: WebViewViewHolder.MobileActionCallback = WebViewViewHolder.MobileActionCallback { actions += it }
    ) {
        val request = mockk<WebResourceRequest> {
            every { url } returns Uri.parse("${CustomCardEvent.SCHEME}:$event")
            every { hasGesture() } returns hasGesture
            every { isRedirect } returns false
            every { isForMainFrame } returns true
        }
        holder.setMobileActionCallback(onAction)
        holder.bind(message(CARD_HTML)) { text, value -> responses += text to value }
        shadowOf(webView).webViewClient.onPageStarted(webView, shadowOf(webView).lastLoadedUrl, null)
        shadowOf(webView).webViewClient.shouldOverrideUrlLoading(webView, request)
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
