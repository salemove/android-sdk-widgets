package com.glia.widgets.internal.audio

import com.glia.widgets.helper.Logger
import com.glia.widgets.helper.TAG
import com.twilio.audioswitch.AudioDevice
import com.twilio.audioswitch.AudioSwitch
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.disposables.CompositeDisposable

/**
 * Routes call audio and keeps the visitor's speaker choice for the whole call, through rejoins and transfers.
 * The choice is forgotten when the call ends, so a later audio upgrade starts on the default device.
 */
internal class AudioControlManager(createAudioSwitch: () -> AudioSwitch) {
    private val audioSwitch: AudioSwitch by lazy(createAudioSwitch)
    private val disposable: CompositeDisposable = CompositeDisposable()
    private var isSpeakerChosen: Boolean = false

    fun init(audioStarted: Flowable<Boolean>) {
        disposable.add(
            audioStarted.subscribe(
                { if (it) activate() else deactivate() },
                { Logger.e(TAG, "Audio state stream failed", it) }
            )
        )
    }

    fun turnOnSpeakerphone() {
        isSpeakerChosen = true
        selectSpeakerphone()
    }

    fun turnOffSpeakerphone() {
        isSpeakerChosen = false
        // Selecting a device saves it as the user's choice, so a Bluetooth headset connected later
        // would not take the audio. Null returns to the automatic order.
        audioSwitch.selectDevice(null)
    }

    fun dispose() {
        disposable.clear()
    }

    private fun activate() {
        audioSwitch.start()
        audioSwitch.activate()
        restoreSpeakerphone(audioSwitch.selectedAudioDevice)
    }

    // Audio stops only when the call ends. Rejoins and transfers keep it started.
    // AudioSwitch keeps the selected device after deactivation, so the choice is cleared here.
    private fun deactivate() {
        audioSwitch.deactivate()
        forgetSpeakerChoice()
    }

    // Only the earpiece gives way. Wired headphones and Bluetooth keep the audio.
    private fun restoreSpeakerphone(selectedDevice: AudioDevice?) {
        if (isSpeakerChosen && selectedDevice is AudioDevice.Earpiece) {
            Logger.i(TAG, "Call audio moved back to the speaker")
            selectSpeakerphone()
        }
    }

    private fun selectSpeakerphone() {
        audioSwitch.availableAudioDevices.find { it is AudioDevice.Speakerphone }?.let { audioSwitch.selectDevice(it) }
    }

    private fun forgetSpeakerChoice() {
        if (!isSpeakerChosen) return
        isSpeakerChosen = false
        audioSwitch.selectDevice(null)
    }
}
