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

    private fun audio(status: Media.Status): Audio = mock { on { this.status } doReturn status }

    private fun mediaState(audio: Audio?): MediaState = object : MediaState {
        override fun getVideo(): Video? = null
        override fun getAudio(): Audio? = audio
    }
}
