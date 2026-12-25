package com.shike.app.feature.reflect

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Anchor
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.FlightTakeoff
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.HourglassBottom
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocalFlorist
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.QuestionMark
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.AchievementCategory
import com.shike.app.core.achievements.AchievementRarity
import com.shike.app.core.achievements.AchievementTriggerMode
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.export.BookmarkCardExporter
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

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

private val achDateDotFormatter = DateTimeFormatter.ofPattern("yyyy.MM.dd", Locale.CHINA)

@Composable
fun AchievementsSubTab(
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
        // Overview progress banner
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

        // Scrollable 7-dimension filter pills + Custom button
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

        // Custom achievements section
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

    // Seal Detail Sheet for System / Tiered / Atlas / Hidden Achievement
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
                scope.launch {
                    onRevokeAttestation(selectedEval.def.code)
                }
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

    // Custom achievement detail + memory linker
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
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var colorKey by remember { mutableStateOf("AMBER") }
        AlertDialog(
            onDismissRequest = { showCreateCustom = false },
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
                    onClick = {
                        scope.launch {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onCreateCustom(title, desc, colorKey)
                            showCreateCustom = false
                        }
                    },
                ) { Text("落印并珍藏", color = Shike.colors.accentAmber) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateCustom = false }) {
                    Text("取消", color = Shike.colors.textSecondary)
                }
            },
        )
    }
}

