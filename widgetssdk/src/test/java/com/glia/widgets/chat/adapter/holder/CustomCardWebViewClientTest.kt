package com.glia.widgets.chat.adapter.holder

import android.content.Context
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import com.glia.widgets.helper.Logger
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomCardWebViewClientTest {

    private lateinit var context: Context
    private lateinit var webView: WebView
    private lateinit var onLinkTapped: (Context, Uri) -> Unit
    private lateinit var onCardEvent: (Uri) -> Unit
    private lateinit var client: CustomCardWebViewClient
    private val cardDocument: CustomCardDocument = CustomCardDocument(emptyList())

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
        context = mockk(relaxed = true)
        webView = mockk(relaxed = true)
        every { webView.context } returns context
        onLinkTapped = mockk(relaxed = true)
        onCardEvent = mockk(relaxed = true)
        client = CustomCardWebViewClient(cardDocument, onLinkTapped, onCardEvent)
    }

    @Test
    fun `about navigation is allowed in iframes only`() {
        assertFalse(client.shouldOverrideUrlLoading(webView, request("about", hasGesture = true, isForMainFrame = false)))
        assertTrue(client.shouldOverrideUrlLoading(webView, request("about", hasGesture = true)))
        verifyNothingLeavesCard()
    }

    @Test
    fun `input in the old card while the next one loads only repeats the load`() {
        val urls = mutableListOf<String>()
        every { webView.loadUrl(capture(urls)) } returns Unit

        client.load(webView, "<p>old</p>")
        client.onPageStarted(webView, urls.single(), null)
        client.load(webView, "<p>new</p>")
        client.onPageStarted(webView, urls.first(), null)
        listOf(CustomCardEvent.SCHEME, "https").forEach { scheme ->
            assertTrue(client.shouldOverrideUrlLoading(webView, request(scheme, hasGesture = true)))
        }

        verifyNothingLeavesCard()
        assertEquals(listOf(urls[1], urls[1]), urls.drop(2))
        assertEquals("<p>new</p>", cardDocument.html)
    }

    @Test
    fun `navigation without input does not repeat the load, or a script could keep the next card from loading`() {
        client.load(webView, "<p>new</p>")

        assertTrue(client.shouldOverrideUrlLoading(webView, request(CustomCardEvent.SCHEME, hasGesture = false)))
        verify(exactly = 1) { webView.loadUrl(any()) }
        verifyNothingLeavesCard()
    }

    @Test
    fun `input works again once the next card has started`() {
        val url = slot<String>()
        every { webView.loadUrl(capture(url)) } returns Unit
        val request = request(CustomCardEvent.SCHEME, hasGesture = true)
        val uri = request.url

        client.load(webView, "<p>new</p>")
        client.onPageStarted(webView, url.captured, null)

        assertTrue(client.shouldOverrideUrlLoading(webView, request))
        verify(exactly = 1) { onCardEvent(uri) }
        verify(exactly = 1) { webView.loadUrl(any()) }
    }

    @Test
    fun `tapped main frame link with allowed scheme opens externally`() {
        listOf("https", "HTTPS", "http", "tel", "mailto").forEach { scheme ->
            val request = request(scheme, hasGesture = true)
            val uri = request.url

            assertTrue(scheme, client.shouldOverrideUrlLoading(webView, request))
            verify(exactly = 1) { onLinkTapped(context, uri) }
        }
    }

    @Test
    fun `tapped main frame link with other scheme is blocked`() {
        listOf("intent", "market", "myapp", "file", "data", "javascript").forEach { scheme ->
            val request = request(scheme, hasGesture = true)

            assertTrue(scheme, client.shouldOverrideUrlLoading(webView, request))
        }
        verifyNothingLeavesCard()
    }

    @Test
    fun `tapped relative link is blocked, because it points to the card itself`() {
        val request = request("https", hasGesture = true, host = CustomCardDocument.HOST)

        assertTrue(client.shouldOverrideUrlLoading(webView, request))
        verifyNothingLeavesCard()
    }

    @Test
    fun `main frame request for the card gets the card document`() {
        val request = request("https", hasGesture = false, host = CustomCardDocument.HOST)

        cardDocument.html = "<p>card</p>"

        assertEquals("<p>card</p>", client.shouldInterceptRequest(webView, request)?.data?.reader()?.readText())
    }

    @Test
    fun `other requests do not get the card document`() {
        listOf(
            request("https", hasGesture = false, host = "images.example.com"),
            request("https", hasGesture = false, host = "images.example.com", isForMainFrame = false),
            request("https", hasGesture = false, host = CustomCardDocument.HOST, isForMainFrame = false)
        ).forEach { request -> assertNull(client.shouldInterceptRequest(webView, request)) }
    }

    @Test
    fun `tapped subframe link is blocked`() {
        listOf("https", "tel").forEach { scheme ->
            val request = request(scheme, hasGesture = true, isForMainFrame = false)

            assertTrue(scheme, client.shouldOverrideUrlLoading(webView, request))
        }
        verifyNothingLeavesCard()
    }

    @Test
    fun `navigation without gesture is blocked`() {
        val request = request("https", hasGesture = false)

        assertTrue(client.shouldOverrideUrlLoading(webView, request))
        verifyNothingLeavesCard()
    }

    @Test
    fun `tapped redirect is blocked`() {
        val request = request("https", hasGesture = true, isRedirect = true)

        assertTrue(client.shouldOverrideUrlLoading(webView, request))
        verifyNothingLeavesCard()
    }

    @Test
    fun `navigation without scheme is blocked`() {
        val request = request(null, hasGesture = true)

        assertTrue(client.shouldOverrideUrlLoading(webView, request))
        verifyNothingLeavesCard()
    }

    @Test
    fun `card event on visitor input is delivered`() {
        val request = request(CustomCardEvent.SCHEME, hasGesture = true)
        val uri = request.url

        assertTrue(client.shouldOverrideUrlLoading(webView, request))
        verify(exactly = 1) { onCardEvent(uri) }
        verify(exactly = 0) { onLinkTapped(any(), any()) }
    }

    @Test
    fun `card event without visitor input, from a frame or a redirect is blocked`() {
        listOf(
            request(CustomCardEvent.SCHEME, hasGesture = false),
            request(CustomCardEvent.SCHEME, hasGesture = true, isForMainFrame = false),
            request(CustomCardEvent.SCHEME, hasGesture = true, isRedirect = true)
        ).forEach { request -> assertTrue(client.shouldOverrideUrlLoading(webView, request)) }
        verifyNothingLeavesCard()
    }

    private fun verifyNothingLeavesCard() {
        verify(exactly = 0) { onLinkTapped(any(), any()) }
        verify(exactly = 0) { onCardEvent(any()) }
    }

    private fun request(
        scheme: String?,
        hasGesture: Boolean,
        isRedirect: Boolean = false,
        isForMainFrame: Boolean = true,
        host: String = "example.com"
    ): WebResourceRequest {
        val uri: Uri = mockk {
            every { this@mockk.scheme } returns scheme
            every { this@mockk.host } returns host
        }
        return mockk {
            every { url } returns uri
            every { hasGesture() } returns hasGesture
            every { this@mockk.isRedirect } returns isRedirect
            every { this@mockk.isForMainFrame } returns isForMainFrame
        }
    }
}
