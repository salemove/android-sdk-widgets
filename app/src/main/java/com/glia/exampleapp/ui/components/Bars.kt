package com.glia.exampleapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.ui.theme.AppColors

@Composable
fun TopBar(
    title: @Composable () -> Unit,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .height(44.dp)
    ) {
        Box(Modifier.align(Alignment.CenterStart)) { leading() }
        Box(Modifier.align(Alignment.Center)) { title() }
        Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
    }
}

/** The white capsule around top bar buttons. */
@Composable
fun BarCapsule(content: @Composable RowScope.() -> Unit) {
    Surface(shape = CircleShape, color = Color.White, shadowElevation = 6.dp) {
        Row(Modifier.height(44.dp), verticalAlignment = Alignment.CenterVertically, content = content)
    }
}

@Composable
fun BarIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    testTag: String,
    tint: Color = AppColors.primary,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.testTag(testTag).size(44.dp)) {
        Icon(painterResource(icon), contentDescription, Modifier.size(24.dp), tint)
    }
}

@Composable
fun BarTextButton(title: String, testTag: String, isBold: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    BarCapsule {
        TextButton(onClick = onClick, modifier = Modifier.testTag(testTag).height(44.dp), enabled = enabled) {
            Text(
                title,
                color = if (enabled) AppColors.label else AppColors.placeholder,
                fontSize = 17.sp,
                fontWeight = if (isBold) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

/** A screen that looks like an iOS sheet. */
@Composable
fun Sheet(
    title: String,
    background: Color = AppColors.groupedBackground,
    leading: @Composable () -> Unit = {},
    trailing: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit
) {
    Box(
        Modifier
            .fillMaxSize()
            .background(AppColors.behindSheet)
            .statusBarsPadding()
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
            color = background
        ) {
            Column {
                TopBar(title = { Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }, leading = leading, trailing = trailing)
                content()
            }
        }
    }
}
