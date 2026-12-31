package com.glia.widgets.helper

import android.util.Log
import androidx.annotation.VisibleForTesting
import com.glia.androidsdk.LogLevel
import com.glia.androidsdk.LoggingAdapter
import com.glia.telemetry_lib.SecretScrubber
import com.glia.widgets.BuildConfig

/**
 * Every message, metadata value and throwable is scrubbed with [SecretScrubber] before it reaches
 * logcat or a [LoggingAdapter]. The adapters come from Core, which scrubs only its own logger.
 */
internal object Logger {

    const val SITE_ID_KEY: String = "site_id"
    private const val DEPRECATED_METHOD_CALL_LOG_MESSAGE = "Deprecated method usage: "
    private const val DEPRECATED_CLASS_CALL_LOG_MESSAGE = "Deprecated class usage: "
    internal const val TAG_PREFIX: String = "Glia Widgets: "

    private val loggingAdapters: MutableList<LoggingAdapter> = mutableListOf()
    private val globalMetadata: MutableMap<String, String> = mutableMapOf()
    private var isDebug: Boolean = BuildConfig.DEBUG

    private val setOfUsedDeprecatedFunctions: MutableSet<String> = mutableSetOf()
    private val setOfUsedDeprecatedClasses: MutableSet<String> = mutableSetOf()

    @Suppress("unused")
    @JvmStatic
    fun addAdapter(loggingAdapter: LoggingAdapter) {
        loggingAdapters.add(loggingAdapter)
    }

    @VisibleForTesting
    fun removeAdapter(loggingAdapter: LoggingAdapter) {
        loggingAdapters.remove(loggingAdapter)
    }

    @VisibleForTesting
    fun setIsDebug(isDebug: Boolean) {
        this.isDebug = isDebug
    }

    @JvmStatic
    fun d(tag: String, message: String) {
        log(LogLevel.DEBUG, tag, message, null)
    }

    @JvmStatic
    fun d(tag: String, message: String, metadata: Map<String, String>? = null) {
        log(LogLevel.DEBUG, tag, message, metadata)
    }

    @JvmStatic
    fun i(tag: String, message: String) {
        log(LogLevel.INFO, tag, message, null)
    }

    @JvmStatic
    fun i(tag: String, message: String, metadata: Map<String, String>? = null) {
        log(LogLevel.INFO, tag, message, metadata)
    }

    @JvmStatic
    fun w(tag: String, message: String) {
        log(LogLevel.WARN, tag, message, null)
    }

    @JvmStatic
    fun w(tag: String, message: String, metadata: Map<String, String>? = null) {
        log(LogLevel.WARN, tag, message, metadata)
    }

    @JvmStatic
    fun e(tag: String, message: String) {
        logError(tag, message, null, null)
    }

    @JvmStatic
    fun e(tag: String, message: String, throwable: Throwable?) {
        logError(tag, message, throwable, null)
    }

    @JvmStatic
    fun e(tag: String, message: String, throwable: Throwable?, metadata: Map<String, String>? = null) {
        logError(tag, message, throwable, metadata)
    }

    @JvmStatic
    fun logDeprecatedMethodUse(tag: String, methodName: String) {
        logDeprecatedUse(tag, DEPRECATED_METHOD_CALL_LOG_MESSAGE + methodName, setOfUsedDeprecatedFunctions)
    }

    @JvmStatic
    fun logDeprecatedClassUse(tag: String) {
        logDeprecatedUse(tag, DEPRECATED_CLASS_CALL_LOG_MESSAGE + tag, setOfUsedDeprecatedClasses)
    }

    @JvmStatic
    @Synchronized
    fun addGlobalMetadata(metadata: Map<String, String>) {
        globalMetadata.putAll(metadata)
    }

    @Synchronized
    fun removeGlobalMetadata(metaKey: String) {
        globalMetadata.remove(metaKey)
    }

    private fun log(level: LogLevel, tag: String, message: String, metadata: Map<String, String>?) {
        val prefixedTag = TAG_PREFIX + tag
        val scrubbedMessage = SecretScrubber.scrub(message)
        if (isDebug) {
            when (level) {
                LogLevel.DEBUG -> Log.d(prefixedTag, scrubbedMessage)
                LogLevel.INFO -> Log.i(prefixedTag, scrubbedMessage)
                LogLevel.WARN -> Log.w(prefixedTag, scrubbedMessage)
                LogLevel.ERROR -> Log.e(prefixedTag, scrubbedMessage)
            }
            // Normally, Widgets DEBUG build uses Core SDK with RELEASE build variant.
            // Hence, Core will add ClientLoggerAdapter to loggingAdapters.
            // Return to avoid sending logs to ClientLoggerAdapter for Widgets DEBUG build.
            return
        }

        val scrubbedMetadata = scrubbedGlobalMeta(metadata)
        loggingAdapters.forEach { it.log(level, prefixedTag, scrubbedMessage, scrubbedMetadata) }
    }

    private fun logError(tag: String, message: String, throwable: Throwable?, metadata: Map<String, String>?) {
        val prefixedTag = TAG_PREFIX + tag
        val scrubbedMessage = SecretScrubber.scrub(message)
        val scrubbedThrowable = throwable?.let { SecretScrubber.scrub(it) }
        if (isDebug) {
            Log.e(prefixedTag, scrubbedMessage, scrubbedThrowable)
            // See log() for why debug builds stop here.
            return
        }

        val scrubbedMetadata = scrubbedGlobalMeta(metadata)
        loggingAdapters.forEach { it.error(prefixedTag, scrubbedMessage, scrubbedThrowable, scrubbedMetadata) }
    }

    private fun logDeprecatedUse(tag: String, message: String, alreadyLogged: MutableSet<String>) {
        val scrubbedMessage = SecretScrubber.scrub(message)

        if (!alreadyLogged.add(scrubbedMessage)) return // Log only once per session

        if (isDebug) {
            // Do not log this event to console for debug builds because we see them in IDE
            return
        }

        val scrubbedMetadata = scrubbedGlobalMeta(null)
        loggingAdapters.forEach { it.log(LogLevel.INFO, TAG_PREFIX + tag, scrubbedMessage, scrubbedMetadata) }
    }

    private fun scrubbedGlobalMeta(metadata: Map<String, String>?): Map<String, String> {
        val combinedMap: MutableMap<String, String> = HashMap()
        synchronized(this) {
            if (globalMetadata.isNotEmpty()) combinedMap.putAll(globalMetadata)
        }
        if (!metadata.isNullOrEmpty()) combinedMap.putAll(metadata)
        return SecretScrubber.scrub(combinedMap)
    }
}

/**
 * This extension allows us to use TAG in any Kotlin class
 *
 * P.S: Java classes still need TAG to be defined manually
 */
internal val Any.TAG: String
    get() {
        return if (javaClass.isAnonymousClass) {
            javaClass.name
        } else {
            javaClass.simpleName // returns "" if the underlying class is anonymous
        }
    }
