package com.solwhalelabs.app.tools.passgen

import android.content.Context
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class VaultPasswordEntry(
    val id: String,
    val label: String,
    val username: String,
    val password: String,
    val notes: String = "",
    val updatedAtMs: Long = System.currentTimeMillis(),
)

interface VaultBlobStore {
    fun readBlob(): String?
    fun writeBlob(value: String)
    fun clear()
}

private class PrefsVaultBlobStore(context: Context, prefsName: String) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val KEY_BLOB = "enc_blob_v1"
    }
}

/** Zero-knowledge on-device AES-256-GCM encrypted password vault (supports separate decoy store). */
class PasswordVaultStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsVaultBlobStore(context, PREFS_NAME), VaultCrypto)

    fun loadAll(): List<VaultPasswordEntry> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = runCatching { cipher.decrypt(enc) }.getOrNull() ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VaultPasswordEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            label = o.optString("label"),
                            username = o.optString("username"),
                            password = o.optString("password"),
                            notes = o.optString("notes"),
                            updatedAtMs = o.optLong("updatedAtMs", 0L),
                        ),
                    )
                }
            }.sortedByDescending { it.updatedAtMs }
        }.getOrDefault(emptyList())
    }

    fun upsert(entry: VaultPasswordEntry): List<VaultPasswordEntry> {
        val current = loadAll().toMutableList()
        val idx = current.indexOfFirst { it.id == entry.id }
        val stamped = entry.copy(updatedAtMs = System.currentTimeMillis())
        if (idx >= 0) current[idx] = stamped else current.add(0, stamped)
        saveAll(current)
        return current.sortedByDescending { it.updatedAtMs }
    }

    fun seedIfEmpty(defaults: List<VaultPasswordEntry>): List<VaultPasswordEntry> {
        val existing = loadAll()
        if (existing.isNotEmpty()) return existing
        saveAll(defaults)
        return defaults.sortedByDescending { it.updatedAtMs }
    }

    fun delete(id: String): List<VaultPasswordEntry> {
        val next = loadAll().filterNot { it.id == id }
        saveAll(next)
        return next
    }

    fun search(query: String): List<VaultPasswordEntry> {
        val q = query.trim().lowercase()
        val all = loadAll()
        if (q.isEmpty()) return all
        return all.filter {
            it.label.lowercase().contains(q) ||
                it.username.lowercase().contains(q) ||
                it.notes.lowercase().contains(q)
        }
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(entries: List<VaultPasswordEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("label", e.label)
                    .put("username", e.username)
                    .put("password", e.password)
                    .put("notes", e.notes)
                    .put("updatedAtMs", e.updatedAtMs),
            )
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(arr.toString())) }
    }

    companion object {
        private const val PREFS_NAME = "solwhale_passgen_vault"
        private const val DECOY_PREFS_NAME = "solwhale_passgen_decoy_vault"

        fun decoy(context: Context): PasswordVaultStore =
            PasswordVaultStore(PrefsVaultBlobStore(context, DECOY_PREFS_NAME), VaultCrypto)

        fun defaultDecoyEntries(nowMs: Long = System.currentTimeMillis()): List<VaultPasswordEntry> = listOf(
            VaultPasswordEntry(
                id = "decoy-wifi",
                label = "Home Wi-Fi",
                username = "HomeNet-5G",
                password = "Maple-Kettle-4829",
                notes = "Router upstairs",
                updatedAtMs = nowMs - 1_000L,
            ),
            VaultPasswordEntry(
                id = "decoy-grocery",
                label = "Supermarket Delivery",
                username = "orders@example.com",
                password = "FreshBasket!74",
                notes = "Weekly shop",
                updatedAtMs = nowMs - 2_000L,
            ),
            VaultPasswordEntry(
                id = "decoy-stream",
                label = "Living Room Streaming",
                username = "family.tv@example.com",
                password = "CinemaNight#29",
                notes = "TV profile",
                updatedAtMs = nowMs - 3_000L,
            ),
        )
    }
}
