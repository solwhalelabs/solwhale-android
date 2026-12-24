package com.solwhalelabs.app.tools.photoxray

import java.util.Locale
import kotlin.math.abs

data class PhotoMetadataSnapshot(
    val width: Int? = null,
    val height: Int? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val altitudeMeters: Double? = null,
    val dateTime: String? = null,
    val cameraMake: String? = null,
    val cameraModel: String? = null,
    val software: String? = null,
    val orientation: String? = null,
)

enum class MetadataExposure(val label: String) {
    HIGH("GPS location embedded"),
    MEDIUM("Device & time tags embedded"),
    LOW("Clean — minimal metadata"),
}

data class PhotoXRayReport(
    val exposure: MetadataExposure,
    val headline: String,
    val fields: List<Pair<String, String>>,
    val hasGps: Boolean,
    val gpsSummary: String?,
)

/**
 * Pure-Kotlin EXIF & GPS metadata analyzer for Photo GPS X-Ray.
 * Runs 100% on-device via Android Photo Picker (zero storage permissions).
 */
object PhotoExifAnalyzer {
    /** Parses EXIF rational DMS string such as "51/1,30/1,2600/100" with ref "N"/"S"/"E"/"W". */
    fun parseDmsToDecimal(dms: String?, ref: String?): Double? {
        if (dms.isNullOrBlank()) return null
        val parts = dms.split(",")
        if (parts.size != 3) return null
        val vals = parts.map { part ->
            val frac = part.trim().split("/")
            if (frac.size == 2) {
                val num = frac[0].toDoubleOrNull() ?: return null
                val den = frac[1].toDoubleOrNull() ?: return null
                if (den == 0.0) return null
                num / den
            } else {
                part.trim().toDoubleOrNull() ?: return null
            }
        }
        val decimal = vals[0] + (vals[1] / 60.0) + (vals[2] / 3600.0)
        val sign = if (ref?.trim()?.uppercase(Locale.ROOT) in setOf("S", "W")) -1.0 else 1.0
        return decimal * sign
    }

    fun formatCoordinate(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return String.format(Locale.ROOT, "%.5f° %s, %.5f° %s", abs(lat), latDir, abs(lon), lonDir)
    }

    fun analyze(snapshot: PhotoMetadataSnapshot): PhotoXRayReport {
        val hasGps = snapshot.latitude != null && snapshot.longitude != null
        val gpsSummary = if (hasGps) formatCoordinate(snapshot.latitude!!, snapshot.longitude!!) else null

        val fields = buildList {
            if (gpsSummary != null) add("GPS Coordinates" to gpsSummary)
            if (snapshot.altitudeMeters != null) {
                add("Altitude" to String.format(Locale.ROOT, "%.1f m", snapshot.altitudeMeters))
            }
            if (!snapshot.dateTime.isNullOrBlank()) add("Date & Time" to snapshot.dateTime.trim())
            val camera = listOfNotNull(
                snapshot.cameraMake?.trim()?.ifBlank { null },
                snapshot.cameraModel?.trim()?.ifBlank { null },
            ).joinToString(" ")
            if (camera.isNotBlank()) add("Camera / Device" to camera)
            if (!snapshot.software.isNullOrBlank()) add("Software" to snapshot.software.trim())
            if (snapshot.width != null && snapshot.height != null && snapshot.width > 0 && snapshot.height > 0) {
                add("Dimensions" to "${snapshot.width} × ${snapshot.height}")
            }
            if (!snapshot.orientation.isNullOrBlank()) add("Orientation" to snapshot.orientation.trim())
        }

        val hasDeviceOrTime = !snapshot.dateTime.isNullOrBlank() ||
            !snapshot.cameraMake.isNullOrBlank() ||
            !snapshot.cameraModel.isNullOrBlank() ||
            !snapshot.software.isNullOrBlank()

        val exposure = when {
            hasGps -> MetadataExposure.HIGH
            hasDeviceOrTime -> MetadataExposure.MEDIUM
            else -> MetadataExposure.LOW
        }

        val headline = when (exposure) {
            MetadataExposure.HIGH -> "Exact GPS coordinates are hidden inside this photo. Strip metadata before sharing."
            MetadataExposure.MEDIUM -> "No GPS coordinates found, but camera model or timestamp tags are still embedded."
            MetadataExposure.LOW -> "No GPS or camera tags were found inside this image."
        }

        return PhotoXRayReport(
            exposure = exposure,
            headline = headline,
            fields = fields,
            hasGps = hasGps,
            gpsSummary = gpsSummary,
        )
    }
}
