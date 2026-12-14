package com.glia.widgets.messagecenter

import android.net.Uri
import com.glia.androidsdk.GliaException
import com.glia.widgets.chat.domain.IsAuthenticatedUseCase
import com.glia.widgets.chat.domain.TakePictureUseCase
import com.glia.widgets.chat.domain.UriToFileAttachmentUseCase
import com.glia.widgets.engagement.domain.IsQueueingOrLiveEngagementUseCase
import com.glia.widgets.helper.Logger
import com.glia.widgets.internal.dialog.DialogContract
import com.glia.widgets.internal.fileupload.domain.AddFileAttachmentsObserverUseCase
import com.glia.widgets.internal.fileupload.domain.GetFileAttachmentsUseCase
import com.glia.widgets.internal.fileupload.domain.RemoveFileAttachmentUseCase
import com.glia.widgets.internal.fileupload.domain.SupportedUploadFileTypesUseCase
import com.glia.widgets.internal.fileupload.model.LocalAttachment
import com.glia.widgets.internal.permissions.domain.RequestNotificationPermissionIfPushNotificationsSetUpUseCase
import com.glia.widgets.internal.secureconversations.domain.AddSecureFileToAttachmentAndUploadUseCase
import com.glia.widgets.internal.secureconversations.domain.IsMessagingAvailableUseCase
import com.glia.widgets.internal.secureconversations.domain.IsSecureConversationFileUploadAvailableUseCase
import com.glia.widgets.internal.secureconversations.domain.OnNextMessageUseCase
import com.glia.widgets.internal.secureconversations.domain.ResetMessageCenterUseCase
import com.glia.widgets.internal.secureconversations.domain.SendMessageButtonStateUseCase
import com.glia.widgets.internal.secureconversations.domain.SendSecureMessageUseCase
import com.glia.widgets.internal.secureconversations.domain.ShowMessageLimitErrorUseCase
import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.processors.BehaviorProcessor
import io.reactivex.rxjava3.schedulers.Schedulers
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.Mockito.atLeastOnce
import org.mockito.Mockito.times
import org.mockito.Mockito.verify
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.whenever

internal class MessageCenterControllerTest {
    private lateinit var messageCenterController: MessageCenterController
    private lateinit var sendSecureMessageUseCase: SendSecureMessageUseCase
    private lateinit var addFileAttachmentsObserverUseCase: AddFileAttachmentsObserverUseCase
    private lateinit var addFileToAttachmentAndUploadUseCase: AddSecureFileToAttachmentAndUploadUseCase
    private lateinit var getFileAttachmentsUseCase: GetFileAttachmentsUseCase
    private lateinit var removeFileAttachmentUseCase: RemoveFileAttachmentUseCase
    private lateinit var supportedUploadFileTypesUseCase: SupportedUploadFileTypesUseCase
    private lateinit var isAuthenticatedUseCase: IsAuthenticatedUseCase
    private lateinit var viewContract: MessageCenterContract.View
    private lateinit var onNextMessageUseCase: OnNextMessageUseCase
    private lateinit var sendMessageButtonStateUseCase: SendMessageButtonStateUseCase
    private lateinit var showMessageLimitErrorUseCase: ShowMessageLimitErrorUseCase
    private lateinit var resetMessageCenterUseCase: ResetMessageCenterUseCase
    private lateinit var dialogController: DialogContract.Controller
    private lateinit var takePictureUseCase: TakePictureUseCase
    private lateinit var uriToFileAttachmentUseCase: UriToFileAttachmentUseCase
    private lateinit var requestNotificationPermissionIfPushNotificationsSetUpUseCase: RequestNotificationPermissionIfPushNotificationsSetUpUseCase
    private lateinit var isMessagingAvailableUseCase: IsMessagingAvailableUseCase
    private lateinit var isQueueingOrLiveEngagementUseCase: IsQueueingOrLiveEngagementUseCase
    private lateinit var isSecureConversationFileUploadAvailableUseCase: IsSecureConversationFileUploadAvailableUseCase

