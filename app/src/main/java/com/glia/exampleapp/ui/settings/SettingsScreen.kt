package com.glia.exampleapp.ui.settings

import androidx.annotation.ColorInt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.data.Environment
import com.glia.exampleapp.data.GliaConfiguration
import com.glia.exampleapp.data.RemoteConfiguration
import com.glia.exampleapp.data.ThemeColor
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.BarTextButton
import com.glia.exampleapp.ui.components.ColorPickerSheet
import com.glia.exampleapp.ui.components.Form
import com.glia.exampleapp.ui.components.FormPicker
import com.glia.exampleapp.ui.components.FormRow
import com.glia.exampleapp.ui.components.FormSection
import com.glia.exampleapp.ui.components.FormSwitch
import com.glia.exampleapp.ui.components.FormTextField
import com.glia.exampleapp.ui.components.FormValue
import com.glia.exampleapp.ui.components.PlainTextField
import com.glia.exampleapp.ui.components.Segment
import com.glia.exampleapp.ui.components.SegmentedControl
import com.glia.exampleapp.ui.components.Sheet
import com.glia.exampleapp.ui.components.drawCheckerboard
import com.glia.exampleapp.ui.theme.AppColors
import com.glia.widgets.authentication.Authentication

private typealias Edit = (GliaConfiguration.() -> GliaConfiguration) -> Unit

@Composable
fun SettingsScreen(viewModel: SettingsViewModel, onClose: () -> Unit) {
    val uiState: SettingsUiState by viewModel.uiState.collectAsState()

    AnimatedContent(
        targetState = uiState.queues,
        contentKey = { it != null },
        transitionSpec = {
            if (targetState != null) {
                slideInVertically { it } togetherWith ExitTransition.KeepUntilTransitionsFinished
            } else {
                ContentTransform(EnterTransition.None, slideOutVertically { it }, targetContentZIndex = -1f)
            }
        },
        label = "queue picker"
    ) { queues ->
        if (queues == null) {
            SettingsForm(uiState.draft, viewModel, onClose)
        } else {
            QueuePicker(queues, uiState.draft.queueId, viewModel::selectQueue, viewModel::closeQueuePicker)
        }
    }
}

@Composable
private fun SettingsForm(draft: GliaConfiguration, viewModel: SettingsViewModel, onClose: () -> Unit) {
    val edit: Edit = viewModel::edit
    Sheet(
        title = "Settings",
        leading = { BarTextButton("Cancel", TestTags.AndroidOnly.SETTINGS_CANCEL, onClick = onClose) },
        trailing = {
            BarTextButton("Done", TestTags.Settings.DONE, isBold = true) {
                viewModel.save()
                onClose()
            }
        }
    ) {
        Form {
            EnvironmentSection(draft, edit)
            ConfigurationSection(draft, edit, viewModel::openQueuePicker)
            AuthenticationSection(draft, edit)
            FeaturesSection(draft, edit)
            ThemeColorsSection(draft, edit)
            VersionsSection(viewModel.versions)
        }
    }
}

@Composable
private fun EnvironmentSection(draft: GliaConfiguration, edit: Edit) {
    FormSection("Environment") {
        row {
            FormRow {
                SegmentedControl(
                    segments = Environment.entries.map {
                        Segment(it, it.title, TestTags.Settings.ENVIRONMENT_CUSTOM.takeIf { _ -> it == Environment.CUSTOM })
                    },
                    selected = draft.environment,
                    modifier = Modifier
                        .testTag(TestTags.Settings.ENVIRONMENT)
                        .fillMaxWidth()
                ) { edit { copy(environment = it) } }
            }
        }
        if (draft.environment == Environment.CUSTOM) {
            row {
                FormTextField(draft.customEnvironmentUrl, "Custom URL", TestTags.Settings.CUSTOM_ENVIRONMENT_URL) {
                    edit { copy(customEnvironmentUrl = it) }
                }
            }
        }
    }
}

@Composable
private fun ConfigurationSection(draft: GliaConfiguration, edit: Edit, onOpenQueues: () -> Unit) {
    FormSection("Glia Configuration") {
        row { FormTextField(draft.siteId, "Site", TestTags.Settings.SITE_ID) { edit { copy(siteId = it) } } }
        row {
            FormTextField(draft.companyName, "Company Name", TestTags.Settings.COMPANY_NAME, KeyboardOptions.Default) {
                edit { copy(companyName = it) }
            }
        }
        row {
            FormSwitch("Use Default Queue", draft.useDefaultQueue, TestTags.Settings.USE_DEFAULT_QUEUE) {
                edit { copy(useDefaultQueue = it) }
            }
        }
        if (!draft.useDefaultQueue) row(TestTags.Settings.QUEUE_ID) { QueueRow(draft.queueId, edit, onOpenQueues) }
        row(TestTags.Settings.VISITOR_CONTEXT_ASSET_ID) {
            FormTextField(draft.visitorContextAssetId, "Visitor Context Asset ID", TestTags.Settings.VISITOR_CONTEXT_ASSET_ID) {
                edit { copy(visitorContextAssetId = it) }
            }
        }
        row(TestTags.Settings.MANUAL_LOCALE_OVERRIDE) {
            FormTextField(draft.manualLocaleOverride, "Manual Locale Override", TestTags.Settings.MANUAL_LOCALE_OVERRIDE) {
                edit { copy(manualLocaleOverride = it) }
            }
        }
        row(TestTags.Settings.AUTO_CONFIGURE) {
            FormSwitch("Auto-configure Before Engagement", draft.isAutoConfigureEnabled, TestTags.Settings.AUTO_CONFIGURE) {
                edit { copy(isAutoConfigureEnabled = it) }
            }
        }
    }
}

