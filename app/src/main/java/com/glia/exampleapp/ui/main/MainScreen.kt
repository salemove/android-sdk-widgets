package com.glia.exampleapp.ui.main

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.glia.exampleapp.LegacyActivity
import com.glia.exampleapp.R
import com.glia.exampleapp.data.SdkState
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.ActionButton
import com.glia.exampleapp.ui.components.AlertDialog
import com.glia.exampleapp.ui.components.AppDialog
import com.glia.exampleapp.ui.components.BarCapsule
import com.glia.exampleapp.ui.components.BarIconButton
import com.glia.exampleapp.ui.components.DialogButton
import com.glia.exampleapp.ui.components.DialogMessage
import com.glia.exampleapp.ui.components.EmbeddableContainer
import com.glia.exampleapp.ui.components.EngagementButton
import com.glia.exampleapp.ui.components.MainSection
import com.glia.exampleapp.ui.components.TopBar

@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenVisitorInfo: () -> Unit,
    onOpenSensitiveData: () -> Unit,
    onRestart: () -> Unit
) {
    val sdkState: SdkState by viewModel.sdkState.collectAsState()
    val uiState: MainUiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .testTag(TestTags.Main.SCREEN)
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
    ) {
        TopBar(
            title = {
                Image(
                    painterResource(R.drawable.glia_logo),
                    contentDescription = "Glia",
                    modifier = Modifier.size(width = 120.dp, height = 40.dp)
                )
            },
            leading = { ConfigurationStatus(sdkState, onConfigure = viewModel::configure) },
            trailing = {
                BarCapsule {
                    BarIconButton(R.drawable.app_ic_settings, "Settings", TestTags.Main.SETTINGS, onClick = onOpenSettings)
                    ActionsMenu(
                        sdkState = sdkState,
                        onVisitorInfo = onOpenVisitorInfo,
                        onSensitiveData = onOpenSensitiveData,
                        onResume = { viewModel.resumeEngagement(context) },
                        onLiveObservationPausedChange = viewModel::setLiveObservationPaused,
                        onPushPermissionResult = viewModel::refreshPushPermission,
                        onLegacyActivity = { context.startActivity(Intent(context, LegacyActivity::class.java)) },
                        onClearSession = viewModel::clearSession,
                        onEndEngagement = viewModel::endEngagement
                    )
                }
            }
        )
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            EngagementButtons { viewModel.startEngagement(it, context) }
            AuthenticationSection(sdkState.isAuthenticated, viewModel::toggleAuthentication, viewModel::showRefreshDialog)
            EntryWidgetSection(uiState.isEntryWidgetEmbedded, viewModel)
            CallVisualizerSection(uiState.isVisitorCodeEmbedded, viewModel)
        }
    }

    uiState.tokenDialog?.let { dialog ->
        AuthenticationDialog(
            dialog = dialog,
            jwtToken = uiState.jwtToken,
            accessToken = uiState.accessToken,
            onJwtTokenChange = viewModel::setJwtToken,
            onAccessTokenChange = viewModel::setAccessToken,
            onSubmit = viewModel::submitTokens,
            onClear = viewModel::clearTokens,
            onDismiss = viewModel::dismissTokenDialog
        )
    }
    if (sdkState.showRestartPrompt) RestartDialog(onRestart, viewModel::dismissRestartPrompt)
    uiState.alert?.let { AlertDialog(it, viewModel::dismissAlert) }
}

@Composable
private fun EngagementButtons(onClick: (EngagementKind) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val modifier = Modifier.weight(1f)
        EngagementButton("Chat", R.drawable.app_ic_chat, TestTags.Main.CHAT, modifier) { onClick(EngagementKind.CHAT) }
        EngagementButton("Audio", R.drawable.app_ic_call, TestTags.Main.AUDIO, modifier) { onClick(EngagementKind.AUDIO) }
        EngagementButton("Video", R.drawable.app_ic_video, TestTags.Main.VIDEO, modifier) { onClick(EngagementKind.VIDEO) }
        EngagementButton("Secure", R.drawable.app_ic_shield_lock, TestTags.Main.SECURE_MESSAGING, modifier) {
            onClick(EngagementKind.SECURE_MESSAGING)
        }
    }
}

@Composable
private fun AuthenticationSection(isAuthenticated: Boolean, onToggle: () -> Unit, onRefresh: () -> Unit) {
    MainSection("Authentication") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ActionButton(
                title = if (isAuthenticated) "Deauthenticate" else "Authenticate",
                icon = if (isAuthenticated) R.drawable.app_ic_key_off else R.drawable.app_ic_key,
                testTag = TestTags.Main.TOGGLE_AUTHENTICATE,
                modifier = Modifier.weight(1f),
                onClick = onToggle
            )
            ActionButton(
                title = "Refresh Token",
                icon = R.drawable.app_ic_refresh,
                testTag = TestTags.Main.REFRESH_TOKEN,
                modifier = Modifier.weight(1f),
                enabled = isAuthenticated,
                onClick = onRefresh
            )
        }
    }
}

@Composable
private fun EntryWidgetSection(isEmbedded: Boolean, viewModel: MainViewModel) {
    val activity: Activity? = LocalActivity.current
    MainSection("Entry Widget") {
        ShowSheetButton(TestTags.Main.ENTRY_WIDGET_SHEET) { activity?.let(viewModel::showEntryWidgetSheet) }
        EmbeddableContainer(
            title = "Embedded View",
            isExpanded = isEmbedded,
            expandedHeight = 300.dp,
            testTag = TestTags.Main.ENTRY_WIDGET_EMBEDDED,
            onClick = viewModel::toggleEntryWidgetEmbedded
        ) { EmbeddedView(viewModel::createEntryWidgetView, it) }
    }
}

@Composable
private fun CallVisualizerSection(isEmbedded: Boolean, viewModel: MainViewModel) {
    MainSection("Call Visualizer") {
        ShowSheetButton(TestTags.Main.VISITOR_CODE_ALERT, viewModel::showVisitorCodeSheet)
        EmbeddableContainer(
            title = "Embedded View",
            isExpanded = isEmbedded,
            expandedHeight = 228.dp,
            testTag = TestTags.Main.VISITOR_CODE_EMBEDDED,
            onClick = viewModel::toggleVisitorCodeEmbedded
        ) { EmbeddedView(viewModel::createVisitorCodeView, it) }
    }
}

@Composable
private fun ShowSheetButton(testTag: String, onClick: () -> Unit) {
    ActionButton("Show Sheet", R.drawable.app_ic_show_sheet, testTag, Modifier.fillMaxWidth(), onClick = onClick)
}

@Composable
private fun EmbeddedView(createView: (Context) -> View?, modifier: Modifier) {
    AndroidView(
        factory = { context -> FrameLayout(context).apply { createView(context)?.let(::addView) } },
        modifier = modifier
    )
}

/** iOS can configure the SDK again at any time. On Android a new configuration needs a new process. */
@Composable
private fun RestartDialog(onRestart: () -> Unit, onDismiss: () -> Unit) {
    AppDialog("Restart Required", onDismiss) {
        DialogMessage("The SDK is already configured. Restart the app to use the new settings.")
        DialogButton("Restart", TestTags.AndroidOnly.RESTART, isProminent = true, onClick = onRestart)
        DialogButton("Later", TestTags.AndroidOnly.ALERT_OK, onClick = onDismiss)
    }
}
