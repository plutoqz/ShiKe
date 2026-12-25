package com.shike.app.feature.reflect.clips

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.shike.app.core.database.journal.ClipStatus
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.clipSourceDisplayName
import kotlinx.coroutines.launch
import java.io.File

@Composable
internal fun ClipsSubTab(
    allMoments: List<MomentWithDetails>,
    resolveMediaFile: (String) -> File,
    onCreateManualClip: suspend (rawUrlOrText: String, note: String) -> Unit,
    onUpdateMoment: suspend (MomentEntity, String, String?) -> Unit,
    onUpdateClipStatus: suspend (String, String) -> Unit,
    onDeleteMoment: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val clips = remember(allMoments) { allMoments.filter { it.moment.entryType == EntryType.CLIP } }
    var selectedSource by remember { mutableStateOf<String?>(null) }
    var selectedStatus by remember { mutableStateOf<String?>(null) }
    var editingClip by remember { mutableStateOf<MomentEntity?>(null) }
    var showAddClipDialog by remember { mutableStateOf(false) }

    val sources = remember(clips) {
        listOf(null to "全部(${clips.size})") +
            clips.mapNotNull { it.moment.clipSource }.distinct().map { it to clipSourceDisplayName(it) }
    }
    val filtered = remember(clips, selectedSource, selectedStatus) {
        clips.filter { detail ->
            val okSource = selectedSource == null || detail.moment.clipSource == selectedSource
            val okStatus = selectedStatus == null || detail.moment.clipStatus == selectedStatus
            okSource && okStatus
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 10.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                listOf(
                    null to "全部",
                    ClipStatus.UNREAD to "待消化",
                    ClipStatus.DIGESTED to "已沉淀",
                ).forEach { (st, label) ->
                    QuietTagPill(
                        text = label,
                        selected = selectedStatus == st,
                        accentColor = Shike.colors.accentSage,
                        softColor = Shike.colors.accentSageSoft,
                        onClick = { selectedStatus = st },
                    )
                }
            }
            TextButton(
                onClick = { showAddClipDialog = true },
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Icon(Icons.Outlined.AddLink, null, modifier = Modifier.size(16.dp), tint = Shike.colors.accentAmber)
                Spacer(Modifier.width(4.dp))
                Text("贴链接", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentAmber)
            }
        }

        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(sources) { (code, label) ->
                QuietTagPill(
                    text = label,
                    selected = selectedSource == code,
                    accentColor = Shike.colors.accentAmber,
                    softColor = Shike.colors.accentAmberSoft,
                    onClick = { selectedSource = code },
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    PaperCard(modifier = Modifier.fillMaxWidth(), onClick = { showAddClipDialog = true }) {
                        Text(
                            text = if (clips.isEmpty()) {
                                "在抖音、小红书、知乎或浏览器点「分享 → 收进拾刻」，或点右上角「贴链接」，收藏与批注就会安静沉淀在这里。"
                            } else {
                                "当前筛选条件下没有剪藏记录。"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                }
            } else {
                items(filtered, key = { "clip_${it.moment.id}" }) { detail ->
                    RichSummaryCard(
                        detail = detail,
                        resolveMediaFile = resolveMediaFile,
                        onOpenUrl = { url -> openExternalUrl(context, url) },
                        onCopyUrl = { url -> copyUrlToClipboard(context, url) },
                        onToggleClipStatus = {
                            val next = if (detail.moment.clipStatus == ClipStatus.DIGESTED) ClipStatus.UNREAD else ClipStatus.DIGESTED
                            scope.launch { onUpdateClipStatus(detail.moment.id, next) }
                        },
                        onEdit = { editingClip = detail.moment },
                        onDelete = { onDeleteMoment(detail.moment.id) },
                    )
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    editingClip?.let { target ->
        EditClipOrMomentDialog(
            target = target,
            onSave = { newContent, newTitle ->
                scope.launch {
                    onUpdateMoment(target, newContent, newTitle)
                    editingClip = null
                }
            },
            onDismiss = { editingClip = null },
        )
    }

    if (showAddClipDialog) {
        var rawText by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddClipDialog = false },
            containerColor = Shike.colors.surfaceElevated,
            title = { Text("手动收存剪藏", style = MaterialTheme.typography.titleLarge) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = rawText,
                        onValueChange = { rawText = it },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        label = { Text("链接或分享口令") },
                        placeholder = { Text("粘贴网址、抖音/小红书/知乎分享文本") },
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                        label = { Text("此刻为什么想存它（可选）") },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = rawText.isNotBlank(),
                    onClick = {
                        scope.launch {
                            onCreateManualClip(rawText, note)
                            showAddClipDialog = false
                            Toast.makeText(context, "已收进剪藏与此刻", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) { Text("收下", color = Shike.colors.accentAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showAddClipDialog = false }) {
                    Text("取消", color = Shike.colors.textSecondary)
                }
            },
        )
    }
}

@Composable
internal fun RichSummaryCard(
    detail: MomentWithDetails,
    resolveMediaFile: (String) -> File,
    onOpenUrl: (String) -> Unit,
    onCopyUrl: (String) -> Unit,
    onToggleClipStatus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val m = detail.moment
    val isClip = m.entryType == EntryType.CLIP
    val isDigested = m.clipStatus == ClipStatus.DIGESTED
    var menuExpanded by remember { mutableStateOf(false) }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = m.clipUrl?.let { url -> { onOpenUrl(url) } },
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(m.dateKey, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
            if (isClip) {
                Spacer(Modifier.width(8.dp))
                QuietTagPill(
                    text = clipSourceDisplayName(m.clipSource),
                    accentColor = Shike.colors.accentAmber,
                    softColor = Shike.colors.accentAmberSoft,
                )
                Spacer(Modifier.width(6.dp))
                QuietTagPill(
                    text = if (isDigested) "✓ 已沉淀" else "待消化",
                    selected = isDigested,
                    accentColor = Shike.colors.accentSage,
                    softColor = Shike.colors.accentSageSoft,
                    onClick = onToggleClipStatus,
                )
            } else {
                MoodType.labelOf(m.mood)?.let { moodLabel ->
                    Spacer(Modifier.width(8.dp))
                    QuietTagPill(text = moodLabel)
                }
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "更多操作",
                        tint = Shike.colors.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Shike.colors.surfaceElevated,
                ) {
                    if (isClip) {
                        DropdownMenuItem(
                            text = { Text(if (isDigested) "标为待消化" else "标为已沉淀") },
                            leadingIcon = {
                                Icon(
                                    if (isDigested) Icons.Outlined.RadioButtonUnchecked else Icons.Outlined.CheckCircle,
                                    null,
                                    modifier = Modifier.size(18.dp),
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onToggleClipStatus()
                            },
                        )
                    }
                    if (!m.clipUrl.isNullOrBlank()) {
                        DropdownMenuItem(
                            text = { Text("复制链接") },
                            leadingIcon = { Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                menuExpanded = false
                                onCopyUrl(m.clipUrl)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("编辑") },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("删除", color = Shike.colors.danger) },
                        leadingIcon = {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                null,
                                tint = Shike.colors.danger,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }

        if (m.content.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = m.content,
                style = MaterialTheme.typography.bodyLarge,
                color = Shike.colors.textPrimary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!m.clipTitle.isNullOrBlank() || !m.clipUrl.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = Shike.colors.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, Shike.colors.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.Link, null, tint = Shike.colors.accentAmber, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = m.clipTitle?.ifBlank { m.clipUrl.orEmpty() } ?: m.clipUrl.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        m.clipUrl?.let { url ->
                            Text(
                                text = runCatching { Uri.parse(url).host ?: url }.getOrDefault(url) + " · 点击跳转",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (detail.media.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(detail.media.sortedBy { it.sortOrder }, key = { it.id }) { media ->
                    AsyncImage(
                        model = resolveMediaFile(media.localWebpPath),
                        contentDescription = "剪藏图片",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(84.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditClipOrMomentDialog(
    target: MomentEntity,
    onSave: (newContent: String, newTitle: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var editedText by remember(target.id) { mutableStateOf(target.content) }
    var editedTitle by remember(target.id) { mutableStateOf(target.clipTitle.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = {
            Text(
                text = if (target.entryType == EntryType.CLIP) "编辑剪藏" else "修改记录",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (target.entryType == EntryType.CLIP) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("剪藏标题") },
                    )
                }
                OutlinedTextField(
                    value = editedText,
                    onValueChange = { editedText = it },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                    label = { Text(if (target.entryType == EntryType.CLIP) "我的批注 / 感悟" else "正文内容") },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(editedText, if (target.entryType == EntryType.CLIP) editedTitle else target.clipTitle) }) {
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

internal fun openExternalUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
}

internal fun copyUrlToClipboard(context: Context, url: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Shike Clip URL", url))
    Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
}
