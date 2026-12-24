package com.solwhalelabs.app.tools.username

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

enum class HandleStatus(val label: String) {
    FOUND("Found"),
    NOT_FOUND("Not found"),
    UNCONFIRMED("Could not confirm"),
}

data class PlatformCheckSpec(
    val name: String,
    val urlTemplate: String,
)

data class PlatformCheckResult(
    val platform: String,
    val url: String,
    val status: HandleStatus,
    val detail: String,
)

/**
 * Pure-Kotlin passive username exposure checker across 12 well-known platforms.
 * Direct on-device HTTP checks with honest status handling — never fabricates hits, zero server storage.
 */
object UsernameHunterEngine {
    private const val TIMEOUT_MS = 7_000
    private val HANDLE_REGEX = Regex("""^[a-zA-Z0-9._-]{2,32}$""")

    val platforms: List<PlatformCheckSpec> = listOf(
        PlatformCheckSpec("GitHub", "https://github.com/{handle}"),
        PlatformCheckSpec("Reddit", "https://www.reddit.com/user/{handle}"),
        PlatformCheckSpec("X", "https://x.com/{handle}"),
        PlatformCheckSpec("Instagram", "https://www.instagram.com/{handle}/"),
        PlatformCheckSpec("TikTok", "https://www.tiktok.com/@{handle}"),
        PlatformCheckSpec("Twitch", "https://www.twitch.tv/{handle}"),
        PlatformCheckSpec("YouTube", "https://www.youtube.com/@{handle}"),
        PlatformCheckSpec("Medium", "https://medium.com/@{handle}"),
        PlatformCheckSpec("Dev.to", "https://dev.to/{handle}"),
        PlatformCheckSpec("Keybase", "https://keybase.io/{handle}"),
        PlatformCheckSpec("GitLab", "https://gitlab.com/{handle}"),
        PlatformCheckSpec("Hacker News", "https://news.ycombinator.com/user?id={handle}"),
    )

    fun normaliseHandle(raw: String): String? {
        val cleaned = raw.trim().removePrefix("@")
        if (!HANDLE_REGEX.matches(cleaned)) return null
        return cleaned
    }

    fun buildTargets(handle: String): List<Pair<String, String>> =
        platforms.map { it.name to it.urlTemplate.replace("{handle}", handle) }

    fun classifyHttpResponse(platform: String, httpCode: Int, bodySnippet: String): HandleStatus {
        val low = bodySnippet.lowercase(Locale.ROOT)
        val spaPlatforms = setOf("X", "TikTok", "Instagram", "Twitch")
        return when {
            httpCode == 404 || httpCode == 410 -> HandleStatus.NOT_FOUND
            httpCode == 403 || httpCode == 429 || httpCode >= 500 -> HandleStatus.UNCONFIRMED
            httpCode in 200..299 -> {
                val notFoundMarkers = listOf(
                    "page not found",
                    "not found",
                    "doesn’t exist",
                    "couldn’t find",
                    "isn’t available",
                    "doesn't exist",
                    "does not exist",
                    "couldn't find this account",
                    "sorry, this page isn't available",
                    "this account doesn't exist",
                    "nobody on reddit goes by that name",
                    "user not found",
                    "no such user",
                    "\"error\":404",
                )
                if (notFoundMarkers.any { low.contains(it) }) {
                    HandleStatus.NOT_FOUND
                } else if (platform in spaPlatforms) {
                    // Opaque JS-SPA shells return HTTP 200 even for nonexistent handles;
                    // require an explicit profile meta/title marker or report UNCONFIRMED honestly.
                    val hasPositiveMarker = low.contains("og:title") &&
                        !low.contains("log in") &&
                        !low.contains("login") &&
                        !low.contains("sign up")
                    if (hasPositiveMarker) HandleStatus.FOUND else HandleStatus.UNCONFIRMED
                } else {
                    HandleStatus.FOUND
                }
            }
            else -> HandleStatus.UNCONFIRMED
        }
    }

    suspend fun hunt(rawHandle: String): List<PlatformCheckResult> = withContext(Dispatchers.IO) {
        val handle = normaliseHandle(rawHandle) ?: return@withContext emptyList()
        coroutineScope {
            buildTargets(handle).map { (name, url) ->
                async { checkSingle(name, url) }
            }.awaitAll()
        }
    }

    private fun checkSingle(platform: String, url: String): PlatformCheckResult {
        return runCatching {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android; SolWhale)")
                setRequestProperty("Accept", "text/html,application/xhtml+xml")
            }
            try {
                val code = conn.responseCode
                val snippet = if (code == 200) {
                    runCatching {
                        val buf = CharArray(32768)
                        val n = conn.inputStream.bufferedReader().use { it.read(buf) }
                        if (n > 0) String(buf, 0, n) else ""
                    }.getOrDefault("")
                } else {
                    ""
                }
                val status = classifyHttpResponse(platform, code, snippet)
                val detail = when (status) {
                    HandleStatus.FOUND -> "Profile page responded on $platform."
                    HandleStatus.NOT_FOUND -> "No profile page spotted on $platform."
                    HandleStatus.UNCONFIRMED -> "$platform blocked or rate-limited this lookup (HTTP $code)."
                }
                PlatformCheckResult(platform, url, status, detail)
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            PlatformCheckResult(platform, url, HandleStatus.UNCONFIRMED, "Could not reach $platform right now.")
        }
    }
}
