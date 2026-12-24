package com.solwhalelabs.app.tools.permspy

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings

enum class SpyRiskLevel { HIGH, MEDIUM }

data class InstalledAppSnapshot(
    val packageName: String,
    val appLabel: String,
    val isSystemApp: Boolean,
    val grantedPermissions: Set<String>,
)

data class PermissionSpyAlert(
    val packageName: String,
    val appLabel: String,
    val level: SpyRiskLevel,
    val matchedPermissions: List<String>,
    val reasons: List<String>,
)

/** Pure-JVM + Android PackageManager analyser for risky spy/stalkerware permission combinations. */
object PermissionSpyAnalyzer {
    private const val PERM_MIC = Manifest.permission.RECORD_AUDIO
    private const val PERM_CAMERA = Manifest.permission.CAMERA
    private const val PERM_BG_LOC = "android.permission.ACCESS_BACKGROUND_LOCATION"
    private const val PERM_FINE_LOC = Manifest.permission.ACCESS_FINE_LOCATION
    private const val PERM_SMS = Manifest.permission.READ_SMS
    private const val PERM_CALL_LOG = Manifest.permission.READ_CALL_LOG
    private const val PERM_CONTACTS = Manifest.permission.READ_CONTACTS
    private const val PERM_OVERLAY = Manifest.permission.SYSTEM_ALERT_WINDOW

    fun analyzeApps(apps: List<InstalledAppSnapshot>, selfPackage: String = "com.solwhalelabs.app"): List<PermissionSpyAlert> {
        val alerts = mutableListOf<PermissionSpyAlert>()
        for (app in apps) {
            if (app.isSystemApp || app.packageName == selfPackage) continue
            val p = app.grantedPermissions
            val reasons = mutableListOf<String>()
            val matched = LinkedHashSet<String>()
            var high = false

            val hasLoc = PERM_BG_LOC in p || PERM_FINE_LOC in p
            if (PERM_MIC in p && PERM_BG_LOC in p) {
                high = true
                matched.addAll(listOf("Microphone", "Background location"))
                reasons.add("Holds both Microphone and Background Location access (stalkerware combo).")
            }
            if (PERM_SMS in p && PERM_CALL_LOG in p) {
                high = true
                matched.addAll(listOf("SMS messages", "Call logs"))
                reasons.add("Can read both SMS messages and call history (can expose login codes and calls).")
            }
            if (PERM_CAMERA in p && PERM_MIC in p && hasLoc) {
                high = true
                matched.addAll(listOf("Camera", "Microphone", "Location"))
                reasons.add("Combines Camera, Microphone, and precise Location access.")
            }
            if (PERM_OVERLAY in p && (PERM_SMS in p || PERM_CONTACTS in p)) {
                high = true
                matched.add("Screen overlay")
                if (PERM_SMS in p) matched.add("SMS messages")
                if (PERM_CONTACTS in p) matched.add("Contacts")
                reasons.add("Can draw over other apps alongside SMS or Contacts access.")
            }
            if (!high && PERM_BG_LOC in p && PERM_CONTACTS in p) {
                matched.addAll(listOf("Background location", "Contacts"))
                reasons.add("Tracks location in the background and reads your Contacts.")
            }
            if (!high && PERM_SMS in p) {
                matched.add("SMS messages")
                reasons.add("Can read SMS text messages including login codes.")
            }
            if (!high && PERM_CALL_LOG in p) {
                matched.add("Call logs")
                reasons.add("Can read your full call history.")
            }
            if (reasons.isNotEmpty()) {
                alerts.add(
                    PermissionSpyAlert(
                        packageName = app.packageName,
                        appLabel = app.appLabel,
                        level = if (high) SpyRiskLevel.HIGH else SpyRiskLevel.MEDIUM,
                        matchedPermissions = matched.toList(),
                        reasons = reasons,
                    ),
                )
            }
        }
        return alerts.sortedWith(compareBy<PermissionSpyAlert> { it.level.ordinal }.thenBy { it.appLabel.lowercase() })
    }

    @Suppress("DEPRECATION")
    fun scanDevice(context: Context): List<PermissionSpyAlert> {
        val pm = context.packageManager
        val packages = runCatching {
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }.getOrDefault(emptyList())
        val snapshots = packages.mapNotNull { pkg ->
            val ai = pkg.applicationInfo ?: return@mapNotNull null
            val isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val req = pkg.requestedPermissions ?: emptyArray()
            val flags = pkg.requestedPermissionsFlags ?: IntArray(0)
            val granted = HashSet<String>()
            for (i in req.indices) {
                val grantedFlag = i < flags.size &&
                    (flags[i] and android.content.pm.PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                if (grantedFlag) granted.add(req[i])
            }
            InstalledAppSnapshot(
                packageName = pkg.packageName,
                appLabel = runCatching { pm.getApplicationLabel(ai).toString() }.getOrDefault(pkg.packageName),
                isSystemApp = isSystem,
                grantedPermissions = granted,
            )
        }
        return analyzeApps(snapshots, context.packageName)
    }

    fun openAppSettings(context: Context, packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }
}
