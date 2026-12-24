package com.solwhalelabs.app.tools.tripwire

import java.util.Locale

enum class SensorAccessLevel(val label: String, val sortRank: Int) {
    ELEVATED_COMBO("Mic / Camera + Background", 0),
    BOTH_MIC_CAM("Mic + Camera", 1),
    MIC_ONLY("Microphone", 2),
    CAMERA_ONLY("Camera", 3),
}

data class SensorAppInput(
    val appName: String,
    val packageName: String,
    val grantedPermissions: Set<String>,
    val requestedPermissions: Set<String>,
    val isSystemApp: Boolean,
)

data class TripwireAppEntry(
    val appName: String,
    val packageName: String,
    val hasMic: Boolean,
    val hasCamera: Boolean,
    val hasBackgroundOrOverlay: Boolean,
    val isGranted: Boolean,
    val level: SensorAccessLevel,
    val reason: String,
)

data class TripwireReport(
    val totalAppsChecked: Int,
    val elevatedCount: Int,
    val micAndCameraCount: Int,
    val micOnlyCount: Int,
    val cameraOnlyCount: Int,
    val entries: List<TripwireAppEntry>,
    val summary: String,
)

/**
 * Pure-Kotlin on-device analyzer for apps holding Microphone and Camera permissions.
 * Requires ZERO CAMERA and ZERO RECORD_AUDIO permissions in SolWhale itself.
 */
object MicCameraTripwireAnalyzer {
    const val PERM_CAMERA = "android.permission.CAMERA"
    const val PERM_RECORD_AUDIO = "android.permission.RECORD_AUDIO"

    private val BACKGROUND_OR_OVERLAY_PERMS = setOf(
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.ACCESS_BACKGROUND_LOCATION",
        "android.permission.FOREGROUND_SERVICE_MICROPHONE",
        "android.permission.FOREGROUND_SERVICE_CAMERA",
        "android.permission.RECEIVE_BOOT_COMPLETED",
    )

    fun analyze(
        apps: List<SensorAppInput>,
        includeSystemApps: Boolean = false,
    ): TripwireReport {
        val candidates = if (includeSystemApps) apps else apps.filterNot { it.isSystemApp }
        val entries = mutableListOf<TripwireAppEntry>()

        for (app in candidates) {
            val allPerms = app.grantedPermissions + app.requestedPermissions
            val hasMic = PERM_RECORD_AUDIO in allPerms
            val hasCamera = PERM_CAMERA in allPerms
            if (!hasMic && !hasCamera) continue

            val micGranted = PERM_RECORD_AUDIO in app.grantedPermissions
            val camGranted = PERM_CAMERA in app.grantedPermissions
            val isGranted = micGranted || camGranted
            val hasBgOrOverlay = allPerms.any { it in BACKGROUND_OR_OVERLAY_PERMS }

            val level = when {
                hasBgOrOverlay && (hasMic || hasCamera) -> SensorAccessLevel.ELEVATED_COMBO
                hasMic && hasCamera -> SensorAccessLevel.BOTH_MIC_CAM
                hasMic -> SensorAccessLevel.MIC_ONLY
                else -> SensorAccessLevel.CAMERA_ONLY
            }

            val accessWord = if (isGranted) "Allowed" else "Requested"
            val reason = when (level) {
                SensorAccessLevel.ELEVATED_COMBO -> {
                    val sensors = listOfNotNull(
                        if (hasMic) "microphone" else null,
                        if (hasCamera) "camera" else null,
                    ).joinToString(" & ")
                    "$accessWord $sensors access combined with background or screen-overlay permission."
                }
                SensorAccessLevel.BOTH_MIC_CAM -> "$accessWord both microphone and camera access."
                SensorAccessLevel.MIC_ONLY -> "$accessWord microphone access."
                SensorAccessLevel.CAMERA_ONLY -> "$accessWord camera access."
            }

            entries.add(
                TripwireAppEntry(
                    appName = app.appName.ifBlank { app.packageName },
                    packageName = app.packageName,
                    hasMic = hasMic,
                    hasCamera = hasCamera,
                    hasBackgroundOrOverlay = hasBgOrOverlay,
                    isGranted = isGranted,
                    level = level,
                    reason = reason,
                ),
            )
        }

        val sorted = entries.sortedWith(
            compareBy<TripwireAppEntry> { it.level.sortRank }
                .thenByDescending { it.isGranted }
                .thenBy { it.appName.lowercase(Locale.ROOT) },
        )

        val elevated = sorted.count { it.level == SensorAccessLevel.ELEVATED_COMBO }
        val both = sorted.count { it.hasMic && it.hasCamera }
        val micOnly = sorted.count { it.hasMic && !it.hasCamera }
        val camOnly = sorted.count { !it.hasMic && it.hasCamera }

        val summary = when {
            sorted.isEmpty() -> "No installed user apps currently list microphone or camera access."
            elevated > 0 -> "$elevated app${if (elevated == 1) "" else "s"} pair mic or camera access with background or overlay permissions."
            both > 0 -> "$both app${if (both == 1) "" else "s"} can access both your microphone and camera."
            else -> "${sorted.size} app${if (sorted.size == 1) "" else "s"} list microphone or camera access."
        }

        return TripwireReport(
            totalAppsChecked = candidates.size,
            elevatedCount = elevated,
            micAndCameraCount = both,
            micOnlyCount = micOnly,
            cameraOnlyCount = camOnly,
            entries = sorted,
            summary = summary,
        )
    }
}
