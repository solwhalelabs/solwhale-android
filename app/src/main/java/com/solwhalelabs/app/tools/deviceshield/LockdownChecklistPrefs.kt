package com.solwhalelabs.app.tools.deviceshield

import android.content.Context

/** Local-only ticks for the Lockdown Checklist. Never synced anywhere. */
class LockdownChecklistPrefs(context: Context) {
    private val prefs = (context.applicationContext ?: context)
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun doneIds(): Set<String> = try {
        prefs.getStringSet(KEY_DONE, emptySet())?.toSet().orEmpty()
    } catch (e: Exception) {
        emptySet()
    }

    fun toggle(id: String): Set<String> {
        val next = doneIds().toMutableSet()
        if (!next.add(id)) next.remove(id)
        try {
            prefs.edit().putStringSet(KEY_DONE, next).apply()
        } catch (e: Exception) {
            // Keep the in-memory state even if the write fails.
        }
        return next
    }

    fun markDone(id: String): Set<String> = markDone(listOf(id))

    fun markDone(ids: Collection<String>): Set<String> {
        if (ids.isEmpty()) return doneIds()
        val next = doneIds().toMutableSet()
        val changed = next.addAll(ids)
        if (changed) {
            try {
                prefs.edit().putStringSet(KEY_DONE, next).apply()
            } catch (_: Exception) {
                // Keep the in-memory state even if the write fails.
            }
        }
        return next
    }

    companion object {
        private const val PREFS = "device_shield_lockdown"
        private const val KEY_DONE = "done_ids"
    }
}
