package com.glia.widgets.chat

import android.os.Looper
import com.glia.androidsdk.GliaException
import com.glia.androidsdk.chat.ChatHistory
import com.glia.androidsdk.chat.ChatMessage
import com.glia.androidsdk.chat.OperatorMessage
import com.glia.androidsdk.chat.SystemMessage
import com.glia.androidsdk.chat.VisitorMessage
import com.glia.widgets.chat.domain.AddNewMessagesDividerUseCase
import com.glia.widgets.chat.domain.AppendHistoryChatMessageUseCase
import com.glia.widgets.chat.domain.AppendNewChatMessageUseCase
import com.glia.widgets.chat.domain.GliaLoadHistoryUseCase
import com.glia.widgets.chat.domain.GliaOnMessageUseCase
import com.glia.widgets.chat.domain.HandleCustomCardClickUseCase
import com.glia.widgets.chat.domain.IsAuthenticatedUseCase
import com.glia.widgets.chat.domain.LoadOlderHistoryUseCase
import com.glia.widgets.chat.domain.SendUnsentMessagesUseCase
import com.glia.widgets.chat.model.ChatItem
import com.glia.widgets.chat.model.DeliveredItem
import com.glia.widgets.chat.model.GvaButton
import com.glia.widgets.chat.model.GvaQuickReplies
import com.glia.widgets.chat.model.MediaUpgradeStartedTimerItem
import com.glia.widgets.chat.model.NewMessagesDividerItem
import com.glia.widgets.chat.model.OperatorAttachmentItem
import com.glia.widgets.chat.model.OperatorChatItem
import com.glia.widgets.chat.model.OperatorMessageItem
import com.glia.widgets.chat.model.OperatorStatusItem
import com.glia.widgets.chat.model.OutgoingMessage
import com.glia.widgets.chat.model.RemoteAttachmentItem
import com.glia.widgets.chat.model.TapToRetryItem
import com.glia.widgets.chat.model.VisitorAttachmentItem
import com.glia.widgets.chat.model.VisitorChatItem
import com.glia.widgets.chat.model.VisitorMessageItem
import com.glia.widgets.engagement.domain.IsQueueingOrLiveEngagementUseCase
import com.glia.widgets.internal.engagement.domain.model.ChatHistoryResponse
import com.glia.widgets.internal.engagement.domain.model.ChatMessageInternal
import com.glia.widgets.internal.secureconversations.domain.MarkMessagesReadWithDelayUseCase
import com.glia.widgets.internal.secureconversations.domain.ShouldMarkMessagesReadUseCase
import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins
import io.reactivex.rxjava3.core.Completable
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.core.Single
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.processors.BehaviorProcessor
import io.reactivex.rxjava3.schedulers.Schedulers
import io.reactivex.rxjava3.subjects.SingleSubject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.spy
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
class ChatManagerTest {
    private lateinit var onMessageUseCase: GliaOnMessageUseCase
    private lateinit var loadHistoryUseCase: GliaLoadHistoryUseCase
    private lateinit var loadOlderHistoryUseCase: LoadOlderHistoryUseCase
    private lateinit var addNewMessagesDividerUseCase: AddNewMessagesDividerUseCase
    private lateinit var shouldMarkMessagesReadUseCase: ShouldMarkMessagesReadUseCase
    private lateinit var markMessagesReadWithDelayUseCase: MarkMessagesReadWithDelayUseCase
    private lateinit var appendHistoryChatMessageUseCase: AppendHistoryChatMessageUseCase
    private lateinit var appendNewChatMessageUseCase: AppendNewChatMessageUseCase
    private lateinit var sendUnsentMessagesUseCase: SendUnsentMessagesUseCase
    private lateinit var handleCustomCardClickUseCase: HandleCustomCardClickUseCase
    private lateinit var isAuthenticatedUseCase: IsAuthenticatedUseCase
    private lateinit var isQueueingOrLiveEngagementUseCase: IsQueueingOrLiveEngagementUseCase
    private lateinit var subjectUnderTest: ChatManager
    private lateinit var state: ChatManager.State
    private lateinit var compositeDisposable: CompositeDisposable
    private lateinit var markMessagesReadDisposable: CompositeDisposable
    private lateinit var stateProcessor: BehaviorProcessor<ChatManager.State>
    private lateinit var quickReplies: BehaviorProcessor<List<GvaButton>>
    private lateinit var action: BehaviorProcessor<ChatManager.Action>
    private lateinit var historyLoaded: BehaviorProcessor<Boolean>

    @Before
    fun setUp() {
        RxAndroidPlugins.setInitMainThreadSchedulerHandler { Schedulers.trampoline() }
        // The init handler is a no-op once another test in the same sandbox has already
        // initialized AndroidSchedulers.mainThread(), so override the per-call handler too.
        RxAndroidPlugins.setMainThreadSchedulerHandler { Schedulers.trampoline() }
        state = ChatManager.State()
        onMessageUseCase = mock()
        loadHistoryUseCase = mock()
        loadOlderHistoryUseCase = mock()
        addNewMessagesDividerUseCase = mock()
        shouldMarkMessagesReadUseCase = mock()
        markMessagesReadWithDelayUseCase = mock()
        appendHistoryChatMessageUseCase = mock()
        appendNewChatMessageUseCase = mock()
        sendUnsentMessagesUseCase = mock()
        handleCustomCardClickUseCase = mock()
        isAuthenticatedUseCase = mock()
        isQueueingOrLiveEngagementUseCase = mock()
        compositeDisposable = spy()
        markMessagesReadDisposable = spy()
        stateProcessor = BehaviorProcessor.createDefault(state)
        quickReplies = BehaviorProcessor.create()
        action = BehaviorProcessor.create()
        historyLoaded = BehaviorProcessor.createDefault(false)

        subjectUnderTest = ChatManager(
            onMessageUseCase,
            loadHistoryUseCase,
            loadOlderHistoryUseCase,
            addNewMessagesDividerUseCase,
            shouldMarkMessagesReadUseCase,
            markMessagesReadWithDelayUseCase,
            appendHistoryChatMessageUseCase,
            appendNewChatMessageUseCase,
            sendUnsentMessagesUseCase,
            handleCustomCardClickUseCase,
            isAuthenticatedUseCase,
            isQueueingOrLiveEngagementUseCase,
            compositeDisposable,
            markMessagesReadDisposable,
            stateProcessor,
            quickReplies,
            action,
            historyLoaded
        )
    }

    @After
    fun tearDown() {
        RxAndroidPlugins.reset()
    }

    @Test
    fun `removeNewMessagesDivider removes NewMessagesDivider when it contains in chat items`() {
        state.chatItems.add(NewMessagesDividerItem)
        subjectUnderTest.removeNewMessagesDivider(state)
        assertTrue(state.chatItems.isEmpty())
    }

    @Test
    fun `markMessagesReadWithDelay removes NewMessagesDivider when it contains in chat items`() {
        state.chatItems.apply {
            add(mock())
            add(NewMessagesDividerItem)
            add(mock())
        }
        val stateProcessorSpy = spy(stateProcessor)
        stateProcessorSpy.onNext(state)
        whenever(markMessagesReadWithDelayUseCase()) doReturn Completable.complete()
        assertTrue(stateProcessorSpy.value!!.chatItems.contains(NewMessagesDividerItem))
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.markMessagesReadWithDelay()
        verify(subjectUnderTestSpy).removeNewMessagesDivider(any())
        assertFalse(stateProcessorSpy.value!!.chatItems.contains(NewMessagesDividerItem))
        verify(markMessagesReadDisposable).add(any())
        verify(stateProcessorSpy).onNext(any())
    }

    @Test
    fun `mapInQueue adds OperatorStatusItem_InQueue to chatItems and updates operatorStatusItem`() {
        val newState = subjectUnderTest.mapInQueue(state)
        val lastItem = newState.chatItems.last() as OperatorStatusItem.InQueue
        assertEquals(lastItem, newState.operatorStatusItem)
    }

    @Test
    fun `mapTransferring removes old OperatorStatusItem when it exists and adds new one`() {
        subjectUnderTest.mapTransferring(subjectUnderTest.mapInQueue(state)).apply {
            assertTrue(chatItems.count() == 1)
            assertTrue(chatItems.contains(OperatorStatusItem.Transferring))
        }
    }

