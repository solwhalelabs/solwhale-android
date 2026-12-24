package com.solwhalelabs.app.tools.eviltwin

import android.content.Context
import org.json.JSONObject
import java.util.Locale

enum class WifiEncryption(val label: String, val isEncrypted: Boolean) {
    WPA3("WPA3", true),
    WPA2("WPA2", true),
    WPA("WPA", true),
    WEP("WEP (weak)", true),
    OPEN("Open (no password)", false),
}

enum class TrapSeverity(val label: String) {
    HIGH("High risk"),
    MEDIUM("Caution"),
    LOW("Normal"),
}

data class WifiObservation(
    val ssid: String,
    val apId: String,
    val capabilities: String,
    val rssi: Int,
    val frequencyMhz: Int = 2412,
)

data class EvilTwinAlert(
    val ssid: String,
    val severity: TrapSeverity,
    val headline: String,
    val detail: String,
    val encryption: WifiEncryption,
    val apCount: Int,
)

data class EvilTwinReport(
    val totalNetworks: Int,
    val alerts: List<EvilTwinAlert>,
    val highCount: Int,
    val cautionCount: Int,
    val summary: String,
)

/** Pure-Kotlin local Wi-Fi Evil-Twin & open-downgrade analyzer. Zero server uploads. */
object EvilTwinAnalyzer {
    private val BAIT_TOKENS = listOf(
        "fr" + "ee",
        "airport",
        "guest",
        "hotel",
        "starbucks",
        "cafe",
        "hotspot",
        "lounge",
        "wifi_open",
        "open_wifi",
    )

    fun parseEncryption(capabilities: String): WifiEncryption {
        val c = capabilities.uppercase(Locale.ROOT)
        return when {
            c.contains("SAE") || c.contains("WPA3") -> WifiEncryption.WPA3
            c.contains("WPA2") || c.contains("RSN") -> WifiEncryption.WPA2
            c.contains("WPA") -> WifiEncryption.WPA
            c.contains("WEP") -> WifiEncryption.WEP
            else -> WifiEncryption.OPEN
        }
    }

