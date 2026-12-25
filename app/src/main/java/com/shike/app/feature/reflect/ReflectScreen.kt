package com.shike.app.feature.reflect

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLink
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.shike.app.core.achievements.AchievementCatalog
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.AchievementMemoryEntity
import com.shike.app.core.database.journal.ClipStatus
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.PlaceVisitEntity
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.ThemePreference
import com.shike.app.core.database.journal.TrackSessionEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.clipSourceDisplayName
import com.shike.app.core.location.ActiveWalkState
import com.shike.app.core.location.DeviceLocationProvider
import com.shike.app.core.location.ResolvedLocation
import com.shike.app.core.location.TrackPoint
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ReflectSubTab(val label: String) {
    REVIEW("回望"),
    ACHIEVEMENTS("成就"),
    FOOTPRINTS("足迹"),
    CLIPS("剪藏"),
}

private val dateTimeShortFormatter = DateTimeFormatter.ofPattern("MM月dd日 HH:mm", Locale.CHINA)

@Composable
fun ReflectScreen(
    allMoments: List<MomentWithDetails>,
    tags: List<TagEntity>,
    evaluatedAchievements: List<EvaluatedAchievement>,
    customAchievements: List<AchievementEntity>,
    achievementMemories: List<AchievementMemoryEntity>,
    lifeStages: List<LifeStageEntity>,
    placeVisits: List<PlaceVisitEntity>,
    trackSessions: List<TrackSessionEntity>,
    activeWalkState: ActiveWalkState,
    userProfile: UserProfileEntity?,
    totalMediaBytes: Long,
    resolveMediaFile: (String) -> File,
    initialSubTab: ReflectSubTab = ReflectSubTab.REVIEW,
    onCreateCustomAchievement: suspend (title: String, description: String, accentColor: String) -> Unit,
    onDeleteCustomAchievement: suspend (String) -> Unit,
    onAttestAchievement: suspend (code: String, note: String, achievedDate: String?, linkedMomentId: String?) -> Unit,
    onRevokeAttestation: suspend (code: String) -> Unit,
    onLinkAchievementMemory: suspend (achievementKey: String, momentId: String) -> Unit,
    onUnlinkAchievementMemory: suspend (achievementKey: String, momentId: String) -> Unit,
    onCreateManualClip: suspend (rawUrlOrText: String, note: String) -> Unit,
    onUpdateMoment: suspend (moment: MomentEntity, newContent: String, newClipTitle: String?) -> Unit,
    onUpdateClipStatus: suspend (momentId: String, status: String) -> Unit,
    onDeleteMoment: (momentId: String) -> Unit,
    onViewedLifeGrid: () -> Unit,
    onSelectTheme: suspend (String) -> Unit,
    onCheckInCurrentLocation: suspend () -> Result<ResolvedLocation>,
    onStartWalkTrack: () -> Unit,
    onStopWalkTrack: () -> Unit,
    onDeletePlaceVisit: suspend (String) -> Unit,
    onDeleteTrackSession: suspend (String) -> Unit,
    onExportJournalBackup: () -> Unit,
    onImportJournalBackup: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var currentTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas),
    ) {
        // Calm header with Profile + Vault access
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "拾光",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Shike.colors.textPrimary,
                )
                Text(
                    text = userProfile?.nickname?.takeIf { it.isNotBlank() }?.let { "$it 的自我镜像" } ?: "回望过往，照见自己",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.textSecondary,
                )
            }
            IconButton(onClick = onOpenProfile) {
                Icon(
                    imageVector = Icons.Outlined.PersonOutline,
                    contentDescription = "关于我",
                    tint = Shike.colors.textSecondary,
                )
            }
            IconButton(onClick = onOpenVault) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = "进入密匣",
                    tint = Shike.colors.accentVault,
                )
            }
        }

        // Focused 4-segment bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Shike.colors.surface)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ReflectSubTab.entries.forEach { tab ->
                val selected = currentTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { currentTab = tab },
                    color = if (selected) Shike.colors.surfaceElevated else Color.Transparent,
                    border = if (selected) BorderStroke(0.5.dp, Shike.colors.hairline) else null,
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) Shike.colors.textPrimary else Shike.colors.textSecondary,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(thickness = 0.75.dp, color = Shike.colors.hairline)

        when (currentTab) {
            ReflectSubTab.REVIEW -> ReviewSubTab(
                allMoments = allMoments,
                tags = tags,
                userProfile = userProfile,
                lifeStages = lifeStages,
                evaluatedAchievements = evaluatedAchievements,
                customAchievements = customAchievements,
                totalMediaBytes = totalMediaBytes,
                resolveMediaFile = resolveMediaFile,
                onUpdateMoment = onUpdateMoment,
                onUpdateClipStatus = onUpdateClipStatus,
                onDeleteMoment = onDeleteMoment,
                onViewedLifeGrid = onViewedLifeGrid,
                onSelectTheme = onSelectTheme,
                onExportJournalBackup = onExportJournalBackup,
                onImportJournalBackup = onImportJournalBackup,
                onOpenProfile = onOpenProfile,
            )

            ReflectSubTab.ACHIEVEMENTS -> AchievementsSubTab(
                evaluated = evaluatedAchievements,
                customAchievements = customAchievements,
                achievementMemories = achievementMemories,
                allMoments = allMoments,
                onCreateCustom = onCreateCustomAchievement,
                onDeleteCustom = onDeleteCustomAchievement,
                onAttestAchievement = onAttestAchievement,
                onRevokeAttestation = onRevokeAttestation,
                onLinkMemory = onLinkAchievementMemory,
                onUnlinkMemory = onUnlinkAchievementMemory,
            )

            ReflectSubTab.FOOTPRINTS -> FootprintsSubTab(
                userProfile = userProfile,
                placeVisits = placeVisits,
                trackSessions = trackSessions,
                activeWalkState = activeWalkState,
                onCheckInCurrentLocation = onCheckInCurrentLocation,
                onStartWalkTrack = onStartWalkTrack,
                onStopWalkTrack = onStopWalkTrack,
                onDeletePlaceVisit = onDeletePlaceVisit,
                onDeleteTrackSession = onDeleteTrackSession,
                onOpenProfile = onOpenProfile,
            )

            ReflectSubTab.CLIPS -> ClipsSubTab(
                allMoments = allMoments,
                resolveMediaFile = resolveMediaFile,
                onCreateManualClip = onCreateManualClip,
                onUpdateMoment = onUpdateMoment,
                onUpdateClipStatus = onUpdateClipStatus,
                onDeleteMoment = onDeleteMoment,
            )
        }
    }
}

