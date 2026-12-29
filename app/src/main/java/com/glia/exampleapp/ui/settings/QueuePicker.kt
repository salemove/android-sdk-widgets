package com.glia.exampleapp.ui.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.BarTextButton
import com.glia.exampleapp.ui.components.Form
import com.glia.exampleapp.ui.components.FormRow
import com.glia.exampleapp.ui.components.FormSection
import com.glia.exampleapp.ui.components.Sheet
import com.glia.exampleapp.ui.theme.AppColors
import com.glia.widgets.queue.Queue

@Composable
fun QueuePicker(state: QueuesState, selectedId: String, onSelect: (Queue) -> Unit, onClose: () -> Unit) {
    BackHandler(onBack = onClose)

    Sheet(
        title = "Select Queue",
        trailing = { BarTextButton("Done", TestTags.AndroidOnly.QUEUE_PICKER_DONE, onClick = onClose) }
    ) {
        when (state) {
            QueuesState.Loading -> Message("Loading queues...") {
                CircularProgressIndicator(color = AppColors.secondaryLabel, strokeWidth = 2.dp)
            }

            is QueuesState.Failed -> Message("Failed to load queues", state.message) {
                MessageIcon(R.drawable.app_ic_warning, AppColors.orange)
            }

            is QueuesState.Loaded -> if (state.queues.isEmpty()) {
                Message("No queues available") { MessageIcon(R.drawable.app_ic_inbox, AppColors.secondaryLabel) }
            } else {
                Queues(state.queues, selectedId, onSelect)
            }
        }
    }
}

@Composable
private fun Queues(queues: List<Queue>, selectedId: String, onSelect: (Queue) -> Unit) {
    Form {
        FormSection {
            queues.forEach { queue ->
                row(queue.id) {
                    FormRow(Modifier.clickable(role = Role.Button) { onSelect(queue) }) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(queue.name, fontSize = 17.sp)
                            Text(queue.id, color = AppColors.secondaryLabel, fontSize = 12.sp)
                        }
                        if (queue.id == selectedId) {
                            Icon(painterResource(R.drawable.app_ic_check), contentDescription = "Selected", tint = AppColors.blue)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Message(title: String, details: String? = null, icon: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        icon()
        Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        details?.let { Text(it, color = AppColors.secondaryLabel, fontSize = 12.sp, textAlign = TextAlign.Center) }
    }
}

@Composable
private fun MessageIcon(@DrawableRes icon: Int, tint: Color) {
    Icon(painterResource(icon), contentDescription = null, Modifier.size(48.dp), tint)
}
