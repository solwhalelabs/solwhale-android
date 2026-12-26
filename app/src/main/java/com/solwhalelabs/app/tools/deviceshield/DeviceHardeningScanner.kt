package com.solwhalelabs.app.tools.deviceshield

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    val scanLabel: String,
) {
    USB_DEBUGGING("adb", "USB debugging", ShieldSettings.DEVELOPER, "Checking USB debugging"),
    WIRELESS_DEBUGGING("adb_wifi", "Wireless debugging", ShieldSettings.DEVELOPER, "Checking wireless debugging"),
    DEVELOPER_OPTIONS("dev", "Developer options", ShieldSettings.DEVELOPER, "Checking developer options"),
    SCREEN_LOCK("lock", "Screen lock", ShieldSettings.SECURITY, "Checking screen lock"),
    USER_CERTIFICATES("certs", "User certificates", ShieldSettings.SECURITY, "Inspecting CA certificate store"),
    DEVICE_ADMINS("admins", "Device admins", ShieldSettings.SECURITY, "Checking active device admins"),
    ACCESSIBILITY("a11y", "Accessibility services", ShieldSettings.ACCESSIBILITY, "Checking accessibility services"),
    VPN("vpn", "VPN tunnel", ShieldSettings.VPN, "Checking active VPN tunnel"),
    ENCRYPTED_DNS("dns", "Encrypted DNS", ShieldSettings.SECURITY, "Checking DNS over TLS"),
    RISKY_APPS("apps", "App overlay & install", ShieldSettings.SECURITY, "Inspecting installed apps"),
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
    /** Encrypted DNS mode string ("off", "opportunistic", "hostname"), or null if unreadable. */
    val encryptedDnsMode: String? = "opportunistic",
    /** Non-system apps declaring overlay or unknown-source install permissions. */
    val riskyCapabilityApps: List<String>? = emptyList(),
)

