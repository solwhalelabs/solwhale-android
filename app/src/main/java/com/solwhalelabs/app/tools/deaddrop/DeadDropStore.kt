package com.solwhalelabs.app.tools.deaddrop

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class DeadDropNote(
    val id: String,
    val title: String,
    val envelope: String,
    val createdAtMs: Long = System.currentTimeMillis(),
)

private class PrefsDeadDropBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_dead_drop"
        private const val KEY_BLOB = "enc_deaddrop_v1"
    }
}

/** Zero-knowledge on-device AES-256-GCM store for locked Dead-Drop note envelopes. */
class DeadDropStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsDeadDropBlobStore(context), VaultCrypto)

    fun loadAll(): List<DeadDropNote> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = cipher.decrypt(enc) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        DeadDropNote(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title"),
                            envelope = o.optString("envelope"),
                            createdAtMs = o.optLong("createdAtMs", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun add(note: DeadDropNote): List<DeadDropNote> {
        val next = listOf(note) + loadAll().filterNot { it.id == note.id }
        saveAll(next)
        return next
    }

    fun delete(id: String): List<DeadDropNote> {
        val next = loadAll().filterNot { it.id == id }
        saveAll(next)
        return next
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(entries: List<DeadDropNote>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("title", e.title)
                    .put("envelope", e.envelope)
                    .put("createdAtMs", e.createdAtMs),
            )
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(arr.toString())) }
    }
}