@Composable
private fun SteamAchievementCard(
    item: EvaluatedAchievement,
    onClick: () -> Unit,
) {
    val def = item.def
    val isHiddenLocked = def.isHidden && !item.unlocked

    val accent = achievementAccentColor(item)
    val softAccent = achievementSoftAccentColor(item)

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (item.unlocked) Shike.colors.surfaceElevated else Shike.colors.surface.copy(alpha = 0.72f),
        borderColor = if (item.unlocked) accent.copy(alpha = 0.42f) else Shike.colors.hairline,
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SteamBadgeMedallion(
                icon = achievementIconFor(def.iconKey),
                accent = accent,
                unlocked = item.unlocked,
                isHiddenLocked = isHiddenLocked,
                tierLevel = item.currentTier,
                maxTier = def.maxTier,
                sizeDp = 52,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (isHiddenLocked) "??? · 隐藏印章" else item.displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (item.unlocked) Shike.colors.textPrimary else Shike.colors.textSecondary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(6.dp))
                    QuietTagPill(
                        text = if (def.isTiered && item.unlocked) {
                            "${item.currentGradeLabel} ${item.currentTier}/${def.maxTier}"
                        } else if (def.triggerMode == AchievementTriggerMode.ATTESTABLE && !item.unlocked) {
                            "可印证"
                        } else {
                            item.currentGradeLabel
                        },
                        accentColor = if (item.unlocked) accent else Shike.colors.textTertiary,
                        softColor = if (item.unlocked) softAccent else Shike.colors.hairline.copy(alpha = 0.5f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isHiddenLocked) def.hiddenHint else def.description,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (isHiddenLocked) FontStyle.Italic else FontStyle.Normal,
                    color = Shike.colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(8.dp))

                when {
                    // Tiered & still has next tier -> show progress toward next tier!
                    def.isTiered && item.nextTier != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accent.copy(alpha = 0.85f),
                                trackColor = Shike.colors.hairline,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${item.current}/${item.effectiveTarget}${def.unit} → ${item.nextTier.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.unlocked) accent else Shike.colors.textTertiary,
                                maxLines = 1,
                            )
                        }
                    }

                    item.unlocked -> {
                        val dateLabel = item.achievedDate ?: item.unlockedAt?.let {
                            Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).format(achDateDotFormatter)
                        } ?: "已达成"
                        val memSuffix = if (item.memoryCount > 0) " · 挂载 ${item.memoryCount} 段记忆" else ""
                        Text(
                            text = "✓ 已落印 · $dateLabel$memSuffix",
                            style = MaterialTheme.typography.labelSmall,
                            color = accent,
                        )
                    }

                    def.triggerMode == AchievementTriggerMode.ATTESTABLE -> {
                        Text(
                            text = "✦ 点此写下见证或关联日记落印",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.accentAmber,
                        )
                    }

                    !isHiddenLocked && def.target > 1 -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            LinearProgressIndicator(
                                progress = { item.progressFraction },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = accent.copy(alpha = 0.75f),
                                trackColor = Shike.colors.hairline,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "${item.current} / ${def.target}${def.unit}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textTertiary,
                            )
                        }
                    }

                    else -> {
                        Text(
                            text = if (isHiddenLocked) "继续生活与记录以触发" else "尚未触发 · 点开查看详情",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AchievementDetailDialog(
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

                // Tier ladder visualization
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

                // Manual attestation note display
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

                // Attestation form for Life Atlas achievements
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

                // Memory Anchors (关联记忆)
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
private fun CustomAchievementDetailDialog(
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

@Composable
private fun CustomAchievementBadgeCard(
    achievement: AchievementEntity,
    memoryCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val accent = when (achievement.accentColor) {
        "SAGE" -> Shike.colors.accentSage
        "VAULT" -> Shike.colors.accentVault
        else -> Shike.colors.accentAmber
    }
    val dateStr = remember(achievement.achievedAt) {
        Instant.ofEpochMilli(achievement.achievedAt).atZone(ZoneId.systemDefault()).format(achDateDotFormatter)
    }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = accent.copy(alpha = 0.4f),
        contentPadding = PaddingValues(14.dp),
        onClick = onClick,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SteamBadgeMedallion(
                icon = Icons.Outlined.EmojiEvents,
                accent = accent,
                unlocked = true,
                isHiddenLocked = false,
                sizeDp = 50,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(achievement.title, style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                if (achievement.description.isNotBlank()) {
                    Spacer(Modifier.height(3.dp))
                    Text(achievement.description, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textSecondary)
                }
                Spacer(Modifier.height(6.dp))
                val memSuffix = if (memoryCount > 0) " · 挂载 $memoryCount 段记忆" else ""
                Text("专属印记 · $dateStr$memSuffix", style = MaterialTheme.typography.labelSmall, color = accent)
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Outlined.DeleteOutline, "删除", tint = Shike.colors.textTertiary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun achievementAccentColor(item: EvaluatedAchievement): Color {
    if (item.def.isTiered && item.unlocked) {
        return when {
            item.currentTier >= 4 -> Shike.colors.danger
            item.currentTier >= 3 -> Shike.colors.accentAmber
            item.currentTier >= 2 -> Color(0xFF9C7850)
            else -> Shike.colors.accentSage
        }
    }
    return when (item.def.rarity) {
        AchievementRarity.COMMON -> Shike.colors.accentSage
        AchievementRarity.RARE -> Shike.colors.accentAmber
        AchievementRarity.EPIC -> Shike.colors.danger
        AchievementRarity.HIDDEN -> Shike.colors.accentVault
    }
}

@Composable
private fun achievementSoftAccentColor(item: EvaluatedAchievement): Color = when (item.def.rarity) {
    AchievementRarity.COMMON -> Shike.colors.accentSageSoft
    AchievementRarity.RARE -> Shike.colors.accentAmberSoft
    AchievementRarity.EPIC -> Shike.colors.accentAmberSoft
    AchievementRarity.HIDDEN -> Shike.colors.accentVaultSoft
}

/**
 * Dual-ring tactile medallion badge inspired by Steam achievements + warm wax seals.
 * Shows small tier pips along the bottom arc for tiered achievements.
 */
@Composable
fun SteamBadgeMedallion(
    icon: ImageVector,
    accent: Color,
    unlocked: Boolean,
    isHiddenLocked: Boolean,
    tierLevel: Int = 1,
    maxTier: Int = 1,
    sizeDp: Int = 52,
) {
    val hairline = Shike.colors.hairline
    val surface = Shike.colors.surface
    val muted = Shike.colors.textTertiary

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.size(sizeDp.dp),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                if (unlocked) {
                    drawCircle(color = accent.copy(alpha = 0.14f), radius = radius)
                    drawCircle(
                        color = accent.copy(alpha = 0.68f),
                        radius = radius - 1.5.dp.toPx(),
                        style = Stroke(width = if (tierLevel >= 3) 2.2.dp.toPx() else 1.6.dp.toPx()),
                    )
                    drawCircle(color = accent.copy(alpha = 0.22f), radius = radius - 5.5.dp.toPx())
                    drawCircle(
                        color = accent.copy(alpha = 0.45f),
                        radius = radius - 5.5.dp.toPx(),
                        style = Stroke(width = 0.8.dp.toPx()),
                    )
                } else {
                    drawCircle(color = surface, radius = radius - 1.dp.toPx())
                    drawCircle(
                        color = hairline,
                        radius = radius - 2.dp.toPx(),
                        style = Stroke(
                            width = 1.2.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                        ),
                    )
                }
            }
            Icon(
                imageVector = if (isHiddenLocked) Icons.Outlined.QuestionMark else icon,
                contentDescription = null,
                tint = if (unlocked) accent else muted.copy(alpha = 0.6f),
                modifier = Modifier.size((sizeDp * 0.44f).dp),
            )
        }
        if (maxTier > 1) {
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                for (i in 1..maxTier) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(if (i <= tierLevel) accent else hairline),
                    )
                }
            }
        }
    }
}

fun achievementIconFor(key: String): ImageVector = when (key) {
    "PEN" -> Icons.Outlined.Create
    "BOOK" -> Icons.Outlined.Book
    "CALENDAR" -> Icons.Outlined.CalendarMonth
    "CAMERA" -> Icons.Outlined.PhotoCamera
    "TAG" -> Icons.Outlined.Tag
    "BOOKMARK" -> Icons.Outlined.BookmarkBorder
    "COMPASS" -> Icons.Outlined.Explore
    "PIN" -> Icons.Outlined.Place
    "GLOBE" -> Icons.Outlined.Public
    "MOON" -> Icons.Outlined.NightsStay
    "SUN" -> Icons.Outlined.WbSunny
    "FEATHER" -> Icons.Outlined.AutoAwesome
    "LOCK" -> Icons.Outlined.Lock
    "SPARK" -> Icons.Outlined.AutoAwesome
    "CAKE" -> Icons.Outlined.Cake
    "WALK" -> Icons.AutoMirrored.Outlined.DirectionsWalk
    "LEAF" -> Icons.Outlined.Eco
    "HOURGLASS" -> Icons.Outlined.HourglassBottom
    "FLOWER" -> Icons.Outlined.LocalFlorist
    "TRAIN" -> Icons.Outlined.Train
    "HOME" -> Icons.Outlined.Home
    "FLIGHT" -> Icons.Outlined.FlightTakeoff
    "RESTAURANT" -> Icons.Outlined.Restaurant
    "MOUNTAIN" -> Icons.Outlined.Landscape
    "TICKET" -> Icons.Outlined.ConfirmationNumber
    "HISTORY" -> Icons.Outlined.History
    "PALETTE" -> Icons.Outlined.Palette
    "KEY" -> Icons.Outlined.Key
    "SHIELD" -> Icons.Outlined.Shield
    "ANCHOR" -> Icons.Outlined.Anchor
    "SCHOOL" -> Icons.Outlined.School
    "TROPHY" -> Icons.Outlined.EmojiEvents
    "BUILD" -> Icons.Outlined.Build
    "FITNESS" -> Icons.Outlined.FitnessCenter
    "LIGHTBULB" -> Icons.Outlined.Lightbulb
    "EYE" -> Icons.Outlined.Visibility
    else -> Icons.Outlined.StarOutline
}
