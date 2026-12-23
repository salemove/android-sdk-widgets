package com.glia.widgets.chat.adapter.holder

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebView
import com.glia.widgets.R
import com.glia.widgets.chat.adapter.CustomCardMessage
import com.glia.widgets.di.Dependencies
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG
import org.json.JSONException

/**
 * The implementation of [CustomCardViewHolder] allows displaying the card message as a WebView.
 * <p>
 * It can render HTML content if the [CustomCardMessage.metadata] has an HTML body with the `html` key.
 * <p>
 * <b>Metadata example:</b>
 * <pre>{@code
 * { "html": "
 *     <style>button {padding: 8px 16px;}p {color: green;}<\/style>
 *     <p>Lorem ipsum dolor sit amet<\/p>
 *     <p>
 *         <button
 *              type=\"button\"
 *              onClick=\"sendResponse('Cancel', 'response_cancel')\">
 *              Cancel
 *         <\/button>
 *         <button
 *              type=\"button\"
 *              onClick=\"sendResponse('OK', 'response_ok')\">
 *              OK
 *         <\/button>
 *     <\/p>
 * " }
 * }<pre/>
 * <p>
 * The card leaves the app only when the visitor taps an `http`, `https`, `tel` or `mailto` link.
 * Script-initiated navigation, iframes other than `about:srcdoc`, and form submissions are blocked.
 * <p>
 * Only inline scripts, inline styles and `data:` images work. Everything else is blocked, `data:` fonts and `eval` too.
 * Pass `allowedHosts` to let cards load images from your own hosts and send requests to them.
 * Card script can send anything the visitor enters in the card to an allowed host, so allow only hosts that you control.
 * <p>
 * Android System WebView older than 152 cannot block WebRTC, `preconnect` and `dns-prefetch`. There, card script
 * can still send data to any host that way.
 * @param parent the view group the card is added to.
 * @param allowedHosts exact host names, for example `images.example.com`. They are reached over HTTPS on the default
 * port only. Subdomains are not included. Values with a scheme, port, path or wildcard are ignored.
 * @see CustomCardViewHolder
</pre> */
class WebViewViewHolder @SuppressLint("SetJavaScriptEnabled") @JvmOverloads constructor(
    parent: ViewGroup,
    allowedHosts: List<String> = emptyList()
) : CustomCardViewHolder(
    LayoutInflater.from(parent.context).inflate(R.layout.web_view_layout, parent, false)
) {
    private val cardClient: CustomCardWebViewClient =
        CustomCardWebViewClient(CustomCardDocument(allowedHosts), ::openTappedLink)
    private val webView: WebView = itemView.findViewById(R.id.web_view)
    private var responseCallback: ResponseCallback? = null
    private var mobileActionCallback: MobileActionCallback? = null

    init {
        val webViewSettings = webView.settings
        webViewSettings.javaScriptEnabled = true
        webViewSettings.allowFileAccess = false
        webViewSettings.allowContentAccess = false
        webViewSettings.javaScriptCanOpenWindowsAutomatically = false
        webViewSettings.setSupportMultipleWindows(false)
        webView.addJavascriptInterface(JavaScriptInterface(), "Glia")
        webView.webViewClient = cardClient
    }

    private fun openTappedLink(context: Context, uri: Uri) {
        Dependencies.activityLauncher.launchUri(context, uri) {
            Logger.w(TAG, "No app to open the tapped custom card link", mapOf("scheme" to (uri.scheme ?: "none")))
        }
    }

    /**
     * Register a callback to be invoked when
     * the JS method `callMobileAction(String)` called inside WebView message.
     * @param mobileActionCallback the callback that will run
     */
    fun setMobileActionCallback(mobileActionCallback: MobileActionCallback?) {
        this.mobileActionCallback = mobileActionCallback
    }

    /**
     * @see CustomCardViewHolder.bind
     */
    override fun bind(message: CustomCardMessage, callback: ResponseCallback) {
        responseCallback = callback

        val metadata = message.metadata
        if (metadata != null) {
            try {
                cardClient.load(webView, metadata.getString(METADATA_KEY) + JS_SCRIPT)
            } catch (e: JSONException) {
                e.printStackTrace()
            }
        }
    }

    private inner class JavaScriptInterface {
        @JavascriptInterface
        fun response(text: String, value: String) {
            responseCallback?.sendResponse(text, value)
        }

        @JavascriptInterface
        fun action(action: String) {
            mobileActionCallback?.onMobileAction(action)
        }
    }

    /**
     * Allows sending the action from a custom card.
     */
    fun interface MobileActionCallback {
        /**
         * @param action the value of an action.
         */
        fun onMobileAction(action: String)
    }

    /**
     * Companion object containing constants and utility methods for WebViewViewHolder.
     * Provides metadata keys and helper functions to determine
     * if a message can be displayed using a WebView.
     */
    companion object {
        private const val METADATA_KEY = "html"
        private const val JS_SCRIPT = "<script type=\"text/javascript\">" +
            "function sendResponse(text, value){Glia.response(text, value);}" +
            "function callMobileAction(action){Glia.action(action);}" +
            "</script>"

        /**
         * Allows checking if the message can be displayed using [WebViewViewHolder].
         * @param message the chat message with metadata.
         * @return true if the message metadata has the `html` key.
         */
        fun isWebViewType(message: CustomCardMessage): Boolean {
            val metadata = message.metadata
            if (metadata == null || metadata.length() == 0) {
                return false
            }
            return metadata.has(METADATA_KEY)
        }
    }
}
