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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger

sealed interface UpdateCheckResult {
    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releasePageUrl: String,
        val sourceLabel: String,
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

    /**
     * Multi-channel release check that avoids GitHub REST API rate limits (60 req/hr)
     * and automatically accelerates via verified China-accessible mirrors when direct
     * GitHub access is blocked or slow.
     */
    suspend fun checkLatestRelease(): Result<UpdateCheckResult> = withContext(Dispatchers.IO) {
        try {
            // Wave 1: race zero-rate-limit manifest (direct + top mirrors) and official API
            val wave1Candidates = listOf(
                CheckCandidate("镜像加速 (gh-proxy.com)", MIRROR_PREFIXES[0]) {
                    fetchManifest(MIRROR_PREFIXES[0] + LATEST_MANIFEST_URL, "镜像加速 (gh-proxy.com)", MIRROR_PREFIXES[0])
                },
                CheckCandidate("镜像加速 (gh-proxy.org)", MIRROR_PREFIXES[1]) {
                    fetchManifest(MIRROR_PREFIXES[1] + LATEST_MANIFEST_URL, "镜像加速 (gh-proxy.org)", MIRROR_PREFIXES[1])
                },
                CheckCandidate("GitHub 直连", null) {
                    fetchManifest(LATEST_MANIFEST_URL, "GitHub 直连", null)
                },
                CheckCandidate("GitHub API", null) {
                    fetchGitHubApiLatest()
                },
            )

            val wave1Release = raceForFirstRelease(wave1Candidates)

            // Wave 2: fallback to backup mirrors + zero-rate-limit Releases Atom feed
            val release = wave1Release ?: raceForFirstRelease(
                listOf(
                    CheckCandidate("镜像加速 (gh-proxy.com Atom)", MIRROR_PREFIXES[0]) {
                        fetchAtomFeed(MIRROR_PREFIXES[0] + RELEASES_ATOM_URL, "镜像加速 (gh-proxy.com)", MIRROR_PREFIXES[0])
                    },
                    CheckCandidate("镜像加速 (gh-proxy.org Atom)", MIRROR_PREFIXES[1]) {
                        fetchAtomFeed(MIRROR_PREFIXES[1] + RELEASES_ATOM_URL, "镜像加速 (gh-proxy.org)", MIRROR_PREFIXES[1])
                    },
                    CheckCandidate("镜像加速 (hk.gh-proxy.com)", MIRROR_PREFIXES[2]) {
                        fetchManifest(MIRROR_PREFIXES[2] + LATEST_MANIFEST_URL, "镜像加速 (hk.gh-proxy.com)", MIRROR_PREFIXES[2])
                            ?: fetchAtomFeed(MIRROR_PREFIXES[2] + RELEASES_ATOM_URL, "镜像加速 (hk.gh-proxy.com)", MIRROR_PREFIXES[2])
                    },
                    CheckCandidate("镜像加速 (gh.llkk.cc)", MIRROR_PREFIXES[3]) {
                        fetchManifest(MIRROR_PREFIXES[3] + LATEST_MANIFEST_URL, "镜像加速 (gh.llkk.cc)", MIRROR_PREFIXES[3])
                            ?: fetchAtomFeed(MIRROR_PREFIXES[3] + RELEASES_ATOM_URL, "镜像加速 (gh.llkk.cc)", MIRROR_PREFIXES[3])
                    },
                    CheckCandidate("GitHub Atom", null) {
                        fetchAtomFeed(RELEASES_ATOM_URL, "GitHub 直连", null)
                    },
                ),
            ) ?: return@withContext Result.failure(
                UserFacingUpdateException("已尝试 GitHub 直连与多条国内镜像加速通道，均暂不可达。请检查手机网络连接后重试，或点击下方打开发布页。"),
            )

            val checkResult = if (!GitHubReleaseParser.isNewerVersion(currentVersionName, release.versionName)) {
                cleanupUpdatesDir(keepFileName = null)
                UpdateCheckResult.UpToDate(
                    currentVersion = currentVersionName,
                    latestVersion = release.versionName,
                    releasePageUrl = release.releasePageUrl,
                    sourceLabel = release.sourceLabel,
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
            Result.success(checkResult)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Throwable) {
            val msg = if (err is UserFacingUpdateException && !err.message.isNullOrBlank()) {
                err.message!!
            } else {
                "检查更新失败，请检查网络连接后重试"
            }
            Result.failure(UserFacingUpdateException(msg, err))
        }
    }

    suspend fun downloadAndVerifyApk(
        release: ReleaseUpdateInfo,
        onProgress: (downloadedBytes: Long, totalBytes: Long, channelLabel: String) -> Unit,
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

            val expectedSha256 = release.expectedSha256
                ?: fetchExpectedSha256BestEffort(release.sha256DownloadUrl, release.preferredMirrorPrefix)

            // Reuse an already-downloaded APK if it passes integrity verification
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

            val downloadCandidates = buildOrderedDownloadCandidates(
                directUrl = release.apkDownloadUrl,
                preferredMirrorPrefix = release.preferredMirrorPrefix,
            )

            var computedSha256: String? = null
            var lastError: Throwable? = null

            for ((channelLabel, candidateUrl) in downloadCandidates) {
                currentCoroutineContext().ensureActive()
                if (partFile.exists()) partFile.delete()

                try {
                    computedSha256 = streamDownloadToPartFile(
                        url = candidateUrl,
                        partFile = partFile,
                        fallbackTotalBytes = release.apkSizeBytes,
                        channelLabel = channelLabel,
                        onProgress = onProgress,
                    )
                    break
                } catch (ce: CancellationException) {
                    partFile.delete()
                    throw ce
                } catch (err: Throwable) {
                    partFile.delete()
                    lastError = err
                }
            }

            val finalSha = computedSha256
                ?: throw UserFacingUpdateException(
                    "所有下载线路均失败，请检查网络后重试或前往发布页手动下载",
                    lastError,
                )

            currentCoroutineContext().ensureActive()
            onVerifying()

            if (expectedSha256 != null && !finalSha.equals(expectedSha256, ignoreCase = true)) {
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

    private suspend fun raceForFirstRelease(candidates: List<CheckCandidate>): ReleaseUpdateInfo? {
        if (candidates.isEmpty()) return null
        val winner = CompletableDeferred<ReleaseUpdateInfo?>()
        val remaining = AtomicInteger(candidates.size)
        val raceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        candidates.forEach { candidate ->
            raceScope.launch {
                val result = runCatching { candidate.fetch() }.getOrNull()
                if (result != null) {
                    winner.complete(result)
                } else if (remaining.decrementAndGet() == 0) {
                    winner.complete(null)
                }
            }
        }

        return try {
            winner.await()
        } finally {
            raceScope.cancel()
        }
    }

    private fun fetchManifest(
        url: String,
        sourceLabel: String,
        mirrorPrefix: String?,
    ): ReleaseUpdateInfo? {
        val conn = openConnectionFollowingRedirects(
            url = url,
            headers = mapOf(
                "Accept" to "application/json",
                "User-Agent" to userAgent(),
            ),
            connectTimeoutMs = 6_000,
            readTimeoutMs = 8_000,
        )
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            GitHubReleaseParser.parseUpdateManifest(
                json = body,
                sourceLabel = sourceLabel,
                preferredMirrorPrefix = mirrorPrefix,
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchGitHubApiLatest(): ReleaseUpdateInfo? {
        val conn = openConnectionFollowingRedirects(
            url = LATEST_RELEASE_API_URL,
            headers = mapOf(
                "Accept" to "application/vnd.github+json",
                "X-GitHub-Api-Version" to "2022-11-28",
                "User-Agent" to userAgent(),
            ),
            connectTimeoutMs = 6_000,
            readTimeoutMs = 8_000,
        )
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            GitHubReleaseParser.parseLatestRelease(
                json = body,
                sourceLabel = "GitHub 直连",
                preferredMirrorPrefix = null,
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun fetchAtomFeed(
        url: String,
        sourceLabel: String,
        mirrorPrefix: String?,
    ): ReleaseUpdateInfo? {
        val conn = openConnectionFollowingRedirects(
            url = url,
            headers = mapOf(
                "Accept" to "application/atom+xml, application/xml, text/xml",
                "User-Agent" to userAgent(),
            ),
            connectTimeoutMs = 6_000,
            readTimeoutMs = 8_000,
        )
        return try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            GitHubReleaseParser.parseReleasesAtomFeed(
                xml = body,
                sourceLabel = sourceLabel,
                preferredMirrorPrefix = mirrorPrefix,
            )
        } finally {
            conn.disconnect()
        }
    }

    private suspend fun streamDownloadToPartFile(
        url: String,
        partFile: File,
        fallbackTotalBytes: Long,
        channelLabel: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long, channelLabel: String) -> Unit,
    ): String {
        val connection = openConnectionFollowingRedirects(
            url = url,
            headers = mapOf("User-Agent" to userAgent()),
            connectTimeoutMs = 10_000,
            readTimeoutMs = 25_000,
        )
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("HTTP $code")
            }

            val contentLength = connection.contentLengthLong
                .takeIf { it > 0L }
                ?: fallbackTotalBytes
            var downloaded = 0L
            var lastEmitTime = 0L
            val digest = MessageDigest.getInstance("SHA-256")
            val buffer = ByteArray(16 * 1024)

            onProgress(0L, contentLength, channelLabel)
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
                            onProgress(downloaded, contentLength, channelLabel)
                        }
                    }
                    output.flush()
                }
            }
            if (downloaded <= 0L) {
                throw IOException("下载内容为空")
            }
            onProgress(downloaded, contentLength, channelLabel)
            return digest.digest().toHexLower()
        } finally {
            connection.disconnect()
        }
    }

