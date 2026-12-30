package com.glia.exampleapp.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glia.exampleapp.R
import com.glia.exampleapp.ui.theme.AppColors

@Composable
fun EngagementButton(title: String, @DrawableRes icon: Int, testTag: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .testTag(testTag)
            .height(120.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AppColors.primaryGradient)
            .clickable(role = Role.Button, onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(36.dp), tint = Color.White)
        Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ActionButton(
    title: String,
    @DrawableRes icon: Int,
    testTag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .testTag(testTag)
            .alpha(if (enabled) 1f else 0.5f)
            .height(44.dp),
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        color = AppColors.primary.copy(alpha = 0.1f),
        contentColor = AppColors.primary,
        border = BorderStroke(1.dp, AppColors.primary.copy(alpha = 0.3f))
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp))
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

/** A button that shows [content] below itself while [isExpanded]. */
@Composable
fun EmbeddableContainer(
    title: String,
    isExpanded: Boolean,
    expandedHeight: Dp,
    testTag: String,
    onClick: () -> Unit,
    content: @Composable (Modifier) -> Unit
) {
    Column(modifier = Modifier.animateContentSize(tween(durationMillis = 200))) {
        Row(
            modifier = Modifier
                .testTag(testTag)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AppColors.primary.copy(alpha = 0.1f))
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painterResource(if (isExpanded) R.drawable.app_ic_chevron_down else R.drawable.app_ic_chevron_right),
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        if (isExpanded) {
            content(
                Modifier
                    .padding(top = 8.dp)
                    .fillMaxWidth()
                    .height(expandedHeight)
                    .clip(RoundedCornerShape(8.dp))
            )
        }
    }
}

@Composable
fun MainSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            title,
            modifier = Modifier.padding(horizontal = 4.dp),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}
