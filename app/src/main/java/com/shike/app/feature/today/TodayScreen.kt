package com.shike.app.feature.today

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.calendar.SolarTermCalendar
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.database.journal.AchievementEntity
import com.shike.app.core.database.journal.EntryType
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.database.journal.MomentWithDetails
import com.shike.app.core.database.journal.MoodType
import com.shike.app.core.database.journal.TagEntity
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.ShikeTheme
import com.shike.app.core.designsystem.clipSourceDisplayName
import com.shike.app.core.export.BookmarkCardExporter
import com.shike.app.core.location.ResolvedLocation
import com.shike.app.core.repository.ResonancePrompt
import kotlinx.coroutines.launch
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val timeHmFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

@Composable
fun TodayScreen(
    moments: List<MomentWithDetails>,
    existingTags: List<TagEntity>,
    userProfile: UserProfileEntity?,
    clipboardClip: ParsedClip?,
    resonancePrompt: ResonancePrompt? = null,
    evaluatedAchievements: List<EvaluatedAchievement> = emptyList(),
    customAchievements: List<AchievementEntity> = emptyList(),
    resolveMediaFile: (String) -> File,
    onRequestCurrentLocation: suspend () -> Result<ResolvedLocation>,
    onCreateThought: suspend (
        content: String,
        images: List<Uri>,
        tags: List<String>,
        place: String?,
        lat: Double?,
        lng: Double?,
        city: String?,
        mood: String?,
    ) -> Unit,
    onAcceptClipboardClip: suspend (ParsedClip) -> Unit,
    onDismissClipboardClip: () -> Unit,
    onAcceptResonance: suspend (ResonancePrompt) -> Unit = {},
    onDismissResonance: () -> Unit = {},
    onUpdateMoment: suspend (MomentEntity, String) -> Unit,
    onDeleteMoment: (String) -> Unit,
    onAddReflection: suspend (momentId: String, content: String) -> Unit = { _, _ -> },
    onDeleteReflection: suspend (reflectionId: String) -> Unit = {},
    onLinkMomentToAchievement: suspend (achievementKey: String, momentId: String) -> Unit = { _, _ -> },
    onOpenSearch: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    var composerText by remember { mutableStateOf("") }
    var composerExpanded by remember { mutableStateOf(false) }
    var showTagRow by remember { mutableStateOf(false) }
    var showMoodRow by remember { mutableStateOf(false) }
    var selectedMood by remember { mutableStateOf<String?>(null) }
    var customTagInput by remember { mutableStateOf("") }

    // Calendar drawer state
    var showCalendarDrawer by remember { mutableStateOf(false) }
    var calendarMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDateFilter by remember { mutableStateOf<String?>(null) }

    // Real GPS location state (with optional manual rename)
    var resolvedLocation by remember { mutableStateOf<ResolvedLocation?>(null) }
    var placeInput by remember { mutableStateOf("") }
    var showPlaceEditor by remember { mutableStateOf(false) }
    var isLocating by remember { mutableStateOf(false) }

    val selectedImages = remember { mutableStateListOf<Uri>() }
    val selectedTags = remember { mutableStateListOf<String>() }
    var isSaving by remember { mutableStateOf(false) }

    var previewMedia by remember { mutableStateOf<MediaAttachmentEntity?>(null) }
    var editingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var reflectingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var linkingMoment by remember { mutableStateOf<MomentEntity?>(null) }

    fun fetchLocationNow() {
        if (isLocating) return
        isLocating = true
        composerExpanded = true
        scope.launch {
            val res = onRequestCurrentLocation()
            res.onSuccess { loc ->
                resolvedLocation = loc
                placeInput = loc.placeName
                showPlaceEditor = false
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "定位失败，可手动输入地点", Toast.LENGTH_SHORT).show()
                showPlaceEditor = true
            }
            isLocating = false
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grantedMap ->
        val granted = grantedMap[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grantedMap[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchLocationNow()
        } else {
            Toast.makeText(context, "未授予定位权限，已切换为手动输入地点", Toast.LENGTH_SHORT).show()
            showPlaceEditor = true
            composerExpanded = true
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6),
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImages.addAll(uris)
            composerExpanded = true
        }
    }

    val recordedDateSet = remember(moments) { moments.map { it.moment.dateKey }.toSet() }
    val displayedMoments = remember(moments, selectedDateFilter) {
        if (selectedDateFilter == null) moments else moments.filter { it.moment.dateKey == selectedDateFilter }
    }
    val groupedByDate = remember(displayedMoments) {
        displayedMoments.groupBy { it.moment.dateKey }
    }
    val today = remember { LocalDate.now() }
    val todayKey = remember(today) { today.toString() }
    val lunarLabel = remember(today) { SolarTermCalendar.lunarDateLabel(today) }
    val solarCaption = remember(today) { SolarTermCalendar.headerSolarTermCaption(today) }

    val (isBirthdayToday, livedDaysToday) = remember(userProfile?.birthDate, today) {
        val birth = userProfile?.birthDate?.takeIf { it.length >= 10 }?.let {
            runCatching { LocalDate.parse(it) }.getOrNull()
        }
        val bday = birth != null && birth.monthValue == today.monthValue && birth.dayOfMonth == today.dayOfMonth
        val days = birth?.let { ChronoUnit.DAYS.between(it, today).takeIf { d -> d >= 0 } }
        bday to days
    }
    val todayPlaces = remember(moments, todayKey) {
        moments.filter { it.moment.dateKey == todayKey }
            .mapNotNull { it.moment.placeName?.takeIf { p -> p.isNotBlank() } }
            .distinct()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas)
            .imePadding(),
    ) {
        TodayHeader(
            today = today,
            lunarLabel = lunarLabel,
            solarCaption = solarCaption,
            todayPlaces = todayPlaces,
            isBirthdayToday = isBirthdayToday,
            livedDays = livedDaysToday,
            nickname = userProfile?.nickname.orEmpty(),
            calendarOpen = showCalendarDrawer,
            selectedDateFilter = selectedDateFilter,
            onToggleCalendar = { showCalendarDrawer = !showCalendarDrawer },
            onClearDateFilter = { selectedDateFilter = null },
            onOpenSearch = onOpenSearch,
            onOpenVault = onOpenVault,
        )

        AnimatedVisibility(visible = showCalendarDrawer) {
            MonthCalendarDrawer(
                month = calendarMonth,
                recordedDates = recordedDateSet,
                selectedDateKey = selectedDateFilter,
                today = today,
                onPrevMonth = { calendarMonth = calendarMonth.minusMonths(1) },
                onNextMonth = { calendarMonth = calendarMonth.plusMonths(1) },
                onSelectDate = { dateKey ->
                    selectedDateFilter = if (selectedDateFilter == dateKey) null else dateKey
                    showCalendarDrawer = false
                },
            )
        }

        AnimatedVisibility(visible = resonancePrompt != null) {
            resonancePrompt?.let { prompt ->
                ResonanceSuggestionBanner(
                    prompt = prompt,
                    onAccept = {
                        scope.launch {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onAcceptResonance(prompt)
                            Toast.makeText(context, "已落印「${prompt.definition.title}」并关联此记录", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = onDismissResonance,
                )
            }
        }

        AnimatedVisibility(visible = clipboardClip != null) {
            clipboardClip?.let { clip ->
                ClipboardSuggestionBanner(
                    clip = clip,
                    onAccept = {
                        scope.launch {
                            onAcceptClipboardClip(clip)
                            Toast.makeText(context, "已收进此刻", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = onDismissClipboardClip,
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (displayedMoments.isEmpty()) {
                item(key = "empty") {
                    EmptyTodayPage(filteredDate = selectedDateFilter, onClearFilter = { selectedDateFilter = null })
                }
            } else {
                groupedByDate.forEach { (dateKey, dayItems) ->
                    if (dateKey != todayKey || selectedDateFilter != null) {
                        item(key = "header_$dateKey") {
                            PastDateDivider(dateKey = dateKey)
                        }
                    }
                    items(items = dayItems, key = { it.moment.id }) { detail ->
                        MomentEntryCard(
                            detail = detail,
                            resolveMediaFile = resolveMediaFile,
                            onImageClick = { previewMedia = it },
                            onOpenUrl = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAddReflection = { reflectingMoment = detail.moment },
                            onDeleteReflection = { refId -> scope.launch { onDeleteReflection(refId) } },
                            onLinkAchievement = { linkingMoment = detail.moment },
                            onSaveBookmark = {
                                scope.launch {
                                    BookmarkCardExporter.exportMomentBookmark(context, detail)
                                        .onSuccess { Toast.makeText(context, "已保存宣纸书签到相册", Toast.LENGTH_SHORT).show() }
                                        .onFailure { Toast.makeText(context, "保存失败：${it.message}", Toast.LENGTH_SHORT).show() }
                                }
                            },
                            onEdit = { editingMoment = detail.moment },
                            onDelete = { onDeleteMoment(detail.moment.id) },
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }

        QuietComposerBar(
            text = composerText,
            onTextChange = {
                composerText = it
                if (!composerExpanded && it.isNotEmpty()) composerExpanded = true
            },
            expanded = composerExpanded,
            selectedImages = selectedImages,
            onRemoveImage = { selectedImages.remove(it) },
            onPickImages = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            showMoodRow = showMoodRow,
            onToggleMoodRow = {
                showMoodRow = !showMoodRow
                if (showMoodRow) composerExpanded = true
            },
            selectedMood = selectedMood,
            onSelectMood = { code ->
                selectedMood = if (selectedMood == code) null else code
            },
            showTagRow = showTagRow,
            onToggleTagRow = {
                showTagRow = !showTagRow
                if (showTagRow) composerExpanded = true
            },
            existingTags = existingTags,
            selectedTags = selectedTags,
            onToggleTag = { name ->
                if (name in selectedTags) selectedTags.remove(name) else selectedTags.add(name)
            },
            customTagInput = customTagInput,
            onCustomTagInputChange = { customTagInput = it },
            onAddCustomTag = {
                val cleaned = customTagInput.trim().removePrefix("#")
                if (cleaned.isNotBlank() && cleaned !in selectedTags) {
                    selectedTags.add(cleaned)
                }
                customTagInput = ""
            },
            isLocating = isLocating,
            resolvedLocation = resolvedLocation,
            showPlaceEditor = showPlaceEditor,
            placeInput = placeInput,
            onPlaceInputChange = { placeInput = it },
            onTapLocate = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onTogglePlaceEditor = { showPlaceEditor = !showPlaceEditor },
            onClearLocation = {
                resolvedLocation = null
                placeInput = ""
                showPlaceEditor = false
            },
            isSaving = isSaving,
            onSubmit = {
                if ((composerText.isBlank() && selectedImages.isEmpty()) || isSaving) return@QuietComposerBar
                isSaving = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val textToSave = composerText
                val imgsToSave = selectedImages.toList()
                val tagsToSave = selectedTags.toList()
                val moodToSave = selectedMood
                val loc = resolvedLocation
                val placeToSave = placeInput.takeIf { it.isNotBlank() } ?: loc?.placeName
                scope.launch {
                    onCreateThought(
                        textToSave,
                        imgsToSave,
                        tagsToSave,
                        placeToSave,
                        loc?.latitude,
                        loc?.longitude,
                        loc?.city,
                        moodToSave,
                    )
                    composerText = ""
                    selectedImages.clear()
                    selectedTags.clear()
                    selectedMood = null
                    resolvedLocation = null
                    placeInput = ""
                    showTagRow = false
                    showMoodRow = false
                    showPlaceEditor = false
                    composerExpanded = false
                    isSaving = false
                }
            },
        )
    }

    previewMedia?.let { media ->
        PhotoViewerDialog(
            media = media,
            localFile = resolveMediaFile(media.localWebpPath),
            onOpenOriginal = { origUri ->
                runCatching {
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(Uri.parse(origUri), "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(intent)
                }.onFailure {
                    Toast.makeText(context, "相册原图已移除或无访问权限，当前为本地压缩记忆图", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { previewMedia = null },
        )
    }

    editingMoment?.let { target ->
        var editedText by remember(target.id) { mutableStateOf(target.content) }
        AlertDialog(
            onDismissRequest = { editingMoment = null },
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
                TextButton(onClick = {
                    scope.launch {
                        onUpdateMoment(target, editedText)
                        editingMoment = null
                    }
                }) { Text("保存", color = Shike.colors.accentSage) }
            },
            dismissButton = {
                TextButton(onClick = { editingMoment = null }) {
                    Text("取消", color = Shike.colors.textSecondary)
                }
            },
        )
    }

    // Append reflection ("追记 / 回响") dialog
    reflectingMoment?.let { target ->
        var refText by remember(target.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { reflectingMoment = null },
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
                    onClick = {
                        scope.launch {
                            onAddReflection(target.id, refText)
                            reflectingMoment = null
                            Toast.makeText(context, "已添上一句回响", Toast.LENGTH_SHORT).show()
                        }
                    },
                ) { Text("留作回响", color = Shike.colors.accentAmber) }
            },
            dismissButton = {
                TextButton(onClick = { reflectingMoment = null }) {
                    Text("取消", color = Shike.colors.textSecondary)
                }
            },
        )
    }

    // Link moment to an achievement dialog
    linkingMoment?.let { target ->
        val selectableSystem = remember(evaluatedAchievements) {
            evaluatedAchievements.filter { !it.def.isHidden || it.unlocked }
        }
        AlertDialog(
            onDismissRequest = { linkingMoment = null },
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
                                .clickable {
                                    scope.launch {
                                        onLinkMomentToAchievement("CUSTOM:${custom.id}", target.id)
                                        linkingMoment = null
                                        Toast.makeText(context, "已挂载到「${custom.title}」", Toast.LENGTH_SHORT).show()
                                    }
                                },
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
                                .clickable {
                                    scope.launch {
                                        onLinkMomentToAchievement("SYS:${item.def.code}", target.id)
                                        linkingMoment = null
                                        Toast.makeText(context, "已挂载到「${item.displayTitle}」", Toast.LENGTH_SHORT).show()
                                    }
                                },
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
                TextButton(onClick = { linkingMoment = null }) { Text("关闭", color = Shike.colors.textSecondary) }
            },
        )
    }
}

@Composable
private fun TodayHeader(
    today: LocalDate,
    lunarLabel: String?,
    solarCaption: String,
    todayPlaces: List<String>,
    isBirthdayToday: Boolean,
    livedDays: Long?,
    nickname: String,
    calendarOpen: Boolean,
    selectedDateFilter: String?,
    onToggleCalendar: () -> Unit,
    onClearDateFilter: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenVault: () -> Unit,
) {
    val isMilestoneDay = livedDays != null && livedDays in setOf(5000L, 8000L, 10000L, 12000L, 15000L, 20000L)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleCalendar)
                    .padding(vertical = 2.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatChineseDate(today),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Shike.colors.textPrimary,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = formatChineseWeekday(today.dayOfWeek),
                        style = MaterialTheme.typography.labelMedium,
                        color = Shike.colors.textSecondary,
                    )
                    Spacer(Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Outlined.CalendarMonth,
                        contentDescription = "展开月历",
                        tint = if (calendarOpen || selectedDateFilter != null) Shike.colors.accentSage else Shike.colors.textTertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.height(2.dp))
                val subtitle = when {
                    isBirthdayToday -> "🎂 生日快乐${nickname.takeIf { it.isNotBlank() }?.let { "，$it" } ?: ""} · 愿此刻温柔"
                    isMilestoneDay -> "✦ 来到人间的第 $livedDays 天 · 值得落笔纪念"
                    todayPlaces.isNotEmpty() -> "${lunarLabel?.let { "$it · " } ?: ""}${todayPlaces.joinToString(" · ")}"
                    else -> "${lunarLabel?.let { "$it · " } ?: ""}$solarCaption"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isBirthdayToday || isMilestoneDay) Shike.colors.accentAmber else Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onOpenSearch) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = "搜索",
                    tint = Shike.colors.textSecondary,
                )
            }
            IconButton(onClick = onOpenVault) {
                Icon(
                    imageVector = Icons.Outlined.Key,
                    contentDescription = "密匣",
                    tint = Shike.colors.accentVault,
                )
            }
        }
        if (selectedDateFilter != null) {
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                QuietTagPill(
                    text = "正翻阅 $selectedDateFilter · 返回全部 ×",
                    selected = true,
                    accentColor = Shike.colors.accentSage,
                    onClick = onClearDateFilter,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(thickness = 0.75.dp, color = Shike.colors.hairline)
    }
}

@Composable
private fun MonthCalendarDrawer(
    month: YearMonth,
    recordedDates: Set<String>,
    selectedDateKey: String?,
    today: LocalDate,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onSelectDate: (String) -> Unit,
) {
    val firstDay = month.atDay(1)
    val leadingBlanks = (firstDay.dayOfWeek.value - 1).coerceIn(0, 6) // Mon=0..Sun=6
    val totalDays = month.lengthOfMonth()
    val cells = buildList<LocalDate?> {
        repeat(leadingBlanks) { add(null) }
        for (d in 1..totalDays) add(month.atDay(d))
    }

    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        containerColor = Shike.colors.surfaceElevated,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrevMonth, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "上月", tint = Shike.colors.textSecondary)
            }
            Text(
                text = "${month.year}年 ${month.monthValue}月",
                style = MaterialTheme.typography.titleMedium,
                color = Shike.colors.textPrimary,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onNextMonth, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "下月", tint = Shike.colors.textSecondary)
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("一", "二", "三", "四", "五", "六", "日").forEach { w ->
                Text(
                    text = w,
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textTertiary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        val rows = cells.chunked(7)
        rows.forEach { week ->
            Row(modifier = Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = week.getOrNull(i)
                    if (date == null) {
                        Spacer(Modifier.weight(1f).height(34.dp))
                    } else {
                        val key = date.toString()
                        val hasEntry = key in recordedDates
                        val isSelected = selectedDateKey == key
                        val isToday = date == today
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    when {
                                        isSelected -> Shike.colors.accentSage
                                        isToday -> Shike.colors.accentAmberSoft
                                        else -> Color.Transparent
                                    },
                                )
                                .clickable { onSelectDate(key) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Text(
                                text = "${date.dayOfMonth}",
                                style = MaterialTheme.typography.labelMedium,
                                color = when {
                                    isSelected -> Shike.colors.canvas
                                    isToday -> Shike.colors.accentAmber
                                    hasEntry -> Shike.colors.textPrimary
                                    else -> Shike.colors.textTertiary
                                },
                            )
                            if (hasEntry) {
                                Box(
                                    modifier = Modifier
                                        .size(4.dp)
                                        .clip(CircleShape)
                                        .background(if (isSelected) Shike.colors.canvas else Shike.colors.accentSage),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResonanceSuggestionBanner(
    prompt: ResonancePrompt,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        containerColor = Shike.colors.accentAmberSoft,
        borderColor = Shike.colors.accentAmber.copy(alpha = 0.4f),
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = onAccept,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                tint = Shike.colors.accentAmber,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "✦ 语境感应 · 「${prompt.definition.title}」",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.accentAmber,
                )
                Text(
                    text = "这段记录似触及这枚人生印章，点此落印并关联此页",
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "忽略",
                    tint = Shike.colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun ClipboardSuggestionBanner(
    clip: ParsedClip,
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    PaperCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        containerColor = Shike.colors.accentSageSoft,
        borderColor = Shike.colors.accentSage.copy(alpha = 0.25f),
        cornerRadius = 12.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        onClick = onAccept,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Outlined.Link,
                contentDescription = null,
                tint = Shike.colors.accentSage,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "检测到${clipSourceDisplayName(clip.source)}链接，点此收进此刻",
                    style = MaterialTheme.typography.labelMedium,
                    color = Shike.colors.accentSage,
                )
                Text(
                    text = clip.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = Shike.colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "忽略",
                    tint = Shike.colors.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun PastDateDivider(dateKey: String) {
    val label = remember(dateKey) {
        runCatching {
            val d = LocalDate.parse(dateKey)
            val yesterday = LocalDate.now().minusDays(1)
            val term = SolarTermCalendar.exactSolarTermOn(d)?.let { " · ${it.name}" } ?: ""
            when (d) {
                yesterday -> "昨日 · ${formatChineseDate(d)}$term"
                else -> "${d.year}年${formatChineseDate(d)} · ${formatChineseWeekday(d.dayOfWeek)}$term"
            }
        }.getOrDefault(dateKey)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Shike.colors.textSecondary,
        )
        Spacer(Modifier.width(10.dp))
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.75.dp,
            color = Shike.colors.hairline,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MomentEntryCard(
    detail: MomentWithDetails,
    resolveMediaFile: (String) -> File,
    onImageClick: (MediaAttachmentEntity) -> Unit,
    onOpenUrl: (String) -> Unit,
    onAddReflection: () -> Unit,
    onDeleteReflection: (String) -> Unit,
    onLinkAchievement: () -> Unit,
    onSaveBookmark: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val moment = detail.moment
    val timeText = remember(moment.createdAt) {
        Instant.ofEpochMilli(moment.createdAt)
            .atZone(ZoneId.systemDefault())
            .format(timeHmFormatter)
    }
    val moodLabel = remember(moment.mood) { MoodType.labelOf(moment.mood) }
    var menuExpanded by remember { mutableStateOf(false) }

    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = Shike.colors.textTertiary,
            )
            if (moodLabel != null) {
                Spacer(Modifier.width(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(moodDotColor(moment.mood)),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = moodLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = Shike.colors.textSecondary,
                    )
                }
            }
            if (moment.entryType == EntryType.CLIP) {
                Spacer(Modifier.width(8.dp))
                QuietTagPill(
                    text = "${clipSourceDisplayName(moment.clipSource)} 剪藏",
                    accentColor = Shike.colors.accentAmber,
                    softColor = Shike.colors.accentAmberSoft,
                )
            }
            Spacer(Modifier.weight(1f))
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier.size(28.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.MoreHoriz,
                        contentDescription = "更多",
                        tint = Shike.colors.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Shike.colors.surfaceElevated,
                ) {
                    DropdownMenuItem(
                        text = { Text("写一句追记（回响）") },
                        leadingIcon = { Icon(Icons.Outlined.HistoryEdu, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onAddReflection()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("关联到人生成就") },
                        leadingIcon = { Icon(Icons.Outlined.EmojiEvents, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onLinkAchievement()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("存为宣纸书签") },
                        leadingIcon = { Icon(Icons.Outlined.Download, null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            menuExpanded = false
                            onSaveBookmark()
                        },
                    )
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

        if (moment.content.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = moment.content,
                style = MaterialTheme.typography.bodyLarge,
                color = Shike.colors.textPrimary,
            )
        }

        if (moment.entryType == EntryType.CLIP && (!moment.clipTitle.isNullOrBlank() || !moment.clipUrl.isNullOrBlank())) {
            Spacer(Modifier.height(10.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .let {
                        val url = moment.clipUrl
                        if (!url.isNullOrBlank()) it.clickable { onOpenUrl(url) } else it
                    },
                color = Shike.colors.surface,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, Shike.colors.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = Shike.colors.accentAmber,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = moment.clipTitle?.ifBlank { moment.clipUrl.orEmpty() } ?: moment.clipUrl.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        moment.clipUrl?.let { url ->
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = runCatching { Uri.parse(url).host ?: url }.getOrDefault(url) + " · 点击回原处",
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

        val sortedMedia = remember(detail.media) { detail.media.sortedBy { it.sortOrder } }
        if (sortedMedia.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            if (sortedMedia.size == 1) {
                val single = sortedMedia.first()
                AsyncImage(
                    model = resolveMediaFile(single.localWebpPath),
                    contentDescription = "照片",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onImageClick(single) },
                )
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(sortedMedia, key = { it.id }) { media ->
                        AsyncImage(
                            model = resolveMediaFile(media.localWebpPath),
                            contentDescription = "照片",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(112.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onImageClick(media) },
                        )
                    }
                }
            }
        }

        // Inline append reflections ("追记 / 回响")
        val sortedReflections = remember(detail.reflections) { detail.reflections.sortedBy { it.createdAt } }
        if (sortedReflections.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Shike.colors.surface)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                sortedReflections.forEach { ref ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(
                            modifier = Modifier
                                .padding(top = 4.dp)
                                .width(2.5.dp)
                                .height(26.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Shike.colors.accentAmber.copy(alpha = 0.7f)),
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "✦ ${ref.dateKey} 回望",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.accentAmber,
                            )
                            Text(
                                text = ref.content,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Normal,
                                color = Shike.colors.textSecondary,
                            )
                        }
                        IconButton(onClick = { onDeleteReflection(ref.id) }, modifier = Modifier.size(22.dp)) {
                            Icon(Icons.Outlined.Close, "删除追记", tint = Shike.colors.textTertiary, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }

        if (detail.tags.isNotEmpty() || !moment.placeName.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                detail.tags.forEach { tag ->
                    QuietTagPill(text = "#${tag.name}")
                }
                if (!moment.placeName.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 3.dp, horizontal = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.LocationOn,
                            contentDescription = null,
                            tint = if (moment.latitude != null) Shike.colors.accentSage else Shike.colors.textTertiary,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(Modifier.width(2.dp))
                        Text(
                            text = moment.placeName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun moodDotColor(mood: String?): Color = when (mood) {
    MoodType.CALM -> Shike.colors.accentSage
    MoodType.JOY -> Shike.colors.accentAmber
    MoodType.STEADY -> Color(0xFF5D7A8A)
    MoodType.INSIGHT -> Color(0xFFC48B3B)
    MoodType.RELIEVED -> Color(0xFF7CA08A)
    MoodType.WEARY -> Shike.colors.textTertiary
    MoodType.MELANCHOLY -> Shike.colors.accentVault
    else -> Shike.colors.accentSage
}

@Composable
private fun EmptyTodayPage(
    filteredDate: String?,
    onClearFilter: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 72.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = if (filteredDate != null) "$filteredDate 未曾落墨" else "今日尚是一页素纸",
            style = MaterialTheme.typography.titleLarge,
            color = Shike.colors.textSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = if (filteredDate != null) {
                "那一天悄然流过，没有留下字句。"
            } else {
                "写下一两句此刻的念头，定位当下足迹，\n或者从其他应用把触动你的内容分享到这里。"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = Shike.colors.textTertiary,
            textAlign = TextAlign.Center,
        )
        if (filteredDate != null) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = onClearFilter) {
                Text("回到全部时光流", color = Shike.colors.accentSage)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuietComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    expanded: Boolean,
    selectedImages: List<Uri>,
    onRemoveImage: (Uri) -> Unit,
    onPickImages: () -> Unit,
    showMoodRow: Boolean,
    onToggleMoodRow: () -> Unit,
    selectedMood: String?,
    onSelectMood: (String) -> Unit,
    showTagRow: Boolean,
    onToggleTagRow: () -> Unit,
    existingTags: List<TagEntity>,
    selectedTags: List<String>,
    onToggleTag: (String) -> Unit,
    customTagInput: String,
    onCustomTagInputChange: (String) -> Unit,
    onAddCustomTag: () -> Unit,
    isLocating: Boolean,
    resolvedLocation: ResolvedLocation?,
    showPlaceEditor: Boolean,
    placeInput: String,
    onPlaceInputChange: (String) -> Unit,
    onTapLocate: () -> Unit,
    onTogglePlaceEditor: () -> Unit,
    onClearLocation: () -> Unit,
    isSaving: Boolean,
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
            if (selectedImages.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    items(selectedImages) { uri ->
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

            // Optional mood micro-imprint row
            if (showMoodRow || selectedMood != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(bottom = 8.dp),
                ) {
                    MoodType.all.forEach { (code, label) ->
                        QuietTagPill(
                            text = label,
                            selected = selectedMood == code,
                            accentColor = Shike.colors.accentAmber,
                            softColor = Shike.colors.accentAmberSoft,
                            onClick = { onSelectMood(code) },
                        )
                    }
                }
            }

            // GPS location pill
            if (isLocating || resolvedLocation != null || placeInput.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (isLocating) {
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
                            text = "📍 ${placeInput.ifBlank { resolvedLocation?.placeName.orEmpty() }}",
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

            if (showPlaceEditor) {
                BasicTextField(
                    value = placeInput,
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
                                if (placeInput.isEmpty()) {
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

            if (selectedTags.isNotEmpty() || showTagRow) {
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
                            selected = name in selectedTags,
                            onClick = { onToggleTag(name) },
                        )
                    }
                    selectedTags.filter { it !in suggested }.forEach { extra ->
                        QuietTagPill(
                            text = "#$extra",
                            selected = true,
                            onClick = { onToggleTag(extra) },
                        )
                    }
                }
                if (showTagRow) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(bottom = 8.dp),
                    ) {
                        BasicTextField(
                            value = customTagInput,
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
                                    if (customTagInput.isEmpty()) {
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
                value = text,
                onValueChange = onTextChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = Shike.colors.textPrimary),
                cursorBrush = SolidColor(Shike.colors.accentSage),
                maxLines = if (expanded) 6 else 2,
                decorationBox = { inner ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Shike.colors.canvas)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    ) {
                        if (text.isEmpty()) {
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
                        tint = if (showMoodRow || selectedMood != null) Shike.colors.accentAmber else Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onToggleTagRow, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.Tag,
                        contentDescription = "标签",
                        tint = if (showTagRow || selectedTags.isNotEmpty()) Shike.colors.accentSage else Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onTapLocate, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Outlined.MyLocation,
                        contentDescription = "获取本机定位",
                        tint = if (resolvedLocation != null || isLocating) Shike.colors.accentSage else Shike.colors.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                val canSend = (text.isNotBlank() || selectedImages.isNotEmpty()) && !isSaving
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
                            text = if (isSaving) "保存中" else "记下",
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

@Composable
private fun PhotoViewerDialog(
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

fun formatChineseDate(date: LocalDate): String = "${date.monthValue}月${date.dayOfMonth}日"

fun formatChineseWeekday(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
    DayOfWeek.MONDAY -> "星期一"
    DayOfWeek.TUESDAY -> "星期二"
    DayOfWeek.WEDNESDAY -> "星期三"
    DayOfWeek.THURSDAY -> "星期四"
    DayOfWeek.FRIDAY -> "星期五"
    DayOfWeek.SATURDAY -> "星期六"
    DayOfWeek.SUNDAY -> "星期日"
}

@Preview(showBackground = true)
@Composable
private fun TodayScreenPreviewLight() {
    ShikeTheme {
        TodayScreen(
            moments = emptyList(),
            existingTags = emptyList(),
            userProfile = null,
            clipboardClip = null,
            resolveMediaFile = { File(it) },
            onRequestCurrentLocation = { Result.failure(Exception("Preview")) },
            onCreateThought = { _, _, _, _, _, _, _, _ -> },
            onAcceptClipboardClip = {},
            onDismissClipboardClip = {},
            onUpdateMoment = { _, _ -> },
            onDeleteMoment = {},
            onOpenSearch = {},
            onOpenVault = {},
        )
    }
}
