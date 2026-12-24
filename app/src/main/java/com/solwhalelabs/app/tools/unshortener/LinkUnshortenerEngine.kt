package com.solwhalelabs.app.tools.unshortener

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.util.Locale

data class RedirectHop(
    val index: Int,
    val url: String,
    val statusCode: Int,
)

data class UnshortenResult(
    val inputUrl: String,
    val hops: List<RedirectHop>,
    val finalUrl: String,
    val cleanedFinalUrl: String,
    val finalHost: String,
    val strippedTrackers: List<String>,
    val truncatedAtMaxHops: Boolean = false,
)

/** Expands shortened links step-by-step with SSRF blocking and tracking-parameter stripping. */
object LinkUnshortenerEngine {
    const val MAX_HOPS = 10
    private const val TIMEOUT_MS = 8_000
    private val TRACKER_EXACT = setOf(
        "fbclid", "gclid", "dclid", "msclkid", "igshid", "mc_cid", "mc_eid", "si", "ref_src", "yclid",
    )

    fun normaliseHttpUrl(raw: String): String? {
        val s = raw.trim()
        if (s.isEmpty()) return null
        val withScheme = if (s.contains("://")) s else "https://$s"
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host?.lowercase(Locale.ROOT) ?: return null
        if (host.isBlank()) return null
        return uri.toString()
    }

    /** Blocks loopback, RFC1918, link-local, metadata, and IPv6 ULA targets to prevent SSRF. */
    fun isBlockedHost(host: String): Boolean {
        val h = host.trim().lowercase(Locale.ROOT).trim('[', ']')
        if (h.isEmpty() || h == "localhost" || h.endsWith(".localhost") || h.endsWith(".local")) return true
        val addrs = runCatching { InetAddress.getAllByName(h) }.getOrNull() ?: return false
        return addrs.any { isBlockedAddress(it) }
    }

    fun isBlockedAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress || addr.isMulticastAddress
        ) return true
        val b = addr.address
        if (b.size == 4) {
            val b0 = b[0].toInt() and 0xFF
            val b1 = b[1].toInt() and 0xFF
            if (b0 == 100 && b1 in 64..127) return true // CGNAT 100.64.0.0/10
            if (b0 == 169 && b1 == 254) return true // AWS/GCP metadata
            if (b0 == 0) return true
        } else if (b.size == 16) {
            val b0 = b[0].toInt() and 0xFF
            if ((b0 and 0xFE) == 0xFC) return true // IPv6 ULA fc00::/7
        }
        return false
    }

    /** Strips utm_* and common click-ID tracking query parameters. */
    fun stripTrackers(rawUrl: String): Pair<String, List<String>> {
        val uri = runCatching { URI(rawUrl) }.getOrNull() ?: return rawUrl to emptyList()
        val query = uri.rawQuery ?: return rawUrl to emptyList()
        if (query.isBlank()) return rawUrl to emptyList()
        val kept = mutableListOf<String>()
        val stripped = mutableListOf<String>()
        for (part in query.split("&")) {
            if (part.isBlank()) continue
            val key = part.substringBefore("=").lowercase(Locale.ROOT)
            if (key.startsWith("utm_") || key in TRACKER_EXACT) {
                stripped.add(key)
            } else {
                kept.add(part)
            }
        }
        if (stripped.isEmpty()) return rawUrl to emptyList()
        val basePart = rawUrl.substringBefore("?")
        val frag = uri.rawFragment?.let { "#$it" }.orEmpty()
        val rebuilt = if (kept.isEmpty()) basePart + frag else basePart + "?" + kept.joinToString("&") + frag
        return rebuilt to stripped.distinct()
    }

    suspend fun expand(rawUrl: String): Result<UnshortenResult> = withContext(Dispatchers.IO) {
        val startUrl = normaliseHttpUrl(rawUrl)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid http:// or https:// link"))
        var current = startUrl
        val hops = mutableListOf<RedirectHop>()
        var truncated = false

        for (step in 1..MAX_HOPS) {
            val uri = runCatching { URI(current) }.getOrNull()
                ?: return@withContext Result.failure(IllegalArgumentException("This link has a broken redirect"))
            val host = uri.host.orEmpty()
            if (isBlockedHost(host)) {
                return@withContext Result.failure(SecurityException("Local network addresses are blocked ($host)"))
            }
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                requestMethod = "HEAD"
                instanceFollowRedirects = false
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", "SolWhaleAndroid/1.7")
            }
            val status = try {
                conn.responseCode
            } catch (ex: Exception) {
                conn.disconnect()
                return@withContext Result.failure(ex)
            }
            val location = conn.getHeaderField("Location")
            conn.disconnect()
            hops.add(RedirectHop(index = step, url = current, statusCode = status))

            if (status in setOf(301, 302, 303, 307, 308) && !location.isNullOrBlank()) {
                val nextUri = runCatching { uri.resolve(location.trim()) }.getOrNull()
                    ?: return@withContext Result.failure(IllegalArgumentException("Invalid redirect target"))
                val nextScheme = nextUri.scheme?.lowercase(Locale.ROOT)
                if (nextScheme != "http" && nextScheme != "https") {
                    return@withContext Result.failure(SecurityException("This link redirects to something that isn’t a web page"))
                }
                current = nextUri.toString()
                if (step == MAX_HOPS) truncated = true
            } else {
                break
            }
        }

        val finalHost = runCatching { URI(current).host.orEmpty() }.getOrDefault("")
        val (cleaned, stripped) = stripTrackers(current)
        Result.success(
            UnshortenResult(
                inputUrl = startUrl,
                hops = hops,
                finalUrl = current,
                cleanedFinalUrl = cleaned,
                finalHost = finalHost,
                strippedTrackers = stripped,
                truncatedAtMaxHops = truncated,
            ),
        )
    }
}
