package com.solwhalelabs.app.tools.dossier

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

enum class DossierTargetKind(val label: String) {
    DOMAIN("Domain"),
    EMAIL("Email address"),
    HANDLE("Username / handle"),
}

enum class ExposureLevel(val label: String) {
    HIGH("Exposed"),
    MEDIUM("Moderate"),
    LOW("Low"),
}

data class ExposureItem(
    val title: String,
    val detail: String,
    val level: ExposureLevel,
    val action: String,
)

data class DossierReport(
    val target: String,
    val kind: DossierTargetKind,
    val headline: String,
    val items: List<ExposureItem>,
    val lockdownSteps: List<String>,
)

/**
 * Authorized passive exposure preview run directly from the user's device.
 * Zero queries or details are sent to or stored on SolWhale servers.
 */
object HackersEyeEngine {
    private const val DNS_QUERY_URL = "https://cloudflare-dns.com/dns-query"
    private const val BREACH_API = "https://solwhale-site-scanner.solwhalelabs.workers.dev/breach"
    val CONSUMER_MAIL_DOMAINS: Set<String> = setOf(
        "gmail.com", "googlemail.com", "outlook.com", "hotmail.com", "live.com",
        "yahoo.com", "icloud.com", "me.com", "proton.me", "protonmail.com",
    )
    fun cleanDnsValue(raw: String): String = raw.trim().trim('"').trimEnd('.')
    private const val TIMEOUT_MS = 8_000
    private val EMAIL_REGEX = Regex("""^[a-z0-9._%+-]+@(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")
    private val DOMAIN_REGEX = Regex("""^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")
    private val HANDLE_REGEX = Regex("""^@?[a-z0-9._-]{2,32}$""")

    fun normaliseTarget(raw: String): Pair<DossierTargetKind, String>? {
        val trimmed = raw.trim().lowercase(Locale.ROOT)
        if (trimmed.isEmpty()) return null
        if (EMAIL_REGEX.matches(trimmed)) {
            return DossierTargetKind.EMAIL to trimmed
        }
        val cleanedDomain = trimmed
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore("?")
            .substringBefore("#")
            .substringBefore(":")
            .trimEnd('.')
        if (cleanedDomain.contains(".") && DOMAIN_REGEX.matches(cleanedDomain) && !trimmed.startsWith("@")) {
            return DossierTargetKind.DOMAIN to cleanedDomain
        }
        if (HANDLE_REGEX.matches(trimmed)) {
            val handle = trimmed.removePrefix("@")
            if (handle.length >= 2) return DossierTargetKind.HANDLE to handle
        }
        return null
    }

    fun buildDomainReport(
        domain: String,
        aRecords: List<String>,
        mxRecords: List<String>,
        txtRecords: List<String>,
        dmarcRecords: List<String>,
        httpsReachable: Boolean,
        hasHsts: Boolean,
    ): DossierReport {
        val items = mutableListOf<ExposureItem>()
        val steps = mutableListOf<String>()

        val hasSpf = txtRecords.any { it.lowercase(Locale.ROOT).startsWith("v=spf1") }
        val dmarc = dmarcRecords.firstOrNull { it.lowercase(Locale.ROOT).startsWith("v=dmarc1") }
        val strongDmarc = dmarc != null && (dmarc.contains("p=reject", true) || dmarc.contains("p=quarantine", true))

        if (aRecords.isNotEmpty()) {
            items.add(
                ExposureItem(
                    title = "Visible server IP address",
                    detail = "Anyone looking up $domain sees ${aRecords.take(3).joinToString(", ")}.",
                    level = ExposureLevel.LOW,
                    action = "Put a proxy or firewall in front of origin servers if you do not want direct hits.",
                ),
            )
        } else {
            items.add(
                ExposureItem(
                    title = "No direct web server IP listed",
                    detail = "$domain does not currently publish an IPv4 web record.",
                    level = ExposureLevel.LOW,
                    action = "No change needed unless you expect a website here.",
                ),
            )
        }

        if (!httpsReachable) {
            items.add(
                ExposureItem(
                    title = "HTTPS could not be reached",
                    detail = "Visitors may hit an error or fall back to an unencrypted connection.",
                    level = ExposureLevel.MEDIUM,
                    action = "Enable HTTPS with an automatic certificate and redirect all HTTP traffic.",
                ),
            )
            steps.add("Enable HTTPS and turn on automatic HTTP-to-HTTPS redirect.")
        } else if (!hasHsts) {
            items.add(
                ExposureItem(
                    title = "Missing strict HTTPS header",
                    detail = "The site loads over HTTPS, but does not tell browsers to always refuse plain HTTP.",
                    level = ExposureLevel.MEDIUM,
                    action = "Turn on Strict-Transport-Security (HSTS) in your host or CDN settings.",
                ),
            )
            steps.add("Enable Strict-Transport-Security on $domain.")
        } else {
            items.add(
                ExposureItem(
                    title = "Strict HTTPS active",
                    detail = "Browsers are instructed to connect over HTTPS only.",
                    level = ExposureLevel.LOW,
                    action = "Keep your TLS certificate renewing automatically.",
                ),
            )
        }

        if (!hasSpf || !strongDmarc) {
            val missing = buildList {
                if (!hasSpf) add("SPF")
                if (!strongDmarc) add("enforced DMARC")
            }.joinToString(" and ")
            items.add(
                ExposureItem(
                    title = "Email spoofing gap ($missing)",
                    detail = "Attackers can more easily forge emails that appear to come from $domain.",
                    level = ExposureLevel.HIGH,
                    action = "Add an SPF record and set DMARC to quarantine or reject.",
                ),
            )
            steps.add("Publish SPF and an enforced DMARC policy for $domain.")
        } else {
            items.add(
                ExposureItem(
                    title = "Email spoofing protection active",
                    detail = "Both SPF and an enforced DMARC rule are visible on $domain.",
                    level = ExposureLevel.LOW,
                    action = "Keep mail sender records up to date when changing email providers.",
                ),
            )
        }

        if (mxRecords.isNotEmpty()) {
            items.add(
                ExposureItem(
                    title = "Mail provider visible online",
                    detail = "Mail routes through ${mxRecords.take(2).joinToString(", ") { cleanDnsValue(it) }}.",
                    level = ExposureLevel.LOW,
                    action = "Require two-factor sign-in on every mailbox at this provider.",
                ),
            )
        }

        if (steps.isEmpty()) {
            steps.add("Review domain registrar lock and enable a passkey or 2FA on your DNS account.")
        }

        val highCount = items.count { it.level == ExposureLevel.HIGH }
        val headline = if (highCount > 0) {
            "$highCount area${if (highCount == 1) "" else "s"} on $domain can be tightened right away."
        } else {
            "Core domain protections look solid on $domain."
        }
        return DossierReport(domain, DossierTargetKind.DOMAIN, headline, items, steps)
    }

    fun buildEmailReport(
        email: String,
        domain: String,
        mxRecords: List<String>,
        hasSpf: Boolean,
        hasDmarc: Boolean,
        hasGravatar: Boolean,
    ): DossierReport {
        val items = mutableListOf<ExposureItem>()
        val steps = mutableListOf<String>()

        if (hasGravatar) {
            items.add(
                ExposureItem(
                    title = "Profile photo linked to this email",
                    detail = "A Gravatar profile image is visible online for this address, which can link accounts across sites.",
                    level = ExposureLevel.MEDIUM,
                    action = "Remove the Gravatar photo or switch to a separate alias for sign-ups.",
                ),
            )
            steps.add("Review or remove the Gravatar profile linked to $email.")
        }

        if (mxRecords.isEmpty()) {
            items.add(
                ExposureItem(
                    title = "Mail domain has no active inbox route",
                    detail = "No MX mail records were visible for $domain.",
                    level = ExposureLevel.MEDIUM,
                    action = "Double-check the spelling of the email domain.",
                ),
            )
        } else if (domain.lowercase(Locale.ROOT) !in CONSUMER_MAIL_DOMAINS) {
            items.add(
                ExposureItem(
                    title = "Inbox provider visible",
                    detail = "Mail for $domain routes via ${mxRecords.take(2).joinToString(", ") { cleanDnsValue(it) }}.",
                    level = ExposureLevel.LOW,
                    action = "Turn on passkeys or app-based 2FA on this inbox.",
                ),
            )
        }

        if (!hasSpf || !hasDmarc) {
            items.add(
                ExposureItem(
                    title = "Domain email spoofing protection incomplete",
                    detail = "$domain is missing full SPF or DMARC rules, making impersonation easier.",
                    level = ExposureLevel.HIGH,
                    action = "If you own $domain, add SPF and DMARC records in DNS.",
                ),
            )
            steps.add("Add SPF and DMARC records if you manage $domain.")
        }

        steps.add("Check this email in Leak Watch and use unique passwords for every site.")
        val highCount = items.count { it.level == ExposureLevel.HIGH }
        val headline = if (highCount > 0 || hasGravatar) {
            "Visible clues found for $email. Follow the steps below to shrink your footprint."
        } else {
            "Minimal passive clues were visible online for $email."
        }
        return DossierReport(email, DossierTargetKind.EMAIL, headline, items, steps)
    }

    fun buildHandleReport(
        handle: String,
        reachableProfiles: List<String>,
    ): DossierReport {
        val items = mutableListOf<ExposureItem>()
        val steps = mutableListOf<String>()

        if (reachableProfiles.isNotEmpty()) {
            items.add(
                ExposureItem(
                    title = "Same handle visible on ${reachableProfiles.size} platform${if (reachableProfiles.size == 1) "" else "s"}",
                    detail = "Profiles responded for @$handle on: ${reachableProfiles.joinToString(", ")}. Reusing one handle lets anyone connect your accounts together.",
                    level = if (reachableProfiles.size >= 2) ExposureLevel.HIGH else ExposureLevel.MEDIUM,
                    action = "Use different handles for personal, work, and financial accounts.",
                ),
            )
            steps.add("Review bio links, photos, and location tags on ${reachableProfiles.joinToString(", ")}.")
            steps.add("Switch sensitive accounts to a unique username not reused elsewhere.")
        } else {
            items.add(
                ExposureItem(
                    title = "No matching profiles spotted on checked sites",
                    detail = "@$handle did not return an open profile page on the platforms checked.",
                    level = ExposureLevel.LOW,
                    action = "Continue avoiding handle reuse across unrelated accounts.",
                ),
            )
            steps.add("Keep separate handles for personal and work accounts.")
        }

        val headline = if (reachableProfiles.size >= 2) {
            "@$handle appears across multiple platforms, making cross-site linking easy."
        } else if (reachableProfiles.size == 1) {
            "@$handle is visible on ${reachableProfiles.first()}."
        } else {
            "Low handle reuse spotted for @$handle."
        }
        return DossierReport("@$handle", DossierTargetKind.HANDLE, headline, items, steps)
    }

    suspend fun inspect(rawInput: String): DossierReport? = withContext(Dispatchers.IO) {
        val normalised = normaliseTarget(rawInput) ?: return@withContext null
        val (kind, target) = normalised
        when (kind) {
            DossierTargetKind.DOMAIN -> {
                val a = queryDns(target, "A")
                val mx = queryDns(target, "MX")
                val txt = queryDns(target, "TXT")
                val dmarc = queryDns("_dmarc.$target", "TXT")
                val (httpsOk, hsts) = probeHttps(target)
                buildDomainReport(target, a, mx, txt, dmarc, httpsOk, hsts)
            }
            DossierTargetKind.EMAIL -> {
                val domain = target.substringAfter("@")
                val mx = queryDns(domain, "MX")
                val txt = queryDns(domain, "TXT")
                val dmarc = queryDns("_dmarc.$domain", "TXT")
                val hasSpf = txt.any { it.lowercase(Locale.ROOT).startsWith("v=spf1") }
                val hasDmarc = dmarc.any { it.lowercase(Locale.ROOT).startsWith("v=dmarc1") }
                val gravatar = checkGravatar(target)
                buildEmailReport(target, domain, mx, hasSpf, hasDmarc, gravatar)
            }
            DossierTargetKind.HANDLE -> {
                val platforms = listOf(
                    "GitHub" to "https://github.com/$target",
                    "Reddit" to "https://www.reddit.com/user/$target/about.json",
                    "Keybase" to "https://keybase.io/$target",
                    "GitLab" to "https://gitlab.com/$target",
                )
                val found = platforms.mapNotNull { (name, url) ->
                    if (probeUrlExists(url)) name else null
                }
                buildHandleReport(target, found)
            }
        }
    }

    private fun queryDns(name: String, type: String): List<String> = runCatching {
        val enc = URLEncoder.encode(name, "UTF-8")
        val conn = (URL("$DNS_QUERY_URL?name=$enc&type=$type").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/dns-json")
        }
        try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("Answer") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val data = arr.optJSONObject(i)?.optString("data")?.trim()?.trim('"').orEmpty()
                    if (data.isNotEmpty()) add(data)
                }
            }.distinct()
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(emptyList())

