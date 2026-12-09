package com.glia.widgets.call

import com.glia.androidsdk.comms.Audio
import com.glia.androidsdk.comms.Media
import com.glia.androidsdk.comms.MediaState
import com.glia.androidsdk.comms.Video
import com.glia.widgets.engagement.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class CallStateTest {
    private val queuedAudioCall: CallState = CallState.initial(false).initCall(MediaType.AUDIO)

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

    private fun audio(status: Media.Status): Audio = mock { on { this.status } doReturn status }

    private fun mediaState(audio: Audio?): MediaState = object : MediaState {
        override fun getVideo(): Video? = null
        override fun getAudio(): Audio? = audio
    }
}
