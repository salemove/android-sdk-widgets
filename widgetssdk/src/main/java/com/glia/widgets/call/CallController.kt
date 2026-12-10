package com.glia.widgets.call

import android.text.format.DateUtils
import com.glia.androidsdk.Operator
import com.glia.androidsdk.comms.Audio
import com.glia.androidsdk.comms.MediaDirection
import com.glia.androidsdk.comms.MediaState
import com.glia.androidsdk.comms.MediaUpgradeOffer
import com.glia.androidsdk.comms.Video
import com.glia.telemetry_lib.ButtonNames
import com.glia.telemetry_lib.GliaLogger
import com.glia.widgets.Constants
import com.glia.widgets.call.CallStatus.EngagementOngoingAudioCallStarted
import com.glia.widgets.call.CallStatus.EngagementOngoingVideoCallStarted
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
import com.glia.widgets.helper.Data
import com.glia.widgets.helper.DeviceMonitor
import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.NetworkState
import com.glia.widgets.helper.TAG
import com.glia.widgets.helper.TimeCounter
import com.glia.widgets.helper.TimeCounter.RawTimerStatusListener
import com.glia.widgets.helper.formattedName
import com.glia.widgets.helper.hasConnectedAudio
import com.glia.widgets.helper.hasMedia
import com.glia.widgets.helper.imageUrl
import com.glia.widgets.helper.logCallScreenButtonClicked
import com.glia.widgets.internal.audio.domain.TurnSpeakerphoneUseCase
import com.glia.widgets.internal.dialog.DialogContract
import com.glia.widgets.internal.dialog.domain.ConfirmationDialogLinksUseCase
import com.glia.widgets.internal.dialog.domain.IsShowOverlayPermissionRequestDialogUseCase
import com.glia.widgets.internal.dialog.model.ConfirmationDialogLinks
import com.glia.widgets.internal.dialog.model.Link
import com.glia.widgets.internal.engagement.domain.ConfirmationDialogUseCase
import com.glia.widgets.internal.engagement.domain.ShouldShowMediaEngagementViewUseCase
import com.glia.widgets.view.MessagesNotSeenHandler
import com.glia.widgets.view.MessagesNotSeenHandler.MessagesNotSeenHandlerListener
import com.glia.widgets.view.MinimizeHandler
import com.glia.widgets.view.floatingvisitorvideoview.FloatingVisitorVideoContract
import com.glia.widgets.webbrowser.domain.GetUrlFromLinkUseCase
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.disposables.CompositeDisposable
import java.util.Optional
import java.util.concurrent.TimeUnit

private const val MAX_IDLE_TIME = 3200
private const val INACTIVITY_TIMER_TICKER_VALUE = 400
private const val INACTIVITY_TIMER_DELAY_VALUE = 0

