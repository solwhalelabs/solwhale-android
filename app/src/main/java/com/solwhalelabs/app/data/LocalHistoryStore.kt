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

    fun clearRecent() {
        prefs.edit().remove(KEY_RECENT).apply()
    }

    companion object {
        private const val PREFS = "solwhale_local_history"
        private const val KEY_RECENT = "recent_checks"
        private const val KEY_COUNT = "checks_run"
    }
}
