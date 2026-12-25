package com.shike.app.feature.reflect.review

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.ClipStatus
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.ThemePreference
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.feature.reflect.LifeChronicleCard
import com.shike.app.feature.reflect.LifeInYearsGridCard
import com.shike.app.feature.reflect.MonthlyQuietDigestCard
import com.shike.app.feature.reflect.ReflectDataState
import com.shike.app.feature.reflect.ReflectViewModel
import com.shike.app.feature.reflect.clips.EditClipOrMomentDialog
import com.shike.app.feature.reflect.clips.RichSummaryCard
import com.shike.app.feature.reflect.clips.copyUrlToClipboard
import com.shike.app.feature.reflect.clips.openExternalUrl
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReviewSubTab(
    viewModel: ReflectViewModel,
    data: ReflectDataState,
    evaluatedAchievements: List<EvaluatedAchievement>,
    onDeleteMoment: (String) -> Unit,
    onExportJournalBackup: () -> Unit,
    onImportJournalBackup: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val searchQuery by viewModel.searchQuery.collectAsState()
    val selectedTagName by viewModel.selectedTagName.collectAsState()
    val filteredMoments by viewModel.filteredReviewMoments.collectAsState()
    val echoState by viewModel.echoState.collectAsState()

    var editingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    val currentTheme = data.userProfile?.themeMode ?: ThemePreference.SYSTEM

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(key = "echo") {
            PaperCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = Shike.colors.accentAmberSoft,
                borderColor = Shike.colors.accentAmber.copy(alpha = 0.25f),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(echoState.label, style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentAmber)
                    Spacer(Modifier.weight(1f))
                    if (echoState.totalCount > 1) {
                        IconButton(onClick = viewModel::cycleEcho, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Outlined.Refresh,
                                contentDescription = "换一条",
                                tint = Shike.colors.accentAmber,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                val currentEcho = echoState.current
                if (currentEcho != null) {
                    Text(
                        text = "「${currentEcho.moment.content}」",
                        style = MaterialTheme.typography.bodyLarge,
                        color = Shike.colors.textPrimary,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(8.dp))
                    val moodSuffix = MoodType.labelOf(currentEcho.moment.mood)?.let { " · $it" } ?: ""
                    Text(
                        text = currentEcho.moment.dateKey + moodSuffix + (currentEcho.moment.placeName?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textSecondary,
                    )
                } else {
                    Text(
                        text = "写下几段日常之后，这里会在不经意间翻出一页过去的你。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textSecondary,
                    )
                }
            }
        }

        item(key = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = Shike.colors.textTertiary) },
                trailingIcon = {
                    if (searchQuery.isNotBlank() || selectedTagName != null) {
                        IconButton(onClick = viewModel::clearSearchAndTag) {
                            Icon(Icons.Outlined.Close, "清除", tint = Shike.colors.textTertiary)
                        }
                    }
                },
                placeholder = {
                    Text(
                        "搜想法、追记、地点、剪藏或标签…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textTertiary,
                    )
                },
            )
        }

        if (data.tags.isNotEmpty()) {
            item(key = "tags") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    data.tags.take(15).forEach { tag ->
                        QuietTagPill(
                            text = "#${tag.name}",
                            selected = selectedTagName == tag.name,
                            onClick = { viewModel.toggleTagFilter(tag.name) },
                        )
                    }
                }
            }
        }

        if (searchQuery.isNotBlank() || selectedTagName != null) {
            item(key = "res_hdr") {
                Text("找到 ${filteredMoments.size} 条记录", style = MaterialTheme.typography.labelMedium, color = Shike.colors.textSecondary)
            }
            items(filteredMoments, key = { "res_${it.moment.id}" }) { detail ->
                RichSummaryCard(
                    detail = detail,
                    resolveMediaFile = viewModel::resolveMediaFile,
                    onOpenUrl = { url -> openExternalUrl(context, url) },
                    onCopyUrl = { url -> copyUrlToClipboard(context, url) },
                    onToggleClipStatus = {
                        val next = if (detail.moment.clipStatus == ClipStatus.DIGESTED) ClipStatus.UNREAD else ClipStatus.DIGESTED
                        scope.launch { viewModel.updateClipStatus(detail.moment.id, next) }
                    },
                    onEdit = { editingMoment = detail.moment },
                    onDelete = { onDeleteMoment(detail.moment.id) },
                )
            }
        } else {
            if (data.allMoments.isNotEmpty()) {
                item(key = "monthly_digest") {
                    MonthlyQuietDigestCard(allMoments = data.allMoments)
                }
            }

            item(key = "life_grid") {
                LifeInYearsGridCard(
                    userProfile = data.userProfile,
                    onViewedLifeGrid = viewModel::markLifeGridViewed,
                    onOpenProfile = onOpenProfile,
                )
            }

            item(key = "life_chronicle") {
                LifeChronicleCard(
                    lifeStages = data.lifeStages,
                    evaluatedAchievements = evaluatedAchievements,
                    customAchievements = data.customAchievements,
                    onOpenProfile = onOpenProfile,
                )
            }

            item(key = "profile_shortcut") {
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenProfile,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PersonOutline, null, tint = Shike.colors.accentSage, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("关于我 · 个人档案与人生基线", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                            Text("设置年龄、性别、已走过的城市与人生阶段", style = MaterialTheme.typography.labelSmall, color = Shike.colors.textSecondary)
                        }
                    }
                }
            }

            item(key = "theme_card") {
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Shike.colors.surface,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Palette, null, tint = Shike.colors.accentAmber, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("纸张氛围", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            ThemePreference.SYSTEM to "跟随系统",
                            ThemePreference.PAPER_LIGHT to "宣纸暖白",
                            ThemePreference.PARCHMENT to "素笺微黄",
                            ThemePreference.DARK_INK to "暖炭墨灰",
                        ).forEach { (code, label) ->
                            QuietTagPill(
                                text = label,
                                selected = currentTheme == code,
                                accentColor = Shike.colors.accentAmber,
                                softColor = Shike.colors.accentAmberSoft,
                                onClick = { scope.launch { viewModel.selectTheme(code) } },
                            )
                        }
                    }
                }
            }

            item(key = "backup_card") {
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Shike.colors.surface,
                ) {
                    Text("本地档案与备份", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    val mb = String.format(Locale.US, "%.2f MB", data.totalMediaBytes / (1024.0 * 1024.0))
                    Text(
                        text = "共 ${data.allMoments.size} 条记录 · 本地 WebP 照片占用 $mb · 含 Markdown + GeoJSON",
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        QuietActionChip(Icons.Outlined.Upload, "导出可读档案(.zip)", onExportJournalBackup)
                        QuietActionChip(Icons.Outlined.Download, "从备份恢复", onImportJournalBackup)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    editingMoment?.let { target ->
        EditClipOrMomentDialog(
            target = target,
            onSave = { newContent, newTitle ->
                scope.launch {
                    viewModel.updateMoment(target, newContent, newTitle)
                    editingMoment = null
                }
            },
            onDismiss = { editingMoment = null },
        )
    }
}

@Composable
private fun QuietActionChip(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .background(Shike.colors.surfaceElevated, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Shike.colors.accentSage, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = Shike.colors.textPrimary)
    }
}
