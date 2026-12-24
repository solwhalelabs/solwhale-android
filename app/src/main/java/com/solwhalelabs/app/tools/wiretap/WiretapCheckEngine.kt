package com.solwhalelabs.app.tools.wiretap

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class WiretapStatus(val label: String) {
    PASS("Pass"),
    INFO("Info"),
    WARNING("Review"),
    UNKNOWN("Unknown"),
}

enum class WiretapSettings { NONE, ACCESSIBILITY, SECURITY, DEVELOPER, WIFI, WIRELESS }

enum class ExposureLevel(val label: String) {
    LOW("Low Exposure"),
    REVIEW("Review Items"),
    HIGH("High Exposure"),
}

/** Raw values read from the phone. Null means the value could not be read. */
data class WiretapInput(
    /** Aliases from AndroidCAStore, or null if the store could not be opened. */
    val caAliases: List<String>?,
    val proxyHost: String?,
    val proxyPort: Int?,
    val vpnActive: Boolean?,
    val dnsMode: String?,
    val dnsSpecifier: String?,
    /** Labels of enabled accessibility services, or null if unreadable. */
    val accessibilityServices: List<String>?,
    val screenLockSet: Boolean?,
    val developerOptions: Int?,
    val adbEnabled: Int?,
    val securityPatch: String?,
    val today: LocalDate,
)

data class WiretapRow(
    val id: String,
    val title: String,
    val detail: String,
    val status: WiretapStatus,
    val points: Int,
    val settings: WiretapSettings = WiretapSettings.NONE,
    val items: List<String> = emptyList(),
)

data class WiretapReport(
    val rows: List<WiretapRow>,
    val index: Int,
    val level: ExposureLevel,
)

object WiretapCheckEngine {

    val stepTitles: List<String> = listOf(
        "User SSL certificates",
        "HTTP proxy",
        "VPN tunnel",
        "Encrypted DNS override",
        "Accessibility services",
        "Lock, developer options & patch",
    )

    fun userCertificateAliases(aliases: List<String>): List<String> =
        aliases.filter { it.startsWith("user:") }

    fun levelFor(index: Int): ExposureLevel = when {
        index <= 20 -> ExposureLevel.LOW
        index <= 55 -> ExposureLevel.REVIEW
        else -> ExposureLevel.HIGH
    }

    fun patchAgeDays(patch: String?, today: LocalDate): Long? {
        if (patch.isNullOrBlank()) return null
        val date = runCatching { LocalDate.parse(patch.trim()) }.getOrNull() ?: return null
        return ChronoUnit.DAYS.between(date, today)
    }

