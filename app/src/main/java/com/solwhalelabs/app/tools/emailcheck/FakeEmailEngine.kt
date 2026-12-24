package com.solwhalelabs.app.tools.emailcheck

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

enum class EmailCheckLevel(val label: String) {
    HIGH("High Risk"),
    CAUTION("Caution"),
    NO_RED_FLAGS("No Red Flags"),
}

data class EmailIndicator(
    val level: EmailCheckLevel,
    val title: String,
    val detail: String,
)

data class EmailCheckResult(
    val mode: String,
    val target: String,
    val level: EmailCheckLevel,
    val headline: String,
    val facts: List<Pair<String, String>>,
    val indicators: List<EmailIndicator>,
)

data class SpfAssessment(val present: Boolean, val allQualifier: String?, val summary: String)
data class DmarcAssessment(val present: Boolean, val policy: String?, val summary: String)

/** Passive sender-domain DNS posture and on-device raw header analysis. */
object FakeEmailEngine {

    private val DOMAIN_REGEX = Regex("^(?=.{4,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,24}$")

    private val BRANDS = listOf(
        "paypal", "apple", "amazon", "microsoft", "google", "netflix", "hmrc", "royalmail",
        "dhl", "barclays", "hsbc", "lloyds", "monzo", "revolut", "coinbase", "binance",
    )

    fun normaliseDomain(raw: String): String? {
        var d = raw.trim().lowercase(Locale.ROOT)
        if (d.isEmpty()) return null
        if (d.contains("@")) d = d.substringAfterLast("@")
        d = d.removePrefix("https://").removePrefix("http://").substringBefore("/").trimEnd('.')
        if (d.startsWith("www.")) d = d.removePrefix("www.")
        return if (DOMAIN_REGEX.matches(d)) d else null
    }

    fun looksLikeHeaders(raw: String): Boolean {
        val lower = raw.lowercase(Locale.ROOT)
        return raw.contains("\n") && listOf("from:", "return-path:", "received:", "authentication-results:", "reply-to:", "subject:")
            .any { lower.lineSequence().any { l -> l.trimStart().startsWith(it) } }
    }

    // ── DNS mode ────────────────────────────────────────────────────────────