data class ShieldRow(
    val check: ShieldCheck,
    val subtitle: String,
    val pill: ShieldPill,
    val tone: ShieldTone,
    /** Weight removed from the hardening level when this row needs attention. */
    val weight: Int,
    /** Names behind the row (admins, services, apps), shown only when the row is expanded. */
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

/** Real per-step telemetry emitted as Device Shield runs each on-device check. */
data class ShieldStepResult(
    val check: ShieldCheck,
    val label: String,
    val tone: ShieldTone,
    val pill: ShieldPill,
    val durationMs: Long,
)

data class DeviceShieldStepProgress(
    val stepIndex: Int,
    val totalSteps: Int,
    val currentLabel: String,
    val completed: List<ShieldStepResult>,
)

/**
 * Pure on-device posture evaluation for Device Shield. No Android framework calls in [evaluate],
 * so every rule is covered by JVM unit tests. Nothing is sent off the phone.
 */
object DeviceHardeningScanner {

    const val WIRELESS_DEBUGGING_KEY = "adb_wifi_enabled"
    private const val DNS_MODE_SETTING_KEY = "private_dns_mode"

    fun userCertificateAliases(aliases: List<String>): List<String> =
        aliases.filter { it.trim().startsWith("user:") }

    fun statusFor(level: Int, attention: Int, unknown: Int = 0): ShieldLevel = when {
        attention == 0 && unknown == 0 && level >= 100 -> ShieldLevel.LOCKED
        level >= 70 -> ShieldLevel.REVIEW
        else -> ShieldLevel.EXPOSED
    }

    private fun plural(n: Int, one: String, many: String) = if (n == 1) "1 $one" else "$n $many"

    fun evaluateRow(check: ShieldCheck, input: DeviceShieldInput): ShieldRow = when (check) {
        ShieldCheck.USB_DEBUGGING -> when (input.adbEnabled) {
            null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            0 -> ShieldRow(check, "Debugging is off", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(check, "Computer can control phone", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 20)
        }
        ShieldCheck.WIRELESS_DEBUGGING -> when (input.wirelessDebugging) {
            null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            0 -> ShieldRow(check, "Wireless debugging off", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(check, "Open over Wi-Fi", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 20)
        }
        ShieldCheck.DEVELOPER_OPTIONS -> when (input.developerOptions) {
            null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            0 -> ShieldRow(check, "Developer options off", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(check, "Developer options on", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 8)
        }
        ShieldCheck.SCREEN_LOCK -> when (input.screenLockSet) {
            null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            true -> ShieldRow(check, "Screen lock is on", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            false -> ShieldRow(check, "No screen lock", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 25)
        }
        ShieldCheck.USER_CERTIFICATES -> when {
            input.caAliases == null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            else -> {
                val user = userCertificateAliases(input.caAliases)
                if (user.isEmpty()) {
                    ShieldRow(check, "No added certificates", ShieldPill.NONE, ShieldTone.GOOD, 0)
                } else {
                    ShieldRow(
                        check,
                        plural(user.size, "added certificate", "added certificates"),
                        ShieldPill.EXPOSED,
                        ShieldTone.ATTENTION,
                        if (user.size == 1) 18 else 22,
                        user.map { it.trim().removePrefix("user:") },
                    )
                }
            }
        }
        ShieldCheck.DEVICE_ADMINS -> when {
            input.deviceAdmins == null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            input.deviceAdmins.isEmpty() -> ShieldRow(check, "No device admins", ShieldPill.NONE, ShieldTone.GOOD, 0)
            else -> ShieldRow(
                check,
                plural(input.deviceAdmins.size, "admin app", "admin apps"),
                ShieldPill.ACTIVE,
                ShieldTone.INFO,
                6,
                input.deviceAdmins,
            )
        }
        ShieldCheck.ACCESSIBILITY -> when {
            input.accessibilityServices == null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            input.accessibilityServices.isEmpty() -> ShieldRow(check, "No services enabled", ShieldPill.NONE, ShieldTone.GOOD, 0)
            else -> ShieldRow(
                check,
                plural(input.accessibilityServices.size, "service enabled", "services enabled"),
                ShieldPill.ACTIVE,
                ShieldTone.INFO,
                8,
                input.accessibilityServices,
            )
        }
        ShieldCheck.VPN -> when (input.vpnActive) {
            null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            false -> ShieldRow(check, "No VPN active", ShieldPill.NONE, ShieldTone.GOOD, 0)
            true -> ShieldRow(check, "Traffic goes through VPN", ShieldPill.ACTIVE, ShieldTone.INFO, 3)
        }
        ShieldCheck.ENCRYPTED_DNS -> when (input.encryptedDnsMode?.lowercase()?.trim()) {
            null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            "off" -> ShieldRow(check, "Encrypted DNS is off", ShieldPill.EXPOSED, ShieldTone.ATTENTION, 6)
            "hostname" -> ShieldRow(check, "Custom DNS over TLS", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
            else -> ShieldRow(check, "Automatic DNS encryption", ShieldPill.LOCKED, ShieldTone.GOOD, 0)
        }
        ShieldCheck.RISKY_APPS -> when {
            input.riskyCapabilityApps == null -> ShieldRow(check, "Could not read", ShieldPill.UNKNOWN, ShieldTone.UNKNOWN, 0)
            input.riskyCapabilityApps.isEmpty() -> ShieldRow(check, "No risky overlay apps", ShieldPill.NONE, ShieldTone.GOOD, 0)
            else -> ShieldRow(
                check,
                plural(input.riskyCapabilityApps.size, "app with overlay/install", "apps with overlay/install"),
                ShieldPill.ACTIVE,
                ShieldTone.INFO,
                5,
                input.riskyCapabilityApps,
            )
        }
    }

    fun evaluate(input: DeviceShieldInput): DeviceShieldReport {
        val rows = ShieldCheck.entries.map { evaluateRow(it, input) }
        val level = (100 - rows.sumOf { it.weight }).coerceIn(0, 100)
        val attention = rows.count { it.needsAttention }
        val unknown = rows.count { it.tone == ShieldTone.UNKNOWN }
        return DeviceShieldReport(rows, level, statusFor(level, attention, unknown))
    }

    private fun readGlobalInt(context: Context, key: String): Int? = try {
        Settings.Global.getInt(context.contentResolver, key, 0)
    } catch (_: Exception) {
        null
    }

    private fun readScreenLock(context: Context): Boolean? = try {
        (context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager)?.isDeviceSecure
    } catch (_: Exception) {
        null
    }

    private fun readCaAliases(): List<String>? = try {
        val ks = KeyStore.getInstance("AndroidCAStore")
        ks.load(null)
        ks.aliases()?.toList() ?: emptyList()
    } catch (_: Exception) {
        null
    }

    private fun readDeviceAdmins(context: Context): List<String>? = try {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        if (dpm == null) null else dpm.activeAdmins.orEmpty().map { it.packageName }.distinct()
    } catch (_: Exception) {
        null
    }

    private fun readAccessibilityServices(context: Context): List<String>? = try {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)?.map { info ->
            val label = try {
                info.resolveInfo?.loadLabel(context.packageManager)?.toString()
            } catch (_: Exception) {
                null
            }
            label?.takeIf { it.isNotBlank() }
                ?: try { info.resolveInfo?.serviceInfo?.packageName } catch (_: Exception) { null }
                ?: info.id
                ?: "Unknown service"
        }?.distinct()
    } catch (_: Exception) {
        null
    }

    private fun readVpnActive(context: Context): Boolean? = try {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            null
        } else {
            val active = cm.activeNetwork
            val activeVpn = active != null &&
                cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
            activeVpn || cm.allNetworks.any { n ->
                try {
                    cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
                } catch (_: Exception) {
                    false
                }
            }
        }
    } catch (_: Exception) {
        null
    }

    private fun readEncryptedDnsMode(context: Context): String? = try {
        Settings.Global.getString(context.contentResolver, DNS_MODE_SETTING_KEY) ?: "opportunistic"
    } catch (_: Exception) {
        null
    }

    /**
     * Inspects installed non-system packages visible to PackageManager on Android 14-16
     * without extra dangerous permissions, flagging apps that request overlay or APK-install permissions.
     */
    private fun readRiskyCapabilityApps(context: Context): List<String>? = try {
        val pm = context.packageManager
        val selfPkg = context.packageName
        val pkgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
        }
        val flagged = mutableListOf<String>()
        for (pkg in pkgs) {
            if (pkg.packageName == selfPkg) continue
            val appInfo = pkg.applicationInfo ?: continue
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (isSystem) continue
            val perms = pkg.requestedPermissions ?: continue
            val hasRisky = perms.any {
                it == Manifest.permission.SYSTEM_ALERT_WINDOW ||
                    it == Manifest.permission.REQUEST_INSTALL_PACKAGES
            }
            if (hasRisky) {
                val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrNull()
                    ?.takeIf { it.isNotBlank() } ?: pkg.packageName
                flagged += label
            }
        }
        flagged.distinct().sorted()
    } catch (_: Exception) {
        null
    }

    /** Reads every value locally. Each system call is isolated so one OEM quirk cannot break the rest. */
    fun read(context: Context): DeviceShieldInput {
        val app = context.applicationContext ?: context
        return DeviceShieldInput(
            adbEnabled = readGlobalInt(app, Settings.Global.ADB_ENABLED),
            wirelessDebugging = readGlobalInt(app, WIRELESS_DEBUGGING_KEY),
            developerOptions = readGlobalInt(app, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
            screenLockSet = readScreenLock(app),
            caAliases = readCaAliases(),
            deviceAdmins = readDeviceAdmins(app),
            accessibilityServices = readAccessibilityServices(app),
            vpnActive = readVpnActive(app),
            encryptedDnsMode = readEncryptedDnsMode(app),
            riskyCapabilityApps = readRiskyCapabilityApps(app),
        )
    }

    /**
     * Runs each of the 10 real on-device checks sequentially on Dispatchers.IO,
     * measuring real execution time and streaming per-step progress to [onStep].
     */
    suspend fun scanStepByStep(
        context: Context,
        onStep: (DeviceShieldStepProgress) -> Unit,
    ): DeviceShieldReport = withContext(Dispatchers.IO) {
        val app = context.applicationContext ?: context
        val checks = ShieldCheck.entries
        val total = checks.size
        val completed = mutableListOf<ShieldStepResult>()

        var adbEnabled: Int? = null
        var wirelessDebugging: Int? = null
        var developerOptions: Int? = null
        var screenLockSet: Boolean? = null
        var caAliases: List<String>? = null
        var deviceAdmins: List<String>? = null
        var accessibilityServices: List<String>? = null
        var vpnActive: Boolean? = null
        var encryptedDnsMode: String? = null
        var riskyCapabilityApps: List<String>? = null

        checks.forEachIndexed { idx, check ->
            onStep(
                DeviceShieldStepProgress(
                    stepIndex = idx + 1,
                    totalSteps = total,
                    currentLabel = check.scanLabel,
                    completed = completed.toList(),
                ),
            )
            val t0 = System.nanoTime()
            when (check) {
                ShieldCheck.USB_DEBUGGING -> adbEnabled = readGlobalInt(app, Settings.Global.ADB_ENABLED)
                ShieldCheck.WIRELESS_DEBUGGING -> wirelessDebugging = readGlobalInt(app, WIRELESS_DEBUGGING_KEY)
                ShieldCheck.DEVELOPER_OPTIONS -> developerOptions = readGlobalInt(app, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED)
                ShieldCheck.SCREEN_LOCK -> screenLockSet = readScreenLock(app)
                ShieldCheck.USER_CERTIFICATES -> caAliases = readCaAliases()
                ShieldCheck.DEVICE_ADMINS -> deviceAdmins = readDeviceAdmins(app)
                ShieldCheck.ACCESSIBILITY -> accessibilityServices = readAccessibilityServices(app)
                ShieldCheck.VPN -> vpnActive = readVpnActive(app)
                ShieldCheck.ENCRYPTED_DNS -> encryptedDnsMode = readEncryptedDnsMode(app)
                ShieldCheck.RISKY_APPS -> riskyCapabilityApps = readRiskyCapabilityApps(app)
            }
            val elapsedMs = ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
            val partialInput = DeviceShieldInput(
                adbEnabled = adbEnabled,
                wirelessDebugging = wirelessDebugging,
                developerOptions = developerOptions,
                screenLockSet = screenLockSet,
                caAliases = caAliases,
                deviceAdmins = deviceAdmins,
                accessibilityServices = accessibilityServices,
                vpnActive = vpnActive,
                encryptedDnsMode = encryptedDnsMode,
                riskyCapabilityApps = riskyCapabilityApps,
            )
            val row = evaluateRow(check, partialInput)
            completed += ShieldStepResult(
                check = check,
                label = check.label,
                tone = row.tone,
                pill = row.pill,
                durationMs = elapsedMs,
            )
            onStep(
                DeviceShieldStepProgress(
                    stepIndex = idx + 1,
                    totalSteps = total,
                    currentLabel = check.scanLabel,
                    completed = completed.toList(),
                ),
            )
        }

        val finalInput = DeviceShieldInput(
            adbEnabled = adbEnabled,
            wirelessDebugging = wirelessDebugging,
            developerOptions = developerOptions,
            screenLockSet = screenLockSet,
            caAliases = caAliases,
            deviceAdmins = deviceAdmins,
            accessibilityServices = accessibilityServices,
            vpnActive = vpnActive,
            encryptedDnsMode = encryptedDnsMode,
            riskyCapabilityApps = riskyCapabilityApps,
        )
        evaluate(finalInput)
    }
}

/** Short manual steps the user ticks off. Stored only on this phone. */
data class LockdownItem(
    val id: String,
    val label: String,
    val settings: ShieldSettings,
    val toggleGuide: String = "",
)

object LockdownChecklist {
    val items: List<LockdownItem> = listOf(
        LockdownItem(
            id = "usb_locked",
            label = "Block USB while locked",
            settings = ShieldSettings.SECURITY,
            toggleGuide = "USB preferences → Charging only",
        ),
        LockdownItem(
            id = "revoke_debug",
            label = "Revoke USB debugging keys",
            settings = ShieldSettings.DEVELOPER,
            toggleGuide = "Developer options → Revoke USB debugging",
        ),
        LockdownItem(
            id = "backup_encrypted",
            label = "Encrypt computer backups",
            settings = ShieldSettings.NONE,
            toggleGuide = "Finder/iTunes → Encrypt local backup",
        ),
        LockdownItem(
            id = "review_admins",
            label = "Remove unknown admin apps",
            settings = ShieldSettings.SECURITY,
            toggleGuide = "Device admin apps → Disable unknown",
        ),
    )

    fun progressLabel(done: Set<String>): String {
        val n = items.count { it.id in done }
        return "$n of ${items.size} done"
    }

    /** Returns checklist IDs whose real on-device state is now locked/resolved. */
    fun autoResolvedIds(report: DeviceShieldReport): Set<String> {
        val byCheck = report.rows.associateBy { it.check }
        val resolved = linkedSetOf<String>()
        val usbOk = byCheck[ShieldCheck.USB_DEBUGGING]?.tone == ShieldTone.GOOD
        val wifiDebugOk = byCheck[ShieldCheck.WIRELESS_DEBUGGING]?.tone == ShieldTone.GOOD
        if (usbOk && wifiDebugOk) {
            resolved += "revoke_debug"
        }
        if (byCheck[ShieldCheck.DEVICE_ADMINS]?.tone == ShieldTone.GOOD) {
            resolved += "review_admins"
        }
        return resolved
    }
}
