package com.solwhalelabs.app.tools.deviceshield

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import java.security.KeyStore

/** Where a row sends the user to change the setting. */
enum class ShieldSettings { NONE, DEVELOPER, SECURITY, ACCESSIBILITY, VPN }

enum class ShieldTone { GOOD, ATTENTION, INFO, UNKNOWN }

/** Soft status pill text for each row. */
enum class ShieldPill(val label: String) {
    LOCKED("Locked"),
    EXPOSED("Exposed"),
    ACTIVE("Active"),
    NONE("None"),
    UNKNOWN("Unknown"),
}

enum class ShieldCheck(
    val id: String,
    val label: String,
    val settings: ShieldSettings,
) {
    USB_DEBUGGING("adb", "USB debugging", ShieldSettings.DEVELOPER),
    WIRELESS_DEBUGGING("adb_wifi", "Wireless debugging", ShieldSettings.DEVELOPER),
    DEVELOPER_OPTIONS("dev", "Developer options", ShieldSettings.DEVELOPER),
    SCREEN_LOCK("lock", "Screen lock", ShieldSettings.SECURITY),
    USER_CERTIFICATES("certs", "User certificates", ShieldSettings.SECURITY),
    DEVICE_ADMINS("admins", "Device admins", ShieldSettings.SECURITY),
    ACCESSIBILITY("a11y", "Accessibility services", ShieldSettings.ACCESSIBILITY),
    VPN("vpn", "VPN tunnel", ShieldSettings.VPN),
}

/** Raw values read from the phone. Null means the value could not be read. */
data class DeviceShieldInput(
    val adbEnabled: Int?,
    val wirelessDebugging: Int?,
    val developerOptions: Int?,
    val screenLockSet: Boolean?,
    /** Aliases from AndroidCAStore, or null if the store could not be opened. */
    val caAliases: List<String>?,
    /** Package names of active device admins, or null if unreadable. */
    val deviceAdmins: List<String>?,
    /** Labels of enabled accessibility services, or null if unreadable. */
    val accessibilityServices: List<String>?,
    val vpnActive: Boolean?,
)

data class ShieldRow(
    val check: ShieldCheck,
    val subtitle: String,
    val pill: ShieldPill,
    val tone: ShieldTone,
    /** Weight removed from the hardening level when this row needs attention. */
    val weight: Int,
    /** Names behind the row (admins, services), shown only when the row is expanded. */
    val items: List<String> = emptyList(),
) {
    val needsAttention: Boolean get() = tone == ShieldTone.ATTENTION || tone == ShieldTone.INFO
}

enum class ShieldLevel(val label: String) {
    LOCKED("Locked"),
    REVIEW("Review"),
    EXPOSED("Exposed"),
}

data class DeviceShieldReport(
    val rows: List<ShieldRow>,
    /** 0..100 hardening level, 100 = every check locked down. */
    val level: Int,
    val status: ShieldLevel,
) {
    val attentionCount: Int get() = rows.count { it.needsAttention }
    val lockedCount: Int get() = rows.count { it.tone == ShieldTone.GOOD }
}

/**
 * Pure on-device posture evaluation for Device Shield. No Android framework calls here,
 * so every rule is covered by JVM unit tests. Nothing is sent off the phone.
 */
object DeviceHardeningScanner {

    const val WIRELESS_DEBUGGING_KEY = "adb_wifi_enabled"

    fun userCertificateAliases(aliases: List<String>): List<String> =
        aliases.filter { it.trim().startsWith("user:") }

    fun statusFor(level: Int, attention: Int, unknown: Int = 0): ShieldLevel = when {
        attention == 0 && unknown == 0 && level >= 100 -> ShieldLevel.LOCKED
        level >= 70 -> ShieldLevel.REVIEW
        else -> ShieldLevel.EXPOSED
    }

