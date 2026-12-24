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
 */
object StalkerTrackerClassifier {
    const val APPLE_COMPANY_ID = 0x004C
    const val SAMSUNG_COMPANY_ID = 0x0075

    fun proximityForRssi(rssi: Int): ProximityBand = when {
        rssi >= -55 -> ProximityBand.VERY_CLOSE
        rssi >= -75 -> ProximityBand.NEARBY
        else -> ProximityBand.FAR
    }

    fun classify(
        name: String?,
        manufacturerId: Int?,
        payloadHex: String?,
        serviceUuids: List<String>,
        rssi: Int,
        deviceId: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ): DetectedTracker? {
        val cleanName = name?.trim().orEmpty()
        val lowerName = cleanName.lowercase(Locale.ROOT)
        val hex = payloadHex?.trim()?.lowercase(Locale.ROOT)?.replace(" ", "").orEmpty()
        val uuids = serviceUuids.map { it.lowercase(Locale.ROOT) }
        val proximity = proximityForRssi(rssi)
        val key = deviceId.ifBlank { cleanName.ifBlank { "tracker-${manufacturerId ?: 0}-${uuids.firstOrNull().orEmpty()}" } }

        // 1. Apple AirTag / Find My accessory (Company 0x004C + Find My subtype 0x12 or unpaired 0x0719)
        val isAppleFindMy = manufacturerId == APPLE_COMPANY_ID && (
            hex.startsWith("12") || hex.startsWith("0719")
        )
        if (isAppleFindMy) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.APPLE_FIND_MY,
                displayName = cleanName.ifBlank { TrackerBrand.APPLE_FIND_MY.label },
                rssi = rssi,
                proximity = proximity,
                reason = "Matches an Apple AirTag or Find My tracker broadcast.",
                nextSteps = listOf(
                    "Walk 50 metres away and scan again to check if it follows you.",
                    "Check coat pockets, bags, luggage lining, and vehicle wheel wells.",
                    "Hold the top of an NFC phone near a found AirTag to view its serial number.",
                ),
                lastSeenMs = nowMs,
            )
        }

        // 2. Samsung SmartTag (0xFD5A service UUID or Samsung company ID with SmartTag marker)
        val isSmartTag = uuids.any { it.contains("fd5a") } ||
            (manufacturerId == SAMSUNG_COMPANY_ID && (lowerName.contains("smarttag") || hex.startsWith("4204")))
        if (isSmartTag) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.SAMSUNG_SMARTTAG,
                displayName = cleanName.ifBlank { TrackerBrand.SAMSUNG_SMARTTAG.label },
                rssi = rssi,
                proximity = proximity,
                reason = "Matches a Samsung SmartTag tracker broadcast.",
                nextSteps = listOf(
                    "Move to a new location and run a second sweep to see if it stays with you.",
                    "Inspect bags, jackets, and under car seats.",
                    "Use SmartThings Find to ring or disable an unfamiliar SmartTag.",
                ),
                lastSeenMs = nowMs,
            )
        }

        // 3. Tile tracker (0xFEED / 0xFEEC)
        val isTile = uuids.any { it.contains("feed") || it.contains("feec") } || lowerName.contains("tile")
        if (isTile) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.TILE,
                displayName = cleanName.ifBlank { TrackerBrand.TILE.label },
                rssi = rssi,
                proximity = proximity,
                reason = "Matches a Tile item tracker broadcast.",
                nextSteps = listOf(
                    "Scan again after moving away to confirm whether it is travelling with you.",
                    "Check bags, wallets, keyrings, and car compartments.",
                    "Remove the battery if you find an unknown tracker you do not own.",
                ),
                lastSeenMs = nowMs,
            )
        }

        // 4. Chipolo tracker (0xFE33 / 0xFD65)
        val isChipolo = uuids.any { it.contains("fe33") || it.contains("fd65") } || lowerName.contains("chipolo")
        if (isChipolo) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.CHIPOLO,
                displayName = cleanName.ifBlank { TrackerBrand.CHIPOLO.label },
                rssi = rssi,
                proximity = proximity,
                reason = "Matches a Chipolo item tracker broadcast.",
                nextSteps = listOf(
                    "Move 50 metres away and sweep again to check if it stays nearby.",
                    "Inspect pockets, bags, and vehicle interior.",
                ),
                lastSeenMs = nowMs,
            )
        }

        // 5. Pebblebee tracker
        val isPebblebee = lowerName.contains("pebblebee") || (uuids.any { it.contains("fd44") } && lowerName.contains("clip"))
        if (isPebblebee) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.PEBBLEBEE,
                displayName = cleanName.ifBlank { TrackerBrand.PEBBLEBEE.label },
                rssi = rssi,
                proximity = proximity,
                reason = "Matches a Pebblebee tracker broadcast.",
                nextSteps = listOf(
                    "Move away and run another sweep to confirm if it is moving with you.",
                    "Check luggage, coats, and vehicle compartments.",
                ),
                lastSeenMs = nowMs,
            )
        }

        // 6. Google Find My Device Network (0xFEAA / 0xFCF1)
        val isGoogleFmdn = uuids.any { it.contains("feaa") || it.contains("fcf1") }
        if (isGoogleFmdn) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.GOOGLE_FMDN,
                displayName = cleanName.ifBlank { TrackerBrand.GOOGLE_FMDN.label },
                rssi = rssi,
                proximity = proximity,
                reason = "Matches a Google Find My Device tracker broadcast.",
                nextSteps = listOf(
                    "Walk away and rescan to check if this tracker follows you.",
                    "Open Android Unknown Tracker Alerts in Settings for extra details.",
                ),
                lastSeenMs = nowMs,
            )
        }

        // 7. Generic tracker name fallback
        if (lowerName.contains("airtag") || lowerName.contains("tracker") || lowerName.contains("itag")) {
            return DetectedTracker(
                id = key,
                brand = TrackerBrand.UNKNOWN_TRACKER,
                displayName = cleanName,
                rssi = rssi,
                proximity = proximity,
                reason = "Device name matches a Bluetooth item tracker.",
                nextSteps = listOf(
                    "Move to another spot and scan again to check if it follows you.",
                    "Check bags, pockets, and personal belongings.",
                ),
                lastSeenMs = nowMs,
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
