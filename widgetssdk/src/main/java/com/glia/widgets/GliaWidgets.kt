package com.glia.widgets

import com.glia.androidsdk.GliaException
import com.glia.androidsdk.RequestCallback
import com.glia.telemetry_lib.GliaLogger
import com.glia.telemetry_lib.SdkType
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.callbacks.OnResult
import com.glia.widgets.chat.adapter.CustomCardAdapter
import com.glia.widgets.chat.adapter.WebViewCardAdapter
import com.glia.widgets.callvisualizer.CallVisualizer
import com.glia.widgets.di.Dependencies
import com.glia.widgets.di.Dependencies.callVisualizerManager
import com.glia.widgets.di.Dependencies.configurationManager
import com.glia.widgets.di.Dependencies.destroyControllersAndResetEngagementData
import com.glia.widgets.di.Dependencies.engagementLauncher
import com.glia.widgets.di.Dependencies.entryWidget
import com.glia.widgets.di.Dependencies.getAuthenticationManager
import com.glia.widgets.di.Dependencies.gliaCore
import com.glia.widgets.di.Dependencies.lifecycleEvents
import com.glia.widgets.di.Dependencies.liveObservation
import com.glia.widgets.di.Dependencies.pushNotifications
import com.glia.widgets.di.Dependencies.repositoryFactory
import com.glia.widgets.di.Dependencies.secureConversations
import com.glia.widgets.di.Dependencies.useCaseFactory
import com.glia.widgets.entrywidget.EntryWidget
import com.glia.widgets.fcm.PushNotifications
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.runIntegratorCallback
import com.glia.widgets.launcher.EngagementLauncher
import com.glia.widgets.lifecycle.OnLifecycleEvent
import com.glia.widgets.liveobservation.LiveObservation
import com.glia.widgets.queue.Queue
import com.glia.widgets.queue.toWidgetsType
import com.glia.widgets.secureconversations.SecureConversations
import com.glia.widgets.visitor.VisitorInfo
import com.glia.widgets.visitor.VisitorInfoUpdateRequest
import io.reactivex.rxjava3.exceptions.UndeliverableException
import io.reactivex.rxjava3.plugins.RxJavaPlugins
import java.io.IOException
import java.util.function.Consumer

/**
 * This class is a starting point for integration with Glia Widgets SDK
 */
object GliaWidgets {
    internal const val TAG = "GliaWidgets"

    /**
     * Build-time version of Glia Widgets SDK
     */
    @JvmStatic
    val widgetsSdkVersion: String
        get() {
            GliaLogger.logMethodUse(GliaWidgets::class, "widgetsSdkVersion")
            return BuildConfig.GLIA_WIDGETS_SDK_VERSION
        }

    /**
     * Build-time version of Glia Core SDK that is used by Glia Widgets SDK
     */
    @JvmStatic
    val widgetsCoreSdkVersion: String
        get() {
            GliaLogger.logMethodUse(GliaWidgets::class, "widgetsCoreSdkVersion")
            return BuildConfig.GLIA_CORE_SDK_VERSION
        }

    private var _customCardAdapter: CustomCardAdapter? = WebViewCardAdapter()

    /**
     * CallVisualizer manager that provides controls related to the [CallVisualizer] module.
     */
    @JvmStatic
    fun getCallVisualizer(): CallVisualizer {
        GliaLogger.logMethodUse(GliaWidgets::class, "getCallVisualizer")
        return callVisualizerManager
    }

    /**
     * Current instance of [CustomCardAdapter].
     *
     * By default Glia SDK uses [WebViewCardAdapter].
     *
     * @see CustomCardAdapter
     * @see WebViewCardAdapter
     */
    @JvmStatic
    fun setCustomCardAdapter(adapter: CustomCardAdapter?) {
        GliaLogger.logMethodUse(GliaWidgets::class, "setCustomCardAdapter")
        _customCardAdapter = adapter
    }

    /**
     * Allows configuring custom response cards rendering based on metadata by setting a
     * custom implementation of [CustomCardAdapter].
     *
     * By default Glia SDK uses [WebViewCardAdapter].
     *
     * Set this to an instance of [CustomCardAdapter] for a custom implementation,
     * or `null` to use the default Glia message implementation without custom cards.
     *
     * @see CustomCardAdapter
     * @see WebViewCardAdapter
     */
    @JvmStatic
    fun getCustomCardAdapter(): CustomCardAdapter? {
        GliaLogger.logMethodUse(GliaWidgets::class, "getCustomCardAdapter")
        return _customCardAdapter
    }

