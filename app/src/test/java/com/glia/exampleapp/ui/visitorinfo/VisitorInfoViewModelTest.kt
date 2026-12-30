package com.glia.exampleapp.ui.visitorinfo

import com.glia.widgets.GliaWidgets
import com.glia.widgets.GliaWidgetsException
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.callbacks.OnResult
import com.glia.widgets.visitor.VisitorInfo
import com.glia.widgets.visitor.VisitorInfoUpdateRequest
import com.glia.widgets.visitor.VisitorInfoUpdateRequest.CustomAttributesUpdateMethod
import com.glia.widgets.visitor.VisitorInfoUpdateRequest.NoteUpdateMethod
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VisitorInfoViewModelTest {

    private val onLoaded = slot<OnResult<VisitorInfo>>()
    private val request = slot<VisitorInfoUpdateRequest>()
    private val onSaved = slot<OnComplete>()
    private val onError = slot<OnError>()
    private lateinit var viewModel: VisitorInfoViewModel

    @Before
    fun setUp() {
        mockkStatic(GliaWidgets::class)
        justRun { GliaWidgets.getVisitorInfo(capture(onLoaded), any()) }
        justRun { GliaWidgets.updateVisitorInfo(capture(request), capture(onSaved), capture(onError)) }
        viewModel = VisitorInfoViewModel()
        onLoaded.captured.onResult(
            VisitorInfo(name = "name", email = "email", customAttributes = mapOf("b" to "2", "a" to "1"), banned = false, id = "id")
        )
    }

    @After
    fun tearDown() {
        unmockkStatic(GliaWidgets::class)
    }

    @Test
    fun `loaded attributes are sorted by key and are not a change`() {
        val state = viewModel.uiState.value

        assertEquals(listOf("a" to "1", "b" to "2"), state.fields.customAttributes.map { it.key to it.value })
        assertEquals("id", state.visitorId)
        assertFalse(state.hasChanges)
    }

    @Test
    fun `save sends the changed fields and clears the emptied ones`() {
        viewModel.edit { copy(email = "", phone = "123") }
        viewModel.addAttribute()
        viewModel.editAttribute(viewModel.uiState.value.fields.customAttributes.last().copy(key = "c", value = "3"))
        viewModel.addAttribute()
        assertTrue(viewModel.uiState.value.hasChanges)

        viewModel.save()

        assertEquals(
            VisitorInfoUpdateRequest(
                name = null,
                email = "",
                phone = "123",
                noteUpdateMethod = NoteUpdateMethod.REPLACE,
                customAttributes = mapOf("a" to "1", "b" to "2", "c" to "3"),
                customAttrsUpdateMethod = CustomAttributesUpdateMethod.MERGE
            ),
            request.captured
        )
    }

    @Test
    fun `the screen closes only after a successful save`() {
        viewModel.save()
        onError.captured.onError(mockk<GliaWidgetsException> { every { message } returns "reason" })

        assertEquals("reason", viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isSaved)
        assertFalse(viewModel.uiState.value.isSaving)

        viewModel.save()
        onSaved.captured.onComplete()

        assertTrue(viewModel.uiState.value.isSaved)
    }

    @Test
    fun `removeAttribute removes only that row`() {
        viewModel.removeAttribute(viewModel.uiState.value.fields.customAttributes.first().id)

        assertEquals(listOf("b"), viewModel.uiState.value.fields.customAttributes.map { it.key })
    }
}