    @Test
    fun `mapOperatorConnected adds OperatorStatusItem_Connected when the old is null`() {
        val action = ChatManager.Action.OperatorConnected("o_name", "o_image")
        val stateSpy = spy(state)
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapOperatorConnected(action, stateSpy)
        verify(subjectUnderTestSpy).checkUnsentMessages(any())
        verify(stateSpy).resetOperator()
        val newItem = stateSpy.chatItems.last() as OperatorStatusItem.Connected
        assertEquals(newItem.operatorName, action.operatorFormattedName)
        assertEquals(newItem.profileImgUrl, action.operatorImageUrl)
    }

    @Test
    fun `mapOperatorConnected replaces old OperatorStatusItem when the old is exists`() {
        val action = ChatManager.Action.OperatorConnected("o_name", "o_image")
        state.apply {
            operatorStatusItem = OperatorStatusItem.Transferring
            chatItems.add(mock())
            chatItems.add(mock())
            chatItems.add(OperatorStatusItem.Transferring)
        }
        val subjectUnderTestSpy = spy(subjectUnderTest)
        val newState = subjectUnderTestSpy.mapOperatorConnected(action, state)
        verify(subjectUnderTestSpy).checkUnsentMessages(any())
        val newItem = newState.chatItems.last() as OperatorStatusItem.Connected
        assertEquals(newItem.operatorName, action.operatorFormattedName)
        assertEquals(newItem.profileImgUrl, action.operatorImageUrl)
        assertFalse(newState.chatItems.contains(OperatorStatusItem.Transferring))
    }

    @Test
    fun `mapMessagePreviewAdded adds message preview to the chat items`() {
        val payload = OutgoingMessage.Text(content = "content")
        val item = VisitorMessageItem(payload.content, payload.messageId)

        assertTrue(state.messagePreviews.isEmpty())
        assertTrue(state.chatItems.isEmpty())

        val newState = subjectUnderTest.mapMessagePreviewAdded(item, payload, state)
        assertEquals(payload, newState.messagePreviews.entries.first().value)
        assertEquals(item, newState.chatItems.first())
        assertEquals(1, newState.chatItems.count())
        assertEquals(1, newState.messagePreviews.count())
    }

    @Test
    fun `mapMessagePreviewAdded adds message preview before OperatorStatusItem when chatItems contain OperatorStatusItem_InQueue`() {
        val payload = OutgoingMessage.Text(content = "content")
        val item = VisitorMessageItem(payload.content, payload.messageId)

        val inQueue = OperatorStatusItem.InQueue

        assertTrue(state.messagePreviews.isEmpty())
        assertTrue(state.chatItems.isEmpty())

        state.chatItems.add(inQueue)

        val newState = subjectUnderTest.mapMessagePreviewAdded(item, payload, state)
        assertEquals(payload, newState.messagePreviews.entries.first().value)
        assertEquals(item, newState.chatItems.first())
        assertEquals(2, newState.chatItems.count())
        assertEquals(1, newState.messagePreviews.count())
    }

    @Test
    fun `mapAttachmentPreviewAdded adds attachment preview to the chat items`() {
        val payload = OutgoingMessage.File(fileId = "tota")
        val item = VisitorAttachmentItem.LocalImage(id = payload.fileId, messageId = payload.messageId, attachment = mock())

        assertTrue(state.messagePreviews.isEmpty())
        assertTrue(state.chatItems.isEmpty())

        val newState = subjectUnderTest.mapAttachmentPreviewAdded(item, payload, state)
        assertEquals(payload, newState.messagePreviews[item.id])
        assertEquals(item, newState.chatItems.first())
        assertEquals(1, newState.chatItems.count())
        assertEquals(1, newState.messagePreviews.count())
    }

    @Test
    fun `mapResponseCardClicked converts ResponseCard to PlainText when it clicked`() {
        val responseCard: OperatorMessageItem.ResponseCard = mock {
            on { asPlainText() } doReturn mock()
        }
        state.chatItems.add(responseCard)

        subjectUnderTest.mapResponseCardClicked(responseCard, state).apply {
            assertTrue(chatItems.count() == 1)
            assertTrue(chatItems.last() is OperatorMessageItem.PlainText)
        }
    }

    @Test
    fun `mapOperatorJoined adds OperatorStatusItem_Joined to chatItems when called`() {
        val action: ChatManager.Action.OperatorJoined = ChatManager.Action.OperatorJoined("", "")
        subjectUnderTest.mapTransferring(state).apply {
            assertTrue(chatItems.contains(OperatorStatusItem.Transferring))
        }
        subjectUnderTest.mapOperatorJoined(action, state).apply {
            assertTrue(chatItems.count() == 1)
            assertTrue(chatItems.last() is OperatorStatusItem.Joined)
            assertFalse(chatItems.contains(OperatorStatusItem.Transferring))
            assertEquals(chatItems.last(), operatorStatusItem)
        }
    }

    @Test
    fun `multi-transfer sequence preserves all Connected and Joined items with unique stable ids`() {
        val connectedA = ChatManager.Action.OperatorConnected("operator_a", "image_a")
        val joinedA = ChatManager.Action.OperatorJoined("operator_a", "image_a")
        val connectedB = ChatManager.Action.OperatorConnected("operator_b", "image_b")
        val joinedB = ChatManager.Action.OperatorJoined("operator_b", "image_b")

        subjectUnderTest.mapInQueue(state)
        subjectUnderTest.mapOperatorConnected(connectedA, state)
        subjectUnderTest.mapOperatorJoined(joinedA, state)
        subjectUnderTest.mapTransferring(state)
        subjectUnderTest.mapOperatorConnected(connectedB, state)
        subjectUnderTest.mapOperatorJoined(joinedB, state)

        val statusItems = state.chatItems.filterIsInstance<OperatorStatusItem>()
        assertEquals(4, statusItems.size)
        val first = statusItems[0] as OperatorStatusItem.Connected
        val second = statusItems[1] as OperatorStatusItem.Joined
        val third = statusItems[2] as OperatorStatusItem.Connected
        val fourth = statusItems[3] as OperatorStatusItem.Joined
        assertEquals("operator_a", first.operatorName)
        assertEquals("operator_a", second.operatorName)
        assertEquals("operator_b", third.operatorName)
        assertEquals("operator_b", fourth.operatorName)

        val stableIds = statusItems.map { it.stableId }
        assertEquals(stableIds.size, stableIds.toSet().size)
        assertFalse(state.chatItems.contains(OperatorStatusItem.Transferring))
        assertFalse(state.chatItems.contains(OperatorStatusItem.InQueue))
    }

    @Test
    fun `mapTransferring does not remove preceding Connected or Joined items`() {
        val connectedAction = ChatManager.Action.OperatorConnected("operator_a", "image_a")
        val joinedAction = ChatManager.Action.OperatorJoined("operator_a", "image_a")

        subjectUnderTest.mapOperatorConnected(connectedAction, state)
        subjectUnderTest.mapOperatorJoined(joinedAction, state)
        val connectedBefore = state.chatItems[0] as OperatorStatusItem.Connected
        val joinedBefore = state.chatItems[1] as OperatorStatusItem.Joined

        subjectUnderTest.mapTransferring(state)

        assertEquals(3, state.chatItems.size)
        assertEquals(connectedBefore, state.chatItems[0])
        assertEquals(joinedBefore, state.chatItems[1])
        assertEquals(OperatorStatusItem.Transferring, state.chatItems[2])
    }

    @Test
    fun `mapTransferring is idempotent when called repeatedly`() {
        subjectUnderTest.mapTransferring(state)
        subjectUnderTest.mapTransferring(state)

        assertEquals(1, state.chatItems.count { it is OperatorStatusItem.Transferring })
    }

    @Test
    fun `mapMediaUpgrade adds MediaUpgradeStartedTimerItem_Video to chatItems when video is true`() {
        subjectUnderTest.mapMediaUpgrade(true, state).apply {
            assertTrue(chatItems.count() == 1)
            assertTrue(chatItems.last() is MediaUpgradeStartedTimerItem.Video)
            assertNotNull(mediaUpgradeTimerItem)
        }
    }

