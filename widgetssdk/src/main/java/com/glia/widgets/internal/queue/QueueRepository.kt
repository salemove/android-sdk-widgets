package com.glia.widgets.internal.queue

import android.annotation.SuppressLint
import com.glia.androidsdk.GliaException
import com.glia.widgets.di.GliaCore
import com.glia.widgets.helper.DeviceMonitor
import com.glia.widgets.helper.DeviceState
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.NetworkState
import com.glia.widgets.helper.TAG
import com.glia.widgets.launcher.ConfigurationManager
import com.glia.widgets.queue.Queue
import com.glia.widgets.queue.toWidgetsType
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.processors.BehaviorProcessor
import java.util.Optional
import java.util.concurrent.TimeUnit
import java.util.function.Consumer
import com.glia.androidsdk.queuing.Queue as CoreSdkQueue

internal sealed interface QueuesState {
    fun queuesOrEmpty(): List<Queue> = when (this) {
        is Queues -> queues
        else -> emptyList()
    }

    data object Loading : QueuesState
    data object Empty : QueuesState
    data class Queues(val queues: List<Queue>) : QueuesState
    data class Error(val error: Throwable) : QueuesState
}

internal interface QueueRepository {
    val queuesState: Flowable<QueuesState>

    /** The ID of the resolved queue, or an empty [Optional] when no queue is resolved. */
    val relevantQueueId: Single<Optional<String>>
    fun initialize()
    fun fetchQueues()
}

internal class QueueRepositoryImpl(
    private val gliaCore: GliaCore,
    private val configurationManager: ConfigurationManager,
    deviceMonitor: DeviceMonitor
) : QueueRepository {

    private val isDeviceUnlockedAndConnected = Flowable.combineLatest(
        deviceMonitor.networkState,
        deviceMonitor.deviceState
    ) { networkState, deviceState ->
        // Check if the device is unlocked and connected to the internet
        networkState == NetworkState.CONNECTED && deviceState == DeviceState.USER_PRESENT
    }

    private val queueUpdateCallback: Consumer<CoreSdkQueue> = Consumer { updateQueues(it) }
    private val siteQueues: BehaviorProcessor<List<Queue>> = BehaviorProcessor.create()

    private val _queuesState: BehaviorProcessor<QueuesState> = BehaviorProcessor.create()
    override val queuesState = _queuesState.hide()
        .doOnSubscribe { fetchQueues() } // Try to fetch queues when the Entry Widget is requested
        .distinctUntilChanged()

    private val _relevantQueueId: Flowable<Optional<String>>
        get() = queuesState
            .filter { it !is QueuesState.Loading }
            .map { Optional.ofNullable(it.queuesOrEmpty().firstOrNull()?.id) }

    override val relevantQueueId: Single<Optional<String>>
        get() = _relevantQueueId.firstOrError()

    @SuppressLint("CheckResult")
    override fun initialize() {
        fetchQueues()

        // Fetch queues when the device is unlocked or connection is restored
        isDeviceUnlockedAndConnected
            .skip(1) // Skip the initial value
            .debounce(500, TimeUnit.MILLISECONDS) // Sometimes the `Connected` event is fired right after device is unlocked
            .filter { it }
            .subscribe {
                // We're forcing this update, because when there is no internet connection,
                // or the device is locked for a while, the queues won't update by the socket
                forceFetchQueues()
            }
    }

    override fun fetchQueues() {
        if (_queuesState.value is QueuesState.Loading) {
            // Already loading queues, no need to fetch again
            return
        }

        // Fetch queues only if they are not already fetched or there was an error
        if (siteQueues.value == null || _queuesState.value is Error) {
            forceFetchQueues()
        }
    }

    private fun forceFetchQueues() {
        if (gliaCore.isInitialized) {
            _queuesState.onNext(QueuesState.Loading)

            gliaCore.getQueues(::siteQueuesReceived, ::reportGetSiteQueuesError)
        }
    }

    private fun siteQueuesReceived(queues: Array<CoreSdkQueue>) {
        siteQueues.onNext(queues.map { it.toWidgetsType() })
        subscribeToQueues()
        subscribeToQueueUpdates()
    }

    private fun reportGetSiteQueuesError(exception: GliaException?) {
        val ex = exception ?: RuntimeException("Fetching queues failed: queues were null")
        Logger.e(TAG, "Setting up queues. Failed to get site queues.", ex)
        _queuesState.onNext(QueuesState.Error(ex))
    }

    @SuppressLint("CheckResult")
    private fun subscribeToQueueUpdates() {
        _relevantQueueId
            .filter { it.isPresent }
            .map { it.get() }
            .distinctUntilChanged()
            .subscribe { gliaCore.subscribeToQueueStateUpdates(it, {}, queueUpdateCallback) }
    }

    @SuppressLint("CheckResult")
    private fun subscribeToQueues() {
        Flowable.combineLatest(configurationManager.queueIdObservable, siteQueues, ::Pair)
            .distinctUntilChanged()
            .subscribe { (integratorQueueId, siteQueues) ->
                Logger.d(TAG, "Setting up queues. Site has ${siteQueues.count()} queues.")
                onQueuesReceived(integratorQueueId.orElse(null), siteQueues)
            }
    }

    private fun onQueuesReceived(queueId: String?, siteQueues: List<Queue>) {
        val matchedQueue = queueId?.let { id -> siteQueues.firstOrNull { it.id == id } }
        when {
            siteQueues.isEmpty() -> {
                Logger.w(TAG, "Setting up queues. Site has no queues.")
                _queuesState.onNext(QueuesState.Empty)
            }

            queueId == null -> {
                Logger.i(TAG, "Setting up queues. Integrator specified no queue.")
                setDefaultQueue(siteQueues)
            }

            matchedQueue == null -> {
                Logger.i(TAG, "Setting up queues. The queue provided by an integrator does not match any site queue.")
                setDefaultQueue(siteQueues)
            }

            else -> {
                Logger.i(TAG, "Setting up queues. The queue provided by an integrator matches a site queue.")
                _queuesState.onNext(QueuesState.Queues(listOf(matchedQueue)))
            }
        }
    }

    private fun setDefaultQueue(siteQueues: List<Queue>) {
        val defaultQueues = siteQueues.filter { it.isDefault == true }

        Logger.i(TAG, "Setting up queues. Using ${defaultQueues.count()} default queues.")
        // The backend does not guarantee an order for site queues, so pick by ID to keep the choice stable across refetches.
        val defaultQueue = defaultQueues.minByOrNull { it.id }
        if (defaultQueues.size > 1) {
            Logger.w(TAG, "Setting up queues. Site has several default queues, using the one with the lowest ID.")
        }
        if (defaultQueue == null) {
            _queuesState.onNext(QueuesState.Empty)
        } else {
            _queuesState.onNext(QueuesState.Queues(listOf(defaultQueue)))
        }
    }

    private fun updateQueues(coreSdkQueue: CoreSdkQueue) {
        val currentQueues = _queuesState.value
            ?.let { it as? QueuesState.Queues }
            ?.queues
            ?.toMutableList() ?: return

        val index = currentQueues.indexOfFirst { it.id == coreSdkQueue.id }.takeIf { it != -1 } ?: return

        val currentQueue = currentQueues[index]

        if (currentQueue.lastUpdatedMillis > coreSdkQueue.lastUpdatedMillis) {
            // Skip if the current queue is newer then the received one
            return
        }

        currentQueues[index] = currentQueue merge coreSdkQueue.toWidgetsType()

        _queuesState.onNext(QueuesState.Queues(currentQueues.toList()))
    }

}
