package com.solwhalelabs.app.tools.scam

enum class ScamVerdict(val label: String) {
    HIGH_RISK("High Risk"),
    SUSPICIOUS("Suspicious"),
    NO_COMMON_RED_FLAGS("No Common Red Flags"),
}

enum class IndicatorLevel(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
}

data class ScamIndicator(
    val level: IndicatorLevel,
    val title: String,
    val detail: String,
)

data class ScamScanResult(
    val verdict: ScamVerdict,
    val headline: String,
    val indicators: List<ScamIndicator>,
    val extractedUrls: List<String>,
) {
    fun shareSummary(): String = buildString {
        appendLine("SolWhale Scam Text & Link Scanner")
        appendLine("Verdict: ${verdict.label}")
        appendLine(headline)
        if (indicators.isNotEmpty()) {
            appendLine()
            indicators.take(5).forEach { appendLine("- ${it.title}: ${it.detail}") }
        }
        appendLine()
        appendLine("https://solwhalelabs.com/")
        append("@solwhalelabs")
    }
}

/**
 * 100% on-device heuristic analyser for suspicious SMS, WhatsApp, email, and link messages.
 * Makes zero network requests and stores nothing on disk.
 */
object ScamScannerEngine {

    private val URL_REGEX = Regex(
        """(?:https?://[^\s<>'"()]+)|(?:\b(?:www\.)?[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.(?:com|net|org|co\.uk|uk|io|app|xyz|top|click|tk|ml|ga|cf|gq|zip|mov|icu|work|buzz|info|online|site|shop|link|ly|me|to|gy|gd|at)(?:/[^\s<>'"()]*)?)""",
        RegexOption.IGNORE_CASE,
    )

    private val IPV4_HOST = Regex("""^(?:\d{1,3}\.){3}\d{1,3}$""")