@Composable
private fun QueueRow(queueId: String, edit: Edit, onOpenQueues: () -> Unit) {
    FormRow {
        PlainTextField(
            value = queueId,
            placeholder = "Queue ID",
            testTag = TestTags.Settings.QUEUE_ID,
            onValueChange = { edit { copy(queueId = it) } },
            modifier = Modifier.weight(1f)
        )
        IconButton(
            onClick = onOpenQueues,
            modifier = Modifier
                .testTag(TestTags.AndroidOnly.QUEUE_LIST)
                .size(28.dp)
        ) {
            Icon(painterResource(R.drawable.app_ic_list), contentDescription = "Select Queue", tint = AppColors.blue)
        }
    }
}

@Composable
private fun AuthenticationSection(draft: GliaConfiguration, edit: Edit) {
    FormSection("Authentication") {
        row {
            FormPicker(
                title = "Behavior During Engagement",
                selected = draft.authenticationBehavior,
                options = Authentication.Behavior.entries,
                label = { if (it == Authentication.Behavior.ALLOWED_DURING_ENGAGEMENT) "Allowed" else "Forbidden" },
                testTag = TestTags.Settings.AUTHENTICATION_BEHAVIOR
            ) { edit { copy(authenticationBehavior = it) } }
        }
        row {
            FormSwitch("Suppress Push Permission", draft.suppressPushPermission, TestTags.Settings.SUPPRESS_PUSH_PERMISSION) {
                edit { copy(suppressPushPermission = it) }
            }
        }
        row {
            FormSwitch("Stop Push Notifications on Logout", draft.stopPushOnDeauthenticate, TestTags.Settings.STOP_PUSH_ON_DEAUTH) {
                edit { copy(stopPushOnDeauthenticate = it) }
            }
        }
    }
}

@Composable
private fun FeaturesSection(draft: GliaConfiguration, edit: Edit) {
    FormSection("Features") {
        row {
            FormSwitch(
                "Present Bubble Overlay During Engagement",
                draft.isBubbleInsideAppEnabled,
                TestTags.AndroidOnly.BUBBLE_INSIDE_APP
            ) { edit { copy(isBubbleInsideAppEnabled = it) } }
        }
        row {
            FormSwitch("Present Bubble Outside App", draft.isBubbleOutsideAppEnabled, TestTags.AndroidOnly.BUBBLE_OUTSIDE_APP) {
                edit { copy(isBubbleOutsideAppEnabled = it) }
            }
        }
        row {
            FormSwitch("Use Remote Configuration", draft.useRemoteConfiguration, TestTags.Settings.USE_REMOTE_CONFIG) {
                edit { copy(useRemoteConfiguration = it) }
            }
        }
        if (draft.useRemoteConfiguration) {
            row {
                FormPicker(
                    title = "Configuration",
                    selected = draft.remoteConfiguration,
                    options = RemoteConfiguration.entries,
                    label = RemoteConfiguration::title,
                    testTag = TestTags.Settings.REMOTE_CONFIG
                ) { edit { copy(remoteConfiguration = it) } }
            }
            row {
                FormRow {
                    Text(
                        text = when (val selected = draft.remoteConfiguration) {
                            RemoteConfiguration.NONE -> "No configuration selected"
                            else -> "Selected: ${selected.title}"
                        },
                        color = AppColors.secondaryLabel,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeColorsSection(draft: GliaConfiguration, edit: Edit) {
    var pickedColor: ThemeColor? by rememberSaveable { mutableStateOf(null) }

    FormSection("Theme Colors") {
        ThemeColor.entries.forEach { color ->
            row {
                FormRow(
                    Modifier
                        .testTag(TestTags.AndroidOnly.themeColor(color.name.lowercase()))
                        .clickable(role = Role.Button) { pickedColor = color }
                ) {
                    Text(color.title, Modifier.weight(1f), fontSize = 17.sp)
                    if (draft.themeColors[color] == null) Text("Default", color = AppColors.secondaryLabel, fontSize = 17.sp)
                    ColorCircle(draft.colorOf(color))
                }
            }
        }
    }

    pickedColor?.let { color ->
        fun select(value: Int?): Unit = edit { copy(themeColors = themeColors.with(color, value)) }

        ColorPickerSheet(
            color = draft.colorOf(color),
            onColorChange = ::select,
            onReset = {
                select(null)
                pickedColor = null
            },
            onDismiss = { pickedColor = null }
        )
    }
}

/** The selected color, or the one the SDK uses without it. */
@Composable
private fun GliaConfiguration.colorOf(color: ThemeColor): Int =
    themeColors[color] ?: color.defaultColor?.let { colorResource(it).toArgb() } ?: Color.White.toArgb()

@Composable
private fun ColorCircle(@ColorInt color: Int) {
    Box(
        Modifier
            .size(28.dp)
            .border(3.dp, rainbow, CircleShape)
            .padding(5.dp)
            .clip(CircleShape)
            .drawBehind { drawCheckerboard() }
            .background(Color(color))
    )
}

private val rainbow: Brush = Brush.sweepGradient(
    listOf(Color.Red, Color.Magenta, Color.Blue, Color.Cyan, Color.Green, Color.Yellow, Color.Red)
)

@Composable
private fun VersionsSection(versions: SdkVersions) {
    FormSection("SDK Versions") {
        row { FormValue("GliaWidgets", versions.widgets) }
        row { FormValue("GliaCoreSDK", versions.core) }
        row { FormValue("GliaTelemetry", versions.telemetry) }
    }
}
