package com.solwhalelabs.app.data

import android.content.Context
import com.solwhalelabs.app.data.RecentChecks.RecentCheck

/** On-device only storage for recent checks and the checks-run counter. */
class LocalHistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun recent(): List<RecentCheck> =
        RecentChecks.decodeAll(prefs.getString(KEY_RECENT, "").orEmpty().split("\n").filter { it.isNotBlank() })

    fun checksRun(): Int = prefs.getInt(KEY_COUNT, 0)

    /** Records a completed check: bumps the counter and moves the target to the top of recent checks. */
    fun record(checkId: String, target: String): Pair<List<RecentCheck>, Int> {
        val updated = RecentChecks.add(recent(), RecentCheck(checkId, target))
        val count = RecentChecks.incrementCounter(checksRun())
        prefs.edit()
            .putString(KEY_RECENT, updated.joinToString("\n") { it.encode() })
            .putInt(KEY_COUNT, count)
            .apply()
        return updated to count
    }

    /** Removes one saved recent check and returns the updated list. */
    fun removeRecent(entry: RecentCheck): List<RecentCheck> {
        val updated = RecentChecks.remove(recent(), entry)
        prefs.edit().putString(KEY_RECENT, updated.joinToString("\n") { it.encode() }).apply()
        return updated
    }

    /** Per-recent-check risk flags ("checkId|target" -> true when the result flagged risk). */
    fun recentRisks(): Map<String, Boolean> =
        prefs.getString(KEY_RISKS, "").orEmpty().split("\n").filter { it.isNotBlank() }.mapNotNull { line ->
            val i = line.lastIndexOf(RISK_SEP)
            if (i <= 0) null else line.substring(0, i) to (line.substring(i + 1) == "1")
        }.toMap()

    fun recordRisk(checkId: String, target: String, risk: Boolean) {
        val key = checkId + "|" + target.trim().lowercase()
        val updated = recentRisks().toMutableMap()
        updated[key] = risk
        val live = recent().map { it.checkId + "|" + it.target.trim().lowercase() }.toSet()
        val kept = updated.filterKeys { it in live || it == key }
        prefs.edit().putString(KEY_RISKS, kept.entries.joinToString("\n") { it.key + RISK_SEP + (if (it.value) "1" else "0") }).apply()
    }

    /** True when the most recent completed scan flagged risk. */
    fun lastScanFlaggedRisk(): Boolean = prefs.getBoolean(KEY_LAST_RISK, false)

    fun setLastScanFlaggedRisk(risk: Boolean) {
        prefs.edit().putBoolean(KEY_LAST_RISK, risk).apply()
    }

    /** Latest Phone Wiretap Check exposure index (0..100), or null if never run. */
    fun lastDeviceExposure(): Int? {
        val raw = prefs.getInt(KEY_DEVICE_EXPOSURE, -1)
        return if (raw >= 0) raw else null
    }

    fun setLastDeviceExposure(exposure: Int) {
        prefs.edit().putInt(KEY_DEVICE_EXPOSURE, exposure.coerceAtLeast(0)).apply()
    }

    fun wipeAll() {
        prefs.edit().clear().apply()
    }

    fun clearRecent() {
        prefs.edit().remove(KEY_RECENT).remove(KEY_RISKS).putBoolean(KEY_LAST_RISK, false).apply()
    }

    companion object {
        private const val PREFS = "solwhale_local_history"
        private const val KEY_RECENT = "recent_checks"
        private const val KEY_COUNT = "checks_run"
        private const val KEY_RISKS = "recent_risks"
        private const val KEY_LAST_RISK = "last_scan_risk"
        private const val KEY_DEVICE_EXPOSURE = "last_device_exposure"
        private const val RISK_SEP = "\u001E"
    }
}
