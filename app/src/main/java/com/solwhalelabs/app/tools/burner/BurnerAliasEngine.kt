package com.solwhalelabs.app.tools.burner

import java.security.SecureRandom
import java.util.Locale

enum class AliasMode(val label: String) {
    PLUS_TAG("Plus alias (+tag)"),
    CUSTOM_DOMAIN("Custom domain"),
}

enum class AliasStatus(val label: String) {
    ACTIVE("Active"),
    LEAKED("Leaked"),
    RETIRED("Retired"),
}

data class BurnerAliasEntry(
    val id: String,
    val serviceName: String,
    val alias: String,
    val mode: AliasMode,
    val status: AliasStatus = AliasStatus.ACTIVE,
    val note: String = "",
    val createdAtMs: Long = System.currentTimeMillis(),
)

/** Pure-Kotlin on-device burner & plus-alias generator. Zero server storage. */
object BurnerAliasEngine {
    private val EMAIL_REGEX = Regex("""^[a-z0-9._%+-]+@(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")
    private val DOMAIN_REGEX = Regex("""^(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")

    fun normaliseServiceTag(raw: String): String {
        val cleaned = raw.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
        return cleaned.take(20).ifEmpty { "site" }
    }

    fun isValidBaseEmail(raw: String): Boolean = EMAIL_REGEX.matches(raw.trim().lowercase(Locale.ROOT))

    fun isValidDomain(raw: String): Boolean {
        val clean = raw.trim().lowercase(Locale.ROOT).removePrefix("https://").removePrefix("http://").substringBefore("/").trimEnd('.')
        return DOMAIN_REGEX.matches(clean)
    }

    fun generatePlusAlias(
        baseEmail: String,
        serviceName: String,
        rng: SecureRandom = SecureRandom(),
    ): String? {
        val clean = baseEmail.trim().lowercase(Locale.ROOT)
        if (!isValidBaseEmail(clean)) return null
        val local = clean.substringBefore("@").substringBefore("+")
        val domain = clean.substringAfter("@")
        val tag = normaliseServiceTag(serviceName)
        val suffix = String.format(Locale.ROOT, "%04d", rng.nextInt(10_000))
        return "$local+$tag.$suffix@$domain"
    }

    fun generateCustomDomainAlias(
        domain: String,
        serviceName: String,
        rng: SecureRandom = SecureRandom(),
    ): String? {
        val clean = domain.trim().lowercase(Locale.ROOT)
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .trimEnd('.')
        if (!DOMAIN_REGEX.matches(clean)) return null
        val tag = normaliseServiceTag(serviceName)
        val suffix = String.format(Locale.ROOT, "%04d", rng.nextInt(10_000))
        return "$tag.$suffix@$clean"
    }
}
