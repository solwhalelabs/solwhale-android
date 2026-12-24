package com.solwhalelabs.app.tools.health

import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class HealthStatus(val label: String) {
    GOOD("Good"),
    ACTION("Action"),
    UNKNOWN("Unknown"),
}

enum class SettingsTarget { NONE, SECURITY, DEVELOPER, SYSTEM_UPDATE }

data class HealthRow(
    val id: String,
    val title: String,
    val detail: String,
    val status: HealthStatus,
    val settings: SettingsTarget = SettingsTarget.NONE,
)

data class DeviceHealthInput(
    val securityPatch: String?,
    val screenLockSet: Boolean?,
    val developerOptions: Int?,
    val adbEnabled: Int?,
    val osRelease: String?,
    val sdkInt: Int,
    val today: LocalDate,
)

/** Pure on-device posture evaluation; no permissions and no network. */
object DeviceHealthEngine {

    fun patchAgeDays(patch: String?, today: LocalDate): Long? {
        if (patch.isNullOrBlank()) return null
        val date = runCatching { LocalDate.parse(patch.trim()) }.getOrNull() ?: return null
        return ChronoUnit.DAYS.between(date, today)
    }

    fun evaluate(input: DeviceHealthInput): List<HealthRow> {
        val rows = mutableListOf<HealthRow>()

        val age = patchAgeDays(input.securityPatch, input.today)
        rows += when {
            age == null -> HealthRow("patch", "Security patch", "Android did not report a security patch date.", HealthStatus.UNKNOWN, SettingsTarget.SYSTEM_UPDATE)
            age <= 90 -> HealthRow("patch", "Security patch", "Installed patch ${input.securityPatch} ($age days old).", HealthStatus.GOOD)
            age <= 365 -> HealthRow("patch", "Security patch", "Patch ${input.securityPatch} is $age days old. Check for a system update.", HealthStatus.ACTION, SettingsTarget.SYSTEM_UPDATE)
            else -> HealthRow("patch", "Security patch", "Patch ${input.securityPatch} is over a year old. Install updates or plan a device upgrade.", HealthStatus.ACTION, SettingsTarget.SYSTEM_UPDATE)
        }

        rows += when (input.screenLockSet) {
            true -> HealthRow("lock", "Screen lock", "A PIN, pattern, password or biometric lock protects this phone.", HealthStatus.GOOD)
            false -> HealthRow("lock", "Screen lock", "No screen lock is set. Anyone holding the phone can open it.", HealthStatus.ACTION, SettingsTarget.SECURITY)
            null -> HealthRow("lock", "Screen lock", "Could not read the screen lock state.", HealthStatus.UNKNOWN, SettingsTarget.SECURITY)
        }

        rows += when (input.developerOptions) {
            null -> HealthRow("dev", "Developer Options", "Could not read Developer Options state.", HealthStatus.UNKNOWN)
            0 -> HealthRow("dev", "Developer Options", "Developer Options are turned off.", HealthStatus.GOOD)
            else -> HealthRow("dev", "Developer Options", "Developer Options are turned on. Turn them off if you do not use them.", HealthStatus.ACTION, SettingsTarget.DEVELOPER)
        }

        rows += when (input.adbEnabled) {
            null -> HealthRow("adb", "USB debugging", "Could not read USB debugging state.", HealthStatus.UNKNOWN)
            0 -> HealthRow("adb", "USB debugging", "USB debugging is turned off.", HealthStatus.GOOD)
            else -> HealthRow("adb", "USB debugging", "USB debugging is on, so a connected computer can control the phone. Turn it off when not needed.", HealthStatus.ACTION, SettingsTarget.DEVELOPER)
        }

        val release = input.osRelease?.takeIf { it.isNotBlank() } ?: "unknown"
        rows += if (input.sdkInt >= 33) {
            HealthRow("os", "Android version", "Android $release (API ${input.sdkInt}).", HealthStatus.GOOD)
        } else {
            HealthRow("os", "Android version", "Android $release (API ${input.sdkInt}) is an older release. Check for a system update.", HealthStatus.ACTION, SettingsTarget.SYSTEM_UPDATE)
        }
        return rows
    }

    fun actionCount(rows: List<HealthRow>): Int = rows.count { it.status == HealthStatus.ACTION }
}
