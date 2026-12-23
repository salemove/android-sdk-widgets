package com.glia.widgets.chat.adapter.holder

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomCardDocumentTest {

    @Test
    fun `response serves the latest HTML unchanged as UTF-8`() {
        val document = CustomCardDocument()

        listOf("<p>first</p>", "<!--a--><script></script><!DOCTYPE html><p>é 你 😀</p>").forEach { html ->
            document.html = html
            val response = document.response()

            assertEquals(html, response.data.readBytes().toString(Charsets.UTF_8))
            assertEquals("text/html", response.mimeType)
            assertEquals("UTF-8", response.encoding)
            assertEquals(200, response.statusCode)
            assertEquals(
                mapOf(
                    "Content-Security-Policy" to "frame-src 'none'; form-action 'none'; " +
                        "sandbox allow-scripts allow-forms allow-popups allow-top-navigation-by-user-activation"
                ),
                response.responseHeaders
            )
        }
    }
}
