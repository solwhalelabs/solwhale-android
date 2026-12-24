package com.solwhalelabs.app.data

object InputGuard {
    const val SECRET_REJECT_MESSAGE =
        "Never paste a seed phrase or private key. Paste only your wallet address."

    private val SOL_ADDRESS_REGEX = Regex("^[1-9A-HJ-NP-Za-km-z]{32,44}$")
    private val EVM_ADDRESS_REGEX = Regex("^0x[a-fA-F0-9]{40}$")
    private val HEX_64_REGEX = Regex("^[a-fA-F0-9]{64}$")
    private val HEX_128_REGEX = Regex("^[a-fA-F0-9]{128}$")
    private val BASE58_SECRET_REGEX = Regex("^[1-9A-HJ-NP-Za-km-z]{64,}$")
    private val BYTE_ARRAY_KEY_REGEX = Regex("^\\[?\\s*\\d{1,3}(\\s*,\\s*\\d{1,3}){31,}\\s*]?$")
    private val EXT_PRIV_KEY_REGEX = Regex("^(xprv|yprv|zprv)", RegexOption.IGNORE_CASE)
    private val WORD_ONLY_REGEX = Regex("^[a-zA-Z]+$")
    private val EMAIL_REGEX = Regex(
        "^[a-zA-Z0-9.!#\$%&'*+/=?^_`{|}~-]+@[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(?:\\.[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$"
    )
    private val GITHUB_REPO_REGEX = Regex("^https://github\\.com/([A-Za-z0-9_.-]+)/([A-Za-z0-9_.-]+)/?$")

    /**
     * Rejects 12/24-word seed phrases, 64/128-hex EVM private keys, base58 Solana secret keys,
     * byte-array keys, and extended private keys locally before any network request is made.
     */
    fun looksLikeWalletSecret(raw: String): Boolean {
        val s = raw.trim()
        if (s.isEmpty()) return false
        val words = s.split(Regex("[\\s,]+")).filter { it.isNotEmpty() }
        if (words.size >= 12 && words.all { WORD_ONLY_REGEX.matches(it) }) return true
        if (BYTE_ARRAY_KEY_REGEX.matches(s)) return true
        val hex = s.removePrefix("0x").removePrefix("0X")
        if (HEX_64_REGEX.matches(hex) || HEX_128_REGEX.matches(hex)) return true
        if (BASE58_SECRET_REGEX.matches(s)) return true
        if (EXT_PRIV_KEY_REGEX.containsMatchIn(s)) return true
        return false
    }

    fun detectWalletChain(address: String): String {
        val trimmed = address.trim()
        return if (trimmed.startsWith("0x", ignoreCase = true)) "ethereum" else "solana"
    }

    fun isValidSolanaAddress(address: String): Boolean = SOL_ADDRESS_REGEX.matches(address.trim())

    fun isValidEvmAddress(address: String): Boolean = EVM_ADDRESS_REGEX.matches(address.trim())

    fun sanitizeUrl(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048 || trimmed.any { it.isWhitespace() }) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            "https://$trimmed"
        }
        val afterScheme = withScheme.substringAfter("://")
        val host = afterScheme.substringBefore("/").substringBefore("?").substringBefore("#").substringBefore(":")
        if (host.isEmpty() || !host.contains(".") || host.startsWith(".") || host.endsWith(".")) return null
        return withScheme
    }

    fun isValidEmail(raw: String): Boolean {
        val s = raw.trim().lowercase()
        return s.length in 5..254 && EMAIL_REGEX.matches(s)
    }

    fun isValidGithubRepoUrl(raw: String): Boolean {
        val match = GITHUB_REPO_REGEX.matchEntire(raw.trim()) ?: return false
        val owner = match.groupValues[1]
        val repo = match.groupValues[2]
        return owner != "." && owner != ".." && repo != "." && repo != ".."
    }

    fun scrubJargon(text: String): String {
        return text
            .replace(Regex("Security Headers\\s*&\\s*HTTPS", RegexOption.IGNORE_CASE), "Browser & Account Defence")
            .replace(Regex("security headers", RegexOption.IGNORE_CASE), "browser account protection")
            .replace(Regex("missing headers", RegexOption.IGNORE_CASE), "missing browser protections")
    }
}