    private val URL_SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "rb.gy", "cutt.ly", "is.gd", "ow.ly",
        "shorturl.at", "rebrand.ly", "tiny.cc", "buff.ly", "s.id", "lnkd.in",
        "v.gd", "clck.ru", "soo.gd", "t.ly",
    )

    private val RISKY_TLDS = setOf(
        "xyz", "top", "click", "tk", "ml", "ga", "cf", "gq", "zip", "mov",
        "icu", "work", "buzz", "loan", "win", "cam", "cfd", "sbs", "quest",
    )

    private val AUTH_PATH_KEYWORDS = listOf(
        "/login", "/signin", "/sign-in", "/verify", "/confirm", "/account",
        "/update", "/billing", "/password", "/otp", "/wallet", "/connect",
        "/claim", "/unlock", "/suspended", "/restore", "/kyc", "/secure",
    )

    private val BRAND_DOMAINS: Map<String, Set<String>> = mapOf(
        "paypal" to setOf("paypal.com", "paypal.me"),
        "apple" to setOf("apple.com", "icloud.com"),
        "amazon" to setOf("amazon.com", "amazon.co.uk", "amzn.to"),
        "microsoft" to setOf("microsoft.com", "live.com", "outlook.com", "office.com"),
        "google" to setOf("google.com", "accounts.google.com"),
        "netflix" to setOf("netflix.com"),
        "whatsapp" to setOf("whatsapp.com", "wa.me"),
        "hmrc" to setOf("gov.uk"),
        "dvla" to setOf("gov.uk"),
        "royalmail" to setOf("royalmail.com"),
        "dhl" to setOf("dhl.com", "dhl.co.uk"),
        "fedex" to setOf("fedex.com"),
        "usps" to setOf("usps.com"),
        "barclays" to setOf("barclays.co.uk", "barclays.com"),
        "hsbc" to setOf("hsbc.co.uk", "hsbc.com"),
        "lloyds" to setOf("lloydsbank.com", "lloydsbank.co.uk"),
        "monzo" to setOf("monzo.com"),
        "revolut" to setOf("revolut.com"),
        "metamask" to setOf("metamask.io"),
        "phantom" to setOf("phantom.app", "phantom.com"),
        "coinbase" to setOf("coinbase.com"),
        "binance" to setOf("binance.com"),
    )

    private val LOOKALIKE_BRANDS = listOf(
        "paypa1", "app1e", "amaz0n", "micros0ft", "g00gle", "netf1ix",
        "r0yalmail", "barc1ays", "c0inbase", "metamask-", "phantom-",
        "paypal-", "apple-", "hmrc-", "royalmail-", "dhl-", "amazon-",
        "coinbase-", "binance-", "revolut-", "monzo-", "lloyds-", "hsbc-",
    )

    private val URGENT_PHRASES = listOf(
        "account suspended" to "Claims your account is suspended to rush a click.",
        "account has been suspended" to "Claims your account is suspended to rush a click.",
        "account locked" to "Threatens an account lock to force immediate action.",
        "bank freeze" to "Threatens a bank freeze — common banking phishing lure.",
        "frozen your account" to "Threatens an account freeze to panic the recipient.",
        "unusual activity" to "Common impersonation opener used in credential-harvesting texts.",
        "unauthorised transaction" to "Urgent payment alert frequently used in bank impersonation.",
        "unauthorized transaction" to "Urgent payment alert frequently used in bank impersonation.",
        "verify immediately" to "High-pressure urgency demand.",
        "act now" to "Artificial urgency designed to bypass careful checking.",
        "within 24 hours" to "Short deadline tactic used to rush victims.",
        "within 12 hours" to "Short deadline tactic used to rush victims.",
        "final warning" to "Coercive final-notice wording.",
        "customs fee" to "Classic fake parcel customs-fee smishing lure.",
        "missed parcel" to "Common delivery-scam SMS lure.",
        "missed delivery" to "Common delivery-scam SMS lure.",
        "redelivery fee" to "Delivery-fee payment lure commonly harvesting card details.",
        "unpaid toll" to "Common road-toll payment smishing lure.",
        "tax refund" to "Tax-rebate impersonation lure targeting banking details.",
        "hmrc refund" to "HMRC impersonation lure targeting banking details.",
        "irs refund" to "Tax-agency impersonation lure targeting banking details.",
    )

    private val SECRET_HARVEST_PHRASES = listOf(
        "seed phrase" to "Asks for a wallet seed phrase — legitimate services never request this.",
        "recovery phrase" to "Asks for a recovery phrase — sharing it hands over full wallet control.",
        "12-word" to "References a 12-word recovery phrase.",
        "24-word" to "References a 24-word recovery phrase.",
        "private key" to "Asks for a private key — never share a private key with anyone.",
        "wallet sync" to "Common crypto drainer lure ('sync' or 'validate' wallet).",
        "sync your wallet" to "Common crypto drainer lure asking you to connect or enter a phrase.",
        "validate wallet" to "Common crypto drainer lure.",
        "airdrop claim" to "Crypto airdrop claim lure often linked to wallet drainers.",
        "claim your airdrop" to "Crypto airdrop claim lure often linked to wallet drainers.",
        "connect wallet" to "Prompts you to connect a crypto wallet to an untrusted site.",
        "double your" to "Classic advance-fee / crypto giveaway scam wording.",
        "send me the code" to "Attempts to steal a one-time passcode (OTP) to hijack an account.",
        "share the otp" to "Attempts to steal a one-time passcode (OTP) to hijack an account.",
        "one-time code" to "Mentions a one-time verification code — watch for account takeover.",
    )

    fun extractUrls(text: String): List<String> {
        return URL_REGEX.findAll(text)
            .map { it.value.trimEnd('.', ',', ';', '!', '?', ')', ']') }
            .distinct()
            .toList()
    }

    fun extractHost(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val afterScheme = withScheme.substringAfter("://", "")
        if (afterScheme.isEmpty()) return null
        val authority = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#")
        val hostPort = authority.substringAfterLast("@")
        val host = hostPort.substringBefore(":").lowercase().trimEnd('.')
        return host.ifEmpty { null }
    }

    fun analyse(input: String): ScamScanResult {
        val text = input.trim()
        if (text.isEmpty()) {
            return ScamScanResult(
                verdict = ScamVerdict.NO_COMMON_RED_FLAGS,
                headline = "Paste a message or link to analyse.",
                indicators = emptyList(),
                extractedUrls = emptyList(),
            )
        }

        val lower = text.lowercase()
        val indicators = mutableListOf<ScamIndicator>()
        val seenKeys = mutableSetOf<String>()

        fun add(key: String, level: IndicatorLevel, title: String, detail: String) {
            if (seenKeys.add(key)) {
                indicators += ScamIndicator(level, title, detail)
            }
        }

        for ((phrase, reason) in SECRET_HARVEST_PHRASES) {
            if (lower.contains(phrase)) {
                add("secret:$phrase", IndicatorLevel.HIGH, "Sensitive credential or wallet lure", reason)
            }
        }

        var urgentHits = 0
        for ((phrase, reason) in URGENT_PHRASES) {
            if (lower.contains(phrase)) {
                urgentHits++
                add("urgent:$phrase", IndicatorLevel.MEDIUM, "Urgent or coercive phishing language", "'$phrase' — $reason")
            }
        }

        val urls = extractUrls(text)
        for (rawUrl in urls) {
            val urlLower = rawUrl.lowercase()
            val afterScheme = if (urlLower.contains("://")) urlLower.substringAfter("://") else urlLower
            val authority = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#")

            if (authority.contains("@")) {
                add(
                    "userinfo:$rawUrl",
                    IndicatorLevel.HIGH,
                    "Deceptive '@' address in link",
                    "The text before '@' in '$rawUrl' is ignored as a destination — browsers open the host after '@'.",
                )
            }

            val host = extractHost(rawUrl) ?: continue
            val bareHost = host.removePrefix("www.")

            if (bareHost.contains("xn--") || bareHost.any { it.code > 127 }) {
                add(
                    "punycode:$bareHost",
                    IndicatorLevel.HIGH,
                    "Lookalike punycode / non-ASCII domain",
                    "'$bareHost' uses internationalised characters that can imitate a familiar brand.",
                )
            }

            if (IPV4_HOST.matches(bareHost)) {
                add(
                    "rawip:$bareHost",
                    IndicatorLevel.HIGH,
                    "Raw IP address link",
                    "'$bareHost' points to a numeric IP instead of a normal brand domain.",
                )
            }

            if (bareHost in URL_SHORTENERS) {
                add(
                    "shortener:$bareHost",
                    IndicatorLevel.MEDIUM,
                    "Shortened link hides real destination",
                    "'$bareHost' conceals where the link actually goes. Inspect it in QR & Link Detonator first.",
                )
            }

            val tld = bareHost.substringAfterLast(".", "")
            if (tld in RISKY_TLDS) {
                add(
                    "tld:$tld",
                    IndicatorLevel.MEDIUM,
                    "High-abuse top-level domain (.$tld)",
                    "'$bareHost' uses .$tld, which is frequently seen in disposable phishing campaigns.",
                )
            }

            val matchedLookalike = LOOKALIKE_BRANDS.firstOrNull { bareHost.contains(it) }
            if (matchedLookalike != null) {
                val brandKey = matchedLookalike.trimEnd('-').replace('1', 'l').replace('0', 'o')
                val official = BRAND_DOMAINS[brandKey].orEmpty()
                val isOfficial = official.any { bareHost == it || bareHost.endsWith(".$it") }
                if (!isOfficial) {
                    add(
                        "lookalike:$bareHost",
                        IndicatorLevel.HIGH,
                        "Brand-spoofing lookalike domain",
                        "'$bareHost' resembles a known brand name on an unofficial domain.",
                    )
                }
            } else {
                for ((brand, officialDomains) in BRAND_DOMAINS) {
                    val isOfficial = officialDomains.any { bareHost == it || bareHost.endsWith(".$it") }
                    if (!isOfficial && bareHost.contains(brand)) {
                        add(
                            "brand:$brand:$bareHost",
                            IndicatorLevel.HIGH,
                            "Possible brand impersonation domain",
                            "'$bareHost' includes '$brand' but is not an official ${officialDomains.first()} domain.",
                        )
                    }
                }
            }

            if (urlLower.startsWith("http://")) {
                add(
                    "http:$bareHost",
                    IndicatorLevel.MEDIUM,
                    "Unencrypted HTTP link",
                    "'$rawUrl' does not use HTTPS encryption.",
                )
            }

            val pathPart = "/" + afterScheme.substringAfter("/", "")
            val matchedAuth = AUTH_PATH_KEYWORDS.firstOrNull { pathPart.contains(it) }
            if (matchedAuth != null) {
                add(
                    "authpath:$bareHost:$matchedAuth",
                    IndicatorLevel.MEDIUM,
                    "Login or credential path in unsolicited link",
                    "'$bareHost' links directly to '$matchedAuth' — open official apps or bookmarks instead of message links.",
                )
            }
        }

        if (urgentHits > 0 && urls.isNotEmpty()) {
            add(
                "combo:urgent-link",
                IndicatorLevel.HIGH,
                "Urgent pressure combined with a link",
                "Urgent wording paired with a clickable link is the classic smishing and phishing pattern.",
            )
        }

        val highCount = indicators.count { it.level == IndicatorLevel.HIGH }
        val medCount = indicators.count { it.level == IndicatorLevel.MEDIUM }

        val verdict = when {
            highCount >= 1 || medCount >= 3 -> ScamVerdict.HIGH_RISK
            medCount >= 1 -> ScamVerdict.SUSPICIOUS
            else -> ScamVerdict.NO_COMMON_RED_FLAGS
        }

        val headline = when (verdict) {
            ScamVerdict.HIGH_RISK -> "Strong phishing or scam indicators detected — do not tap links or reply."
            ScamVerdict.SUSPICIOUS -> "Suspicious patterns detected — check independently through an official app or bookmark."
            ScamVerdict.NO_COMMON_RED_FLAGS -> "No common phishing patterns matched. Still treat unexpected requests for money or codes with caution."
        }

        return ScamScanResult(
            verdict = verdict,
            headline = headline,
            indicators = indicators.sortedBy { if (it.level == IndicatorLevel.HIGH) 0 else 1 },
            extractedUrls = urls,
        )
    }
}