    /**
     * Initializes the Glia Widgets SDK using [GliaWidgetsConfig].
     *
     * Initialization completes asynchronously. Exactly one of the callbacks is invoked when it
     * finishes: [onComplete] when the SDK is ready to use, or [onError] when initialization
     * fails. Both callbacks may be invoked on a background thread. Initialization failures are
     * reported only through [onError] - this method does not throw.
     *
     * @param gliaWidgetsConfig Glia configuration
     * @param onComplete callback invoked when initialization has finished and the SDK is ready to use
     * @param onError callback invoked when initialization fails.
     * Provides a [GliaWidgetsException] that may have one of the following causes:
     * - [GliaWidgetsException.Cause.INVALID_INPUT] - misconfiguration, invalid credentials,
     * or the SDK is already initialized or initialization is already in progress
     * - [GliaWidgetsException.Cause.AUTHENTICATION_ERROR] - invalid site credentials
     * - [GliaWidgetsException.Cause.NETWORK_TIMEOUT] - initialization did not complete due to connection issues
     * - [GliaWidgetsException.Cause.INTERNAL_ERROR] - unexpected internal error
     */
    @JvmStatic
    @Synchronized
    fun init(gliaWidgetsConfig: GliaWidgetsConfig, onComplete: OnComplete, onError: OnError) {
        GliaLogger.logMethodUse(GliaWidgets::class, "init", "onComplete", "onError")
        Dependencies.onSdkInit(gliaWidgetsConfig, onComplete, onError)
    }

    /**
     * Checks the result of Glia Widgets SDK initialization
     *
     * @return `true` once initialization triggered by [GliaWidgets.init] with callbacks has
     * completed successfully. When the deprecated [GliaWidgets.init] overload without callbacks
     * is used, returns `true` as soon as that method returns, even though full initialization
     * is not guaranteed yet.
     * @see GliaWidgets.init
     * @see GliaWidgets.isInitializationInProgress
     */
    @JvmStatic
    fun isInitialized(): Boolean {
        GliaLogger.logMethodUse(GliaWidgets::class, "isInitialized")
        return gliaCore.isInitialized
    }

    /**
     * Checks whether Glia Widgets SDK initialization is currently in progress
     *
     * @return `true` from the moment [GliaWidgets.init] is called until initialization completes or fails.
     * @see GliaWidgets.init
     * @see GliaWidgets.isInitialized
     */
    @JvmStatic
    fun isInitializationInProgress(): Boolean {
        GliaLogger.logMethodUse(GliaWidgets::class, "isInitializationInProgress")
        return gliaCore.isInitializationInProgress
    }

    /**
     * Fetches all queues and their information for the current site.
     *
     * @param onResult Callback invoked when the queues are successfully retrieved.
     *                  Provides a collection of [Queue] objects or `null` if no queues are available.
     * @param onError Callback invoked when an error occurs during the retrieval process.
     *                Provides a [GliaWidgetsException] describing the error.
     */
    @JvmStatic
    fun getQueues(onResult: OnResult<Collection<Queue>>, onError: OnError? = null) {
        GliaLogger.logMethodUse(GliaWidgets::class, "getQueues")
        gliaCore().getQueues(
            onResult = { queues ->
                runIntegratorCallback { onResult.onResult(queues.toWidgetsType()) }
            },
            onError = {
                runIntegratorCallback { onError?.onError(it.toWidgetsType("Failed to get queues")) }
            }
        )
    }

