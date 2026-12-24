package com.solwhalelabs.app.tools.canary

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private class PrefsCanaryBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_canary_traps"
        private const val KEY_BLOB = "enc_canary_v1"
    }
}

/** Zero-knowledge on-device AES-256-GCM encrypted canary registry. */
class CanaryTrapStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsCanaryBlobStore(context), VaultCrypto)

    fun loadAll(): List<CanaryTrapEntry> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = cipher.decrypt(enc) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val tpl = runCatching { CanaryTemplate.valueOf(o.optString("template")) }
                        .getOrDefault(CanaryTemplate.CUSTOM)
                    add(
                        CanaryTrapEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            label = o.optString("label"),
                            template = tpl,
                            tokenId = o.optString("tokenId"),
                            alertUrl = o.optString("alertUrl"),
                            decoyBody = o.optString("decoyBody"),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun add(entry: CanaryTrapEntry): List<CanaryTrapEntry> {
        val next = listOf(entry) + loadAll().filterNot { it.id == entry.id }
        saveAll(next)
        return next
    }

    fun delete(id: String): List<CanaryTrapEntry> {
        val next = loadAll().filterNot { it.id == id }
        saveAll(next)
        return next
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(entries: List<CanaryTrapEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("label", e.label)
                    .put("template", e.template.name)
                    .put("tokenId", e.tokenId)
                    .put("alertUrl", e.alertUrl)
                    .put("decoyBody", e.decoyBody)
                    .put("createdAtMs", e.createdAtMs),
            )
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(arr.toString())) }
    }
}
