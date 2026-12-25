package com.shike.app.feature.reflect.achievements

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.AchievementCategory
import com.shike.app.core.achievements.AchievementTriggerMode
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import kotlinx.coroutines.launch

private enum class AchievementTabFilter(val label: String) {
    ALL("全部"),
    UNLOCKED("已解锁"),
    TIERED("进阶"),
    LIFE("经历"),
    GROWTH("成长"),
    MILESTONE("成绩"),
    HISTORY("历史"),
    PHILOSOPHY("哲学"),
    HIDDEN("隐藏"),
    ATTESTABLE("人生图鉴"),
    CUSTOM("自定义"),
}

@Composable
internal fun AchievementsSubTab(
    evaluated: List<EvaluatedAchievement>,
    customAchievements: List<AchievementEntity>,
    achievementMemories: List<AchievementMemoryEntity>,
    allMoments: List<MomentWithDetails>,
    onCreateCustom: suspend (title: String, description: String, accentColor: String) -> Unit,
    onDeleteCustom: suspend (String) -> Unit,
    onAttestAchievement: suspend (code: String, note: String, achievedDate: String?, linkedMomentId: String?) -> Unit,
    onRevokeAttestation: suspend (code: String) -> Unit,
    onLinkMemory: suspend (achievementKey: String, momentId: String) -> Unit,
    onUnlinkMemory: suspend (achievementKey: String, momentId: String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    var filter by remember { mutableStateOf(AchievementTabFilter.ALL) }
    var showCreateCustom by remember { mutableStateOf(false) }
    var selectedAchievementCode by remember { mutableStateOf<String?>(null) }
    var selectedCustomId by remember { mutableStateOf<String?>(null) }

    val unlockedCount = remember(evaluated) { evaluated.count { it.unlocked } }
    val totalCount = evaluated.size
    val totalTierRanks = remember(evaluated) { evaluated.sumOf { it.currentTier } }
    val maxTierRanks = remember(evaluated) { evaluated.sumOf { it.def.maxTier } }
    val hiddenUnlockedCount = remember(evaluated) { evaluated.count { it.def.isHidden && it.unlocked } }
    val hiddenTotalCount = remember(evaluated) { evaluated.count { it.def.isHidden } }
    val pct = if (totalCount == 0) 0 else (unlockedCount * 100 / totalCount)

    val displayedSystem = remember(evaluated, filter) {
        val base = when (filter) {
            AchievementTabFilter.ALL -> evaluated
            AchievementTabFilter.UNLOCKED -> evaluated.filter { it.unlocked }
            AchievementTabFilter.TIERED -> evaluated.filter { it.def.category == AchievementCategory.TIERED }
            AchievementTabFilter.LIFE -> evaluated.filter { it.def.category == AchievementCategory.LIFE }
            AchievementTabFilter.GROWTH -> evaluated.filter { it.def.category == AchievementCategory.GROWTH }
            AchievementTabFilter.MILESTONE -> evaluated.filter { it.def.category == AchievementCategory.MILESTONE }
            AchievementTabFilter.HISTORY -> evaluated.filter { it.def.category == AchievementCategory.HISTORY }
            AchievementTabFilter.PHILOSOPHY -> evaluated.filter { it.def.category == AchievementCategory.PHILOSOPHY }
            AchievementTabFilter.HIDDEN -> evaluated.filter { it.def.isHidden }
            AchievementTabFilter.ATTESTABLE -> evaluated.filter { it.def.triggerMode == AchievementTriggerMode.ATTESTABLE }
            AchievementTabFilter.CUSTOM -> emptyList()
        }
        base.sortedWith(
            compareByDescending<EvaluatedAchievement> { it.unlocked }
                .thenBy { it.def.isHidden }
                .thenByDescending { it.progressFraction },
        )
    }

    val momentsById = remember(allMoments) { allMoments.associateBy { it.moment.id } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "ach_banner") {
            PaperCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = Shike.colors.accentAmberSoft,
                borderColor = Shike.colors.accentAmber.copy(alpha = 0.3f),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SteamBadgeMedallion(
                        icon = Icons.Outlined.EmojiEvents,
                        accent = Shike.colors.accentAmber,
                        unlocked = unlockedCount > 0,
                        isHiddenLocked = false,
                        tierLevel = if (unlockedCount >= 30) 4 else if (unlockedCount >= 15) 3 else if (unlockedCount >= 5) 2 else 1,
                        sizeDp = 54,
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "人生博物志 · $unlockedCount / $totalCount",
                                style = MaterialTheme.typography.titleMedium,
                                color = Shike.colors.textPrimary,
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "$pct%",
                                style = MaterialTheme.typography.titleMedium,
                                color = Shike.colors.accentAmber,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { if (totalCount == 0) 0f else unlockedCount.toFloat() / totalCount.toFloat() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Shike.colors.accentAmber,
                            trackColor = Shike.colors.hairline,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "阶梯印记 $totalTierRanks/$maxTierRanks · 隐藏 $hiddenUnlockedCount/$hiddenTotalCount · 自定义 ${customAchievements.size} 枚",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textSecondary,
                        )
                    }
                }
            }
        }

        item(key = "ach_filters") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(AchievementTabFilter.entries) { f ->
                        QuietTagPill(
                            text = f.label,
                            selected = filter == f,
                            accentColor = Shike.colors.accentAmber,
                            softColor = Shike.colors.accentAmberSoft,
                            onClick = { filter = f },
                        )
                    }
                }
                Spacer(Modifier.width(6.dp))
                TextButton(
                    onClick = { showCreateCustom = true },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp), tint = Shike.colors.accentSage)
                    Text("铸章", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentSage)
                }
            }
        }

        if (filter == AchievementTabFilter.ATTESTABLE) {
            item(key = "atlas_hint") {
                Text(
                    text = "人生图鉴支持补录过往：点开任意印章，写下一句话见证或关联日记即可落印。",
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                )
            }
        }

        items(displayedSystem, key = { it.def.code }) { item ->
            SteamAchievementCard(
                item = item,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    selectedAchievementCode = item.def.code
                },
            )
        }

        if (filter == AchievementTabFilter.ALL || filter == AchievementTabFilter.CUSTOM) {
            if (customAchievements.isNotEmpty()) {
                item(key = "custom_hdr") {
                    Text(
                        text = "自定义人生成就（${customAchievements.size}）",
                        style = MaterialTheme.typography.labelMedium,
                        color = Shike.colors.textSecondary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                items(customAchievements, key = { "custom_${it.id}" }) { ach ->
                    val memCount = achievementMemories.count { it.achievementKey == "CUSTOM:${ach.id}" }
                    CustomAchievementBadgeCard(
                        achievement = ach,
                        memoryCount = memCount,
                        onClick = { selectedCustomId = ach.id },
                        onDelete = { scope.launch { onDeleteCustom(ach.id) } },
                    )
                }
            } else if (filter == AchievementTabFilter.CUSTOM) {
                item(key = "custom_empty") {
                    PaperCard(modifier = Modifier.fillMaxWidth(), onClick = { showCreateCustom = true }) {
                        Text(
                            "还没有自定义成就。点右上角「+ 铸章」，为自己独一无二的人生里程碑铸造一枚专属火漆印章。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    val selectedEval = selectedAchievementCode?.let { code -> evaluated.firstOrNull { it.def.code == code } }
    if (selectedEval != null) {
        val key = "SYS:${selectedEval.def.code}"
        val linkedMemories = achievementMemories.filter { it.achievementKey == key }
        AchievementDetailDialog(
            item = selectedEval,
            linkedMoments = linkedMemories.mapNotNull { momentsById[it.targetId] },
            allMoments = allMoments,
            onAttest = { note, date, momentId ->
                scope.launch {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onAttestAchievement(selectedEval.def.code, note, date, momentId)
                }
            },
            onRevokeAttestation = {
                scope.launch { onRevokeAttestation(selectedEval.def.code) }
            },
            onLinkMoment = { momentId ->
                scope.launch { onLinkMemory(key, momentId) }
            },
            onUnlinkMoment = { momentId ->
                scope.launch { onUnlinkMemory(key, momentId) }
            },
            onDismiss = { selectedAchievementCode = null },
        )
    }

    val selectedCustom = selectedCustomId?.let { cid -> customAchievements.firstOrNull { it.id == cid } }
    if (selectedCustom != null) {
        val key = "CUSTOM:${selectedCustom.id}"
        val linkedMemories = achievementMemories.filter { it.achievementKey == key }
        CustomAchievementDetailDialog(
            achievement = selectedCustom,
            linkedMoments = linkedMemories.mapNotNull { momentsById[it.targetId] },
            allMoments = allMoments,
            onLinkMoment = { momentId -> scope.launch { onLinkMemory(key, momentId) } },
            onUnlinkMoment = { momentId -> scope.launch { onUnlinkMemory(key, momentId) } },
            onDismiss = { selectedCustomId = null },
        )
    }

    if (showCreateCustom) {
        CreateCustomAchievementDialog(
            onDismiss = { showCreateCustom = false },
            onCreate = { title, desc, colorKey ->
                scope.launch {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCreateCustom(title, desc, colorKey)
                    showCreateCustom = false
                }
            },
        )
    }
}

@Composable
private fun CreateCustomAchievementDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, description: String, accentColor: String) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var colorKey by remember { mutableStateOf("AMBER") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Shike.colors.surfaceElevated,
        title = { Text("铸造专属人生成就", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text("成就名称") },
                    placeholder = { Text("如：第一次独自看海") },
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    maxLines = 3,
                    label = { Text("达成意义 / 写给自己的话") },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AMBER" to "琥珀金", "SAGE" to "鼠尾草", "VAULT" to "暮光紫").forEach { (k, label) ->
                        QuietTagPill(
                            text = label,
                            selected = colorKey == k,
                            onClick = { colorKey = k },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onCreate(title, desc, colorKey) },
            ) { Text("落印并珍藏", color = Shike.colors.accentAmber) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消", color = Shike.colors.textSecondary)
            }
        },
    )
}
