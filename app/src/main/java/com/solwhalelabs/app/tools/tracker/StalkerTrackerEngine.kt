package com.solwhalelabs.app.tools.tracker

import java.util.Locale

enum class TrackerBrand(val label: String) {
    APPLE_FIND_MY("Apple AirTag / Find My"),
    SAMSUNG_SMARTTAG("Samsung SmartTag"),
    TILE("Tile Tracker"),
    CHIPOLO("Chipolo Tracker"),
    PEBBLEBEE("Pebblebee Tracker"),
    GOOGLE_FMDN("Google Find My Device"),
    UNKNOWN_TRACKER("Unknown Bluetooth Tracker"),
}

enum class ProximityBand(val label: String) {
    VERY_CLOSE("Very close"),
    NEARBY("Nearby"),
    FAR("Far"),
}

data class DetectedTracker(
    val id: String,
    val brand: TrackerBrand,
    val displayName: String,
    val rssi: Int,
    val proximity: ProximityBand,
    val reason: String,
    val nextSteps: List<String>,
    val lastSeenMs: Long = System.currentTimeMillis(),
)

/**
 * Pure-Kotlin classifier for nearby Bluetooth Low Energy item trackers.
 * Runs 100% on-device with zero server uploads.
 *
 * v2.5.0: strict matching so ordinary phones, tablets, computers, earbuds and
 * smart-home beacons are never reported as separated item trackers.
 */
object StalkerTrackerClassifier {
    const val APPLE_COMPANY_ID = 0x004C
    const val SAMSUNG_COMPANY_ID = 0x0075

    /** Apple Offline Finding: type 0x12, length 0x19 (25 bytes) -> 27 bytes total. */
    const val APPLE_OFFLINE_FINDING_MIN_HEX = 54

    /** Google FMDN EID frame: frame type + 20-byte EID + flags -> 22 bytes minimum. */
    const val FMDN_EID_MIN_HEX = 44

    fun proximityForRssi(rssi: Int): ProximityBand = when {
        rssi >= -55 -> ProximityBand.VERY_CLOSE
        rssi >= -75 -> ProximityBand.NEARBY
        else -> ProximityBand.FAR
    }

    /** Returns the 16-bit short form ("fd5a") of a Bluetooth base UUID, or null for 128-bit vendor UUIDs. */
    fun shortUuid(uuid: String): String? {
        val u = uuid.trim().lowercase(Locale.ROOT).removePrefix("0x")
        if (u.length == 4 && u.all { it in '0'..'9' || it in 'a'..'f' }) return u
        val m = Regex("^0000([0-9a-f]{4})-0000-1000-8000-00805f9b34fb$").find(u) ?: return null
        return m.groupValues[1]
    }

    private fun cleanHex(hex: String?): String =
        hex?.trim()?.lowercase(Locale.ROOT)?.replace(" ", "")?.replace(":", "").orEmpty()

    /**
     * Apple Find My Offline Finding advertisement for a *separated* item tracker.
     * Only type 0x12 / length 0x19 with status device-type bits 0x10 (AirTag) or
     * 0x20 (third-party Find My accessory) qualifies. 0x00 (iPhone, iPad, Mac, Watch)
     * and 0x30 (AirPods) are ignored, as is Apple Proximity Pairing (0x07 0x19).
     */
    fun isSeparatedAppleTracker(manufacturerId: Int?, payloadHex: String?): Boolean {
        if (manufacturerId != APPLE_COMPANY_ID) return false
        val hex = cleanHex(payloadHex)
        if (!hex.startsWith("1219")) return false
        if (hex.length < APPLE_OFFLINE_FINDING_MIN_HEX) return false
        val status = hex.substring(4, 6).toIntOrNull(16) ?: return false
        return when (status and 0x30) {
            0x10, 0x20 -> true
            else -> false
        }
    }

    /** Google Find My Device Network EID frame carried in 0xFEAA service data. */
    fun isFmdnEidFrame(serviceDataHex: String?): Boolean {
        val hex = cleanHex(serviceDataHex)
        if (hex.length < FMDN_EID_MIN_HEX) return false
        return hex.startsWith("40") || hex.startsWith("41")
    }

