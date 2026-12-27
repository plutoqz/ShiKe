package com.shike.app.feature.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shike.app.core.designsystem.PaperCard
import com.shike.app.core.designsystem.QuietTagPill
import com.shike.app.core.designsystem.Shike
import com.shike.app.core.update.AppUpdateState
import com.shike.app.core.update.GitHubReleaseParser
import com.shike.app.core.update.ReleaseUpdateInfo
import java.io.File
import kotlin.math.roundToInt

@Composable
fun AppUpdateDialog(
    state: AppUpdateState,
    currentVersionName: String,
    isDebugBuild: Boolean,
    canInstallPackages: Boolean,
    onRetryCheck: () -> Unit,
    onStartDownload: (ReleaseUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: (File) -> Unit,
    onInstallApk: (File) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    when (state) {
        AppUpdateState.Idle -> Unit

        AppUpdateState.Checking -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.SystemUpdate,
                            contentDescription = null,
                            tint = Shike.colors.accentSage,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("检查更新", style = MaterialTheme.typography.titleLarge, color = Shike.colors.textPrimary)
                    }
                },
                text = {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Shike.colors.accentSage,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "正在连接更新通道（含国内加速镜像）获取最新版本…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("收起", color = Shike.colors.textSecondary)
                    }
                },
            )
        }

        is AppUpdateState.UpToDate -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = Shike.colors.accentSage,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("已是最新版本", style = MaterialTheme.typography.titleLarge, color = Shike.colors.textPrimary)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "当前运行拾刻 v${state.currentVersion}，最新正式版为 v${state.latestVersion}（通道：${state.sourceLabel}）。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                        if (isDebugBuild) {
                            DebugBuildNoticeCard()
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { openReleasePage(context, state.releasePageUrl) }) {
                        Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, modifier = Modifier.size(15.dp), tint = Shike.colors.textSecondary)
                        Spacer(Modifier.width(4.dp))
                        Text("发布页", color = Shike.colors.textSecondary)
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("知道了", color = Shike.colors.accentSage)
                    }
                },
            )
        }

        is AppUpdateState.Available -> {
            val release = state.release
            val sizeText = GitHubReleaseParser.formatFileSize(release.apkSizeBytes)
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.SystemUpdate,
                                contentDescription = null,
                                tint = Shike.colors.accentAmber,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "发现新版本",
                                style = MaterialTheme.typography.titleLarge,
                                color = Shike.colors.textPrimary,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            QuietTagPill(
                                text = "v$currentVersionName → ${release.tagName}",
                                accentColor = Shike.colors.accentAmber,
                                softColor = Shike.colors.accentAmberSoft,
                            )
                            if (sizeText.isNotEmpty()) {
                                Text(
                                    text = sizeText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Shike.colors.textTertiary,
                                )
                            }
                        }
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (release.publishedAt.isNotBlank()) {
                            Text(
                                text = "${release.releaseTitle} · ${release.publishedAt} · ${release.sourceLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Shike.colors.textSecondary,
                            )
                        }
                        PaperCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp, max = 210.dp),
                            containerColor = Shike.colors.surface,
                            contentPadding = PaddingValues(12.dp),
                        ) {
                            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                Text(
                                    text = release.releaseNotes.ifBlank { "包含体验优化与问题修复。" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Shike.colors.textPrimary,
                                )
                            }
                        }
                        if (isDebugBuild) {
                            DebugBuildNoticeCard()
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(
                                onClick = { openReleasePage(context, release.releasePageUrl) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, modifier = Modifier.size(14.dp), tint = Shike.colors.textSecondary)
                                Spacer(Modifier.width(4.dp))
                                Text("在浏览器中查看发布页", style = MaterialTheme.typography.labelSmall, color = Shike.colors.textSecondary)
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("稍后再说", color = Shike.colors.textSecondary)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onStartDownload(release) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Shike.colors.accentSage,
                            contentColor = Shike.colors.canvas,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text(if (state.isCached) "校验并安装" else "下载并安装")
                    }
                },
            )
        }

        is AppUpdateState.Downloading -> {
            val progress = state.progress
            val downloadedLabel = GitHubReleaseParser.formatFileSize(state.downloadedBytes).ifEmpty { "0 KB" }
            val totalLabel = GitHubReleaseParser.formatFileSize(state.totalBytes)
            val percentLabel = progress?.let { "${(it * 100f).roundToInt()}%" }

            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Text(
                        text = "正在下载 ${state.release.tagName}",
                        style = MaterialTheme.typography.titleLarge,
                        color = Shike.colors.textPrimary,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (progress != null) {
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = Shike.colors.accentSage,
                                trackColor = Shike.colors.hairline,
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = Shike.colors.accentSage,
                                trackColor = Shike.colors.hairline,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = if (totalLabel.isNotEmpty()) "$downloadedLabel / $totalLabel" else "已下载 $downloadedLabel",
                                style = MaterialTheme.typography.labelMedium,
                                color = Shike.colors.textSecondary,
                            )
                            if (percentLabel != null) {
                                Text(
                                    text = percentLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Shike.colors.accentSage,
                                )
                            }
                        }
                        Text(
                            text = "下载通道：${state.activeChannelLabel} · 完成后将自动做 SHA-256 校验并进入系统安装。",
                            style = MaterialTheme.typography.labelSmall,
                            color = Shike.colors.textTertiary,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = onCancelDownload) {
                        Text("取消下载", color = Shike.colors.textSecondary)
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("后台继续", color = Shike.colors.accentSage)
                    }
                },
            )
        }

        is AppUpdateState.Verifying -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Text(
                        text = "正在校验安装包",
                        style = MaterialTheme.typography.titleLarge,
                        color = Shike.colors.textPrimary,
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Shike.colors.accentSage,
                            trackColor = Shike.colors.hairline,
                        )
                        Text(
                            text = "正在核对 ${state.release.apkAssetName} 的 SHA-256 摘要与签名兼容性…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = onDismiss) {
                        Text("后台继续", color = Shike.colors.textSecondary)
                    }
                },
            )
        }

        is AppUpdateState.ReadyToInstall -> {
            val conflictWarning = state.signatureConflictWarning
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                conflictWarning != null -> Icons.Outlined.WarningAmber
                                !canInstallPackages -> Icons.Outlined.Security
                                else -> Icons.Outlined.VerifiedUser
                            },
                            contentDescription = null,
                            tint = if (conflictWarning != null || !canInstallPackages) {
                                Shike.colors.accentAmber
                            } else {
                                Shike.colors.accentSage
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = when {
                                conflictWarning != null -> "检测到签名不一致"
                                !canInstallPackages -> "需要开启安装权限"
                                else -> "安装包已就绪"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = Shike.colors.textPrimary,
                        )
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            QuietTagPill(
                                text = state.release.tagName,
                                accentColor = Shike.colors.accentSage,
                                softColor = Shike.colors.accentSageSoft,
                            )
                            if (state.sha256Verified) {
                                QuietTagPill(
                                    text = "SHA-256 已校验",
                                    accentColor = Shike.colors.accentSage,
                                    softColor = Shike.colors.accentSageSoft,
                                )
                            }
                        }

                        when {
                            conflictWarning != null -> {
                                PaperCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = Shike.colors.accentAmberSoft,
                                    borderColor = Shike.colors.accentAmber.copy(alpha = 0.35f),
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Text(
                                        text = conflictWarning,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Shike.colors.textPrimary,
                                    )
                                }
                            }

                            !canInstallPackages -> {
                                PaperCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    containerColor = Shike.colors.accentAmberSoft,
                                    borderColor = Shike.colors.accentAmber.copy(alpha = 0.3f),
                                    contentPadding = PaddingValues(12.dp),
                                ) {
                                    Text(
                                        text = "首次在拾刻内部安装更新，需要先在系统设置中开启「允许安装未知应用」权限。开启后返回拾刻即可立即安装。",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Shike.colors.textPrimary,
                                    )
                                }
                            }

                            else -> {
                                Text(
                                    text = "已完成下载与完整性校验。点击「立即安装」进入系统安装界面，将直接覆盖升级并保留你全部的本地日记与密匣数据。",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Shike.colors.textSecondary,
                                )
                            }
                        }
                    }
                },
                dismissButton = {
                    if (conflictWarning != null) {
                        TextButton(onClick = { openReleasePage(context, state.release.releasePageUrl) }) {
                            Text("前往发布页", color = Shike.colors.textSecondary)
                        }
                    } else {
                        TextButton(onClick = onDismiss) {
                            Text("稍后", color = Shike.colors.textSecondary)
                        }
                    }
                },
                confirmButton = {
                    when {
                        conflictWarning != null -> {
                            TextButton(onClick = onDismiss) {
                                Text("知道了", color = Shike.colors.accentAmber)
                            }
                        }

                        !canInstallPackages -> {
                            Button(
                                onClick = { onRequestInstallPermission(state.apkFile) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Shike.colors.accentAmber,
                                    contentColor = Shike.colors.canvas,
                                ),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text("去开启权限")
                            }
                        }

                        else -> {
                            Button(
                                onClick = { onInstallApk(state.apkFile) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Shike.colors.accentSage,
                                    contentColor = Shike.colors.canvas,
                                ),
                                shape = RoundedCornerShape(20.dp),
                            ) {
                                Text("立即安装")
                            }
                        }
                    }
                },
            )
        }

        is AppUpdateState.Error -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = Shike.colors.surfaceElevated,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = Shike.colors.accentAmber,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("更新受阻", style = MaterialTheme.typography.titleLarge, color = Shike.colors.textPrimary)
                    }
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Shike.colors.textSecondary,
                        )
                        TextButton(
                            onClick = { openReleasePage(context, state.releasePageUrl) },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.OpenInNew, null, modifier = Modifier.size(14.dp), tint = Shike.colors.accentSage)
                            Spacer(Modifier.width(4.dp))
                            Text("打开 GitHub Releases 发布页", style = MaterialTheme.typography.labelMedium, color = Shike.colors.accentSage)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text("关闭", color = Shike.colors.textSecondary)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (state.release != null) {
                                onStartDownload(state.release)
                            } else {
                                onRetryCheck()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Shike.colors.accentSage,
                            contentColor = Shike.colors.canvas,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Text("重试")
                    }
                },
            )
        }
    }
}

@Composable
private fun DebugBuildNoticeCard() {
    PaperCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = Shike.colors.accentAmberSoft,
        borderColor = Shike.colors.accentAmber.copy(alpha = 0.25f),
        contentPadding = PaddingValues(10.dp),
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = Shike.colors.accentAmber,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "当前为 Debug 测试签名包，与 GitHub 正式 Release 包签名不同；首次切换正式版需先导出备份、卸载旧版再安装，之后即可无缝覆盖更新。",
                style = MaterialTheme.typography.labelSmall,
                color = Shike.colors.textSecondary,
            )
        }
    }
}

fun openReleasePage(context: Context, url: String) {
    runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "未能打开浏览器，请手动访问 GitHub Releases", Toast.LENGTH_SHORT).show()
    }
}