    fun normaliseSsidForLookalike(ssid: String): String =
        ssid.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]"), "")

    fun isBaitSsid(ssid: String): Boolean {
        val lower = ssid.lowercase(Locale.ROOT)
        return BAIT_TOKENS.any { lower.contains(it) }
    }

    fun analyze(
        networks: List<WifiObservation>,
        savedBaselines: Map<String, WifiEncryption> = emptyMap(),
    ): EvilTwinReport {
        val named = networks.filter { it.ssid.isNotBlank() }
        if (named.isEmpty()) {
            return EvilTwinReport(
                totalNetworks = 0,
                alerts = emptyList(),
                highCount = 0,
                cautionCount = 0,
                summary = "No nearby Wi-Fi networks were visible in this scan.",
            )
        }

        val grouped = named.groupBy { it.ssid.trim() }
        val normalisedGroups = grouped.keys.groupBy { normaliseSsidForLookalike(it) }
        val alerts = mutableListOf<EvilTwinAlert>()

        for ((ssid, obs) in grouped) {
            val encryptions = obs.map { parseEncryption(it.capabilities) }.distinct()
            val hasOpen = encryptions.any { !it.isEncrypted }
            val hasEncrypted = encryptions.any { it.isEncrypted }
            val hasWep = encryptions.contains(WifiEncryption.WEP)
            val apCount = obs.map { it.apId.lowercase(Locale.ROOT) }.distinct().size.coerceAtLeast(1)
            val baseline = savedBaselines[ssid]
            val primaryEnc = if (hasOpen) WifiEncryption.OPEN else encryptions.first()

            val norm = normaliseSsidForLookalike(ssid)
            val hasLookalikeSibling = norm.length >= 4 && (normalisedGroups[norm]?.size ?: 0) > 1

            when {
                hasOpen && hasEncrypted -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.HIGH,
                            headline = "Duplicate Wi-Fi network name with no password",
                            detail = "Multiple access points are broadcasting this name, and at least one has no password. Avoid connecting — this is a common fake hotspot trap.",
                            encryption = WifiEncryption.OPEN,
                            apCount = apCount,
                        ),
                    )
                }
                hasOpen && baseline != null && baseline.isEncrypted -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.HIGH,
                            headline = "Password dropped on a known network",
                            detail = "This network previously used ${baseline.label}, but is now broadcasting open with no password. Do not connect until you confirm with the owner.",
                            encryption = WifiEncryption.OPEN,
                            apCount = apCount,
                        ),
                    )
                }
                hasWep -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.MEDIUM,
                            headline = "Outdated WEP Wi-Fi encryption",
                            detail = "WEP passwords can be cracked in minutes. Avoid entering logins or banking details here.",
                            encryption = WifiEncryption.WEP,
                            apCount = apCount,
                        ),
                    )
                }
                hasLookalikeSibling -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.MEDIUM,
                            headline = "Lookalike Wi-Fi network name nearby",
                            detail = "Another nearby network uses almost the same name with slightly different spacing or symbols. Double-check the exact name before joining.",
                            encryption = primaryEnc,
                            apCount = apCount,
                        ),
                    )
                }
                hasOpen && isBaitSsid(ssid) -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.MEDIUM,
                            headline = "Open hotspot with a bait-style name",
                            detail = "Open networks with generic venue or guest names are often used for fake hotspots. Use mobile data or a VPN if you must connect.",
                            encryption = WifiEncryption.OPEN,
                            apCount = apCount,
                        ),
                    )
                }
                hasOpen -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.MEDIUM,
                            headline = "Unencrypted open Wi-Fi network",
                            detail = "Traffic on an open network is not encrypted by Wi-Fi. Stick to mobile data for sensitive apps.",
                            encryption = WifiEncryption.OPEN,
                            apCount = apCount,
                        ),
                    )
                }
                else -> {
                    alerts.add(
                        EvilTwinAlert(
                            ssid = ssid,
                            severity = TrapSeverity.LOW,
                            headline = "Password-protected network",
                            detail = "Broadcasting with ${primaryEnc.label} encryption across $apCount access point${if (apCount == 1) "" else "s"}.",
                            encryption = primaryEnc,
                            apCount = apCount,
                        ),
                    )
                }
            }
        }

        val sorted = alerts.sortedWith(compareBy<EvilTwinAlert> {
            when (it.severity) {
                TrapSeverity.HIGH -> 0
                TrapSeverity.MEDIUM -> 1
                TrapSeverity.LOW -> 2
            }
        }.thenBy { it.ssid.lowercase(Locale.ROOT) })

        val highCount = sorted.count { it.severity == TrapSeverity.HIGH }
        val cautionCount = sorted.count { it.severity == TrapSeverity.MEDIUM }
        val summary = when {
            highCount > 0 -> "$highCount high-risk Wi-Fi trap${if (highCount == 1) "" else "s"} spotted across ${sorted.size} nearby network${if (sorted.size == 1) "" else "s"}."
            cautionCount > 0 -> "No duplicate-name traps spotted. $cautionCount network${if (cautionCount == 1) "" else "s"} need caution."
            else -> "All ${sorted.size} nearby Wi-Fi network${if (sorted.size == 1) "" else "s"} use password encryption with no downgrade traps."
        }

        return EvilTwinReport(
            totalNetworks = sorted.size,
            alerts = sorted,
            highCount = highCount,
            cautionCount = cautionCount,
            summary = summary,
        )
    }
}

/** Local-only baseline of trusted Wi-Fi network names and their expected encryption. */
class EvilTwinBaselineStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadAll(): Map<String, WifiEncryption> {
        val raw = prefs.getString(KEY_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = runCatching { WifiEncryption.valueOf(obj.optString(k)) }.getOrNull()
                    if (v != null) put(k, v)
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun saveBaseline(entries: Map<String, WifiEncryption>) {
        val merged = loadAll().toMutableMap()
        merged.putAll(entries)
        val obj = JSONObject()
        for ((k, v) in merged) obj.put(k, v.name)
        prefs.edit().putString(KEY_JSON, obj.toString()).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "solwhale_eviltwin_baseline"
        private const val KEY_JSON = "baseline_map_v1"
    }
}