    fun classify(
        name: String?,
        manufacturerId: Int?,
        payloadHex: String?,
        serviceUuids: List<String>,
        rssi: Int,
        deviceId: String = "",
        nowMs: Long = System.currentTimeMillis(),
        serviceDataHex: Map<String, String> = emptyMap(),
    ): DetectedTracker? {
        val cleanName = name?.trim().orEmpty()
        val proximity = proximityForRssi(rssi)
        val key = deviceId.ifBlank { cleanName.ifBlank { "tracker-${manufacturerId ?: 0}-${serviceUuids.firstOrNull().orEmpty()}" } }

        val shorts = HashSet<String>()
        serviceUuids.mapNotNullTo(shorts) { shortUuid(it) }
        val data = HashMap<String, String>()
        for ((uuid, hex) in serviceDataHex) {
            val s = shortUuid(uuid) ?: continue
            shorts += s
            data[s] = cleanHex(hex)
        }

        fun hit(brand: TrackerBrand, reason: String, steps: List<String>) = DetectedTracker(
            id = key,
            brand = brand,
            displayName = cleanName.ifBlank { brand.label },
            rssi = rssi,
            proximity = proximity,
            reason = reason,
            nextSteps = steps,
            lastSeenMs = nowMs,
        )

        // 1. Apple AirTag / third-party Find My item tracker, separated from its owner.
        if (isSeparatedAppleTracker(manufacturerId, payloadHex)) {
            return hit(
                TrackerBrand.APPLE_FIND_MY,
                "Separated Apple AirTag or Find My tracker broadcast.",
                listOf(
                    "Walk 50 metres away and scan again to check if it follows you.",
                    "Check coat pockets, bags, luggage lining, and vehicle wheel wells.",
                    "Hold the top of an NFC phone near a found AirTag to view its serial number.",
                ),
            )
        }

        // 2. Samsung SmartTag: service UUID 0xFD5A only.
        if ("fd5a" in shorts) {
            return hit(
                TrackerBrand.SAMSUNG_SMARTTAG,
                "Matches a Samsung SmartTag tracker broadcast.",
                listOf(
                    "Move to a new location and run a second sweep to see if it stays with you.",
                    "Inspect bags, jackets, and under car seats.",
                    "Use SmartThings Find to ring or disable an unfamiliar SmartTag.",
                ),
            )
        }

        // 3. Tile tracker: service UUID 0xFEED / 0xFEEC only.
        if ("feed" in shorts || "feec" in shorts) {
            return hit(
                TrackerBrand.TILE,
                "Matches a Tile item tracker broadcast.",
                listOf(
                    "Scan again after moving away to confirm whether it is travelling with you.",
                    "Check bags, wallets, keyrings, and car compartments.",
                    "Remove the battery if you find an unknown tracker you do not own.",
                ),
            )
        }

        // 4. Chipolo tracker: service UUID 0xFE33 / 0xFD65 only.
        if ("fe33" in shorts || "fd65" in shorts) {
            return hit(
                TrackerBrand.CHIPOLO,
                "Matches a Chipolo item tracker broadcast.",
                listOf(
                    "Move 50 metres away and sweep again to check if it stays nearby.",
                    "Inspect pockets, bags, and vehicle interior.",
                ),
            )
        }

        // 5. Pebblebee tracker: service UUID 0xFD44 only.
        if ("fd44" in shorts) {
            return hit(
                TrackerBrand.PEBBLEBEE,
                "Matches a Pebblebee tracker broadcast.",
                listOf(
                    "Move away and run another sweep to confirm if it is moving with you.",
                    "Check luggage, coats, and vehicle compartments.",
                ),
            )
        }

        // 6. Google Find My Device Network: 0xFEAA only with an FMDN EID frame (0x40 / 0x41),
        //    or 0xFCF1 with tracker service data. Generic Eddystone beacons are ignored.
        val feaa = data["feaa"]
        val fcf1 = data["fcf1"]
        val isGoogleFmdn = isFmdnEidFrame(feaa) || ("fcf1" in shorts && !fcf1.isNullOrEmpty() && fcf1.length >= 2)
        if (isGoogleFmdn) {
            return hit(
                TrackerBrand.GOOGLE_FMDN,
                "Matches a Google Find My Device tracker broadcast.",
                listOf(
                    "Walk away and rescan to check if this tracker follows you.",
                    "Open Android Unknown Tracker Alerts in Settings for extra details.",
                ),
            )
        }

        return null
    }

    fun bytesToHex(bytes: ByteArray?): String {
        if (bytes == null || bytes.isEmpty()) return ""
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            sb.append(String.format(Locale.ROOT, "%02x", b.toInt() and 0xFF))
        }
        return sb.toString()
    }
}