    @Test
    fun `mapMediaUpgrade adds MediaUpgradeStartedTimerItem_Audio to chatItems when video is false`() {
        subjectUnderTest.mapMediaUpgrade(false, state).apply {
            assertTrue(chatItems.count() == 1)
            assertTrue(chatItems.last() is MediaUpgradeStartedTimerItem.Audio)
            assertNotNull(mediaUpgradeTimerItem)
        }
    }

    @Test
    fun `mapUpgradeMediaToVideo removes old MediaUpgradeItem when it exists`() {
        val time = "10"
        val oldItem: MediaUpgradeStartedTimerItem.Audio = MediaUpgradeStartedTimerItem.Audio(time)
        state.mediaUpgradeTimerItem = oldItem
        state.chatItems.add(oldItem)

        subjectUnderTest.mapUpgradeMediaToVideo(state).apply {
            assertTrue(chatItems.count() == 1)
            val newItem = chatItems.last() as MediaUpgradeStartedTimerItem.Video
            assertEquals(time, newItem.time)
            assertEquals(newItem, mediaUpgradeTimerItem)
        }
    }

    @Test
    fun `mapMediaUpgradeCanceled removes old MediaUpgradeItem when it exists`() {
        val time = "10"
        val oldItem: MediaUpgradeStartedTimerItem.Audio = MediaUpgradeStartedTimerItem.Audio(time)
        state.mediaUpgradeTimerItem = oldItem
        state.chatItems.add(oldItem)

        subjectUnderTest.mapMediaUpgradeCanceled(state).apply {
            assertTrue(chatItems.isEmpty())
            assertNull(mediaUpgradeTimerItem)
        }
    }

    @Test
    fun `mapMediaUpgradeTimerUpdated updates old MediaUpgradeItem when it called with new time`() {
        val oldItem: MediaUpgradeStartedTimerItem.Audio = MediaUpgradeStartedTimerItem.Audio("10")
        state.mediaUpgradeTimerItem = oldItem
        state.chatItems.add(oldItem)

        subjectUnderTest.mapMediaUpgradeTimerUpdated("11", false, state).apply {
            assertTrue(chatItems.isNotEmpty())
            assertEquals(mediaUpgradeTimerItem!!.time, "11")
            assertEquals((chatItems.last() as MediaUpgradeStartedTimerItem.Audio).time, "11")
        }
    }

    @Test
    fun `mapMediaUpgradeTimerUpdated adds the video call item when it is missing`() {
        subjectUnderTest.mapMediaUpgradeTimerUpdated("00:30", true, state).apply {
            val expected = MediaUpgradeStartedTimerItem.Video("00:30")
            assertEquals(listOf(expected), chatItems.filterIsInstance<MediaUpgradeStartedTimerItem>())
            assertEquals(expected, mediaUpgradeTimerItem)
        }
    }

    @Test
    fun `mapMediaUpgradeTimerUpdated adds the audio call item when it is missing`() {
        subjectUnderTest.mapMediaUpgradeTimerUpdated("00:30", false, state).apply {
            val expected = MediaUpgradeStartedTimerItem.Audio("00:30")
            assertEquals(listOf(expected), chatItems.filterIsInstance<MediaUpgradeStartedTimerItem>())
            assertEquals(expected, mediaUpgradeTimerItem)
        }
    }

    @Test
    fun `mapCustomCardClicked updates Custom Card`() {
        val action: ChatManager.Action.CustomCardClicked = mock {
            on { customCard } doReturn mock()
            on { attachment } doReturn mock()
        }

        subjectUnderTest.mapCustomCardClicked(action, state)
        verify(handleCustomCardClickUseCase).invoke(any(), any(), any())
    }

    @Test
    fun `mapAction calls mapInQueue when Action_QueuingStarted passed`() {
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(ChatManager.Action.QueuingStarted, state)
        verify(subjectUnderTestSpy).mapInQueue(any())
    }

    @Test
    fun `mapAction calls mapOperatorConnected when Action_OperatorConnected passed`() {
        val action: ChatManager.Action.OperatorConnected = mock {
            on { operatorFormattedName } doReturn ""
        }

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapOperatorConnected(any(), any())
    }

    @Test
    fun `mapAction calls mapTransferring when Action_Transferring passed`() {
        val action: ChatManager.Action.Transferring = ChatManager.Action.Transferring

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapTransferring(any())
    }

    @Test
    fun `mapAction calls mapOperatorJoined when Action_OperatorJoined passed`() {
        val action: ChatManager.Action.OperatorJoined = mock {
            on { operatorFormattedName } doReturn ""
        }

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapOperatorJoined(any(), any())
    }

    @Test
    fun `mapAction calls mapResponseCardClicked when Action_ResponseCardClicked passed`() {
        val action: ChatManager.Action.ResponseCardClicked = mock {
            on { responseCard } doReturn mock()
        }
        state.chatItems.add(action.responseCard)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapResponseCardClicked(any(), any())
    }

    @Test
    fun `mapAction calls mapMediaUpgrade when Action_OnMediaUpgradeStarted passed`() {
        val action: ChatManager.Action.OnMediaUpgradeStarted = mock {
            on { isVideo } doReturn true
        }

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapMediaUpgrade(any(), any())
    }

    @Test
    fun `mapAction calls mapUpgradeMediaToVideo when Action_OnMediaUpgradeToVideo passed`() {
        val action: ChatManager.Action.OnMediaUpgradeToVideo = ChatManager.Action.OnMediaUpgradeToVideo

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapUpgradeMediaToVideo(any())
    }

    @Test
    fun `mapAction calls mapMediaUpgradeCanceled when Action_OnMediaUpgradeCanceled passed`() {
        val action: ChatManager.Action.OnMediaUpgradeCanceled = ChatManager.Action.OnMediaUpgradeCanceled

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapMediaUpgradeCanceled(any())
    }

    @Test
    fun `mapAction calls mapMediaUpgradeTimerUpgraded when Action_OnMediaUpgradeTimerUpdated passed`() {
        val action: ChatManager.Action.OnMediaUpgradeTimerUpdated = mock {
            on { formattedValue } doReturn "10"
        }

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapMediaUpgradeTimerUpdated(any(), any(), any())
    }

    @Test
    fun `mapAction calls mapCustomCardClicked when Action_CustomCardClicked passed`() {
        val action: ChatManager.Action.CustomCardClicked = mock {
            on { customCard } doReturn mock()
            on { attachment } doReturn mock()
        }

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapCustomCardClicked(any(), any())
    }

    @Test
    fun `mapAction calls mapAttachmentPreviewAdded when Action_AttachmentPreviewAdded passed`() {
        val attachment = VisitorAttachmentItem.LocalFile(id = "file_id", messageId = "file_id", attachment = mock())
        val action: ChatManager.Action.AttachmentPreviewAdded =
            ChatManager.Action.AttachmentPreviewAdded(attachment, OutgoingMessage.File(fileId = "file_id"))
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapAttachmentPreviewAdded(any(), any(), any())
    }

    @Test
    fun `mapAction calls mapMessagePreviewAdded when Action_MessagePreviewAdded passed`() {
        val payload = OutgoingMessage.Text(content = "content")
        val action: ChatManager.Action.MessagePreviewAdded =
            ChatManager.Action.MessagePreviewAdded(VisitorMessageItem(payload.content, payload.messageId), payload)
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapMessagePreviewAdded(any(), any(), any())
    }

    @Test
    fun `mapAction calls mapSendMessageFailed when Action_OnSendMessageError passed`() {
        val action: ChatManager.Action.OnSendMessageError = ChatManager.Action.OnSendMessageError("message_id")
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapSendMessageFailed(any(), any())
    }

    @Test
    fun `mapAction calls mapRetryClicked when Action_OnRetryClicked passed`() {
        val action: ChatManager.Action.OnRetryClicked = ChatManager.Action.OnRetryClicked("message_id")
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapRetryClicked(any(), any())
    }

    @Test
    fun `mapAction calls mapMessageSent when Action_OnMessageSent passed`() {
        val action: ChatManager.Action.OnMessageSent = ChatManager.Action.OnMessageSent("message_id")
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapMessageSent(eq("message_id"), any())
    }

