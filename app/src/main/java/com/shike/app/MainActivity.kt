package com.shike.app

import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.shike.app.core.achievements.AchievementCatalog
import com.shike.app.core.achievements.AchievementContext
import com.shike.app.core.achievements.AchievementUnlockEvent
import com.shike.app.core.clip.ClipParser
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.database.journal.ThemePreference
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.ShikeTheme
import com.shike.app.core.location.WalkTrackService
import com.shike.app.core.location.WalkTrackStateHolder
import com.shike.app.core.repository.ResonancePrompt
import com.shike.app.feature.profile.ProfileScreen
import com.shike.app.feature.reflect.ReflectScreen
import com.shike.app.feature.reflect.ReflectSubTab
import com.shike.app.feature.reflect.SteamBadgeMedallion
import com.shike.app.feature.reflect.achievementIconFor
import com.shike.app.feature.today.TodayScreen
import com.shike.app.feature.vault.VaultScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private enum class MainTab { TODAY, REFLECT }
private enum class OverlayPage { NONE, VAULT, PROFILE }

class MainActivity : FragmentActivity() {

    private var lastInspectedClipboard: String? = null
    private val pendingClipboardClip = mutableStateOf<ParsedClip?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ShikeApplication).container

        setContent {
            val userProfile by container.journalRepository.observeUserProfile().collectAsState(initial = null)
            ShikeTheme(themePreference = userProfile?.themeMode ?: ThemePreference.SYSTEM) {
                ShikeRootApp(
                    container = container,
                    clipboardClip = pendingClipboardClip.value,
                    onDismissClipboardClip = { pendingClipboardClip.value = null },
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            inspectClipboardForShareLink()
        }
    }

    override fun onStop() {
        super.onStop()
        (application as ShikeApplication).container.vaultRepository.lock()
    }

    private fun inspectClipboardForShareLink() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val raw = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
            ?: return
        if (raw == lastInspectedClipboard || !raw.contains("http")) return
        lastInspectedClipboard = raw
        val parsed = ClipParser.parseText(raw)
        if (parsed.cleanUrl != null) {
            pendingClipboardClip.value = parsed
        }
    }
}