    private fun probeHttps(domain: String): Pair<Boolean, Boolean> = runCatching {
        val conn = (URL("https://$domain/").openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            val hsts = !conn.getHeaderField("Strict-Transport-Security").isNullOrBlank()
            (code in 200..499) to hsts
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false to false)

    private fun checkGravatar(email: String): Boolean = runCatching {
        val md5 = MessageDigest.getInstance("MD5").digest(email.trim().lowercase(Locale.ROOT).toByteArray())
            .joinToString("") { String.format(Locale.ROOT, "%02x", it) }
        val conn = (URL("https://www.gravatar.com/avatar/$md5?d=404").openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
        }
        try {
            conn.responseCode == 200
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false)

    private fun probeUrlExists(url: String): Boolean = runCatching {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "SolWhale-App/1.8")
        }
        try {
            conn.responseCode == 200
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(false)

    private fun queryEmailBreaches(email: String): ExposureItem {
        return try {
            val enc = java.net.URLEncoder.encode(email, "UTF-8")
            val conn = (URL("$BREACH_API?email=$enc").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SolWhale-Android/" + com.solwhalelabs.app.BuildConfig.VERSION_NAME)
            }
            try {
                if (conn.responseCode !in 200..299) {
                    return ExposureItem(
                        title = "Breach lookup unavailable",
                        detail = "Could not reach the breach check right now. Try again shortly.",
                        level = ExposureLevel.LOW,
                        action = "Retry when online.",
                    )
                }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val obj = JSONObject(body)
                val count = obj.optInt("count", 0)
                val arr = obj.optJSONArray("breaches")
                if (count > 0 && arr != null && arr.length() > 0) {
                    val names = (0 until arr.length().coerceAtMost(5)).mapNotNull { i ->
                        val b = arr.optJSONObject(i) ?: return@mapNotNull null
                        val n = b.optString("name").ifBlank { return@mapNotNull null }
                        val d = b.optString("date").take(4)
                        if (d.isNotBlank()) "$n ($d)" else n
                    }
                    ExposureItem(
                        title = "Found in $count known breach" + (if (count == 1) "" else "es"),
                        detail = "Exposed in: " + names.joinToString(", "),
                        level = ExposureLevel.HIGH,
                        action = "Change passwords on affected accounts and enable 2FA.",
                    )
                } else {
                    ExposureItem(
                        title = "No known breaches returned",
                        detail = "No breach records matched $email.",
                        level = ExposureLevel.LOW,
                        action = "Keep using unique passwords and 2FA.",
                    )
                }
            } finally {
                conn.disconnect()
            }
        } catch (_: Exception) {
            ExposureItem(
                title = "Breach lookup unavailable",
                detail = "Could not reach the breach check right now. Try again shortly.",
                level = ExposureLevel.LOW,
                action = "Retry when online.",
            )
        }
    }
}
