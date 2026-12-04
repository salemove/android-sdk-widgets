package com.glia.widgets.internal.secureconversations

import com.glia.androidsdk.GliaException
import com.glia.androidsdk.RequestCallback
import com.glia.androidsdk.chat.SingleChoiceAttachment
import com.glia.androidsdk.secureconversations.SecureConversations
import com.glia.widgets.di.GliaCore
import com.glia.widgets.internal.queue.QueueRepository
import io.mockk.clearAllMocks
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins
import io.reactivex.rxjava3.core.Scheduler
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.schedulers.Schedulers
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock
import java.util.Optional
import java.util.function.Consumer
import com.glia.widgets.helper.rx.Schedulers as GliaSchedulers

class SecureConversationsRepositoryTest {

    private lateinit var repository: SecureConversationsRepository

    private val core: GliaCore = mockk()
    private val queueRepository: QueueRepository = mockk(relaxUnitFun = true)
    private val secureConversations: SecureConversations = mockk(relaxUnitFun = true)
    private val unreadMessagesSlot = slot<RequestCallback<Int>>()
    private val pendingSCSlot = slot<RequestCallback<Boolean>>()
    private val fileUploadSlot = slot<Consumer<Boolean>>()


    private val testSchedulers: GliaSchedulers = object : GliaSchedulers {
        override val computationScheduler: Scheduler = Schedulers.trampoline()
        override val mainScheduler: Scheduler = Schedulers.trampoline()
    }

    @Before
    fun setUp() {
        RxAndroidPlugins.setInitMainThreadSchedulerHandler { Schedulers.trampoline() }
        every { core.secureConversations } returns secureConversations
        repository = SecureConversationsRepository(core, queueRepository, testSchedulers)
        verify(inverse = true) { secureConversations.subscribeToUnreadMessageCount(any()) }
        verify(inverse = true) { secureConversations.subscribeToPendingSecureConversationStatus(any()) }
        repository.unreadMessagesCountObservable.test()
            .assertNotComplete()
            .assertValue(0)
        repository.pendingSecureConversationsStatusObservable.test()
            .assertNotComplete()
            .assertValue(false)

        repository.subscribe()
        verify { core.secureConversations }
        verify { secureConversations.subscribeToUnreadMessageCount(capture(unreadMessagesSlot)) }
        verify { secureConversations.subscribeToPendingSecureConversationStatus(capture(pendingSCSlot)) }
        verify { secureConversations.subscribeToFileUploadAvailability(capture(fileUploadSlot)) }
        repository.fileUploadAvailableObservable.test()
            .assertNotComplete()
            .assertValue(false)
        repository.unreadMessagesCountObservable.test()
            .assertNotComplete()
            .assertValue(0)
        repository.pendingSecureConversationsStatusObservable.test()
            .assertNotComplete()
            .assertValue(false)
    }

    @After
    fun tearDown() {
        RxAndroidPlugins.reset()
        clearAllMocks()
    }

    @Test
    fun `unreadMessagesCountObservable emits value when new value is received`() {
        unreadMessagesSlot.captured.onResult(3, null)
        repository.unreadMessagesCountObservable.test()
            .assertNotComplete()
            .assertValue(3)
    }

    @Test
    fun `unreadMessagesCountObservable emits default value when null received`() {
        unreadMessagesSlot.captured.onResult(null, null)
        repository.unreadMessagesCountObservable.test()
            .assertNotComplete()
            .assertValue(0)
    }

    @Test
    fun `unreadMessagesCountObservable emits default value when error received`() {
        unreadMessagesSlot.captured.onResult(null, mock())
        repository.unreadMessagesCountObservable.test()
            .assertNotComplete()
            .assertValue(0)
    }

    @Test
    fun `pendingSecureConversationsStatusObservable emits value when new value is received`() {
        pendingSCSlot.captured.onResult(true, null)
        repository.pendingSecureConversationsStatusObservable.test()
            .assertNotComplete()
            .assertValue(true)
    }

    @Test
    fun `pendingSecureConversationsStatusObservable emits default value when null received`() {
        pendingSCSlot.captured.onResult(null, null)
        repository.pendingSecureConversationsStatusObservable.test()
            .assertNotComplete()
            .assertValue(false)
    }

    @Test
    fun `pendingSecureConversationsStatusObservable emits default value when error received`() {
        pendingSCSlot.captured.onResult(null, mock())
        repository.pendingSecureConversationsStatusObservable.test()
            .assertNotComplete()
            .assertValue(false)
    }

    @Test
    fun `fileUploadAvailableObservable emits the availability Core reports`() {
        fileUploadSlot.captured.accept(true)
        repository.fileUploadAvailableObservable.test()
            .assertNotComplete()
            .assertValue(true)
    }

    @Test
    fun `unsubscribeAndResetData() unsubscribes and emits default values`() {
        `pendingSecureConversationsStatusObservable emits value when new value is received`() // to make sure that the values are not default
        `fileUploadAvailableObservable emits the availability Core reports`() // to make sure that the values are not default
        `unreadMessagesCountObservable emits value when new value is received`() // to make sure that the values are not default

        repository.unsubscribeAndResetData()
        verify { secureConversations.unSubscribeFromUnreadMessageCount(any()) }
        verify { secureConversations.unSubscribeFromPendingSecureConversationStatus(any()) }
        verify { secureConversations.unSubscribeFromFileUploadAvailability(fileUploadSlot.captured) }

        repository.fileUploadAvailableObservable.test()
            .assertNotComplete()
            .assertValue(false)

        repository.pendingSecureConversationsStatusObservable.test()
            .assertNotComplete()
            .assertValue(false)

        repository.unreadMessagesCountObservable.test()
            .assertNotComplete()
            .assertValue(0)
    }

