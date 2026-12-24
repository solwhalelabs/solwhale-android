package com.solwhalelabs.app.tools.spoof

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

enum class SpoofRiskLevel(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    CRITICAL("Critical"),
}

data class SpfAnalysis(
    val present: Boolean,
    val record: String?,
    val policy: String,
    val strong: Boolean,
)

data class DmarcAnalysis(
    val present: Boolean,
    val record: String?,
    val policy: String,
    val pct: Int?,
    val subdomainPolicy: String?,
    val strong: Boolean,
)

data class DkimAnalysis(
    val foundSelectors: List<String>,
)

data class SpoofDomainReport(
    val domain: String,
    val risk: SpoofRiskLevel,
    val headline: String,
    val spf: SpfAnalysis,
    val dmarc: DmarcAnalysis,
    val dkim: DkimAnalysis,
    val fixSteps: List<String>,
    val recommendedDmarcRecord: String,
)

/**
 * Pure-Kotlin passive SPF / DKIM / DMARC analyzer for Spoof-a-CEO Simulator.
 * 100% passive DNS lookups via Cloudflare DoH — never sends spoofed email.
 */
object SpoofDomainAnalyzer {
    private const val DOH_URL = "https://cloudflare-dns.com/dns-query"
    private const val TIMEOUT_MS = 8_000
    private val DOMAIN_REGEX = Regex("""^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")
    val COMMON_DKIM_SELECTORS = listOf("default", "google", "selector1", "selector2", "k1", "mail")

    fun normaliseDomain(raw: String): String? {
        var s = raw.trim().lowercase(Locale.ROOT)
        if (s.contains("@")) s = s.substringAfter("@")
        s = s.removePrefix("https://").removePrefix("http://")
            .substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
            .trimEnd('.')
        return if (DOMAIN_REGEX.matches(s)) s else null
    }

    fun parseSpf(txtRecords: List<String>): SpfAnalysis {
        val spf = txtRecords.firstOrNull { it.trim().lowercase(Locale.ROOT).startsWith("v=spf1") }
            ?: return SpfAnalysis(false, null, "Missing SPF record", false)
        val lower = spf.lowercase(Locale.ROOT)
        return when {
            lower.contains("+all") -> SpfAnalysis(true, spf, "Allows any sender (+all)", false)
            lower.contains("-all") -> SpfAnalysis(true, spf, "Strict reject (-all)", true)
            lower.contains("~all") -> SpfAnalysis(true, spf, "Soft fail (~all)", false)
            lower.contains("?all") -> SpfAnalysis(true, spf, "Neutral (?all)", false)
            else -> SpfAnalysis(true, spf, "No explicit all rule", false)
        }
    }

    fun parseDmarc(txtRecords: List<String>): DmarcAnalysis {
        val dmarc = txtRecords.firstOrNull { it.trim().lowercase(Locale.ROOT).startsWith("v=dmarc1") }
            ?: return DmarcAnalysis(false, null, "Missing DMARC record", null, null, false)
        val lower = dmarc.lowercase(Locale.ROOT)
        val policy = Regex("""(?:^|[;\s])p=([a-z]+)""").find(lower)?.groupValues?.get(1) ?: "none"
        val sp = Regex("""(?:^|[;\s])sp=([a-z]+)""").find(lower)?.groupValues?.get(1)
        val pct = Regex("""(?:^|[;\s])pct=(\d+)""").find(lower)?.groupValues?.get(1)?.toIntOrNull()
        val label = when (policy) {
            "reject" -> "Reject forged mail (p=reject)"
            "quarantine" -> "Quarantine forged mail (p=quarantine)"
            else -> "Monitor only (p=none)"
        }
        val strong = policy == "reject" && (pct == null || pct == 100)
        return DmarcAnalysis(true, dmarc, label, pct, sp, strong)
    }

    fun evaluate(
        domain: String,
        spfTxts: List<String>,
        dmarcTxts: List<String>,
        foundDkimSelectors: List<String>,
    ): SpoofDomainReport {
        val spf = parseSpf(spfTxts)
        val dmarc = parseDmarc(dmarcTxts)
        val dkim = DkimAnalysis(foundDkimSelectors.distinct())

        val risk = when {
            !spf.present && !dmarc.present -> SpoofRiskLevel.CRITICAL
            spf.policy.contains("+all") -> SpoofRiskLevel.CRITICAL
            !dmarc.present || dmarc.policy.contains("p=none") -> SpoofRiskLevel.HIGH
            dmarc.policy.contains("p=quarantine") || !spf.strong || dkim.foundSelectors.isEmpty() -> SpoofRiskLevel.MEDIUM
            else -> SpoofRiskLevel.LOW
        }

        val headline = when (risk) {
            SpoofRiskLevel.CRITICAL -> "An attacker can easily forge CEO or invoice emails from @$domain."
            SpoofRiskLevel.HIGH -> "Forged emails from @$domain are not blocked by an enforced DMARC rule."
            SpoofRiskLevel.MEDIUM -> "Basic spoofing rules exist on $domain, but stricter enforcement will close remaining gaps."
            SpoofRiskLevel.LOW -> "Strong anti-spoofing rules are active on $domain."
        }

        val fixes = buildList {
            if (!spf.present) {
                add("Publish an SPF TXT record on $domain listing only your authorised mail senders and ending with -all.")
            } else if (!spf.strong) {
                add("Tighten your SPF record from ${spf.policy} to -all once all legitimate senders are listed.")
            }
            if (!dmarc.present) {
                add("Add a DMARC TXT record at _dmarc.$domain starting with p=quarantine and moving to p=reject.")
            } else if (!dmarc.strong) {
                add("Upgrade _dmarc.$domain to p=reject with pct=100 so receiving inboxes block forged CEO mail.")
            }
            if (dkim.foundSelectors.isEmpty()) {
                add("Enable DKIM signing in your mail provider (Google Workspace, Microsoft 365, or transactional mail) so messages carry cryptographic signatures.")
            }
            if (isEmpty()) {
                add("Keep SPF, DKIM, and DMARC records updated whenever you add or retire a mail sender.")
            }
        }

        val recommended = """_dmarc.$domain  TXT  "v=DMARC1; p=reject; sp=reject; adkim=s; aspf=s; pct=100""""
        return SpoofDomainReport(
            domain = domain,
            risk = risk,
            headline = headline,
            spf = spf,
            dmarc = dmarc,
            dkim = dkim,
            fixSteps = fixes,
            recommendedDmarcRecord = recommended,
        )
    }

    suspend fun inspectDomain(raw: String): SpoofDomainReport? = withContext(Dispatchers.IO) {
        val domain = normaliseDomain(raw) ?: return@withContext null
        val spfTxts = queryTxt(domain) ?: return@withContext null
        val dmarcTxts = queryTxt("_dmarc.$domain") ?: return@withContext null
        val dkimFound = COMMON_DKIM_SELECTORS.filter { sel ->
            queryTxt("$sel._domainkey.$domain").orEmpty().any { Regex("""\bp\s*=\s*[A-Za-z0-9+/]{16,}""").containsMatchIn(it) }
        }
        evaluate(domain, spfTxts, dmarcTxts, dkimFound)
    }

    /** Returns null on network / DNS-over-HTTPS error so callers surface an error instead of a false CRITICAL verdict. */
    private fun queryTxt(name: String): List<String>? {
        return try {
        val enc = URLEncoder.encode(name, "UTF-8")
        val conn = (URL("$DOH_URL?name=$enc&type=TXT").openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/dns-json")
        }
        try {
            if (conn.responseCode !in 200..299) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val arr = JSONObject(body).optJSONArray("Answer") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val data = arr.optJSONObject(i)?.optString("data")?.trim()?.replace("\" \"", "")?.trim('"').orEmpty()
                    if (data.isNotEmpty()) add(data)
                }
            }
        } finally {
            conn.disconnect()
        }
        } catch (_: Exception) {
            null
        }
    }
}
