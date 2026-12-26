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

enum class ProximityBand(val label: String, val shortTag: String) {
    VERY_CLOSE("Very close", "NEAR"),
    NEARBY("Nearby", "MEDIUM"),
    FAR("Far", "FAR"),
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
    val bleAddress: String = id,
    val dedupKey: String = id,
    val seenCount: Int = 1,
)

/**
 * Pure-Kotlin classifier for nearby Bluetooth Low Energy item trackers.
 * Runs 100% on-device with zero server uploads.
 *
 * v2.7.0: strict separated-tracker matching — ignores ordinary phones, tablets,
 * computers, earbuds, generic Eddystone beacons, and normal-mode Google FMDN 0x40
 * frames so only genuinely separated trackers (e.g. Apple Offline Finding AirTag/Find My
 * and Google FMDN 0x41 Unwanted Tracking Protection frames) are flagged.
 */
object StalkerTrackerClassifier {
    const val APPLE_COMPANY_ID = 0x004C
    const val SAMSUNG_COMPANY_ID = 0x0075

    /** Apple Offline Finding: type 0x12, length 0x19 (25 bytes) -> 27 bytes total. */
    const val APPLE_OFFLINE_FINDING_MIN_HEX = 54

    /** Google FMDN EID frame: frame type (0x41) + 20-byte EID + flags -> 22 bytes minimum. */
    const val FMDN_EID_MIN_HEX = 44

    fun proximityForRssi(rssi: Int): ProximityBand = when {
        rssi >= -55 -> ProximityBand.VERY_CLOSE
        rssi >= -75 -> ProximityBand.NEARBY
        else -> ProximityBand.FAR
    }

    /** Formats a BLE MAC like AA:BB:CC:DD:A4:3F as "··:A4:3F" for compact hardware telemetry. */
    fun shortMac(address: String?): String {
        val clean = address?.trim()?.uppercase(Locale.ROOT).orEmpty()
        val parts = clean.split(":")
        return if (parts.size == 6) {
            "··:${parts[4]}:${parts[5]}"
        } else if (clean.length >= 6) {
            "··:${clean.takeLast(5)}"
        } else {
            clean.ifBlank { "··:··" }
        }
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

    /**
     * Google Find My Device Network Unwanted Tracking Protection (UTP) frame carried
     * in 0xFEAA service data. ONLY frame type 0x41 (separated tracker mode, >= 22 bytes)
     * qualifies. Normal-mode 0x40 frames broadcast by everyday Android phones, tablets,
     * Pixel Buds, and Fast Pair accessories are strictly ignored.
     */
    fun isFmdnEidFrame(serviceDataHex: String?): Boolean {
        val hex = cleanHex(serviceDataHex)
        if (hex.length < FMDN_EID_MIN_HEX) return false
        return hex.startsWith("41")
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

        fun hit(brand: TrackerBrand, reason: String, dedupKey: String = key, steps: List<String> = emptyList()) = DetectedTracker(
            id = key,
            brand = brand,
            displayName = cleanName.ifBlank { brand.label },
            rssi = rssi,
            proximity = proximity,
            reason = reason,
            nextSteps = steps,
            lastSeenMs = nowMs,
            bleAddress = deviceId.ifBlank { key },
            dedupKey = dedupKey,
            seenCount = 1,
        )

        // 1. Apple AirTag / third-party Find My item tracker, separated from its owner.
        if (isSeparatedAppleTracker(manufacturerId, payloadHex)) {
            val cleanPayload = cleanHex(payloadHex)
            val appleDedup = if (cleanPayload.length >= APPLE_OFFLINE_FINDING_MIN_HEX) {
                "apple:" + cleanPayload.substring(6, APPLE_OFFLINE_FINDING_MIN_HEX)
            } else {
                key
            }
            return hit(
                brand = TrackerBrand.APPLE_FIND_MY,
                reason = "Separated Apple Find My tracker",
                dedupKey = appleDedup,
            )
        }

        // 2. Samsung SmartTag: service UUID 0xFD5A only.
        if ("fd5a" in shorts) {
            val fd5a = data["fd5a"]
            val dedup = if (!fd5a.isNullOrEmpty() && fd5a.length >= 16) "smarttag:${fd5a.take(24)}" else key
            return hit(
                brand = TrackerBrand.SAMSUNG_SMARTTAG,
                reason = "Samsung SmartTag broadcast",
                dedupKey = dedup,
            )
        }

        // 3. Tile tracker: service UUID 0xFEED / 0xFEEC only.
        if ("feed" in shorts || "feec" in shorts) {
            return hit(
                brand = TrackerBrand.TILE,
                reason = "Tile tracker broadcast",
            )
        }

        // 4. Chipolo tracker: service UUID 0xFE33 / 0xFD65 only.
        if ("fe33" in shorts || "fd65" in shorts) {
            return hit(
                brand = TrackerBrand.CHIPOLO,
                reason = "Chipolo tracker broadcast",
            )
        }

        // 5. Pebblebee tracker: service UUID 0xFD44 only.
        if ("fd44" in shorts) {
            return hit(
                brand = TrackerBrand.PEBBLEBEE,
                reason = "Pebblebee tracker broadcast",
            )
        }

        // 6. Google Find My Device Network: 0xFEAA ONLY with separated UTP 0x41 EID frame (>= 22 bytes),
        //    or 0xFCF1 with tracker service data. Normal-mode 0x40 phones/earbuds and generic Eddystone beacons are ignored.
        val feaa = data["feaa"]
        val fcf1 = data["fcf1"]
        if (isFmdnEidFrame(feaa)) {
            val eidDedup = "fmdn:" + feaa!!.substring(2, 42)
            return hit(
                brand = TrackerBrand.GOOGLE_FMDN,
                reason = "Separated Google Find My tag",
                dedupKey = eidDedup,
            )
        }
        if ("fcf1" in shorts && !fcf1.isNullOrEmpty() && fcf1.length >= 2) {
            return hit(
                brand = TrackerBrand.GOOGLE_FMDN,
                reason = "Google Find My tag",
                dedupKey = "fcf1:$fcf1",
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