    private fun buildOrderedDownloadCandidates(
        directUrl: String,
        preferredMirrorPrefix: String?,
    ): List<Pair<String, String>> {
        val list = mutableListOf<Pair<String, String>>()
        val seen = HashSet<String>()

        fun addCandidate(label: String, url: String) {
            if (seen.add(url)) {
                list.add(label to url)
            }
        }

        if (preferredMirrorPrefix != null) {
            addCandidate(mirrorLabel(preferredMirrorPrefix), preferredMirrorPrefix + directUrl)
            MIRROR_PREFIXES.forEach { prefix ->
                addCandidate(mirrorLabel(prefix), prefix + directUrl)
            }
            addCandidate("GitHub 直连", directUrl)
        } else {
            addCandidate("GitHub 直连", directUrl)
            MIRROR_PREFIXES.forEach { prefix ->
                addCandidate(mirrorLabel(prefix), prefix + directUrl)
            }
        }
        return list
    }

    private fun mirrorLabel(prefix: String): String {
        val host = runCatching { URL(prefix).host }.getOrNull().orEmpty()
        return if (host.isNotBlank()) "镜像加速 ($host)" else "镜像加速"
    }

    private fun fetchExpectedSha256BestEffort(
        sha256Url: String?,
        preferredMirrorPrefix: String?,
    ): String? {
        if (sha256Url.isNullOrBlank()) return null
        val candidates = buildOrderedDownloadCandidates(sha256Url, preferredMirrorPrefix)
        for ((_, candidateUrl) in candidates.take(3)) {
            val result = runCatching {
                val conn = openConnectionFollowingRedirects(
                    url = candidateUrl,
                    headers = mapOf("User-Agent" to userAgent()),
                    connectTimeoutMs = 6_000,
                    readTimeoutMs = 6_000,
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

    private data class CheckCandidate(
        val label: String,
        val mirrorPrefix: String?,
        val fetch: () -> ReleaseUpdateInfo?,
    )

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
        const val LATEST_MANIFEST_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases/latest/download/update-manifest.json"
        const val RELEASES_ATOM_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases.atom"
        const val RELEASES_PAGE_URL =
            "https://github.com/$REPO_OWNER/$REPO_NAME/releases"
        val MIRROR_PREFIXES: List<String> = listOf(
            "https://gh-proxy.com/",
            "https://gh-proxy.org/",
            "https://hk.gh-proxy.com/",
            "https://gh.llkk.cc/",
        )
        private const val UPDATES_DIR_NAME = "updates"
        private const val APK_MIME_TYPE = "application/vnd.android.package-archive"
    }
}
