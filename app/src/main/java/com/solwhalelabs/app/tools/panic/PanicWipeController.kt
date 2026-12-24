package com.solwhalelabs.app.tools.panic

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.solwhalelabs.app.auth.AuthSessionStore
import com.solwhalelabs.app.data.LocalHistoryStore
import com.solwhalelabs.app.tools.brokers.DataBrokerChecklistStore
import com.solwhalelabs.app.tools.burner.BurnerAliasStore
import com.solwhalelabs.app.tools.canary.CanaryTrapStore
import com.solwhalelabs.app.tools.brokers.DataBrokerProfileStore
import com.solwhalelabs.app.tools.deaddrop.DeadDropStore
import com.solwhalelabs.app.tools.disguise.DisguiseModeManager
import com.solwhalelabs.app.tools.intruder.IntruderLogStore
import com.solwhalelabs.app.tools.eviltwin.EvilTwinBaselineStore
import com.solwhalelabs.app.tools.leakwatch.LeakWatchStore
import com.solwhalelabs.app.tools.passgen.PasswordVaultStore
import com.solwhalelabs.app.tools.scam.ScamShieldPrefs
import com.solwhalelabs.app.tools.totp.TotpVaultStore
import com.solwhalelabs.app.tools.wifiradar.WifiChecklistPrefs
import com.solwhalelabs.app.vault.VaultCrypto
import com.solwhalelabs.app.vault.VaultLockManager

data class PanicWipeReport(
    val keystoreDestroyed: Boolean,
    val cachesCleared: Boolean,
    val clipboardCleared: Boolean,
    val wipedStores: List<String>,
)

/** Zero-knowledge on-device Panic Wipe (ZERO BIND_DEVICE_ADMIN). */
object PanicWipeController {
    const val FIND_MY_DEVICE_URL = "https://www.google.com/android/find/"

    fun shredAllLocalData(context: Context): PanicWipeReport {
        val appCtx = context.applicationContext
        val wiped = mutableListOf<String>()
        runCatching { PasswordVaultStore(appCtx).wipeAll(); wiped.add("PassGen Vault") }
        runCatching { PasswordVaultStore.decoy(appCtx).wipeAll(); wiped.add("Decoy Vault") }
        runCatching { TotpVaultStore(appCtx).wipeAll(); wiped.add("2FA Authenticator") }
        runCatching { LeakWatchStore(appCtx).wipeAll(); wiped.add("Leak Watch") }
        runCatching { CanaryTrapStore(appCtx).wipeAll(); wiped.add("Canary Traps") }
        runCatching { BurnerAliasStore(appCtx).wipeAll(); wiped.add("Burner Email Aliases") }
        runCatching { IntruderLogStore(appCtx).wipeAll(); wiped.add("Intruder Log") }
        runCatching { DeadDropStore(appCtx).wipeAll(); wiped.add("Secret Dead-Drop") }
        runCatching { DisguiseModeManager.restoreDefault(appCtx); wiped.add("Disguise Mode") }
        runCatching { EvilTwinBaselineStore(appCtx).clear(); wiped.add("Wi-Fi Baselines") }
        runCatching { VaultLockManager(appCtx).wipePin(); wiped.add("Vault & Duress PINs") }
        runCatching { DataBrokerProfileStore(appCtx).wipeAll(); wiped.add("Data-Broker Profile") }
        runCatching { ScamShieldPrefs(appCtx).clearAlerts(); wiped.add("Scam Shield History") }
        runCatching { WifiChecklistPrefs(appCtx).clear(); wiped.add("Wi-Fi Checklist") }
        runCatching { LocalHistoryStore(appCtx).wipeAll(); wiped.add("Recent Scans & Counters") }
        runCatching { AuthSessionStore(appCtx).clear(); wiped.add("Signed-in Session") }
        runCatching { DataBrokerChecklistStore(appCtx).clear(); wiped.add("Broker Checklist") }
        val keyDestroyed = VaultCrypto.destroyKey()
        val cachesCleared = runCatching {
            appCtx.cacheDir?.listFiles()?.forEach { it.deleteRecursively() }
            true
        }.getOrDefault(false)
        val clipboardCleared = clearClipboard(appCtx)
        return PanicWipeReport(
            keystoreDestroyed = keyDestroyed,
            cachesCleared = cachesCleared,
            clipboardCleared = clipboardCleared,
            wipedStores = wiped,
        )
    }

    private fun clearClipboard(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cm.clearPrimaryClip()
        } else {
            cm.setPrimaryClip(ClipData.newPlainText("", ""))
        }
        true
    }.getOrDefault(false)

    /** Opens Android Reset / Privacy settings without BIND_DEVICE_ADMIN. */
    fun openResetSettings(context: Context) {
        val primary = Intent(Settings.ACTION_PRIVACY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(primary) }.onFailure {
            runCatching { context.startActivity(fallback) }
        }
    }

    fun openFindMyDevice(context: Context) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(FIND_MY_DEVICE_URL))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun openAirplaneSettings(context: Context) {
        val intent = Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    fun openLocationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}
