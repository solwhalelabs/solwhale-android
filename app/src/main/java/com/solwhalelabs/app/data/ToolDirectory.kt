package com.solwhalelabs.app.data

/** Built-in native tool screens that open directly inside SolWhale. */
enum class NativeToolKind(val id: String, val title: String) {
    PASSGEN("passgen", "SolWhale PassGen"),
    WIFI_RADAR("wifi-radar", "SolWhale Wi-Fi Radar"),
    SCAM_SCANNER("scam-scanner", "Scam Text & Link Scanner"),
    QR_DETONATOR("qr-detonator", "QR & Link Detonator"),
    EXIF_STRIPPER("exif-stripper", "EXIF Photo Stripper"),
    PASSWORD_LEAK("password-leak-check", "Password Leak Check"),
    FAKE_EMAIL("fake-email-check", "Fake Email Check"),
    DEVICE_HEALTH("device-health-check", "Device Health Check"),
    ROOM_SWEEP("room-sweep", "Room Sweep"),
    WIRETAP_CHECK("wiretap-check", "Phone Wiretap Check"),
    QUICK_CHECK("quick-check", "Quick Check"),
    PLANS("plans", "Plans & Upgrade"),
    SHADOW_MAP("shadow-map", "Shadow Map"),
    LEAK_WATCH("leak-watch", "Leak Watch"),
    PANIC_WIPE("panic-wipe", "Panic Wipe"),
    PERMISSION_SPY("permission-spy", "App Permission Spy"),
    TOTP_AUTH("totp-auth", "2FA Authenticator"),
    LINK_UNSHORTENER("link-unshortener", "Link Unshortener"),
    DATA_BROKERS("data-brokers", "Data-Broker Takedown"),
    STALKER_TRACKER("stalker-tracker", "Stalker Tracker Sweep"),
    EVIL_TWIN("evil-twin-wifi", "Evil-Twin Wi-Fi Trap"),
    HACKERS_EYE("hackers-eye", "Hacker's-Eye Dossier"),
    CANARY_TRAP("canary-trap", "Canary Trap Link"),
    MIC_CAM_TRIPWIRE("mic-cam-tripwire", "Mic & Camera Tripwire"),
    DISGUISE_MODE("disguise-mode", "Disguise Mode"),
    BURNER_ALIASES("burner-aliases", "Burner Email Aliases"),
    USB_GUARD("usb-guard", "USB Juice-Jacking Guard"),
    INTRUDER_LOG("intruder-log", "Fake-Vault Intruder Log"),
    DRAINER_SIM("drainer-sim", "Wallet Drainer Simulator"),
    GHOST_RADAR("ghost-radar", "Ghost Radar"),
    SECRET_DEAD_DROP("secret-dead-drop", "Secret Dead-Drop"),
    USERNAME_HUNTER("username-hunter", "Username Ghost Hunter"),
    PHOTO_GPS_XRAY("photo-gps-xray", "Photo GPS X-Ray"),
    SPOOF_CEO("spoof-ceo", "Spoof-a-CEO Simulator"),
    LIVE_LEAK_XRAY("live-leak-xray", "Live Leak X-Ray"),
    DEVICE_SHIELD("device-shield", "Device Shield"),
    USB_DRIVE_SCANNER("usb-drive-scanner", "USB & Drive Scanner"),
}

/** Where a directory entry takes the user. */
sealed class ToolTarget {
    /** Opens one of the 7 built-in native checks on the Scan tab. */
    data class NativeCheck(val check: CheckType) : ToolTarget()

    /** Opens a built-in native tool screen directly inside SolWhale. */
    data class NativeTool(val tool: NativeToolKind) : ToolTarget()

    /** Opens a solwhalelabs.com page in the in-app tool view. */
    data class WebPage(val url: String) : ToolTarget()

    /** Opens an installed SolWhale Android app, or its download page when not installed. */
    data class AndroidApp(
        val packageName: String,
        val fallbackUrl: String,
        val fallbackTitle: String,
    ) : ToolTarget()

    /** Switches to the Apps tab. */
    object AppsTab : ToolTarget()
}

enum class ToolCategory(val label: String) {
    ALL("All"),
    WEBSITES("Websites"),
    PERSONAL("Personal"),
    BUSINESS("Business"),
    CRYPTO("Crypto"),
    APPS("Apps"),
}

