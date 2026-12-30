package com.glia.widgets.chat.adapter.holder

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CustomCardEventTest {

    @Test
    fun `script navigates to the URLs that parse reads`() {
        assertEquals(
            "<script type=\"text/javascript\">var Glia={" +
                "response:function(text,value){" +
                "location.href='glia-card:response/'+encodeURIComponent(text)+'/'+encodeURIComponent(value);}," +
                "action:function(action){location.href='glia-card:action/'+encodeURIComponent(action);}};" +
                "function sendResponse(text, value){Glia.response(text, value);}" +
                "function callMobileAction(action){Glia.action(action);}</script>",
            CustomCardEvent.SCRIPT
        )
    }

    @Test
    fun `response keeps special characters`() {
        assertEquals(
            CustomCardEvent.Response("Yes & no/é #?% 你", "a/b"),
            parse("response/Yes%20%26%20no%2F%C3%A9%20%23%3F%25%20%E4%BD%A0/a%2Fb")
        )
    }

    @Test
    fun `response keeps empty arguments`() {
        assertEquals(CustomCardEvent.Response("", ""), parse("response//"))
    }

    @Test
    fun `action is read`() {
        assertEquals(CustomCardEvent.Action("myapp://open?id=1"), parse("action/myapp%3A%2F%2Fopen%3Fid%3D1"))
    }

    @Test
    fun `malformed events are ignored`() {
        listOf(
            "", "text", "/", "response", "response/text", "response/text/value/extra", "action", "action/a/b", "other/text"
        ).forEach { event -> assertNull(event, parse(event)) }
    }

    private fun parse(event: String): CustomCardEvent? = CustomCardEvent.parse(Uri.parse("glia-card:$event"))
}
