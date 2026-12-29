package com.glia.exampleapp.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.core.content.ContextCompat
import com.glia.exampleapp.R
import com.glia.widgets.GliaWidgets
import com.glia.widgets.authentication.Authentication
import com.glia.widgets.engagement.MediaType
import com.glia.widgets.entrywidget.EntryWidget
import com.glia.widgets.launcher.EngagementLauncher
import com.glia.widgets.lifecycle.LifecycleEvent
import com.glia.widgets.lifecycle.OnLifecycleEvent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.concurrent.Executor

sealed interface ConfigurationState {
    data object Idle : ConfigurationState
    data object Loading : ConfigurationState
    data object Configured : ConfigurationState
    data class Failed(val message: String) : ConfigurationState
}

data class SdkState(
    val configuration: ConfigurationState = ConfigurationState.Idle,
    val isAuthenticated: Boolean = false,
    val isEngagementOngoing: Boolean = false,
    // The media of the ongoing or the last engagement.
    val engagementMedia: MediaType? = null,
    val isLiveObservationPaused: Boolean = false,
    // Null when the Android version has no push permission.
    val isPushPermissionGranted: Boolean? = null,
    val showRestartPrompt: Boolean = false
)

/** The app-wide state and the only place that initializes the SDK. Call it on the main thread. */
class AppState(
    private val context: Context,
    private val repository: ConfigurationRepository = ConfigurationRepository(context),
    private val mainExecutor: Executor = ContextCompat.getMainExecutor(context)
) {
    private val _configuration: MutableStateFlow<GliaConfiguration> = MutableStateFlow(repository.load())
    val configuration: StateFlow<GliaConfiguration> = _configuration.asStateFlow()

    private val _sdkState: MutableStateFlow<SdkState> = MutableStateFlow(SdkState())
    val sdkState: StateFlow<SdkState> = _sdkState.asStateFlow()

    val isConfigured: Boolean get() = GliaWidgets.isInitialized()

    val engagementLauncher: EngagementLauncher
        get() = GliaWidgets.getEngagementLauncher(configuration.value.selectedQueueId)

    val entryWidget: EntryWidget
        get() = GliaWidgets.getEntryWidget(configuration.value.selectedQueueId)

    val authentication: Authentication
        get() = GliaWidgets.getAuthentication(configuration.value.authenticationBehavior)

    val telemetryVersion: String get() = context.getString(R.string.telemetry_version)

    private var appliedConfiguration: GliaConfiguration? = null
    private val onConfiguredActions: MutableList<() -> Unit> = mutableListOf()

    // The SDK keeps one subscription per listener instance.
    private val lifecycleListener: OnLifecycleEvent = OnLifecycleEvent { event ->
        mainExecutor.execute { onLifecycleEvent(event) }
    }

    /** Initializes the SDK, then runs [onConfigured]. A failure is in [SdkState.configuration]. */
    fun configure(onConfigured: () -> Unit = {}) {
        if (isConfigured) {
            _sdkState.update { it.copy(configuration = ConfigurationState.Configured) }
            onConfigured()
            return
        }

        onConfiguredActions += onConfigured
        if (sdkState.value.configuration == ConfigurationState.Loading) return

        _sdkState.update { it.copy(configuration = ConfigurationState.Loading) }
        val configuration = configuration.value
        runCatching {
            GliaWidgets.init(
                configuration.toWidgetsConfig(context),
                onComplete = { mainExecutor.execute { onConfigured(configuration) } },
                onError = { error -> mainExecutor.execute { onConfigurationFailed(error) } }
            )
        }.onFailure(::onConfigurationFailed)
    }

    fun clearConfigurationFailure(): Unit = _sdkState.update {
        if (it.configuration is ConfigurationState.Failed) it.copy(configuration = ConfigurationState.Idle) else it
    }

    fun save(configuration: GliaConfiguration) {
        store(configuration)
        _sdkState.update { it.copy(showRestartPrompt = needsRestart()) }
    }

    // Does not touch the restart prompt, because the token never needs a restart.
    fun saveAuthToken(token: String): Unit = store(configuration.value.copy(authToken = token))

    fun dismissRestartPrompt(): Unit = _sdkState.update { it.copy(showRestartPrompt = false) }

    /** Saves the values of a [DeepLink] and initializes the SDK with them. */
    fun openDeepLink(uri: Uri) {
        val linked = DeepLink.apply(uri, configuration.value)
        if (linked == null) {
            showToast("Unsupported deep link")
            return
        }
        save(linked)
        configure()
    }

    /** Re-reads the state that can change while the app is in the background. */
    fun refresh() {
        refreshPushPermission()
        if (isConfigured) refreshAuthentication()
    }

    fun refreshPushPermission() {
        val isGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else {
            null
        }
        _sdkState.update { it.copy(isPushPermissionGranted = isGranted) }
    }

    fun refreshAuthentication(): Unit = setAuthenticated(authentication.isAuthenticated)

    fun setAuthenticated(isAuthenticated: Boolean): Unit = _sdkState.update { it.copy(isAuthenticated = isAuthenticated) }

    fun clearSession() {
        GliaWidgets.clearVisitorData()
        // Core de-authenticates in the background, so isAuthenticated can still be true right after the call.
        setAuthenticated(false)
    }

    fun setLiveObservationPaused(isPaused: Boolean) {
        if (!isConfigured) return
        GliaWidgets.getLiveObservation().run { if (isPaused) pause() else resume() }
        _sdkState.update { it.copy(isLiveObservationPaused = isPaused) }
    }

    private fun store(configuration: GliaConfiguration) {
        repository.save(configuration)
        _configuration.value = repository.load()
    }

    private fun needsRestart(): Boolean = appliedConfiguration?.let(configuration.value::needsRestartAfter) ?: false

    private fun onConfigured(configuration: GliaConfiguration) {
        appliedConfiguration = configuration
        authentication.setTokenExpiredListener { mainExecutor.execute { showToast("The JWT expired. Refresh it to continue.") } }
        refreshAuthentication()
        // The settings can change while the SDK initializes.
        _sdkState.update { it.copy(configuration = ConfigurationState.Configured, showRestartPrompt = needsRestart()) }
        GliaWidgets.subscribeToEvents(lifecycleListener)
        takeOnConfiguredActions().forEach { it() }
    }

    private fun onConfigurationFailed(error: Throwable) {
        takeOnConfiguredActions()
        _sdkState.update { it.copy(configuration = ConfigurationState.Failed(error.description)) }
    }

    private fun takeOnConfiguredActions(): List<() -> Unit> = onConfiguredActions.toList().also { onConfiguredActions.clear() }

    private fun onLifecycleEvent(event: LifecycleEvent) {
        // The SDK keeps the Live Observation pause between engagements, and it reports a media type only when it
        // differs from the previous one. So both values stay as they are when an engagement ends.
        _sdkState.update {
            when (event) {
                is LifecycleEvent.EngagementStarted -> it.copy(isEngagementOngoing = true)
                is LifecycleEvent.EngagementOngoing -> it.copy(engagementMedia = event.mediaType)
                is LifecycleEvent.EngagementEnded -> it.copy(isEngagementOngoing = false)
            }
        }
        showToast("Event: $event")
    }

    private fun showToast(message: String): Unit = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
}

val Throwable.description: String get() = message ?: toString()
