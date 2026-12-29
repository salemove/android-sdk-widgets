package com.glia.exampleapp.ui.sensitivedata

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.data.AppState
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.BarCapsule
import com.glia.exampleapp.ui.components.BarIconButton
import com.glia.exampleapp.ui.components.Sheet
import com.glia.exampleapp.ui.theme.AppColors

@Composable
fun SensitiveDataScreen(appState: AppState, onClose: () -> Unit) {
    DisposableEffect(Unit) {
        // Keeps a pause that was set from the menu.
        val wasPaused = appState.sdkState.value.isLiveObservationPaused
        appState.setLiveObservationPaused(true)
        onDispose { appState.setLiveObservationPaused(wasPaused) }
    }

    Sheet(
        title = "Sensitive Data",
        background = Color.White,
        trailing = {
            BarCapsule { BarIconButton(R.drawable.app_ic_close, "Close", TestTags.SensitiveData.CLOSE, AppColors.label, onClose) }
        }
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                "This screen emulates the integrator application screen with sensitive data.\n" +
                    "Be aware this screen should not be visible to the operator during Live Observation.",
                modifier = Modifier
                    .testTag(TestTags.SensitiveData.MESSAGE)
                    .padding(horizontal = 20.dp),
                fontSize = 17.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}