data class ToolEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val categories: Set<ToolCategory>,
    val keywords: List<String>,
    val target: ToolTarget,
)

object ToolDirectory {
    const val SITE = "https://solwhalelabs.com"

    val entries: List<ToolEntry> = listOf(
        ToolEntry(
            id = "website-hack-check",
            title = "Website Hack Check",
            subtitle = "Stop account hijacking & exposed paths",
            categories = setOf(ToolCategory.WEBSITES),
            keywords = listOf(
                "hack", "hacked", "website", "site", "domain", "hijack", "hijacked", "takeover",
                "exposed", "paths", "admin", "email", "spoof", "scan", "check",
            ),
            target = ToolTarget.NativeCheck(CheckType.WEBSITE),
        ),
        ToolEntry(
            id = "shadow-map",
            title = "Attack-Surface Shadow Map",
            subtitle = "Domain records, email security & subdomains",
            categories = setOf(ToolCategory.WEBSITES, ToolCategory.BUSINESS),
            keywords = listOf(
                "shadow", "map", "shadow map", "attack surface", "subdomain", "subdomains",
                "dns", "mail", "ssl", "portals", "exposed", "domain", "website", "posture",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.SHADOW_MAP),
        ),
        ToolEntry(
            id = "ai-app-check",
            title = "AI-Built App Check",
            subtitle = "Catch leaked keys & open databases",
            categories = setOf(ToolCategory.WEBSITES, ToolCategory.BUSINESS),
            keywords = listOf(
                "ai app", "ai", "app", "bolt", "lovable", "cursor", "v0", "replit", "vibe",
                "leaked keys", "api key", "keys", "database", "open database", "hack", "leak",
            ),
            target = ToolTarget.WebPage(SITE + "/ai-app-check/"),
        ),
        ToolEntry(
            id = "store-hack-check",
            title = "Store Hack Check",
            subtitle = "Spot checkout skimmers & fake scripts",
            categories = setOf(ToolCategory.BUSINESS, ToolCategory.WEBSITES),
            keywords = listOf(
                "shopify", "store", "shop", "online store", "woocommerce", "wordpress", "skimmer",
                "checkout", "card", "payment", "magecart", "scripts", "hack",
            ),
            target = ToolTarget.WebPage(SITE + "/store-check/"),
        ),
        ToolEntry(
            id = "fake-invoice-spoofing",
            title = "Stop Fake Invoices & Spoofing",
            subtitle = "Lock down domain & email spoofing",
            categories = setOf(ToolCategory.BUSINESS),
            keywords = listOf(
                "invoice", "invoices", "fake invoice", "spoof", "spoofing", "email", "domain",
                "phishing", "impersonation", "dmarc", "report", "fraud", "business",
            ),
            target = ToolTarget.WebPage(SITE + "/report/"),
        ),
        ToolEntry(
            id = "scam-scanner",
            title = "Scam Text & Link Scanner",
            subtitle = "Spot phishing texts, fake links & lures on-device",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "scam", "sms", "text", "phishing", "smishing", "whatsapp", "link", "message",
                "fraud", "fake", "parcel", "bank", "lure", "impersonation", "apps",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.SCAM_SCANNER),
        ),
        ToolEntry(
            id = "qr-detonator",
            title = "QR & Link Detonator",
            subtitle = "Inspect QR codes, short links & redirects first",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "qr", "qr code", "link", "detonator", "redirect", "redirects", "shortener",
                "bitly", "url", "punycode", "inspect", "apps",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.QR_DETONATOR),
        ),
        ToolEntry(
            id = "exif-stripper",
            title = "EXIF Photo Stripper",
            subtitle = "Strip GPS location & camera metadata on-device",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "exif", "photo", "photos", "image", "metadata", "gps", "location", "strip",
                "stripper", "ghost", "camera", "clean photo", "apps",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.EXIF_STRIPPER),
        ),
        ToolEntry(
            id = "nullspy",
            title = "NullSpy Phone Scanner",
            subtitle = "Check Android for hidden spyware",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "spyware", "phone", "android", "stalkerware", "nullspy", "hidden", "apps",
                "permissions", "tracked", "tracking", "hack", "mobile",
            ),
            target = ToolTarget.AndroidApp(
                packageName = "com.solwhalelabs.phonescanner",
                fallbackUrl = SITE + "/nullspy/",
                fallbackTitle = "NullSpy",
            ),
        ),
        ToolEntry(
            id = "wifi-router-check",
            title = "Wi-Fi & Router Check",
            subtitle = "Check router exposure & local network",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf(
                "wifi", "wi-fi", "router", "network", "camera", "cameras", "smart camera",
                "home", "upnp", "password", "hack", "local network",
            ),
            target = ToolTarget.NativeCheck(CheckType.WIFI_ROUTER),
        ),
        ToolEntry(
            id = "breach-check",
            title = "Breach Check",
            subtitle = "Check if your email was exposed in leaks",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf(
                "breach", "breached", "leak", "leaked", "email", "password", "passwords",
                "credentials", "exposed", "account",
            ),
            target = ToolTarget.NativeCheck(CheckType.BREACH),
        ),
        ToolEntry(
            id = "wallet-drainer-check",
            title = "Wallet Drainer Check",
            subtitle = "Inspect token approvals & risky contracts",
            categories = setOf(ToolCategory.CRYPTO),
            keywords = listOf(
                "wallet", "drainer", "drain", "crypto", "token", "approvals", "approval",
                "contracts", "solana", "ethereum", "evm", "base", "delegation",
            ),
            target = ToolTarget.NativeCheck(CheckType.WALLET),
        ),
        ToolEntry(
            id = "package-check",
            title = "Package Check",
            subtitle = "Check npm & GitHub packages for tampering",
            categories = setOf(ToolCategory.BUSINESS, ToolCategory.WEBSITES),
            keywords = listOf(
                "npm", "package", "packages", "github", "repo", "repository", "dependency",
                "dependencies", "typosquat", "tampering", "supply chain", "malicious",
            ),
            target = ToolTarget.NativeCheck(CheckType.PACKAGES),
        ),
        ToolEntry(
            id = "room-sweep",
            title = "Room Sweep",
            subtitle = "Spot hidden Wi-Fi cameras & sensors",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "room", "sweep", "hotel", "airbnb", "hidden camera", "camera", "cameras", "spy camera",
                "magnetic", "magnet", "sensor", "mirror", "smoke detector", "rental",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.ROOM_SWEEP),
        ),
        ToolEntry(
            id = "wiretap-check",
            title = "Phone Wiretap Check",
            subtitle = "Scan for traffic taps & spyware hooks",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "wiretap", "tap", "spyware", "stalkerware", "proxy", "vpn", "certificate", "certificates",
                "dns", "accessibility", "interception", "phone check", "hook", "hooks",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.WIRETAP_CHECK),
        ),
        ToolEntry(
            id = "password-leak-check",
            title = "Password Leak Check",
            subtitle = "Check if a password was leaked",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "password", "passwords", "leak", "leaked", "password leak", "pwned", "exposed password",
                "breach", "credentials", "check password",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.PASSWORD_LEAK),
        ),
        ToolEntry(
            id = "fake-email-check",
            title = "Fake Email Check",
            subtitle = "Spot spoofed senders & fake invoices",
            categories = setOf(ToolCategory.BUSINESS, ToolCategory.PERSONAL),
            keywords = listOf(
                "fake email", "email", "spoof", "spoofed", "sender", "headers", "spf", "dmarc", "dkim",
                "invoice", "phishing", "impersonation",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.FAKE_EMAIL),
        ),
        ToolEntry(
            id = "device-health-check",
            title = "Device Health Check",
            subtitle = "Flag risky phone security settings",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "device", "health", "phone", "android", "settings", "screen lock", "developer options",
                "usb debugging", "adb", "security patch", "patch", "posture",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.DEVICE_HEALTH),
        ),
        ToolEntry(
            id = "ddos-bot-lockdown",
            title = "DDoS & Bot Lockdown",
            subtitle = "Keep your site online under bot attacks",
            categories = setOf(ToolCategory.BUSINESS, ToolCategory.WEBSITES),
            keywords = listOf(
                "ddos", "bot", "bots", "lockdown", "offline", "downtime", "attack", "traffic",
                "services", "plan", "protection",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.PLANS),
        ),
        ToolEntry(
            id = "website-watchdog",
            title = "Website Watchdog",
            subtitle = "Continuous uptime & hack monitoring",
            categories = setOf(ToolCategory.BUSINESS, ToolCategory.WEBSITES),
            keywords = listOf(
                "watchdog", "monitoring", "monitor", "uptime", "continuous", "alerts", "plan",
                "hack", "website",
            ),
            target = ToolTarget.WebPage(SITE + "/watchdog/"),
        ),
        ToolEntry(
            id = "agency-scanner",
            title = "Agency Scanner",
            subtitle = "Multi-site monitoring for client sites",
            categories = setOf(ToolCategory.BUSINESS),
            keywords = listOf(
                "agency", "agencies", "client", "clients", "multi-site", "multisite", "sites",
                "monitoring", "plan",
            ),
            target = ToolTarget.WebPage(SITE + "/agency/"),
        ),
        ToolEntry(
            id = "passgen",
            title = "SolWhale PassGen",
            subtitle = "Built-in offline password, passphrase & token generator",
            categories = setOf(ToolCategory.APPS, ToolCategory.PERSONAL),
            keywords = listOf(
                "password", "passwords", "passphrase", "token", "generator", "passgen", "apps",
                "offline", "strong password", "pin", "uuid",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.PASSGEN),
        ),
        ToolEntry(
            id = "wifi-radar",
            title = "SolWhale Wi-Fi Radar",
            subtitle = "Built-in local network, router & port radar",
            categories = setOf(ToolCategory.APPS, ToolCategory.PERSONAL),
            keywords = listOf(
                "wifi", "wi-fi", "radar", "router", "network", "local network", "devices",
                "apps", "lan", "camera", "ports",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.WIFI_RADAR),
        ),
        ToolEntry(
            id = "leak-watch",
            title = "Leak Watch",
            subtitle = "Encrypted on-device email, phone & card watch",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("leak", "watch", "breach", "card", "email", "phone", "address"),
            target = ToolTarget.NativeTool(NativeToolKind.LEAK_WATCH),
        ),
        ToolEntry(
            id = "panic-wipe",
            title = "Panic Wipe",
            subtitle = "2-second hold to shred local SolWhale data",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("panic", "wipe", "shred", "emergency", "erase", "reset"),
            target = ToolTarget.NativeTool(NativeToolKind.PANIC_WIPE),
        ),
        ToolEntry(
            id = "permission-spy",
            title = "App Permission Spy",
            subtitle = "Spot stalkerware & risky app permission combos",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("permission", "spy", "stalkerware", "mic", "location", "sms", "apps"),
            target = ToolTarget.NativeTool(NativeToolKind.PERMISSION_SPY),
        ),
        ToolEntry(
            id = "totp-auth",
            title = "2FA Authenticator",
            subtitle = "Offline 6-digit login codes",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.CRYPTO),
            keywords = listOf("2fa", "totp", "authenticator", "otp", "codes", "mfa"),
            target = ToolTarget.NativeTool(NativeToolKind.TOTP_AUTH),
        ),
        ToolEntry(
            id = "link-unshortener",
            title = "Link Unshortener",
            subtitle = "Expand short links & strip trackers",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.WEBSITES),
            keywords = listOf("link", "unshortener", "bitly", "redirect", "tracker", "utm"),
            target = ToolTarget.NativeTool(NativeToolKind.LINK_UNSHORTENER),
        ),
        ToolEntry(
            id = "data-brokers",
            title = "Data-Broker Takedown",
            subtitle = "Opt-out links & removal notices",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("broker", "takedown", "gdpr", "erasure", "opt-out", "192", "spokeo"),
            target = ToolTarget.NativeTool(NativeToolKind.DATA_BROKERS),
        ),
        ToolEntry(
            id = "stalker-tracker",
            title = "Tracker Scanner",
            subtitle = "Separated AirTag & tag sweep",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("tracker", "airtag", "smarttag", "tile", "chipolo", "bluetooth", "stalker"),
            target = ToolTarget.NativeTool(NativeToolKind.STALKER_TRACKER),
        ),
        ToolEntry(
            id = "evil-twin-wifi",
            title = "Evil-Twin Wi-Fi Trap",
            subtitle = "Spot fake hotspots & password downgrades",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.BUSINESS),
            keywords = listOf("wifi", "wi-fi", "evil twin", "hotspot", "rogue", "downgrade", "network"),
            target = ToolTarget.NativeTool(NativeToolKind.EVIL_TWIN),
        ),
        ToolEntry(
            id = "hackers-eye",
            title = "Hacker's-Eye Dossier",
            subtitle = "See what an attacker sees online for your domain or handle",
            categories = setOf(ToolCategory.WEBSITES, ToolCategory.PERSONAL, ToolCategory.BUSINESS),
            keywords = listOf("dossier", "hacker", "footprint", "exposure", "domain", "email", "handle"),
            target = ToolTarget.NativeTool(NativeToolKind.HACKERS_EYE),
        ),
        ToolEntry(
            id = "canary-trap",
            title = "Canary Trap Link",
            subtitle = "Defensive decoy notes & alert links for your folders",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.BUSINESS),
            keywords = listOf("canary", "honeytoken", "decoy", "trap", "alert", "intruder"),
            target = ToolTarget.NativeTool(NativeToolKind.CANARY_TRAP),
        ),
        ToolEntry(
            id = "mic-cam-tripwire",
            title = "Mic & Camera Tripwire",
            subtitle = "Check which apps hold mic or camera access",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("mic", "microphone", "camera", "tripwire", "sensor", "privacy"),
            target = ToolTarget.NativeTool(NativeToolKind.MIC_CAM_TRIPWIRE),
        ),
        ToolEntry(
            id = "disguise-mode",
            title = "Disguise Mode",
            subtitle = "Switch launcher icon to Calculator or Notes",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("disguise", "icon", "calculator", "notes", "stealth", "launcher"),
            target = ToolTarget.NativeTool(NativeToolKind.DISGUISE_MODE),
        ),
        ToolEntry(
            id = "burner-aliases",
            title = "Burner Email Aliases",
            subtitle = "Tag sign-up emails & track who leaked them",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("burner", "alias", "email", "plus", "spam", "leak"),
            target = ToolTarget.NativeTool(NativeToolKind.BURNER_ALIASES),
        ),
        ToolEntry(
            id = "usb-guard",
            title = "USB Juice-Jacking Guard",
            subtitle = "Spot USB chargers asking for data transfer",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("usb", "juice", "charger", "mtp", "adb", "cable", "data"),
            target = ToolTarget.NativeTool(NativeToolKind.USB_GUARD),
        ),
        ToolEntry(
            id = "intruder-log",
            title = "Fake-Vault Intruder Log",
            subtitle = "Encrypted log of wrong PINs & decoy opens",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("intruder", "log", "pin", "duress", "decoy", "vault"),
            target = ToolTarget.NativeTool(NativeToolKind.INTRUDER_LOG),
        ),
        ToolEntry(
            id = "drainer-sim",
            title = "Wallet Drainer Simulator",
            subtitle = "Practice spotting crypto drainer traps offline",
            categories = setOf(ToolCategory.CRYPTO, ToolCategory.PERSONAL),
            keywords = listOf("wallet", "drainer", "crypto", "permit2", "approval", "airdrop", "simulator"),
            target = ToolTarget.NativeTool(NativeToolKind.DRAINER_SIM),
        ),
        ToolEntry(
            id = "ghost-radar",
            title = "Ghost Radar",
            subtitle = "Spot hidden Wi-Fi, camera prefixes & beacons",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("ghost", "radar", "hidden", "wifi", "camera", "oui", "bluetooth", "beacon"),
            target = ToolTarget.NativeTool(NativeToolKind.GHOST_RADAR),
        ),
        ToolEntry(
            id = "secret-dead-drop",
            title = "Secret Dead-Drop",
            subtitle = "Passphrase-locked notes & hidden PNG messages",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("dead drop", "steganography", "png", "encrypt", "secret", "note", "hidden"),
            target = ToolTarget.NativeTool(NativeToolKind.SECRET_DEAD_DROP),
        ),
        ToolEntry(
            id = "username-hunter",
            title = "Username Ghost Hunter",
            subtitle = "Check 12 platforms for exposed or copied handles",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("username", "handle", "impersonation", "ghost", "hunter", "profile"),
            target = ToolTarget.NativeTool(NativeToolKind.USERNAME_HUNTER),
        ),
        ToolEntry(
            id = "photo-gps-xray",
            title = "Photo GPS X-Ray",
            subtitle = "Inspect photo GPS & camera tags, strip cleanly",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("photo", "gps", "exif", "xray", "metadata", "location", "strip"),
            target = ToolTarget.NativeTool(NativeToolKind.PHOTO_GPS_XRAY),
        ),
        ToolEntry(
            id = "spoof-ceo",
            title = "Spoof-a-CEO Simulator",
            subtitle = "Check SPF, DKIM & DMARC email spoof risk",
            categories = setOf(ToolCategory.BUSINESS, ToolCategory.WEBSITES),
            keywords = listOf("spoof", "ceo", "invoice", "spf", "dkim", "dmarc", "email", "domain"),
            target = ToolTarget.NativeTool(NativeToolKind.SPOOF_CEO),
        ),
        ToolEntry(
            id = "live-leak-xray",
            title = "Live Leak X-Ray",
            subtitle = "Check password & email breach exposure on-device",
            categories = setOf(ToolCategory.PERSONAL),
            keywords = listOf("leak", "breach", "password", "email", "xray", "pwned", "exposure"),
            target = ToolTarget.NativeTool(NativeToolKind.LIVE_LEAK_XRAY),
        ),
        ToolEntry(
            id = "device-shield",
            title = "Device Shield",
            subtitle = "Lock down USB, debug & admin access",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "device", "shield", "hardening", "harden", "lockdown", "usb", "usb debugging", "adb",
                "wireless debugging", "developer options", "screen lock", "certificate", "certificates",
                "device admin", "accessibility", "vpn", "extraction", "phone",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.DEVICE_SHIELD),
        ),
        ToolEntry(
            id = "usb-drive-scanner",
            title = "USB & Drive Scanner",
            subtitle = "Scan USB-C drives, cables & backups",
            categories = setOf(ToolCategory.PERSONAL, ToolCategory.APPS),
            keywords = listOf(
                "usb", "otg", "usb-c", "drive", "flash", "cable", "hardware", "hid",
                "badusb", "keyboard", "backup", "iphone", "manifest", "ndjson", "tablet", "scan",
            ),
            target = ToolTarget.NativeTool(NativeToolKind.USB_DRIVE_SCANNER),
        ),
    )

    val placeholderHints: List<String> = listOf(
        "Search a tool or website\u2026",
        "Try: check my online store\u2026",
        "Try: scan my Wi-Fi router\u2026",
        "Try: check if my email leaked\u2026",
    )

    /** The Core 8 tools shown on the Tools tab, search sheet, and tablet sidebar (v2.5.0). */
    val coreToolIds: List<String> = listOf(
        "device-shield",
        "usb-drive-scanner",
        "room-sweep",
        "stalker-tracker",
        "passgen",
        "scam-scanner",
        "exif-stripper",
        "leak-watch",
    )

    val listedEntries: List<ToolEntry> = coreToolIds.mapNotNull { id -> entries.firstOrNull { it.id == id } }

    fun byId(id: String): ToolEntry? = entries.firstOrNull { it.id == id }

    fun inCategory(category: ToolCategory): List<ToolEntry> =
        if (category == ToolCategory.ALL) entries else entries.filter { category in it.categories }

    fun listedInCategory(category: ToolCategory): List<ToolEntry> =
        if (category == ToolCategory.ALL) listedEntries else listedEntries.filter { category in it.categories }

    private fun normalise(text: String): String =
        text.lowercase().replace('\u2019', '\'').trim().replace(Regex("\\s+"), " ")

    /**
     * Instant plain-English search. Every typed word must match the title, subtitle or a
     * keyword (prefix match allowed), so "ai app" or "shop" both return sensible results.
     */
    fun search(query: String, category: ToolCategory = ToolCategory.ALL): List<ToolEntry> {
        val pool = inCategory(category)
        val q = normalise(query)
        if (q.isEmpty()) return pool
        val tokens = q.split(" ").filter { it.isNotBlank() }
        data class Scored(val entry: ToolEntry, val rank: Int, val index: Int)
        return pool.mapIndexedNotNull { index, entry ->
            val title = normalise(entry.title)
            val subtitle = normalise(entry.subtitle)
            val keys = entry.keywords.map { normalise(it) }
            val words = (title + " " + subtitle).split(Regex("[^a-z0-9-]+")).filter { it.isNotBlank() }
            var rank = 0
            var allMatch = true
            for (token in tokens) {
                val tokenRank = when {
                    keys.any { it == token } -> 6
                    title.startsWith(token) -> 5
                    words.any { it == token } -> 4
                    keys.any { it.startsWith(token) || it.split(" ").any { w -> w.startsWith(token) } } -> 3
                    words.any { it.startsWith(token) } -> 2
                    token.length >= 3 && (title.contains(token) || subtitle.contains(token)) -> 1
                    else -> 0
                }
                if (tokenRank == 0) {
                    allMatch = false
                    break
                }
                rank += tokenRank
            }
            if (!allMatch) return@mapIndexedNotNull null
            if (title.contains(q)) rank += 4
            if (keys.any { it == q }) rank += 4
            Scored(entry, rank, index)
        }.sortedWith(compareByDescending<Scored> { it.rank }.thenBy { it.index }).map { it.entry }
    }
}