@Composable
private fun ShikeRootApp(
    container: ShikeContainer,
    clipboardClip: ParsedClip?,
    onDismissClipboardClip: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.TODAY) }
    var reflectInitialTab by remember { mutableStateOf(ReflectSubTab.REVIEW) }
    var overlayPage by remember { mutableStateOf(OverlayPage.NONE) }
    var bannerEvent by remember { mutableStateOf<AchievementUnlockEvent?>(null) }
    var activeResonance by remember { mutableStateOf<ResonancePrompt?>(null) }

    val moments by container.journalRepository.observeAllMoments().collectAsState(initial = emptyList())
    val tags by container.journalRepository.observeAllTags().collectAsState(initial = emptyList())
    val customAchievements by container.journalRepository.observeAchievements().collectAsState(initial = emptyList())
    val achievementMemories by container.journalRepository.observeAchievementMemories().collectAsState(initial = emptyList())
    val unlockedSystem by container.journalRepository.observeUnlockedSystemAchievements().collectAsState(initial = emptyList())
    val userProfile by container.journalRepository.observeUserProfile().collectAsState(initial = null)
    val lifeStages by container.journalRepository.observeLifeStages().collectAsState(initial = emptyList())
    val placeVisits by container.journalRepository.observePlaceVisits().collectAsState(initial = emptyList())
    val trackSessions by container.journalRepository.observeTrackSessions().collectAsState(initial = emptyList())
    val activeWalkState by WalkTrackStateHolder.state.collectAsState()
    val totalMediaBytes by container.journalRepository.observeTotalMediaBytes().collectAsState(initial = 0L)

    // Evaluate achievements on launch & listen for Steam-style unlock/upgrade banners
    LaunchedEffect(Unit) {
        container.journalRepository.evaluateAndPersistAchievements()
    }
    LaunchedEffect(Unit) {
        container.journalRepository.newlyUnlockedAchievements.collect { evt ->
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            bannerEvent = evt
            delay(3800L)
            if (bannerEvent == evt) {
                bannerEvent = null
            }
        }
    }
    LaunchedEffect(Unit) {
        container.journalRepository.resonancePrompts.collect { prompt ->
            activeResonance = prompt
        }
    }

    val evaluatedAchievements = remember(
        moments, tags, placeVisits, trackSessions, userProfile, lifeStages, customAchievements, achievementMemories, unlockedSystem,
    ) {
        val unlockedMap = unlockedSystem.associateBy { it.code }
        AchievementCatalog.evaluate(
            ctx = AchievementContext(
                moments = moments,
                tags = tags,
                visits = placeVisits,
                tracks = trackSessions,
                profile = userProfile,
                lifeStages = lifeStages,
                customAchievements = customAchievements,
                memories = achievementMemories,
                hasVaultSecret = container.vaultRepository.hasStoredAnySecret(),
            ),
            previouslyUnlocked = unlockedMap,
        )
    }

    fun deleteMomentWithUndo(momentId: String) {
        scope.launch {
            container.journalRepository.deleteMoment(momentId)
            val result = snackbarHostState.showSnackbar(
                message = "已移出这条记录",
                actionLabel = "撤销",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                container.journalRepository.restoreMoment(momentId)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.backupManager.exportJournalZip(uri)
                res.onSuccess { summary ->
                    container.journalRepository.markBackupExported()
                    Toast.makeText(
                        context,
                        "已导出 ${summary.momentCount} 条日记与 ${summary.mediaCount} 张照片",
                        Toast.LENGTH_LONG,
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, "导出失败：${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = container.backupManager.importJournalZip(uri)
                res.onSuccess { summary ->
                    container.journalRepository.evaluateAndPersistAchievements()
                    Toast.makeText(
                        context,
                        "已恢复 ${summary.momentCount} 条日记与 ${summary.mediaCount} 张照片",
                        Toast.LENGTH_LONG,
                    ).show()
                }.onFailure { err ->
                    Toast.makeText(context, "恢复失败：${err.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (overlayPage) {
            OverlayPage.VAULT -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                VaultScreen(
                    vaultRepository = container.vaultRepository,
                    onSecretSaved = {
                        scope.launch { container.journalRepository.evaluateAndPersistAchievements() }
                    },
                    onClose = { overlayPage = OverlayPage.NONE },
                )
            }

            OverlayPage.PROFILE -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val gpsCities = remember(placeVisits, trackSessions) {
                    (placeVisits.map { it.city } + trackSessions.map { it.city }).filter { it.isNotBlank() }.distinct()
                }
                ProfileScreen(
                    profile = userProfile,
                    lifeStages = lifeStages,
                    gpsCities = gpsCities,
                    onSaveProfile = { container.journalRepository.saveUserProfile(it) },
                    onAddLifeStage = { p, t, c, n -> container.journalRepository.addLifeStage(p, t, c, n) },
                    onDeleteLifeStage = { container.journalRepository.deleteLifeStage(it) },
                    onBack = { overlayPage = OverlayPage.NONE },
                )
            }

            OverlayPage.NONE -> Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = Shike.colors.canvas,
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = Shike.colors.textPrimary,
                            contentColor = Shike.colors.canvas,
                            actionColor = Shike.colors.accentAmber,
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                },
                bottomBar = {
                    QuietBottomBar(
                        currentTab = currentTab,
                        onSelect = { tab ->
                            if (tab == MainTab.REFLECT) reflectInitialTab = ReflectSubTab.REVIEW
                            currentTab = tab
                        },
                    )
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (currentTab) {
                        MainTab.TODAY -> TodayScreen(
                            moments = moments,
                            existingTags = tags,
                            userProfile = userProfile,
                            clipboardClip = clipboardClip,
                            resonancePrompt = activeResonance,
                            evaluatedAchievements = evaluatedAchievements,
                            customAchievements = customAchievements,
                            resolveMediaFile = container.mediaCompressor::resolveLocalFile,
                            onRequestCurrentLocation = { container.locationProvider.fetchCurrentLocation() },
                            onCreateThought = { content, images, tagNames, place, lat, lng, city, mood ->
                                container.journalRepository.createThought(
                                    content = content,
                                    imageUris = images,
                                    tagNames = tagNames,
                                    placeName = place,
                                    latitude = lat,
                                    longitude = lng,
                                    city = city,
                                    mood = mood,
                                )
                            },
                            onAcceptClipboardClip = { clip ->
                                container.journalRepository.createClip(
                                    note = "",
                                    rawSharedText = clip.rawText,
                                )
                                onDismissClipboardClip()
                            },
                            onDismissClipboardClip = onDismissClipboardClip,
                            onAcceptResonance = { prompt ->
                                val moment = moments.firstOrNull { it.moment.id == prompt.momentId }
                                container.journalRepository.attestAchievement(
                                    code = prompt.definition.code,
                                    note = moment?.moment?.content?.take(80).orEmpty(),
                                    achievedDate = moment?.moment?.dateKey ?: LocalDate.now().toString(),
                                    linkedMomentId = prompt.momentId,
                                )
                                activeResonance = null
                            },
                            onDismissResonance = { activeResonance = null },
                            onUpdateMoment = { entity, newText ->
                                container.journalRepository.updateMomentContent(entity, newText)
                            },
                            onDeleteMoment = { id -> deleteMomentWithUndo(id) },
                            onAddReflection = { momentId, refContent ->
                                container.journalRepository.addReflection(momentId, refContent)
                            },
                            onDeleteReflection = { refId ->
                                container.journalRepository.deleteReflection(refId)
                            },
                            onLinkMomentToAchievement = { achKey, momentId ->
                                container.journalRepository.linkAchievementMemory(achKey, "MOMENT", momentId)
                            },
                            onOpenSearch = {
                                reflectInitialTab = ReflectSubTab.REVIEW
                                currentTab = MainTab.REFLECT
                            },
                            onOpenVault = { overlayPage = OverlayPage.VAULT },
                        )

                        MainTab.REFLECT -> ReflectScreen(
                            allMoments = moments,
                            tags = tags,
                            evaluatedAchievements = evaluatedAchievements,
                            customAchievements = customAchievements,
                            achievementMemories = achievementMemories,
                            lifeStages = lifeStages,
                            placeVisits = placeVisits,
                            trackSessions = trackSessions,
                            activeWalkState = activeWalkState,
                            userProfile = userProfile,
                            totalMediaBytes = totalMediaBytes,
                            resolveMediaFile = container.mediaCompressor::resolveLocalFile,
                            initialSubTab = reflectInitialTab,
                            onCreateCustomAchievement = { title, desc, color ->
                                container.journalRepository.createAchievement(title, desc, color)
                            },
                            onDeleteCustomAchievement = { id ->
                                container.journalRepository.deleteAchievement(id)
                            },
                            onAttestAchievement = { code, note, date, momentId ->
                                container.journalRepository.attestAchievement(code, note, date, momentId)
                            },
                            onRevokeAttestation = { code ->
                                container.journalRepository.revokeManualAttestation(code)
                            },
                            onLinkAchievementMemory = { achKey, momentId ->
                                container.journalRepository.linkAchievementMemory(achKey, "MOMENT", momentId)
                            },
                            onUnlinkAchievementMemory = { achKey, momentId ->
                                container.journalRepository.unlinkAchievementMemory(achKey, momentId)
                            },
                            onCreateManualClip = { rawUrl, note ->
                                container.journalRepository.createClip(note = note, rawSharedText = rawUrl)
                            },
                            onUpdateMoment = { entity, newContent, newTitle ->
                                container.journalRepository.updateMomentContent(entity, newContent, newTitle)
                            },
                            onUpdateClipStatus = { momentId, status ->
                                container.journalRepository.updateClipStatus(momentId, status)
                            },
                            onDeleteMoment = { id -> deleteMomentWithUndo(id) },
                            onViewedLifeGrid = {
                                scope.launch { container.journalRepository.markLifeGridViewed() }
                            },
                            onSelectTheme = { themeMode ->
                                container.journalRepository.saveThemePreference(themeMode)
                            },
                            onCheckInCurrentLocation = {
                                container.locationProvider.fetchCurrentLocation().onSuccess { loc ->
                                    container.journalRepository.recordPlaceVisit(
                                        latitude = loc.latitude,
                                        longitude = loc.longitude,
                                        city = loc.city,
                                        placeName = loc.placeName,
                                    )
                                }
                            },
                            onStartWalkTrack = { WalkTrackService.start(context) },
                            onStopWalkTrack = { WalkTrackService.stop(context) },
                            onDeletePlaceVisit = { container.journalRepository.deletePlaceVisit(it) },
                            onDeleteTrackSession = { container.journalRepository.deleteTrackSession(it) },
                            onExportJournalBackup = {
                                exportLauncher.launch("Shike_Journal_${LocalDate.now()}.zip")
                            },
                            onImportJournalBackup = {
                                importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                            },
                            onOpenProfile = { overlayPage = OverlayPage.PROFILE },
                            onOpenVault = { overlayPage = OverlayPage.VAULT },
                        )
                    }
                }
            }
        }

        // Steam-style warm achievement unlock / tier-upgrade banner at the top of the screen
        AnimatedVisibility(
            visible = bannerEvent != null,
            enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        ) {
            bannerEvent?.let { evt ->
                val def = evt.definition
                val accent = if (def.isHidden) Shike.colors.accentVault else Shike.colors.accentAmber
                val headerLabel = when {
                    evt.isUpgrade -> "✦ 印章进阶 · 第 ${evt.achievedTier} 阶"
                    def.isHidden -> "✦ 解锁隐藏印章"
                    else -> "✦ 落印人生成就"
                }
                PaperCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = Shike.colors.surfaceElevated,
                    borderColor = accent.copy(alpha = 0.65f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    onClick = {
                        bannerEvent = null
                        overlayPage = OverlayPage.NONE
                        reflectInitialTab = ReflectSubTab.ACHIEVEMENTS
                        currentTab = MainTab.REFLECT
                    },
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SteamBadgeMedallion(
                            icon = achievementIconFor(def.iconKey),
                            accent = accent,
                            unlocked = true,
                            isHiddenLocked = false,
                            tierLevel = evt.achievedTier,
                            maxTier = def.maxTier,
                            sizeDp = 44,
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headerLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                            )
                            Text(
                                text = evt.tierTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = Shike.colors.textPrimary,
                            )
                            Text(
                                text = def.poeticQuote.ifBlank { def.description },
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietBottomBar(
    currentTab: MainTab,
    onSelect: (MainTab) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Shike.colors.canvas,
        border = BorderStroke(0.75.dp, Shike.colors.hairline),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 32.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            QuietNavItem(
                label = "此刻",
                icon = Icons.Outlined.EditNote,
                selected = currentTab == MainTab.TODAY,
                onClick = { onSelect(MainTab.TODAY) },
            )
            QuietNavItem(
                label = "拾光",
                icon = Icons.Outlined.AutoAwesome,
                selected = currentTab == MainTab.REFLECT,
                onClick = { onSelect(MainTab.REFLECT) },
            )
        }
    }
}

@Composable
private fun QuietNavItem(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val tint = if (selected) Shike.colors.accentSage else Shike.colors.textTertiary
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
    }
}
