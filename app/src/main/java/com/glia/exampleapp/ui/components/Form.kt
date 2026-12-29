package com.glia.exampleapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.ui.exposeTestTags
import com.glia.exampleapp.ui.theme.AppColors

/** Tokens, IDs and domains must stay as typed. */
val PlainTextKeyboard: KeyboardOptions = KeyboardOptions(
    capitalization = KeyboardCapitalization.None,
    autoCorrectEnabled = false,
    keyboardType = KeyboardType.Ascii
)

@Composable
fun Form(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
        content = content
    )
}

class FormSectionScope {
    internal val rows: MutableList<Pair<Any?, @Composable () -> Unit>> = mutableListOf()

    /** A row that can move or go away needs a [key] to keep its own state. */
    fun row(key: Any? = null, content: @Composable () -> Unit) {
        rows += key to content
    }
}

@Composable
fun FormSection(title: String? = null, content: FormSectionScope.() -> Unit) {
    val rows = FormSectionScope().apply(content).rows
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        title?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = 16.dp),
                color = AppColors.secondaryLabel,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Surface(shape = RoundedCornerShape(26.dp), color = Color.White) {
            Column {
                rows.forEachIndexed { index, (rowKey, row) ->
                    key(rowKey ?: index) {
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = AppColors.separator)
                        row()
                    }
                }
            }
        }
    }
}

@Composable
fun FormRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun PlainTextField(
    value: String,
    placeholder: String,
    testTag: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = PlainTextKeyboard,
    singleLine: Boolean = true
) {
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier
            .testTag(testTag)
            .fillMaxWidth(),
        textStyle = TextStyle(color = AppColors.label, fontSize = 17.sp),
        keyboardOptions = keyboardOptions,
        singleLine = singleLine,
        cursorBrush = SolidColor(AppColors.blue),
        decorationBox = { field ->
            Box {
                if (value.isEmpty()) Text(placeholder, color = AppColors.placeholder, fontSize = 17.sp)
                field()
            }
        }
    )
}

@Composable
fun FormTextField(
    value: String,
    placeholder: String,
    testTag: String,
    keyboardOptions: KeyboardOptions = PlainTextKeyboard,
    onValueChange: (String) -> Unit
) {
    FormRow { PlainTextField(value, placeholder, testTag, onValueChange, keyboardOptions = keyboardOptions) }
}

@Composable
fun FormValue(title: String, value: String) {
    FormRow {
        Text(title, fontSize = 17.sp)
        Text(value, Modifier.weight(1f), color = AppColors.secondaryLabel, fontSize = 17.sp, textAlign = TextAlign.End)
    }
}

@Composable
fun FormSwitch(title: String, isChecked: Boolean, testTag: String, onCheckedChange: (Boolean) -> Unit) {
    FormRow(
        Modifier
            .testTag(testTag)
            .toggleable(isChecked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        Text(title, Modifier.weight(1f), fontSize = 17.sp)
        Switch(
            checked = isChecked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = AppColors.green,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = AppColors.switchTrack,
                uncheckedBorderColor = AppColors.switchTrack
            )
        )
    }
}

/** A row that opens a menu with [options]. */
@Composable
fun <T> FormPicker(
    title: String,
    options: List<T>,
    testTag: String,
    onSelect: (T) -> Unit,
    optionLabel: @Composable (T) -> Unit,
    selectedLabel: @Composable () -> Unit
) {
    var isExpanded: Boolean by remember { mutableStateOf(false) }
    FormRow(
        Modifier
            .testTag(testTag)
            .clickable(role = Role.DropdownList) { isExpanded = true }
    ) {
        Text(title, Modifier.weight(1f), fontSize = 17.sp)
        Box {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) { selectedLabel() }
            AppMenu(isExpanded, onDismiss = { isExpanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { optionLabel(option) },
                        onClick = {
                            isExpanded = false
                            onSelect(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun <T> FormTextPicker(title: String, selected: T, options: List<T>, label: (T) -> String, testTag: String, onSelect: (T) -> Unit) {
    FormPicker(title, options, testTag, onSelect, optionLabel = { Text(label(it), fontSize = 17.sp) }) {
        Text(label(selected), color = AppColors.blue, fontSize = 17.sp)
        Icon(painterResource(R.drawable.app_ic_unfold), contentDescription = null, Modifier.size(18.dp), AppColors.blue)
    }
}

@Composable
fun AppMenu(isExpanded: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    DropdownMenu(
        expanded = isExpanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.exposeTestTags(),
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.White,
        content = content
    )
}

data class Segment<T>(val value: T, val title: String, val testTag: String? = null)

@Composable
fun <T> SegmentedControl(segments: List<Segment<T>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    Row(
        modifier = modifier
            .selectableGroup()
            .clip(CircleShape)
            .background(AppColors.fill)
            .padding(2.dp)
    ) {
        segments.forEach { segment ->
            val isSelected = segment.value == selected
            Box(
                modifier = Modifier
                    .then(segment.testTag?.let { Modifier.testTag(it) } ?: Modifier)
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (isSelected) Color.White else Color.Transparent)
                    .selectable(isSelected, role = Role.Tab) { onSelect(segment.value) }
                    .padding(vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    segment.title,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1
                )
            }
        }
    }
}
