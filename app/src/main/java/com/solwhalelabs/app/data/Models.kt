package com.solwhalelabs.app.data

enum class CheckType(
    val id: String,
    val pillLabel: String,
    val title: String,
    val subtitle: String,
    val placeholder: String,
    val buttonLabel: String,
    val defaultPlanId: String,
) {
    WEBSITE(
        id = "website",
        pillLabel = "Website & Email",
        title = "Website & Email Hack Check",
        subtitle = "Checks account hijacking exposure, fake invoices, domain spoofing, leaked files, and DDoS hardening.",
        placeholder = "yourdomain.com",
        buttonLabel = "Run Check",
        defaultPlanId = "website-watchdog-19",
    ),
    AI_APP(
        id = "ai_app",
        pillLabel = "AI App",
        title = "AI-Built App Check",
        subtitle = "Checks Lovable, Bolt, v0, and Replit apps for exposed databases, leaked API keys, and open admin routes.",
        placeholder = "your-app.lovable.app",
        buttonLabel = "Run Check",
        defaultPlanId = "ai-app-lockdown-149",
    ),
    STORE(
        id = "store",
        pillLabel = "Store",
        title = "Store Hack Check",
        subtitle = "Checks WordPress, WooCommerce, and Shopify stores for checkout card skimmers and takeover risks.",
        placeholder = "yourstore.com",
        buttonLabel = "Run Check",
        defaultPlanId = "store-lockdown-149",
    ),
    WIFI_ROUTER(
        id = "wifi_router",
        pillLabel = "Wi-Fi & Router",
        title = "Wi-Fi, Router & Smart Camera Check",
        subtitle = "Interactive on-device checklist for router takeover ports, camera stream leaks, and home Wi-Fi defence.",
        placeholder = "",
        buttonLabel = "Build Action Plan",
        defaultPlanId = "ddos-bot-lockdown-249",
    ),
    WALLET(
        id = "wallet",
        pillLabel = "Wallet",
        title = "Crypto Wallet Drainer Check",
        subtitle = "Read-only check for Solana and EVM drainer approvals, delegates, and EIP-7702 delegation. Paste address only.",
        placeholder = "Paste Solana or 0x wallet address",
        buttonLabel = "Run Check",
        defaultPlanId = "website-watchdog-19",
    ),
    PACKAGES(
        id = "packages",
        pillLabel = "Packages",
        title = "Poisoned Package Check",
        subtitle = "Inspects a GitHub repo URL or pasted package.json for malicious install scripts and typosquat packages.",
        placeholder = "https://github.com/owner/repo or paste package.json",
        buttonLabel = "Run Check",
        defaultPlanId = "ai-app-lockdown-149",
    ),
    BREACH(
        id = "breach",
        pillLabel = "Breach",
        title = "Email Breach Check",
        subtitle = "Checks whether an email address appears in known credential leaks. Addresses are not stored or logged.",
        placeholder = "you@company.com",
        buttonLabel = "Run Check",
        defaultPlanId = "fake-invoice-lockdown-99",
    ),
}

enum class RiskLevel(val label: String, val rank: Int) {
    CRITICAL("Critical", 0),
    HIGH("High", 1),
    MEDIUM("Medium", 2),
    LOW("Low", 3),
    CLEAR("Clear", 4),
}

data class CheckItem(
    val id: String,
    val title: String,
    val risk: RiskLevel,
    val detail: String,
    val action: String,
)

data class ScanResult(
    val checkType: CheckType,
    val target: String,
    val headline: String,
    val summaryLine: String,
    val riskLevel: RiskLevel,
    val items: List<CheckItem>,
    val nextSteps: List<String>,
    val recommendedPlan: PlanItem?,
    val metadata: List<Pair<String, String>> = emptyList(),
)

sealed class ApiOutcome {
    data class Success(val result: ScanResult) : ApiOutcome()
    data class Failure(val message: String, val isTemporary: Boolean = false) : ApiOutcome()
}

enum class PlanCategory(val heading: String) {
    MONTHLY("Recurring Monthly"),
    ONE_TIME("One-Time Lockdowns"),
}

data class PlanItem(
    val id: String,
    val category: PlanCategory,
    val title: String,
    val priceLabel: String,
    val summary: String,
    val checkoutUrl: String,
)

data class WifiCheckQuestion(
    val id: String,
    val title: String,
    val prompt: String,
    val riskIfYes: RiskLevel,
    val detail: String,
    val action: String,
)

