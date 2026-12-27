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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shike.app.core.achievements.AchievementUnlockEvent
import com.shike.app.core.clip.ClipParser
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.designsystem.ShikeTheme
import com.shike.app.feature.profile.ProfileScreen
import com.shike.app.feature.reflect.ReflectScreen
import com.shike.app.feature.reflect.ReflectViewModel
import com.shike.app.feature.reflect.achievements.SteamBadgeMedallion
import com.shike.app.feature.reflect.achievements.achievementIconFor
import com.shike.app.feature.today.TodayScreen
import com.shike.app.feature.today.TodayViewModel
import com.shike.app.feature.update.AppUpdateDialog
import com.shike.app.feature.vault.VaultScreen
import com.shike.app.feature.vault.VaultViewModel
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate

class MainActivity : FragmentActivity() {

    private var lastInspectedClipboard: String? = null
    private lateinit var vmFactory: ShikeViewModelFactory
    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ShikeApplication).container
        vmFactory = ShikeViewModelFactory(container)
        mainViewModel = ViewModelProvider(this, vmFactory)[MainViewModel::class.java]

        setContent {
            val themeMode by mainViewModel.themeMode.collectAsState()
            ShikeTheme(themePreference = themeMode) {
                ShikeRootApp(
                    mainViewModel = mainViewModel,
                    vmFactory = vmFactory,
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
        val vaultRepo = (application as ShikeApplication).container.vaultRepository
        if (!vaultRepo.consumeSystemPickerGrace()) {
            vaultRepo.lock()
        }
    }

    private fun inspectClipboardForShareLink() {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        val raw = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim()
            ?: return
        if (raw == lastInspectedClipboard || !raw.contains("http")) return
        lastInspectedClipboard = raw
        val parsed = ClipParser.parseText(raw)
        if (parsed.cleanUrl != null) {
            mainViewModel.onClipboardClipDetected(parsed)
        }
    }
}

@Composable
private fun ShikeRootApp(
    mainViewModel: MainViewModel,
    vmFactory: ShikeViewModelFactory,
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }

    val currentTab by mainViewModel.currentTab.collectAsState()
    val reflectInitialTab by mainViewModel.reflectInitialTab.collectAsState()
    val overlayPage by mainViewModel.overlayPage.collectAsState()
    val bannerEvent by mainViewModel.bannerEvent.collectAsState()
    val clipboardClip by mainViewModel.clipboardClip.collectAsState()
    val evaluatedAchievements by mainViewModel.evaluatedAchievements.collectAsState()
    val appUpdateState by mainViewModel.appUpdateState.collectAsState()
    val showUpdateDialog by mainViewModel.showUpdateDialog.collectAsState()

    val lifecycleOwner = LocalLifecycleOwner.current
    var canInstallPackages by remember { mutableStateOf(mainViewModel.canRequestPackageInstalls()) }
    var pendingInstallFile by remember { mutableStateOf<File?>(null) }

    val todayViewModel: TodayViewModel = viewModel(factory = vmFactory)
    val reflectViewModel: ReflectViewModel = viewModel(factory = vmFactory)
    val vaultViewModel: VaultViewModel = viewModel(factory = vmFactory)

    fun launchInstallerWithFeedback(apkFile: File) {
        mainViewModel.launchApkInstaller(apkFile)
            .onFailure { err ->
                Toast.makeText(
                    context,
                    "无法拉起系统安装器：${err.message ?: "请稍后重试"}",
                    Toast.LENGTH_LONG,
                ).show()
            }
    }

    val unknownSourcesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) {
        val granted = mainViewModel.canRequestPackageInstalls()
        canInstallPackages = granted
        val queuedFile = pendingInstallFile
        pendingInstallFile = null
        if (granted && queuedFile != null) {
            launchInstallerWithFeedback(queuedFile)
        } else if (!granted && queuedFile != null) {
            Toast.makeText(context, "尚未开启安装未知应用权限，开启后即可安装更新", Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canInstallPackages = mainViewModel.canRequestPackageInstalls()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(mainViewModel) {
        mainViewModel.autoInstallEvents.collect { apkFile ->
            val granted = mainViewModel.canRequestPackageInstalls()
            canInstallPackages = granted
            if (granted) {
                launchInstallerWithFeedback(apkFile)
            }
        }
    }

    LaunchedEffect(bannerEvent) {
        if (bannerEvent != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    fun deleteMomentWithUndo(momentId: String) {
        scope.launch {
            mainViewModel.deleteMoment(momentId)
            val result = snackbarHostState.showSnackbar(
                message = "已移出这条记录",
                actionLabel = "撤销",
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                mainViewModel.restoreMoment(momentId)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                mainViewModel.exportJournalZip(uri)
                    .onSuccess { summary ->
                        Toast.makeText(
                            context,
                            "已导出 ${summary.momentCount} 条日记与 ${summary.mediaCount} 张照片",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                    .onFailure { err ->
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
                mainViewModel.importJournalZip(uri)
                    .onSuccess { summary ->
                        Toast.makeText(
                            context,
                            "已恢复 ${summary.momentCount} 条日记与 ${summary.mediaCount} 张照片",
                            Toast.LENGTH_LONG,
                        ).show()
                    }
                    .onFailure { err ->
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
                    viewModel = vaultViewModel,
                    onSecretSaved = mainViewModel::refreshAchievements,
                    onClose = mainViewModel::closeOverlay,
                )
            }

            OverlayPage.PROFILE -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                val userProfile by mainViewModel.userProfile.collectAsState()
                val lifeStages by mainViewModel.lifeStages.collectAsState()
                val gpsCities by mainViewModel.gpsCities.collectAsState()
                ProfileScreen(
                    profile = userProfile,
                    lifeStages = lifeStages,
                    gpsCities = gpsCities,
                    onSaveProfile = mainViewModel::saveUserProfile,
                    onAddLifeStage = mainViewModel::addLifeStage,
                    onDeleteLifeStage = mainViewModel::deleteLifeStage,
                    onBack = mainViewModel::closeOverlay,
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
                        onSelect = mainViewModel::selectTab,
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
                            viewModel = todayViewModel,
                            evaluatedAchievements = evaluatedAchievements,
                            clipboardClip = clipboardClip,
                            onDismissClipboardClip = mainViewModel::dismissClipboardClip,
                            onDeleteMoment = ::deleteMomentWithUndo,
                            onOpenSearch = mainViewModel::openSearch,
                            onOpenVault = mainViewModel::openVault,
                        )

                        MainTab.REFLECT -> ReflectScreen(
                            viewModel = reflectViewModel,
                            evaluatedAchievements = evaluatedAchievements,
                            appUpdateState = appUpdateState,
                            currentVersionName = mainViewModel.currentVersionName,
                            currentVersionCode = mainViewModel.currentVersionCode,
                            isDebugBuild = mainViewModel.isDebugBuild,
                            initialSubTab = reflectInitialTab,
                            onDeleteMoment = ::deleteMomentWithUndo,
                            onExportJournalBackup = {
                                exportLauncher.launch("Shike_Journal_${LocalDate.now()}.zip")
                            },
                            onImportJournalBackup = {
                                importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                            },
                            onCheckForUpdates = { mainViewModel.checkForUpdates(openDialog = true) },
                            onOpenUpdateDialog = mainViewModel::openUpdateDialog,
                            onOpenProfile = mainViewModel::openProfile,
                            onOpenVault = mainViewModel::openVault,
                        )
                    }
                }
            }
        }

        AchievementUnlockBanner(
            bannerEvent = bannerEvent,
            onClick = mainViewModel::openAchievementsFromBanner,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
        )

        if (showUpdateDialog) {
            AppUpdateDialog(
                state = appUpdateState,
                currentVersionName = mainViewModel.currentVersionName,
                isDebugBuild = mainViewModel.isDebugBuild,
                canInstallPackages = canInstallPackages,
                onRetryCheck = { mainViewModel.checkForUpdates(openDialog = true) },
                onStartDownload = mainViewModel::startUpdateDownload,
                onCancelDownload = mainViewModel::cancelUpdateDownload,
                onRequestInstallPermission = { apkFile ->
                    pendingInstallFile = apkFile
                    runCatching {
                        unknownSourcesLauncher.launch(mainViewModel.buildUnknownSourcesSettingsIntent())
                    }.onFailure {
                        pendingInstallFile = null
                        Toast.makeText(context, "无法打开安装权限设置页，请在系统设置中手动开启", Toast.LENGTH_LONG).show()
                    }
                },
                onInstallApk = { apkFile ->
                    val granted = mainViewModel.canRequestPackageInstalls()
                    canInstallPackages = granted
                    if (granted) {
                        launchInstallerWithFeedback(apkFile)
                    } else {
                        pendingInstallFile = apkFile
                        runCatching {
                            unknownSourcesLauncher.launch(mainViewModel.buildUnknownSourcesSettingsIntent())
                        }.onFailure {
                            pendingInstallFile = null
                            Toast.makeText(context, "无法打开安装权限设置页，请在系统设置中手动开启", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                onDismiss = mainViewModel::dismissUpdateDialog,
            )
        }
    }
}

@Composable
private fun AchievementUnlockBanner(
    bannerEvent: AchievementUnlockEvent?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = bannerEvent != null,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier,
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
                onClick = onClick,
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
    icon: ImageVector,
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