    @Before
    fun setUp() {
        RxAndroidPlugins.setInitMainThreadSchedulerHandler { Schedulers.trampoline() }
        RxAndroidPlugins.setMainThreadSchedulerHandler { Schedulers.trampoline() }
        Logger.setIsDebug(false)
        sendSecureMessageUseCase = mock()
        addFileAttachmentsObserverUseCase = mock()
        addFileToAttachmentAndUploadUseCase = mock()
        getFileAttachmentsUseCase = mock()
        removeFileAttachmentUseCase = mock()
        supportedUploadFileTypesUseCase = mock()
        viewContract = mock()
        isAuthenticatedUseCase = mock()
        onNextMessageUseCase = mock()
        sendMessageButtonStateUseCase = mock()
        showMessageLimitErrorUseCase = mock()
        resetMessageCenterUseCase = mock()
        dialogController = mock()
        takePictureUseCase = mock()
        uriToFileAttachmentUseCase = mock()
        requestNotificationPermissionIfPushNotificationsSetUpUseCase = mock()
        isMessagingAvailableUseCase = mock()
        isQueueingOrLiveEngagementUseCase = mock()
        isSecureConversationFileUploadAvailableUseCase = mock {
            on { invoke() } doReturn Flowable.just(true)
        }
        messageCenterController = MessageCenterController(
            sendSecureMessageUseCase = sendSecureMessageUseCase,
            addFileAttachmentsObserverUseCase = addFileAttachmentsObserverUseCase,
            addFileToAttachmentAndUploadUseCase = addFileToAttachmentAndUploadUseCase,
            getFileAttachmentsUseCase = getFileAttachmentsUseCase,
            removeFileAttachmentUseCase = removeFileAttachmentUseCase,
            isAuthenticatedUseCase = isAuthenticatedUseCase,
            supportedUploadFileTypesUseCase = supportedUploadFileTypesUseCase,
            onNextMessageUseCase = onNextMessageUseCase,
            sendMessageButtonStateUseCase = sendMessageButtonStateUseCase,
            showMessageLimitErrorUseCase = showMessageLimitErrorUseCase,
            resetMessageCenterUseCase = resetMessageCenterUseCase,
            dialogController = dialogController,
            takePictureUseCase = takePictureUseCase,
            uriToFileAttachmentUseCase = uriToFileAttachmentUseCase,
            requestNotificationPermissionIfPushNotificationsSetUpUseCase = requestNotificationPermissionIfPushNotificationsSetUpUseCase,
            isMessagingAvailableUseCase = isMessagingAvailableUseCase,
            isQueueingOrLiveEngagementUseCase = isQueueingOrLiveEngagementUseCase,
            isSecureConversationFileUploadAvailableUseCase = isSecureConversationFileUploadAvailableUseCase
        )
    }

    @After
    fun tearDown() {
        RxAndroidPlugins.reset()
    }

