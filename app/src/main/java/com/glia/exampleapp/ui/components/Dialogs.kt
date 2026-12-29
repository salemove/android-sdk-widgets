package com.glia.exampleapp.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.exposeTestTags
import com.glia.exampleapp.ui.theme.AppColors

data class AlertData(val title: String, val message: String)

@Composable
fun AppDialog(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(modifier = Modifier.exposeTestTags(), shape = RoundedCornerShape(32.dp), color = Color.White) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    title,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold
                )
                content()
            }
        }
    }
}

@Composable
fun DialogMessage(text: String) {
    Text(
        text,
        modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
        color = AppColors.secondaryLabel,
        fontSize = 17.sp
    )
}

@Composable
fun DialogButton(title: String, testTag: String, isProminent: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .testTag(testTag)
            .fillMaxWidth()
            .height(48.dp)
            .clip(CircleShape)
            .background(if (isProminent) AppColors.blue else AppColors.fill)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(title, color = if (isProminent) Color.White else AppColors.label, fontSize = 17.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun AlertDialog(alert: AlertData, onDismiss: () -> Unit) {
    AppDialog(alert.title, onDismiss) {
        DialogMessage(alert.message)
        DialogButton("OK", TestTags.AndroidOnly.ALERT_OK, isProminent = true, onClick = onDismiss)
    }
}