    /**
     * Retrieves an instance of [EngagementLauncher].
     *
     * @param queueId The ID of the queue to use for the engagement launcher.
     * When null, invalid or not one of the site's queues, the site's default queue is used.
     * With several default queues, the one with the lowest ID is used.
     * @return An instance of [EngagementLauncher].
     * @throws GliaWidgetsException with the [GliaWidgetsException.Cause.INVALID_INPUT] if the SDK is not initialized.
     */
    @Synchronized
    @JvmStatic
    @JvmOverloads
    fun getEngagementLauncher(queueId: String? = null): EngagementLauncher {
        GliaLogger.logMethodUse(GliaWidgets::class, "getEngagementLauncher")
        Logger.i(TAG, "Returning an Engagement Launcher")
        try {
            setupQueueId(queueId)
            return engagementLauncher
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Retrieves an instance of [EntryWidget].
     *
     * Before the SDK is initialized, the widget shows that the SDK is not initialized instead of the engagement options.
     *
     * @param queueId The ID of the queue to use for the entry widget.
     * When null, invalid or not one of the site's queues, the site's default queue is used.
     * With several default queues, the one with the lowest ID is used.
     * @return An instance of [EntryWidget].
     */
    @Synchronized
    @JvmStatic
    @JvmOverloads
    fun getEntryWidget(queueId: String? = null): EntryWidget {
        GliaLogger.logMethodUse(GliaWidgets::class, "getEntryWidget")
        if (!gliaCore().isInitialized) {
            Logger.e(TAG, "Attempt to get EntryWidget before SDK initialization")
        }

        configurationManager.setQueueId(queueId)
        return entryWidget
    }

    /**
     * Fetches the visitor's information
     *
     * @param onResult Callback invoked when the visitor information is successfully retrieved.
     *                  Provides the retrieved [VisitorInfo] or `null` if no information is available.
     * @param onError Callback invoked when an error occurs during the retrieval process.
     *                Provides a [GliaWidgetsException] describing the error.
     */
    @JvmStatic
    fun getVisitorInfo(onResult: OnResult<VisitorInfo>, onError: OnError? = null) {
        GliaLogger.logMethodUse(GliaWidgets::class, "getVisitorInfo")
        val callback =
            RequestCallback { visitorInfo: com.glia.androidsdk.visitor.VisitorInfo?,
                              error: GliaException? ->
                if (error != null || visitorInfo == null) {
                    runIntegratorCallback { onError?.onError(error.toWidgetsType("Failed to get visitor info")) }
                } else {
                    runIntegratorCallback { onResult.onResult(VisitorInfo(visitorInfo)) }
                }
            }

        try {
            gliaCore().getVisitorInfo(callback)
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Updates the visitor's information
     *
     * @param visitorInfoUpdateRequest The request containing the updated visitor information.
     * @param onComplete Callback invoked when the update operation is successfully completed.
     * @param onError Callback invoked when an error occurs during the update operation.
     *                Provides a [GliaWidgetsException] describing the error.
     */
    @JvmStatic
    fun updateVisitorInfo(visitorInfoUpdateRequest: VisitorInfoUpdateRequest, onComplete: OnComplete, onError: OnError) {
        GliaLogger.logMethodUse(GliaWidgets::class, "updateVisitorInfo")
        val updateCallback =
            Consumer { error: GliaException? ->
                if (error == null) {
                    runIntegratorCallback { onComplete.onComplete() }
                } else {
                    runIntegratorCallback { onError.onError(error.toWidgetsType()) }
                }
            }
        gliaCore().updateVisitorInfo(visitorInfoUpdateRequest.toCoreType(), updateCallback)
    }

    /**
     * Clears everything the SDK knows about the current visitor and starts over with a new anonymous one.
     *
     * Leaves the queue or ends the ongoing engagement without a survey, closes all open SDK screens, clears
     * unsent messages and attachments, de-authenticates the visitor, unsubscribes them from Secure
     * Conversations push notifications and clears the visitor session. Steps that need the network are
     * best-effort: without a connection they are only logged, the visitor is still de-authenticated and
     * cleared locally, and a new anonymous visitor is created once the network is back. Does nothing if the
     * SDK is not initialized. Has no callback and never throws.
     */
    @JvmStatic
    fun clearVisitorData() {
        GliaLogger.logMethodUse(GliaWidgets::class, "clearVisitorData")
        if (!gliaCore().isInitialized) {
            Logger.w(TAG, "Attempt to clear visitor data before SDK initialization")
            return
        }
        Logger.i(TAG, "Clear visitor data")
        // Local state goes first and does not depend on the network, so the visitor's data is gone
        // from Widgets whatever Core manages to do. Core ends the engagement and unsubscribes pushes.
        destroyControllersAndResetEngagementData()
        repositoryFactory.secureConversationsRepository.unsubscribeAndResetData()
        gliaCore().clearVisitorSession(stopPushNotifications = true)
    }

    /**
     * Clears visitor session
     * @throws GliaWidgetsException with [GliaWidgetsException.Cause]
     */
    @Deprecated("Use clearVisitorData()", ReplaceWith("GliaWidgets.clearVisitorData()"))
    @JvmStatic
    fun clearVisitorSession() {
        GliaLogger.logDeprecatedApiUse(SdkType.WIDGETS_SDK, GliaWidgets::class, "clearVisitorSession")
        Logger.i(TAG, "Clear visitor session")
        try {
            destroyControllersAndResetEngagementData()

            //Here we reset the secure conversations repository to clear the data,
            // because the visitor session is cleared(de-authenticated)
            //and we don't need secure conversations data for un-authenticated visitors.
            repositoryFactory.secureConversationsRepository.unsubscribeAndResetData()

            gliaCore().clearVisitorSession(stopPushNotifications = false)
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Ends active engagement
     *
     *
     * Ends active engagement if existing and closes Widgets SDK UI (includes bubble).
     * @throws GliaWidgetsException with [GliaWidgetsException.Cause]
     */
    @JvmStatic
    fun endEngagement() {
        GliaLogger.logMethodUse(GliaWidgets::class, "endEngagement")
        Logger.i(TAG, "End engagement by integrator")
        try {
            useCaseFactory.endEngagementUseCase.silently()
            // Here we destroy controllers to not keep queueing state for authenticated chat when it is minimized
            Dependencies.destroyControllers()
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Creates `Authentication` instance for a given JWT token.
     *
     * @param behavior authentication behavior
     * @return `Authentication` object or throws [GliaWidgetsException] if error happened.
     * Exception may have the following cause:
     * [GliaWidgetsException.Cause.INVALID_INPUT] - when SDK is not initialized
     */
    @JvmStatic
    fun getAuthentication(behavior: Authentication.Behavior): Authentication {
        GliaLogger.logMethodUse(GliaWidgets::class, "getAuthentication")
        try {
            return getAuthenticationManager(behavior)
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Creates `SecureConversations` instance for secure conversations.
     *
     * @return {@code SecureConversations} object or throws [GliaWidgetsException] if error happened.
     * Exception may have the following cause:
     * [GliaWidgetsException.Cause.INVALID_INPUT] - when SDK is not initialized
     */
    @Suppress("unused")
    @JvmStatic
    fun getSecureConversations(): SecureConversations {
        GliaLogger.logMethodUse(GliaWidgets::class, "getSecureConversations")
        try {
            return secureConversations
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Handles Live Observation
     *
     * @return {@code LiveObservation} object or throws [GliaWidgetsException] if error happened.
     * Exception may have the following cause:
     * [GliaWidgetsException.Cause.INVALID_INPUT] - when SDK is not initialized or initialization failed.
     */
    @Suppress("unused")
    @JvmStatic
    fun getLiveObservation(): LiveObservation {
        GliaLogger.logMethodUse(GliaWidgets::class, "getLiveObservation")
        try {
            return liveObservation
        } catch (gliaException: GliaException) {
            throw gliaException.toWidgetsType()
        }
    }

    /**
     * Handles FCM tokens and push messages.
     *
     * @return [PushNotifications]
     */
    @JvmStatic
    fun getPushNotifications(): PushNotifications {
        GliaLogger.logMethodUse(GliaWidgets::class, "getPushNotifications")
        return pushNotifications
    }

    /**
     * Subscribes to Widgets SDK lifecycle events.
     *
     * @param listener [OnLifecycleEvent] callback that will be invoked for lifecycle events.
     *
     * Note: Ensure to unsubscribe using [unsubscribeFromEvents] when updates are no longer needed
     * to avoid memory leaks or unnecessary updates.
     */
    @JvmStatic
    fun subscribeToEvents(listener: OnLifecycleEvent) {
        GliaLogger.logMethodUse(GliaWidgets::class, "subscribeToEvents")
        lifecycleEvents.subscribe(listener)
    }

    /**
     * Unsubscribes from Widgets SDK lifecycle events.
     *
     * @param listener [OnLifecycleEvent] callback that was previously subscribed via [subscribeToEvents].
     */
    @JvmStatic
    fun unsubscribeFromEvents(listener: OnLifecycleEvent) {
        GliaLogger.logMethodUse(GliaWidgets::class, "unsubscribeFromEvents")
        lifecycleEvents.unsubscribe(listener)
    }

    private fun setupQueueId(queueId: String?) {
        gliaCore().ensureInitialized()

        configurationManager.setQueueId(queueId)
    }

    // More info about global Rx error handler:
    // https://github.com/ReactiveX/RxJava/wiki/What's-different-in-2.0#error-handling
    internal fun setupRxErrorHandler() {
        // Check if RxJava error handler is already set
        if (RxJavaPlugins.getErrorHandler() != null) {
            // RxJava error handler is already set by the application
            return
        }

        RxJavaPlugins.setErrorHandler { throwable: Throwable ->
            val error = (throwable as? UndeliverableException)?.cause ?: throwable
            when (error) {
                is IOException, is InterruptedException -> {
                    // Ignored: network issues or interruptions
                }

                is NullPointerException, is IllegalArgumentException -> {
                    // Application bug
                    throwUncaughtException(error)
                }

                is IllegalStateException -> {
                    // RxJava or custom operator bug
                    throwUncaughtException(error)
                }

                else -> {
                    // Log other undeliverable exceptions
                    logUndeliverableException(error)
                }
            }
        }
    }

    private fun throwUncaughtException(e: Throwable) {
        val handler = Thread.currentThread().uncaughtExceptionHandler
        handler?.uncaughtException(Thread.currentThread(), e)
    }

    private fun logUndeliverableException(e: Throwable?) {
        var message: String? = "Exception message: "
        if (e != null) message += e.message
        Logger.e(
            "RxErrorHandler",
            "Undeliverable exception received, not sure what to do. $message"
        )
    }
}
