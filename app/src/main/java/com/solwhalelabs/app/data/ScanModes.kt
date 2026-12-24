package com.solwhalelabs.app.data

/** What tapping a "Scan modes" row does. */
enum class ScanModeAction { SELECT, OPEN_WIFI_RADAR, OPEN_SHADOW_MAP }

/** One row of the Scan tab "Scan modes" grouped card, in display order. */
data class ScanMode(
    val id: String,
    val title: String,
    val subtitle: String,
    val action: ScanModeAction,
    /** Check the top scan bar runs while this mode is selected (SELECT rows only). */
    val check: CheckType? = null,
)

object ScanModes {
    val DEFAULT_CHECK: CheckType = CheckType.WEBSITE

    val rows: List<ScanMode> = listOf(
        ScanMode("website", "Website & Email", "Check hijacking, spoofing & DDoS", ScanModeAction.SELECT, CheckType.WEBSITE),
        ScanMode("ai_app", "AI App", "Spot leaked keys & exposed routes", ScanModeAction.SELECT, CheckType.AI_APP),
        ScanMode("store", "Online Store", "Check checkout & domain hijacking", ScanModeAction.SELECT, CheckType.STORE),
        ScanMode("wifi_router", "Wi-Fi & Router", "Inspect local network & ports", ScanModeAction.OPEN_WIFI_RADAR),
        ScanMode("wallet", "Wallet", "Check token & approval exposure", ScanModeAction.SELECT, CheckType.WALLET),
        ScanMode("shadow_map", "Attack-Surface Shadow Map", "Map exposed domains & mail", ScanModeAction.OPEN_SHADOW_MAP),
    )

    /** Mode-aware placeholder for the unified scan bar. */
    fun placeholderFor(check: CheckType): String = when (check) {
        CheckType.WEBSITE -> "Enter domain, URL, or wallet..."
        CheckType.AI_APP -> "Enter AI app URL..."
        CheckType.STORE -> "Enter store domain..."
        CheckType.WIFI_ROUTER -> "Use the checklist below"
        CheckType.WALLET -> "Paste Solana or 0x wallet address"
        CheckType.PACKAGES -> "Enter repo URL or package.json"
        CheckType.BREACH -> "Enter email address..."
    }

    /** Shadow Map link, carrying the typed domain when the scan bar holds one. */
    fun shadowMapUrl(query: String): String {
        val domain = DomainDetector.normaliseDomain(query)
        return if (domain != null) ToolDirectory.SITE + "/shadow-map/?domain=" + domain
        else ToolDirectory.SITE + "/shadow-map/"
    }
}
