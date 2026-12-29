package com.glia.exampleapp.ui.main

import android.app.Activity
import android.content.Context
import android.view.View
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.data.ConfigurationState
import com.glia.exampleapp.data.SdkState
import com.glia.exampleapp.data.description
import com.glia.exampleapp.ui.components.AlertData
import com.glia.widgets.GliaWidgets
import com.glia.widgets.engagement.MediaType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EngagementKind { CHAT, AUDIO, VIDEO, SECURE_MESSAGING }

enum class TokenDialog { AUTHENTICATE, REFRESH }

data class MainUiState(
    val alert: AlertData? = null,
    val tokenDialog: TokenDialog? = null,
    val jwtToken: String = "",
    val accessToken: String = "",
    val isEntryWidgetEmbedded: Boolean = false,
    val isVisitorCodeEmbedded: Boolean = false
)

class MainViewModel(private val appState: AppState) : ViewModel() {

    val sdkState: StateFlow<SdkState> = appState.sdkState

    private val _uiState: MutableStateFlow<MainUiState> = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            sdkState.distinctUntilChangedBy { it.configuration }.collectLatest { state ->
                val failure = state.configuration as? ConfigurationState.Failed ?: return@collectLatest
                showAlert("Configuration Failed", failure.message)
                delay(FAILURE_ICON_MILLIS)
                appState.clearConfigurationFailure()
            }
        }
        viewModelScope.launch {
            sdkState.distinctUntilChangedBy { it.isEngagementOngoing }.collect { state ->
                // An embedded visitor code is no longer needed once an engagement starts.
                if (state.isEngagementOngoing) _uiState.update { it.copy(isVisitorCodeEmbedded = false) }
            }
        }
    }

    fun configure(): Unit = appState.configure()

    fun startEngagement(kind: EngagementKind, context: Context) {
        // The action can wait for the SDK, and an Activity must not leak meanwhile.
        val appContext = context.applicationContext
        whenConfigured("Engagement Failed") {
            // A blank asset ID clears the previous one. The overloads without it would keep that one.
            val assetId = appState.configuration.value.visitorContextAssetId.trim()
            with(appState.engagementLauncher) {
                when (kind) {
                    EngagementKind.CHAT -> startChat(appContext, assetId)
                    EngagementKind.AUDIO -> startAudioCall(appContext, assetId)
                    EngagementKind.VIDEO -> startVideoCall(appContext, assetId)
                    EngagementKind.SECURE_MESSAGING -> startSecureMessaging(appContext, assetId)
                }
            }
        }
    }

    /** Android has no resume API. A launcher call for the ongoing media returns to the engagement screen. */
    fun resumeEngagement(context: Context) {
        val state = sdkState.value
        if (!state.isEngagementOngoing) return showAlert("Resume Failed", "There is no ongoing engagement")

        attempt("Resume Failed") {
            when (state.engagementMedia) {
                // Also returns to an audio call. startAudioCall would refuse a Call Visualizer video call.
                MediaType.AUDIO, MediaType.VIDEO -> appState.engagementLauncher.startVideoCall(context)
                else -> appState.engagementLauncher.startChat(context)
            }
        }
    }

    fun endEngagement(): Unit = attempt("End Engagement Failed") { GliaWidgets.endEngagement() }

    fun clearSession(): Unit = whenConfigured("Clear Session Failed", appState::clearSession)

    fun setLiveObservationPaused(isPaused: Boolean): Unit =
        attempt("Live Observation Failed") { appState.setLiveObservationPaused(isPaused) }

    fun refreshPushPermission(): Unit = appState.refreshPushPermission()

    fun dismissRestartPrompt(): Unit = appState.dismissRestartPrompt()

    // region Authentication

    fun toggleAuthentication() {
        if (sdkState.value.isAuthenticated) return deauthenticate()

        whenConfigured("Authentication Error") {
            if (appState.authentication.isAuthenticated) {
                appState.setAuthenticated(true)
            } else {
                showTokenDialog(TokenDialog.AUTHENTICATE)
            }
        }
    }

    fun showRefreshDialog(): Unit = showTokenDialog(TokenDialog.REFRESH)

    fun setJwtToken(value: String): Unit = _uiState.update { it.copy(jwtToken = value) }

    fun setAccessToken(value: String): Unit = _uiState.update { it.copy(accessToken = value) }

    fun clearTokens() {
        appState.saveAuthToken("")
        _uiState.update { it.copy(jwtToken = "", accessToken = "") }
    }

    fun dismissTokenDialog(): Unit = _uiState.update { it.copy(tokenDialog = null, jwtToken = "", accessToken = "") }

    fun submitTokens() {
        val state = uiState.value
        dismissTokenDialog()
        appState.saveAuthToken(state.jwtToken)

        val accessToken = state.accessToken.ifBlank { null }
        when (state.tokenDialog) {
            TokenDialog.AUTHENTICATE -> attempt("Authentication Failed") {
                appState.authentication.authenticate(
                    state.jwtToken,
                    accessToken,
                    onComplete = { appState.setAuthenticated(true) },
                    onError = {
                        appState.setAuthenticated(false)
                        showAlert("Authentication Failed", it.description)
                    }
                )
            }

            TokenDialog.REFRESH -> attempt("Refresh Failed") {
                appState.authentication.refresh(
                    state.jwtToken,
                    accessToken,
                    onComplete = {
                        appState.refreshAuthentication()
                        showAlert("Success", "Access token successfully refreshed")
                    },
                    onError = {
                        appState.refreshAuthentication()
                        showAlert("Refresh Failed", it.description)
                    }
                )
            }

            null -> Unit
        }
    }

    private fun showTokenDialog(dialog: TokenDialog): Unit = _uiState.update {
        it.copy(tokenDialog = dialog, jwtToken = appState.configuration.value.authToken, accessToken = "")
    }

    private fun deauthenticate(): Unit = attempt("Deauthentication Failed") {
        appState.authentication.deauthenticate(
            appState.configuration.value.stopPushOnDeauthenticate,
            onComplete = { appState.setAuthenticated(false) },
            onError = { showAlert("Deauthentication Failed", it.description) }
        )
    }

    // endregion

    // region Entry Widget and Call Visualizer

    fun showEntryWidgetSheet(activity: Activity): Unit = ifConfigured("Entry Widget Unavailable") {
        appState.entryWidget.show(activity)
    }

    fun toggleEntryWidgetEmbedded(): Unit = ifConfigured("Entry Widget Unavailable") {
        _uiState.update { it.copy(isEntryWidgetEmbedded = !it.isEntryWidgetEmbedded) }
    }

    fun createEntryWidgetView(context: Context): View = appState.entryWidget.getView(context)

    fun showVisitorCodeSheet(): Unit = ifConfigured("Visitor Code Unavailable") {
        addVisitorContext()
        GliaWidgets.getCallVisualizer().showVisitorCodeDialog()
    }

    fun toggleVisitorCodeEmbedded(): Unit = ifConfigured("Visitor Code Unavailable") {
        _uiState.update { it.copy(isVisitorCodeEmbedded = !it.isVisitorCodeEmbedded) }
    }

    fun createVisitorCodeView(context: Context): View? {
        addVisitorContext()
        return GliaWidgets.getCallVisualizer().createVisitorCodeView(context)
    }

    private fun addVisitorContext() {
        GliaWidgets.getCallVisualizer().addVisitorContext(appState.configuration.value.visitorContextAssetId.trim())
    }

    // endregion

    fun dismissAlert(): Unit = _uiState.update { it.copy(alert = null) }

    private fun whenConfigured(errorTitle: String, action: () -> Unit) {
        if (appState.isConfigured || appState.configuration.value.isAutoConfigureEnabled) {
            appState.configure { attempt(errorTitle, action) }
        } else {
            showAlert(errorTitle, NOT_CONFIGURED)
        }
    }

    private fun ifConfigured(errorTitle: String, action: () -> Unit) {
        if (appState.isConfigured) attempt(errorTitle, action) else showAlert(errorTitle, NOT_CONFIGURED)
    }

    private fun attempt(errorTitle: String, action: () -> Unit) {
        runCatching(action).onFailure { showAlert(errorTitle, it.description) }
    }

    private fun showAlert(title: String, message: String): Unit = _uiState.update { it.copy(alert = AlertData(title, message)) }

    private companion object {
        const val FAILURE_ICON_MILLIS = 3_000L
        const val NOT_CONFIGURED = "Please configure SDK first"
    }
}
