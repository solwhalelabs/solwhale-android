package com.solwhalelabs.app.tools.scam

import android.content.Context
import com.solwhalelabs.app.vault.VaultCrypto
import androidx.core.app.NotificationManagerCompat
import org.json.JSONArray
import org.json.JSONObject

data class ScamAlert(
    val id: String,
    val timestampMs: Long,
    val appName: String,
    val packageName: String,
    val snippet: String,
    val verdict: ScamVerdict,
    val headline: String,
)

/** Pure, unit-testable notification filtering, deduplication, masking and serialization. */
object ScamShieldFilter {
    const val MAX_ALERTS = 25
    const val DEDUPE_WINDOW_MS = 10_000L

    private val IGNORED_PACKAGES = setOf(
        "android",
        "com.android.systemui",
        "com.android.vending",
    )

    fun shouldInspect(packageName: String, ownPackage: String, text: String): Boolean {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || pkg == ownPackage || pkg in IGNORED_PACKAGES) return false
        return text.trim().length >= 8
    }

    fun dedupeKey(packageName: String, text: String): String =
        packageName.lowercase() + "|" + text.trim().lowercase().take(160)

    fun isDuplicate(key: String, lastKey: String?, lastTsMs: Long, nowMs: Long): Boolean =
        lastKey != null && key == lastKey && (nowMs - lastTsMs) in 0L..DEDUPE_WINDOW_MS

    fun maskSnippet(raw: String, maxLen: Int = 120): String {
        val clean = raw.replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= maxLen) clean else clean.take(maxLen - 1) + "…"
    }

    fun addAlert(existing: List<ScamAlert>, alert: ScamAlert, limit: Int = MAX_ALERTS): List<ScamAlert> {
        val filtered = existing.filterNot { it.id == alert.id }
        return (listOf(alert) + filtered).take(limit.coerceAtLeast(1))
    }

    fun encodeAlerts(alerts: List<ScamAlert>): String {
        val arr = JSONArray()
        alerts.forEach { a ->
            arr.put(
                JSONObject().apply {
                    put("id", a.id)
                    put("ts", a.timestampMs)
                    put("app", a.appName)
                    put("pkg", a.packageName)
                    put("snip", a.snippet)
                    put("v", a.verdict.name)
                    put("head", a.headline)
                },
            )
        }
        return arr.toString()
    }

    fun decodeAlerts(raw: String?): List<ScamAlert> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val verdict = runCatching { ScamVerdict.valueOf(o.optString("v")) }.getOrNull() ?: return@mapNotNull null
                ScamAlert(
                    id = o.optString("id"),
                    timestampMs = o.optLong("ts"),
                    appName = o.optString("app"),
                    packageName = o.optString("pkg"),
                    snippet = o.optString("snip"),
                    verdict = verdict,
                    headline = o.optString("head"),
                )
            }
        }.getOrDefault(emptyList())
    }
}

class ScamShieldPrefs(private val context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)

    fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun isListenerGranted(): Boolean = runCatching {
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }.getOrDefault(false)

    fun isActive(): Boolean = isEnabled() && isListenerGranted()

    fun alerts(): List<ScamAlert> = ScamShieldFilter.decodeAlerts(prefs.getString(KEY_ALERTS, null))

    fun recordAlert(alert: ScamAlert): List<ScamAlert> {
        val updated = ScamShieldFilter.addAlert(alerts(), alert)
        val encoded = ScamShieldFilter.encodeAlerts(updated)
        val stored = runCatching { "enc:" + VaultCrypto.encrypt(encoded) }.getOrDefault(encoded)
        prefs.edit().putString(KEY_ALERTS, stored).apply()
        return updated
    }

    fun clearAlerts() {
        prefs.edit().remove(KEY_ALERTS).apply()
    }

    companion object {
        private const val PREFS = "solwhale_scam_shield"
        private const val KEY_ENABLED = "live_shield_enabled"
        private const val KEY_ALERTS = "flagged_alerts_json"
    }
}