// ============================================================================
// SubTab 1: 回望（往年今日/往日回响 + 月度手札 + 岁月格子 + 编年史 + 搜索 + 主题与备份）
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewSubTab(
    allMoments: List<MomentWithDetails>,
    tags: List<TagEntity>,
    userProfile: UserProfileEntity?,
    lifeStages: List<LifeStageEntity>,
    evaluatedAchievements: List<EvaluatedAchievement>,
    customAchievements: List<AchievementEntity>,
    totalMediaBytes: Long,
    resolveMediaFile: (String) -> File,
    onUpdateMoment: suspend (MomentEntity, String, String?) -> Unit,
    onUpdateClipStatus: suspend (String, String) -> Unit,
    onDeleteMoment: (String) -> Unit,
    onViewedLifeGrid: () -> Unit,
    onSelectTheme: suspend (String) -> Unit,
    onExportJournalBackup: () -> Unit,
    onImportJournalBackup: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var selectedTagName by remember { mutableStateOf<String?>(null) }
    var echoSeed by remember { mutableIntStateOf(0) }
    var editingMoment by remember { mutableStateOf<MomentEntity?>(null) }

    // Smart "往日回响": prioritize On-This-Day (past years), then older days (not today), then fallback
    val today = remember { LocalDate.now() }
    val todayKey = remember(today) { today.toString() }
    val todayMd = remember(today) { "%02d-%02d".format(today.monthValue, today.dayOfMonth) }

    val (echoLabel, echoCandidates) = remember(allMoments, todayKey, todayMd) {
        val withText = allMoments.filter { it.moment.content.isNotBlank() }
        val onThisDayPast = withText.filter { it.moment.dateKey != todayKey && it.moment.dateKey.endsWith(todayMd) }
        if (onThisDayPast.isNotEmpty()) {
            "✦ 往年今日" to onThisDayPast
        } else {
            val pastDays = withText.filter { it.moment.dateKey != todayKey }
            if (pastDays.isNotEmpty()) {
                // Reverse so older forgotten notes surface first
                "✦ 往日回响" to pastDays.reversed()
            } else {
                "✦ 往日回响" to withText
            }
        }
    }
    val currentEcho = remember(echoCandidates, echoSeed) {
        if (echoCandidates.isEmpty()) null else echoCandidates[echoSeed % echoCandidates.size]
    }

    val filteredMoments = remember(allMoments, searchQuery, selectedTagName) {
        if (searchQuery.isBlank() && selectedTagName == null) {
            emptyList()
        } else {
            allMoments.filter { detail ->
                val matchesQuery = searchQuery.isBlank() ||
                    detail.moment.content.contains(searchQuery, ignoreCase = true) ||
                    detail.moment.clipTitle.orEmpty().contains(searchQuery, ignoreCase = true) ||
                    detail.moment.placeName.orEmpty().contains(searchQuery, ignoreCase = true) ||
                    detail.tags.any { it.name.contains(searchQuery, ignoreCase = true) } ||
                    detail.reflections.any { it.content.contains(searchQuery, ignoreCase = true) }
                val matchesTag = selectedTagName == null || detail.tags.any { it.name == selectedTagName }
                matchesQuery && matchesTag
            }
        }
    }

    val currentTheme = userProfile?.themeMode ?: ThemePreference.SYSTEM

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Spotlight: Smart Reflection Card
        item(key = "echo") {
            PaperCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = Shike.colors.accentAmberSoft,
                borderColor = Shike.colors.accentAmber.copy(alpha = 0.25f),
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(echoLabel, style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentAmber)
                    Spacer(Modifier.weight(1f))
                    if (echoCandidates.size > 1) {
                        IconButton(onClick = { echoSeed++ }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "换一条", tint = Shike.colors.accentAmber, modifier = Modifier.size(16.dp))
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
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

        // Search input
        item(key = "search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                leadingIcon = { Icon(Icons.Outlined.Search, null, tint = Shike.colors.textTertiary) },
                trailingIcon = {
                    if (searchQuery.isNotBlank() || selectedTagName != null) {
                        IconButton(onClick = {
                            searchQuery = ""
                            selectedTagName = null
                        }) { Icon(Icons.Outlined.Close, "清除", tint = Shike.colors.textTertiary) }
                    }
                },
                placeholder = { Text("搜想法、追记、地点、剪藏或标签…", style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textTertiary) },
            )
        }

        if (tags.isNotEmpty()) {
            item(key = "tags") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    tags.take(15).forEach { tag ->
                        QuietTagPill(
                            text = "#${tag.name}",
                            selected = selectedTagName == tag.name,
                            onClick = {
                                selectedTagName = if (selectedTagName == tag.name) null else tag.name
                            },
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
                    resolveMediaFile = resolveMediaFile,
                    onOpenUrl = { url -> openExternalUrl(context, url) },
                    onCopyUrl = { url -> copyUrlToClipboard(context, url) },
                    onToggleClipStatus = {
                        val next = if (detail.moment.clipStatus == ClipStatus.DIGESTED) ClipStatus.UNREAD else ClipStatus.DIGESTED
                        scope.launch { onUpdateClipStatus(detail.moment.id, next) }
                    },
                    onEdit = { editingMoment = detail.moment },
                    onDelete = { onDeleteMoment(detail.moment.id) },
                )
            }
        } else {
            // Monthly Quiet Digest
            if (allMoments.isNotEmpty()) {
                item(key = "monthly_digest") {
                    MonthlyQuietDigestCard(allMoments = allMoments)
                }
            }

            // Life in Years Grid (岁月格子)
            item(key = "life_grid") {
                LifeInYearsGridCard(
                    userProfile = userProfile,
                    onViewedLifeGrid = onViewedLifeGrid,
                    onOpenProfile = onOpenProfile,
                )
            }

            // Life Chronicle Timeline (人生编年史)
            item(key = "life_chronicle") {
                LifeChronicleCard(
                    lifeStages = lifeStages,
                    evaluatedAchievements = evaluatedAchievements,
                    customAchievements = customAchievements,
                    onOpenProfile = onOpenProfile,
                )
            }

            // Profile shortcut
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

            // Paper theme selector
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
                                onClick = { scope.launch { onSelectTheme(code) } },
                            )
                        }
                    }
                }
            }

            // Local backup card
            item(key = "backup_card") {
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Shike.colors.surface,
                ) {
                    Text("本地档案与备份", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    val mb = String.format(Locale.US, "%.2f MB", totalMediaBytes / (1024.0 * 1024.0))
                    Text(
                        text = "共 ${allMoments.size} 条记录 · 本地 WebP 照片占用 $mb · 100% 本地存储",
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
                    onUpdateMoment(target, newContent, newTitle)
                    editingMoment = null
                }
            },
            onDismiss = { editingMoment = null },
        )
    }
}