object Catalog {
    const val WORKER_BASE_URL = "https://solwhale-site-scanner.solwhalelabs.workers.dev"
    const val LOGIN_URL = "https://solwhalelabs.com/login/"
    const val NULLSPY_URL = "https://solwhalelabs.com/nullspy/"
    const val SERVICES_URL = "https://solwhalelabs.com/services/"
    const val PRIVACY_URL = "https://solwhalelabs.com/privacy/"
    const val TERMS_URL = "https://solwhalelabs.com/terms/"
    const val ACCOUNT_URL = "https://solwhalelabs.com/account/"
    const val SUPPORT_EMAIL = "hello@solwhalelabs.com"
    const val FOOTER_TEXT = "© 2026 SolWhale Labs."

    val allPlans: List<PlanItem> = listOf(
        PlanItem(
            id = "website-watchdog-19",
            category = PlanCategory.MONTHLY,
            title = "24/7 Website & Email Watchdog",
            priceLabel = "$19/mo",
            summary = "Continuous checks for account hijacking exposure, domain spoofing, leaked files, and downtime.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/website-watchdog-19",
        ),
        PlanItem(
            id = "agency-scanner-99",
            category = PlanCategory.MONTHLY,
            title = "Agency White-Label Website Scanner",
            priceLabel = "$99/mo",
            summary = "Client-ready anti-hacking reports across multiple domains under your own agency brand.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/agency-scanner-99",
        ),
        PlanItem(
            id = "ai-app-watch-49",
            category = PlanCategory.MONTHLY,
            title = "Continuous AI App Watch",
            priceLabel = "$49/mo",
            summary = "Ongoing monitoring for Lovable, Bolt, v0, and Replit apps against leaked keys and open tables.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/ai-app-watch-49",
        ),
        PlanItem(
            id = "store-skimmer-watch-99",
            category = PlanCategory.MONTHLY,
            title = "Store Skimmer & Hack Watch",
            priceLabel = "$99/mo",
            summary = "Continuous storefront watch for checkout card skimmers, rogue scripts, and admin takeover risks.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/store-skimmer-watch-99",
        ),
        PlanItem(
            id = "ai-app-lockdown-149",
            category = PlanCategory.ONE_TIME,
            title = "AI-Built App Lockdown",
            priceLabel = "$149",
            summary = "Full one-time lockdown for AI-built apps: database rules, key rotation, and access controls.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/ai-app-lockdown-149",
        ),
        PlanItem(
            id = "store-lockdown-149",
            category = PlanCategory.ONE_TIME,
            title = "Store Lockdown",
            priceLabel = "$149",
            summary = "One-time hardening for WordPress, WooCommerce, and Shopify stores to block skimmers and takeovers.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/store-lockdown-149",
        ),
        PlanItem(
            id = "fake-invoice-lockdown-99",
            category = PlanCategory.ONE_TIME,
            title = "Stop Fake Invoices & Domain Theft",
            priceLabel = "$99",
            summary = "Locks down SPF, DKIM, DMARC, and registrar protection so attackers cannot spoof your domain.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/fake-invoice-lockdown-99",
        ),
        PlanItem(
            id = "ddos-bot-lockdown-249",
            category = PlanCategory.ONE_TIME,
            title = "Stay Online — DDoS & Bot Lockdown",
            priceLabel = "$249",
            summary = "Hands-on DDoS hardening, bot filtering, and origin protection so attacks do not knock you offline.",
            checkoutUrl = "https://solwhalelabs.gumroad.com/l/ddos-bot-lockdown-249",
        ),
    )

    fun planById(id: String): PlanItem? = allPlans.firstOrNull { it.id == id }
}

