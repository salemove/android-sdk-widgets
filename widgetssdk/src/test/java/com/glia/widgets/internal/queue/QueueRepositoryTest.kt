package com.glia.widgets.internal.queue

import android.assertCurrentValue
import com.glia.androidsdk.GliaException
import com.glia.androidsdk.queuing.QueueState
import com.glia.widgets.di.GliaCore
import com.glia.widgets.helper.DeviceMonitor
import com.glia.widgets.helper.DeviceState
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.NetworkState
import com.glia.widgets.launcher.ConfigurationManager
import com.glia.widgets.queue.toWidgetsType
import io.mockk.CapturingSlot
import io.mockk.clearMocks
import io.mockk.every
import io.mockk.mockkStatic
import io.mockk.mockk
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import io.reactivex.rxjava3.functions.Predicate
import io.reactivex.rxjava3.processors.BehaviorProcessor
import io.reactivex.rxjava3.processors.PublishProcessor
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Optional
import java.util.function.Consumer
import com.glia.androidsdk.queuing.Queue as CoreSdkQueue

class QueueRepositoryTest {

    private lateinit var gliaCore: GliaCore
    private lateinit var configurationManager: ConfigurationManager
    private lateinit var queueRepository: QueueRepository

    private lateinit var getQueuesSuccessCallbackSlot: MutableList<(Array<out CoreSdkQueue>) -> Unit>
    private lateinit var getQueuesErrorCallbackSlot: MutableList<(GliaException?) -> Unit>
    private lateinit var subscribeToQueueUpdatesCallbackSlot: CapturingSlot<Consumer<CoreSdkQueue>>
    private lateinit var deviceMonitor: DeviceMonitor

    private lateinit var networkStateProcessor: BehaviorProcessor<NetworkState>
    private lateinit var deviceStateProcessor: BehaviorProcessor<DeviceState>

    private val configurationQueueIdProcessor: PublishProcessor<Optional<String>> = PublishProcessor.create()

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
        gliaCore = mockk(relaxUnitFun = true)
        configurationManager = mockk {
            every { queueIdObservable } returns configurationQueueIdProcessor.hide()
        }
        getQueuesSuccessCallbackSlot = mutableListOf()
        getQueuesErrorCallbackSlot = mutableListOf()
        subscribeToQueueUpdatesCallbackSlot = slot()

        // Default values to check if the skip works
        networkStateProcessor = BehaviorProcessor.createDefault(NetworkState.CONNECTED)
        deviceStateProcessor = BehaviorProcessor.createDefault(DeviceState.USER_PRESENT)

        deviceMonitor = mockk(relaxUnitFun = true) {
            every { networkState } returns networkStateProcessor.hide()
            every { deviceState } returns deviceStateProcessor.hide()
        }

        queueRepository = QueueRepositoryImpl(gliaCore, configurationManager, deviceMonitor)

