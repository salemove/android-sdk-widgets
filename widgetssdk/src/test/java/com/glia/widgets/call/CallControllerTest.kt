package com.glia.widgets.call

import com.glia.androidsdk.Operator
import com.glia.androidsdk.comms.Audio
import com.glia.androidsdk.comms.Media
import com.glia.androidsdk.comms.MediaState
import com.glia.androidsdk.comms.Video
import com.glia.widgets.call.domain.HandleCallPermissionsUseCase
import com.glia.widgets.chat.domain.DecideOnQueueingUseCase
import com.glia.widgets.chat.domain.UpdateFromCallScreenUseCase
import com.glia.widgets.engagement.EngagementUpdateState
import com.glia.widgets.engagement.MediaType
import com.glia.widgets.engagement.State
import com.glia.widgets.engagement.domain.AcceptMediaUpgradeOfferUseCase
import com.glia.widgets.engagement.domain.CallDurationUseCase
import com.glia.widgets.engagement.domain.EndEngagementUseCase
import com.glia.widgets.engagement.domain.EngagementStateUseCase
import com.glia.widgets.engagement.domain.EnqueueForEngagementUseCase
import com.glia.widgets.engagement.domain.FlipCameraButtonStateUseCase
import com.glia.widgets.engagement.domain.FlipVisitorCameraUseCase
import com.glia.widgets.engagement.domain.IsCurrentEngagementCallVisualizerUseCase
import com.glia.widgets.engagement.domain.IsMediaQualityPoorUseCase
import com.glia.widgets.engagement.domain.IsQueueingOrLiveEngagementUseCase
import com.glia.widgets.engagement.domain.OperatorMediaUseCase
import com.glia.widgets.engagement.domain.ToggleVisitorAudioMediaStateUseCase
import com.glia.widgets.engagement.domain.ToggleVisitorVideoMediaStateUseCase
import com.glia.widgets.engagement.domain.VisitorMediaUseCase
import com.glia.widgets.helper.DeviceMonitor
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.Data
import com.glia.widgets.helper.TimeCounter
import com.glia.widgets.internal.audio.domain.TurnSpeakerphoneUseCase
import com.glia.widgets.internal.dialog.DialogContract
import com.glia.widgets.internal.dialog.domain.ConfirmationDialogLinksUseCase
import com.glia.widgets.internal.dialog.domain.IsShowOverlayPermissionRequestDialogUseCase
import com.glia.widgets.internal.engagement.domain.ConfirmationDialogUseCase
import com.glia.widgets.internal.engagement.domain.ShouldShowMediaEngagementViewUseCase
import com.glia.widgets.view.MessagesNotSeenHandler
import com.glia.widgets.view.MinimizeHandler
import com.glia.widgets.webbrowser.domain.GetUrlFromLinkUseCase
import io.reactivex.rxjava3.android.plugins.RxAndroidPlugins
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.plugins.RxJavaPlugins
import io.reactivex.rxjava3.processors.PublishProcessor
import io.reactivex.rxjava3.schedulers.Schedulers
import io.reactivex.rxjava3.schedulers.TestScheduler
import junit.framework.TestCase.assertEquals
import junit.framework.TestCase.assertFalse
import junit.framework.TestCase.assertNull
import junit.framework.TestCase.assertTrue
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Optional
import java.util.concurrent.TimeUnit
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner

