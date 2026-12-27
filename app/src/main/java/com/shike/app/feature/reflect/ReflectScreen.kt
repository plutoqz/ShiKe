package com.shike.app.feature.reflect

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shike.app.core.achievements.EvaluatedAchievement
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.location.WalkTrackService
import com.shike.app.core.update.AppUpdateState
import com.shike.app.feature.reflect.achievements.AchievementsSubTab
import com.shike.app.feature.reflect.clips.ClipsSubTab
import com.shike.app.feature.reflect.footprints.FootprintsSubTab
import com.shike.app.feature.reflect.review.ReviewSubTab

enum class ReflectSubTab(val label: String) {
    REVIEW("回望"),
    ACHIEVEMENTS("成就"),
    FOOTPRINTS("足迹"),
    CLIPS("剪藏"),
}

@Composable
fun ReflectScreen(
    viewModel: ReflectViewModel,
    evaluatedAchievements: List<EvaluatedAchievement>,
    appUpdateState: AppUpdateState,
    currentVersionName: String,
    currentVersionCode: Int,
    isDebugBuild: Boolean,
    initialSubTab: ReflectSubTab = ReflectSubTab.REVIEW,
    onDeleteMoment: (String) -> Unit,
    onExportJournalBackup: () -> Unit,
    onImportJournalBackup: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onOpenUpdateDialog: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var currentTab by remember(initialSubTab) { mutableStateOf(initialSubTab) }
    val data by viewModel.dataState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Shike.colors.canvas),
    ) {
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
                    text = data.userProfile?.nickname?.takeIf { it.isNotBlank() }?.let { "$it 的自我镜像" } ?: "回望过往，照见自己",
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
                viewModel = viewModel,
                data = data,
                evaluatedAchievements = evaluatedAchievements,
                appUpdateState = appUpdateState,
                currentVersionName = currentVersionName,
                currentVersionCode = currentVersionCode,
                isDebugBuild = isDebugBuild,
                onDeleteMoment = onDeleteMoment,
                onExportJournalBackup = onExportJournalBackup,
                onImportJournalBackup = onImportJournalBackup,
                onCheckForUpdates = onCheckForUpdates,
                onOpenUpdateDialog = onOpenUpdateDialog,
                onOpenProfile = onOpenProfile,
            )

            ReflectSubTab.ACHIEVEMENTS -> AchievementsSubTab(
                evaluated = evaluatedAchievements,
                customAchievements = data.customAchievements,
                achievementMemories = data.achievementMemories,
                allMoments = data.allMoments,
                onCreateCustom = viewModel::createCustomAchievement,
                onDeleteCustom = viewModel::deleteCustomAchievement,
                onAttestAchievement = viewModel::attestAchievement,
                onRevokeAttestation = viewModel::revokeAttestation,
                onLinkMemory = viewModel::linkAchievementMemory,
                onUnlinkMemory = viewModel::unlinkAchievementMemory,
            )

            ReflectSubTab.FOOTPRINTS -> {
                val activeWalkState by viewModel.activeWalkState.collectAsState()
                val geotaggedMoments = remember(data.allMoments) {
                    data.allMoments.filter { it.moment.latitude != null && it.moment.longitude != null }
                }
                FootprintsSubTab(
                    allLitCities = data.allLitCities,
                    placeVisits = data.placeVisits,
                    geotaggedMoments = geotaggedMoments,
                    trackSessions = data.trackSessions,
                    activeWalkState = activeWalkState,
                    onCheckInCurrentLocation = viewModel::checkInCurrentLocation,
                    onStartWalkTrack = { WalkTrackService.start(context) },
                    onStopWalkTrack = { WalkTrackService.stop(context) },
                    onDeletePlaceVisit = viewModel::deletePlaceVisit,
                    onDeleteTrackSession = viewModel::deleteTrackSession,
                    onOpenProfile = onOpenProfile,
                )
            }

            ReflectSubTab.CLIPS -> ClipsSubTab(
                allMoments = data.allMoments,
                resolveMediaFile = viewModel::resolveMediaFile,
                onCreateManualClip = viewModel::createManualClip,
                onUpdateMoment = viewModel::updateMoment,
                onUpdateClipStatus = viewModel::updateClipStatus,
                onDeleteMoment = onDeleteMoment,
            )
        }
    }
}
