package com.glia.exampleapp.ui.main

import android.content.Context
import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.data.ConfigurationState
import com.glia.exampleapp.data.GliaConfiguration
import com.glia.exampleapp.data.SdkState
import com.glia.exampleapp.ui.components.AlertData
import com.glia.widgets.GliaWidgetsException
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.callbacks.OnComplete
import com.glia.widgets.callbacks.OnError
import com.glia.widgets.engagement.MediaType
import com.glia.widgets.launcher.EngagementLauncher
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest {

    private val context: Context = mockk { every { applicationContext } returns this@mockk }
    private val launcher: EngagementLauncher = mockk(relaxed = true)
    private val authentication: Authentication = mockk(relaxed = true)
    private val sdkState: MutableStateFlow<SdkState> = MutableStateFlow(SdkState())
    private val configuration: MutableStateFlow<GliaConfiguration> = MutableStateFlow(GliaConfiguration(authToken = "saved"))
    private val appState: AppState = mockk(relaxed = true)
    private lateinit var viewModel: MainViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { appState.sdkState } returns sdkState
        every { appState.configuration } returns configuration
        every { appState.isConfigured } returns true
        every { appState.engagementLauncher } returns launcher
        every { appState.authentication } returns authentication
        every { appState.configure(any()) } answers { firstArg<() -> Unit>().invoke() }
        viewModel = MainViewModel(appState)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `startEngagement passes the visitor context asset ID, also an empty one to clear the previous`() {
        configuration.update { it.copy(visitorContextAssetId = "asset") }
        viewModel.startEngagement(EngagementKind.SECURE_MESSAGING, context)
        verify { launcher.startSecureMessaging(context, "asset") }

        configuration.update { it.copy(visitorContextAssetId = "") }
        viewModel.startEngagement(EngagementKind.VIDEO, context)
        verify { launcher.startVideoCall(context, "") }
    }

    @Test
    fun `startEngagement waits until auto-configure completes`() {
        val onConfigured = slot<() -> Unit>()
        every { appState.isConfigured } returns false
        every { appState.configure(capture(onConfigured)) } just Runs

        viewModel.startEngagement(EngagementKind.CHAT, context)
        verify(exactly = 0) { launcher.startChat(any(), any()) }

        onConfigured.captured()
        verify { launcher.startChat(context, "") }
    }

    @Test
    fun `startEngagement does not configure the SDK when auto-configure is off`() {
        every { appState.isConfigured } returns false
        configuration.update { it.copy(isAutoConfigureEnabled = false) }

        viewModel.startEngagement(EngagementKind.CHAT, context)

        verify(exactly = 0) { appState.configure(any()) }
        assertEquals(AlertData("Engagement Failed", "Please configure SDK first"), viewModel.uiState.value.alert)
    }

    @Test
    fun `startEngagement shows the error of the launcher`() {
        every { launcher.startChat(context, any()) } throws IllegalStateException("reason")

        viewModel.startEngagement(EngagementKind.CHAT, context)

        assertEquals(AlertData("Engagement Failed", "reason"), viewModel.uiState.value.alert)
    }

    @Test
    fun `resumeEngagement returns to the screen of the ongoing media`() {
        viewModel.resumeEngagement(context)
        assertEquals("Resume Failed", viewModel.uiState.value.alert?.title)

        sdkState.update { it.copy(isEngagementOngoing = true, engagementMedia = MediaType.TEXT) }
        viewModel.resumeEngagement(context)
        verify(exactly = 1) { launcher.startChat(context) }

        sdkState.update { it.copy(engagementMedia = MediaType.VIDEO) }
        viewModel.resumeEngagement(context)
        verify(exactly = 1) { launcher.startVideoCall(context) }
    }

    @Test
    fun `a configuration failure shows an alert and returns to idle later`() = runTest {
        sdkState.update { it.copy(configuration = ConfigurationState.Failed("reason")) }

        assertEquals(AlertData("Configuration Failed", "reason"), viewModel.uiState.value.alert)
        verify(exactly = 0) { appState.clearConfigurationFailure() }

        advanceTimeBy(3_001)

        verify(exactly = 1) { appState.clearConfigurationFailure() }
    }

    @Test
    fun `an engagement start hides the embedded visitor code`() {
        viewModel.toggleVisitorCodeEmbedded()
        assertTrue(viewModel.uiState.value.isVisitorCodeEmbedded)

        sdkState.update { it.copy(isEngagementOngoing = true) }

        assertFalse(viewModel.uiState.value.isVisitorCodeEmbedded)
    }

    @Test
    fun `entry widget needs a configured SDK`() {
        every { appState.isConfigured } returns false

        viewModel.toggleEntryWidgetEmbedded()

        assertFalse(viewModel.uiState.value.isEntryWidgetEmbedded)
        assertEquals(AlertData("Entry Widget Unavailable", "Please configure SDK first"), viewModel.uiState.value.alert)
    }

    @Test
    fun `authentication uses the entered tokens and saves the JWT`() {
        val onComplete = slot<OnComplete>()
        every { authentication.authenticate(any(), any(), capture(onComplete), any()) } answers { onComplete.captured.onComplete() }

        viewModel.toggleAuthentication()
        assertEquals(TokenDialog.AUTHENTICATE, viewModel.uiState.value.tokenDialog)
        assertEquals("saved", viewModel.uiState.value.jwtToken)
        viewModel.setJwtToken("new")
        viewModel.submitTokens()

        assertNull(viewModel.uiState.value.tokenDialog)
        verify { appState.saveAuthToken("new") }
        verify { authentication.authenticate("new", null, any(), any()) }
        verify { appState.setAuthenticated(true) }
    }

    @Test
    fun `refresh reports the error`() {
        val onError = slot<OnError>()
        val error: GliaWidgetsException = mockk { every { message } returns "reason" }
        every { authentication.refresh(any(), any(), any(), capture(onError)) } answers { onError.captured.onError(error) }

        viewModel.showRefreshDialog()
        viewModel.setAccessToken("access")
        viewModel.submitTokens()

        verify { authentication.refresh("saved", "access", any(), any()) }
        assertEquals(AlertData("Refresh Failed", "reason"), viewModel.uiState.value.alert)
    }

    @Test
    fun `an authenticated visitor is deauthenticated with the saved push setting`() {
        sdkState.update { it.copy(isAuthenticated = true) }
        configuration.update { it.copy(stopPushOnDeauthenticate = true) }

        viewModel.toggleAuthentication()

        verify { authentication.deauthenticate(true, any(), any()) }
    }
}