internal class CallController(
    private val inactivityTimeCounter: TimeCounter,
    private val connectingTimerCounter: TimeCounter,
    private val minimizeHandler: MinimizeHandler,
    private val dialogController: DialogContract.Controller,
    private val messagesNotSeenHandler: MessagesNotSeenHandler,
    private val endEngagementUseCase: EndEngagementUseCase,
    private val shouldShowMediaEngagementViewUseCase: ShouldShowMediaEngagementViewUseCase,
    private val isShowOverlayPermissionRequestDialogUseCase: IsShowOverlayPermissionRequestDialogUseCase,
    private val updateFromCallScreenUseCase: UpdateFromCallScreenUseCase,
    isCurrentEngagementCallVisualizerUseCase: IsCurrentEngagementCallVisualizerUseCase,
    private val turnSpeakerphoneUseCase: TurnSpeakerphoneUseCase,
    private val confirmationDialogUseCase: ConfirmationDialogUseCase,
    private val confirmationDialogLinksUseCase: ConfirmationDialogLinksUseCase,
    private val handleCallPermissionsUseCase: HandleCallPermissionsUseCase,
    private val engagementStateUseCase: EngagementStateUseCase,
    private val operatorMediaUseCase: OperatorMediaUseCase,
    private val callDurationUseCase: CallDurationUseCase,
    private val acceptMediaUpgradeOfferUseCase: AcceptMediaUpgradeOfferUseCase,
    private val visitorMediaUseCase: VisitorMediaUseCase,
    private val toggleVisitorAudioMediaStateUseCase: ToggleVisitorAudioMediaStateUseCase,
    private val toggleVisitorVideoMediaStateUseCase: ToggleVisitorVideoMediaStateUseCase,
    private val flipVisitorCameraUseCase: FlipVisitorCameraUseCase,
    private val flipCameraButtonStateUseCase: FlipCameraButtonStateUseCase,
    private val isQueueingOrLiveEngagementUseCase: IsQueueingOrLiveEngagementUseCase,
    private val enqueueForEngagementUseCase: EnqueueForEngagementUseCase,
    private val decideOnQueueingUseCase: DecideOnQueueingUseCase,
    private val getUrlFromLinkUseCase: GetUrlFromLinkUseCase,
    private val deviceMonitor: DeviceMonitor,
    isMediaQualityPoorUseCase: IsMediaQualityPoorUseCase
) : CallContract.Controller {
    private val disposable = CompositeDisposable()
    private val mediaUpgradeDisposable = CompositeDisposable()
    private val connectionDisposable = CompositeDisposable()
    private var inactivityTimerStatusListener: RawTimerStatusListener? = null
    private var connectingTimerStatusListener: RawTimerStatusListener? = null
    // Written on the main thread and read where the media updates arrive.
    @Volatile
    private var callDuration: String? = null

    // Not debounced, so it is current when a transfer ends. Null until Core sends the first operator media.
    @Volatile
    private var latestOperatorMedia: MediaState? = null

    @Volatile
    private var callState: CallState = CallState.initial(isCurrentEngagementCallVisualizerUseCase())
    private var messagesNotSeenHandlerListener: MessagesNotSeenHandlerListener? = null

    private var view: CallContract.View? = null

    init {
        Logger.d(TAG, "constructor")

        if (isCurrentEngagementCallVisualizerUseCase()) {
            shouldShowMediaEngagementView(true)
        }

        subscribeToEngagement()
        disposable.add(decideOnQueueingUseCase().subscribe { enqueueForEngagement() })
        disposable.add(isMediaQualityPoorUseCase().subscribe { isPoor ->
            emitViewState(callState.setIsMediaQualityPoor(isPoor))
        })
    }

    private fun subscribeToEngagement() {
        engagementStateUseCase().subscribe(::onEngagementStateChanged).also(disposable::add)
        subscribeToMediaState()
        visitorMediaUseCase.onHoldState.subscribe(::onHoldChanged).also(disposable::add)
        flipCameraButtonStateUseCase().subscribe(::onNewFlipCameraButtonState).also(disposable::add)
        callDurationUseCase()
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(::onCallDuration) { Logger.d(TAG, "Call duration failed") }
            .also(disposable::add)
    }

    private fun onCallDuration(duration: Data<String>) {
        callDuration = duration.valueOrNull
        val formattedTime = callDuration ?: return
        if (callState.showCallTimerView()) emitViewState(callState.newStartedCallTimerValue(formattedTime))
    }

    // Combines the visitor and operator media updates so the screen handles them together.
    // One side's update often arrives a few milliseconds after the other's.
    private fun subscribeToMediaState() {
        val initialState = object : MediaState {
            override fun getVideo(): Video? = null
            override fun getAudio(): Audio? = null
        }

        // A visitor update, like a mute, comes with the last operator update again. Handling that again would
        // bring back the old operator media, for example over the transferring status. Each operator update gets
        // its own Optional, so compare those by reference: Core can change a MediaState and send the same object.
        var handledOperatorUpdate: Optional<MediaState>? = null
        Flowable.combineLatest(
            visitorMediaUseCase().startWithItem(initialState).map { Optional.of(it) },
            operatorMediaUseCase().doOnNext { latestOperatorMedia = it }.startWithItem(initialState).map { Optional.of(it) }
        ) { visitorState, operatorState ->
            Pair(visitorState, operatorState)
        }.debounce(200, TimeUnit.MILLISECONDS)
            // Opening the chat starts an Activity and finishes this one, so it runs on the main thread.
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe { (visitorUpdate, operatorUpdate) ->
                onNewVisitorMediaState(visitorUpdate.orElse(null))
                if (operatorUpdate !== handledOperatorUpdate) {
                    // Core sends a joining or rejoining call as DISCONNECTED audio, so only media that turns empty
                    // means a call ended. Empty media before any call, like the chat's media before an upgrade, does not.
                    val isCallEnded = handledOperatorUpdate?.get()?.hasMedia == true && !operatorUpdate.get().hasMedia
                    handledOperatorUpdate = operatorUpdate
                    onNewOperatorMediaState(operatorUpdate.get(), isCallEnded)
                }
            }.also(disposable::add)
    }

    private fun onNewVisitorMediaState(visitorMediaState: MediaState?) {
        emitViewState(callState.visitorMediaStateChanged(visitorMediaState))
    }

    private fun onNewFlipCameraButtonState(flipButtonState: FloatingVisitorVideoContract.FlipButtonState) {
        emitViewState(callState.flipButtonStateChanged(flipButtonState))
    }

    private fun onHoldChanged(isOnHold: Boolean) {
        emitViewState(callState.setOnHold(isOnHold))
    }

    private fun newEngagementLoaded() {
        if (!connectingTimerCounter.isRunning) {
            connectingTimerCounter.startNew(Constants.CALL_TIMER_DELAY, Constants.CALL_TIMER_INTERVAL_VALUE)
        }
        emitViewState(callState.engagementStarted())
    }

    override fun startCall(mediaType: MediaType?, upgradeToCall: Boolean) {
        if (upgradeToCall || mediaType == null) {
            initCall(mediaType)
            return
        }
        handleCallPermissionsUseCase(mediaType) { isPermissionsGranted: Boolean ->
            if (isPermissionsGranted) {
                initCall(mediaType)
            } else {
                view?.showMissingPermissionsDialog()
            }
        }
    }

    private fun initCall(mediaType: MediaType?) {
        if (isShowOverlayPermissionRequestDialogUseCase()) {
            dialogController.showOverlayPermissionsDialog()
        } else {
            decideOnQueueingUseCase.markOverlayStepCompleted()
        }
        messagesNotSeenHandler.onNavigatedToCall()
        if (callState.integratorCallStarted || dialogController.isShowingUnexpectedErrorDialog) {
            return
        }
        emitViewState(callState.initCall(mediaType))
        initMessagesNotSeenCallback()
        tryToQueueForEngagement()
        val newInactiveTimerListener = createInactivityTimerStatusListener()
        inactivityTimeCounter.addRawValueListener(newInactiveTimerListener)
        inactivityTimerStatusListener = newInactiveTimerListener
        val newConnectingTimerListener = createConnectingTimerStatusListener()
        connectingTimerCounter.addRawValueListener(newConnectingTimerListener)
        connectingTimerStatusListener = newConnectingTimerListener
        minimizeHandler.addListener { minimizeView() }
        messagesNotSeenHandler.addListener(messagesNotSeenHandlerListener)
    }

    private fun tryToQueueForEngagement() {
        if (!isQueueingOrLiveEngagementUseCase()) {
            confirmationDialogUseCase { shouldShow: Boolean ->
                if (shouldShow) {
                    dialogController.showEngagementConfirmationDialog()
                } else {
                    decideOnQueueingUseCase.onQueueingRequested()
                }
            }
        }
    }

    override fun onLiveObservationDialogRequested() {
        if (isQueueingOrLiveEngagementUseCase()) return
        view?.showEngagementConfirmationDialog()
    }

    override val confirmationDialogLinks: ConfirmationDialogLinks
        get() = confirmationDialogLinksUseCase.invoke()

    override fun onLinkClicked(link: Link) {
        Logger.d(TAG, "onLinkClicked")
        getUrlFromLinkUseCase(link)?.let {
            view?.navigateToWebBrowserActivity(link.title, it)
        } ?: run {
            Logger.e(TAG, "The URL is missing after the confirmation dialog link is clicked")
        }
    }

    override fun onLiveObservationDialogAllowed() {
        Logger.d(TAG, "onLiveObservationDialogAllowed")
        dialogController.dismissCurrentDialog()
        decideOnQueueingUseCase.onQueueingRequested()
    }

    override fun onLiveObservationDialogRejected() {
        Logger.d(TAG, "onLiveObservationDialogRejected")
        stop()
        dialogController.dismissDialogs()
    }

    private fun enqueueForEngagement() {
        enqueueForEngagementUseCase(callState.requestedMediaType ?: return)
    }

    override fun onDestroy(retained: Boolean) {
        Logger.d(TAG, "onDestroy, retain: $retained")
        view?.also {
            Logger.d(TAG, "destroyingView")
            it.destroyView()
            view = null
        }

        if (!retained) {
            disposable.clear()
            inactivityTimeCounter.clear()
            connectingTimerCounter.clear()
            inactivityTimerStatusListener = null
            minimizeHandler.clear()
            messagesNotSeenHandler.removeListener(messagesNotSeenHandlerListener)
            messagesNotSeenHandlerListener = null
            mediaUpgradeDisposable.clear()
            callState = CallState.initial(callState.isCallVisualizer)
        }
    }

    override fun onDestroy() {
        throw RuntimeException("no op")
    }

    override fun onPause() {
        mediaUpgradeDisposable.clear()
        connectionDisposable.clear()
    }

    override fun endEngagementClicked() {
        GliaLogger.logCallScreenButtonClicked(ButtonNames.END_ENGAGEMENT)
        showEndEngagementDialog()
    }

    override fun setView(view: CallContract.View) {
        Logger.d(TAG, "setViewCallback")
        this.view = view
        view.emitState(callState)
    }

    override fun getView(): CallContract.View? = view

    override fun endEngagementDialogYesClicked() {
        Logger.d(TAG, "endEngagementDialogYesClicked")
        stop()
        dialogController.dismissDialogs()
    }

    override fun endEngagementDialogDismissed() {
        Logger.d(TAG, "endEngagementDialogDismissed")
        dialogController.dismissCurrentDialog()
    }

    override fun noMoreOperatorsAvailableDismissed() {
        Logger.d(TAG, "noMoreOperatorsAvailableDismissed")
        stop()
        dialogController.dismissDialogs()
    }

    override fun unexpectedErrorDialogDismissed() {
        Logger.d(TAG, "unexpectedErrorDialogDismissed")
        stop()
        dialogController.dismissDialogs()
    }

    override fun overlayPermissionsDialogDismissed() {
        Logger.d(TAG, "overlayPermissionsDialogDismissed")
        decideOnQueueingUseCase.onOverlayDialogShown()
        dialogController.dismissCurrentDialog()
    }

    override fun exitQueueingClicked() {
        GliaLogger.logCallScreenButtonClicked(ButtonNames.CLOSE)
        dialogController.showExitQueueDialog()
    }

    override fun onResume() {
        Logger.d(TAG, "onResume\n")
        onResumeSetup()
    }

    private fun subscribeToConnectionStatus() {
        connectionDisposable.clear()
        deviceMonitor.networkState
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(::handleNetworkStateChange)
            .also(connectionDisposable::add)
    }

    private fun onResumeSetup() {
        showLandscapeControls()
        subscribeToMediaUpgradeEvents()
        subscribeToConnectionStatus()
    }

    private fun subscribeToMediaUpgradeEvents() {
        mediaUpgradeDisposable.addAll(acceptMediaUpgradeOfferUseCase.result.subscribe(::handleMediaUpgradeAcceptResult))
    }

    private fun handleMediaUpgradeAcceptResult(it: MediaUpgradeOffer) {
        Logger.d(TAG, "upgradeOfferChoiceSubmitSuccess")
        val mediaType: MediaType = if (it.video != null && it.video != MediaDirection.NONE) {
            MediaType.VIDEO
        } else {
            MediaType.AUDIO
        }
        emitViewState(callState.changeRequestedMediaType(mediaType))
    }

    override fun chatButtonClicked() {
        GliaLogger.logCallScreenButtonClicked(ButtonNames.CHAT)
        openChat()
    }

    private fun openChat() {
        updateFromCallScreenUseCase(true)
        view?.navigateToChat()
        onDestroy(true)
        messagesNotSeenHandler.callChatButtonClicked()
    }

    override fun onUserInteraction() {
        if (view == null) {
            return
        }
        showLandscapeControls()
    }

    override fun minimizeButtonClicked() {
        GliaLogger.logCallScreenButtonClicked(ButtonNames.MINIMIZE)
        minimizeHandler.minimize()
    }

    override fun muteButtonClicked() {
        toggleVisitorAudioMediaStateUseCase()
    }

    override fun videoButtonClicked() {
        toggleVisitorVideoMediaStateUseCase()
    }

    override fun flipVideoButtonClicked() {
        flipVisitorCameraUseCase()
    }

    private fun onNewOperatorMediaState(operatorMediaState: MediaState, isCallEnded: Boolean) {
        if (!isQueueingOrLiveEngagementUseCase.hasOngoingLiveEngagement) return
        Logger.d(TAG, "newOperatorMediaState: $operatorMediaState")
        // During a transfer all operator media comes from the previous operator's call, which ends after the transfer starts.
        // Only the new operator's pickup ends the transfer, so until then the screen stays on it and the chat does not open.
        when {
            operatorMediaState.video == null && !operatorMediaState.hasConnectedAudio -> onOperatorMediaStateUnknown(isCallEnded)
            callState.isTransferring -> Logger.d(TAG, "newOperatorMediaState: the previous operator's call, ignored")
            operatorMediaState.video != null -> onOperatorMediaStateVideo(operatorMediaState)
            else -> onOperatorMediaStateAudio(operatorMediaState)
        }
    }

    override fun onSpeakerButtonPressed() {
        val shouldOnSpeaker = !callState.isSpeakerOn

        emitViewState(callState.speakerValueChanged(shouldOnSpeaker))
        turnSpeakerphoneUseCase(on = shouldOnSpeaker)

        GliaLogger.logCallScreenButtonClicked(if (shouldOnSpeaker) ButtonNames.SPEAKER_ON else ButtonNames.SPEAKER_OFF)
    }

    override fun shouldShowMediaEngagementView(upgradeToCall: Boolean): Boolean {
        return shouldShowMediaEngagementViewUseCase.execute(upgradeToCall)
    }

    override fun onBackClicked() {
        GliaLogger.logCallScreenButtonClicked(ButtonNames.NAVIGATION_BACK)
        updateFromCallScreenUseCase(false)
        onDestroy(true)
    }

    @Synchronized
    private fun emitViewState(state: CallState) {
        if (setState(state) && view != null) {
            Logger.d(TAG, "Emit state:\n$state")
            view?.emitState(callState)
        }
    }

    @Synchronized
    private fun setState(state: CallState): Boolean {
        if (callState == state) return false
        callState = state
        return true
    }

    private fun createInactivityTimerStatusListener(): RawTimerStatusListener {
        return object : RawTimerStatusListener {
            override fun onNewRawTimerValue(timerValue: Int) {
                if (callState.isVideoCall) {
                    Logger.d(TAG, "inactivityTimer onNewTimerValue: $timerValue")
                    emitViewState(callState.landscapeControlsVisibleChanged(timerValue < MAX_IDLE_TIME))
                }
                if (timerValue >= MAX_IDLE_TIME) {
                    inactivityTimeCounter.stop()
                }
            }

            override fun onRawTimerCancelled() {}
        }
    }

    private fun createConnectingTimerStatusListener(): RawTimerStatusListener {
        return object : RawTimerStatusListener {
            override fun onNewRawTimerValue(timerValue: Int) {
                if (callState.isCallOngoingAndOperatorIsConnecting) {
                    emitViewState(callState.connectingTimerValueChanged(TimeUnit.MILLISECONDS.toSeconds(timerValue.toLong()).toString()))
                }
            }

            override fun onRawTimerCancelled() {}
        }
    }

    private fun initMessagesNotSeenCallback() {
        messagesNotSeenHandlerListener = MessagesNotSeenHandlerListener {
            emitViewState(callState.changeNumberOfMessages(it))
        }
    }

    private fun showEndEngagementDialog() {
        if (callState.isMediaEngagementStarted) {
            dialogController.showEndEngagementDialog()
        }
    }

    private fun restartInactivityTimeCounter() {
        inactivityTimeCounter.startNew(INACTIVITY_TIMER_DELAY_VALUE, INACTIVITY_TIMER_TICKER_VALUE)
    }

    private fun stop() {
        Logger.d(TAG, "Stop, engagement ended")
        endEngagementUseCase()
        closeScreen()
    }

    private fun closeScreen() {
        mediaUpgradeDisposable.clear()
        connectionDisposable.clear()
        emitViewState(callState.stop())
    }

    private fun onOperatorMediaStateVideo(operatorMediaState: MediaState) {
        Logger.d(TAG, "newOperatorMediaState: video")
        emitViewState(callState.videoCallOperatorVideoStarted(operatorMediaState, callDuration ?: DateUtils.formatElapsedTime(0)))
        connectingTimerCounter.stop()
    }

    private fun onOperatorMediaStateAudio(operatorMediaState: MediaState) {
        Logger.d(TAG, "newOperatorMediaState: audio")
        emitViewState(callState.audioCallStarted(operatorMediaState, callDuration ?: DateUtils.formatElapsedTime(0)))
        connectingTimerCounter.stop()
    }

    private fun onOperatorMediaStateUnknown(isCallEnded: Boolean) {
        Logger.d(TAG, "newOperatorMediaState: null")
        // A transfer stays until the new operator picks up, as onNewOperatorMediaState explains.
        if (callState.isMediaEngagementStarted && !callState.isTransferring) {
            emitViewState(callState.backToOngoing())
        }
        if (!connectingTimerCounter.isRunning) {
            connectingTimerCounter.startNew(Constants.CALL_TIMER_DELAY, Constants.CALL_TIMER_INTERVAL_VALUE)
        }
        if (isCallEnded && !callState.isTransferring) onCallEnded()
    }

    private fun onEngagementStateChanged(state: State) {
        when (state) {
            is State.EngagementStarted -> newEngagementLoaded()
            is State.Update -> handleEngagementStateUpdate(state.updateState)
            is State.QueueUnstaffed, is State.UnexpectedErrorHappened -> {
                emitViewState(callState.changeVisibility(false))
            }

            // Not stop(): the queue is already left, so ending again would report a false engagement end.
            is State.QueueingCanceled -> {
                closeScreen()
                view?.closeAfterQueueLeft()
            }

            else -> {
                //no op
            }
        }
    }

    private fun handleEngagementStateUpdate(state: EngagementUpdateState) {
        val isTransferEnded = callState.isTransferring &&
            (state is EngagementUpdateState.OperatorChanged || state is EngagementUpdateState.OperatorConnected)
        when (state) {
            is EngagementUpdateState.Ongoing -> onEngagementOngoing(state.operator)
            is EngagementUpdateState.OperatorChanged -> onOperatorChanged(state.operator)
            is EngagementUpdateState.OperatorConnected -> onOperatorConnected(state.operator)
            EngagementUpdateState.Transferring -> onTransferring()
        }
        if (isTransferEnded) onTransferEnded()
    }

    // Core sends a joining or rejoining call as DISCONNECTED audio, so only empty media means the new operator has no call.
    // The new operator's media may never be sent after the pickup, so this cannot wait for it.
    private fun onTransferEnded() {
        if (latestOperatorMedia?.hasMedia == false) onCallEnded()
    }

    // This controller outlives the call screen, so a later call would show the old speaker choice.
    // The audio side forgets the choice when the call ends, so only the button is reset here.
    private fun onCallEnded() {
        emitViewState(callState.speakerValueChanged(false))
        openChatAfterCallEnded()
    }

    // Once the operator's call has ended, the call screen has nothing to show, so it opens the chat as the Chat button does.
    // Call Visualizer has no chat. Without a view the visitor is not on the call screen,
    // and opening the chat would mark them as coming from it. Opening the chat releases the view, so it runs only once.
    private fun openChatAfterCallEnded() {
        if (view == null || callState.isCallVisualizer) return
        Logger.i(TAG, "The operator's call ended, opening the chat")
        openChat()
    }

    private fun onEngagementOngoing(operator: Operator) {
        if (callState.callStatus !is EngagementOngoingAudioCallStarted && callState.callStatus !is EngagementOngoingVideoCallStarted) {
            onOperatorConnected(operator)
        }
    }

    private fun onOperatorConnected(operator: Operator) {
        val name = operator.formattedName
        val imageUrl = operator.imageUrl
        operatorConnected(name, imageUrl)
    }

    private fun onOperatorChanged(operator: Operator) {
        val name = operator.formattedName
        val imageUrl = operator.imageUrl
        operatorChanged(name, imageUrl)
    }

    private fun operatorChanged(operatorName: String, profileImgUrl: String?) {
        emitViewState(callState.operatorConnecting(operatorName, profileImgUrl))
    }

    // Until the operator's media arrives, the call type is unknown. Guessing video here showed
    // the video layout for a moment on every accepted audio call.
    private fun operatorConnected(operatorName: String, profileImgUrl: String?) {
        when {
            callState.isAudioCall -> onOperatorConnectedAndAudioCallOngoing(operatorName, profileImgUrl)
            callState.isVideoCall -> onOperatorConnectedAndVideoCallOngoing(operatorName, profileImgUrl)
            else -> emitViewState(callState.operatorConnecting(operatorName, profileImgUrl))
        }
    }

    private fun onOperatorConnectedAndVideoCallOngoing(
        operatorName: String,
        profileImgUrl: String?
    ) {
        emitViewState(
            callState
                .operatorConnecting(operatorName, profileImgUrl)
                .videoCallOperatorVideoStarted(callState.callStatus.operatorMediaState, callState.callStatus.time)
        )
    }

    private fun onOperatorConnectedAndAudioCallOngoing(operatorName: String, profileImgUrl: String?) {
        emitViewState(
            callState.operatorConnecting(operatorName, profileImgUrl)
                .audioCallStarted(callState.callStatus.operatorMediaState, callState.callStatus.time)
        )
    }

    private fun onTransferring() {
        emitViewState(callState.setTransferring())
    }

    private fun showLandscapeControls() {
        emitViewState(callState.landscapeControlsVisibleChanged(true))
        restartInactivityTimeCounter()
    }

    private fun minimizeView() {
        view?.minimizeView()
        onDestroy(true)
    }

    private fun handleNetworkStateChange(networkState: NetworkState) {
        when (networkState) {
            NetworkState.CONNECTED -> view?.dismissConnectionSnackBar()
            NetworkState.DISCONNECTED -> view?.showConnectionSnackBar()
        }
    }
}
