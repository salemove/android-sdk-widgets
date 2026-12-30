package com.glia.exampleapp.ui.settings

import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.data.GliaConfiguration
import com.glia.widgets.GliaWidgets
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.callbacks.OnResult
import com.glia.widgets.queue.Queue
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsViewModelTest {

    private val saved: GliaConfiguration = GliaConfiguration(siteId = "site")
    private val configuration: MutableStateFlow<GliaConfiguration> = MutableStateFlow(saved)
    private val appState: AppState = mockk(relaxed = true) { every { configuration } returns this@SettingsViewModelTest.configuration }
    private val onResult = slot<OnResult<Collection<Queue>>>()
    private val onError = slot<OnError>()
    private lateinit var viewModel: SettingsViewModel

    @Before
    fun setUp() {
        mockkStatic(GliaWidgets::class)
        justRun { GliaWidgets.getQueues(capture(onResult), capture(onError)) }
        viewModel = SettingsViewModel(appState)
    }

    @After
    fun tearDown() {
        unmockkStatic(GliaWidgets::class)
    }

    private fun queue(id: String, name: String): Queue = Queue(id, name, false, 0, emptyList(), Queue.Status.OPEN)

    @Test
    fun `edits reach the app only on save`() {
        viewModel.edit { copy(companyName = "company") }
        verify(exactly = 0) { appState.save(any()) }

        viewModel.save()

        verify { appState.save(saved.copy(companyName = "company")) }
    }

    @Test
    fun `a deep link replaces the open draft`() {
        viewModel.edit { copy(companyName = "company") }

        configuration.value = saved.copy(siteId = "linked")

        assertEquals(saved.copy(siteId = "linked"), viewModel.uiState.value.draft)
    }

    @Test
    fun `queue picker sorts the queues by name and fills the queue ID`() {
        viewModel.openQueuePicker()
        assertEquals(QueuesState.Loading, viewModel.uiState.value.queues)

        onResult.captured.onResult(listOf(queue("1", "b"), queue("2", "a")))
        assertEquals(QueuesState.Loaded(listOf(queue("2", "a"), queue("1", "b"))), viewModel.uiState.value.queues)

        viewModel.selectQueue(queue("2", "a"))
        assertNull(viewModel.uiState.value.queues)
        assertEquals("2", viewModel.uiState.value.draft.queueId)
    }

    @Test
    fun `queue picker shows an error thrown before the SDK is configured`() {
        every { GliaWidgets.getQueues(any(), any()) } throws IllegalStateException("not initialized")

        viewModel.openQueuePicker()

        assertEquals(QueuesState.Failed("not initialized"), viewModel.uiState.value.queues)
    }

    @Test
    fun `a late result does not open the closed queue picker`() {
        viewModel.openQueuePicker()
        viewModel.closeQueuePicker()

        onResult.captured.onResult(emptyList())

        assertNull(viewModel.uiState.value.queues)
    }
}
