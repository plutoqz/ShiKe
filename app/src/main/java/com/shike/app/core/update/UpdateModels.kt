package com.shike.app.core.update

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.File
import java.util.Locale

/**
 * SemVer 2.0.0 compatible version model supporting optional leading 'v' and pre-release tags.
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val extraNumbers: List<Int> = emptyList(),
    val preRelease: List<String> = emptyList(),
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)

        val maxExtra = maxOf(extraNumbers.size, other.extraNumbers.size)
        for (i in 0 until maxExtra) {
            val a = extraNumbers.getOrElse(i) { 0 }
            val b = other.extraNumbers.getOrElse(i) { 0 }
            if (a != b) return a.compareTo(b)
        }

        // Stable release has higher precedence than pre-release of the same core version
        if (preRelease.isEmpty() && other.preRelease.isEmpty()) return 0
        if (preRelease.isEmpty()) return 1
        if (other.preRelease.isEmpty()) return -1

        val minPre = minOf(preRelease.size, other.preRelease.size)
        for (i in 0 until minPre) {
            val a = preRelease[i]
            val b = other.preRelease[i]
            if (a == b) continue
            val aNum = a.toLongOrNull()
            val bNum = b.toLongOrNull()
            return when {
                aNum != null && bNum != null -> aNum.compareTo(bNum)
                aNum != null -> -1 // Numeric identifiers always have lower precedence than non-numeric
                bNum != null -> 1
                else -> a.compareTo(b, ignoreCase = true)
            }
        }
        return preRelease.size.compareTo(other.preRelease.size)
    }

    companion object {
        fun parse(raw: String): SemanticVersion? {
            val cleaned = raw.trim()
                .removePrefix("v")
                .removePrefix("V")
                .substringBefore("+") // Strip build metadata
                .trim()
            if (cleaned.isEmpty()) return null

            val corePart = cleaned.substringBefore("-")
            val prePart = cleaned.substringAfter("-", missingDelimiterValue = "")

            val numbers = corePart.split(".")
                .filter { it.isNotEmpty() }
                .map { it.toIntOrNull() ?: return null }
            if (numbers.isEmpty()) return null

            val preIdentifiers = if (prePart.isBlank()) {
                emptyList()
            } else {
                prePart.split(".", "-").filter { it.isNotBlank() }
            }

            return SemanticVersion(
                major = numbers.getOrElse(0) { 0 },
                minor = numbers.getOrElse(1) { 0 },
                patch = numbers.getOrElse(2) { 0 },
                extraNumbers = if (numbers.size > 3) numbers.drop(3) else emptyList(),
                preRelease = preIdentifiers,
            )
        }
    }
}

data class ReleaseUpdateInfo(
    val tagName: String,
    val versionName: String,
    val releaseTitle: String,
    val releaseNotes: String,
    val publishedAt: String,
    val releasePageUrl: String,
    val apkAssetName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long,
    val sha256DownloadUrl: String?,
    val expectedSha256: String? = null,
    val sourceLabel: String = "GitHub 直连",
    val preferredMirrorPrefix: String? = null,
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState

    data class UpToDate(
        val currentVersion: String,
        val latestVersion: String,
        val releasePageUrl: String,
        val sourceLabel: String,
        val checkedAtMillis: Long,
    ) : AppUpdateState

    data class Available(
        val release: ReleaseUpdateInfo,
        val isCached: Boolean = false,
    ) : AppUpdateState

    data class Downloading(
        val release: ReleaseUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val activeChannelLabel: String = release.sourceLabel,
    ) : AppUpdateState {
        val progress: Float?
            get() = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
            } else {
                null
            }
    }

    data class Verifying(
        val release: ReleaseUpdateInfo,
    ) : AppUpdateState

    data class ReadyToInstall(
        val release: ReleaseUpdateInfo,
        val apkFile: File,
        val sha256Verified: Boolean,
        val signatureConflictWarning: String? = null,
    ) : AppUpdateState

    data class Error(
        val message: String,
        val release: ReleaseUpdateInfo? = null,
        val releasePageUrl: String = AppUpdateManager.RELEASES_PAGE_URL,
    ) : AppUpdateState
}

object GitHubReleaseParser {

    private val sha256Regex = Regex("""\b([0-9a-fA-F]{64})\b""")
    private val safeFileNameRegex = Regex("""[^A-Za-z0-9._-]""")
    private val atomEntryRegex = Regex("""<entry\b[^>]*>(.*?)</entry>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val atomTagLinkRegex = Regex("""href=["']https://github\.com/[^"']+/releases/tag/([^"'/?#]+)["']""", RegexOption.IGNORE_CASE)
    private val atomIdTagRegex = Regex("""<id>[^<]*?/([^/<]+)</id>""", RegexOption.IGNORE_CASE)
    private val atomTitleRegex = Regex("""<title\b[^>]*>(.*?)</title>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val atomUpdatedRegex = Regex("""<updated\b[^>]*>(.*?)</updated>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val atomContentRegex = Regex("""<content\b[^>]*>(.*?)</content>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
    private val htmlTagRegex = Regex("""<[^>]+>""")

    /**
     * Parses the official GitHub REST API `/releases/latest` JSON payload.
     */
    fun parseLatestRelease(
        json: String,
        sourceLabel: String = "GitHub 直连",
        preferredMirrorPrefix: String? = null,
    ): ReleaseUpdateInfo? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        if (root.booleanOrFalse("draft")) return null

        val tagName = root.stringOrNull("tag_name")?.trim().orEmpty()
        if (tagName.isEmpty()) return null
        val versionName = tagName.removePrefix("v").removePrefix("V").trim()
        if (versionName.isEmpty()) return null

        val assetsArray = root.getAsJsonArray("assets") ?: return null
        val assets = buildList {
            for (element in assetsArray) {
                if (!element.isJsonObject) continue
                val obj = element.asJsonObject
                val name = obj.stringOrNull("name")?.trim().orEmpty()
                val downloadUrl = obj.stringOrNull("browser_download_url")?.trim().orEmpty()
                val size = obj.longOrZero("size")
                if (name.isNotEmpty() && downloadUrl.startsWith("https://", ignoreCase = true)) {
                    add(ParsedAsset(name = name, downloadUrl = downloadUrl, sizeBytes = size))
                }
            }
        }

        val apkAsset = assets.firstOrNull {
            it.name.endsWith("-release.apk", ignoreCase = true)
        } ?: assets.firstOrNull {
            it.name.endsWith(".apk", ignoreCase = true)
        } ?: return null

        val sha256Asset = assets.firstOrNull {
            it.name.equals("${apkAsset.name}.sha256", ignoreCase = true)
        } ?: assets.firstOrNull {
            it.name.endsWith(".sha256", ignoreCase = true)
        }

        val releaseTitle = root.stringOrNull("name")?.trim()?.takeIf { it.isNotEmpty() }
            ?: "拾刻 Shike $tagName"
        val releaseNotes = root.stringOrNull("body")?.trim().orEmpty()
        val publishedAt = formatPublishedDate(root.stringOrNull("published_at"))
        val releasePageUrl = root.stringOrNull("html_url")?.trim()
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: AppUpdateManager.RELEASES_PAGE_URL

        return ReleaseUpdateInfo(
            tagName = tagName,
            versionName = versionName,
            releaseTitle = releaseTitle,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt,
            releasePageUrl = releasePageUrl,
            apkAssetName = sanitizeAssetFileName(apkAsset.name, tagName),
            apkDownloadUrl = apkAsset.downloadUrl,
            apkSizeBytes = apkAsset.sizeBytes,
            sha256DownloadUrl = sha256Asset?.downloadUrl,
            sourceLabel = sourceLabel,
            preferredMirrorPrefix = preferredMirrorPrefix,
        )
    }

    /**
     * Parses `update-manifest.json` generated by Shike's release workflow (zero API rate limit,
     * directly fetchable via GitHub or mirror acceleration endpoints).
     */
    fun parseUpdateManifest(
        json: String,
        sourceLabel: String = "GitHub 直连",
        preferredMirrorPrefix: String? = null,
    ): ReleaseUpdateInfo? {
        val root = runCatching { JsonParser.parseString(json).asJsonObject }.getOrNull() ?: return null
        val tagName = root.stringOrNull("tagName")?.trim().orEmpty()
        val versionName = root.stringOrNull("versionName")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: tagName.removePrefix("v").removePrefix("V").trim()
        val apkDownloadUrl = root.stringOrNull("apkDownloadUrl")?.trim().orEmpty()
        if (tagName.isEmpty() || versionName.isEmpty() || !apkDownloadUrl.startsWith("https://", ignoreCase = true)) {
            return null
        }

        val rawApkName = root.stringOrNull("apkAssetName")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "Shike-$tagName-release.apk"
        val apkAssetName = sanitizeAssetFileName(rawApkName, tagName)
        val expectedSha256 = root.stringOrNull("apkSha256")?.let { extractSha256Hex(it) }
        val sha256DownloadUrl = root.stringOrNull("sha256DownloadUrl")
            ?.trim()
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: "$apkDownloadUrl.sha256"

        val releaseTitle = root.stringOrNull("releaseTitle")?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "拾刻 Shike $tagName"
        val releaseNotes = root.stringOrNull("releaseNotes")?.trim().orEmpty()
        val publishedAt = formatPublishedDate(root.stringOrNull("publishedAt"))
        val releasePageUrl = root.stringOrNull("releasePageUrl")?.trim()
            ?.takeIf { it.startsWith("https://", ignoreCase = true) }
            ?: "https://github.com/${AppUpdateManager.REPO_OWNER}/${AppUpdateManager.REPO_NAME}/releases/tag/$tagName"

        return ReleaseUpdateInfo(
            tagName = tagName,
            versionName = versionName,
            releaseTitle = releaseTitle,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt,
            releasePageUrl = releasePageUrl,
            apkAssetName = apkAssetName,
            apkDownloadUrl = apkDownloadUrl,
            apkSizeBytes = root.longOrZero("apkSizeBytes"),
            sha256DownloadUrl = sha256DownloadUrl,
            expectedSha256 = expectedSha256,
            sourceLabel = sourceLabel,
            preferredMirrorPrefix = preferredMirrorPrefix,
        )
    }

    /**
     * Parses GitHub's `releases.atom` feed (zero API rate limit, works via both direct GitHub
     * and mirror proxies even for older releases that predate `update-manifest.json`).
     */
    fun parseReleasesAtomFeed(
        xml: String,
        repoOwner: String = AppUpdateManager.REPO_OWNER,
        repoName: String = AppUpdateManager.REPO_NAME,
        sourceLabel: String = "GitHub Atom",
        preferredMirrorPrefix: String? = null,
    ): ReleaseUpdateInfo? {
        val entryBlock = atomEntryRegex.find(xml)?.groupValues?.getOrNull(1) ?: return null
        val tagName = (atomTagLinkRegex.find(entryBlock)?.groupValues?.getOrNull(1)
            ?: atomIdTagRegex.find(entryBlock)?.groupValues?.getOrNull(1))
            ?.trim()
            .orEmpty()
        if (tagName.isEmpty()) return null
        val versionName = tagName.removePrefix("v").removePrefix("V").trim()
        if (versionName.isEmpty() || SemanticVersion.parse(versionName) == null) return null

        val rawTitle = atomTitleRegex.find(entryBlock)?.groupValues?.getOrNull(1)?.let(::unescapeXml)?.trim()
        val releaseTitle = rawTitle?.takeIf { it.isNotEmpty() } ?: "拾刻 Shike $tagName"
        val publishedAt = formatPublishedDate(
            atomUpdatedRegex.find(entryBlock)?.groupValues?.getOrNull(1)?.trim(),
        )
        val rawContent = atomContentRegex.find(entryBlock)?.groupValues?.getOrNull(1).orEmpty()
        val releaseNotes = cleanAtomHtmlToText(rawContent)

        val apkAssetName = sanitizeAssetFileName("Shike-$tagName-release.apk", tagName)
        val baseDownload = "https://github.com/$repoOwner/$repoName/releases/download/$tagName/$apkAssetName"
        val releasePageUrl = "https://github.com/$repoOwner/$repoName/releases/tag/$tagName"

        return ReleaseUpdateInfo(
            tagName = tagName,
            versionName = versionName,
            releaseTitle = releaseTitle,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt,
            releasePageUrl = releasePageUrl,
            apkAssetName = apkAssetName,
            apkDownloadUrl = baseDownload,
            apkSizeBytes = 0L,
            sha256DownloadUrl = "$baseDownload.sha256",
            sourceLabel = sourceLabel,
            preferredMirrorPrefix = preferredMirrorPrefix,
        )
    }

    fun isNewerVersion(currentVersionName: String, remoteVersionName: String): Boolean {
        val current = SemanticVersion.parse(currentVersionName)
        val remote = SemanticVersion.parse(remoteVersionName)
        if (current != null && remote != null) {
            return remote > current
        }
        return currentVersionName.trim().removePrefix("v").removePrefix("V") !=
            remoteVersionName.trim().removePrefix("v").removePrefix("V")
    }

    fun extractSha256Hex(rawText: String): String? {
        return sha256Regex.find(rawText)?.groupValues?.getOrNull(1)?.lowercase(Locale.US)
    }

    fun sanitizeAssetFileName(rawName: String, fallbackTag: String): String {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\')
        val sanitized = safeFileNameRegex.replace(base, "_").trim('.')
        return when {
            sanitized.endsWith(".apk", ignoreCase = true) && sanitized.length > 4 -> sanitized
            else -> "Shike-${safeFileNameRegex.replace(fallbackTag, "_")}.apk"
        }
    }

    fun formatPublishedDate(isoTimestamp: String?): String {
        val raw = isoTimestamp?.trim().orEmpty()
        return if (raw.length >= 10 && raw[4] == '-' && raw[7] == '-') {
            raw.substring(0, 10)
        } else {
            raw
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        return when {
            bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            bytes >= 1024L -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
            else -> "$bytes B"
        }
    }

    private fun cleanAtomHtmlToText(rawContent: String): String {
        if (rawContent.isBlank()) return ""
        val decoded = unescapeXml(rawContent)
            .replace(Regex("""</(p|li|div|h[1-6])>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE), "\n")
            .replace(Regex("""<li\b[^>]*>""", RegexOption.IGNORE_CASE), "• ")
        return htmlTagRegex.replace(decoded, "")
            .replace(Regex("""\n{3,}"""), "\n\n")
            .trim()
    }

    private fun unescapeXml(input: String): String = input
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")
        .replace("&amp;", "&")

    private data class ParsedAsset(
        val name: String,
        val downloadUrl: String,
        val sizeBytes: Long,
    )

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull) return null
        return runCatching { el.asString }.getOrNull()
    }

    private fun JsonObject.booleanOrFalse(key: String): Boolean {
        val el = get(key) ?: return false
        if (el.isJsonNull) return false
        return runCatching { el.asBoolean }.getOrDefault(false)
    }

    private fun JsonObject.longOrZero(key: String): Long {
        val el = get(key) ?: return 0L
        if (el.isJsonNull) return 0L
        return runCatching { el.asLong }.getOrDefault(0L)
    }
}