/** Detects and normalises website / domain input typed into the Home search bar. */
object DomainDetector {
    private val HOST_REGEX = Regex("^(?=.{4,253}$)([a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,24}$")

    /**
     * Returns the bare lower-case host (without scheme, "www.", port, path, query) when the
     * input looks like a website or domain, otherwise null.
     */
    fun normaliseDomain(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 2048) return null
        if (trimmed.any { it.isWhitespace() }) return null
        if (trimmed.contains("@")) return null
        val lower = trimmed.lowercase()
        val hasScheme = lower.startsWith("http://") || lower.startsWith("https://")
        if (!hasScheme && lower.contains("://")) return null
        val rest = if (hasScheme) lower.substringAfter("://") else lower
        if (rest.isEmpty()) return null
        var host = rest.substringBefore("/").substringBefore("?").substringBefore("#")
        host = host.substringBefore(":")
        if (host.startsWith("www.")) host = host.removePrefix("www.")
        if (!HOST_REGEX.matches(host)) return null
        return host
    }

    fun looksLikeDomain(raw: String): Boolean = normaliseDomain(raw) != null
}

/** Pure helpers for locally stored recent checks and the checks-run counter. */
object RecentChecks {
    const val LIMIT = 8
    private const val SEP = "\u001F"

    data class RecentCheck(val checkId: String, val target: String) {
        fun encode(): String = checkId + SEP + target
    }

