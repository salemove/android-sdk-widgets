package com.glia.exampleapp.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.glia.exampleapp.ui.TestTags
import com.glia.exampleapp.ui.components.AppDialog
import com.glia.exampleapp.ui.components.DialogButton
import com.glia.exampleapp.ui.components.PlainTextField
import com.glia.exampleapp.ui.theme.AppColors

/** The dialog keeps the JWT between uses, unlike iOS. Its Clear button forgets the saved one. */
@Composable
fun AuthenticationDialog(
    dialog: TokenDialog,
    jwtToken: String,
    accessToken: String,
    onJwtTokenChange: (String) -> Unit,
    onAccessTokenChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val isRefresh = dialog == TokenDialog.REFRESH
    AppDialog(if (isRefresh) "Refresh access token" else "Add JWT authentication token", onDismiss) {
        TokenField(
            value = jwtToken,
            placeholder = "JWT Token",
            testTag = if (isRefresh) TestTags.Authentication.REFRESH_TOKEN else TestTags.Authentication.ID_TOKEN,
            onValueChange = onJwtTokenChange
        )
        TokenField(accessToken, "Access Token (Optional)", TestTags.Authentication.ACCESS_TOKEN, onAccessTokenChange)
        DialogButton(
            title = if (isRefresh) "Refresh" else "Create Authentication",
            testTag = if (isRefresh) TestTags.Authentication.REFRESH else TestTags.Authentication.CREATE,
            onClick = onSubmit
        )
        DialogButton("Clear", TestTags.AndroidOnly.CLEAR_TOKEN, onClick = onClear)
        DialogButton("Cancel", TestTags.Authentication.CANCEL, onClick = onDismiss)
    }
}

@Composable
private fun TokenField(value: String, placeholder: String, testTag: String, onValueChange: (String) -> Unit) {
    Box(
        Modifier
            .background(AppColors.fill, CircleShape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        PlainTextField(value, placeholder, testTag, onValueChange)
    }
}