    @Test
    fun `mapAction returns same state when Action_ChatRestored passed`() {
        val action: ChatManager.Action.ChatRestored = ChatManager.Action.ChatRestored

        assertEquals(state, subjectUnderTest.mapAction(action, state))
    }

    @Test
    fun `mapAction calls mapFileDownloadFailed when Action_OnFileDownloadFailed passed`() {
        val attachmentId = "attachment_id"
        val action: ChatManager.Action.OnFileDownloadFailed = ChatManager.Action.OnFileDownloadFailed(attachmentId)
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapFileDownloadFailed(eq(attachmentId), eq(state))
    }

    @Test
    fun `mapAction calls mapFileDownloadStarted when Action_OnFileDownloadStarted passed`() {
        val attachmentId = "attachment_id"
        val action: ChatManager.Action.OnFileDownloadStarted = ChatManager.Action.OnFileDownloadStarted(attachmentId)
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapFileDownloadStarted(eq(attachmentId), eq(state))
    }

    @Test
    fun `mapAction calls mapFileDownloadSucceeded when Action_OnFileDownloadSucceeded passed`() {
        val attachmentId = "attachment_id"
        val action: ChatManager.Action.OnFileDownloadSucceeded = ChatManager.Action.OnFileDownloadSucceeded(attachmentId)
        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapAction(action, state)
        verify(subjectUnderTestSpy).mapFileDownloadSucceeded(eq(attachmentId), eq(state))
    }

    @Test(expected = IllegalStateException::class)
    fun `mapNewMessage throws exception when passed message is invalid`() {
        val chatMessage: VisitorMessage = mock {
            on { content } doReturn ""
        }
        subjectUnderTest.mapNewMessage(ChatMessageInternal((chatMessage)), state)
    }

    @Test
    fun `mapNewMessage does nothing when message is not new`() {
        val chatMessageInternal = mockChatMessage<OperatorMessage>()
        val messageId = chatMessageInternal.chatMessage.id
        val stateSpy = spy(state)
        doReturn(false).whenever(stateSpy).isNew(messageId)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapNewMessage(chatMessageInternal, stateSpy)

        verify(appendNewChatMessageUseCase, never()).invoke(any(), any())
        verify(subjectUnderTestSpy, never()).checkUnsentMessages(any())
    }

    @Test
    fun `mapNewMessage updates visitor message content when message is not new`() {
        val chatMessageInternal = mockChatMessage<VisitorMessage>()
        val messageId = chatMessageInternal.chatMessage.id
        val stateSpy = spy(state)
        doReturn(false).whenever(stateSpy).isNew(messageId)

        subjectUnderTest.mapNewMessage(chatMessageInternal, stateSpy)

        verify(appendNewChatMessageUseCase, never()).invoke(any(), any())
        verify(appendNewChatMessageUseCase).updateVisitorMessageContent(chatMessageInternal, stateSpy)
    }

    @Test
    fun `mapNewMessage calls appendNewChatMessageUseCase when message is new`() {
        val chatMessageInternal = mockChatMessage<OperatorMessage>()
        val messageId = chatMessageInternal.chatMessage.id
        val stateSpy = spy(state)

        doReturn(true).whenever(stateSpy).isNew(messageId)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapNewMessage(chatMessageInternal, stateSpy)

        verify(appendNewChatMessageUseCase).invoke(any(), any())
        verify(subjectUnderTestSpy, never()).checkUnsentMessages(any())
    }

    @Test
    fun `mapNewMessage calls checkUnsentMessage when message is new VisitorMessage`() {
        val chatMessageInternal = mockChatMessage<VisitorMessage>()
        val messageId = chatMessageInternal.chatMessage.id
        val stateSpy = spy(state)
        doReturn(true).whenever(stateSpy).isNew(messageId)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.mapNewMessage(chatMessageInternal, stateSpy)

        verify(appendNewChatMessageUseCase).invoke(any(), any())
        verify(subjectUnderTestSpy).checkUnsentMessages(any())
    }

    @Test
    fun `mapChatHistory calls appendHistoryChatMessageUseCase when response contains messages`() {
        val chatHistoryResponse: ChatHistoryResponse = mock()
        whenever(chatHistoryResponse.newMessagesCount) doReturn 1
        val visitorMessage = mockChatMessage<VisitorMessage>()
        val operatorMessage = mockChatMessage<OperatorMessage>()

        whenever(chatHistoryResponse.items) doReturn listOf(visitorMessage, operatorMessage)

        whenever(addNewMessagesDividerUseCase(any(), any())) doReturn true
        whenever(markMessagesReadWithDelayUseCase()) doReturn Completable.complete()

        val subjectUnderTestSpy = spy(subjectUnderTest)
        val newState = subjectUnderTestSpy.mapChatHistory(chatHistoryResponse, state)

        verify(appendHistoryChatMessageUseCase).invoke(any(), any(), eq(true))
        verify(appendHistoryChatMessageUseCase).invoke(any(), any(), eq(false))

        assertTrue(newState.chatItemIds.count() == 2)
        verify(subjectUnderTestSpy).markMessagesReadWithDelay()
    }

    @Test
    fun `checkUnsentMessages calls sendUnsentMessagesUseCase when message previews is not empty`() {
        val unsentMessage = OutgoingMessage.Text(content = "message")

        state.messagePreviews[unsentMessage.messageId] = unsentMessage
        state.preEngagementChatItemIds.add(unsentMessage.messageId)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.checkUnsentMessages(state)
        val successCaptor = argumentCaptor<() -> Unit>()
        val failureCaptor = argumentCaptor<(GliaException) -> Unit>()
        verify(sendUnsentMessagesUseCase).invoke(eq(unsentMessage), successCaptor.capture(), failureCaptor.capture())
        successCaptor.lastValue.invoke()

        val actionCaptor = argumentCaptor<ChatManager.Action>()
        verify(subjectUnderTestSpy).onChatAction(actionCaptor.capture())
        val action = actionCaptor.lastValue as ChatManager.Action.OnMessageSent
        assertEquals(unsentMessage.messageId, action.messageId)
    }

    @Test
    fun `checkUnsentMessages calls OnSendMessageError action when message response is failure`() {
        val unsentMessage = OutgoingMessage.Text(content = "message")

        state.messagePreviews[unsentMessage.messageId] = unsentMessage
        state.preEngagementChatItemIds.add(unsentMessage.messageId)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.checkUnsentMessages(state)
        val successCaptor = argumentCaptor<() -> Unit>()
        val failureCaptor = argumentCaptor<(GliaException) -> Unit>()
        verify(sendUnsentMessagesUseCase).invoke(eq(unsentMessage), successCaptor.capture(), failureCaptor.capture())
        failureCaptor.lastValue.invoke(mock())

        val actionCaptor = argumentCaptor<ChatManager.Action>()
        verify(subjectUnderTestSpy).onChatAction(actionCaptor.capture())
        assertTrue(actionCaptor.lastValue is ChatManager.Action.OnSendMessageError)
    }

    @Test
    fun `onAction triggers mapAction when new action received`() {
        stateProcessor.onNext(state)
        val subjectUnderTestSpy = spy(subjectUnderTest)
        val onActionFlowable = subjectUnderTestSpy.onAction().test()
        onActionFlowable.assertNoValues()

        action.onNext(ChatManager.Action.ChatRestored)
        onActionFlowable.assertValue(state)
        verify(subjectUnderTestSpy).mapAction(any(), any())
    }

    @Test
    fun `mapNewMessage triggers mapNewMessage when new message received`() {
        stateProcessor.onNext(state)
        val messageProcessor: BehaviorProcessor<ChatMessageInternal> = BehaviorProcessor.create()
        whenever(onMessageUseCase()) doReturn messageProcessor.share().toObservable()

        val subjectUnderTestSpy = spy(subjectUnderTest)
        val onMessageFlowable = subjectUnderTestSpy.onMessage().test()
        onMessageFlowable.assertNoValues()

        messageProcessor.onNext(mockChatMessage<OperatorMessage>())
        verify(subjectUnderTestSpy).mapNewMessage(any(), any())
    }

