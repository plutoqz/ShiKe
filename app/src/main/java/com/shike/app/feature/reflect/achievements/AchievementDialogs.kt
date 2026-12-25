package com.shike.app.feature.reflect.achievements

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.AchievementTriggerMode
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.export.BookmarkCardExporter
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
internal fun AchievementDetailDialog(
    item: EvaluatedAchievement,
    linkedMoments: List<MomentWithDetails>,
    allMoments: List<MomentWithDetails>,
    onAttest: (note: String, achievedDate: String?, linkedMomentId: String?) -> Unit,
    onRevokeAttestation: () -> Unit,
    onLinkMoment: (String) -> Unit,
    onUnlinkMoment: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val def = item.def
    val isHiddenLocked = def.isHidden && !item.unlocked
    val accent = achievementAccentColor(item)

    var showAttestForm by remember { mutableStateOf(false) }
    var showMomentPicker by remember { mutableStateOf(false) }
    var attestNote by remember(item) { mutableStateOf(item.attestationNote) }
    var attestDate by remember(item) { mutableStateOf(item.achievedDate ?: LocalDate.now().toString()) }
    var exporting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SteamBadgeMedallion(
                    icon = achievementIconFor(def.iconKey),
                    accent = accent,
                    unlocked = item.unlocked,
                    isHiddenLocked = isHiddenLocked,
                    tierLevel = item.currentTier,
                    maxTier = def.maxTier,
                    sizeDp = 72,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isHiddenLocked) "??? · 隐藏印章" else item.displayTitle,
                    style = MaterialTheme.typography.titleLarge,
                    color = Shike.colors.textPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    QuietTagPill(text = def.category.label, accentColor = accent, softColor = achievementSoftAccentColor(item))
                    QuietTagPill(text = def.triggerMode.label)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (isHiddenLocked) def.hiddenHint else def.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Shike.colors.textSecondary,
                )

                if (!isHiddenLocked && def.poeticQuote.isNotBlank()) {
                    Surface(
                        color = Shike.colors.surface,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(0.5.dp, Shike.colors.hairline),
                    ) {
                        Text(
                            text = "「${def.poeticQuote}」",
                            style = MaterialTheme.typography.bodyMedium,
                            fontStyle = FontStyle.Italic,
                            color = Shike.colors.accentAmber,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                if (def.isTiered) {
                    Text("进阶阶梯（当前 ${item.current}${def.unit}）", style = MaterialTheme.typography.labelMedium, color = Shike.colors.textPrimary)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        def.tiers.forEach { tier ->
                            val reached = item.currentTier >= tier.level
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (reached) accent.copy(alpha = 0.10f) else Shike.colors.surface)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (reached) Icons.Outlined.CheckCircle else Icons.Outlined.StarOutline,
                                    contentDescription = null,
                                    tint = if (reached) accent else Shike.colors.textTertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${tier.gradeLabel} · ${tier.title}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (reached) Shike.colors.textPrimary else Shike.colors.textSecondary,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${tier.target}${def.unit}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (reached) accent else Shike.colors.textTertiary,
                                )
                            }
                        }
                    }
                }

                if (item.attestationNote.isNotBlank()) {
                    Surface(
                        color = Shike.colors.accentSageSoft,
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "✦ 见证铭文 · ${item.achievedDate ?: ""}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.accentSage,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.attestationNote,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Shike.colors.textPrimary,
                            )
                        }
                    }
                }

                if (def.triggerMode == AchievementTriggerMode.ATTESTABLE) {
                    if (showAttestForm) {
                        OutlinedTextField(
                            value = attestDate,
                            onValueChange = { attestDate = it },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("达成日期（可补录过往，如 2022-06-20）") },
                        )
                        OutlinedTextField(
                            value = attestNote,
                            onValueChange = { attestNote = it },
                            maxLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("写一句属于这次经历的见证") },
                            placeholder = { Text("那天发生了什么，此刻回望是什么心情？") },
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onAttest(attestNote, attestDate, null)
                                    showAttestForm = false
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Shike.colors.accentAmber,
                                    contentColor = Shike.colors.canvas,
                                ),
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Icon(Icons.Outlined.Verified, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("确认落印")
                            }
                            if (item.isManualAttested) {
                                TextButton(onClick = {
                                    onRevokeAttestation()
                                    showAttestForm = false
                                }) {
                                    Text("撤回印证", color = Shike.colors.danger)
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { showAttestForm = true },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(Icons.Outlined.Verified, null, modifier = Modifier.size(16.dp), tint = Shike.colors.accentAmber)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (item.unlocked) "编辑见证铭文与日期" else "写下见证 · 落印此章",
                                color = Shike.colors.accentAmber,
                            )
                        }
                    }
                }

                if (!isHiddenLocked) {
                    HorizontalDivider(color = Shike.colors.hairline)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "记忆锚点（${linkedMoments.size}）",
                            style = MaterialTheme.typography.labelMedium,
                            color = Shike.colors.textPrimary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = { showMomentPicker = !showMomentPicker },
                            contentPadding = PaddingValues(horizontal = 6.dp),
                        ) {
                            Icon(Icons.Outlined.Link, null, modifier = Modifier.size(15.dp), tint = Shike.colors.accentSage)
                            Spacer(Modifier.width(4.dp))
                            Text(if (showMomentPicker) "收起" else "关联日记", color = Shike.colors.accentSage)
                        }
                    }

                    if (showMomentPicker) {
                        val linkedIds = linkedMoments.map { it.moment.id }.toSet()
                        val candidates = allMoments.filter { it.moment.id !in linkedIds }.take(12)
                        if (candidates.isEmpty()) {
                            Text("暂无可关联的记录", style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                candidates.forEach { m ->
                                    Surface(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .clickable {
                                                onLinkMoment(m.moment.id)
                                                showMomentPicker = false
                                            },
                                        color = Shike.colors.surface,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(m.moment.dateKey, style = MaterialTheme.typography.labelSmall, color = Shike.colors.accentSage)
                                            Text(
                                                text = m.moment.content.ifBlank { m.moment.clipTitle.orEmpty().ifBlank { "图片记录" } },
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (linkedMoments.isEmpty() && !showMomentPicker) {
                        Text(
                            "把与这枚印章相关的日记片段挂载到这里，组成你的专属回忆录。",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                    } else {
                        linkedMoments.forEach { m ->
                            Surface(
                                color = Shike.colors.surface,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.5.dp, Shike.colors.hairline),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.moment.dateKey, style = MaterialTheme.typography.labelSmall, color = Shike.colors.accentAmber)
                                        Text(
                                            text = m.moment.content.ifBlank { m.moment.clipTitle.orEmpty().ifBlank { "图片记录" } },
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    IconButton(onClick = { onUnlinkMoment(m.moment.id) }, modifier = Modifier.size(26.dp)) {
                                        Icon(Icons.Outlined.DeleteOutline, "取消关联", tint = Shike.colors.textTertiary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (item.unlocked) {
                    TextButton(
                        enabled = !exporting,
                        onClick = {
                            exporting = true
                            scope.launch {
                                BookmarkCardExporter.exportAchievementBookmark(context, item)
                                    .onSuccess { Toast.makeText(context, "已保存宣纸印章书签到相册", Toast.LENGTH_SHORT).show() }
                                    .onFailure { Toast.makeText(context, "保存失败：${it.message}", Toast.LENGTH_SHORT).show() }
                                exporting = false
                            }
                        },
                    ) {
                        Icon(Icons.Outlined.Download, null, modifier = Modifier.size(15.dp), tint = Shike.colors.accentAmber)
                        Spacer(Modifier.width(4.dp))
                        Text(if (exporting) "生成中…" else "存书签", color = Shike.colors.accentAmber)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("合上", color = Shike.colors.textPrimary)
                }
            }
        },
    )
}

@Composable
internal fun CustomAchievementDetailDialog(
    achievement: AchievementEntity,
    linkedMoments: List<MomentWithDetails>,
    allMoments: List<MomentWithDetails>,
    onLinkMoment: (String) -> Unit,
    onUnlinkMoment: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var showPicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text(achievement.title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (achievement.description.isNotBlank()) {
                    Text(achievement.description, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textSecondary)
                }
                HorizontalDivider(color = Shike.colors.hairline)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("记忆锚点（${linkedMoments.size}）", style = MaterialTheme.typography.labelMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { showPicker = !showPicker }) {
                        Text(if (showPicker) "收起" else "+ 关联日记", color = Shike.colors.accentSage)
                    }
                }
                if (showPicker) {
                    val linkedIds = linkedMoments.map { it.moment.id }.toSet()
                    allMoments.filter { it.moment.id !in linkedIds }.take(10).forEach { m ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onLinkMoment(m.moment.id)
                                    showPicker = false
                                },
                            color = Shike.colors.surface,
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Text(m.moment.dateKey, style = MaterialTheme.typography.labelSmall, color = Shike.colors.accentSage)
                                Text(m.moment.content.ifBlank { m.moment.clipTitle.orEmpty() }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
                linkedMoments.forEach { m ->
                    Surface(color = Shike.colors.surface, shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.moment.dateKey, style = MaterialTheme.typography.labelSmall, color = Shike.colors.accentAmber)
                                Text(m.moment.content.ifBlank { m.moment.clipTitle.orEmpty() }, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { onUnlinkMoment(m.moment.id) }, modifier = Modifier.size(26.dp)) {
                                Icon(Icons.Outlined.DeleteOutline, "取消关联", tint = Shike.colors.textTertiary, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("合上", color = Shike.colors.textPrimary) }
        },
    )
}