    fun decode(line: String): RecentCheck? {
        val idx = line.indexOf(SEP)
        if (idx <= 0 || idx == line.length - 1) return null
        return RecentCheck(line.substring(0, idx), line.substring(idx + SEP.length))
    }

    fun decodeAll(lines: List<String>): List<RecentCheck> = lines.mapNotNull { decode(it) }

    /** Adds newest first, removes duplicates (same check + same target, case-insensitive), caps at [limit]. */
    fun add(existing: List<RecentCheck>, entry: RecentCheck, limit: Int = LIMIT): List<RecentCheck> {
        val target = entry.target.trim()
        if (target.isEmpty()) return existing
        val clean = RecentCheck(entry.checkId, target)
        val rest = existing.filterNot {
            it.checkId == clean.checkId && it.target.equals(clean.target, ignoreCase = true)
        }
        return (listOf(clean) + rest).take(limit.coerceAtLeast(1))
    }

    /** Removes one recent check (same check + same target, case-insensitive). */
    fun remove(existing: List<RecentCheck>, entry: RecentCheck): List<RecentCheck> =
        existing.filterNot { it.checkId == entry.checkId && it.target.equals(entry.target, ignoreCase = true) }

    fun incrementCounter(current: Int): Int = if (current < 0) 1 else current + 1

    fun counterLabel(count: Int): String = when {
        count <= 0 -> ""
        count == 1 -> "1 check run"
        else -> "$count checks run"
    }
}

/** Builds the text shared from the in-app tool top bar. */
object ShareText {
    const val HANDLE = "@solwhalelabs"
    const val X_URL = "https://x.com/solwhalelabs"

    fun build(title: String, url: String?): String {
        val cleanTitle = title.trim().ifEmpty { "SolWhale" }
        val parts = mutableListOf(cleanTitle)
        val cleanUrl = url?.trim().orEmpty()
        if (cleanUrl.isNotEmpty()) parts += cleanUrl
        parts += HANDLE
        return parts.joinToString("\n")
    }

    fun buildResult(checkTitle: String, target: String, headline: String): String {
        val parts = mutableListOf(checkTitle.trim())
        if (target.isNotBlank()) parts += target.trim()
        if (headline.isNotBlank()) parts += headline.trim()
        parts += SITE_HOME
        parts += HANDLE
        return parts.joinToString("\n")
    }

    const val SITE_HOME = "https://solwhalelabs.com/"
}
