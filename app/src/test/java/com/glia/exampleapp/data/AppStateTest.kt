package com.glia.exampleapp.data

import android.content.Context
import androidx.core.net.toUri
import com.glia.widgets.GliaWidgets
import com.glia.widgets.GliaWidgetsConfig
import com.glia.widgets.GliaWidgetsException
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.engagement.MediaType
import com.glia.widgets.lifecycle.LifecycleEvent
import com.glia.widgets.lifecycle.OnLifecycleEvent
import io.mockk.every
import io.mockk.justRun
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkStatic
import io.mockk.verify
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AppStateTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val authentication: Authentication = mockk(relaxed = true)
    private val onComplete = slot<OnComplete>()
    private val onError = slot<OnError>()
    private val listener = slot<OnLifecycleEvent>()
    private lateinit var appState: AppState

    @Before
    fun setUp() {
        mockkStatic(GliaWidgets::class)
        every { GliaWidgets.isInitialized() } returns false
        justRun { GliaWidgets.init(any<GliaWidgetsConfig>(), capture(onComplete), capture(onError)) }
        justRun { GliaWidgets.subscribeToEvents(capture(listener)) }
        justRun { GliaWidgets.clearVisitorData() }
        every { GliaWidgets.getAuthentication(any()) } returns authentication
        every { GliaWidgets.getLiveObservation() } returns mockk(relaxed = true)
        appState = AppState(context, mainExecutor = Runnable::run)
        appState.save(appState.configuration.value.copy(siteId = "site"))
    }

    @After
    fun tearDown() {
        unmockkStatic(GliaWidgets::class)
    }

    private fun completeInit() {
        every { GliaWidgets.isInitialized() } returns true
        onComplete.captured.onComplete()
    }

    @Test
    fun `configure runs the actions of all callers after one init`() {
        val calls = mutableListOf<Int>()

        appState.configure { calls += 1 }
        appState.configure { calls += 2 }

        assertEquals(ConfigurationState.Loading, appState.sdkState.value.configuration)
        assertTrue(calls.isEmpty())

        completeInit()

        assertEquals(listOf(1, 2), calls)
        assertEquals(ConfigurationState.Configured, appState.sdkState.value.configuration)
        verify(exactly = 1) { GliaWidgets.init(any<GliaWidgetsConfig>(), any(), any()) }
    }

    @Test
    fun `configure does not init again when the SDK is ready`() {
        every { GliaWidgets.isInitialized() } returns true
        var isCalled = false

        appState.configure { isCalled = true }

        assertTrue(isCalled)
        verify(exactly = 0) { GliaWidgets.init(any<GliaWidgetsConfig>(), any(), any()) }
    }

    @Test
    fun `a failed configure drops the waiting actions and allows a retry`() {
        var calls = 0
        appState.configure { calls++ }

        onError.captured.onError(mockk<GliaWidgetsException> { every { message } returns "reason" })
        assertEquals(ConfigurationState.Failed("reason"), appState.sdkState.value.configuration)
        appState.clearConfigurationFailure()
        assertEquals(ConfigurationState.Idle, appState.sdkState.value.configuration)

        appState.configure()
        completeInit()

        assertEquals(0, calls)
    }

    @Test
    fun `save asks for a restart only when the running SDK config changes`() {
        appState.save(appState.configuration.value.copy(siteId = "before init"))
        assertFalse(appState.sdkState.value.showRestartPrompt)
        appState.configure()
        completeInit()

        appState.save(appState.configuration.value.copy(queueId = "other"))
        assertFalse(appState.sdkState.value.showRestartPrompt)

        appState.save(appState.configuration.value.copy(siteId = "after init"))
        assertTrue(appState.sdkState.value.showRestartPrompt)
    }

    @Test
    fun `settings saved during init ask for a restart when it completes`() {
        appState.configure()
        appState.save(appState.configuration.value.copy(siteId = "during init"))
        assertFalse(appState.sdkState.value.showRestartPrompt)

        completeInit()

        assertTrue(appState.sdkState.value.showRestartPrompt)
    }

    @Test
    fun `saving a token does not bring back a dismissed restart prompt`() {
        appState.configure()
        completeInit()
        appState.save(appState.configuration.value.copy(siteId = "after init"))
        appState.dismissRestartPrompt()

        appState.saveAuthToken("token")

        assertEquals("token", appState.configuration.value.authToken)
        assertFalse(appState.sdkState.value.showRestartPrompt)
    }

    @Test
    fun `openDeepLink saves the values and configures the SDK`() {
        appState.openDeepLink("glia://widgets/secret?site_id=linked".toUri())

        assertEquals("linked", appState.configuration.value.siteId)
        assertEquals(ConfigurationState.Loading, appState.sdkState.value.configuration)
    }

    @Test
    fun `openDeepLink ignores an unsupported link`() {
        appState.openDeepLink("glia://widgets/token".toUri())

        assertEquals(ConfigurationState.Idle, appState.sdkState.value.configuration)
    }

    @Test
    fun `lifecycle events drive the engagement state`() {
        appState.configure()
        completeInit()

        listener.captured.onEvent(LifecycleEvent.EngagementStarted)
        listener.captured.onEvent(LifecycleEvent.EngagementOngoing(MediaType.VIDEO))
        appState.setLiveObservationPaused(true)

        with(appState.sdkState.value) {
            assertTrue(isEngagementOngoing)
            assertTrue(isLiveObservationPaused)
            assertEquals(MediaType.VIDEO, engagementMedia)
        }

        listener.captured.onEvent(LifecycleEvent.EngagementEnded)

        with(appState.sdkState.value) {
            assertFalse(isEngagementOngoing)
            assertTrue("the SDK keeps the pause for the next engagement", isLiveObservationPaused)
            assertEquals("the SDK does not repeat the same media", MediaType.VIDEO, engagementMedia)
        }
    }

    @Test
    fun `clearSession shows the visitor as not authenticated at once`() {
        every { authentication.isAuthenticated } returns true
        appState.configure()
        completeInit()
        assertTrue(appState.sdkState.value.isAuthenticated)

        appState.clearSession()

        assertFalse(appState.sdkState.value.isAuthenticated)
        verify { GliaWidgets.clearVisitorData() }
    }
}