    @Test
    fun initialize_ExecutesAddSecureFileAttachmentsObserverUseCase_onTrigger() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        verify(addFileAttachmentsObserverUseCase, times(1)).invoke()
    }

    @Test
    fun initialize_followsTheFileUploadAvailability() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        whenever(isSecureConversationFileUploadAvailableUseCase.invoke()) doReturn Flowable.just(false, true)
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        val stateCaptor = argumentCaptor<MessageCenterState>()
        verify(viewContract, atLeastOnce()).onStateUpdated(stateCaptor.capture())
        assertEquals(listOf(false, true), stateCaptor.allValues.map { it.isFileUploadAvailable }.distinct())
    }

    @Test
    fun initialize_ExecutesShowMessageLimitErrorUseCase_onTrigger() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        verify(showMessageLimitErrorUseCase, times(1)).invoke()
    }

    @Test
    fun initialize_ExecutesSendMessageButtonStateUseCase_onTrigger() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        verify(sendMessageButtonStateUseCase, times(1)).invoke()
    }

    @Test
    fun initialize_ExecutesGetFileAttachmentsUseCase_onTrigger() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        verify(getFileAttachmentsUseCase, times(1)).invoke()
    }

    @Test
    fun initialize_triggersNotAuthenticatedDialog_whenNotAuthenticated() {
        whenever(isAuthenticatedUseCase()) doReturn false
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        verify(dialogController).showUnauthenticatedDialog()
    }

    @Test
    fun initialize_triggersViewInitialization_whenAuthenticated() {
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        messageCenterController.setView(viewContract)

        messageCenterController.initialize()

        verify(viewContract).setupViewAppearance()
    }

    private fun stubSendMessageFlow(sendResult: GliaException?) {
        whenever(requestNotificationPermissionIfPushNotificationsSetUpUseCase.invoke(any())) doAnswer {
            it.getArgument<() -> Unit>(0).invoke()
        }
        whenever(sendSecureMessageUseCase.invoke(any(), any())) doAnswer {
            if (sendResult == null) {
                it.getArgument<() -> Unit>(0).invoke()
            } else {
                it.getArgument<(GliaException) -> Unit>(1).invoke(sendResult)
            }
        }
    }

    @Test
    fun onSendMessageClicked_ShowsConfirmationScreen_WhenSendSucceeds() {
        messageCenterController.setView(viewContract)
        stubSendMessageFlow(sendResult = null)

        messageCenterController.onSendMessageClicked()

        verify(viewContract, times(1)).showConfirmationScreen()
    }

    @Test
    fun onSendMessageClicked_ShowsMessageCenterUnavailableDialog_WhenAuthError() {
        messageCenterController.setView(viewContract)
        stubSendMessageFlow(GliaException("Message", GliaException.Cause.AUTHENTICATION_ERROR))

        messageCenterController.onSendMessageClicked()

        verify(dialogController).showMessageCenterUnavailableDialog()
    }

    @Test
    fun onSendMessageClicked_ShowsUnexpectedErrorDialogAndKeepsSendBox_WhenInternalError() {
        messageCenterController.setView(viewContract)
        whenever(isMessagingAvailableUseCase.invoke()) doReturn Flowable.just(true)
        messageCenterController.ensureMessageCenterAvailability()
        stubSendMessageFlow(GliaException("Message", GliaException.Cause.INTERNAL_ERROR))

        messageCenterController.onSendMessageClicked()

        verify(dialogController).showUnexpectedErrorDialog()
        verify(dialogController, never()).showMessageCenterUnavailableDialog()
        val stateCaptor = argumentCaptor<MessageCenterState>()
        verify(viewContract, atLeastOnce()).onStateUpdated(stateCaptor.capture())
        assertEquals(listOf(true), stateCaptor.allValues.map { it.showSendMessageGroup }.distinct())
        assertTrue(stateCaptor.lastValue.messageEditTextEnabled)
        assertTrue(stateCaptor.lastValue.addAttachmentButtonEnabled)
    }

    @Test
    fun onSendMessageClicked_ShowsUnexpectedErrorDialog_WhenOtherError() {
        messageCenterController.setView(viewContract)
        stubSendMessageFlow(GliaException("Message", GliaException.Cause.INVALID_INPUT))

        messageCenterController.onSendMessageClicked()

        verify(dialogController).showUnexpectedErrorDialog()
    }

    private fun initializeWithFileUploadUnavailable(): BehaviorProcessor<Boolean> {
        val fileUploadAvailability = BehaviorProcessor.createDefault(false)
        whenever(isAuthenticatedUseCase()) doReturn true
        whenever(addFileAttachmentsObserverUseCase.invoke()) doReturn Observable.empty()
        whenever(showMessageLimitErrorUseCase.invoke()) doReturn Observable.empty()
        whenever(sendMessageButtonStateUseCase.invoke()) doReturn Observable.empty()
        whenever(isSecureConversationFileUploadAvailableUseCase.invoke()) doReturn fileUploadAvailability
        messageCenterController.setView(viewContract)
        messageCenterController.initialize()
        return fileUploadAvailability
    }

    private fun startSendWhileFileUploadUnavailable(): BehaviorProcessor<Boolean> {
        whenever(requestNotificationPermissionIfPushNotificationsSetUpUseCase.invoke(any())) doAnswer {
            it.getArgument<() -> Unit>(0).invoke()
        }
        val fileUploadAvailability = initializeWithFileUploadUnavailable()

        messageCenterController.onSendMessageClicked()
        return fileUploadAvailability
    }

    private fun lastState(): MessageCenterState {
        val stateCaptor = argumentCaptor<MessageCenterState>()
        verify(viewContract, atLeastOnce()).onStateUpdated(stateCaptor.capture())
        return stateCaptor.lastValue
    }

    @Test
    fun onSendMessageClicked_HoldsBackFileUploadAvailability_WhileSending() {
        val fileUploadAvailability = startSendWhileFileUploadUnavailable()

        fileUploadAvailability.onNext(true)

        assertFalse(fileUploadAvailability.hasSubscribers())
        assertFalse(lastState().isFileUploadAvailable)
    }

    @Test
    fun onDestroy_DisposesFileUploadAvailabilitySubscription() {
        val fileUploadAvailability = initializeWithFileUploadUnavailable()
        assertTrue(fileUploadAvailability.hasSubscribers())

        messageCenterController.onDestroy()

        assertFalse(fileUploadAvailability.hasSubscribers())
    }

    private fun assertFollowsFileUploadAvailabilityAfterSendFails(cause: GliaException.Cause) {
        val fileUploadAvailability = startSendWhileFileUploadUnavailable()
        fileUploadAvailability.onNext(true)

        assertFalse(fileUploadAvailability.hasSubscribers())

        val onFailure = argumentCaptor<(GliaException) -> Unit>()
        verify(sendSecureMessageUseCase).invoke(any(), onFailure.capture())
        onFailure.firstValue(GliaException("Message", cause))
        assertTrue(fileUploadAvailability.hasSubscribers())
        assertTrue(lastState().isFileUploadAvailable)

        fileUploadAvailability.onNext(false)
        assertFalse(lastState().isFileUploadAvailable)
    }

    @Test
    fun onSendMessageClicked_FollowsFileUploadAvailability_WhenSendFailsWithInternalError() {
        assertFollowsFileUploadAvailabilityAfterSendFails(GliaException.Cause.INTERNAL_ERROR)
    }

    @Test
    fun onSendMessageClicked_FollowsFileUploadAvailability_WhenSendFailsWithAuthError() {
        assertFollowsFileUploadAvailabilityAfterSendFails(GliaException.Cause.AUTHENTICATION_ERROR)
    }

    @Test
    fun onAttachmentReceived_ExecutesAddSecureFileToAttachmentAndUploadUseCase_onTrigger() {
        val localAttachment = mock<LocalAttachment>()
        messageCenterController.onAttachmentReceived(localAttachment)
        verify(addFileToAttachmentAndUploadUseCase, times(1)).invoke(eq(localAttachment), any())
    }

    @Test
    fun onRemoveAttachment() {
        val localAttachment = mock<LocalAttachment>()
        messageCenterController.onRemoveAttachment(localAttachment)
        verify(removeFileAttachmentUseCase, times(1)).invoke(eq(localAttachment))
    }

    @Test
    fun onCheckMessagesClicked_returnsToLiveChat_whenHasOngoingEngagement() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        messageCenterController.setView(viewContract)
        messageCenterController.onCheckMessagesClicked()

        verify(viewContract, times(1)).returnToLiveChat()
        verify(resetMessageCenterUseCase, times(1)).invoke()
    }

    @Test
    fun onCheckMessagesClicked_navigatesToMessaging_whenDoNotHaveOngoingEngagement() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn false
        messageCenterController.setView(viewContract)
        messageCenterController.onCheckMessagesClicked()

        verify(viewContract, times(1)).navigateToMessaging()
        verify(resetMessageCenterUseCase, times(1)).invoke()
    }

    @Test
    fun onCloseButtonClicked_ExecutesResetMessageCenterUseCase_onTrigger() {
        messageCenterController.onCloseButtonClicked()

        verify(resetMessageCenterUseCase, times(1)).invoke()
    }

    @Test
    fun onSystemBack_ExecutesResetMessageCenterUseCase_onTrigger() {
        messageCenterController.onSystemBack()

        verify(resetMessageCenterUseCase, times(1)).invoke()
    }

    @Test
    fun ensureMessageCenterAvailability_showsMessageCenterUnavailableDialog_whenMessagingIsUnavailable() {
        messageCenterController.setView(viewContract)
        whenever(isMessagingAvailableUseCase.invoke()) doReturn Flowable.just(false)
        messageCenterController.ensureMessageCenterAvailability()

        val messageCenterStateArgumentCaptor = argumentCaptor<MessageCenterState>()
        verify(viewContract, times(1)).onStateUpdated(messageCenterStateArgumentCaptor.capture())

        messageCenterStateArgumentCaptor.firstValue.apply {
            assert(!showSendMessageGroup)
        }

        verify(dialogController, times(1)).showMessageCenterUnavailableDialog()
        verify(dialogController, never()).showUnexpectedErrorDialog()
    }

    @Test
    fun ensureMessageCenterAvailability_showSendMessageGroup_whenMessageCenterAvailable() {
        messageCenterController.setView(viewContract)
        whenever(isMessagingAvailableUseCase.invoke()) doReturn Flowable.just(true)

        messageCenterController.ensureMessageCenterAvailability()

        val messageCenterStateArgumentCaptor = argumentCaptor<MessageCenterState>()
        verify(viewContract, times(1)).onStateUpdated(messageCenterStateArgumentCaptor.capture())

        messageCenterStateArgumentCaptor.firstValue.apply {
            assert(showSendMessageGroup)
        }

        verify(dialogController, never()).showMessageCenterUnavailableDialog()
        verify(dialogController, never()).showUnexpectedErrorDialog()
    }

    @Test
    fun `onContentChosen passes the media picker source to the attachment use case`() {
        val uri: Uri = mock()

        messageCenterController.onContentChosen(uri, LocalAttachment.Source.MEDIA_PICKER)

        verify(uriToFileAttachmentUseCase).invoke(uri, LocalAttachment.Source.MEDIA_PICKER)
    }

    @Test
    fun `onContentChosen passes the file browser source to the attachment use case`() {
        val uri: Uri = mock()

        messageCenterController.onContentChosen(uri, LocalAttachment.Source.FILE_BROWSER)

        verify(uriToFileAttachmentUseCase).invoke(uri, LocalAttachment.Source.FILE_BROWSER)
    }
}
