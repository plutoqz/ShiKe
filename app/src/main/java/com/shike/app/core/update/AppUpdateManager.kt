package com.shike.app.core.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.core.content.FileProvider
import com.shike.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releasePageUrl: String,
    ) : UpdateCheckResult

    data class UpdateAvailable(
        val release: ReleaseUpdateInfo,
        val cachedApkReady: Boolean,
    ) : UpdateCheckResult
}

data class VerifiedApk(
    val file: File,
    val sha256Verified: Boolean,
    val signatureConflictWarning: String?,
)

class AppUpdateManager(
    private val context: Context,
) {

    private val updatesDir: File
        get() = File(context.cacheDir, UPDATES_DIR_NAME)

    val currentVersionName: String
        get() = BuildConfig.VERSION_NAME

    val currentVersionCode: Int
        get() = BuildConfig.VERSION_CODE

    val isDebugBuild: Boolean
        get() = BuildConfig.DEBUG

    suspend fun checkLatestRelease(): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        runCatching {
            val connection = openConnectionFollowingRedirects(
                url = LATEST_RELEASE_API_URL,
                headers = mapOf(
                    "Accept" to "application/vnd.github+json",
                    "X-GitHub-Api-Version" to "2022-11-28",
                    "User-Agent" to userAgent(),
                ),
                connectTimeoutMs = 12_000,
                readTimeoutMs = 15_000,
            )
            try {
                when (val code = connection.responseCode) {
                    in 200..299 -> {
                        val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                        val release = GitHubReleaseParser.parseLatestRelease(body)
                            ?: throw UserFacingUpdateException("未在最新 GitHub Release 中找到可用的 Android 安装包")

                        if (!GitHubReleaseParser.isNewerVersion(currentVersionName, release.versionName)) {
                            cleanupUpdatesDir(keepFileName = null)
                            UpdateCheckResult.UpToDate(
                                currentVersion = currentVersionName,
                                latestVersion = release.versionName,
                                releasePageUrl = release.releasePageUrl,
                            )
                        } else {
                            val cachedFile = File(updatesDir, release.apkAssetName)
                            val hasCached = cachedFile.isFile &&
                                cachedFile.length() > 0L &&
                                (release.apkSizeBytes <= 0L || cachedFile.length() == release.apkSizeBytes)
                            UpdateCheckResult.UpdateAvailable(
                                release = release,
                                cachedApkReady = hasCached,
                            )
                        }
                    }

                    404 -> throw UserFacingUpdateException("仓库暂未发布正式版本")
                    403, 429 -> throw UserFacingUpdateException("GitHub 接口访问次数受限，请稍后再试或前往发布页手动下载")
                    else -> throw UserFacingUpdateException("检查更新失败（HTTP $code），请稍后重试")
                }
            } finally {
                connection.disconnect()
            }
        }.recoverCatching { err ->
            if (err is CancellationException) throw err
            if (err is UserFacingUpdateException) throw err
            throw UserFacingUpdateException("网络连接失败，请检查网络或代理后重试", err)
        }
    }

    suspend fun downloadAndVerifyApk(
        release: ReleaseUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit,
        onVerifying: () -> Unit,
    ): Result<VerifiedApk> = withContext(Dispatchers.IO) {
        val dir = updatesDir
        if (!dir.exists() && !dir.mkdirs()) {
            return@withContext Result.failure(UserFacingUpdateException("无法创建应用内更新缓存目录"))
        }

        val targetFile = File(dir, release.apkAssetName)
        val partFile = File(dir, "${release.apkAssetName}.part")

        try {
            cleanupUpdatesDir(keepFileName = release.apkAssetName)

            val expectedSha256 = fetchExpectedSha256BestEffort(release.sha256DownloadUrl)

            // Reuse an already-downloaded APK if it passes verification
            if (targetFile.isFile && targetFile.length() > 0L) {
                onVerifying()
                val cachedShaMatch = if (expectedSha256 != null) {
                    computeFileSha256(targetFile).equals(expectedSha256, ignoreCase = true)
                } else {
                    release.apkSizeBytes <= 0L || targetFile.length() == release.apkSizeBytes
                }
                if (cachedShaMatch) {
                    val inspection = runCatching { inspectApkArchive(targetFile) }.getOrNull()
                    if (inspection != null) {
                        return@withContext Result.success(
                            VerifiedApk(
                                file = targetFile,
                                sha256Verified = expectedSha256 != null,
                                signatureConflictWarning = inspection.signatureConflictWarning,
                            ),
                        )
                    }
                }
                targetFile.delete()
            }

            if (partFile.exists()) {
                partFile.delete()
            }

            val connection = openConnectionFollowingRedirects(
                url = release.apkDownloadUrl,
                headers = mapOf("User-Agent" to userAgent()),
                connectTimeoutMs = 15_000,
                readTimeoutMs = 30_000,
            )

            val computedSha256 = try {
                val code = connection.responseCode
                if (code !in 200..299) {
                    throw UserFacingUpdateException("安装包下载失败（HTTP $code），请重试或前往发布页下载")
                }

                val contentLength = connection.contentLengthLong
                    .takeIf { it > 0L }
                    ?: release.apkSizeBytes
                var downloaded = 0L
                var lastEmitTime = 0L
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(16 * 1024)

                onProgress(0L, contentLength)
                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read == 0) continue
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read

                            val now = SystemClock.elapsedRealtime()
                            if (now - lastEmitTime >= 80L || (contentLength > 0L && downloaded >= contentLength)) {
                                lastEmitTime = now
                                onProgress(downloaded, contentLength)
                            }
                        }
                        output.flush()
                    }
                }
                onProgress(downloaded, contentLength)
                digest.digest().toHexLower()
            } finally {
                connection.disconnect()
            }

            currentCoroutineContext().ensureActive()
            onVerifying()

            if (expectedSha256 != null && !computedSha256.equals(expectedSha256, ignoreCase = true)) {
                partFile.delete()
                throw UserFacingUpdateException("安装包 SHA-256 校验未通过，文件可能损坏，请重新下载")
            }

            val inspection = inspectApkArchive(partFile)

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!partFile.renameTo(targetFile)) {
                partFile.copyTo(targetFile, overwrite = true)
                partFile.delete()
            }

            Result.success(
                VerifiedApk(
                    file = targetFile,
                    sha256Verified = expectedSha256 != null,
                    signatureConflictWarning = inspection.signatureConflictWarning,
                ),
            )
        } catch (ce: CancellationException) {
            partFile.delete()
            throw ce
        } catch (err: Throwable) {
            partFile.delete()
            val message = if (err is UserFacingUpdateException && !err.message.isNullOrBlank()) {
                err.message!!
            } else {
                "下载中断或网络异常，请重试或前往发布页手动下载"
            }
            Result.failure(UserFacingUpdateException(message, err))
        }
    }

    fun canRequestPackageInstalls(): Boolean {
        return context.packageManager.canRequestPackageInstalls()
    }

    fun buildUnknownSourcesSettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}"),
        )
    }

    fun launchApkInstaller(apkFile: File): Result<Unit> {
        return runCatching {
            if (!apkFile.isFile || apkFile.length() <= 0L) {
                throw IOException("安装包文件不存在，请重新下载")
            }
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, APK_MIME_TYPE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
        }
    }

    private fun fetchExpectedSha256BestEffort(sha256Url: String?): String? {
        if (sha256Url.isNullOrBlank()) return null
        repeat(2) {
            val result = runCatching {
                val conn = openConnectionFollowingRedirects(
                    url = sha256Url,
                    headers = mapOf("User-Agent" to userAgent()),
                    connectTimeoutMs = 8_000,
                    readTimeoutMs = 8_000,
                )
                try {
                    if (conn.responseCode !in 200..299) return@runCatching null
                    val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    GitHubReleaseParser.extractSha256Hex(raw)
                } finally {
                    conn.disconnect()
                }
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun inspectApkArchive(apkFile: File): ApkInspectionResult {
        val pm = context.packageManager
        val archiveInfo = getPackageArchiveInfoCompat(pm, apkFile.absolutePath)
            ?: throw UserFacingUpdateException("下载的安装包不完整或无法解析，请重新下载")

        if (archiveInfo.packageName != context.packageName) {
            throw UserFacingUpdateException("安装包标识不匹配（${archiveInfo.packageName}），已阻止安装")
        }

        val installedCerts = getInstalledSigningDigests(pm)
        val archiveCerts = extractSigningDigests(archiveInfo)
        val conflictWarning = if (
            installedCerts.isNotEmpty() &&
            archiveCerts.isNotEmpty() &&
            installedCerts.intersect(archiveCerts).isEmpty()
        ) {
            if (isDebugBuild) {
                "当前运行的是测试签名版（Debug），与正式版（Release）签名证书不同，系统会拒绝直接覆盖安装。请先在「拾光 → 回望」导出 .zip 备份（如有密匣请同时备份 .shikevault），卸载当前测试版后再安装正式包。"
            } else {
                "当前已安装版本的签名证书与新安装包不一致，直接覆盖安装会提示应用冲突。请先在「拾光 → 回望」完成数据备份，卸载旧版后再安装新版本。"
            }
        } else {
            null
        }

        return ApkInspectionResult(signatureConflictWarning = conflictWarning)
    }

    private fun getPackageArchiveInfoCompat(pm: PackageManager, apkPath: String): PackageInfo? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageArchiveInfo(
                apkPath,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNING_CERTIFICATES)
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageArchiveInfo(apkPath, PackageManager.GET_SIGNATURES)
        }
    }

    private fun getInstalledSigningDigests(pm: PackageManager): Set<String> {
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
        }.getOrNull() ?: return emptySet()
        return extractSigningDigests(info)
    }

    private fun extractSigningDigests(info: PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = info.signingInfo
            when {
                signingInfo == null -> emptyArray()
                signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners ?: emptyArray()
                else -> signingInfo.signingCertificateHistory ?: emptyArray()
            }
        } else {
            @Suppress("DEPRECATION")
            info.signatures ?: emptyArray()
        }
        return signatures.mapNotNull { sig ->
            runCatching {
                MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).toHexLower()
            }.getOrNull()
        }.toSet()
    }

    private fun openConnectionFollowingRedirects(
        url: String,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        maxRedirects: Int = 8,
    ): HttpURLConnection {
        var currentUrl = url
        var currentHeaders = headers
        repeat(maxRedirects + 1) {
            val parsed = URL(currentUrl)
            if (!parsed.protocol.equals("https", ignoreCase = true) &&
                !parsed.protocol.equals("http", ignoreCase = true)
            ) {
                throw UserFacingUpdateException("不支持的下载地址协议：${parsed.protocol}")
            }
            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                requestMethod = "GET"
                currentHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code in setOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw UserFacingUpdateException("重定向响应缺少目标地址")
                }
                val nextUrl = URL(parsed, location)
                // Drop GitHub-API-specific headers when redirecting to CDN/object storage
                if (!nextUrl.host.equals(parsed.host, ignoreCase = true)) {
                    currentHeaders = currentHeaders.filterKeys { it.equals("User-Agent", ignoreCase = true) }
                }
                currentUrl = nextUrl.toString()
            } else {
                return conn
            }
        }
        throw UserFacingUpdateException("重定向次数过多，请前往发布页手动下载")
    }

    private fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexLower()
    }

    private fun cleanupUpdatesDir(keepFileName: String?) {
        val dir = updatesDir
        if (!dir.isDirectory) return
        dir.listFiles()?.forEach { file ->
            if (keepFileName == null || file.name != keepFileName) {
                file.delete()
            }
        }
    }

    private fun userAgent(): String = "Shike/$currentVersionName (Android ${Build.VERSION.RELEASE})"

    private fun ByteArray.toHexLower(): String =
        joinToString("") { b -> String.format(Locale.US, "%02x", b) }

    private data class ApkInspectionResult(
        val signatureConflictWarning: String?,
    )

    private class UserFacingUpdateException(
        message: String,
        cause: Throwable? = null,
    ) : IOException(message, cause)

    companion object {
        const val REPO_OWNER = "plutoqz"
        const val REPO_NAME = "ShiKe"
        const val LATEST_RELEASE_API_URL =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val RELEASES_PAGE_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
