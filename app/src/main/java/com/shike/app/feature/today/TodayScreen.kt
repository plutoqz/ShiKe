package com.shike.app.feature.today

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.database.journal.MediaAttachmentEntity
import com.shike.app.core.database.journal.MomentEntity
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.export.BookmarkCardExporter
import com.shike.app.feature.today.components.ClipboardSuggestionBanner
import com.shike.app.feature.today.components.EditMomentDialog
import com.shike.app.feature.today.components.EmptyTodayPage
import com.shike.app.feature.today.components.LinkAchievementDialog
import com.shike.app.feature.today.components.MomentEntryCard
import com.shike.app.feature.today.components.MonthCalendarDrawer
import com.shike.app.feature.today.components.PastDateDivider
import com.shike.app.feature.today.components.PhotoViewerDialog
import com.shike.app.feature.today.components.QuietComposerBar
import com.shike.app.feature.today.components.ReflectionDialog
import com.shike.app.feature.today.components.ResonanceSuggestionBanner
import com.shike.app.feature.today.components.TodayHeader
import kotlinx.coroutines.launch

@Composable
fun TodayScreen(
    viewModel: TodayViewModel,
    evaluatedAchievements: List<EvaluatedAchievement>,
    clipboardClip: ParsedClip?,
    onDismissClipboardClip: () -> Unit,
    onDeleteMoment: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current

    val feed by viewModel.feedState.collectAsState()
    val composer by viewModel.composer.collectAsState()
    val calendarOpen by viewModel.showCalendarDrawer.collectAsState()
    val calendarMonth by viewModel.calendarMonth.collectAsState()
    val resonancePrompt by viewModel.activeResonance.collectAsState()

    var previewMedia by remember { mutableStateOf<MediaAttachmentEntity?>(null) }
    var editingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var reflectingMoment by remember { mutableStateOf<MomentEntity?>(null) }
    var linkingMoment by remember { mutableStateOf<MomentEntity?>(null) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grantedMap ->
        val granted = grantedMap[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grantedMap[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            viewModel.fetchCurrentLocation { msg ->
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "未授予定位权限，已切换为手动输入地点", Toast.LENGTH_SHORT).show()
            viewModel.openManualPlaceEditor()
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 6),
    ) { uris ->
        viewModel.addImages(uris)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas)
            .imePadding(),
    ) {
        TodayHeader(
            today = feed.today,
            lunarLabel = feed.lunarLabel,
            solarCaption = feed.solarCaption,
            todayPlaces = feed.todayPlaces,
            isBirthdayToday = feed.isBirthdayToday,
            livedDays = feed.livedDaysToday,
            nickname = feed.nickname,
            calendarOpen = calendarOpen,
            selectedDateFilter = feed.selectedDateFilter,
            onToggleCalendar = viewModel::toggleCalendarDrawer,
            onClearDateFilter = viewModel::clearDateFilter,
            onOpenSearch = onOpenSearch,
            onOpenVault = onOpenVault,
        )

        AnimatedVisibility(visible = calendarOpen) {
            MonthCalendarDrawer(
                month = calendarMonth,
                recordedDates = feed.recordedDates,
                selectedDateKey = feed.selectedDateFilter,
                today = feed.today,
                onPrevMonth = viewModel::prevCalendarMonth,
                onNextMonth = viewModel::nextCalendarMonth,
                onSelectDate = viewModel::selectDateFilter,
            )
        }

        AnimatedVisibility(visible = resonancePrompt != null) {
            resonancePrompt?.let { prompt ->
                ResonanceSuggestionBanner(
                    prompt = prompt,
                    onAccept = {
                        scope.launch {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.acceptResonance(prompt)
                            Toast.makeText(context, "已落印「${prompt.definition.title}」并关联此记录", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = viewModel::dismissResonance,
                )
            }
        }

        AnimatedVisibility(visible = clipboardClip != null) {
            clipboardClip?.let { clip ->
                ClipboardSuggestionBanner(
                    clip = clip,
                    onAccept = {
                        scope.launch {
                            viewModel.acceptClipboardClip(clip)
                            onDismissClipboardClip()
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
            if (feed.displayedMoments.isEmpty()) {
                item(key = "empty") {
                    EmptyTodayPage(
                        filteredDate = feed.selectedDateFilter,
                        onClearFilter = viewModel::clearDateFilter,
                    )
                }
            } else {
                feed.groupedByDate.forEach { (dateKey, dayItems) ->
                    if (dateKey != feed.todayKey || feed.selectedDateFilter != null) {
                        item(key = "header_$dateKey") {
                            PastDateDivider(dateKey = dateKey)
                        }
                    }
                    items(items = dayItems, key = { it.moment.id }) { detail ->
                        MomentEntryCard(
                            detail = detail,
                            resolveMediaFile = viewModel::resolveMediaFile,
                            onImageClick = { previewMedia = it },
                            onOpenUrl = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }.onFailure {
                                    Toast.makeText(context, "无法打开链接", Toast.LENGTH_SHORT).show()
                                }
                            },
                            onAddReflection = { reflectingMoment = detail.moment },
                            onDeleteReflection = { refId -> scope.launch { viewModel.deleteReflection(refId) } },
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
            state = composer,
            existingTags = feed.existingTags,
            onTextChange = viewModel::onTextChange,
            onRemoveImage = viewModel::removeImage,
            onPickImages = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onToggleMoodRow = viewModel::toggleMoodRow,
            onSelectMood = viewModel::selectMood,
            onToggleTagRow = viewModel::toggleTagRow,
            onToggleTag = viewModel::toggleTag,
            onCustomTagInputChange = viewModel::onCustomTagInputChange,
            onAddCustomTag = viewModel::addCustomTag,
            onPlaceInputChange = viewModel::onPlaceInputChange,
            onTapLocate = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            },
            onTogglePlaceEditor = viewModel::togglePlaceEditor,
            onClearLocation = viewModel::clearLocation,
            onSubmit = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                viewModel.submitThought()
            },
        )
    }

    previewMedia?.let { media ->
        PhotoViewerDialog(
            media = media,
            localFile = viewModel.resolveMediaFile(media.localWebpPath),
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
        EditMomentDialog(
            target = target,
            onSave = { editedText ->
                scope.launch {
                    viewModel.updateMoment(target, editedText)
                    editingMoment = null
                }
            },
            onDismiss = { editingMoment = null },
        )
    }

    reflectingMoment?.let { target ->
        ReflectionDialog(
            target = target,
            onSubmit = { refText ->
                scope.launch {
                    viewModel.addReflection(target.id, refText)
                    reflectingMoment = null
                    Toast.makeText(context, "已添上一句回响", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { reflectingMoment = null },
        )
    }

    linkingMoment?.let { target ->
        LinkAchievementDialog(
            evaluatedAchievements = evaluatedAchievements,
            customAchievements = feed.customAchievements,
            onLink = { achKey, title ->
                scope.launch {
                    viewModel.linkMomentToAchievement(achKey, target.id)
                    linkingMoment = null
                    Toast.makeText(context, "已挂载到「$title」", Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { linkingMoment = null },
        )
    }
}
