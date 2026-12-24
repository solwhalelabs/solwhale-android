package com.solwhalelabs.app.tools.intruder

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class IntruderAttemptType(val label: String) {
    WRONG_PIN("Wrong Vault PIN"),
    DECOY_OPEN("Decoy Vault opened"),
}

data class IntruderLogEntry(
    val id: String,
    val timestampMs: Long,
    val attemptType: IntruderAttemptType,
    val decoyTriggered: Boolean,
    val note: String = "",
)

private class PrefsIntruderBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_intruder_log"
        private const val KEY_BLOB = "enc_intruder_v1"
    }
}

/**
 * Zero-knowledge on-device AES-256-GCM encrypted Fake-Vault Intruder Log.
 * Records wrong Vault PIN attempts and Duress/Decoy opens locally — ZERO camera capture.
 */
class IntruderLogStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsIntruderBlobStore(context), VaultCrypto)

    fun loadAll(): List<IntruderLogEntry> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = cipher.decrypt(enc) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val type = runCatching { IntruderAttemptType.valueOf(o.optString("attemptType")) }
                        .getOrDefault(IntruderAttemptType.WRONG_PIN)
                    add(
                        IntruderLogEntry(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            timestampMs = o.optLong("timestampMs", 0L),
                            attemptType = type,
                            decoyTriggered = o.optBoolean("decoyTriggered", type == IntruderAttemptType.DECOY_OPEN),
                            note = o.optString("note"),
                        ),
                    )
                }
            }.sortedByDescending { it.timestampMs }
        }.getOrDefault(emptyList())
    }

    fun record(
        attemptType: IntruderAttemptType,
        note: String = "",
        nowMs: Long = System.currentTimeMillis(),
    ): List<IntruderLogEntry> {
        val entry = IntruderLogEntry(
            id = UUID.randomUUID().toString(),
            timestampMs = nowMs,
            attemptType = attemptType,
            decoyTriggered = attemptType == IntruderAttemptType.DECOY_OPEN,
            note = note,
        )
        val next = (listOf(entry) + loadAll()).take(MAX_ENTRIES)
        saveAll(next)
        return next
    }

    fun clear() {
        blobStore.clear()
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(entries: List<IntruderLogEntry>) {
        val arr = JSONArray()
        for (e in entries) {
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("timestampMs", e.timestampMs)
                    .put("attemptType", e.attemptType.name)
                    .put("decoyTriggered", e.decoyTriggered)
                    .put("note", e.note),
            )
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(arr.toString())) }
    }

    companion object {
        private const val MAX_ENTRIES = 100
    }
}