    @Test
    fun `sendMessage sends through secureConversations with the relevant queue id`() {
        every { queueRepository.relevantQueueId } returns Single.just(Optional.of(QUEUE_ID))
        every { secureConversations.sendMessage(any(), any(), any(), any(), any()) } returns Unit

        repository.sendMessage("content", MESSAGE_ID, {}, {})

        verify { secureConversations.sendMessage(eq("content"), eq(QUEUE_ID), eq(MESSAGE_ID), any(), any()) }
    }

    @Test
    fun `sendMessage emits sending state and invokes onSuccess when Core reports success`() {
        val onSuccess: () -> Unit = mockk(relaxed = true)
        val sdkOnSuccessSlot = slot<() -> Unit>()
        every { queueRepository.relevantQueueId } returns Single.just(Optional.of(QUEUE_ID))
        every { secureConversations.sendMessage(any(), any(), any(), capture(sdkOnSuccessSlot), any()) } returns Unit

        val sendingObserver = repository.messageSendingObservable.test()

        repository.sendMessage("content", MESSAGE_ID, onSuccess, {})
        sdkOnSuccessSlot.captured.invoke()

        verify { onSuccess.invoke() }
        sendingObserver.assertValues(false, true, false)
    }

    @Test
    fun `sendMessage invokes onFailure and stops sending state when Core reports failure`() {
        val onFailure: (GliaException) -> Unit = mockk(relaxed = true)
        val exception = GliaException("error", GliaException.Cause.INTERNAL_ERROR)
        val sdkOnFailureSlot = slot<(GliaException) -> Unit>()
        every { queueRepository.relevantQueueId } returns Single.just(Optional.of(QUEUE_ID))
        every { secureConversations.sendMessage(any(), any(), any(), any(), capture(sdkOnFailureSlot)) } returns Unit

        val sendingObserver = repository.messageSendingObservable.test()

        repository.sendMessage("content", MESSAGE_ID, {}, onFailure)
        sdkOnFailureSlot.captured.invoke(exception)

        verify { onFailure.invoke(exception) }
        sendingObserver.assertValues(false, true, false)
    }

    @Test
    fun `sendMessage invokes onFailure with INVALID_INPUT when there is no relevant queue`() {
        val onFailure: (GliaException) -> Unit = mockk(relaxed = true)
        every { queueRepository.relevantQueueId } returns Single.just(Optional.empty())

        repository.sendMessage("content", MESSAGE_ID, {}, onFailure)

        verify { onFailure.invoke(match { it.cause == GliaException.Cause.INVALID_INPUT }) }
        verify(inverse = true) { secureConversations.sendMessage(any(), any(), any(), any(), any()) }
    }

    @Test
    fun `sendMessage invokes onFailure when resolving the relevant queue fails`() {
        val onFailure: (GliaException) -> Unit = mockk(relaxed = true)
        every { queueRepository.relevantQueueId } returns Single.error(RuntimeException("failed"))

        val sendingObserver = repository.messageSendingObservable.test()

        repository.sendMessage("content", MESSAGE_ID, {}, onFailure)

        verify { onFailure.invoke(any()) }
        verify(inverse = true) { secureConversations.sendMessage(any(), any(), any(), any(), any()) }
        sendingObserver.assertValues(false, true, false)
    }

    @Test
    fun `sendMessageWithAttachments sends content and file ids through secureConversations`() {
        val fileAttachments = listOf("file1", "file2")
        every { queueRepository.relevantQueueId } returns Single.just(Optional.of(QUEUE_ID))
        every { secureConversations.sendMessageWithAttachments(any(), any(), any(), any(), any(), any()) } returns Unit

        repository.sendMessageWithAttachments("content", fileAttachments, MESSAGE_ID, {}, {})

        verify {
            secureConversations.sendMessageWithAttachments(eq("content"), eq(fileAttachments), eq(QUEUE_ID), eq(MESSAGE_ID), any(), any())
        }
    }

    @Test
    fun `sendSingleChoiceAttachment sends attachment through secureConversations`() {
        val attachment: SingleChoiceAttachment = mockk()
        every { queueRepository.relevantQueueId } returns Single.just(Optional.of(QUEUE_ID))
        every { secureConversations.sendSingleChoiceAttachment(any(), any(), any(), any(), any()) } returns Unit

        repository.sendSingleChoiceAttachment(attachment, MESSAGE_ID, {}, {})

        verify { secureConversations.sendSingleChoiceAttachment(eq(attachment), eq(QUEUE_ID), eq(MESSAGE_ID), any(), any()) }
    }

    @Test
    fun `sendFileAttachment sends file id through secureConversations`() {
        every { queueRepository.relevantQueueId } returns Single.just(Optional.of(QUEUE_ID))
        every { secureConversations.sendFileAttachment(any(), any(), any(), any()) } returns Unit

        repository.sendFileAttachment(FILE_ID, {}, {})

        verify { secureConversations.sendFileAttachment(eq(FILE_ID), eq(QUEUE_ID), any(), any()) }
    }

    @Test
    fun `markMessagesRead should call secureConversations markMessagesRead`() {
        val callback: RequestCallback<Void> = mockk(relaxed = true)

        repository.markMessagesRead(callback)

        verify { secureConversations.markMessagesRead(callback) }
    }

    private companion object {
        const val MESSAGE_ID = "message-id"
        const val FILE_ID = "file-id"
        const val QUEUE_ID = "queue-id"
    }
}
