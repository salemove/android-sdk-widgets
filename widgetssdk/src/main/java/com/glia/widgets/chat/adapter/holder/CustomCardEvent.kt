package com.glia.widgets.chat.adapter.holder

import android.net.Uri

/**
 * Something the card tells the app: the visitor answered, or the app should run an action.
 *
 * Card script sends it by navigating to a [SCHEME] URL instead of using a `JavascriptInterface`. Only a navigation
 * tells the app whether the visitor caused it: the browser sets that flag, and card script cannot fake it.
 */
internal sealed interface CustomCardEvent {
    data class Response(val text: String, val value: String) : CustomCardEvent
    data class Action(val action: String) : CustomCardEvent

    companion object {
        const val SCHEME: String = "glia-card"
        private const val RESPONSE: String = "response"
        private const val ACTION: String = "action"

        /** Defines the functions cards call. [parse] reads the URLs they navigate to. */
        const val SCRIPT: String = "<script type=\"text/javascript\">" +
            "var Glia={" +
            "response:function(text,value){" +
            "location.href='$SCHEME:$RESPONSE/'+encodeURIComponent(text)+'/'+encodeURIComponent(value);}," +
            "action:function(action){location.href='$SCHEME:$ACTION/'+encodeURIComponent(action);}" +
            "};" +
            "function sendResponse(text, value){Glia.response(text, value);}" +
            "function callMobileAction(action){Glia.action(action);}" +
            "</script>"

        /** Returns null when card script built the URL itself and got it wrong. */
        fun parse(uri: Uri): CustomCardEvent? {
            val parts = uri.encodedSchemeSpecificPart.split("/").map(Uri::decode)

            return when {
                parts.size == 3 && parts[0] == RESPONSE -> Response(parts[1], parts[2])
                parts.size == 2 && parts[0] == ACTION -> Action(parts[1])
                else -> null
            }
        }
    }
}