    private fun plural(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"

    fun evaluate(input: DeviceShieldInput): DeviceShieldReport {
        val rows = mutableListOf<ShieldRow>()

        rows += when (input.adbEnabled) {
            null -> ShieldRow(ShieldCheck.USB_DEBUGGING, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            0 -> ShieldRow(ShieldCheck.USB_DEBUGGING, "Debugging is off", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(ShieldCheck.USB_DEBUGGING, "Computer can control phone", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 20)
        }

        rows += when (input.wirelessDebugging) {
            null -> ShieldRow(ShieldCheck.WIRELESS_DEBUGGING, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            0 -> ShieldRow(ShieldCheck.WIRELESS_DEBUGGING, "Wireless debugging off", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(ShieldCheck.WIRELESS_DEBUGGING, "Open over Wi-Fi", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 20)
        }

        rows += when (input.developerOptions) {
            null -> ShieldRow(ShieldCheck.DEVELOPER_OPTIONS, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            0 -> ShieldRow(ShieldCheck.DEVELOPER_OPTIONS, "Developer options off", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(ShieldCheck.DEVELOPER_OPTIONS, "Developer options on", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 8)
        }

        rows += when (input.screenLockSet) {
            null -> ShieldRow(ShieldCheck.SCREEN_LOCK, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            true -> ShieldRow(ShieldCheck.SCREEN_LOCK, "Screen lock is on", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            false -> ShieldRow(ShieldCheck.SCREEN_LOCK, "No screen lock", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 25)
        }

        rows += when {
            input.caAliases == null -> ShieldRow(ShieldCheck.USER_CERTIFICATES, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            else -> {
                val user = userCertificateAliases(input.caAliases)
                if (user.isEmpty()) {
                    ShieldRow(ShieldCheck.USER_CERTIFICATES, "No added certificates", ShieldPill.NONE, ShieldTone.GOOD, 0)
                } else {
                    ShieldRow(
                        ShieldCheck.USER_CERTIFICATES,
                        plural(user.size, "added certificate", "added certificates"),
                        ShieldPill.EXPOSED,
                        ShieldTone.ATTENTION,
                        if (user.size == 1) 18 else 22,
                        user.map { it.trim().removePrefix("user:") },
                    )
                }
            }
        }

        rows += when {
            input.deviceAdmins == null -> ShieldRow(ShieldCheck.DEVICE_ADMINS, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            input.deviceAdmins.isEmpty() -> ShieldRow(ShieldCheck.DEVICE_ADMINS, "No device admins", ShieldPill.NONE, ShieldTone.GOOD, 0)
            else -> ShieldRow(
                ShieldCheck.DEVICE_ADMINS,
                plural(input.deviceAdmins.size, "admin app", "admin apps"),
                ShieldPill.ACTIVE,
                ShieldTone.INFO,
                6,
                input.deviceAdmins,
            )
        }

        rows += when {
            input.accessibilityServices == null -> ShieldRow(ShieldCheck.ACCESSIBILITY, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            input.accessibilityServices.isEmpty() -> ShieldRow(ShieldCheck.ACCESSIBILITY, "No services enabled", ShieldPill.NONE, ShieldTone.GOOD, 0)
            else -> ShieldRow(
                ShieldCheck.ACCESSIBILITY,
                plural(input.accessibilityServices.size, "service enabled", "services enabled"),
                ShieldPill.ACTIVE,
                ShieldTone.INFO,
                8,
                input.accessibilityServices,
            )
        }

        rows += when (input.vpnActive) {
            null -> ShieldRow(ShieldCheck.VPN, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            false -> ShieldRow(ShieldCheck.VPN, "No VPN active", ShieldPill.NONE, ShieldTone.GOOD, 0)
            true -> ShieldRow(ShieldCheck.VPN, "Traffic goes through VPN", ShieldPill.ACTIVE, ShieldTone.INFO, 3)
        }

        val level = (100 - rows.sumOf { it.weight }).coerceIn(0, 100)
        val attention = rows.count { it.needsAttention }
        val unknown = rows.count { it.tone == ShieldTone.UNKNOWN }
        return DeviceShieldReport(rows, level, statusFor(level, attention, unknown))
    }

    /** Reads every value locally. Each system call is isolated so one OEM quirk cannot break the rest. */
    fun read(context: Context): DeviceShieldInput {
        val app = context.applicationContext ?: context
        val cr = app.contentResolver

        fun globalInt(key: String): Int? = try {
            Settings.Global.getInt(cr, key, 0)
        } catch (e: Exception) {
            null
        }

        val lock: Boolean? = try {
            (app.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure
        } catch (e: Exception) {
            null
        }

        val aliases: List<String>? = try {
            val ks = KeyStore.getInstance("AndroidCAStore")
            ks.load(null)
            ks.aliases()?.toList() ?: emptyList()
        } catch (e: Exception) {
            null
        }

        val admins: List<String>? = try {
            val dpm = app.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            if (dpm == null) null else dpm.activeAdmins.orEmpty().map { it.packageName }.distinct()
        } catch (e: Exception) {
            null
        }

        val services: List<String>? = try {
            val am = app.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)?.map { info ->
                val label = try {
                    info.resolveInfo?.loadLabel(app.packageManager)?.toString()
                } catch (e: Exception) {
                    null
                }
                label?.takeIf { it.isNotBlank() }
                    ?: try { info.resolveInfo?.serviceInfo?.packageName } catch (e: Exception) { null }
                    ?: info.id
                    ?: "Unknown service"
            }?.distinct()
        } catch (e: Exception) {
            null
        }

        val vpn: Boolean? = try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            if (cm == null) {
                null
            } else {
                val active = cm.activeNetwork
                val activeVpn = active != null &&
                    cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                activeVpn || cm.allNetworks.any { n ->
                    try {
                        cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                    } catch (e: Exception) {
                        false
                    }
                }
            }
        } catch (e: Exception) {
            null
        }

        return DeviceShieldInput(
            adbEnabled = globalInt(Settings.Global.ADB_ENABLED),
            wirelessDebugging = globalInt(WIRELESS_DEBUGGING_KEY),
            developerOptions = globalInt(Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            screenLockSet = lock,
            caAliases = aliases,
            deviceAdmins = admins,
            accessibilityServices = services,
            vpnActive = vpn,
        )
    }
}

/** Short manual steps the user ticks off. Stored only on this phone. */
data class LockdownItem(val id: String, val label: String, val settings: ShieldSettings)

object LockdownChecklist {
    val items: List<LockdownItem> = listOf(
        LockdownItem("usb_locked", "Block USB while locked", ShieldSettings.SECURITY),
        LockdownItem("revoke_debug", "Revoke USB debugging keys", ShieldSettings.DEVELOPER),
        LockdownItem("backup_encrypted", "Encrypt computer backups", ShieldSettings.NONE),
        LockdownItem("review_admins", "Remove unknown admin apps", ShieldSettings.SECURITY),
    )

    fun progressLabel(done: Set<String>): String {
        val n = items.count { it.id in done }
        return "$n of ${items.size} done"
    }
}
