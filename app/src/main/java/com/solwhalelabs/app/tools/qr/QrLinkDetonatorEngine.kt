package com.solwhalelabs.app.tools.qr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.InetAddress
import java.net.URI
import java.net.URL
import java.net.URLDecoder

enum class PayloadType(val label: String) {
    HTTPS_URL("HTTPS URL"),
    HTTP_UNENCRYPTED("HTTP Unencrypted"),
    WIFI_CONFIG("Wi-Fi Config"),
    PHONE_SMS("Phone / SMS"),
    EMAIL_URI("Email Link"),
    PAYMENT_CRYPTO("Payment / Crypto URI"),
    DANGEROUS_SCHEME("Dangerous Scheme"),
    PLAIN_TEXT("Plain Text"),
}

data class QueryParam(
    val key: String,
    val value: String,
    val isRedirect: Boolean,
    val isTracking: Boolean,
)

data class WifiPayload(
    val ssid: String,
    val security: String,
    val hasPassword: Boolean,
    val hidden: Boolean,
)

data class QrInspectionResult(
    val raw: String,
    val payloadType: PayloadType,
    val scheme: String?,
    val host: String?,
    val port: Int?,
    val path: String?,
    val hasPunycode: Boolean,
    val hasUserInfo: Boolean,
    val queryParams: List<QueryParam>,
    val wifiPayload: WifiPayload?,
    val warnings: List<String>,
    val canTraceRedirects: Boolean,
    val canOpenInBrowser: Boolean,
)

data class RedirectHop(
    val url: String,
    val host: String,
    val statusCode: Int,
)

data class RedirectTraceResult(
    val hops: List<RedirectHop>,
    val finalHost: String?,
    val error: String?,
)

/**
 * Inspects QR payloads and links before opening them.
 * Includes an optional strict HTTPS-only, SSRF-blocked HEAD redirect preview.
 */
object QrLinkDetonatorEngine {

    private val DANGEROUS_SCHEMES = setOf(
        "javascript", "data", "intent", "file", "content", "blob", "vbscript", "about",
    )

    private val PAYMENT_SCHEMES = setOf(
        "solana", "ethereum", "bitcoin", "litecoin", "dogecoin", "upi", "pay", "lightning", "tron",
    )

    private val REDIRECT_PARAM_KEYS = setOf(
        "redirect", "redirect_uri", "redirect_url", "url", "next", "continue",
        "return", "return_url", "returnurl", "goto", "dest", "destination",
        "target", "r", "u", "redir", "out", "link", "callback",
    )

    private val TRACKING_PARAM_KEYS = setOf(
        "utm_source", "utm_medium", "utm_campaign", "utm_term", "utm_content",
        "fbclid", "gclid", "mc_cid", "mc_eid", "ref", "igshid", "si",
    )