    suspend fun lookupTxt(name: String): List<String> = withContext(Dispatchers.IO) {
        val url = "https://cloudflare-dns.com/dns-query?name=" + URLEncoder.encode(name, "UTF-8") + "&type=TXT"
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 5000
            readTimeout = 5000
            setRequestProperty("Accept", "application/dns-json")
        }
        try {
            if (conn.responseCode != 200) error("DNS lookup returned HTTP ${conn.responseCode}.")
            val body = conn.inputStream.bufferedReader().use { it.readText().take(200_000) }
            parseDohTxt(body)
        } finally {
            conn.disconnect()
        }
    }

    fun parseDohTxt(body: String): List<String> {
        val json = JSONObject(body)
        val answers = json.optJSONArray("Answer") ?: return emptyList()
        val out = mutableListOf<String>()
        for (i in 0 until answers.length()) {
            val a = answers.optJSONObject(i) ?: continue
            if (a.optInt("type", -1) != 16) continue
            val data = a.optString("data", "")
            out += data.replace("\" \"", "").trim('"')
        }
        return out
    }

    fun assessSpf(txtRecords: List<String>): SpfAssessment {
        val spf = txtRecords.firstOrNull { it.trim().lowercase(Locale.ROOT).startsWith("v=spf1") }
            ?: return SpfAssessment(false, null, "No SPF record")
        val tokens = spf.lowercase(Locale.ROOT).split(Regex("\\s+"))
        val all = tokens.lastOrNull { it.endsWith("all") && it.length <= 4 }
        val summary = when (all) {
            "-all" -> "SPF present, strict (-all)"
            "~all" -> "SPF present, soft fail (~all)"
            "?all" -> "SPF present, neutral (?all)"
            "+all" -> "SPF present but allows any sender (+all)"
            else -> "SPF present, no clear 'all' rule"
        }
        return SpfAssessment(true, all, summary)
    }

    fun assessDmarc(txtRecords: List<String>): DmarcAssessment {
        val dmarc = txtRecords.firstOrNull { it.trim().lowercase(Locale.ROOT).startsWith("v=dmarc1") }
            ?: return DmarcAssessment(false, null, "No DMARC record")
        val policy = Regex("(?:^|;)\\s*p\\s*=\\s*(none|quarantine|reject)", RegexOption.IGNORE_CASE)
            .find(dmarc)?.groupValues?.get(1)?.lowercase(Locale.ROOT)
        val summary = when (policy) {
            "reject" -> "DMARC p=reject (spoofed mail is rejected)"
            "quarantine" -> "DMARC p=quarantine (spoofed mail goes to spam)"
            "none" -> "DMARC p=none (monitoring only)"
            else -> "DMARC present, no policy found"
        }
        return DmarcAssessment(true, policy, summary)
    }

    fun evaluateDomain(domain: String, spfTxt: List<String>, dmarcTxt: List<String>): EmailCheckResult {
        val spf = assessSpf(spfTxt)
        val dmarc = assessDmarc(dmarcTxt)
        val indicators = mutableListOf<EmailIndicator>()
        if (!spf.present) {
            indicators += EmailIndicator(EmailCheckLevel.CAUTION, "No SPF record", "Receiving mail servers cannot check which servers may send for $domain.")
        } else if (spf.allQualifier == "+all") {
            indicators += EmailIndicator(EmailCheckLevel.HIGH, "SPF allows any sender", "The SPF record ends in +all, so any server passes the SPF check.")
        }
        if (!dmarc.present) {
            indicators += EmailIndicator(EmailCheckLevel.CAUTION, "No DMARC record", "Without DMARC, receivers have no instruction to reject mail that fakes $domain.")
        } else if (dmarc.policy == "none") {
            indicators += EmailIndicator(EmailCheckLevel.CAUTION, "DMARC is monitoring only", "p=none does not ask receivers to quarantine or reject spoofed mail.")
        }
        val level = when {
            indicators.any { it.level == EmailCheckLevel.HIGH } -> EmailCheckLevel.HIGH
            indicators.isNotEmpty() -> EmailCheckLevel.CAUTION
            else -> EmailCheckLevel.NO_RED_FLAGS
        }
        val headline = when (level) {
            EmailCheckLevel.HIGH -> "$domain can be spoofed easily. Treat payment requests from it with suspicion."
            EmailCheckLevel.CAUTION -> "$domain has gaps in its email sender protection."
            EmailCheckLevel.NO_RED_FLAGS -> "$domain publishes SPF and an enforcing DMARC policy."
        }
        return EmailCheckResult(
            mode = "domain",
            target = domain,
            level = level,
            headline = headline,
            facts = listOf("SPF" to spf.summary, "DMARC" to dmarc.summary),
            indicators = indicators,
        )
    }

    suspend fun checkDomain(domain: String): EmailCheckResult {
        val spf = lookupTxt(domain)
        val dmarc = lookupTxt("_dmarc.$domain")
        return evaluateDomain(domain, spf, dmarc)
    }

    // ── Header mode ─────────────────────────────────────────────────────────

    fun unfoldHeaders(raw: String): List<Pair<String, String>> {
        val lines = raw.replace("\r\n", "\n").split("\n")
        val joined = mutableListOf<String>()
        for (line in lines) {
            if (line.isEmpty()) {
                if (joined.isNotEmpty()) break // end of header block
                continue
            }
            if ((line.startsWith(" ") || line.startsWith("\t")) && joined.isNotEmpty()) {
                joined[joined.size - 1] = joined.last() + " " + line.trim()
            } else {
                joined += line
            }
        }
        return joined.mapNotNull { l ->
            val idx = l.indexOf(':')
            if (idx <= 0) null else l.substring(0, idx).trim().lowercase(Locale.ROOT) to l.substring(idx + 1).trim()
        }
    }

    fun domainOfAddress(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val angle = Regex("<([^>]+)>").findAll(value).lastOrNull()?.groupValues?.get(1) ?: value
        val at = angle.lastIndexOf('@')
        if (at < 0) return null
        return angle.substring(at + 1).trim().trim('>', '"', ' ', ';').lowercase(Locale.ROOT).ifEmpty { null }
    }

    fun analyseHeaders(raw: String): EmailCheckResult {
        val headers = unfoldHeaders(raw)
        fun first(name: String) = headers.firstOrNull { it.first == name }?.second
        val fromDomain = domainOfAddress(first("from"))
        val replyToDomain = domainOfAddress(first("reply-to"))
        val returnPathDomain = domainOfAddress(first("return-path"))
        val auth = headers.filter { it.first == "authentication-results" }.joinToString(" ") { it.second }.lowercase(Locale.ROOT)
        val hasDkimSig = headers.any { it.first == "dkim-signature" }
        val indicators = mutableListOf<EmailIndicator>()

        if (fromDomain == null) {
            indicators += EmailIndicator(EmailCheckLevel.CAUTION, "No From address found", "Paste the full raw headers, including the From line.")
        }
        if (fromDomain != null && replyToDomain != null && replyToDomain != fromDomain) {
            indicators += EmailIndicator(EmailCheckLevel.HIGH, "Reply-To differs from From", "Replies would go to $replyToDomain instead of $fromDomain.")
        }
        if (fromDomain != null && returnPathDomain != null && returnPathDomain != fromDomain &&
            !returnPathDomain.endsWith(".$fromDomain")
        ) {
            indicators += EmailIndicator(EmailCheckLevel.CAUTION, "Return-Path differs from From", "Bounces go to $returnPathDomain, not $fromDomain.")
        }
        for (mech in listOf("spf", "dkim", "dmarc")) {
            val fail = Regex("\\b$mech=(fail|softfail|temperror|permerror|none)\\b").find(auth)
            if (fail != null && fail.groupValues[1] != "none" || (fail != null && mech == "dmarc")) {
                val verdict = fail!!.groupValues[1]
                val lvl = if (verdict == "fail") EmailCheckLevel.HIGH else EmailCheckLevel.CAUTION
                indicators += EmailIndicator(lvl, "${mech.uppercase(Locale.ROOT)} check: $verdict", "The receiving server reported $mech=$verdict for this message.")
            }
        }
        if (!hasDkimSig) {
            indicators += EmailIndicator(EmailCheckLevel.CAUTION, "No DKIM signature", "The message carries no DKIM-Signature header.")
        }
        if (fromDomain != null) {
            if (fromDomain.contains("xn--")) {
                indicators += EmailIndicator(EmailCheckLevel.HIGH, "Punycode sender domain", "$fromDomain uses punycode, which can imitate a familiar brand.")
            }
            val lookalike = BRANDS.firstOrNull { b ->
                val swapped = b.replace('l', '1').replace('o', '0')
                fromDomain.contains("$b-") || fromDomain.contains("-$b") || (swapped != b && fromDomain.contains(swapped))
            }
            if (lookalike != null) {
                indicators += EmailIndicator(EmailCheckLevel.HIGH, "Lookalike sender domain", "$fromDomain resembles '$lookalike' but is not the brand's own domain.")
            }
        }

        val level = when {
            indicators.any { it.level == EmailCheckLevel.HIGH } -> EmailCheckLevel.HIGH
            indicators.isNotEmpty() -> EmailCheckLevel.CAUTION
            else -> EmailCheckLevel.NO_RED_FLAGS
        }
        val headline = when (level) {
            EmailCheckLevel.HIGH -> "Spoofing red flags found. Do not act on payment or login requests in this email."
            EmailCheckLevel.CAUTION -> "Some sender checks did not pass. Confirm through a known contact route."
            EmailCheckLevel.NO_RED_FLAGS -> "From, Reply-To and authentication checks line up."
        }
        fun authShort(mech: String): String =
            Regex("\\b$mech=(pass|fail|softfail|neutral|none|temperror|permerror)\\b").find(auth)?.groupValues?.get(1) ?: "not reported"
        return EmailCheckResult(
            mode = "headers",
            target = fromDomain ?: "(unknown sender)",
            level = level,
            headline = headline,
            facts = listOf(
                "From domain" to (fromDomain ?: "—"),
                "Reply-To domain" to (replyToDomain ?: "—"),
                "Return-Path domain" to (returnPathDomain ?: "—"),
                "SPF" to authShort("spf"),
                "DKIM" to authShort("dkim"),
                "DMARC" to authShort("dmarc"),
                "DKIM-Signature" to if (hasDkimSig) "present" else "missing",
            ),
            indicators = indicators,
        )
    }
}
