package com.glia.exampleapp

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.data.DeepLink
import com.glia.exampleapp.ui.AppNavigation
import com.glia.exampleapp.ui.theme.AppTheme
import com.glia.widgets.GliaWidgets

class LauncherActivity : ComponentActivity() {

    private val appState: AppState by lazy { (application as Application).appState }

    private var isSettingsRequested: Boolean by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val barStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        enableEdgeToEdge(barStyle, barStyle)

        // A recreated activity gets the same intent again, and Recents repeats the one that started the task.
        val isFirstDelivery = savedInstanceState == null && intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
        if (isFirstDelivery) handleDeepLink(intent)
        if (isFirstDelivery || !appState.isConfigured) handlePushClick(intent)

        setContent {
            AppTheme {
                AppNavigation(
                    appState = appState,
                    isSettingsRequested = isSettingsRequested,
                    onSettingsOpened = { isSettingsRequested = false },
                    onRestart = ::restartProcess
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Without this getIntent() keeps returning the intent the Activity was first started with.
        setIntent(intent)
        handleDeepLink(intent)
        handlePushClick(intent)
    }

    override fun onResume() {
        super.onResume()
        appState.refresh()
    }

    private fun handleDeepLink(intent: Intent) {
        val uri = intent.data ?: return
        if (DeepLink.isSettings(uri)) isSettingsRequested = true else appState.openDeepLink(uri)
    }

    private fun handlePushClick(intent: Intent) {
        // The SDK keeps the click until it is initialized.
        GliaWidgets.getPushNotifications().handlePushNotificationClick(intent)
        if (intent.hasExtra(FCM_MESSAGE_ID) && appState.configuration.value.isAutoConfigureEnabled) appState.configure()
    }

    private fun restartProcess() {
        startActivity(Intent.makeRestartActivityTask(ComponentName(this, LauncherActivity::class.java)))
        Runtime.getRuntime().exit(0)
    }

    private companion object {
        const val FCM_MESSAGE_ID = "google.message_id"
    }
}