// Robolectric: the call screen formats the call time with android.text.format.DateUtils.
@RunWith(RobolectricTestRunner::class)
class CallControllerTest {
    private lateinit var inactivityTimeCounter: TimeCounter
    private lateinit var connectingTimerCounter: TimeCounter
    private lateinit var minimizeHandler: MinimizeHandler
    private lateinit var dialogController: DialogContract.Controller
    private lateinit var messagesNotSeenHandler: MessagesNotSeenHandler
    private lateinit var endEngagementUseCase: EndEngagementUseCase
    private lateinit var shouldShowMediaEngagementViewUseCase: ShouldShowMediaEngagementViewUseCase
    private lateinit var isShowOverlayPermissionRequestDialogUseCase: IsShowOverlayPermissionRequestDialogUseCase
    private lateinit var updateFromCallScreenUseCase: UpdateFromCallScreenUseCase
    private lateinit var isCurrentEngagementCallVisualizerUseCase: IsCurrentEngagementCallVisualizerUseCase
    private lateinit var turnSpeakerphoneUseCase: TurnSpeakerphoneUseCase
    private lateinit var confirmationDialogUseCase: ConfirmationDialogUseCase
    private lateinit var confirmationDialogLinksUseCase: ConfirmationDialogLinksUseCase
    private lateinit var handleCallPermissionsUseCase: HandleCallPermissionsUseCase
    private lateinit var engagementStateUseCase: EngagementStateUseCase
    private lateinit var operatorMediaUseCase: OperatorMediaUseCase
    private lateinit var acceptMediaUpgradeOfferUseCase: AcceptMediaUpgradeOfferUseCase
    private lateinit var visitorMediaUseCase: VisitorMediaUseCase
    private lateinit var toggleVisitorAudioMediaStateUseCase: ToggleVisitorAudioMediaStateUseCase
    private lateinit var toggleVisitorVideoMediaStateUseCase: ToggleVisitorVideoMediaStateUseCase
    private lateinit var flipVisitorCameraUseCase: FlipVisitorCameraUseCase
    private lateinit var flipCameraButtonStateUseCase: FlipCameraButtonStateUseCase
    private lateinit var isQueueingOrLiveEngagementUseCase: IsQueueingOrLiveEngagementUseCase
    private lateinit var enqueueForEngagementUseCase: EnqueueForEngagementUseCase
    private lateinit var decideOnQueueingUseCase: DecideOnQueueingUseCase
    private lateinit var getUrlFromLinkUseCase: GetUrlFromLinkUseCase
    private lateinit var deviceMonitor: DeviceMonitor
    private lateinit var isMediaQualityPoorUseCase: IsMediaQualityPoorUseCase
    private val isMediaQualityPoor: PublishProcessor<Boolean> = PublishProcessor.create()
    private val engagementState: PublishProcessor<State> = PublishProcessor.create()
    private val operatorMedia: PublishProcessor<MediaState> = PublishProcessor.create()
    private val visitorMedia: PublishProcessor<MediaState> = PublishProcessor.create()
    private val callDuration: PublishProcessor<Data<String>> = PublishProcessor.create()
    private val callDurationUseCase: CallDurationUseCase = mock { on { invoke() } doReturn callDuration }

    // Drives the media state debounce in the controller.
    private val computationScheduler: TestScheduler = TestScheduler()

    private lateinit var callView: CallContract.View

    private lateinit var callController: CallController

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
        RxAndroidPlugins.setInitMainThreadSchedulerHandler { Schedulers.trampoline() }
        RxAndroidPlugins.setMainThreadSchedulerHandler { Schedulers.trampoline() }
        RxJavaPlugins.setComputationSchedulerHandler { computationScheduler }
        inactivityTimeCounter = mock()
        connectingTimerCounter = mock()
        minimizeHandler = mock()
        dialogController = mock()
        messagesNotSeenHandler = mock()
        endEngagementUseCase = mock()
        shouldShowMediaEngagementViewUseCase = mock()
        isShowOverlayPermissionRequestDialogUseCase = mock()
        updateFromCallScreenUseCase = mock()
        isCurrentEngagementCallVisualizerUseCase = mock()
        turnSpeakerphoneUseCase = mock()
        confirmationDialogUseCase = mock()
        confirmationDialogLinksUseCase = mock()
        handleCallPermissionsUseCase = mock()
        engagementStateUseCase = mock {
            on { invoke() } doReturn engagementState
        }
        operatorMediaUseCase = mock {
            on { invoke() } doReturn operatorMedia
        }
        acceptMediaUpgradeOfferUseCase = mock {
            on { result } doReturn Flowable.empty()
        }
        visitorMediaUseCase = mock {
            on { invoke() } doReturn visitorMedia
            on { onHoldState } doReturn Flowable.empty()
        }
        toggleVisitorAudioMediaStateUseCase = mock()
        toggleVisitorVideoMediaStateUseCase = mock()
        flipVisitorCameraUseCase = mock()
        flipCameraButtonStateUseCase = mock {
            on { invoke() } doReturn Flowable.empty()
        }
        isQueueingOrLiveEngagementUseCase = mock()
        enqueueForEngagementUseCase = mock()
        decideOnQueueingUseCase = mock {
            on { invoke() } doReturn Flowable.empty()
        }
        getUrlFromLinkUseCase = mock()
        deviceMonitor = mock()
        isMediaQualityPoorUseCase = mock {
            on { invoke() } doReturn isMediaQualityPoor
        }

        callView = mock()

