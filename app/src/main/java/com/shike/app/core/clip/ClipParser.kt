package com.shike.app.core.clip

import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

data class ParsedClip(
    val source: String,
    val cleanUrl: String?,
    val title: String,
    val rawText: String,
)

object ClipParser {

    private val urlRegex = Regex("""https?://[^\s\u4e00-\u9fa5"'<>]+""")

    private val trackingParams = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "xsec_token", "xsec_source", "appuid", "apptime", "share_id",
        "vd_source", "spm_id_from", "from_spmid", "share_source", "share_medium",
        "share_plat", "share_session_id", "bbid", "ts", "is_story_h5",
        "mid", "u_code", "did", "iid", "with_sec_did",
    )

    private val noisePatterns = listOf(
        Regex("""^\d+(\.\d+)?\s+"""),
        Regex("""复制打开抖音[，,、\s]*看看【?.*?】?的作品"""),
        Regex("""复制此链接[，,、\s]*打开[抖音小红书App\s【】]*直接观看视频[!！]*"""),
        Regex("""复制本条信息[，,、\s]*打开【小红书】App查看精彩内容[!！]*"""),
        Regex("""长按复制此条消息[，,、\s]*打开.*?查看[!！]*"""),
        Regex("""打开【?小红书】?App查看精彩内容[!！]*"""),
        Regex("""\s*-\s*知乎\s*$"""),
        Regex("""\s*-\s*小红书\s*$"""),
        Regex("""\s*-\s*哔哩哔哩\s*$"""),
    )

    fun parseText(rawInput: String, fallbackSubject: String? = null): ParsedClip {
        val raw = rawInput.trim()
        val matchedUrl = urlRegex.find(raw)?.value?.trimEnd('.', ',', ')', ']', '】', '，', '。', '！', '!')
        val cleanUrl = matchedUrl?.let { stripTrackingParams(it) }
        val source = detectSource(cleanUrl, raw)

        val textWithoutUrl = if (matchedUrl != null) {
            raw.replace(matchedUrl, " ")
        } else {
            raw
        }

        val cleanedText = cleanNoise(textWithoutUrl)
        val title = when {
            !fallbackSubject.isNullOrBlank() && cleanedText.length < 4 -> cleanNoise(fallbackSubject)
            cleanedText.isNotBlank() -> cleanedText.take(120)
            !fallbackSubject.isNullOrBlank() -> cleanNoise(fallbackSubject).take(120)
            cleanUrl != null -> runCatching { URI(cleanUrl).host ?: cleanUrl }.getOrDefault(cleanUrl)
            else -> "未命名剪藏"
        }

        return ParsedClip(
            source = source,
            cleanUrl = cleanUrl,
            title = title,
            rawText = raw,
        )
    }

    fun detectSource(url: String?, rawText: String): String {
        val host = url?.let { runCatching { URI(it).host?.lowercase() }.getOrNull() }.orEmpty()
        val combined = "$host ${rawText.lowercase()}"
        return when {
            host.contains("douyin.com") || host.contains("iesdouyin.com") || combined.contains("抖音") -> "DOUYIN"
            host.contains("xiaohongshu.com") || host.contains("xhslink.com") || combined.contains("小红书") -> "XHS"
            host.contains("zhihu.com") || combined.contains("知乎") -> "ZHIHU"
            host.contains("bilibili.com") || host.contains("b23.tv") || combined.contains("哔哩哔哩") -> "BILI"
            host.contains("mp.weixin.qq.com") || host.contains("weixin.qq.com") -> "WECHAT"
            url != null -> "WEB"
            else -> "WEB"
        }
    }

    fun stripTrackingParams(url: String): String {
        return runCatching {
            val uri = URI(url)
            val query = uri.rawQuery ?: return url
            val kept = query.split("&")
                .filter { it.isNotBlank() }
                .filter { pair ->
                    val key = pair.substringBefore("=").lowercase()
                    key !in trackingParams
                }
            val newQuery = if (kept.isEmpty()) null else kept.joinToString("&")
            URI(uri.scheme, uri.authority, uri.path, newQuery, uri.fragment).toString()
        }.getOrDefault(url)
    }

    private fun cleanNoise(input: String): String {
        var result = input.replace(Regex("""[\r\n\t]+"""), " ").trim()
        for (pattern in noisePatterns) {
            result = pattern.replace(result, " ")
        }
        return result
            .replace(Regex("""\s{2,}"""), " ")
            .trim(' ', '-', '—', '|', '·', '：', ':')
    }

    /**
     * Lightweight, best-effort HTML title/og:title fetch with a strict 2-second timeout.
     * Silently returns null on anti-bot gates, timeouts, or offline state.
     */
    fun fetchBestEffortTitle(url: String): String? {
        return runCatching {
            val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 2000
                readTimeout = 2000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
            }
            try {
                if (connection.responseCode !in 200..299) return null
                val contentType = connection.contentType.orEmpty()
                if (!contentType.contains("text/html", ignoreCase = true)) return null
                val buffer = ByteArray(16 * 1024)
                val read = connection.inputStream.use { it.read(buffer) }
                if (read <= 0) return null
                val headHtml = String(buffer, 0, read, Charsets.UTF_8)
                val ogMatch = Regex(
                    """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
                    RegexOption.IGNORE_CASE,
                ).find(headHtml)
                val titleMatch = Regex(
                    """<title[^>]*>(.*?)</title>""",
                    setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL),
                ).find(headHtml)
                val candidate = ogMatch?.groupValues?.getOrNull(1) ?: titleMatch?.groupValues?.getOrNull(1)
                candidate?.trim()?.takeIf { it.length in 2..120 }
            } finally {
                connection.disconnect()
            }
        }.getOrNull()
    }
}
