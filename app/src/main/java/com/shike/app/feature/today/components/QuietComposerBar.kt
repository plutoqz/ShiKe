package com.shike.app.feature.today.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.feature.today.TodayComposerState

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuietComposerBar(
    state: TodayComposerState,
    existingTags: List<TagEntity>,
    onTextChange: (String) -> Unit,
    onRemoveImage: (Uri) -> Unit,
    onPickImages: () -> Unit,
    onToggleMoodRow: () -> Unit,
    onSelectMood: (String) -> Unit,
    onToggleTagRow: () -> Unit,
    onToggleTag: (String) -> Unit,
    onCustomTagInputChange: (String) -> Unit,
    onAddCustomTag: () -> Unit,
    onPlaceInputChange: (String) -> Unit,
    onTapLocate: () -> Unit,
    onTogglePlaceEditor: () -> Unit,
    onClearLocation: () -> Unit,
    onSubmit: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Shike.colors.surface,
        border = BorderStroke(0.75.dp, Shike.colors.hairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            if (state.selectedImages.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    items(state.selectedImages) { uri ->
                        Box(modifier = Modifier.size(64.dp)) {
                            AsyncImage(
                                model = uri,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(8.dp)),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(2.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Shike.colors.textPrimary.copy(alpha = 0.7f))
                                    .clickable { onRemoveImage(uri) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = "移除",
                                    tint = Shike.colors.canvas,
                                    modifier = Modifier.size(12.dp),
                                )
                            }
                        }
                    }
                }
            }

            if (state.showMoodRow || state.selectedMood != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    MoodType.all.forEach { (code, label) ->
                        QuietTagPill(
                            text = label,
                            selected = state.selectedMood == code,
                            accentColor = Shike.colors.accentAmber,
                            softColor = Shike.colors.accentAmberSoft,
                            onClick = { onSelectMood(code) },
                        )
                    }
                }
            }

            if (state.isLocating || state.resolvedLocation != null || state.placeInput.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (state.isLocating) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 1.8.dp,
                            color = Shike.colors.accentSage,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "正在获取本机定位…",
                            style = MaterialTheme.typography.labelMedium,
                            color = Shike.colors.accentSage,
                        )
                    } else {
                        QuietTagPill(
                            text = "📍 ${state.placeInput.ifBlank { state.resolvedLocation?.placeName.orEmpty() }}",
                            selected = false,
                            onClick = onTogglePlaceEditor,
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "点名称可微调",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = onClearLocation, modifier = Modifier.size(24.dp)) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "清除位置",
                                tint = Shike.colors.textTertiary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                    }
                }
            }

            if (state.showPlaceEditor) {
                BasicTextField(
                    value = state.placeInput,
                    onValueChange = onPlaceInputChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = Shike.colors.textPrimary),
                    cursorBrush = SolidColor(Shike.colors.accentSage),
                    decorationBox = { inner ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Shike.colors.canvas)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Outlined.LocationOn,
                                contentDescription = null,
                                tint = Shike.colors.accentSage,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (state.placeInput.isEmpty()) {
                                    Text(
                                        "自定义地点名（保留 GPS 坐标）",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Shike.colors.textTertiary,
                                    )
                                }
                                inner()
                            }
                        }
                    },
                )
            }

            if (state.selectedTags.isNotEmpty() || state.showTagRow) {
                val suggested = remember(existingTags) {
                    val defaults = listOf("思考", "日常", "阅读", "见证历史", "哲学")
                    (existingTags.map { it.name } + defaults).distinct().take(8)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    suggested.forEach { name ->
                        QuietTagPill(
                            text = "#$name",
                            selected = name in state.selectedTags,
                            onClick = { onToggleTag(name) },
                        )
                    }
                    state.selectedTags.filter { it !in suggested }.forEach { extra ->
                        QuietTagPill(
                            text = "#$extra",
                            selected = true,
                            onClick = { onToggleTag(extra) },
                        )
                    }
                }
                if (state.showTagRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        BasicTextField(
                            value = state.customTagInput,
                            onValueChange = onCustomTagInputChange,
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = Shike.colors.textPrimary),
                            cursorBrush = SolidColor(Shike.colors.accentSage),
                            decorationBox = { inner ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Shike.colors.canvas)
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    if (state.customTagInput.isEmpty()) {
                                        Text(
                                            "新建标签，如 散步",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Shike.colors.textTertiary,
                                        )
                                    }
                                    inner()
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onAddCustomTag) {
                            Text("添加", color = Shike.colors.accentSage)
                        }
                    }
                }
            }

            BasicTextField(
                value = state.text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Shike.colors.textPrimary),
                cursorBrush = SolidColor(Shike.colors.accentSage),
                maxLines = if (state.expanded) 6 else 2,
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Shike.colors.canvas)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (state.text.isEmpty()) {
                            Text(
                                text = "写下此刻的想法…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Shike.colors.textTertiary,
                            )
                        }
                        inner()
                    }
                },
            )

            Spacer(Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onPickImages, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.Image,
                        contentDescription = "添加照片",
                        tint = Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleMoodRow, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.Mood,
                        contentDescription = "心境微印记",
                        tint = if (state.showMoodRow || state.selectedMood != null) Shike.colors.accentAmber else Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleTagRow, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.Tag,
                        contentDescription = "标签",
                        tint = if (state.showTagRow || state.selectedTags.isNotEmpty()) Shike.colors.accentSage else Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onTapLocate, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.MyLocation,
                        contentDescription = "获取本机定位",
                        tint = if (state.resolvedLocation != null || state.isLocating) Shike.colors.accentSage else Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                val canSend = (state.text.isNotBlank() || state.selectedImages.isNotEmpty()) && !state.isSaving
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (canSend) Shike.colors.accentSage else Shike.colors.hairline,
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(enabled = canSend, onClick = onSubmit),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (state.isSaving) "保存中" else "记下",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (canSend) Shike.colors.canvas else Shike.colors.textTertiary,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            tint = if (canSend) Shike.colors.canvas else Shike.colors.textTertiary,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                }
            }
        }
    }
}