        callController = createController()
    }

    private fun createController(): CallController {
        return CallController(
            inactivityTimeCounter = inactivityTimeCounter,
            connectingTimerCounter = connectingTimerCounter,
            minimizeHandler = minimizeHandler,
            dialogController = dialogController,
            messagesNotSeenHandler = messagesNotSeenHandler,
            endEngagementUseCase = endEngagementUseCase,
            shouldShowMediaEngagementViewUseCase = shouldShowMediaEngagementViewUseCase,
            isShowOverlayPermissionRequestDialogUseCase = isShowOverlayPermissionRequestDialogUseCase,
            updateFromCallScreenUseCase = updateFromCallScreenUseCase,
            isCurrentEngagementCallVisualizerUseCase = isCurrentEngagementCallVisualizerUseCase,
            turnSpeakerphoneUseCase = turnSpeakerphoneUseCase,
            confirmationDialogUseCase = confirmationDialogUseCase,
            confirmationDialogLinksUseCase = confirmationDialogLinksUseCase,
            handleCallPermissionsUseCase = handleCallPermissionsUseCase,
            engagementStateUseCase = engagementStateUseCase,
            operatorMediaUseCase = operatorMediaUseCase,
            callDurationUseCase = callDurationUseCase,
            acceptMediaUpgradeOfferUseCase = acceptMediaUpgradeOfferUseCase,
            visitorMediaUseCase = visitorMediaUseCase,
            toggleVisitorAudioMediaStateUseCase = toggleVisitorAudioMediaStateUseCase,
            toggleVisitorVideoMediaStateUseCase = toggleVisitorVideoMediaStateUseCase,
            flipVisitorCameraUseCase = flipVisitorCameraUseCase,
            flipCameraButtonStateUseCase = flipCameraButtonStateUseCase,
            isQueueingOrLiveEngagementUseCase = isQueueingOrLiveEngagementUseCase,
            enqueueForEngagementUseCase = enqueueForEngagementUseCase,
            decideOnQueueingUseCase = decideOnQueueingUseCase,
            getUrlFromLinkUseCase = getUrlFromLinkUseCase,
            deviceMonitor = deviceMonitor,
            isMediaQualityPoorUseCase = isMediaQualityPoorUseCase
        )
    }

    @After
    fun tearDown() {
        RxAndroidPlugins.reset()
        RxJavaPlugins.reset()
    }

    @Test
    fun `setView registers the view and emits the current state`() {
        callController.setView(callView)

        assertEquals(callView, callController.getView())
        verify(callView).emitState(any())
    }

    @Test
    fun `onDestroy releases the view when retained so the host activity is not leaked`() {
        callController.setView(callView)

        callController.onDestroy(true)

        verify(callView).destroyView()
        assertNull(callController.getView())
    }

    @Test
    fun `onDestroy keeps timers and subscriptions when retained`() {
        callController.setView(callView)

        callController.onDestroy(true)

        verify(inactivityTimeCounter, never()).clear()
        verify(connectingTimerCounter, never()).clear()
        verify(minimizeHandler, never()).clear()
    }

    @Test
    fun `onDestroy releases the view and clears timers when not retained`() {
        callController.setView(callView)

        callController.onDestroy(false)

        verify(callView).destroyView()
        assertNull(callController.getView())
        verify(inactivityTimeCounter).clear()
        verify(connectingTimerCounter).clear()
        verify(minimizeHandler).clear()
    }

    @Test
    fun `getView returns the latest view when a new view replaces the previous one`() {
        val newView = mock<CallContract.View>()
        callController.setView(callView)

        callController.setView(newView)

        assertEquals(newView, callController.getView())
    }

    @Test
    fun `the view gets every media quality change`() {
        callController.setView(callView)

        isMediaQualityPoor.onNext(true)
        isMediaQualityPoor.onNext(false)

        val states = argumentCaptor<CallState>()
        verify(callView, times(3)).emitState(states.capture())
        assertEquals(listOf(false, true, false), states.allValues.map { it.isMediaQualityPoor })
    }

    @Test
    fun `a queue cancel from outside the screen closes it without ending the engagement again`() {
        callController.setView(callView)

        engagementState.onNext(State.QueueingCanceled)

        verify(callView).closeAfterQueueLeft()
        verify(endEngagementUseCase, never()).invoke()
    }

    @Test
    fun `the exit queue dialog leaves the queue once`() {
        // The repository reports the cancel while the use case is still running.
        whenever(endEngagementUseCase.invoke()).then { engagementState.onNext(State.QueueingCanceled) }
        callController.setView(callView)

        callController.endEngagementDialogYesClicked()

        verify(endEngagementUseCase, times(1)).invoke()
        verify(callView, times(1)).closeAfterQueueLeft()
        verify(dialogController).dismissDialogs()
    }

    @Test
    fun `an operator who connects before any media shows connecting, not the video call`() {
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)

        connectOperator()

        val states = emittedStates()
        assertFalse(states.any { it.isVideoCall })
        assertEquals(operatorIsConnecting(), states.last().callStatus)
    }

    @Test
    fun `an operator who connects before any media shows connecting when no media type was requested`() {
        callController.setView(callView)
        startQueuedCall(null)

        connectOperator()

        val states = emittedStates()
        assertFalse(states.any { it.isVideoCall })
        assertEquals(operatorIsConnecting(), states.last().callStatus)
    }

    @Test
    fun `an audio call stays an audio call when the operator connects again or the engagement updates`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        emitOperatorMedia(audio = playingAudio(), video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorConnected(operator)))
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Ongoing(operator)))

        val states = emittedStates()
        assertFalse(states.any { it.isVideoCall })
        assertTrue(states.last().isAudioCall)
    }

    @Test
    fun `a video call stays a video call when the operator connects again or the engagement updates`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.VIDEO)
        connectOperator()
        emitOperatorMedia(audio = playingAudio(), video = mock<Video>())

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorConnected(operator)))
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Ongoing(operator)))

        val states = emittedStates()
        assertFalse(states.any { it.isAudioCall })
        assertTrue(states.last().isVideoCall)
    }

    private val operatorPicture: Operator.Picture = mock { on { url } doReturn Optional.of("https://example.com/ann.png") }
    private val operator: Operator = mock {
        on { name } doReturn "Ann Operator"
        on { picture } doReturn operatorPicture
    }

    private fun operatorIsConnecting(): CallStatus = CallStatus.EngagementOngoingOperatorIsConnecting(
        formattedOperatorName = "Ann",
        time = "0",
        operatorProfileImageUrl = "https://example.com/ann.png",
        visitorMediaState = null
    )

    private val newOperatorPicture: Operator.Picture = mock { on { url } doReturn Optional.of("https://example.com/bob.png") }
    private val newOperator: Operator = mock {
        on { name } doReturn "Bob Operator"
        on { picture } doReturn newOperatorPicture
    }

    // upgradeToCall skips the permission check, which needs an Activity.
    private fun startQueuedCall(mediaType: MediaType?) {
        callController.startCall(mediaType, upgradeToCall = true)
    }

    private fun connectOperator() {
        engagementState.onNext(State.EngagementStarted(isCallVisualizer = false))
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorConnected(operator)))
    }

    private fun emitOperatorMedia(audio: Audio?, video: Video?) {
        emitOperatorMedia(mediaState(audio, video))
    }

    private fun emitOperatorMedia(state: MediaState) {
        operatorMedia.onNext(state)
        computationScheduler.advanceTimeBy(200, TimeUnit.MILLISECONDS)
    }

    // The repository sends the same visitor MediaState again after it mutes or unmutes it.
    private fun emitVisitorMedia(state: MediaState) {
        visitorMedia.onNext(state)
        computationScheduler.advanceTimeBy(200, TimeUnit.MILLISECONDS)
    }

    private fun mediaState(audio: Audio?, video: Video?): MediaState = object : MediaState {
        override fun getAudio(): Audio? = audio
        override fun getVideo(): Video? = video
    }

    private fun playingAudio(): Audio = audio(Media.Status.PLAYING)

    private fun audio(status: Media.Status): Audio = mock { on { this.status } doReturn status }

    private fun startLiveAudioCall() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        emitOperatorMedia(audio = playingAudio(), video = null)
    }

    private fun startLiveVideoCall() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.VIDEO)
        connectOperator()
        emitOperatorMedia(audio = playingAudio(), video = mock<Video>())
    }

    // Stopping the connecting timer is the operator media handler's last step for an audio or video call.
    private fun verifyOperatorMediaHandled(times: Int) {
        verify(connectingTimerCounter, times(times)).stop()
    }

    private fun emittedStates(): List<CallState> = argumentCaptor<CallState>().also {
        verify(callView, atLeastOnce()).emitState(it.capture())
    }.allValues

    @Test
    fun `the call screen shows the call duration once the call runs`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(null)
        connectOperator()
        emitOperatorMedia(audio = playingAudio(), video = null)

        callDuration.onNext(Data.Value("00:39"))

        assertEquals("00:39", emittedStates().last().callStatus.time)
    }

    @Test
    fun `the call screen ignores the call duration before the operator's media arrives`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()

        callDuration.onNext(Data.Value("00:39"))

        assertTrue(emittedStates().none { it.callStatus.time == "00:39" })
    }

    @Test
    fun `an audio call that is already running starts its timer from the call duration`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        callDuration.onNext(Data.Value("00:30"))

        emitOperatorMedia(audio = playingAudio(), video = null)

        val states = emittedStates()
        assertEquals("00:30", states.first { it.callStatus is CallStatus.EngagementOngoingAudioCallStarted }.callStatus.time)
        assertTrue(states.none { it.callStatus.time == "00:00" })
    }

    @Test
    fun `a video call that is already running starts its timer from the call duration`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.VIDEO)
        connectOperator()
        callDuration.onNext(Data.Value("00:30"))

        emitOperatorMedia(audio = playingAudio(), video = mock<Video>())

        val states = emittedStates()
        assertEquals("00:30", states.first { it.callStatus is CallStatus.EngagementOngoingVideoCallStarted }.callStatus.time)
        assertTrue(states.none { it.callStatus.time == "00:00" })
    }

    @Test
    fun `a new call starts its timer at zero after the previous call ended`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        callDuration.onNext(Data.Value("00:30"))
        callDuration.onNext(Data.Empty)

        emitOperatorMedia(audio = playingAudio(), video = null)

        assertEquals("00:00", emittedStates().first { it.callStatus is CallStatus.EngagementOngoingAudioCallStarted }.callStatus.time)
    }

    @Test
    fun `a visitor mute and unmute do not handle the unchanged operator media again`() {
        startLiveAudioCall()
        var visitorAudioStatus = Media.Status.PLAYING
        val visitorAudio: Audio = mock { on { status } doAnswer { visitorAudioStatus } }
        val visitorState = mediaState(visitorAudio, null)
        emitVisitorMedia(visitorState)

        visitorAudioStatus = Media.Status.PAUSED
        emitVisitorMedia(visitorState)
        assertTrue(emittedStates().last().isMuted)
        visitorAudioStatus = Media.Status.PLAYING
        emitVisitorMedia(visitorState)

        assertFalse(emittedStates().last().isMuted)
        verifyOperatorMediaHandled(times = 1)
    }

    @Test
    fun `a visitor mute keeps the transferring status`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        emitVisitorMedia(mediaState(mock { on { status } doReturn Media.Status.PAUSED }, null))

        assertTrue(emittedStates().last().callStatus is CallStatus.EngagementOngoingTransferring)
        verifyOperatorMediaHandled(times = 1)
    }

    @Test
    fun `the old operator's call ending during a transfer keeps the transferring status and disables chat`() {
        startLiveAudioCall()

        // The media update is sent before the transfer but reaches the screen after it.
        operatorMedia.onNext(mediaState(audio = null, video = null))
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        computationScheduler.advanceTimeBy(200, TimeUnit.MILLISECONDS)

        val statesSinceTransfer = emittedStates().dropWhile { !it.isTransferring }
        assertTrue(statesSinceTransfer.isNotEmpty())
        assertTrue(statesSinceTransfer.none { it.callStatus is CallStatus.EngagementOngoingOperatorIsConnecting })
        assertTrue(statesSinceTransfer.all { it.isTransferring })
        assertEquals(CallState.ViewState.DISABLE, statesSinceTransfer.last().chatButtonViewState)
        verify(callView, never()).closeAfterQueueLeft()
        verify(endEngagementUseCase, never()).invoke()
    }

    @Test
    fun `a new operator after a transfer is shown with their name`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        val state = emittedStates().last()
        assertTrue(state.isCallOngoingAndOperatorIsConnecting)
        assertEquals("Bob", state.callStatus.formattedOperatorName)
        assertEquals("https://example.com/bob.png", state.callStatus.operatorProfileImageUrl)
        assertTrue(state.showOperatorNameView())
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
    }

    @Test
    fun `the new operator's audio after a transfer shows the audio call`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        // Core sends the new operator's call as DISCONNECTED while it joins.
        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = null)
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        emitOperatorMedia(audio = playingAudio(), video = null)

        val state = emittedStates().last()
        assertTrue(state.isAudioCall)
        assertEquals("Bob", state.callStatus.formattedOperatorName)
        assertEquals("https://example.com/bob.png", state.callStatus.operatorProfileImageUrl)
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
        assertEquals(CallState.ViewState.SHOW, state.muteButtonViewState)
        verifyOperatorMediaHandled(times = 2)
    }

    @Test
    fun `an operator update after a visitor update still reaches the screen`() {
        startLiveAudioCall()
        emitVisitorMedia(mediaState(playingAudio(), null))

        emitOperatorMedia(audio = playingAudio(), video = mock<Video>())

        assertTrue(emittedStates().last().isVideoCall)
        verifyOperatorMediaHandled(times = 2)
    }

    @Test
    fun `an operator update with the same MediaState object still reaches the screen`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        val operatorState = mediaState(playingAudio(), null)
        emitOperatorMedia(operatorState)

        emitOperatorMedia(operatorState)

        verifyOperatorMediaHandled(times = 2)
    }

    @Test
    fun `an audio call that ends while the engagement is live opens the chat`() {
        startLiveAudioCall()

        emitOperatorMedia(audio = null, video = null)

        verifyChatOpened()
    }

    @Test
    fun `a video call that ends while the engagement is live opens the chat`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.VIDEO)
        connectOperator()
        emitOperatorMedia(audio = playingAudio(), video = mock<Video>())

        emitOperatorMedia(audio = null, video = null)

        verifyChatOpened()
    }

    @Test
    fun `a call that stops rejoining opens the chat`() {
        startLiveAudioCall()
        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = null)

        emitOperatorMedia(audio = null, video = null)

        verifyChatOpened()
    }

    @Test
    fun `a call that ends while the call screen is not shown keeps the operator for when the visitor comes back`() {
        startLiveAudioCall()
        callController.onDestroy(true)

        emitOperatorMedia(audio = null, video = null)
        callController.setView(callView)

        assertOperatorShownWithoutCall(emittedStates().last())
        verifyChatNotOpened()
    }

    @Test
    fun `a call that ends during a transfer does not open the chat`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        emitOperatorMedia(audio = null, video = null)

        assertTrue(emittedStates().last().isTransferring)
        verifyChatNotOpened()
    }

    @Test
    fun `the previous operator's video stopping during a transfer keeps the transferring status`() {
        startLiveVideoCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        emitOperatorMedia(audio = playingAudio(), video = null)

        val statesSinceTransfer = emittedStates().dropWhile { !it.isTransferring }
        assertTrue(statesSinceTransfer.isNotEmpty())
        assertTrue(statesSinceTransfer.all { it.isTransferring })
        assertEquals(CallState.ViewState.DISABLE, statesSinceTransfer.last().chatButtonViewState)
        verifyChatNotOpened()
    }

    @Test
    fun `the previous operator's video during a transfer keeps the transferring status`() {
        startLiveVideoCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = playingAudio(), video = null)

        emitOperatorMedia(audio = playingAudio(), video = mock<Video>())

        assertTrue(emittedStates().dropWhile { !it.isTransferring }.all { it.isTransferring })
        verifyChatNotOpened()
    }

    @Test
    fun `the new operator's audio after a video transfer shows the audio call`() {
        startLiveVideoCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        val audioOnly = mediaState(audio = playingAudio(), video = null)
        emitOperatorMedia(audioOnly)
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        // The new call's media can look like the previous operator's media that was ignored.
        emitOperatorMedia(audioOnly)

        val state = emittedStates().last()
        assertTrue(state.isAudioCall)
        assertEquals("Bob", state.callStatus.formattedOperatorName)
        assertEquals("https://example.com/bob.png", state.callStatus.operatorProfileImageUrl)
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
        verifyChatNotOpened()
    }

    @Test
    fun `the previous operator's call ending during a video transfer does not open the chat`() {
        startLiveVideoCall()
        callController.onSpeakerButtonPressed()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = playingAudio(), video = null)

        emitOperatorMedia(audio = null, video = null)

        val state = emittedStates().last()
        assertTrue(state.isTransferring)
        assertTrue(state.isSpeakerOn)
        verify(turnSpeakerphoneUseCase, times(1)).invoke(any())
        verifyChatNotOpened()
    }

    @Test
    fun `a video transfer that ends with no operator media opens the chat`() {
        startLiveVideoCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = playingAudio(), video = null)

        // The pickup arrives before the debounced empty media is handled.
        operatorMedia.onNext(mediaState(audio = null, video = null))
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verifyChatOpened()
        computationScheduler.advanceTimeBy(200, TimeUnit.MILLISECONDS)
        verifyChatOpened()
    }

    @Test
    fun `the chat opens once when the transfer and the empty media both end the call`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        // The pickup arrives before the debounced empty media is handled.
        operatorMedia.onNext(mediaState(audio = null, video = null))
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))
        computationScheduler.advanceTimeBy(200, TimeUnit.MILLISECONDS)

        verifyChatOpened()
    }

    @Test
    fun `an audio call that is disconnected shows the operator with chat and no call controls`() {
        startLiveAudioCall()

        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = null)
        emitVisitorMedia(mediaState(audio(Media.Status.DISCONNECTED), null))

        val state = emittedStates().last()
        assertOperatorShownWithoutCall(state)
        assertFalse(state.showCallTimerView())
        assertFalse(state.isMuted)
        assertEquals(CallState.ViewState.DISABLE, state.muteButtonViewState)
        assertEquals(CallState.ViewState.DISABLE, state.speakerButtonViewState)
        assertScreenKeepsOperator()
        verifyOperatorMediaHandled(times = 1)
    }

    @Test
    fun `a disconnected audio that plays again shows the audio call with its running duration`() {
        startLiveAudioCall()
        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = null)
        callDuration.onNext(Data.Value("00:40"))

        emitOperatorMedia(audio = playingAudio(), video = null)

        val state = emittedStates().last()
        assertTrue(state.isAudioCall)
        assertEquals("00:40", state.callStatus.time)
        assertEquals(CallState.ViewState.SHOW, state.muteButtonViewState)
        assertEquals(CallState.ViewState.SHOW, state.speakerButtonViewState)
        assertScreenKeepsOperator()
    }

    @Test
    fun `a video call whose audio is disconnected stays a video call`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.VIDEO)
        connectOperator()
        val video = mock<Video>()
        emitOperatorMedia(audio = playingAudio(), video = video)

        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = video)

        val states = emittedStates().dropWhile { !it.isVideoCall }
        assertTrue(states.isNotEmpty())
        assertTrue(states.all { it.isVideoCall })
        assertEquals(CallState.ViewState.SHOW, states.last().chatButtonViewState)
        verify(callView, never()).closeAfterQueueLeft()
        verify(endEngagementUseCase, never()).invoke()
    }

    @Test
    fun `an engagement update after the call ended keeps the operator shown`() {
        startLiveAudioCall()
        callController.onDestroy(true)
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Ongoing(operator)))
        callController.setView(callView)

        assertOperatorShownWithoutCall(emittedStates().last())
        assertScreenKeepsOperator()
    }

    @Test
    fun `empty operator media before any call keeps the call screen`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()

        // For example the chat's media when the call screen opens for an upgrade, before Core starts the call.
        emitOperatorMedia(audio = null, video = null)
        emitVisitorMedia(mediaState(audio = null, video = null))

        assertOperatorShownWithoutCall(emittedStates().last())
        assertScreenKeepsOperator()
        verifyOperatorMediaHandled(times = 0)
    }

    @Test
    fun `the audio connecting late shows the audio call`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        emitOperatorMedia(audio = null, video = null)

        emitOperatorMedia(audio = playingAudio(), video = null)

        val state = emittedStates().last()
        assertTrue(state.isAudioCall)
        assertEquals("Ann", state.callStatus.formattedOperatorName)
        assertEquals(CallState.ViewState.SHOW, state.muteButtonViewState)
        verifyOperatorMediaHandled(times = 1)
    }

    @Test
    fun `the audio coming back after the call ended shows the audio call again`() {
        startLiveAudioCall()
        callController.onDestroy(true)
        emitOperatorMedia(audio = null, video = null)

        emitOperatorMedia(audio = playingAudio(), video = null)
        callController.setView(callView)

        val state = emittedStates().last()
        assertTrue(state.isAudioCall)
        assertEquals("Ann", state.callStatus.formattedOperatorName)
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
        assertEquals(CallState.ViewState.SHOW, state.muteButtonViewState)
        verifyOperatorMediaHandled(times = 2)
    }

    @Test
    fun `a Call Visualizer call that ends keeps the chat button hidden`() {
        callController.onDestroy(false)
        whenever(isCurrentEngagementCallVisualizerUseCase.invoke()) doReturn true
        callController = createController()
        startLiveAudioCall()

        emitOperatorMedia(audio = null, video = null)

        val states = emittedStates()
        assertTrue(states.last().showOperatorNameView())
        assertTrue(states.all { it.chatButtonViewState == CallState.ViewState.HIDE })
        verifyChatNotOpened()
    }

    @Test
    fun `a transfer that ends with no operator media opens the chat`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verify(callView, times(1)).navigateToChat()
        verify(updateFromCallScreenUseCase, times(1)).invoke(true)
        verify(callView, times(1)).destroyView()
        verify(endEngagementUseCase, never()).invoke()
    }

    @Test
    fun `a transfer that ends with no operator media while the call screen is not shown does nothing`() {
        startLiveAudioCall()
        callController.onDestroy(true)
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verify(updateFromCallScreenUseCase, never()).invoke(true)
        verify(callView, never()).navigateToChat()
        verify(messagesNotSeenHandler, never()).callChatButtonClicked()
    }

    @Test
    fun `a transfer that ends with an operator connecting and no media opens the chat`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorConnected(newOperator)))

        verify(callView, times(1)).navigateToChat()
    }

    @Test
    fun `a transfer that ends while the operator audio is live keeps the call screen`() {
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verify(callView, never()).navigateToChat()
        verify(updateFromCallScreenUseCase, never()).invoke(any())
    }

    @Test
    fun `a transfer that ends while the operator audio is disconnected keeps the call screen`() {
        startLiveAudioCall()
        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = null)
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verify(callView, never()).navigateToChat()
        verify(updateFromCallScreenUseCase, never()).invoke(any())
    }

    @Test
    fun `an operator change without a transfer keeps the call screen even with no operator media`() {
        whenever(isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) doReturn true
        callController.setView(callView)
        startQueuedCall(MediaType.AUDIO)
        connectOperator()
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verify(callView, never()).navigateToChat()
        verify(updateFromCallScreenUseCase, never()).invoke(any())
    }

    @Test
    fun `a Call Visualizer transfer that ends with no operator media keeps the call screen`() {
        callController.onDestroy(false)
        whenever(isCurrentEngagementCallVisualizerUseCase.invoke()) doReturn true
        callController = createController()
        startLiveAudioCall()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))

        verify(callView, never()).navigateToChat()
        verify(updateFromCallScreenUseCase, never()).invoke(any())
    }

    @Test
    fun `a call that ends turns the speaker button off without touching the audio`() {
        startLiveAudioCall()
        callController.onSpeakerButtonPressed()

        emitOperatorMedia(audio = null, video = null)
        callController.setView(callView)

        assertFalse(emittedStates().last().isSpeakerOn)
        verify(turnSpeakerphoneUseCase, times(1)).invoke(any())
    }

    @Test
    fun `a call that ends while the call screen is not shown turns the speaker button off`() {
        startLiveAudioCall()
        callController.onSpeakerButtonPressed()
        callController.onDestroy(true)

        emitOperatorMedia(audio = null, video = null)
        callController.setView(callView)

        assertFalse(emittedStates().last().isSpeakerOn)
        verify(turnSpeakerphoneUseCase, times(1)).invoke(any())
    }

    @Test
    fun `a transfer that ends with no operator media turns the speaker button off`() {
        startLiveAudioCall()
        callController.onSpeakerButtonPressed()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))
        emitOperatorMedia(audio = null, video = null)

        engagementState.onNext(State.Update(mock(), EngagementUpdateState.OperatorChanged(newOperator)))
        callController.setView(callView)

        assertFalse(emittedStates().last().isSpeakerOn)
        verify(turnSpeakerphoneUseCase, times(1)).invoke(any())
    }

    @Test
    fun `a call that ends during a transfer keeps the speaker button on`() {
        startLiveAudioCall()
        callController.onSpeakerButtonPressed()
        engagementState.onNext(State.Update(mock(), EngagementUpdateState.Transferring))

        emitOperatorMedia(audio = null, video = null)

        assertTrue(emittedStates().last().isSpeakerOn)
    }

    @Test
    fun `a call that rejoins keeps the speaker button on`() {
        startLiveAudioCall()
        callController.onSpeakerButtonPressed()

        emitOperatorMedia(audio = audio(Media.Status.DISCONNECTED), video = null)

        assertTrue(emittedStates().last().isSpeakerOn)
    }

    // Opening the chat also releases the call screen, so a second attempt would find no view.
    private fun verifyChatOpened() {
        verify(updateFromCallScreenUseCase, times(1)).invoke(true)
        verify(callView, times(1)).navigateToChat()
        verify(callView, times(1)).destroyView()
        verify(messagesNotSeenHandler, times(1)).callChatButtonClicked()
        verify(endEngagementUseCase, never()).invoke()
    }

    private fun verifyChatNotOpened() {
        verify(updateFromCallScreenUseCase, never()).invoke(any())
        verify(callView, never()).navigateToChat()
        verify(messagesNotSeenHandler, never()).callChatButtonClicked()
    }

    private fun assertOperatorShownWithoutCall(state: CallState) {
        assertEquals("Ann", state.callStatus.formattedOperatorName)
        assertEquals("https://example.com/ann.png", state.callStatus.operatorProfileImageUrl)
        assertTrue(state.showOperatorNameView())
        assertFalse(state.isCallOngoingAndOperatorConnected)
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
    }

    // While an operator is in the engagement, the screen must not show the queue texts or close.
    private fun assertScreenKeepsOperator() {
        val statesWithOperator = emittedStates().dropWhile { it.isCallNotOngoing }
        assertTrue(statesWithOperator.isNotEmpty())
        assertTrue(statesWithOperator.none { it.isCallNotOngoing || it.showContinueBrowsingView() || it.showCompanyNameView() })
        assertTrue(statesWithOperator.all { it.isVisible && it.showOperatorNameView() })
        verify(callView, never()).closeAfterQueueLeft()
        verify(callView, never()).navigateToChat()
        verify(endEngagementUseCase, never()).invoke()
    }
}
