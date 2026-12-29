package com.glia.exampleapp.ui.visitorinfo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.AlertData
import com.glia.exampleapp.ui.components.AlertDialog
import com.glia.exampleapp.ui.components.BarTextButton
import com.glia.exampleapp.ui.components.Form
import com.glia.exampleapp.ui.components.FormRow
import com.glia.exampleapp.ui.components.FormSection
import com.glia.exampleapp.ui.components.FormTextField
import com.glia.exampleapp.ui.components.FormValue
import com.glia.exampleapp.ui.components.PlainTextField
import com.glia.exampleapp.ui.components.PlainTextKeyboard
import com.glia.exampleapp.ui.components.Segment
import com.glia.exampleapp.ui.components.SegmentedControl
import com.glia.exampleapp.ui.components.Sheet
import com.glia.exampleapp.ui.theme.AppColors
import com.glia.widgets.visitor.VisitorInfoUpdateRequest.CustomAttributesUpdateMethod
import com.glia.widgets.visitor.VisitorInfoUpdateRequest.NoteUpdateMethod

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitorInfoScreen(viewModel: VisitorInfoViewModel, onClose: () -> Unit) {
    val state: VisitorInfoUiState by viewModel.uiState.collectAsState()

    LaunchedEffect(state.isSaved) {
        if (state.isSaved) onClose()
    }

    Sheet(
        title = "Visitor Information",
        leading = { BarTextButton("Cancel", TestTags.VisitorInfo.CANCEL, onClick = onClose) },
        trailing = {
            if (state.isSaving) {
                CircularProgressIndicator(Modifier.size(24.dp), AppColors.secondaryLabel, strokeWidth = 2.dp)
            } else {
                BarTextButton("Save", TestTags.VisitorInfo.SAVE, isBold = true, enabled = state.hasChanges, onClick = viewModel::save)
            }
        }
    ) {
        PullToRefreshBox(isRefreshing = state.isLoading, onRefresh = viewModel::load, modifier = Modifier.fillMaxSize()) {
            // Hidden while loading, because the result would replace the edits.
            if (!state.isLoading) {
                Form {
                    BasicInformationSection(state, viewModel)
                    NotesSection(state, viewModel)
                    CustomAttributesSection(state, viewModel)
                }
            }
        }
    }

    state.error?.let { AlertDialog(AlertData("Error", it), viewModel::dismissError) }
}

@Composable
private fun BasicInformationSection(state: VisitorInfoUiState, viewModel: VisitorInfoViewModel) {
    FormSection("Basic Information") {
        row {
            FormTextField(state.fields.name, "Name", TestTags.VisitorInfo.NAME, KeyboardOptions.Default) {
                viewModel.edit { copy(name = it) }
            }
        }
        row {
            FormTextField(
                value = state.fields.email,
                placeholder = "Email",
                testTag = TestTags.VisitorInfo.EMAIL,
                keyboardOptions = PlainTextKeyboard.copy(keyboardType = KeyboardType.Email)
            ) { viewModel.edit { copy(email = it) } }
        }
        row {
            FormTextField(
                value = state.fields.phone,
                placeholder = "Phone Number",
                testTag = TestTags.VisitorInfo.PHONE,
                keyboardOptions = PlainTextKeyboard.copy(keyboardType = KeyboardType.Phone)
            ) { viewModel.edit { copy(phone = it) } }
        }
        row { FormValue("Visitor ID", state.visitorId.ifEmpty { "N/A" }) }
        row { FormValue("Generated Name", state.generatedName.ifEmpty { "N/A" }) }
        row {
            FormTextField(state.fields.externalId, "External ID", TestTags.AndroidOnly.EXTERNAL_ID) {
                viewModel.edit { copy(externalId = it) }
            }
        }
    }
}

@Composable
private fun NotesSection(state: VisitorInfoUiState, viewModel: VisitorInfoViewModel) {
    FormSection {
        row {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HeaderWithMethod(
                    title = "Notes",
                    segments = listOf(
                        Segment(NoteUpdateMethod.REPLACE, "Replace", TestTags.VisitorInfo.NOTES_REPLACE),
                        Segment(NoteUpdateMethod.APPEND, "Append", TestTags.VisitorInfo.NOTES_APPEND)
                    ),
                    selected = state.notesMethod,
                    onSelect = viewModel::setNotesMethod
                )
                PlainTextField(
                    value = state.fields.notes,
                    placeholder = "",
                    testTag = TestTags.VisitorInfo.NOTES,
                    onValueChange = { viewModel.edit { copy(notes = it) } },
                    modifier = Modifier
                        .border(1.dp, AppColors.separator, RoundedCornerShape(8.dp))
                        .padding(8.dp)
                        .heightIn(min = 84.dp),
                    keyboardOptions = KeyboardOptions.Default,
                    singleLine = false
                )
            }
        }
    }
}

@Composable
private fun CustomAttributesSection(state: VisitorInfoUiState, viewModel: VisitorInfoViewModel) {
    FormSection {
        row {
            Box(Modifier.padding(16.dp)) {
                HeaderWithMethod(
                    title = "Custom Attributes",
                    segments = listOf(
                        Segment(CustomAttributesUpdateMethod.REPLACE, "Replace", TestTags.VisitorInfo.ATTRIBUTES_REPLACE),
                        Segment(CustomAttributesUpdateMethod.MERGE, "Merge", TestTags.VisitorInfo.ATTRIBUTES_MERGE)
                    ),
                    selected = state.attributesMethod,
                    onSelect = viewModel::setAttributesMethod
                )
            }
        }
        state.fields.customAttributes.forEachIndexed { index, attribute ->
            row("attribute ${attribute.id}") {
                CustomAttributeRow(index, attribute, viewModel::editAttribute) { viewModel.removeAttribute(attribute.id) }
            }
        }
        row("add") {
            FormRow(
                Modifier
                    .testTag(TestTags.VisitorInfo.ADD_ATTRIBUTE)
                    .clickable(role = Role.Button, onClick = viewModel::addAttribute)
            ) {
                Icon(painterResource(R.drawable.app_ic_add_circle), contentDescription = null, tint = AppColors.blue)
                Text("Add Custom Attribute", color = AppColors.blue, fontSize = 17.sp)
            }
        }
    }
}

@Composable
private fun CustomAttributeRow(index: Int, attribute: CustomAttribute, onEdit: (CustomAttribute) -> Unit, onDelete: () -> Unit) {
    SwipeToDismissBox(
        state = rememberSwipeToDismissBoxState(),
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(AppColors.red)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(painterResource(R.drawable.app_ic_delete), contentDescription = "Delete", tint = Color.White)
            }
        },
        enableDismissFromStartToEnd = false,
        onDismiss = { if (it == SwipeToDismissBoxValue.EndToStart) onDelete() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PlainTextField(attribute.key, "Key", TestTags.VisitorInfo.attributeKey(index), { onEdit(attribute.copy(key = it)) })
            PlainTextField(attribute.value, "Value", TestTags.VisitorInfo.attributeValue(index), { onEdit(attribute.copy(value = it)) })
        }
    }
}

@Composable
private fun <T> HeaderWithMethod(title: String, segments: List<Segment<T>>, selected: T, onSelect: (T) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        SegmentedControl(segments, selected, Modifier.width(150.dp), onSelect)
    }
}
