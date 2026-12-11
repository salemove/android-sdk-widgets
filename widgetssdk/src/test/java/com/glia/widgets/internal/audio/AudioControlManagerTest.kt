package com.glia.widgets.internal.audio

import com.glia.widgets.helper.Logger
import com.twilio.audioswitch.AudioDevice
import com.twilio.audioswitch.AudioSwitch
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import io.reactivex.rxjava3.processors.PublishProcessor
import org.junit.Before
import org.junit.Test

class AudioControlManagerTest {
    // AudioSwitch is the OS audio boundary. Its devices have internal constructors, so they are mocks too.
    private val earpiece: AudioDevice.Earpiece = mockk()
    private val speakerphone: AudioDevice.Speakerphone = mockk()
    private val wiredHeadset: AudioDevice.WiredHeadset = mockk()
    private val bluetoothHeadset: AudioDevice.BluetoothHeadset = mockk()
    private val audioSwitch: AudioSwitch = mockk(relaxed = true)

    private val audioStarted = PublishProcessor.create<Boolean>()
    private val manager = AudioControlManager { audioSwitch }

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
        givenDevices(selected = earpiece, earpiece, speakerphone)
        manager.init(audioStarted)
    }

    @Test
    fun `audio start starts and activates the audio switch`() {
        audioStarted.onNext(true)

        verifyOrder {
            audioSwitch.start(any())
            audioSwitch.activate()
        }
    }

    @Test
    fun `turnOnSpeakerphone selects the speaker`() {
        audioStarted.onNext(true)

        manager.turnOnSpeakerphone()

        verify(exactly = 1) { audioSwitch.selectDevice(speakerphone) }
    }

    @Test
    fun `turnOffSpeakerphone returns to the automatic device order`() {
        audioStarted.onNext(true)

        manager.turnOffSpeakerphone()

        verify(exactly = 1) { audioSwitch.selectDevice(null) }
        verify(exactly = 0) { audioSwitch.selectDevice(earpiece) }
    }

    @Test
    fun `call end forgets the speaker choice`() {
        audioStarted.onNext(true)
        manager.turnOnSpeakerphone()

        audioStarted.onNext(false)

        verifyOrder {
            audioSwitch.deactivate()
            audioSwitch.selectDevice(null)
        }

        audioStarted.onNext(true)

        verify(exactly = 1) { audioSwitch.selectDevice(speakerphone) }
    }

    @Test
    fun `speaker choice holds while the audio stays started`() {
        audioStarted.onNext(true)

        manager.turnOnSpeakerphone()

        verify(exactly = 1) { audioSwitch.selectDevice(speakerphone) }
        verify(exactly = 0) { audioSwitch.deactivate() }
        verify(exactly = 0) { audioSwitch.selectDevice(null) }
    }

    @Test
    fun `speaker chosen before audio starts is selected when audio starts`() {
        givenDevices(selected = null)
        manager.turnOnSpeakerphone()
        verify(exactly = 0) { audioSwitch.selectDevice(any()) }

        givenDevices(selected = earpiece, earpiece, speakerphone)
        audioStarted.onNext(true)

        verifyOrder {
            audioSwitch.activate()
            audioSwitch.selectDevice(speakerphone)
        }
    }

    @Test
    fun `speaker chosen before audio starts keeps wired headphones selected`() {
        givenDevices(selected = null)
        manager.turnOnSpeakerphone()
        givenDevices(selected = wiredHeadset, wiredHeadset, speakerphone)

        audioStarted.onNext(true)

        verify(exactly = 0) { audioSwitch.selectDevice(any()) }
    }

    @Test
    fun `speaker chosen before audio starts keeps bluetooth selected`() {
        givenDevices(selected = null)
        manager.turnOnSpeakerphone()
        givenDevices(selected = bluetoothHeadset, bluetoothHeadset, earpiece, speakerphone)

        audioStarted.onNext(true)

        verify(exactly = 0) { audioSwitch.selectDevice(any()) }
    }

    @Test
    fun `call end without a speaker choice selects no device`() {
        audioStarted.onNext(true)

        audioStarted.onNext(false)

        verify(exactly = 1) { audioSwitch.deactivate() }
        verify(exactly = 0) { audioSwitch.selectDevice(any()) }
    }

    @Test
    fun `audio restart after the speaker is turned off does not select the speaker`() {
        audioStarted.onNext(true)
        manager.turnOnSpeakerphone()
        manager.turnOffSpeakerphone()
        audioStarted.onNext(false)

        audioStarted.onNext(true)

        verify(exactly = 1) { audioSwitch.selectDevice(speakerphone) }
        verify(exactly = 1) { audioSwitch.selectDevice(null) }
    }

    private fun givenDevices(selected: AudioDevice?, vararg devices: AudioDevice) {
        every { audioSwitch.availableAudioDevices } returns devices.toList()
        every { audioSwitch.selectedAudioDevice } returns selected
    }
}
