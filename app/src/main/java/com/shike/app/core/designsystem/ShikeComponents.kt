package com.shike.app.core.designsystem

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun PaperCard(
    modifier: Modifier = Modifier,
    containerColor: Color = Shike.colors.surfaceElevated,
    borderColor: Color = Shike.colors.hairline,
    cornerRadius: Dp = 14.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Surface(
        modifier = modifier.let {
            if (onClick != null) it.clip(shape).clickable(onClick = onClick) else it
        },
        shape = shape,
        color = containerColor,
        border = BorderStroke(0.75.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun QuietTagPill(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = Shike.colors.accentSage,
    softColor: Color = Shike.colors.accentSageSoft,
    onClick: (() -> Unit)? = null,
) {
    val bg = if (selected) accentColor else softColor
    val fg = if (selected) Shike.colors.canvas else accentColor
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = fg,
        )
    }
}

fun clipSourceDisplayName(source: String?): String = when (source?.uppercase()) {
    "DOUYIN" -> "抖音"
    "XHS" -> "小红书"
    "ZHIHU" -> "知乎"
    "BILI" -> "B站"
    "WECHAT" -> "微信"
    "WEB" -> "网页"
    "IMAGE" -> "截屏"
    else -> "剪藏"
}
