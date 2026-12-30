package com.glia.exampleapp.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.data.GliaConfiguration
import com.glia.exampleapp.data.description
import com.glia.widgets.GliaWidgets
import com.glia.widgets.queue.Queue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface QueuesState {
    data object Loading : QueuesState
    data class Failed(val message: String) : QueuesState
    data class Loaded(val queues: List<Queue>) : QueuesState
}

/** @property queues not null while the queue picker is open. */
data class SettingsUiState(val draft: GliaConfiguration, val queues: QueuesState? = null)

data class SdkVersions(val widgets: String, val core: String, val telemetry: String)

/** Edits a draft of the configuration. Only [save] applies it. */
class SettingsViewModel(private val appState: AppState) : ViewModel() {

    private val _uiState: MutableStateFlow<SettingsUiState> = MutableStateFlow(SettingsUiState(appState.configuration.value))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    val versions: SdkVersions = SdkVersions(
        widgets = GliaWidgets.widgetsSdkVersion,
        core = GliaWidgets.widgetsCoreSdkVersion,
        telemetry = appState.telemetryVersion
    )

    init {
        viewModelScope.launch {
            // A deep link can change the configuration while Settings is open, and the old draft must not undo it.
            appState.configuration.drop(1).collect { configuration -> _uiState.update { it.copy(draft = configuration) } }
        }
    }

    fun edit(change: GliaConfiguration.() -> GliaConfiguration): Unit = _uiState.update { it.copy(draft = it.draft.change()) }

    fun save(): Unit = appState.save(uiState.value.draft)

    fun openQueuePicker() {
        _uiState.update { it.copy(queues = QueuesState.Loading) }
        runCatching {
            GliaWidgets.getQueues(
                onResult = { queues -> showQueues(QueuesState.Loaded(queues.sortedBy(Queue::name))) },
                onError = { showQueues(QueuesState.Failed(it.description)) }
            )
        }.onFailure { showQueues(QueuesState.Failed(it.description)) }
    }

    fun closeQueuePicker(): Unit = _uiState.update { it.copy(queues = null) }

    fun selectQueue(queue: Queue) {
        edit { copy(queueId = queue.id) }
        closeQueuePicker()
    }

    // A result that comes after the picker is closed must not open it again.
    private fun showQueues(queues: QueuesState): Unit = _uiState.update { if (it.queues == null) it else it.copy(queues = queues) }
}
