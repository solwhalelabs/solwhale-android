package com.solwhalelabs.app.tools.burner

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private class PrefsBurnerBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_burner_aliases"
        private const val KEY_BLOB = "enc_burner_v1"
    }
}

/** Zero-knowledge on-device AES-256-GCM encrypted burner alias tracker. */
class BurnerAliasStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsBurnerBlobStore(context), VaultCrypto)

    fun loadAll(): List<BurnerAliasEntry> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = cipher.decrypt(enc) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val mode = runCatching { AliasMode.valueOf(o.optString("mode")) }.getOrDefault(AliasMode.PLUS_TAG)
                    val status = runCatching { AliasStatus.valueOf(o.optString("status")) }.getOrDefault(AliasStatus.ACTIVE)
                    add(
                        BurnerAliasEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            serviceName = o.optString("serviceName"),
                            alias = o.optString("alias"),
                            mode = mode,
                            status = status,
                            note = o.optString("note"),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun add(entry: BurnerAliasEntry): List<BurnerAliasEntry> {
        val next = listOf(entry) + loadAll().filterNot { it.id == entry.id }
        saveAll(next)
        return next
    }

    fun updateStatus(id: String, status: AliasStatus): List<BurnerAliasEntry> {
        val next = loadAll().map { if (it.id == id) it.copy(status = status) else it }
        saveAll(next)
        return next
    }

    fun delete(id: String): List<BurnerAliasEntry> {
        val next = loadAll().filterNot { it.id == id }
        saveAll(next)
        return next
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(entries: List<BurnerAliasEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("serviceName", e.serviceName)
                    .put("alias", e.alias)
                    .put("mode", e.mode.name)
                    .put("status", e.status.name)
                    .put("note", e.note)
                    .put("createdAtMs", e.createdAtMs),
            )
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(arr.toString())) }
    }
}
