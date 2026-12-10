package com.glia.widgets.call

import com.glia.androidsdk.comms.Audio
import com.glia.androidsdk.comms.Media
import com.glia.androidsdk.comms.MediaState
import com.glia.androidsdk.comms.Video
import com.glia.widgets.engagement.MediaType
import com.glia.widgets.helper.Logger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class CallStateTest {
    private val queuedAudioCall: CallState = CallState.initial(false).initCall(MediaType.AUDIO)

    // Debug logs go to android.util.Log, which does not run in a plain JVM test.
    @Before
    fun setUp() {
        Logger.setIsDebug(false)
    }

    @Test
    fun `a disconnected visitor audio is not muted and keeps the mute button disabled without a call`() {
        val state = audioCallState(isCallVisualizer = false)
            .backToOngoing()
            .visitorMediaStateChanged(mediaState(audio(Media.Status.DISCONNECTED)))

        assertFalse(state.isMuted)
        assertEquals(CallState.ViewState.DISABLE, state.muteButtonViewState)
    }

    @Test
    fun `an operator whose call never connected shows as connected and enables chat`() {
        val state = queuedAudioCall.operatorConnecting("Operator", "https://example.com/operator.png")

        assertOperatorShownWithoutCall(state)
    }

    @Test
    fun `an operator whose call ended shows as connected and enables chat`() {
        val state = audioCallState(isCallVisualizer = false).backToOngoing()

        assertOperatorShownWithoutCall(state)
    }

    @Test
    fun `a call that ends in Call Visualizer keeps the chat button hidden`() {
        val state = audioCallState(isCallVisualizer = true).backToOngoing()

        assertEquals(CallState.ViewState.HIDE, state.chatButtonViewState)
    }

    @Test
    fun `a transfer disables chat`() {
        val state = audioCallState(isCallVisualizer = false).setTransferring()

        assertEquals(CallState.ViewState.DISABLE, state.chatButtonViewState)
    }

    @Test
    fun `a transfer in Call Visualizer keeps the chat button hidden`() {
        val state = audioCallState(isCallVisualizer = true).setTransferring()

        assertEquals(CallState.ViewState.HIDE, state.chatButtonViewState)
    }

    @Test
    fun `the call coming back after it ended shows the audio call again`() {
        val state = audioCallState(isCallVisualizer = false)
            .backToOngoing()
            .audioCallStarted(mediaState(audio(Media.Status.PLAYING)), "00:00")

        assertTrue(state.isAudioCall())
        assertEquals("Operator", state.callStatus.formattedOperatorName)
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
        assertEquals(CallState.ViewState.SHOW, state.muteButtonViewState)
        assertTrue(state.showCallTimerView())
    }

    @Test
    fun `a queued call shows the queue texts and disables chat`() {
        assertTrue(queuedAudioCall.showContinueBrowsingView())
        assertTrue(queuedAudioCall.showCompanyNameView())
        assertTrue(queuedAudioCall.showOperatorStatusViewRippleAnimation())
        assertFalse(queuedAudioCall.showOperatorNameView())
        assertEquals(CallState.ViewState.DISABLE, queuedAudioCall.chatButtonViewState)
    }

    @Test
    fun `paused operator video shows the operator status view instead of the video`() {
        val state = videoCallState(operatorVideo = Media.Status.PAUSED)

        assertTrue(state.showOperatorStatusView())
        assertFalse(state.showOperatorVideo())
    }

    @Test
    fun `playing operator video shows the video instead of the operator status view`() {
        val state = videoCallState(operatorVideo = Media.Status.PLAYING)

        assertFalse(state.showOperatorStatusView())
        assertTrue(state.showOperatorVideo())
    }

    @Test
    fun `hold shows the operator status view while the operator video is paused`() {
        val state = videoCallState(operatorVideo = Media.Status.PAUSED).setOnHold(true)

        assertTrue(state.showOperatorStatusView())
        assertFalse(state.showOperatorVideo())
    }

    @Test
    fun `hold shows the operator status view while the operator video is playing`() {
        val state = videoCallState(operatorVideo = Media.Status.PLAYING).setOnHold(true)

        assertTrue(state.showOperatorStatusView())
        assertFalse(state.showOperatorVideo())
    }

    @Test
    fun `hold shows the video button as off while the visitor video plays`() {
        val state = videoCallState(operatorVideo = Media.Status.PLAYING)
            .visitorMediaStateChanged(mediaState(Media.Status.PLAYING))
            .setOnHold(true)

        assertTrue(state.hasVideo)
        assertFalse(state.isVideoButtonActivated())
    }

    @Test
    fun `off hold the video button is on while the visitor video plays`() {
        val state = videoCallState(operatorVideo = Media.Status.PLAYING)
            .visitorMediaStateChanged(mediaState(Media.Status.PLAYING))

        assertTrue(state.isVideoButtonActivated())
    }

    @Test
    fun `off hold the video button is off while the visitor video is paused`() {
        val state = videoCallState(operatorVideo = Media.Status.PLAYING)
            .visitorMediaStateChanged(mediaState(Media.Status.PAUSED))

        assertFalse(state.isVideoButtonActivated())
    }

    @Test
    fun `a queued call without visitor media is not muted and keeps the mute button disabled`() {
        val state = queuedAudioCall.visitorMediaStateChanged(null)

        assertFalse(state.isMuted)
        assertEquals(CallState.ViewState.DISABLE, state.muteButtonViewState)
    }

    @Test
    fun `a queued call with visitor media but no audio is not muted`() {
        val state = queuedAudioCall.visitorMediaStateChanged(mediaState(audio = null))

        assertFalse(state.isMuted)
        assertEquals(CallState.ViewState.DISABLE, state.muteButtonViewState)
    }

    @Test
    fun `paused visitor audio is muted`() {
        val state = queuedAudioCall.visitorMediaStateChanged(mediaState(audio(Media.Status.PAUSED)))

        assertTrue(state.isMuted)
    }

    @Test
    fun `playing visitor audio is not muted`() {
        val state = queuedAudioCall.visitorMediaStateChanged(mediaState(audio(Media.Status.PLAYING)))

        assertFalse(state.isMuted)
    }

    private fun videoCallState(operatorVideo: Media.Status): CallState = CallState.initial(false)
        .changeVisibility(true)
        .operatorConnecting("Operator", null)
        .videoCallOperatorVideoStarted(mediaState(operatorVideo), "00:01")

    private fun mediaState(videoStatus: Media.Status): MediaState {
        val audio: Audio = mock { on { status } doReturn Media.Status.PLAYING }
        val video: Video = mock { on { status } doReturn videoStatus }
        return object : MediaState {
            override fun getAudio(): Audio = audio
            override fun getVideo(): Video = video
        }
    }

    private fun assertOperatorShownWithoutCall(state: CallState) {
        assertEquals("Operator", state.callStatus.formattedOperatorName)
        assertEquals("https://example.com/operator.png", state.callStatus.operatorProfileImageUrl)
        assertTrue(state.showOperatorStatusView())
        assertTrue(state.showOperatorNameView())
        assertEquals(CallState.ViewState.SHOW, state.chatButtonViewState)
        // The queue texts and the queue ripple must not show while an operator is in the engagement.
        assertFalse(state.showContinueBrowsingView())
        assertFalse(state.showCompanyNameView())
        assertFalse(state.showOperatorStatusViewRippleAnimation())
        // There is no call to time, mute or route to the speaker.
        assertFalse(state.showCallTimerView())
        assertEquals(CallState.ViewState.DISABLE, state.muteButtonViewState)
        assertEquals(CallState.ViewState.DISABLE, state.speakerButtonViewState)
    }

    private fun audioCallState(isCallVisualizer: Boolean): CallState = CallState.initial(isCallVisualizer)
        .initCall(MediaType.AUDIO)
        .operatorConnecting("Operator", "https://example.com/operator.png")
        .audioCallStarted(mediaState(audio(Media.Status.PLAYING)), "00:01")

    private fun audio(status: Media.Status): Audio = mock { on { this.status } doReturn status }

    private fun mediaState(audio: Audio?): MediaState = object : MediaState {
        override fun getVideo(): Video? = null
        override fun getAudio(): Audio? = audio
    }
}
