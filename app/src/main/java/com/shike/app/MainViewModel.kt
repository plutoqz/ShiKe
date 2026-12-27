package com.shike.app

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shike.app.core.achievements.AchievementCatalog
import com.shike.app.core.achievements.AchievementContext
import com.shike.app.core.achievements.AchievementUnlockEvent
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.backup.BackupExportSummary
import com.shike.app.core.clip.ParsedClip
import com.shike.app.core.database.journal.LifeStageEntity
import com.shike.app.core.database.journal.ThemePreference
import com.shike.app.core.database.journal.UserProfileEntity
import com.shike.app.core.update.AppUpdateManager
import com.shike.app.core.update.AppUpdateState
import com.shike.app.core.update.ReleaseUpdateInfo
import com.shike.app.core.update.UpdateCheckResult
import com.shike.app.feature.reflect.ReflectSubTab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

enum class MainTab { TODAY, REFLECT }
enum class OverlayPage { NONE, VAULT, PROFILE }

class MainViewModel(
    private val container: ShikeContainer,
) : ViewModel() {

    private val journalRepo = container.journalRepository
    private val vaultRepo = container.vaultRepository
    private val updateManager: AppUpdateManager = container.appUpdateManager

    private val _currentTab = MutableStateFlow(MainTab.TODAY)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _reflectInitialTab = MutableStateFlow(ReflectSubTab.REVIEW)
    val reflectInitialTab: StateFlow<ReflectSubTab> = _reflectInitialTab.asStateFlow()

    private val _overlayPage = MutableStateFlow(OverlayPage.NONE)
    val overlayPage: StateFlow<OverlayPage> = _overlayPage.asStateFlow()

    private val _bannerEvent = MutableStateFlow<AchievementUnlockEvent?>(null)
    val bannerEvent: StateFlow<AchievementUnlockEvent?> = _bannerEvent.asStateFlow()

    private val _clipboardClip = MutableStateFlow<ParsedClip?>(null)
    val clipboardClip: StateFlow<ParsedClip?> = _clipboardClip.asStateFlow()

    private val _appUpdateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _autoInstallEvents = MutableSharedFlow<File>(extraBufferCapacity = 1)
    val autoInstallEvents: SharedFlow<File> = _autoInstallEvents.asSharedFlow()

    val currentVersionName: String = updateManager.currentVersionName
    val currentVersionCode: Int = updateManager.currentVersionCode
    val isDebugBuild: Boolean = updateManager.isDebugBuild

    val userProfile: StateFlow<UserProfileEntity?> = journalRepo.observeUserProfile()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val themeMode: StateFlow<String> = userProfile
        .map { it?.themeMode ?: ThemePreference.SYSTEM }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemePreference.SYSTEM)

    val lifeStages: StateFlow<List<LifeStageEntity>> = journalRepo.observeLifeStages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val gpsCities: StateFlow<List<String>> = combine(
        journalRepo.observePlaceVisits(),
        journalRepo.observeTrackSessions(),
    ) { visits, tracks ->
        (visits.map { it.city } + tracks.map { it.city })
            .filter { it.isNotBlank() }
            .distinct()
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * Evaluates all 71 achievements off the main thread whenever relevant data changes.
     */
    val evaluatedAchievements: StateFlow<List<EvaluatedAchievement>> = combine(
        combine(
            journalRepo.observeAllMoments(),
            journalRepo.observeAllTags(),
            journalRepo.observePlaceVisits(),
            journalRepo.observeTrackSessions(),
            journalRepo.observeUserProfile(),
        ) { moments, tags, visits, tracks, profile ->
            CoreAchievementInputs(moments, tags, visits, tracks, profile)
        },
        combine(
            journalRepo.observeLifeStages(),
            journalRepo.observeAchievements(),
            journalRepo.observeAchievementMemories(),
            journalRepo.observeUnlockedSystemAchievements(),
        ) { stages, custom, memories, unlocked ->
            MetaAchievementInputs(stages, custom, memories, unlocked)
        },
    ) { core, meta ->
        val unlockedMap = meta.unlocked.associateBy { it.code }
        AchievementCatalog.evaluate(
            ctx = AchievementContext(
                moments = core.moments,
                tags = core.tags,
                visits = core.visits,
                tracks = core.tracks,
                profile = core.profile,
                lifeStages = meta.stages,
                customAchievements = meta.custom,
                memories = meta.memories,
                hasVaultSecret = vaultRepo.hasStoredAnySecret(),
            ),
            previouslyUnlocked = unlockedMap,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var bannerDismissJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null

    init {
        viewModelScope.launch {
            journalRepo.evaluateAndPersistAchievements()
        }
        viewModelScope.launch {
            journalRepo.newlyUnlockedAchievements.collect { evt ->
                _bannerEvent.value = evt
                bannerDismissJob?.cancel()
                bannerDismissJob = viewModelScope.launch {
                    delay(3800L)
                    if (_bannerEvent.value == evt) {
                        _bannerEvent.value = null
                    }
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        if (tab == MainTab.REFLECT) {
            _reflectInitialTab.value = ReflectSubTab.REVIEW
        }
        _currentTab.value = tab
    }

    fun openSearch() {
        _reflectInitialTab.value = ReflectSubTab.REVIEW
        _currentTab.value = MainTab.REFLECT
    }

    fun openAchievementsFromBanner() {
        bannerDismissJob?.cancel()
        _bannerEvent.value = null
        _overlayPage.value = OverlayPage.NONE
        _reflectInitialTab.value = ReflectSubTab.ACHIEVEMENTS
        _currentTab.value = MainTab.REFLECT
    }

    fun openVault() {
        _overlayPage.value = OverlayPage.VAULT
    }

    fun openProfile() {
        _overlayPage.value = OverlayPage.PROFILE
    }

    fun closeOverlay() {
        _overlayPage.value = OverlayPage.NONE
    }

    fun onClipboardClipDetected(clip: ParsedClip) {
        _clipboardClip.value = clip
    }

    fun dismissClipboardClip() {
        _clipboardClip.value = null
    }

    fun refreshAchievements() {
        viewModelScope.launch {
            journalRepo.evaluateAndPersistAchievements()
        }
    }

    suspend fun deleteMoment(momentId: String) {
        journalRepo.deleteMoment(momentId)
    }

    suspend fun restoreMoment(momentId: String) {
        journalRepo.restoreMoment(momentId)
    }

    suspend fun saveUserProfile(profile: UserProfileEntity) {
        journalRepo.saveUserProfile(profile)
    }

    suspend fun addLifeStage(period: String, title: String, city: String, note: String) {
        journalRepo.addLifeStage(period, title, city, note)
    }

    suspend fun deleteLifeStage(id: String) {
        journalRepo.deleteLifeStage(id)
    }

    suspend fun exportJournalZip(uri: Uri): Result<BackupExportSummary> {
        val result = container.backupManager.exportJournalZip(uri)
        if (result.isSuccess) {
            journalRepo.markBackupExported()
        }
        return result
    }

    suspend fun importJournalZip(uri: Uri): Result<BackupExportSummary> {
        val result = container.backupManager.importJournalZip(uri)
        if (result.isSuccess) {
            journalRepo.evaluateAndPersistAchievements()
        }
        return result
    }

    fun checkForUpdates(openDialog: Boolean = true) {
        val current = _appUpdateState.value
        if (current is AppUpdateState.Downloading || current is AppUpdateState.Verifying) {
            if (openDialog) _showUpdateDialog.value = true
            return
        }
        if (openDialog) _showUpdateDialog.value = true
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            _appUpdateState.value = AppUpdateState.Checking
            updateManager.checkLatestRelease()
                .onSuccess { result ->
                    _appUpdateState.value = when (result) {
                        is UpdateCheckResult.UpToDate -> AppUpdateState.UpToDate(
                            currentVersion = result.currentVersion,
                            latestVersion = result.latestVersion,
                            releasePageUrl = result.releasePageUrl,
                            sourceLabel = result.sourceLabel,
                            checkedAtMillis = System.currentTimeMillis(),
                        )

                        is UpdateCheckResult.UpdateAvailable -> AppUpdateState.Available(
                            release = result.release,
                            isCached = result.cachedApkReady,
                        )
                    }
                }
                .onFailure { err ->
                    if (err is CancellationException) throw err
                    _appUpdateState.value = AppUpdateState.Error(
                        message = err.message ?: "检查更新失败，请稍后重试",
                    )
                }
        }
    }

    fun openUpdateDialog() {
        if (_appUpdateState.value is AppUpdateState.Idle) {
            checkForUpdates(openDialog = true)
        } else {
            _showUpdateDialog.value = true
        }
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun startUpdateDownload(release: ReleaseUpdateInfo) {
        updateDownloadJob?.cancel()
        _showUpdateDialog.value = true
        updateDownloadJob = viewModelScope.launch {
            _appUpdateState.value = AppUpdateState.Downloading(
                release = release,
                downloadedBytes = 0L,
                totalBytes = release.apkSizeBytes,
            )
            try {
                val result = updateManager.downloadAndVerifyApk(
                    release = release,
                    onProgress = { downloaded, total, channelLabel ->
                        _appUpdateState.value = AppUpdateState.Downloading(
                            release = release,
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            activeChannelLabel = channelLabel,
                        )
                    },
                    onVerifying = {
                        _appUpdateState.value = AppUpdateState.Verifying(release = release)
                    },
                )
                result
                    .onSuccess { verified ->
                        _appUpdateState.value = AppUpdateState.ReadyToInstall(
                            release = release,
                            apkFile = verified.file,
                            sha256Verified = verified.sha256Verified,
                            signatureConflictWarning = verified.signatureConflictWarning,
                        )
                        if (verified.signatureConflictWarning == null) {
                            _showUpdateDialog.value = true
                            _autoInstallEvents.tryEmit(verified.file)
                        }
                    }
                    .onFailure { err ->
                        if (err is CancellationException) throw err
                        _appUpdateState.value = AppUpdateState.Error(
                            message = err.message ?: "安装包下载失败，请稍后重试",
                            release = release,
                            releasePageUrl = release.releasePageUrl,
                        )
                    }
            } catch (ce: CancellationException) {
                if (_appUpdateState.value is AppUpdateState.Downloading ||
                    _appUpdateState.value is AppUpdateState.Verifying
                ) {
                    _appUpdateState.value = AppUpdateState.Available(release = release, isCached = false)
                }
                throw ce
            }
        }
    }

    fun cancelUpdateDownload() {
        val current = _appUpdateState.value
        val release = when (current) {
            is AppUpdateState.Downloading -> current.release
            is AppUpdateState.Verifying -> current.release
            else -> null
        }
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        if (release != null) {
            _appUpdateState.value = AppUpdateState.Available(release = release, isCached = false)
        }
    }

    fun canRequestPackageInstalls(): Boolean = updateManager.canRequestPackageInstalls()

    fun buildUnknownSourcesSettingsIntent(): Intent = updateManager.buildUnknownSourcesSettingsIntent()

    fun launchApkInstaller(apkFile: File): Result<Unit> = updateManager.launchApkInstaller(apkFile)

    private data class CoreAchievementInputs(
        val moments: List<com.shike.app.core.database.journal.MomentWithDetails>,
        val tags: List<com.shike.app.core.database.journal.TagEntity>,
        val visits: List<com.shike.app.core.database.journal.PlaceVisitEntity>,
        val tracks: List<com.shike.app.core.database.journal.TrackSessionEntity>,
        val profile: UserProfileEntity?,
    )

    private data class MetaAchievementInputs(
        val stages: List<LifeStageEntity>,
        val custom: List<com.shike.app.core.database.journal.AchievementEntity>,
        val memories: List<com.shike.app.core.database.journal.AchievementMemoryEntity>,
        val unlocked: List<com.shike.app.core.database.journal.UnlockedSystemAchievementEntity>,
    )
}
