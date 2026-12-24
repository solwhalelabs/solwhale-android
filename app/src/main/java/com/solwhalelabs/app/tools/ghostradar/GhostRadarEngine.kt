package com.solwhalelabs.app.tools.ghostradar

import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import java.util.Locale

enum class RadarCategory(val label: String) {
    ALL("All"),
    HIDDEN_WIFI("Hidden Wi-Fi"),
    CAMERA_IOT("Camera / IoT"),
    TRACKER_BEACON("Tracker Beacons"),
}

enum class RadarRisk(val label: String, val sortRank: Int) {
    HIGH("High", 0),
    MEDIUM("Caution", 1),
    LOW("Info", 2),
}

data class RadarTarget(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: RadarCategory,
    val risk: RadarRisk,
    val rssi: Int,
    val signalBars: Int,
    val proximityLabel: String,
    val vendorOrBrand: String,
    val guidance: String,
)

/**
 * Pure-Kotlin unified local Wi-Fi & Bluetooth hidden-device / anomaly radar classifier.
 * Runs 100% on-device with zero server uploads.
 */
object GhostRadarEngine {
    private val CAMERA_IOT_OUIS: Map<String, String> = mapOf(
        "44:19:B6" to "Hikvision Camera",
        "C0:56:E3" to "Hikvision Camera",
        "BC:AD:28" to "Hikvision Camera",
        "3C:EF:8C" to "Dahua Camera",
        "A0:BD:1D" to "Dahua Camera",
        "24:6F:28" to "Espressif IoT Module",
        "30:AE:A4" to "Espressif IoT Module",
        "A4:CF:12" to "Espressif IoT Module",
        "2C:AA:8E" to "Wyze Camera",
        "7C:78:B2" to "Wyze Camera",
        "34:3E:A4" to "Ring Camera",
        "54:E0:19" to "Ring Camera",
        "EC:71:DB" to "Reolink Camera",
        "B8:27:EB" to "Raspberry Pi",
        "DC:A6:32" to "Raspberry Pi",
        "E4:5F:01" to "Raspberry Pi",
        "00:13:37" to "Wi-Fi Pineapple / Test Hardware",
        "80:E1:26" to "Flipper / BLE Module",
    )

    fun normaliseOuiPrefix(raw: String): String? {
        val hex = raw.uppercase(Locale.ROOT).replace(Regex("[^0-9A-F]"), "")
        if (hex.length < 6) return null
        return "${hex.substring(0, 2)}:${hex.substring(2, 4)}:${hex.substring(4, 6)}"
    }

    fun lookupOui(macOrPrefix: String): String? {
        val prefix = normaliseOuiPrefix(macOrPrefix) ?: return null
        return CAMERA_IOT_OUIS[prefix]
    }

    fun signalBars(rssi: Int): Int = when {
        rssi >= -55 -> 4
        rssi >= -68 -> 3
        rssi >= -80 -> 2
        else -> 1
    }

    fun proximityLabel(rssi: Int): String = when {
        rssi >= -55 -> "Very close"
        rssi >= -72 -> "Nearby"
        else -> "Far"
    }