    fun evaluate(input: WiretapInput): WiretapReport {
        val rows = mutableListOf<WiretapRow>()

        // 1. User-installed certificate authorities
        rows += when {
            input.caAliases == null -> WiretapRow(
                "certs", "User SSL certificates", "Could not read the certificate store.",
                WiretapStatus.UNKNOWN, 0, WiretapSettings.SECURITY,
            )
            else -> {
                val user = userCertificateAliases(input.caAliases)
                if (user.isEmpty()) {
                    WiretapRow("certs", "User SSL certificates", "No user-installed certificates. No added certificate can intercept secure traffic.", WiretapStatus.PASS, 0)
                } else {
                    WiretapRow(
                        "certs", "User SSL certificates",
                        user.size.toString() + " user-installed certificate" + (if (user.size == 1) "" else "s") +
                            ". A certificate you did not add yourself could let someone read secure traffic. Remove unknown ones.",
                        WiretapStatus.WARNING, if (user.size == 1) 30 else 35, WiretapSettings.SECURITY,
                        user.map { it.removePrefix("user:") },
                    )
                }
            }
        }

        // 2. HTTP proxy
        val proxyHost = input.proxyHost?.trim().orEmpty()
        rows += if (proxyHost.isEmpty()) {
            WiretapRow("proxy", "HTTP proxy", "No HTTP proxy is set. Traffic is not redirected through another server.", WiretapStatus.PASS, 0)
        } else {
            val port = input.proxyPort?.takeIf { it > 0 }?.let { ":" + it } ?: ""
            WiretapRow(
                "proxy", "HTTP proxy",
                "Traffic is sent through the proxy " + proxyHost + port + ". If you did not set this up, remove it in Wi-Fi settings.",
                WiretapStatus.WARNING, 20, WiretapSettings.WIFI,
            )
        }

        // 3. VPN tunnel
        rows += when (input.vpnActive) {
            null -> WiretapRow("vpn", "VPN tunnel", "Could not read the VPN state.", WiretapStatus.UNKNOWN, 0)
            false -> WiretapRow("vpn", "VPN tunnel", "No VPN tunnel is active.", WiretapStatus.PASS, 0)
            true -> WiretapRow(
                "vpn", "VPN tunnel",
                "A VPN tunnel is active, so your traffic goes through a VPN app. That is expected if you turned one on. If not, check which app runs it.",
                WiretapStatus.INFO, 5, WiretapSettings.WIRELESS,
            )
        }

        // 4. Encrypted DNS override (Android setting key private_dns_mode)
        val mode = input.dnsMode?.trim()?.lowercase()
        val specifier = input.dnsSpecifier?.trim().orEmpty()
        rows += when {
            mode == "hostname" && specifier.isNotEmpty() -> WiretapRow(
                "dns", "Encrypted DNS override",
                "DNS lookups go to " + specifier + ". Make sure this is a DNS provider you chose.",
                WiretapStatus.WARNING, 12, WiretapSettings.WIRELESS,
            )
            mode == null -> WiretapRow("dns", "Encrypted DNS override", "No custom DNS provider is set.", WiretapStatus.PASS, 0)
            mode == "off" -> WiretapRow("dns", "Encrypted DNS override", "Encrypted DNS is turned off. No custom DNS provider is set.", WiretapStatus.PASS, 0)
            else -> WiretapRow("dns", "Encrypted DNS override", "Encrypted DNS is automatic. No custom DNS provider is set.", WiretapStatus.PASS, 0)
        }

        // 5. Accessibility services
        rows += when {
            input.accessibilityServices == null -> WiretapRow(
                "a11y", "Accessibility services", "Could not read enabled accessibility services.",
                WiretapStatus.UNKNOWN, 0, WiretapSettings.ACCESSIBILITY,
            )
            input.accessibilityServices.isEmpty() -> WiretapRow(
                "a11y", "Accessibility services", "No accessibility services are enabled.", WiretapStatus.PASS, 0,
            )
            else -> {
                val n = input.accessibilityServices.size
                WiretapRow(
                    "a11y", "Accessibility services",
                    n.toString() + " accessibility service" + (if (n == 1) " is" else "s are") +
                        " enabled. These can read the screen and keystrokes. Turn off any you do not recognise.",
                    WiretapStatus.WARNING, if (n == 1) 15 else 20, WiretapSettings.ACCESSIBILITY,
                    input.accessibilityServices,
                )
            }
        }

        // 6. Lock, developer options, USB debugging, patch age
        run {
            val notes = mutableListOf<String>()
            var points = 0
            var settings = WiretapSettings.NONE
            var unknown = false
            when (input.screenLockSet) {
                true -> notes += "Screen lock is on."
                false -> { notes += "No screen lock is set."; points += 15; settings = WiretapSettings.SECURITY }
                null -> { notes += "Screen lock state could not be read."; unknown = true }
            }
            when (input.adbEnabled) {
                null -> { notes += "USB debugging state could not be read."; unknown = true }
                0 -> notes += "USB debugging is off."
                else -> {
                    notes += "USB debugging is on, so a connected computer can control this phone."
                    points += 15
                    if (settings == WiretapSettings.NONE) settings = WiretapSettings.DEVELOPER
                }
            }
            when (input.developerOptions) {
                null -> unknown = true
                0 -> notes += "Developer Options are off."
                else -> {
                    notes += "Developer Options are on."
                    points += 5
                    if (settings == WiretapSettings.NONE) settings = WiretapSettings.DEVELOPER
                }
            }
            val age = patchAgeDays(input.securityPatch, input.today)
            when {
                age == null -> { notes += "Security patch date could not be read."; unknown = true }
                age <= 180 -> notes += "Security patch " + input.securityPatch + " is recent."
                else -> {
                    notes += "Security patch " + input.securityPatch + " is " + age + " days old. Install system updates."
                    points += 10
                    if (settings == WiretapSettings.NONE) settings = WiretapSettings.SECURITY
                }
            }
            val status = when {
                points > 0 -> WiretapStatus.WARNING
                unknown -> WiretapStatus.UNKNOWN
                else -> WiretapStatus.PASS
            }
            rows += WiretapRow("device", "Lock, developer options & patch", notes.joinToString(" "), status, points, settings)
        }

        val index = rows.sumOf { it.points }.coerceIn(0, 100)
        return WiretapReport(rows, index, levelFor(index))
    }
}