    @Test
    fun `updateQuickReplies triggers quickReplies onNext when the last chat item is GvaQuickReplies`() {
        val quickRepliesTest = quickReplies.test()
        val mockOptions: List<GvaButton> = listOf(mock())
        val quickReplies: GvaQuickReplies = mock {
            on { options } doReturn mockOptions
        }
        state.chatItems.add(quickReplies)

        subjectUnderTest.updateQuickReplies(state)
        quickRepliesTest.assertValue(mockOptions)
    }

    @Test
    fun `subscribeToQuickReplies subscribes to quickReplies`() {
        val testSubscriber = quickReplies.test()
        val callback: (List<GvaButton>) -> Unit = mock()
        subjectUnderTest.subscribeToQuickReplies(callback)
        testSubscriber.hasSubscription()

        quickReplies.onNext(emptyList())
        shadowOf(Looper.getMainLooper()).idle()

        verify(callback).invoke(any())
    }

    @Test
    fun `loadHistory loads history when authenticated`() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn false

        whenever(loadHistoryUseCase()) doReturn Single.just(mock())

        val historyLoadedTest = historyLoaded.test()

        val loadHistoryCallback: (Boolean) -> Unit = mock()

        val subjectUnderTestSpy = spy(subjectUnderTest)
        val testFlowable = subjectUnderTestSpy.loadHistory(loadHistoryCallback).test()

        verify(subjectUnderTestSpy).mapChatHistory(any(), any())

