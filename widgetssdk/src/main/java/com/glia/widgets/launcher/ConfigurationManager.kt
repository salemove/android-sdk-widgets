package com.glia.widgets.launcher

import com.glia.widgets.GliaWidgets
import com.glia.widgets.GliaWidgetsConfig
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.processors.BehaviorProcessor
import java.util.Optional

internal interface ConfigurationManager {
    val enableBubbleOutsideApp: Boolean
    val enableBubbleInsideApp: Boolean
    val suppressPushNotificationsPermissionRequestDuringAuthentication: Boolean
    /**
     * The queue ID set by the integrator, or an empty [Optional] when none was given.
     * Emits nothing until [setQueueId] is called.
     */
    val queueIdObservable: Flowable<Optional<String>>
    val visitorContextAssetId: String?

    /**
     * Applies [GliaWidgetsConfig] from the [GliaWidgets.init] configuration step
     */
    fun applyConfiguration(config: GliaWidgetsConfig)

    /**
     * Sets the queue ID.
     * [queueId] The ID of the queue to use. When null, invalid or not one of the site's queues,
     * the site's default queue is used.
     */
    fun setQueueId(queueId: String?)

    /**
     * Sets the visitor context for the engagement.
     *
     * @param visitorContextAssetId a visitor context id from Glia Hub.
     */
    fun setVisitorContextAssetId(visitorContextAssetId: String)
}

internal class ConfigurationManagerImpl : ConfigurationManager {
    private var _enableBubbleOutsideApp: Boolean = true
    override val enableBubbleOutsideApp: Boolean
        get() = _enableBubbleOutsideApp

    private var _enableBubbleInsideApp: Boolean = true
    override val enableBubbleInsideApp: Boolean
        get() = _enableBubbleInsideApp

    private val _queueIdObservable: BehaviorProcessor<Optional<String>> = BehaviorProcessor.create()
    override val queueIdObservable: Flowable<Optional<String>> = _queueIdObservable.onBackpressureLatest()

    private var _visitorContextAssetId: String? = null
    override val visitorContextAssetId: String?
        get() = _visitorContextAssetId

    private var _suppressPushNotificationsPermissionRequestDuringAuthentication: Boolean = false
    override val suppressPushNotificationsPermissionRequestDuringAuthentication: Boolean
        get() = _suppressPushNotificationsPermissionRequestDuringAuthentication

    override fun applyConfiguration(config: GliaWidgetsConfig) {
        config.enableBubbleInsideApp?.also { _enableBubbleInsideApp = it }
        config.enableBubbleOutsideApp?.also { _enableBubbleOutsideApp = it }
        config.suppressPushNotificationsPermissionRequestDuringAuthentication?.also {
            _suppressPushNotificationsPermissionRequestDuringAuthentication = it
        }
    }

    override fun setQueueId(queueId: String?) {
        _queueIdObservable.onNext(Optional.ofNullable(queueId))
    }

    override fun setVisitorContextAssetId(visitorContextAssetId: String) {
        _visitorContextAssetId = visitorContextAssetId
    }
}
