package com.solwhalelabs.app.settings

import android.content.Context

enum class AutoLockTimeout(
    val id: String,
    val label: String,
    val delayMs: Long,
) {
    IMMEDIATE("immediate", "Immediate", 0L),
    ONE_MIN("1m", "1 min", 60_000L),
    FIVE_MIN("5m", "5 min", 300_000L);

    companion object {
        fun fromId(raw: String?): AutoLockTimeout =
            entries.firstOrNull { it.id == raw } ?: IMMEDIATE
    }
}

data class AppSettings(
    val biometricLockEnabled: Boolean = false,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.IMMEDIATE,
    val hideInRecents: Boolean = false,
)

/** Pure policy helper for deciding whether the App Lock overlay should engage. */
object AppLockPolicy {
    fun shouldLock(
        lockEnabled: Boolean,
        timeout: AutoLockTimeout,
        backgroundedAtMs: Long,
        nowMs: Long,
        isColdStart: Boolean,
    ): Boolean {
        if (!lockEnabled) return false
        if (isColdStart) return true
        if (backgroundedAtMs <= 0L) return false
        if (timeout == AutoLockTimeout.IMMEDIATE) return true
        val elapsed = (nowMs - backgroundedAtMs).coerceAtLeast(0L)
        return elapsed >= timeout.delayMs
    }
}

/** Zero-knowledge on-device settings store. Never synced to servers. */
class AppSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): AppSettings = AppSettings(
        biometricLockEnabled = prefs.getBoolean(KEY_BIOMETRIC_LOCK, false),
        autoLockTimeout = AutoLockTimeout.fromId(prefs.getString(KEY_AUTO_LOCK_TIMEOUT, null)),
        hideInRecents = prefs.getBoolean(KEY_HIDE_IN_RECENTS, false),
    )

    fun setBiometricLockEnabled(enabled: Boolean): AppSettings {
        prefs.edit().putBoolean(KEY_BIOMETRIC_LOCK, enabled).apply()
        return load()
    }

    fun setAutoLockTimeout(timeout: AutoLockTimeout): AppSettings {
        prefs.edit().putString(KEY_AUTO_LOCK_TIMEOUT, timeout.id).apply()
        return load()
    }

    fun setHideInRecents(enabled: Boolean): AppSettings {
        prefs.edit().putBoolean(KEY_HIDE_IN_RECENTS, enabled).apply()
        return load()
    }

    fun recordBackgroundedAt(nowMs: Long) {
        prefs.edit().putLong(KEY_BACKGROUNDED_AT, nowMs).apply()
    }

    fun lastBackgroundedAt(): Long = prefs.getLong(KEY_BACKGROUNDED_AT, 0L)

    fun clearBackgroundedAt() {
        prefs.edit().remove(KEY_BACKGROUNDED_AT).apply()
    }

    companion object {
        private const val PREFS_NAME = "solwhale_app_settings"
        private const val KEY_BIOMETRIC_LOCK = "biometric_lock_enabled"
        private const val KEY_AUTO_LOCK_TIMEOUT = "auto_lock_timeout"
        private const val KEY_HIDE_IN_RECENTS = "hide_in_recents"
        private const val KEY_BACKGROUNDED_AT = "last_backgrounded_at_ms"
    }
}
