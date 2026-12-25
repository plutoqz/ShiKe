package com.shike.app.feature.today.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.designsystem.Shike
import java.io.File

@Composable
internal fun PhotoViewerDialog(
    media: MediaAttachmentEntity,
    localFile: File,
    onOpenOriginal: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Shike.colors.canvas.copy(alpha = 0.97f))
                .clickable(onClick = onDismiss),
        ) {
            AsyncImage(
                model = localFile,
                contentDescription = "照片大图",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(16.dp),
            )
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val kb = (media.sizeBytes / 1024L).coerceAtLeast(1)
                Text(
                    text = "本地记忆图 · ${media.width}×${media.height} · ${kb}KB WebP",
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                )
                media.originalUri?.let { orig ->
                    TextButton(onClick = { onOpenOriginal(orig) }) {
                        Text("查看相册原图", color = Shike.colors.accentSage)
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditMomentDialog(
    target: MomentEntity,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var editedText by remember(target.id) { mutableStateOf(target.content) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("修改记录", style = MaterialTheme.typography.titleLarge) },
        text = {
            OutlinedTextField(
                value = editedText,
                onValueChange = { editedText = it },
                modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                placeholder = { Text("写下此刻的想法…") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onSave(editedText) }) {
                Text("保存", color = Shike.colors.accentSage)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Shike.colors.textSecondary)
            }
        },
    )
}

@Composable
internal fun ReflectionDialog(
    target: MomentEntity,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var refText by remember(target.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("写一句时光追记", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (target.content.isNotBlank()) {
                    Text(
                        text = "原记（${target.dateKey}）：「${target.content}」",
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedTextField(
                    value = refText,
                    onValueChange = { refText = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 88.dp),
                    placeholder = { Text("此刻回望当时的自己，想补一句什么？") },
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = refText.isNotBlank(),
                onClick = { onSubmit(refText) },
            ) { Text("留作回响", color = Shike.colors.accentAmber) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Shike.colors.textSecondary)
            }
        },
    )
}

@Composable
internal fun LinkAchievementDialog(
    evaluatedAchievements: List<EvaluatedAchievement>,
    customAchievements: List<AchievementEntity>,
    onLink: (achievementKey: String, title: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val selectableSystem = remember(evaluatedAchievements) {
        evaluatedAchievements.filter { !it.def.isHidden || it.unlocked }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("挂载到人生成就", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    "选择一枚印章，将这条记录作为它的记忆锚点：",
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                )
                customAchievements.forEach { custom ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onLink("CUSTOM:${custom.id}", custom.title) },
                        color = Shike.colors.accentAmberSoft,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = "✦ ${custom.title}（自定义）",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
                selectableSystem.forEach { item ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onLink("SYS:${item.def.code}", item.displayTitle) },
                        color = Shike.colors.surface,
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = item.displayTitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Shike.colors.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = item.def.category.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textTertiary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭", color = Shike.colors.textSecondary) }
        },
    )
}