    private val SHORTENER_HOSTS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "rb.gy", "cutt.ly", "is.gd", "ow.ly",
        "shorturl.at", "rebrand.ly", "tiny.cc", "buff.ly", "s.id", "lnkd.in",
    )

    private val IPV4_REGEX = Regex("""^(?:\d{1,3}\.){3}\d{1,3}$""")

    fun inspect(rawInput: String): QrInspectionResult {
        val raw = rawInput.trim()
        if (raw.isEmpty()) {
            return QrInspectionResult(
                raw = "",
                payloadType = PayloadType.PLAIN_TEXT,
                scheme = null,
                host = null,
                port = null,
                path = null,
                hasPunycode = false,
                hasUserInfo = false,
                queryParams = emptyList(),
                wifiPayload = null,
                warnings = emptyList(),
                canTraceRedirects = false,
                canOpenInBrowser = false,
            )
        }

        val lower = raw.lowercase()
        val warnings = mutableListOf<String>()

        if (raw.startsWith("WIFI:", ignoreCase = true)) {
            val wifi = parseWifiPayload(raw)
            if (wifi.security.equals("nopass", true) || wifi.security.isBlank()) {
                warnings += "This Wi-Fi QR configures an open network with no password."
            }
            if (wifi.security.equals("WEP", true)) {
                warnings += "WEP encryption is broken and should not be used."
            }
            return QrInspectionResult(
                raw = raw,
                payloadType = PayloadType.WIFI_CONFIG,
                scheme = "WIFI",
                host = wifi.ssid.ifBlank { null },
                port = null,
                path = null,
                hasPunycode = false,
                hasUserInfo = false,
                queryParams = emptyList(),
                wifiPayload = wifi,
                warnings = warnings,
                canTraceRedirects = false,
                canOpenInBrowser = false,
            )
        }

        val colonIdx = raw.indexOf(':')
        val candidateScheme = if (colonIdx in 1..20) {
            val s = raw.substring(0, colonIdx).lowercase()
            if (s.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' } && s.first().isLetter()) s else null
        } else null

        if (candidateScheme != null && candidateScheme in DANGEROUS_SCHEMES) {
            warnings += "Blocked scheme '$candidateScheme:' can execute scripts or trigger local app intents. Do not open."
            return QrInspectionResult(
                raw = raw,
                payloadType = PayloadType.DANGEROUS_SCHEME,
                scheme = candidateScheme,
                host = null,
                port = null,
                path = null,
                hasPunycode = false,
                hasUserInfo = false,
                queryParams = emptyList(),
                wifiPayload = null,
                warnings = warnings,
                canTraceRedirects = false,
                canOpenInBrowser = false,
            )
        }

        if (candidateScheme in setOf("tel", "sms", "smsto")) {
            warnings += "Opens your dialer or SMS app — check the number before sending or calling."
            return QrInspectionResult(
                raw = raw,
                payloadType = PayloadType.PHONE_SMS,
                scheme = candidateScheme,
                host = null,
                port = null,
                path = raw.substringAfter(":"),
                hasPunycode = false,
                hasUserInfo = false,
                queryParams = emptyList(),
                wifiPayload = null,
                warnings = warnings,
                canTraceRedirects = false,
                canOpenInBrowser = false,
            )
        }

        if (candidateScheme == "mailto") {
            return QrInspectionResult(
                raw = raw,
                payloadType = PayloadType.EMAIL_URI,
                scheme = candidateScheme,
                host = null,
                port = null,
                path = raw.substringAfter(":"),
                hasPunycode = false,
                hasUserInfo = false,
                queryParams = emptyList(),
                wifiPayload = null,
                warnings = emptyList(),
                canTraceRedirects = false,
                canOpenInBrowser = false,
            )
        }

        if (candidateScheme != null && candidateScheme in PAYMENT_SCHEMES) {
            warnings += "Payment or crypto transfer URI — double-check recipient address and amount before approving."
            return QrInspectionResult(
                raw = raw,
                payloadType = PayloadType.PAYMENT_CRYPTO,
                scheme = candidateScheme,
                host = null,
                port = null,
                path = raw.substringAfter(":"),
                hasPunycode = false,
                hasUserInfo = false,
                queryParams = emptyList(),
                wifiPayload = null,
                warnings = warnings,
                canTraceRedirects = false,
                canOpenInBrowser = false,
            )
        }

        val isHttp = lower.startsWith("http://")
        val isHttps = lower.startsWith("https://")
        val bareDomainLike = candidateScheme == null && !raw.any { it.isWhitespace() } &&
            raw.contains('.') && !raw.contains('@')

        if (isHttp || isHttps || bareDomainLike) {
            val normalizedUrl = if (isHttp || isHttps) raw else "https://$raw"
            val uri = runCatching { URI(normalizedUrl) }.getOrNull()
            val scheme = uri?.scheme?.lowercase() ?: if (isHttp) "http" else "https"
            val rawAuthority = uri?.rawAuthority ?: normalizedUrl.substringAfter("://").substringBefore("/")
            val hasUserInfo = rawAuthority.contains("@")
            val host = (uri?.host ?: rawAuthority.substringAfterLast("@").substringBefore(":"))
                .lowercase()
                .trimEnd('.')
                .ifEmpty { null }
            val port = uri?.port?.takeIf { it > 0 }
            val path = uri?.rawPath?.ifEmpty { "/" } ?: "/"
            val params = parseQueryParams(uri?.rawQuery)
            val hasPunycode = host != null && (host.contains("xn--") || host.any { it.code > 127 })

            if (scheme == "http") {
                warnings += "Unencrypted HTTP link — traffic can be read or altered on local networks."
            }
            if (hasUserInfo) {
                warnings += "Contains '@' in the authority section — a common trick to disguise the real host."
            }
            if (hasPunycode) {
                warnings += "Domain uses punycode / non-ASCII characters (IDN homograph risk)."
            }
            if (host != null && IPV4_REGEX.matches(host)) {
                warnings += "Points directly to a raw IP address instead of a domain name."
            }
            if (host != null && host.removePrefix("www.") in SHORTENER_HOSTS) {
                warnings += "Shortened URL hides the destination host — run HTTPS redirect trace before opening."
            }
            if (host != null && isBlockedLocalHost(host)) {
                warnings += "Points to a local or non-routable network address."
            }
            val redirectParams = params.filter { it.isRedirect }
            if (redirectParams.isNotEmpty()) {
                val keys = redirectParams.joinToString(", ") { it.key }
                warnings += "Contains redirect parameter(s): $keys — check where it forwards."
            }

            val payloadType = if (scheme == "https") PayloadType.HTTPS_URL else PayloadType.HTTP_UNENCRYPTED
            return QrInspectionResult(
                raw = raw,
                payloadType = payloadType,
                scheme = scheme,
                host = host,
                port = port,
                path = path,
                hasPunycode = hasPunycode,
                hasUserInfo = hasUserInfo,
                queryParams = params,
                wifiPayload = null,
                warnings = warnings,
                canTraceRedirects = scheme == "https" && host != null && !isBlockedLocalHost(host),
                canOpenInBrowser = host != null && (scheme == "https" || scheme == "http"),
            )
        }

        return QrInspectionResult(
            raw = raw,
            payloadType = PayloadType.PLAIN_TEXT,
            scheme = candidateScheme,
            host = null,
            port = null,
            path = null,
            hasPunycode = false,
            hasUserInfo = false,
            queryParams = emptyList(),
            wifiPayload = null,
            warnings = emptyList(),
            canTraceRedirects = false,
            canOpenInBrowser = false,
        )
    }

    fun parseWifiPayload(raw: String): WifiPayload {
        val body = raw.removePrefix("WIFI:").removePrefix("wifi:")
        var ssid = ""
        var sec = ""
        var hasPass = false
        var hidden = false
        body.split(";").forEach { part ->
            when {
                part.startsWith("S:", true) -> ssid = part.substring(2)
                part.startsWith("T:", true) -> sec = part.substring(2)
                part.startsWith("P:", true) -> hasPass = part.substring(2).isNotEmpty()
                part.startsWith("H:", true) -> hidden = part.substring(2).equals("true", true)
            }
        }
        return WifiPayload(ssid = ssid, security = sec.ifBlank { "Open" }, hasPassword = hasPass, hidden = hidden)
    }

    fun parseQueryParams(rawQuery: String?): List<QueryParam> {
        if (rawQuery.isNullOrBlank()) return emptyList()
        return rawQuery.split("&").mapNotNull { pair ->
            if (pair.isBlank()) return@mapNotNull null
            val idx = pair.indexOf('=')
            val key = if (idx >= 0) pair.substring(0, idx) else pair
            val rawVal = if (idx >= 0) pair.substring(idx + 1) else ""
            val decodedVal = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
            val keyLower = key.lowercase()
            QueryParam(
                key = key,
                value = decodedVal,
                isRedirect = keyLower in REDIRECT_PARAM_KEYS ||
                    decodedVal.startsWith("http://", true) || decodedVal.startsWith("https://", true),
                isTracking = keyLower in TRACKING_PARAM_KEYS || keyLower.startsWith("utm_"),
            )
        }
    }

    fun isBlockedLocalHost(host: String): Boolean {
        val h = host.lowercase().trim().trim('[', ']')
        if (h.isEmpty()) return true
        if (h == "localhost" || h.endsWith(".localhost") || h.endsWith(".local") || h.endsWith(".lan")) return true
        if (h == "::1" || h.startsWith("fe80:") || (h.contains(':') && (h.startsWith("fc") || h.startsWith("fd")))) return true
        if (IPV4_REGEX.matches(h)) {
            val parts = h.split('.').mapNotNull { it.toIntOrNull() }
            if (parts.size != 4 || parts.any { it !in 0..255 }) return true
            val a = parts[0]
            val b = parts[1]
            if (a == 0 || a == 10 || a == 127) return true
            if (a == 169 && b == 254) return true
            if (a == 172 && b in 16..31) return true
            if (a == 192 && b == 168) return true
            if (a == 100 && b in 64..127) return true
        }
        return false
    }

    private fun isBlockedAddress(addr: InetAddress): Boolean {
        if (addr.isAnyLocalAddress || addr.isLoopbackAddress || addr.isLinkLocalAddress ||
            addr.isSiteLocalAddress || addr.isMulticastAddress
        ) return true
        if (addr is Inet4Address) {
            return isBlockedLocalHost(addr.hostAddress ?: "")
        }
        if (addr is Inet6Address) {
            val b0 = addr.address[0].toInt() and 0xFF
            if ((b0 and 0xFE) == 0xFC) return true
        }
        return false
    }

    suspend fun traceRedirects(startUrl: String, maxHops: Int = 5): RedirectTraceResult = withContext(Dispatchers.IO) {
        val hops = mutableListOf<RedirectHop>()
        var current = startUrl.trim()
        if (!current.startsWith("https://", ignoreCase = true)) {
            return@withContext RedirectTraceResult(hops, null, "Redirect trace only allows HTTPS links.")
        }

        try {
            repeat(maxHops.coerceIn(1, 5)) {
                val uri = URI(current)
                if (!uri.scheme.equals("https", ignoreCase = true)) {
                    return@withContext RedirectTraceResult(hops, hops.lastOrNull()?.host, "Stopped: redirect left HTTPS.")
                }
                val host = uri.host?.lowercase()
                    ?: return@withContext RedirectTraceResult(hops, hops.lastOrNull()?.host, "Invalid destination host.")
                if (isBlockedLocalHost(host)) {
                    return@withContext RedirectTraceResult(hops, hops.lastOrNull()?.host, "Blocked local or non-routable host: $host")
                }
                val resolved = InetAddress.getAllByName(host)
                if (resolved.isEmpty() || resolved.any { isBlockedAddress(it) }) {
                    return@withContext RedirectTraceResult(hops, hops.lastOrNull()?.host, "Blocked local network resolution for $host")
                }

                val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    instanceFollowRedirects = false
                    connectTimeout = 4000
                    readTimeout = 4000
                    setRequestProperty("User-Agent", "SolWhale-LinkDetonator/1.2")
                }
                try {
                    val code = conn.responseCode
                    hops += RedirectHop(url = current, host = host, statusCode = code)
                    if (code in 300..399) {
                        val loc = conn.getHeaderField("Location")?.trim()
                        if (loc.isNullOrEmpty()) {
                            return@withContext RedirectTraceResult(hops, host, null)
                        }
                        val nextUri = uri.resolve(loc)
                        if (!nextUri.scheme.equals("https", ignoreCase = true)) {
                            val sch = nextUri.scheme ?: "unknown"
                            return@withContext RedirectTraceResult(
                                hops,
                                nextUri.host?.lowercase() ?: host,
                                "Stopped: redirected to non-HTTPS ($sch).",
                            )
                        }
                        current = nextUri.toString()
                    } else {
                        return@withContext RedirectTraceResult(hops, host, null)
                    }
                } finally {
                    conn.disconnect()
                }
            }
            RedirectTraceResult(hops, hops.lastOrNull()?.host, "Stopped after $maxHops redirect hops.")
        } catch (t: Throwable) {
            val msg = t.message ?: "connection error"
            RedirectTraceResult(hops, hops.lastOrNull()?.host, "Trace failed: $msg")
        }
    }
}