        verify(exactly = 0) { configurationManager.queueIdObservable }
        verify(exactly = 0) { gliaCore.getQueues(any(), any()) }
        verify(exactly = 0) { gliaCore.isInitialized }
    }

    @After
    fun tearDown() {
        unmockkStatic(Logger::class)
    }

    private fun pushIntegratorQueueId(queueId: String? = null) {
        configurationQueueIdProcessor.onNext(Optional.ofNullable(queueId))
    }

    private fun createQueue(
        id: String,
        isDefault: Boolean?,
        name: String = "defaultName",
        lastUpdatedMillis: Long = System.currentTimeMillis()
    ): CoreSdkQueue {
        val state = mockk<QueueState> {
            every { status } returns QueueState.Status.OPEN
            every { medias } returns emptyArray()
        }
        val queue = mockk<CoreSdkQueue>()
        every { queue.id } returns id
        every { queue.isDefault } returns isDefault
        every { queue.name } returns name
        every { queue.lastUpdatedMillis } returns lastUpdatedMillis
        every { queue.state } returns state
        return queue
    }

    private fun initialize() {
        every { gliaCore.isInitialized } returns true

        queueRepository.initialize()

        verify { gliaCore.isInitialized }
        verify { gliaCore.getQueues(capture(getQueuesSuccessCallbackSlot), capture(getQueuesErrorCallbackSlot)) }

        verify(exactly = 0) { configurationManager.queueIdObservable }
    }

    private fun pushSiteQueues(vararg queues: CoreSdkQueue) {
        getQueuesSuccessCallbackSlot.last().invoke(queues)
    }

    @Test
    fun `getQueues is not called when core not initialized`() {
        every { gliaCore.isInitialized } returns false

        queueRepository.initialize()

        verify(exactly = 0) { configurationManager.queueIdObservable }
        verify(exactly = 0) { gliaCore.getQueues(any(), any()) }
        verify { gliaCore.isInitialized }
    }

    @Test
    fun `getQueues will be called on subscription when core initialized`() {
        every { gliaCore.isInitialized } returns true

        queueRepository.relevantQueueId.test().assertNotComplete()
        verify { gliaCore.isInitialized }
        verify { gliaCore.getQueues(any(), any()) }

        verify(exactly = 0) { configurationManager.queueIdObservable }
    }

    @Test
    fun `getQueues will be called on initialization when core initialized`() {
        initialize()
    }

    @Test
    fun `fetchQueues will set Error state when fetching failed`() {
        initialize()

        val exception = GliaException("Fetching queues failed", GliaException.Cause.NETWORK_TIMEOUT)

        val subscriber = queueRepository.queuesState.test()

        verify { gliaCore.getQueues(capture(getQueuesSuccessCallbackSlot), capture(getQueuesErrorCallbackSlot)) }
        verify(exactly = 0) { configurationManager.queueIdObservable }
        subscriber.assertCurrentValue(QueuesState.Loading)

        getQueuesErrorCallbackSlot.last().invoke(exception)
        subscriber.assertCurrentValue(QueuesState.Error(exception))
    }

    @Test
    fun `fetchQueues will set Error state when queues are null`() {
        initialize()

        val subscriber = queueRepository.queuesState.test()

        verify { gliaCore.getQueues(capture(getQueuesSuccessCallbackSlot), capture(getQueuesErrorCallbackSlot)) }
        verify(exactly = 0) { configurationManager.queueIdObservable }
        subscriber.assertCurrentValue(QueuesState.Loading)

        getQueuesErrorCallbackSlot.last().invoke(null)
        subscriber.assertCurrentValue(Predicate { it is QueuesState.Error })
    }

    @Test
    fun `fetchQueues will subscribe to queues when response is not error`() {
        initialize()

        val exception = GliaException("Fetching queues failed", GliaException.Cause.NETWORK_TIMEOUT)

        val subscriber = queueRepository.queuesState.test()

        verify { gliaCore.getQueues(capture(getQueuesSuccessCallbackSlot), capture(getQueuesErrorCallbackSlot)) }
        verify(exactly = 0) { configurationManager.queueIdObservable }
        subscriber.assertCurrentValue(QueuesState.Loading)

        getQueuesErrorCallbackSlot.last().invoke(exception)
        subscriber.assertCurrentValue(QueuesState.Error(exception))

        queueRepository.fetchQueues()

        pushSiteQueues(createQueue("1", false))
        verify { configurationManager.queueIdObservable }
    }

    @Test
    fun `fetchQueues will be triggered when the app is unlocked and connected to the network`() {
        initialize()

        pushSiteQueues(createQueue("1", false))
        verify { configurationManager.queueIdObservable }

        clearMocks(
            gliaCore,
            answers = false,
            recordedCalls = true,
            childMocks = false,
            verificationMarks = true,
            exclusionRules = false
        ) //clear invocations to check if the first value is skipped

        networkStateProcessor.onNext(NetworkState.DISCONNECTED)
        verify(exactly = 0) { gliaCore.getQueues(any(), any()) }

        deviceStateProcessor.onNext(DeviceState.INTERACTIVE)
        verify(exactly = 0) { gliaCore.getQueues(any(), any()) }

        //Check for debounce
        (0..5).forEach { _ ->
            networkStateProcessor.onNext(NetworkState.CONNECTED)
            deviceStateProcessor.onNext(DeviceState.USER_PRESENT)
        }
        verify(timeout = 1000, exactly = 1) { gliaCore.getQueues(any(), any()) }
    }

    @Test
    fun `fetchQueues will skip fetch request when the state is Loading`() {
        initialize()
        val subscriber = queueRepository.queuesState.test()
        subscriber.assertCurrentValue(QueuesState.Loading)

        queueRepository.fetchQueues()
        queueRepository.fetchQueues()
        queueRepository.fetchQueues()
        subscriber.assertCurrentValue(QueuesState.Loading)

        verify(exactly = 1) { gliaCore.getQueues(any(), any()) }
    }

    @Test
    fun `onQueuesReceived will emit Empty state when site has no Queues`() {
        initialize()

        pushSiteQueues()
        pushIntegratorQueueId("1")
        verify { configurationManager.queueIdObservable }
        verify(exactly = 0) { gliaCore.subscribeToQueueStateUpdates(any(), any(), any()) }
        queueRepository.queuesState.test().assertCurrentValue(Predicate { it is QueuesState.Empty })
        queueRepository.relevantQueueId.test().assertValue(Optional.empty())
    }

    @Test
    fun `onQueuesReceived will select the integrator queue when it matches a site queue`() {
        val defaultQueue = createQueue("defaultQueue", true)
        val integratorQueueId = "integratorQueue"
        val integratorQueue = createQueue(integratorQueueId, false)
        initialize()

        pushSiteQueues(defaultQueue, integratorQueue)
        pushIntegratorQueueId(integratorQueueId)

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(integratorQueue.toWidgetsType())))
        queueRepository.relevantQueueId.test().assertValue(Optional.of(integratorQueueId))
        verify { gliaCore.subscribeToQueueStateUpdates(eq(integratorQueueId), any(), any()) }
    }

    @Test
    fun `onQueuesReceived will fall back to the Default Queue when integrator queue ID is null`() {
        val defaultQueueId = "defaultQueue"
        val defaultQueue = createQueue(defaultQueueId, true)
        val nonDefaultQueue = createQueue("nonDefaultQueue", false)
        initialize()

        pushSiteQueues(defaultQueue, nonDefaultQueue)
        pushIntegratorQueueId(null)

        verify { configurationManager.queueIdObservable }

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(defaultQueue.toWidgetsType())))

        queueRepository.relevantQueueId.test().assertValue(Optional.of(defaultQueueId))
        verify { gliaCore.subscribeToQueueStateUpdates(eq(defaultQueueId), any(), any()) }
    }

    @Test
    fun `onQueuesReceived will emit Empty state when integrator queue ID is null and no default queues`() {
        val nonDefaultQueue = createQueue("nonDefaultQueue", false)
        initialize()

        pushSiteQueues(nonDefaultQueue)
        pushIntegratorQueueId(null)

        verify { configurationManager.queueIdObservable }

        queueRepository.queuesState.test().assertCurrentValue(QueuesState.Empty)
        queueRepository.relevantQueueId.test().assertValue(Optional.empty())
        verify(exactly = 0) { gliaCore.subscribeToQueueStateUpdates(any<String>(), any(), any()) }
    }

    @Test
    fun `onQueuesReceived will fall back to the Default Queue when integrator queue ID is unknown`() {
        val defaultQueueId = "defaultQueue"
        val defaultQueue = createQueue(defaultQueueId, true)
        val nonDefaultQueue = createQueue("nonDefaultQueue", false)
        initialize()

        pushSiteQueues(defaultQueue, nonDefaultQueue)
        pushIntegratorQueueId("1")

        verify { configurationManager.queueIdObservable }

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(defaultQueue.toWidgetsType())))
        queueRepository.relevantQueueId.test().assertValue(Optional.of(defaultQueueId))
        verify { gliaCore.subscribeToQueueStateUpdates(eq(defaultQueueId), any(), any()) }
    }

    @Test
    fun `onQueuesReceived will emit Empty state when integrator queue ID is unknown and no default queues`() {
        val nonDefaultQueue = createQueue("nonDefaultQueue", false)
        initialize()

        pushSiteQueues(nonDefaultQueue)
        pushIntegratorQueueId("1")

        verify { configurationManager.queueIdObservable }

        queueRepository.queuesState.test().assertCurrentValue(QueuesState.Empty)
        queueRepository.relevantQueueId.test().assertValue(Optional.empty())
        verify(exactly = 0) { gliaCore.subscribeToQueueStateUpdates(any<String>(), any(), any()) }
    }

    @Test
    fun `onQueuesReceived will pick the Default Queue with the lowest ID and warn when there are several`() {
        mockkStatic(Logger::class)
        val higherDefaultQueue = createQueue("b-default", true)
        val lowestDefaultQueue = createQueue("a-default", true)
        val nonDefaultQueue = createQueue("0-nonDefault", false)
        initialize()

        pushSiteQueues(higherDefaultQueue, nonDefaultQueue, lowestDefaultQueue)
        pushIntegratorQueueId(null)

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(lowestDefaultQueue.toWidgetsType())))
        queueRepository.relevantQueueId.test().assertValue(Optional.of("a-default"))
        verify { gliaCore.subscribeToQueueStateUpdates(eq("a-default"), any(), any()) }
        verify(exactly = 1) { Logger.w(any(), match<String> { it.contains("default queues") }) }
    }

    @Test
    fun `onQueuesReceived will not warn when there is a single Default Queue`() {
        mockkStatic(Logger::class)
        initialize()

        pushSiteQueues(createQueue("defaultQueue", true), createQueue("nonDefaultQueue", false))
        pushIntegratorQueueId(null)

        verify(exactly = 0) { Logger.w(any(), any<String>()) }
    }

    @Test
    fun `updateQueues updates the selected queue when it receives an update`() {
        val defaultQueueId = "defaultQueue"
        val defaultQueue = createQueue(defaultQueueId, true)
        val nonDefaultQueue = createQueue("nonDefaultQueue", false)
        initialize()

        pushSiteQueues(defaultQueue, nonDefaultQueue)
        pushIntegratorQueueId(defaultQueueId)

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(defaultQueue.toWidgetsType())))

        verify {
            gliaCore.subscribeToQueueStateUpdates(
                eq(defaultQueueId),
                any(),
                capture(subscribeToQueueUpdatesCallbackSlot)
            )
        }

        val outDatedQueue = createQueue(defaultQueueId, null, "outdatedQueue", System.currentTimeMillis() - 10000)
        subscribeToQueueUpdatesCallbackSlot.captured.accept(outDatedQueue)

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(defaultQueue.toWidgetsType())))

        val updateForOtherQueue = createQueue(nonDefaultQueue.id, null, "otherQueue")
        subscribeToQueueUpdatesCallbackSlot.captured.accept(updateForOtherQueue)

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(defaultQueue.toWidgetsType())))

        val updatedQueueName = "updatedDefaultQueueName"
        val updatedDefaultQueue = createQueue(defaultQueueId, null, updatedQueueName)

        subscribeToQueueUpdatesCallbackSlot.captured.accept(updatedDefaultQueue)

        queueRepository.queuesState.test()
            .assertCurrentValue(QueuesState.Queues(listOf(updatedDefaultQueue.toWidgetsType().copy(isDefault = true))))
        queueRepository.relevantQueueId.test().assertValue(Optional.of(defaultQueueId))
        verify(exactly = 1) { gliaCore.subscribeToQueueStateUpdates(any<String>(), any(), any()) }
    }

}