    fun classifyWifi(
        ssid: String?,
        mac: String,
        rssi: Int,
        capabilities: String = "",
    ): RadarTarget? {
        val cleanSsid = ssid?.trim().orEmpty()
        val vendor = lookupOui(mac)
        val bars = signalBars(rssi)
        val prox = proximityLabel(rssi)
        val id = "wifi-" + mac.lowercase(Locale.ROOT).ifBlank { cleanSsid.ifBlank { "hidden-$rssi" } }

        if (vendor != null) {
            val isStrong = rssi >= -65
            return RadarTarget(
                id = id,
                title = cleanSsid.ifBlank { "Hidden $vendor" },
                subtitle = "$vendor · $rssi dBm ($prox)",
                category = RadarCategory.CAMERA_IOT,
                risk = if (isStrong || cleanSsid.isBlank()) RadarRisk.HIGH else RadarRisk.MEDIUM,
                rssi = rssi,
                signalBars = bars,
                proximityLabel = prox,
                vendorOrBrand = vendor,
                guidance = "Hardware prefix matches $vendor. Inspect vents, smoke detectors, power adapters, and clocks nearby if you do not expect this device.",
            )
        }

        if (cleanSsid.isBlank() || cleanSsid.equals("<unknown ssid>", ignoreCase = true)) {
            val isStrong = rssi >= -62
            return RadarTarget(
                id = id,
                title = "Hidden Wi-Fi Network",
                subtitle = "Unnamed hotspot · $rssi dBm ($prox)",
                category = RadarCategory.HIDDEN_WIFI,
                risk = if (isStrong) RadarRisk.HIGH else RadarRisk.MEDIUM,
                rssi = rssi,
                signalBars = bars,
                proximityLabel = prox,
                vendorOrBrand = "Hidden Access Point",
                guidance = "An access point is broadcasting without a visible name. Strong hidden networks inside a hotel room or rental warrant a quick visual check.",
            )
        }

        val lower = cleanSsid.lowercase(Locale.ROOT)
        if (lower.contains("ipcam") || lower.contains("spycam") || lower.contains("pineapple") || lower.contains("hdwifi")) {
            return RadarTarget(
                id = id,
                title = cleanSsid,
                subtitle = "Camera or hotspot pattern · $rssi dBm ($prox)",
                category = RadarCategory.CAMERA_IOT,
                risk = RadarRisk.HIGH,
                rssi = rssi,
                signalBars = bars,
                proximityLabel = prox,
                vendorOrBrand = "Camera / Rogue AP",
                guidance = "Network name matches a common mini-camera or rogue hotspot pattern. Check nearby outlets and shelves.",
            )
        }

        return null
    }

    fun classifyBle(
        name: String?,
        mac: String,
        manufacturerId: Int?,
        payloadHex: String?,
        serviceUuids: List<String>,
        rssi: Int,
    ): RadarTarget? {
        val bars = signalBars(rssi)
        val prox = proximityLabel(rssi)
        val id = "ble-" + mac.lowercase(Locale.ROOT).ifBlank { (name ?: "beacon") + "-$rssi" }

        val tracker = StalkerTrackerClassifier.classify(
            name = name,
            manufacturerId = manufacturerId,
            payloadHex = payloadHex,
            serviceUuids = serviceUuids,
            rssi = rssi,
            deviceId = mac,
        )
        if (tracker != null) {
            return RadarTarget(
                id = id,
                title = tracker.displayName,
                subtitle = "${tracker.brand.label} · $rssi dBm ($prox)",
                category = RadarCategory.TRACKER_BEACON,
                risk = if (rssi >= -65) RadarRisk.HIGH else RadarRisk.MEDIUM,
                rssi = rssi,
                signalBars = bars,
                proximityLabel = prox,
                vendorOrBrand = tracker.brand.label,
                guidance = tracker.reason + " Walk 50 metres away and rescan to check whether it follows you.",
            )
        }

        val lowerName = name?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (lowerName.contains("flipper")) {
            return RadarTarget(
                id = id,
                title = name!!.trim(),
                subtitle = "Nearby BLE multitool · $rssi dBm ($prox)",
                category = RadarCategory.TRACKER_BEACON,
                risk = RadarRisk.MEDIUM,
                rssi = rssi,
                signalBars = bars,
                proximityLabel = prox,
                vendorOrBrand = "Flipper BLE",
                guidance = "A nearby Bluetooth testing device is advertising. Decline unexpected pairing popups.",
            )
        }

        val vendor = lookupOui(mac)
        if (vendor != null) {
            return RadarTarget(
                id = id,
                title = name?.ifBlank { null } ?: vendor,
                subtitle = "$vendor · $rssi dBm ($prox)",
                category = RadarCategory.CAMERA_IOT,
                risk = if (rssi >= -62) RadarRisk.HIGH else RadarRisk.MEDIUM,
                rssi = rssi,
                signalBars = bars,
                proximityLabel = prox,
                vendorOrBrand = vendor,
                guidance = "Bluetooth hardware prefix matches $vendor.",
            )
        }

        return null
    }

    fun sortTargets(targets: Collection<RadarTarget>): List<RadarTarget> =
        targets.sortedWith(compareBy<RadarTarget> { it.risk.sortRank }.thenByDescending { it.rssi })
}
