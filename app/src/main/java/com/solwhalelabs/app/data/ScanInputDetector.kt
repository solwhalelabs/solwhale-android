package com.solwhalelabs.app.data

/** Result of auto-detecting what the universal Scan bar was given. */
data class DetectedScan(
    val check: CheckType,
    /** For wallet input: "solana", "ethereum" (0x addresses default to Ethereum). */
    val walletChain: String = "solana",
)

/**
 * Auto-detects the scan type for the universal Scan search bar (v1.5.5):
 * Solana base58 or 0x EVM wallet address -> Wallet; AI app host -> AI App;
 * email, domain or URL -> Website & Email.
 */
object ScanInputDetector {
    val AI_APP_HOST_SUFFIXES: List<String> = listOf(
        ".lovable.app",
        ".lovableproject.com",
        ".vercel.app",
        ".replit.app",
        ".repl.co",
        ".bolt.new",
        ".bolt.host",
        ".netlify.app",
    )

    fun isAiAppInput(raw: String): Boolean {
        val host = DomainDetector.normaliseDomain(raw) ?: return false
        return AI_APP_HOST_SUFFIXES.any { host.endsWith(it) }
    }

    fun detect(raw: String): DetectedScan {
        val s = raw.trim()
        if (InputGuard.isValidEvmAddress(s)) return DetectedScan(CheckType.WALLET, "ethereum")
        if (InputGuard.isValidSolanaAddress(s)) {
            return DetectedScan(CheckType.WALLET, "solana")
        }
        if (isAiAppInput(s)) return DetectedScan(CheckType.AI_APP)
        return DetectedScan(CheckType.WEBSITE)
    }
}
