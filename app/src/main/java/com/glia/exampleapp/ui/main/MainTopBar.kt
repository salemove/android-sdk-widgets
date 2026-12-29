package com.glia.exampleapp.ui.main

import android.Manifest
import android.annotation.SuppressLint
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.data.ConfigurationState
import com.glia.exampleapp.data.SdkState
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.AppMenu
import com.glia.exampleapp.ui.components.BarCapsule
import com.glia.exampleapp.ui.components.BarIconButton
import com.glia.exampleapp.ui.theme.AppColors

/** The configure button and, once the SDK is configured, the engagement indicator. */
@Composable
fun ConfigurationStatus(sdkState: SdkState, onConfigure: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        BarCapsule { ConfigureButton(sdkState.configuration, onConfigure) }

        if (sdkState.configuration == ConfigurationState.Configured) {
            if (sdkState.isEngagementOngoing) {
                EngagementIndicator(R.drawable.ic_ongoing_engagement, "Engagement ongoing", TestTags.AndroidOnly.ENGAGEMENT_ONGOING)
            } else {
                EngagementIndicator(R.drawable.ic_no_engagement, "No engagement", TestTags.AndroidOnly.NO_ENGAGEMENT)
            }
        }
    }
}

@Composable
private fun ConfigureButton(state: ConfigurationState, onClick: () -> Unit) {
    val tag = TestTags.Main.CONFIGURE
    when (state) {
        ConfigurationState.Idle -> BarIconButton(R.drawable.app_ic_play, "Configure SDK", tag, onClick = onClick)
        ConfigurationState.Configured -> BarIconButton(R.drawable.app_ic_verified, "SDK configured", tag, AppColors.green, onClick)
        is ConfigurationState.Failed -> BarIconButton(R.drawable.app_ic_close, "Configuration failed", tag, AppColors.red, onClick)
        ConfigurationState.Loading -> CircularProgressIndicator(
            Modifier
                .testTag(TestTags.Main.CONFIGURE_LOADING)
                .padding(12.dp)
                .size(20.dp),
            color = AppColors.primary,
            strokeWidth = 2.dp
        )
    }
}

@Composable
private fun EngagementIndicator(@DrawableRes icon: Int, description: String, testTag: String) {
    Image(
        painterResource(icon),
        contentDescription = description,
        modifier = Modifier
            .testTag(testTag)
            .size(24.dp)
    )
}

/** The iOS menu, with the Android-only actions between the engagement and the destructive ones. */
@Composable
fun ActionsMenu(
    sdkState: SdkState,
    onVisitorInfo: () -> Unit,
    onSensitiveData: () -> Unit,
    onResume: () -> Unit,
    onLiveObservationPausedChange: (Boolean) -> Unit,
    onPushPermissionResult: () -> Unit,
    onLegacyActivity: () -> Unit,
    onClearSession: () -> Unit,
    onEndEngagement: () -> Unit
) {
    var isExpanded: Boolean by remember { mutableStateOf(false) }
    val pushPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onPushPermissionResult() }

    @Composable
    fun Item(
        title: String,
        @DrawableRes icon: Int,
        testTag: String,
        isDestructive: Boolean = false,
        enabled: Boolean = true,
        onClick: () -> Unit
    ) {
        val color: Color = if (isDestructive) AppColors.red else AppColors.label
        DropdownMenuItem(
            text = { Text(title, fontSize = 17.sp) },
            onClick = {
                isExpanded = false
                onClick()
            },
            modifier = Modifier.testTag(testTag),
            leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
            enabled = enabled,
            colors = MenuDefaults.itemColors(textColor = color, leadingIconColor = color)
        )
    }

    Box {
        BarIconButton(R.drawable.app_ic_more, "Actions", TestTags.Main.ACTIONS_MENU) { isExpanded = true }
        AppMenu(isExpanded, onDismiss = { isExpanded = false }) {
            Item("Update Visitor Info", R.drawable.app_ic_visitor_info, TestTags.Main.VISITOR_INFO, onClick = onVisitorInfo)
            Item("Show Sensitive Data", R.drawable.app_ic_sensitive_data, TestTags.Main.SENSITIVE_DATA, onClick = onSensitiveData)
            Item("Resume Engagement", R.drawable.app_ic_resume, TestTags.Main.RESUME, onClick = onResume)
            MenuDivider()
            if (sdkState.isEngagementOngoing) {
                if (sdkState.isLiveObservationPaused) {
                    Item("Resume Live Observation", R.drawable.app_ic_resume, TestTags.AndroidOnly.RESUME_LIVE_OBSERVATION) {
                        onLiveObservationPausedChange(false)
                    }
                } else {
                    Item("Pause Live Observation", R.drawable.app_ic_pause, TestTags.AndroidOnly.PAUSE_LIVE_OBSERVATION) {
                        onLiveObservationPausedChange(true)
                    }
                }
            }
            sdkState.isPushPermissionGranted?.let { isGranted ->
                Item(
                    title = if (isGranted) "Push Permission Granted" else "Request Push Permission",
                    icon = R.drawable.app_ic_push_permission,
                    testTag = TestTags.AndroidOnly.REQUEST_PUSH_PERMISSION,
                    enabled = !isGranted
                ) {
                    // Not null only on the versions that have this permission.
                    @SuppressLint("InlinedApi")
                    pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            Item("Open Legacy Activity", R.drawable.app_ic_legacy_activity, TestTags.AndroidOnly.LEGACY_ACTIVITY, onClick = onLegacyActivity)
            MenuDivider()
            Item("Clear Session", R.drawable.app_ic_delete, TestTags.AndroidOnly.CLEAR_SESSION, isDestructive = true, onClick = onClearSession)
            Item("End Engagement", R.drawable.app_ic_cancel, TestTags.AndroidOnly.END_ENGAGEMENT, isDestructive = true, onClick = onEndEngagement)
        }
    }
}

@Composable
private fun MenuDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = AppColors.separator)
}
