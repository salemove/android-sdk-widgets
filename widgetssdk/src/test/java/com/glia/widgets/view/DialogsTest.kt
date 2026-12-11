package com.glia.widgets.view

import android.mockk
import android.unMockk
import com.glia.telemetry_lib.DialogNames
import com.glia.telemetry_lib.EventAttribute
import com.glia.telemetry_lib.GliaLogger
import com.glia.telemetry_lib.LogEvents
import com.glia.telemetry_lib.StringAttribute
import io.mockk.slot
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class DialogsTest {

    @Before
    fun setUp() {
        GliaLogger.mockk()
    }

    @After
    fun tearDown() {
        GliaLogger.unMockk()
    }

    @Test
    fun `dismiss listener logs dialog closed when Android passes a null dialog`() {
        Dialogs.logDialogDismissed(DialogNames.VISITOR_CODE).invoke(null)

        val attributeSlot = slot<Map<StringAttribute, String>>()
        verify(exactly = 1) {
            GliaLogger.i(event = eq(LogEvents.DIALOG_CLOSED), message = isNull<String>(), attributes = capture(attributeSlot))
        }
        assertEquals(mapOf(EventAttribute.DialogName to DialogNames.VISITOR_CODE), attributeSlot.captured)
    }
}
