package com.shike.app.core.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubReleaseParserTest {

    @Test
    fun comparesSemanticVersionsNumericallyAndHandlesPrerelease() {
        assertTrue(GitHubReleaseParser.isNewerVersion("0.2.0", "0.2.1"))
        assertTrue(GitHubReleaseParser.isNewerVersion("0.2.0", "v0.10.0"))
        assertTrue(GitHubReleaseParser.isNewerVersion("0.2.0", "1.0"))
        assertTrue(GitHubReleaseParser.isNewerVersion("0.3.0-beta.1", "0.3.0"))
        assertTrue(GitHubReleaseParser.isNewerVersion("0.3.0-alpha.1", "0.3.0-beta.1"))
        assertTrue(GitHubReleaseParser.isNewerVersion("0.2.0-debug", "0.2.0"))

        assertFalse(GitHubReleaseParser.isNewerVersion("0.2.0", "v0.2.0"))
        assertFalse(GitHubReleaseParser.isNewerVersion("0.3.0", "0.2.9"))
        assertFalse(GitHubReleaseParser.isNewerVersion("0.3.0", "0.3.0-rc.1"))
        assertFalse(GitHubReleaseParser.isNewerVersion("1.2.0", "1.2"))
    }

    @Test
    fun parsesGitHubReleaseAndPrefersReleaseApkWithMatchingSha256() {
        val json = """
            {
              "tag_name": "v0.3.0",
              "name": "拾刻 Shike v0.3.0",
              "draft": false,
              "prerelease": false,
              "published_at": "2026-12-28T08:15:00Z",
              "html_url": "https://github.com/plutoqz/ShiKe/releases/tag/v0.3.0",
              "body": "## 更新内容\n- 新增应用内检查更新与下载安装",
              "assets": [
                {
                  "name": "app-universal.apk",
                  "size": 22000000,
                  "browser_download_url": "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/app-universal.apk"
                },
                {
                  "name": "Shike-v0.3.0-release.apk",
                  "size": 24126448,
                  "browser_download_url": "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/Shike-v0.3.0-release.apk"
                },
                {
                  "name": "Shike-v0.3.0-release.apk.sha256",
                  "size": 91,
                  "browser_download_url": "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/Shike-v0.3.0-release.apk.sha256"
                }
              ]
            }
        """.trimIndent()

        val release = GitHubReleaseParser.parseLatestRelease(json)
        assertNotNull(release)
        requireNotNull(release)

        assertEquals("v0.3.0", release.tagName)
        assertEquals("0.3.0", release.versionName)
        assertEquals("拾刻 Shike v0.3.0", release.releaseTitle)
        assertEquals("2026-12-28", release.publishedAt)
        assertEquals("Shike-v0.3.0-release.apk", release.apkAssetName)
        assertEquals(24126448L, release.apkSizeBytes)
        assertEquals(
            "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/Shike-v0.3.0-release.apk",
            release.apkDownloadUrl,
        )
        assertEquals(
            "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/Shike-v0.3.0-release.apk.sha256",
            release.sha256DownloadUrl,
        )
        assertTrue(release.releaseNotes.contains("应用内检查更新"))
    }

    @Test
    fun rejectsDraftOrMissingApkReleases() {
        val draftJson = """
            {
              "tag_name": "v0.3.0",
              "draft": true,
              "assets": [
                {
                  "name": "Shike-v0.3.0-release.apk",
                  "size": 1024,
                  "browser_download_url": "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/Shike-v0.3.0-release.apk"
                }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(draftJson))

        val noApkJson = """
            {
              "tag_name": "v0.3.0",
              "draft": false,
              "assets": [
                {
                  "name": "notes.txt",
                  "size": 120,
                  "browser_download_url": "https://github.com/plutoqz/ShiKe/releases/download/v0.3.0/notes.txt"
                }
              ]
            }
        """.trimIndent()
        assertNull(GitHubReleaseParser.parseLatestRelease(noApkJson))
    }

    @Test
    fun extractsSha256HexFromBothLinuxAndWindowsFormats() {
        val linuxSha = "463e8450b8feef151afb6196984fc4c48d604ff02077528c130131a9d7ccf604  Shike-v0.2.0-release.apk\n"
        assertEquals(
            "463e8450b8feef151afb6196984fc4c48d604ff02077528c130131a9d7ccf604",
            GitHubReleaseParser.extractSha256Hex(linuxSha),
        )

        val upperSha = "463E8450B8FEEF151AFB6196984FC4C48D604FF02077528C130131A9D7CCF604"
        assertEquals(
            "463e8450b8feef151afb6196984fc4c48d604ff02077528c130131a9d7ccf604",
            GitHubReleaseParser.extractSha256Hex(upperSha),
        )

        assertNull(GitHubReleaseParser.extractSha256Hex("not-a-valid-sha256"))
    }

    @Test
    fun sanitizesAssetFileNameAndFormatsSize() {
        assertEquals(
            "Shike-v0.3.0-release.apk",
            GitHubReleaseParser.sanitizeAssetFileName("../../Shike-v0.3.0-release.apk", "v0.3.0"),
        )
        assertEquals("23.0 MB", GitHubReleaseParser.formatFileSize(24_126_448L))
        assertEquals("512 KB", GitHubReleaseParser.formatFileSize(512L * 1024L))
        assertEquals("", GitHubReleaseParser.formatFileSize(0L))
    }
}
