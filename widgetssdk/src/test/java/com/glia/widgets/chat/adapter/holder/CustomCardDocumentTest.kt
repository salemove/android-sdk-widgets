package com.glia.widgets.chat.adapter.holder

import com.glia.widgets.helper.Logger
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomCardDocumentTest {

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
    }

    @Test
    fun `response serves the latest HTML unchanged as UTF-8`() {
        val document = CustomCardDocument(emptyList())

        listOf("<p>first</p>", "<!--a--><script></script><!DOCTYPE html><p>é 你 😀</p>").forEach { html ->
            document.html = html
            val response = document.response()

            assertEquals(html, response.data.readBytes().toString(Charsets.UTF_8))
            assertEquals("text/html", response.mimeType)
            assertEquals("UTF-8", response.encoding)
            assertEquals(200, response.statusCode)
        }
    }

    @Test
    fun `headers allow only inline content by default`() {
        assertEquals(headers(images = "data:", connections = "()"), headersFor(emptyList()))
    }

    @Test
    fun `headers open images and requests for allowed hosts only`() {
        val origins = "https://images.example.com https://api.example.com"

        assertEquals(
            headers(
                images = "data: $origins",
                requests = " connect-src $origins;",
                connections = "(\"https://images.example.com\" \"https://api.example.com\"); redirects=allow"
            ),
            headersFor(listOf("images.example.com", "API.example.com"))
        )
    }

    @Test
    fun `headers ignore values that are not plain host names`() {
        val invalidHosts = listOf(
            "", " ", "*", "*.example.com", "https://example.com", "example.com/path", "example.com:8080",
            "example.com; script-src *", "example.com *", "example.com\n", "'self'", "\"); webrtc=allow",
            ".example.com", "example.com.", "-example.com", "example-.com", "exämple.com"
        )

        assertEquals(headersFor(emptyList()), headersFor(invalidHosts))
        assertEquals(headersFor(listOf("example.com")), headersFor(invalidHosts + "example.com"))
    }

    private fun headersFor(allowedHosts: List<String>): Map<String, String> =
        CustomCardDocument(allowedHosts).response().responseHeaders

    private fun headers(images: String, connections: String, requests: String = ""): Map<String, String> = mapOf(
        "Content-Security-Policy" to "default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; " +
            "img-src $images;$requests form-action 'none'; " +
            "sandbox allow-scripts allow-forms allow-popups allow-top-navigation-by-user-activation",
        "Connection-Allowlist" to connections
    )
}