// ============================================================================
// SubTab 3: 足迹（离线中国版图点亮图 + 本机定位打卡 + 漫步轨迹录制 + 暖纸感轨迹画布）
// ============================================================================

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FootprintsSubTab(
    userProfile: UserProfileEntity?,
    placeVisits: List<PlaceVisitEntity>,
    trackSessions: List<TrackSessionEntity>,
    activeWalkState: ActiveWalkState,
    onCheckInCurrentLocation: suspend () -> Result<ResolvedLocation>,
    onStartWalkTrack: () -> Unit,
    onStopWalkTrack: () -> Unit,
    onDeletePlaceVisit: suspend (String) -> Unit,
    onDeleteTrackSession: suspend (String) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val pointListType = remember { object : TypeToken<List<TrackPoint>>() {}.type }

    var isCheckingIn by remember { mutableStateOf(false) }
    var pendingAction by remember { mutableStateOf<String?>(null) }
    var selectedTrackId by remember(trackSessions) { mutableStateOf(trackSessions.firstOrNull()?.id) }
    var selectedCity by remember { mutableStateOf<String?>(null) }

    val allLitCities = remember(userProfile, placeVisits, trackSessions) {
        AchievementCatalog.collectAllLitCities(userProfile, placeVisits, trackSessions)
    }

    val filteredVisits = remember(placeVisits, selectedCity) {
        if (selectedCity == null) placeVisits
        else placeVisits.filter {
            DeviceLocationProvider.normalizeCityName(it.city) == selectedCity ||
                it.placeName.contains(selectedCity.orEmpty())
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val hasLoc = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (!hasLoc) {
            Toast.makeText(context, "需要定位权限才能记录真实足迹", Toast.LENGTH_SHORT).show()
            pendingAction = null
            return@rememberLauncherForActivityResult
        }
        when (pendingAction) {
            "CHECK_IN" -> {
                isCheckingIn = true
                scope.launch {
                    val res = onCheckInCurrentLocation()
                    res.onSuccess { loc ->
                        Toast.makeText(context, "已记下足迹：${loc.placeName}", Toast.LENGTH_SHORT).show()
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "定位失败", Toast.LENGTH_SHORT).show()
                    }
                    isCheckingIn = false
                }
            }
            "WALK" -> onStartWalkTrack()
        }
        pendingAction = null
    }

    fun requestLocationPermsAndRun(action: String) {
        pendingAction = action
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (action == "WALK" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permLauncher.launch(perms.toTypedArray())
    }

    val selectedTrack = remember(trackSessions, selectedTrackId) {
        trackSessions.firstOrNull { it.id == selectedTrackId } ?: trackSessions.firstOrNull()
    }
    val canvasPoints: List<TrackPoint> = remember(activeWalkState, selectedTrack) {
        when {
            activeWalkState.isRecording && activeWalkState.points.isNotEmpty() -> activeWalkState.points
            selectedTrack != null -> runCatching {
                gson.fromJson<List<TrackPoint>>(selectedTrack.pointsJson, pointListType) ?: emptyList()
            }.getOrDefault(emptyList())
            else -> emptyList()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Walk tracker + Check-in action card
        item(key = "walk_ctrl") {
            PaperCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = if (activeWalkState.isRecording) Shike.colors.accentSageSoft else Shike.colors.surfaceElevated,
                borderColor = if (activeWalkState.isRecording) Shike.colors.accentSage.copy(alpha = 0.45f) else Shike.colors.hairline,
            ) {
                if (activeWalkState.isRecording) {
                    val distText = formatDistance(activeWalkState.distanceMeters)
                    Text("● 正在记录漫步轨迹", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentSage)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "已行 $distText · 采集 ${activeWalkState.points.size} 个坐标点",
                        style = MaterialTheme.typography.titleMedium,
                        color = Shike.colors.textPrimary,
                    )
                    if (activeWalkState.currentPlace.isNotBlank()) {
                        Text(activeWalkState.currentPlace, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textSecondary)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = onStopWalkTrack,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Shike.colors.danger,
                            contentColor = Shike.colors.canvas,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Icon(Icons.Outlined.Stop, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("结束并保存轨迹")
                    }
                } else {
                    Text("行动轨迹与足迹", style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "散步或出行时开启「漫步轨迹」，或随时一键定位记下此刻身处之处。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { requestLocationPermsAndRun("WALK") },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Shike.colors.accentSage,
                                contentColor = Shike.colors.canvas,
                            ),
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("开启漫步轨迹")
                        }
                        OutlinedButton(
                            onClick = { if (!isCheckingIn) requestLocationPermsAndRun("CHECK_IN") },
                            shape = RoundedCornerShape(20.dp),
                        ) {
                            if (isCheckingIn) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 1.6.dp)
                            } else {
                                Icon(Icons.Outlined.MyLocation, null, modifier = Modifier.size(16.dp), tint = Shike.colors.accentSage)
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isCheckingIn) "定位中…" else "此刻打卡", color = Shike.colors.accentSage)
                        }
                    }
                }
            }
        }

        // Offline China paper silhouette lit-city map
        item(key = "china_map") {
            OfflineChinaFootprintMap(
                litCities = allLitCities,
                selectedCity = selectedCity,
                onSelectCity = { selectedCity = it },
            )
        }

        // Lit cities pills
        item(key = "cities") {
            PaperCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "已点亮城市（${allLitCities.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        color = Shike.colors.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onOpenProfile, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("补录过往", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentSage)
                    }
                }
                if (allLitCities.isEmpty()) {
                    Text(
                        "定位打卡或在「关于我」中补录你过去走过的城市，点亮山河版图。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Shike.colors.textSecondary,
                    )
                } else {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        allLitCities.forEach { city ->
                            QuietTagPill(
                                text = city,
                                selected = selectedCity == city,
                                accentColor = Shike.colors.accentAmber,
                                softColor = Shike.colors.accentAmberSoft,
                                onClick = { selectedCity = if (selectedCity == city) null else city },
                            )
                        }
                    }
                }
            }
        }

        // Paper-styled vector trajectory canvas (walk routes)
        if (canvasPoints.isNotEmpty() || filteredVisits.isNotEmpty()) {
            item(key = "paper_map") {
                PaperTrajectoryCanvas(
                    trackPoints = canvasPoints,
                    visits = filteredVisits,
                    caption = when {
                        activeWalkState.isRecording -> "实时漫步路线预览"
                        selectedTrack != null -> "${selectedTrack.title} · ${formatDistance(selectedTrack.distanceMeters)}"
                        else -> "已记录 ${filteredVisits.size} 处停留足迹"
                    },
                )
            }
        }

        // Recorded walk tracks
        if (trackSessions.isNotEmpty()) {
            item(key = "tracks_hdr") {
                Text("漫步轨迹（${trackSessions.size}）", style = MaterialTheme.typography.labelMedium, color = Shike.colors.textSecondary)
            }
            items(trackSessions, key = { "trk_${it.id}" }) { track ->
                val timeStr = remember(track.startedAt) {
                    Instant.ofEpochMilli(track.startedAt).atZone(ZoneId.systemDefault()).format(dateTimeShortFormatter)
                }
                val isSelected = selectedTrack?.id == track.id
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (isSelected) Shike.colors.accentSage.copy(alpha = 0.6f) else Shike.colors.hairline,
                    onClick = { selectedTrackId = track.id },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, style = MaterialTheme.typography.titleMedium, color = Shike.colors.textPrimary)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = "$timeStr · ${formatDistance(track.distanceMeters)} · ${track.pointCount} 个坐标点",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { scope.launch { onDeleteTrackSession(track.id) } }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "删除", tint = Shike.colors.textTertiary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // Recent place visits
        if (filteredVisits.isNotEmpty()) {
            item(key = "visits_hdr") {
                Text(
                    text = if (selectedCity != null) "$selectedCity · 停留足迹（${filteredVisits.size}）" else "停留足迹（${filteredVisits.size}）",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.textSecondary,
                )
            }
            items(filteredVisits.take(20), key = { "visit_${it.id}" }) { visit ->
                val timeStr = remember(visit.visitedAt) {
                    Instant.ofEpochMilli(visit.visitedAt).atZone(ZoneId.systemDefault()).format(dateTimeShortFormatter)
                }
                PaperCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Place, null, tint = Shike.colors.accentSage, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(visit.placeName, style = MaterialTheme.typography.bodyMedium, color = Shike.colors.textPrimary)
                            Text(timeStr, style = MaterialTheme.typography.labelSmall, color = Shike.colors.textTertiary)
                        }
                        IconButton(onClick = { scope.launch { onDeletePlaceVisit(visit.id) } }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.DeleteOutline, "删除", tint = Shike.colors.textTertiary, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
private fun PaperTrajectoryCanvas(
    trackPoints: List<TrackPoint>,
    visits: List<PlaceVisitEntity>,
    caption: String,
) {
    val gridColor = Shike.colors.hairline
    val routeColor = Shike.colors.accentSage
    val pinColor = Shike.colors.accentAmber

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Shike.colors.surfaceElevated,
        contentPadding = PaddingValues(14.dp),
    ) {
        Text(caption, style = MaterialTheme.typography.labelMedium, color = Shike.colors.textSecondary)
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Shike.colors.surface),
        ) {
            val cols = 6
            val rows = 4
            for (i in 1 until cols) {
                val x = size.width * i / cols
                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
            }
            for (j in 1 until rows) {
                val y = size.height * j / rows
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }

            val allCoords = if (trackPoints.isNotEmpty()) {
                trackPoints.map { it.lat to it.lng }
            } else {
                visits.map { it.latitude to it.longitude }
            }
            if (allCoords.isEmpty()) return@Canvas

            val minLat = allCoords.minOf { it.first }
            val maxLat = allCoords.maxOf { it.first }
            val minLng = allCoords.minOf { it.second }
            val maxLng = allCoords.maxOf { it.second }
            val latSpan = (maxLat - minLat).coerceAtLeast(0.0005)
            val lngSpan = (maxLng - minLng).coerceAtLeast(0.0005)
            val pad = 24.dp.toPx()
            val drawW = (size.width - pad * 2).coerceAtLeast(1f)
            val drawH = (size.height - pad * 2).coerceAtLeast(1f)

            fun toOffset(lat: Double, lng: Double): Offset {
                val nx = ((lng - minLng) / lngSpan).toFloat().coerceIn(0f, 1f)
                val ny = (1.0 - (lat - minLat) / latSpan).toFloat().coerceIn(0f, 1f)
                return Offset(pad + nx * drawW, pad + ny * drawH)
            }

            if (trackPoints.size >= 2) {
                val path = Path()
                trackPoints.forEachIndexed { idx, pt ->
                    val o = toOffset(pt.lat, pt.lng)
                    if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                }
                drawPath(
                    path = path,
                    color = routeColor,
                    style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                val startO = toOffset(trackPoints.first().lat, trackPoints.first().lng)
                val endO = toOffset(trackPoints.last().lat, trackPoints.last().lng)
                drawCircle(color = routeColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = startO)
                drawCircle(color = routeColor, radius = 4.5.dp.toPx(), center = startO)
                drawCircle(color = pinColor.copy(alpha = 0.25f), radius = 11.dp.toPx(), center = endO)
                drawCircle(color = pinColor, radius = 5.dp.toPx(), center = endO)
            } else {
                allCoords.forEach { (lat, lng) ->
                    val o = toOffset(lat, lng)
                    drawCircle(color = pinColor.copy(alpha = 0.22f), radius = 10.dp.toPx(), center = o)
                    drawCircle(color = pinColor, radius = 4.5.dp.toPx(), center = o)
                }
            }
        }
    }
}

private fun formatDistance(meters: Double): String = if (meters >= 1000) {
    String.format(Locale.US, "%.2f 公里", meters / 1000.0)
} else {
    "${meters.toInt()} 米"
}

// ============================================================================
// SubTab 4: 剪藏（完整管理：删除/撤销 + 编辑批注标题 + 复制链接 + 待消化/已沉淀 + 手动贴入 + 图片）
// ============================================================================

@Composable
private fun ClipsSubTab(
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
    var selectedStatus by remember { mutableStateOf<String?>(null) } // null = 全部, UNREAD, DIGESTED
    var editingClip by remember { mutableStateOf<MomentEntity?>(null) }
    var showAddClipDialog by remember { mutableStateOf(false) }

    val sources = remember(clips) {
        listOf(null to "全部(${clips.size})") + clips.mapNotNull { it.moment.clipSource }.distinct().map { it to clipSourceDisplayName(it) }
    }
    val filtered = remember(clips, selectedSource, selectedStatus) {
        clips.filter { detail ->
            val okSource = selectedSource == null || detail.moment.clipSource == selectedSource
            val okStatus = selectedStatus == null || detail.moment.clipStatus == selectedStatus
            okSource && okStatus
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Status filter + manual add link button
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

        // Platform filter pills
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
private fun RichSummaryCard(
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

        // Show clipped screenshots / images if present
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
private fun EditClipOrMomentDialog(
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

private fun openExternalUrl(context: Context, url: String) {
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        .onFailure { Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show() }
}

private fun copyUrlToClipboard(context: Context, url: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("Shike Clip URL", url))
    Toast.makeText(context, "链接已复制", Toast.LENGTH_SHORT).show()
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