        testFlowable.assertValueCount(1)
        historyLoadedTest.assertValues(false, true)
    }

    @Test
    fun `loadHistory loads history when engagement is ongoing`() {
        whenever(isAuthenticatedUseCase()) doReturn false
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true

        whenever(loadHistoryUseCase()) doReturn Single.just(mock())

        val historyLoadedTest = historyLoaded.test()

        val loadHistoryCallback: (Boolean) -> Unit = mock()

        val subjectUnderTestSpy = spy(subjectUnderTest)
        val testFlowable = subjectUnderTestSpy.loadHistory(loadHistoryCallback).test()

        verify(subjectUnderTestSpy).mapChatHistory(any(), any())

        testFlowable.assertValueCount(1)
        historyLoadedTest.assertValues(false, true)
    }

    @Test
    fun `loadHistory skips history when there is no ongoing engagement and not authenticated`() {
        whenever(isAuthenticatedUseCase()) doReturn false
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn false

        whenever(loadHistoryUseCase()) doReturn Single.just(mock())

        val historyLoadedTest = historyLoaded.test()

        val loadHistoryCallback: (Boolean) -> Unit = mock()

        val subjectUnderTestSpy = spy(subjectUnderTest)
        val testFlowable = subjectUnderTestSpy.loadHistory(loadHistoryCallback).test()

        verify(subjectUnderTestSpy, never()).mapChatHistory(any(), any())
        verify(loadHistoryCallback).invoke(false)

        testFlowable.assertValueCount(1)
        historyLoadedTest.assertValue(false)
    }

    @Test
    fun `loadHistory refreshes history when it is already loaded`() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn false
        historyLoaded.onNext(true)

        val pendingMessage = OutgoingMessage.Text(content = "pending")
        val pendingItem = VisitorMessageItem("pending", pendingMessage.messageId, isError = false)
        state.chatItems.addAll(listOf(VisitorMessageItem("test 1", "client-id", isError = false), pendingItem))
        state.chatItemIds.addAll(listOf("client-id", pendingMessage.messageId))
        state.messagePreviews[pendingMessage.messageId] = pendingMessage

        val transcriptCopy = mockChatMessage<VisitorMessage>("test 1")
        whenever(appendHistoryChatMessageUseCase(any(), any(), any())) doAnswer {
            it.getArgument<MutableList<ChatItem>>(0)
                .add(VisitorMessageItem("test 1", transcriptCopy.chatMessage.id, isError = false))
            Unit
        }
        whenever(loadHistoryUseCase()) doReturn Single.just(ChatHistoryResponse(listOf(transcriptCopy)))

        val loadHistoryCallback: (Boolean) -> Unit = mock()

        val testFlowable = subjectUnderTest.loadHistory(loadHistoryCallback).test()

        testFlowable.assertValue { newState -> newState.chatItems.map { it.id } == listOf(transcriptCopy.chatMessage.id, pendingItem.id) }
        verify(loadHistoryCallback).invoke(true)
    }

    @Test
    fun `loadHistory drops the refreshed state when it is reset during the refresh`() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn false
        historyLoaded.onNext(true)
        state.chatItems.add(VisitorMessageItem("old", "old-id", isError = false))

        val historySubject = SingleSubject.create<ChatHistoryResponse>()
        whenever(loadHistoryUseCase()) doReturn historySubject

        val testFlowable = subjectUnderTest.loadHistory(mock()).test()

        val resetState = ChatManager.State()
        stateProcessor.onNext(resetState)
        historySubject.onSuccess(ChatHistoryResponse(emptyList()))

        testFlowable.assertValue { it === resetState }
    }

    @Test
    fun `loadHistory keeps the current chat items when the history refresh fails`() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn false
        historyLoaded.onNext(true)

        whenever(loadHistoryUseCase()) doReturn Single.error(RuntimeException())

        val existing = VisitorMessageItem("existing", "existing-id", isError = false)
        state.chatItems.add(existing)

        val loadHistoryCallback: (Boolean) -> Unit = mock()

        val testFlowable = subjectUnderTest.loadHistory(loadHistoryCallback).test()

        testFlowable.assertNoErrors().assertValue { it.chatItems == listOf<ChatItem>(existing) }
        verify(loadHistoryCallback).invoke(true)
    }

    @Test
    fun `refreshChatHistory replaces confirmed items with transcript copies and keeps unconfirmed ones`() {
        val pendingMessage = OutgoingMessage.Text(content = "pending")
        val failedMessage = OutgoingMessage.Text(content = "failed")
        val pendingItem = VisitorMessageItem("pending", pendingMessage.messageId, isError = false)
        val failedItem = VisitorMessageItem("failed", failedMessage.messageId, isError = true)
        val tapToRetryItem = TapToRetryItem(messageId = failedMessage.messageId)
        val timerItem = MediaUpgradeStartedTimerItem.Audio()

        state.chatItems.addAll(
            listOf(
                VisitorMessageItem("test 1", "client-id", isError = false),
                DeliveredItem(messageId = "client-id"),
                pendingItem,
                failedItem,
                tapToRetryItem,
                timerItem,
                OperatorStatusItem.InQueue
            )
        )
        state.chatItemIds.addAll(listOf("client-id", pendingMessage.messageId, failedMessage.messageId))
        state.messagePreviews[pendingMessage.messageId] = pendingMessage
        state.messagePreviews[failedMessage.messageId] = failedMessage
        state.preEngagementChatItemIds.add(pendingMessage.messageId)
        state.operatorStatusItem = OperatorStatusItem.InQueue
        state.mediaUpgradeTimerItem = timerItem

        val transcriptCopy = mockChatMessage<VisitorMessage>("test 1")
        whenever(appendHistoryChatMessageUseCase(any(), any(), any())) doAnswer {
            val items = it.getArgument<MutableList<ChatItem>>(0)
            val message = it.getArgument<ChatMessageInternal>(1).chatMessage
            items.add(VisitorMessageItem(message.content, message.id, isError = false))
            Unit
        }

        val newState = subjectUnderTest.refreshChatHistory(ChatHistoryResponse(listOf(transcriptCopy)), state)

        assertEquals(
            listOf(transcriptCopy.chatMessage.id, pendingItem.id, failedItem.id, tapToRetryItem.id, timerItem.id, OperatorStatusItem.InQueue.id),
            newState.chatItems.map { it.id }
        )
        // Carried ids must stay out of chatItemIds so delivery confirmation and echo
        // reconciliation still pass the isNew gates after the refresh.
        assertFalse(newState.chatItemIds.contains(pendingMessage.messageId))
        assertFalse(newState.chatItemIds.contains(failedMessage.messageId))
        assertSame(state.messagePreviews, newState.messagePreviews)
        assertSame(state.preEngagementChatItemIds, newState.preEngagementChatItemIds)
        assertEquals(OperatorStatusItem.InQueue, newState.operatorStatusItem)
        assertSame(timerItem, newState.mediaUpgradeTimerItem)
    }

    @Test
    fun `refreshChatHistory drops a status row that is no longer displayed`() {
        state.chatItems.add(VisitorMessageItem("test 1", "client-id", isError = false))
        state.operatorStatusItem = OperatorStatusItem.Transferring

        val newState = subjectUnderTest.refreshChatHistory(ChatHistoryResponse(emptyList()), state)

        assertTrue(newState.chatItems.isEmpty())
        assertNull(newState.operatorStatusItem)
    }

    @Test
    fun `refreshChatHistory keeps the joined operator status row`() {
        subjectUnderTest.mapTransferring(state)
        subjectUnderTest.mapOperatorJoined(ChatManager.Action.OperatorJoined("Operator", null), state)

        val newState = subjectUnderTest.refreshChatHistory(ChatHistoryResponse(emptyList()), state)

        val joinedItem = newState.chatItems.single()
        assertTrue(joinedItem is OperatorStatusItem.Joined)
        assertEquals(joinedItem, newState.operatorStatusItem)
    }

    @Test
    fun `mapMessageSent marks a message delivered after refreshChatHistory carried it over`() {
        val pendingMessage = OutgoingMessage.Text(content = "pending")
        state.chatItems.add(VisitorMessageItem("pending", pendingMessage.messageId, isError = false))
        state.chatItemIds.add(pendingMessage.messageId)
        state.messagePreviews[pendingMessage.messageId] = pendingMessage

        val refreshedState = subjectUnderTest.refreshChatHistory(ChatHistoryResponse(emptyList()), state)
        subjectUnderTest.mapMessageSent(pendingMessage.messageId, refreshedState)

        verify(appendNewChatMessageUseCase).markMessageDelivered(pendingMessage.messageId, refreshedState)
    }

    @Test
    fun `mapNewMessage reconciles the echo of a message refreshChatHistory carried over`() {
        val pendingMessage = OutgoingMessage.Text(content = "pending")
        state.chatItems.add(VisitorMessageItem("pending", pendingMessage.messageId, isError = false))
        state.chatItemIds.add(pendingMessage.messageId)
        state.messagePreviews[pendingMessage.messageId] = pendingMessage

        val refreshedState = subjectUnderTest.refreshChatHistory(ChatHistoryResponse(emptyList()), state)

        val echoMessage = mock<VisitorMessage> {
            on { id } doReturn pendingMessage.messageId
            on { content } doReturn "pending"
            on { timestamp } doReturn 100
            on { senderType } doReturn mock()
        }
        val echo = mock<ChatMessageInternal> { on { chatMessage } doReturn echoMessage }

        subjectUnderTest.mapNewMessage(echo, refreshedState)

        verify(appendNewChatMessageUseCase).invoke(refreshedState, echo)
        verify(appendNewChatMessageUseCase, never()).updateVisitorMessageContent(any(), any())
    }

    @Test
    fun `subscribeToState subscribes to history and messages`() {
        val chatMessageInternal = mockChatMessage<SystemMessage>()
        val messageId = chatMessageInternal.chatMessage.id
        val stateSpy = spy(state)
        doReturn(true).whenever(stateSpy).isNew(messageId)
        doReturn(10).whenever(stateSpy).addedMessagesCount
        stateProcessor.onNext(stateSpy)

        whenever(loadHistoryUseCase()) doReturn Single.just(mock())
        whenever(onMessageUseCase()) doReturn Observable.just(chatMessageInternal)

        val subjectUnderTestSpy = spy(subjectUnderTest)
        subjectUnderTestSpy.subscribeToState(mock(), mock())
        verify(subjectUnderTestSpy).loadHistory(any())
        verify(subjectUnderTestSpy).subscribeToMessages(any())
    }

    @Test
    fun `onChatAction emits action to observable`() {
        val test = action.test()
        subjectUnderTest.onChatAction(ChatManager.Action.Transferring)
        test.assertValue(ChatManager.Action.Transferring)
    }

    @Test
    fun `onChatAction delivers all actions when called concurrently from multiple threads`() {
        val threadCount = 4
        val actionsPerThread = 50
        val test = action.test()

        val threads = (1..threadCount).map {
            Thread {
                repeat(actionsPerThread) { subjectUnderTest.onChatAction(ChatManager.Action.Transferring) }
            }
        }
        threads.forEach(Thread::start)
        threads.forEach(Thread::join)

        test.assertValueCount(threadCount * actionsPerThread)
    }

    @Test
    fun `reset clears state`() {
        stateProcessor.onNext(ChatManager.State(addedMessagesCount = 10))
        quickReplies.onNext(listOf(mock()))
        historyLoaded.onNext(true)

        subjectUnderTest.reset()

        verify(compositeDisposable).clear()
        verify(markMessagesReadDisposable).clear()
        assertEquals(stateProcessor.value, ChatManager.State())
        assertEquals(quickReplies.value, emptyList<GvaButton>())
        assertEquals(historyLoaded.value, false)
    }

    @Test
    fun `subscribe subscribes to state and quick replies`() {
        whenever(loadHistoryUseCase()) doReturn Single.just(mock())
        val mockChatMessage = mockChatMessage<ChatMessage>()
        whenever(onMessageUseCase()) doReturn Observable.just(mockChatMessage)

        spy(subjectUnderTest).apply {
            subscribe({ }, { }, { })
            verify(this).subscribeToState(any(), any())
            verify(this).subscribeToQuickReplies(any())
        }
    }

    @Test
    fun `initialize subscribes to state and quick replies`() {
        val chatMessageInternal = mockChatMessage<SystemMessage>()
        val messageId = chatMessageInternal.chatMessage.id
        val stateSpy = spy(state)
        doReturn(true).whenever(stateSpy).isNew(messageId)

        whenever(loadHistoryUseCase()) doReturn Single.just(ChatHistoryResponse(emptyList()))
        whenever(onMessageUseCase()) doReturn Observable.just(chatMessageInternal)

        spy(subjectUnderTest).apply {
            val onHistoryLoaded = mock<(hasHistory: Boolean) -> Unit>()
            val onQuickReplyReceived = mock<(List<GvaButton>) -> Unit>()
            val onOperatorMessageReceived = mock<(count: Int) -> Unit>()

            initialize(onHistoryLoaded, onQuickReplyReceived, onOperatorMessageReceived).test().assertNoErrors().awaitCount(1)

            verify(compositeDisposable).clear()
            verify(this).subscribe(onHistoryLoaded, onOperatorMessageReceived, onQuickReplyReceived)
            verify(this).subscribeToState(onHistoryLoaded, onOperatorMessageReceived)
            verify(this).subscribeToQuickReplies(onQuickReplyReceived)

            stateProcessor.onNext(stateSpy)

            verify(this, atLeastOnce()).updateQuickReplies(any())
            verify(stateSpy, atLeastOnce()).immutableChatItems
        }
    }

    @Test
    fun `reloadHistoryIfNeeded does nothing when history is already loaded`() {
        historyLoaded.onNext(true)
        subjectUnderTest.reloadHistoryIfNeeded()
        verify(loadHistoryUseCase, never()).invoke()
    }

    @Test
    fun `reloadHistoryIfNeeded reloads history when history is not loaded previously`() {
        whenever(loadHistoryUseCase()) doReturn Single.just(mock())
        subjectUnderTest.reloadHistoryIfNeeded()
        verify(loadHistoryUseCase).invoke()
    }

    @Test
    fun `reloadHistoryIfNeeded marks history as loaded`() {
        whenever(loadHistoryUseCase()) doReturn Single.just(ChatHistoryResponse(emptyList()))
        subjectUnderTest.reloadHistoryIfNeeded()
        assertEquals(true, historyLoaded.value)
    }

    @Test
    fun `prependChatHistory inserts older items before existing ones in chronological order`() {
        val existing = VisitorMessageItem("existing", "existing-id", isError = false)
        state.chatItems.add(existing)
        val older = mockChatMessage<VisitorMessage>("older")
        val newer = mockChatMessage<VisitorMessage>("newer")
        whenever(appendHistoryChatMessageUseCase(any(), any(), any())) doAnswer {
            val items = it.getArgument<MutableList<ChatItem>>(0)
            val message = it.getArgument<ChatMessageInternal>(1).chatMessage
            items.add(VisitorMessageItem(message.content, message.id, isError = false))
            Unit
        }

        val newState = subjectUnderTest.prependChatHistory(ChatHistoryResponse(listOf(older, newer)), state)

        assertEquals(listOf(older.chatMessage.id, newer.chatMessage.id, "existing-id"), newState.chatItems.map { it.id })
    }

    @Test
    fun `prependChatHistory passes isLatest false for every message`() {
        val first = mockChatMessage<VisitorMessage>()
        val second = mockChatMessage<OperatorMessage>()

        subjectUnderTest.prependChatHistory(ChatHistoryResponse(listOf(first, second)), state)

        verify(appendHistoryChatMessageUseCase, times(2)).invoke(any(), any(), eq(false))
        verify(appendHistoryChatMessageUseCase, never()).invoke(any(), any(), eq(true))
    }

    @Test
    fun `prependChatHistory skips messages already present`() {
        val known = mockChatMessage<VisitorMessage>()
        val fresh = mockChatMessage<VisitorMessage>()
        state.chatItemIds.add(known.chatMessage.id)

        subjectUnderTest.prependChatHistory(ChatHistoryResponse(listOf(known, fresh)), state)

        verify(appendHistoryChatMessageUseCase).invoke(any(), eq(fresh), eq(false))
        verify(appendHistoryChatMessageUseCase, never()).invoke(any(), eq(known), any())
    }

    @Test
    fun `prependChatHistory does not touch new messages divider or operator image bookkeeping`() {
        val operatorItem: OperatorChatItem = mock()
        state.lastMessageWithVisibleOperatorImage = operatorItem

        val newState = subjectUnderTest.prependChatHistory(ChatHistoryResponse(listOf(mockChatMessage<OperatorMessage>())), state)

        verify(addNewMessagesDividerUseCase, never()).invoke(any(), any())
        verify(markMessagesReadWithDelayUseCase, never()).invoke()
        assertEquals(operatorItem, newState.lastMessageWithVisibleOperatorImage)
        assertFalse(historyLoaded.value ?: true)
    }

    @Test
    fun `prependChatHistory returns state unchanged for empty page`() {
        val existing = VisitorMessageItem("existing", "existing-id", isError = false)
        state.chatItems.add(existing)

        val newState = subjectUnderTest.prependChatHistory(ChatHistoryResponse(emptyList()), state)

        assertEquals(listOf(existing), newState.chatItems)
        verify(appendHistoryChatMessageUseCase, never()).invoke(any(), any(), any())
    }

    @Test
    fun `prependChatHistory stores the next older page key`() {
        state.olderPage = mock()
        val nextOlderPage: ChatHistory.OlderPage = mock()

        val newState = subjectUnderTest.prependChatHistory(ChatHistoryResponse(emptyList(), olderPage = nextOlderPage), state)

        assertSame(nextOlderPage, newState.olderPage)
    }

    @Test
    fun `mapChatHistory stores the older page key`() {
        val olderPage: ChatHistory.OlderPage = mock()

        val newState = subjectUnderTest.mapChatHistory(ChatHistoryResponse(listOf(mockChatMessage<VisitorMessage>()), olderPage = olderPage), state)

        assertSame(olderPage, newState.olderPage)
    }

    @Test
    fun `mapChatHistory stores the older page key for an empty first page`() {
        val olderPage: ChatHistory.OlderPage = mock()

        val newState = subjectUnderTest.mapChatHistory(ChatHistoryResponse(emptyList(), olderPage = olderPage), state)

        assertSame(olderPage, newState.olderPage)
    }

    @Test
    fun `mapChatHistory clears the older page key when the response has none`() {
        state.olderPage = mock()

        val newState = subjectUnderTest.mapChatHistory(ChatHistoryResponse(emptyList()), state)

        assertNull(newState.olderPage)
    }

    @Test
    fun `loadOlderHistory passes the stored key, emits updated state and stores the next key`() {
        val olderPage: ChatHistory.OlderPage = mock()
        val nextOlderPage: ChatHistory.OlderPage = mock()
        state.olderPage = olderPage
        val older = mockChatMessage<VisitorMessage>("older")
        whenever(loadOlderHistoryUseCase(olderPage)) doReturn Single.just(ChatHistoryResponse(listOf(older), olderPage = nextOlderPage))
        whenever(appendHistoryChatMessageUseCase(any(), any(), any())) doAnswer {
            val items = it.getArgument<MutableList<ChatItem>>(0)
            val message = it.getArgument<ChatMessageInternal>(1).chatMessage
            items.add(VisitorMessageItem(message.content, message.id, isError = false))
            Unit
        }
        val stateObserver = stateProcessor.test()

        subjectUnderTest.loadOlderHistory().test().assertValue(true)

        assertEquals(listOf(older.chatMessage.id), stateProcessor.value?.chatItems?.map { it.id })
        assertSame(nextOlderPage, stateProcessor.value?.olderPage)
        assertTrue(subjectUnderTest.hasOlderHistory())
        assertEquals(2, stateObserver.values().size)
    }

    @Test
    fun `loadOlderHistory reports false after loading the oldest page`() {
        state.olderPage = mock()
        whenever(loadOlderHistoryUseCase(any())) doReturn Single.just(ChatHistoryResponse(emptyList()))

        subjectUnderTest.loadOlderHistory().test().assertValue(false)

        assertNull(stateProcessor.value?.olderPage)
        assertFalse(subjectUnderTest.hasOlderHistory())
    }

    @Test
    fun `loadOlderHistory without a key returns false without a request`() {
        subjectUnderTest.loadOlderHistory().test().assertValue(false)

        verify(loadOlderHistoryUseCase, never()).invoke(any())
    }

    @Test
    fun `loadOlderHistory propagates use case error and keeps the key for a retry`() {
        val olderPage: ChatHistory.OlderPage = mock()
        state.olderPage = olderPage
        val error = RuntimeException("expired")
        whenever(loadOlderHistoryUseCase(olderPage)) doReturn Single.error(error)
        val stateObserver = stateProcessor.test()

        subjectUnderTest.loadOlderHistory().test().assertError(error)

        assertEquals(1, stateObserver.values().size)
        assertSame(olderPage, stateProcessor.value?.olderPage)
    }

    @Test
    fun `loadOlderHistory drops a page that arrives after reset`() {
        state.olderPage = mock()
        val page = SingleSubject.create<ChatHistoryResponse>()
        whenever(loadOlderHistoryUseCase(any())) doReturn page
        val result = subjectUnderTest.loadOlderHistory().test()

        subjectUnderTest.reset()
        page.onSuccess(ChatHistoryResponse(listOf(mockChatMessage<VisitorMessage>()), olderPage = mock()))

        result.assertValue(false)
        assertTrue(stateProcessor.value?.chatItems.orEmpty().isEmpty())
        assertNull(stateProcessor.value?.olderPage)
        verify(appendHistoryChatMessageUseCase, never()).invoke(any(), any(), any())
    }

    @Test
    fun `reset clears the older page key`() {
        state.olderPage = mock()

        subjectUnderTest.reset()

        assertNull(stateProcessor.value?.olderPage)
        assertFalse(subjectUnderTest.hasOlderHistory())
    }

    @Test
    fun `mapRetryClicked updates chat items with no Error status for message when tap to retry item does not exist`() {
        val payload = OutgoingMessage.Text(content = "message")
        val visitorChatItem = VisitorMessageItem(payload.content, payload.messageId, isError = true)
        state.messagePreviews[payload.messageId] = payload
        state.chatItems.add(visitorChatItem)

        val newState = subjectUnderTest.mapRetryClicked(payload.messageId, state)

        val updatedItem = newState.chatItems.first() as VisitorMessageItem
        assertFalse(updatedItem.isError)
    }

    @Test
    fun `mapRetryClicked updates chat items with no Error status for message`() {
        val payload = OutgoingMessage.Text(content = "message")
        val visitorChatItem = VisitorMessageItem(payload.content, payload.messageId, isError = true)
        state.messagePreviews[payload.messageId] = payload
        state.chatItems.add(visitorChatItem)
        val tapToRetryItem = TapToRetryItem(payload.messageId)
        state.chatItems.add(tapToRetryItem)

        val newState = subjectUnderTest.mapRetryClicked(payload.messageId, state)

        val updatedItem = newState.chatItems.last() as VisitorMessageItem
        assertFalse(updatedItem.isError)
        assertFalse(newState.chatItems.contains(tapToRetryItem))
    }

    @Test
    fun `mapRetryClicked updates chat items with preview status for attachment`() {
        val payload = OutgoingMessage.File(fileId = "attachment_id")
        val attachmentItem = VisitorAttachmentItem.LocalFile(
            id = payload.fileId,
            messageId = payload.messageId,
            attachment = mock(),
            isError = true
        )
        state.messagePreviews[payload.messageId] = payload
        state.chatItems.add(attachmentItem)
        val tapToRetryItem = TapToRetryItem(payload.messageId)
        state.chatItems.add(tapToRetryItem)

        val newState = subjectUnderTest.mapRetryClicked(payload.messageId, state)

        val updatedAttachmentItem = newState.chatItems[0] as VisitorAttachmentItem
        assertFalse(updatedAttachmentItem.isError)
        assertFalse(newState.chatItems.contains(tapToRetryItem))
    }

    @Test
    fun `mapRetryClicked resends only the message with the given id`() {
        val textPayload = OutgoingMessage.Text(content = "message")
        val filePayload = OutgoingMessage.File(fileId = "attachment_id")
        val visitorChatItem = VisitorMessageItem(textPayload.content, textPayload.messageId, isError = true)
        val attachmentItem = VisitorAttachmentItem.LocalFile(
            id = filePayload.fileId,
            messageId = filePayload.messageId,
            attachment = mock(),
            isError = true
        )
        state.messagePreviews[textPayload.messageId] = textPayload
        state.messagePreviews[filePayload.messageId] = filePayload
        state.chatItems.add(visitorChatItem)
        state.chatItems.add(attachmentItem)
        val tapToRetryItem = TapToRetryItem(textPayload.messageId)
        state.chatItems.add(tapToRetryItem)

        val newState = subjectUnderTest.mapRetryClicked(textPayload.messageId, state)

        val updatedMessageItem = newState.chatItems.first() as VisitorMessageItem
        val untouchedAttachmentItem = newState.chatItems[1] as VisitorAttachmentItem
        assertFalse(updatedMessageItem.isError)
        assertTrue(untouchedAttachmentItem.isError)
        assertFalse(newState.chatItems.contains(tapToRetryItem))
        verify(sendUnsentMessagesUseCase).invoke(eq(textPayload), any(), any())
        verify(sendUnsentMessagesUseCase, never()).invoke(eq(filePayload), any(), any())
    }

    @Test
    fun `mapSendMessageFailed updates chat items with error indicator status for message`() {
        val payload = OutgoingMessage.Text(content = "message")
        val visitorChatItem = VisitorMessageItem(payload.content, payload.messageId)
        state.messagePreviews[payload.messageId] = payload
        state.chatItems.add(visitorChatItem)

        val newState = subjectUnderTest.mapSendMessageFailed(payload.messageId, state)

        val updatedItem = newState.chatItems.first() as VisitorChatItem
        assertTrue(updatedItem.isError)
        assertTrue(newState.chatItems.last() is TapToRetryItem)
    }

    @Test
    fun `mapSendMessageFailed updates chat items with error indicator status for attachment`() {
        val payload = OutgoingMessage.File(fileId = "attachment_id")
        val attachmentItem = VisitorAttachmentItem.LocalFile(id = payload.fileId, messageId = payload.messageId, attachment = mock())
        state.messagePreviews[payload.messageId] = payload
        state.chatItems.add(attachmentItem)

        val newState = subjectUnderTest.mapSendMessageFailed(payload.messageId, state)

        val updatedAttachmentItem = newState.chatItems[0] as VisitorAttachmentItem
        assertTrue(updatedAttachmentItem.isError)
        val tapToRetryItem = newState.chatItems.last() as TapToRetryItem
        assertEquals(payload.messageId, tapToRetryItem.messageId)
    }

    @Test
    fun `mapSendMessageFailed marks only the failed message as error`() {
        val textPayload = OutgoingMessage.Text(content = "message")
        val filePayload = OutgoingMessage.File(fileId = "attachment_id")
        val visitorChatItem = VisitorMessageItem(textPayload.content, textPayload.messageId)
        val attachmentItem = VisitorAttachmentItem.LocalFile(id = filePayload.fileId, messageId = filePayload.messageId, attachment = mock())
        state.messagePreviews[textPayload.messageId] = textPayload
        state.messagePreviews[filePayload.messageId] = filePayload
        state.chatItems.add(visitorChatItem)
        state.chatItems.add(attachmentItem)

        val newState = subjectUnderTest.mapSendMessageFailed(textPayload.messageId, state)

        val updatedMessageItem = newState.chatItems.first() as VisitorChatItem
        val tapToRetryItem = newState.chatItems[1] as TapToRetryItem
        val untouchedAttachmentItem = newState.chatItems[2] as VisitorAttachmentItem
        assertTrue(updatedMessageItem.isError)
        assertEquals(textPayload.messageId, tapToRetryItem.messageId)
        assertFalse(untouchedAttachmentItem.isError)
    }

    @Test
    fun `updateRemoteAttachmentState updates item when attachment exists`() {
        val attachmentId = "attachmentId"
        val isFileExists = true
        val isDownloading = true

        val remoteAttachmentItem = mock<OperatorAttachmentItem.File>()
        val updatedRemoteAttachmentItem = mock<OperatorAttachmentItem.File>()

        whenever(remoteAttachmentItem.id).thenReturn(attachmentId)
        whenever(updatedRemoteAttachmentItem.id).thenReturn(attachmentId)
        whenever(updatedRemoteAttachmentItem.isFileExists).thenReturn(isFileExists)
        whenever(updatedRemoteAttachmentItem.isDownloading).thenReturn(isDownloading)
        whenever(remoteAttachmentItem.updateWith(isFileExists, isDownloading)).thenReturn(updatedRemoteAttachmentItem)

        state.chatItems.add(remoteAttachmentItem)

        val result = subjectUnderTest.updateRemoteAttachmentState(state, attachmentId, isFileExists, isDownloading)

        verify(remoteAttachmentItem).updateWith(isFileExists, isDownloading)

        val item = result.chatItems.first() as OperatorAttachmentItem.File

        assertTrue(item.isFileExists)
        assertTrue(item.isDownloading)
    }

    @Test
    fun `updateRemoteAttachmentState does nothing when attachment does not exist`() {
        val attachmentId = "nonExistentId"
        val isFileExists = true
        val isDownloading = false

        val remoteAttachmentItem = mock<OperatorAttachmentItem.File>()
        val result = subjectUnderTest.updateRemoteAttachmentState(state, attachmentId, isFileExists, isDownloading)

        verify(remoteAttachmentItem, never()).updateWith(anyBoolean(), anyBoolean())
        assertTrue(result.chatItems.isEmpty())
    }

    @Test
    fun `updateRemoteAttachmentState does nothing when item is not RemoteAttachmentItem`() {
        val attachmentId = "attachmentId"
        val isFileExists = true
        val isDownloading = false

        val nonRemoteAttachmentItem = mock<ChatItem>()
        whenever(nonRemoteAttachmentItem.id).thenReturn(attachmentId)

        state.chatItems.add(nonRemoteAttachmentItem)

        val result = subjectUnderTest.updateRemoteAttachmentState(state, attachmentId, isFileExists, isDownloading)

        assertFalse(result.chatItems.first() is RemoteAttachmentItem)
    }

    private inline fun <reified T : ChatMessage> mockChatMessage(text: String = "random message content"): ChatMessageInternal {
        val mockedMessage = mock<T> {
            on { id } doReturn UUID.randomUUID().toString()
            on { content } doReturn text
            on { timestamp } doReturn 100
            on { senderType } doReturn mock()
        }
        val chatMessageInternal: ChatMessageInternal = mock{
            on { chatMessage } doReturn mockedMessage
        }
        return chatMessageInternal
    }
}
