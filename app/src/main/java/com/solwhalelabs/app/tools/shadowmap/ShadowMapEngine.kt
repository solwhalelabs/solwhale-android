package com.solwhalelabs.app.tools.shadowmap

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class MailPosture(
    val hasSpf: Boolean,
    val spfRecord: String?,
    val hasDmarc: Boolean,
    val dmarcRecord: String?,
    val dmarcPolicy: String?,
    val hasDkimSelector: Boolean,
)

data class TlsProbeResult(
    val reachable: Boolean,
    val statusCode: Int?,
    val finalUrl: String?,
    val hasHsts: Boolean,
    val error: String? = null,
)

data class ShadowMapReport(
    val domain: String,
    val aRecords: List<String>,
    val aaaaRecords: List<String>,
    val mxRecords: List<String>,
    val nsRecords: List<String>,
    val caaRecords: List<String>,
    val txtRecords: List<String>,
    val mailPosture: MailPosture,
    val subdomains: List<String>,
    val tlsProbe: TlsProbeResult,
    val highlights: List<String>,
)

object ShadowMapEngine {
    private const val DOH_URL = "https://cloudflare-dns.com/dns-query"
    private const val CRTSH_URL = "https://crt.sh/"
    private const val TIMEOUT_MS = 10_000
    private val DOMAIN_REGEX = Regex("""^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")

    /** Normalises raw user input (URL or bare domain) into a clean lowercase apex/host domain. */
    fun normaliseDomain(raw: String): String? {
        var s = raw.trim().lowercase(Locale.ROOT)
        if (s.isEmpty()) return null
        s = s.removePrefix("https://").removePrefix("http://")
        s = s.substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
        s = s.trimEnd('.')
        if (!DOMAIN_REGEX.matches(s)) return null
        return s
    }

    /** Parses Cloudflare DoH JSON Answer entries. */
    fun parseDohAnswers(jsonBody: String): List<String> = runCatching {
        val obj = JSONObject(jsonBody)
        val arr = obj.optJSONArray("Answer") ?: return emptyList()
        buildList {
            for (i in 0 until arr.length()) {
                val data = arr.optJSONObject(i)?.optString("data")?.trim().orEmpty()
                if (data.isNotEmpty()) add(data.trim('"'))
            }
        }.distinct()
    }.getOrDefault(emptyList())

    /** Parses crt.sh JSON certificate entries into unique subdomains under the target domain. */
    fun parseCrtShSubdomains(jsonBody: String, domain: String, limit: Int = 60): List<String> = runCatching {
        val arr = JSONArray(jsonBody)
        val found = LinkedHashSet<String>()
        val suffix = "." + domain.lowercase(Locale.ROOT)
        for (i in 0 until arr.length()) {
            val nameVal = arr.optJSONObject(i)?.optString("name_value").orEmpty()
            for (line in nameVal.lines()) {
                val host = line.trim().lowercase(Locale.ROOT).removePrefix("*.")
                if (host == domain || host.endsWith(suffix)) {
                    if (DOMAIN_REGEX.matches(host)) found.add(host)
                }
                if (found.size >= limit) return@runCatching found.sorted()
            }
        }
        found.sorted()
    }.getOrDefault(emptyList())

    /** Evaluates SPF, DMARC, and DKIM posture from TXT records. */
    fun evaluateMailPosture(
        rootTxt: List<String>,
        dmarcTxt: List<String>,
        dkimTxt: List<String>,
    ): MailPosture {
        val spf = rootTxt.firstOrNull { it.lowercase(Locale.ROOT).startsWith("v=spf1") }
        val dmarc = dmarcTxt.firstOrNull { it.lowercase(Locale.ROOT).startsWith("v=dmarc1") }
        val policy = dmarc?.let {
            Regex("""\bp=([a-zA-Z]+)""").find(it)?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)
        }
        val hasDkim = dkimTxt.any { it.lowercase(Locale.ROOT).contains("v=dkim1") }
        return MailPosture(
            hasSpf = spf != null,
            spfRecord = spf,
            hasDmarc = dmarc != null,
            dmarcRecord = dmarc,
            dmarcPolicy = policy,
            hasDkimSelector = hasDkim,
        )
    }

    fun buildHighlights(
        aRecords: List<String>,
        mxRecords: List<String>,
        caaRecords: List<String>,
        mail: MailPosture,
        subdomains: List<String>,
        tls: TlsProbeResult,
    ): List<String> = buildList {
        if (!tls.reachable) {
            add("The secure website did not respond.")
        } else if (!tls.hasHsts) {
            add("The website does not ask browsers to always use the secure connection.")
        }
        if (mxRecords.isNotEmpty() && !mail.hasSpf) {
            add("This domain receives email but has no SPF record, so others may be able to send email pretending to be it.")
        }
        if (!mail.hasDmarc) {
            add("No DMARC record found, so fake emails from this domain are harder to stop.")
        } else if (mail.dmarcPolicy == "none") {
            add("DMARC is set to watch only; switching it to quarantine or reject would block fake emails.")
        }
        if (caaRecords.isEmpty()) {
            add("No CAA record limits which companies can issue security certificates for this domain.")
        }
        if (subdomains.size >= 15) {
            add("${subdomains.size} subdomains found — check older sites you no longer use.")
        }
        if (aRecords.isEmpty()) {
            add("No website address record was found for this domain.")
        }
        if (isEmpty()) {
            add("Domain records, the secure website, and email protection records are in place.")
        }
    }

    suspend fun scan(rawDomain: String): Result<ShadowMapReport> = withContext(Dispatchers.IO) {
        val domain = normaliseDomain(rawDomain)
            ?: return@withContext Result.failure(IllegalArgumentException("Enter a valid domain such as example.com"))
        val a = queryDoh(domain, "A")
        val aaaa = queryDoh(domain, "AAAA")
        val mx = queryDoh(domain, "MX")
        val ns = queryDoh(domain, "NS")
        val caa = queryDoh(domain, "CAA")
        val txt = queryDoh(domain, "TXT")
        val dmarcTxt = queryDoh("_dmarc.$domain", "TXT")
        val dkimTxt = queryDoh("default._domainkey.$domain", "TXT") +
            queryDoh("google._domainkey.$domain", "TXT") +
            queryDoh("selector1._domainkey.$domain", "TXT")
        val mail = evaluateMailPosture(txt, dmarcTxt, dkimTxt)
        val subs = queryCrtSh(domain)
        val tls = probeHttps(domain)
        val highlights = buildHighlights(a, mx, caa, mail, subs, tls)
        Result.success(
            ShadowMapReport(
                domain = domain,
                aRecords = a,
                aaaaRecords = aaaa,
                mxRecords = mx,
                nsRecords = ns,
                caaRecords = caa,
                txtRecords = txt,
                mailPosture = mail,
                subdomains = subs,
                tlsProbe = tls,
                highlights = highlights,
            ),
        )
    }

    private fun queryDoh(name: String, type: String): List<String> = runCatching {
        val qName = URLEncoder.encode(name, "UTF-8")
        val conn = (URL("$DOH_URL?name=$qName&type=$type").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/dns-json")
        }
        try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseDohAnswers(body)
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(emptyList())

    private fun queryCrtSh(domain: String): List<String> = runCatching {
        val q = URLEncoder.encode("%.$domain", "UTF-8")
        val conn = (URL("${CRTSH_URL}?q=$q&output=json").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SolWhaleAndroid/1.7")
        }
        try {
            if (conn.responseCode !in 200..299) return emptyList()
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            parseCrtShSubdomains(body, domain)
        } finally {
            conn.disconnect()
        }
    }.getOrDefault(emptyList())

    private fun probeHttps(domain: String): TlsProbeResult = runCatching {
        val conn = (URL("https://$domain/").openConnection() as HttpURLConnection).apply {
            requestMethod = "HEAD"
            instanceFollowRedirects = true
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("User-Agent", "SolWhaleAndroid/1.7")
        }
        try {
            val code = conn.responseCode
            val hsts = !conn.getHeaderField("Strict-Transport-Security").isNullOrBlank()
            TlsProbeResult(
                reachable = code in 100..599,
                statusCode = code,
                finalUrl = conn.url?.toString(),
                hasHsts = hsts,
            )
        } finally {
            conn.disconnect()
        }
    }.getOrElse { ex ->
        TlsProbeResult(reachable = false, statusCode = null, finalUrl = null, hasHsts = false, error = ex.message)
    }
}
