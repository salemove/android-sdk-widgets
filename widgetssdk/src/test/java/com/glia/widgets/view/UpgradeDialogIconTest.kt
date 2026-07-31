package com.glia.widgets.view

import android.content.Context
import android.view.ContextThemeWrapper
import com.glia.androidsdk.GliaException
import com.glia.androidsdk.comms.MediaDirection
import com.glia.androidsdk.comms.MediaUpgradeOffer
import com.glia.widgets.R
import com.glia.widgets.helper.applyGliaThemeOverlays
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import java.util.function.Consumer

@RunWith(RobolectricTestRunner::class)
internal class UpgradeDialogIconTest {

    private val oneWayVideo: MediaUpgradeOffer = TestMediaUpgradeOffer(video = MediaDirection.ONE_WAY)
    private val twoWayVideo: MediaUpgradeOffer = TestMediaUpgradeOffer(video = MediaDirection.TWO_WAY)
    private val audio: MediaUpgradeOffer = TestMediaUpgradeOffer(audio = MediaDirection.TWO_WAY, video = MediaDirection.NONE)

    private val defaultTheme: Context
        get() = ContextThemeWrapper(RuntimeEnvironment.getApplication(), R.style.Theme_Glia_Internal)

    private val customizedTheme: Context
        get() = defaultTheme.apply {
            applyGliaThemeOverlays(includeLegacyOverlay = false, customizationStyle = R.style.Test_Glia_Customization_UpgradeIcons)
        }

    @Test
    fun `SDK icons are used when the theme is not customized`() {
        assertEquals(R.drawable.ic_baseline_videocam, defaultTheme.upgradeDialogIcon(oneWayVideo))
        assertEquals(R.drawable.ic_baseline_videocam, defaultTheme.upgradeDialogIcon(twoWayVideo))
        assertEquals(R.drawable.ic_baseline_mic, defaultTheme.upgradeDialogIcon(audio))
    }

    @Test
    fun `video offers use gliaIconUpgradeVideoDialog`() {
        assertEquals(R.drawable.glia_test_customization_icon, customizedTheme.upgradeDialogIcon(oneWayVideo))
        assertEquals(R.drawable.glia_test_customization_icon, customizedTheme.upgradeDialogIcon(twoWayVideo))
    }

    @Test
    fun `audio offers use gliaIconUpgradeAudioDialog`() {
        assertEquals(R.drawable.glia_test_legacy_icon, customizedTheme.upgradeDialogIcon(audio))
    }

    private class TestMediaUpgradeOffer(
        audio: MediaDirection? = null,
        video: MediaDirection? = null,
    ) : MediaUpgradeOffer("offer_id", audio, video) {
        override fun accept(callback: Consumer<GliaException>?) {}

        override fun decline(callback: Consumer<GliaException>?) {}
    }
}
