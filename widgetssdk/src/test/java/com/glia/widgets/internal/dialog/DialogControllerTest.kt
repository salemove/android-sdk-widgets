package com.glia.widgets.internal.dialog

import com.glia.widgets.engagement.domain.MediaUpgradeOfferData
import com.glia.widgets.helper.Logger
import com.glia.widgets.internal.dialog.model.DialogState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.clearInvocations
import org.mockito.kotlin.mock
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoMoreInteractions

class DialogControllerTest {
    private lateinit var callback: DialogContract.Controller.Callback
    private lateinit var controller: DialogController

    @Before
    fun setUp() {
        Logger.setIsDebug(false)
        callback = mock()
        controller = DialogController()
        controller.addCallback(callback)
    }

    @Test
    fun dismissMediaUpgradeDialog_returnsTrue_whenOfferShownAloneOnScreen() {
        val data: MediaUpgradeOfferData = mock()
        controller.showUpgradeDialog(data)

        assertTrue(controller.dismissMediaUpgradeDialog())

        val captor = argumentCaptor<DialogState>()
        verify(callback, times(2)).emitDialogState(captor.capture())
        assertEquals(listOf(DialogState.MediaUpgrade(data), DialogState.None), captor.allValues)
    }

    @Test
    fun dismissMediaUpgradeDialog_returnsFalse_whenAnotherDialogTakesOfferPlace() {
        controller.showEndEngagementDialog()
        controller.showUpgradeDialog(mock())
        clearInvocations(callback)

        assertFalse(controller.dismissMediaUpgradeDialog())

        val captor = argumentCaptor<DialogState>()
        verify(callback, times(2)).emitDialogState(captor.capture())
        assertEquals(listOf(DialogState.None, DialogState.EndEngagement), captor.allValues)
    }

    @Test
    fun dismissMediaUpgradeDialog_returnsFalse_andDropsOfferQueuedBehindAnotherDialog() {
        controller.showUpgradeDialog(mock())
        controller.showEndEngagementDialog()
        clearInvocations(callback)

        assertFalse(controller.dismissMediaUpgradeDialog())
        controller.dismissCurrentDialog()

        verify(callback).emitDialogState(DialogState.None)
        verifyNoMoreInteractions(callback)
    }
}