object WifiChecklist {
    val questions: List<WifiCheckQuestion> = listOf(
        WifiCheckQuestion(
            id = "remote_admin",
            title = "Router Remote Admin (Ports 23 / 80 / 443 / 8080)",
            prompt = "Can your router or smart camera admin panel be reached from outside your home or office?",
            riskIfYes = RiskLevel.CRITICAL,
            detail = "Exposed Telnet (23), HTTP (80), HTTPS (443), and alternate admin (8080) ports are scanned continuously by takeover botnets.",
            action = "Turn off Remote Management and Telnet in your router settings, and delete port forwarding rules for 23, 80, 443, and 8080.",
        ),
        WifiCheckQuestion(
            id = "camera_rtsp",
            title = "Smart Camera Direct Stream (Port 554 RTSP)",
            prompt = "Are any IP cameras or NVRs forwarded directly to the internet (such as port 554)?",
            riskIfYes = RiskLevel.CRITICAL,
            detail = "Open RTSP streams let anyone scanning the internet view live camera feeds or hijack unpatched camera firmware.",
            action = "Remove port 554 forwarding immediately. View cameras only through an app with two-factor sign-in or over a VPN.",
        ),
        WifiCheckQuestion(
            id = "rdp_exposed",
            title = "Remote Desktop Forwarded (Port 3389)",
            prompt = "Is Windows Remote Desktop (port 3389) forwarded directly through your router?",
            riskIfYes = RiskLevel.CRITICAL,
            detail = "Direct RDP exposure is a primary entry point for ransomware and full Windows machine takeover.",
            action = "Delete port 3389 forwarding immediately and access work or home PCs only over a VPN with two-factor sign-in.",
        ),
        WifiCheckQuestion(
            id = "default_creds",
            title = "Default Router or Camera Passwords",
            prompt = "Does your router or any smart camera still use the factory sticker password or a short reused password?",
            riskIfYes = RiskLevel.HIGH,
            detail = "Default passwords are listed in automated attack kits and allow full takeover of your network and DNS settings.",
            action = "Set a unique 16+ character admin password on every router, mesh node, and camera, and disable WPS.",
        ),
        WifiCheckQuestion(
            id = "upnp_enabled",
            title = "UPnP Automatic Port Opening",
            prompt = "Is UPnP (Universal Plug and Play) left switched on in your router settings?",
            riskIfYes = RiskLevel.MEDIUM,
            detail = "UPnP allows compromised devices or malware inside your network to open inbound firewall ports without your approval.",
            action = "Disable UPnP in your router firewall menu and review any active port forwarding rules.",
        ),
        WifiCheckQuestion(
            id = "camera_isolation",
            title = "Smart Cameras on Main Wi-Fi",
            prompt = "Do smart cameras, plugs, and TVs share the same Wi-Fi network as your phones and laptops?",
            riskIfYes = RiskLevel.MEDIUM,
            detail = "If a smart device is compromised, sharing the main Wi-Fi gives attackers direct reach to laptops and local files.",
            action = "Move cameras and smart home devices onto an isolated Guest Wi-Fi network with client isolation enabled.",
        ),
        WifiCheckQuestion(
            id = "old_wifi_firmware",
            title = "Outdated Wi-Fi Encryption or Firmware",
            prompt = "Is your Wi-Fi using WEP / older WPA, or has router firmware not been updated in over 6 months?",
            riskIfYes = RiskLevel.HIGH,
            detail = "Older Wi-Fi encryption can be cracked quickly, and unpatched router firmware leaves known takeover bugs open.",
            action = "Switch Wi-Fi encryption to WPA3 (or WPA2-AES), enable automatic firmware updates, and reboot the router.",
        ),
    )

    fun evaluate(flaggedIds: Set<String>): ScanResult {
        val items = questions.map { q ->
            val exposed = flaggedIds.contains(q.id)
            if (exposed) {
                CheckItem(
                    id = q.id,
                    title = q.title,
                    risk = q.riskIfYes,
                    detail = q.detail,
                    action = q.action,
                )
            } else {
                CheckItem(
                    id = q.id,
                    title = q.title + " — Locked down",
                    risk = RiskLevel.CLEAR,
                    detail = "No exposure selected for this control.",
                    action = "Keep reviewing router port rules and firmware quarterly.",
                )
            }
        }.sortedBy { it.risk.rank }

        val exposedCount = flaggedIds.size
        val highest = items.firstOrNull()?.risk ?: RiskLevel.CLEAR
        val plural = if (exposedCount == 1) "" else "s"
        val headline = if (exposedCount == 0) {
            "No router or camera exposures flagged"
        } else {
            "$exposedCount network exposure$plural to lock down"
        }
        val summaryLine = if (exposedCount == 0) {
            "Based on your answers, your router, Wi-Fi, and smart cameras have strong baseline defence."
        } else {
            "Complete the priority steps below in order to close takeover paths on your router and cameras."
        }
        val nextSteps = items
            .filter { it.risk != RiskLevel.CLEAR }
            .map { it.action }
            .ifEmpty {
                listOf(
                    "Keep router and camera firmware updated automatically.",
                    "Confirm only authorised devices appear on your Wi-Fi client list.",
                )
            }

        return ScanResult(
            checkType = CheckType.WIFI_ROUTER,
            target = "Local Router, Wi-Fi & Smart Cameras",
            headline = headline,
            summaryLine = summaryLine,
            riskLevel = highest,
            items = items,
            nextSteps = nextSteps,
            recommendedPlan = Catalog.planById("ddos-bot-lockdown-249"),
            metadata = listOf(
                "Mode" to "On-device checklist (zero invasive permissions)",
                "Flagged items" to "$exposedCount of " + questions.size,
            ),
        )
    }
}
