package com.solwhalelabs.app.tools.wifiradar

import android.content.Context

/** Pure helpers for the interactive router hardening checklist. */
object WifiChecklistLogic {
    const val DOT_HOSTNAME = "1dot1dot1dot1.cloudflare-dns.com"
    const val FALLBACK_GATEWAY_URL = "http://192.168.1.1"
    const val DNS_ITEM_ID = "dns_tls"

    fun gatewayUrl(gatewayIp: String?): String {
        val clean = gatewayIp?.trim().orEmpty()
        return if (LanValidator.isRfc1918LanIp(clean)) "http://$clean" else FALLBACK_GATEWAY_URL
    }

    fun isDnsItem(id: String): Boolean = id == DNS_ITEM_ID

    fun progressLabel(completedCount: Int, total: Int): String =
        "${completedCount.coerceIn(0, total)} of $total done"
}

class WifiChecklistPrefs(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun completedIds(): Set<String> =
        prefs.getStringSet(KEY_DONE, emptySet())?.toSet().orEmpty()

    fun toggle(id: String): Set<String> {
        val next = completedIds().toMutableSet()
        if (!next.add(id)) next.remove(id)
        prefs.edit().putStringSet(KEY_DONE, next).apply()
        return next
    }

    fun clear(): Set<String> {
        prefs.edit().remove(KEY_DONE).apply()
        return emptySet()
    }

    companion object {
        private const val PREFS = "wifi_hardening_checklist"
        private const val KEY_DONE = "completed_ids"
    }
}
