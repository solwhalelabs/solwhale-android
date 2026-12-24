package com.solwhalelabs.app.tools.totp

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

private class PrefsTotpBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_totp_vault"
        private const val KEY_BLOB = "enc_blob_v1"
    }
}

/** Zero-knowledge on-device AES-256-GCM encrypted 2FA Authenticator store. */
class TotpVaultStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsTotpBlobStore(context), VaultCrypto)

    fun loadAll(): List<TotpAccount> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = cipher.decrypt(enc) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        TotpAccount(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            issuer = o.optString("issuer"),
                            accountName = o.optString("accountName"),
                            secretBase32 = o.optString("secretBase32"),
                            algorithm = TotpAlgorithm.fromString(o.optString("algorithm")),
                            digits = o.optInt("digits", 6),
                            periodSec = o.optInt("periodSec", 30),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun add(account: TotpAccount): List<TotpAccount> {
        val next = listOf(account) + loadAll().filterNot { it.id == account.id }
        saveAll(next)
        return next
    }

    fun delete(id: String): List<TotpAccount> {
        val next = loadAll().filterNot { it.id == id }
        saveAll(next)
        return next
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(accounts: List<TotpAccount>) {
        val arr = JSONArray()
        for (a in accounts) {
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("issuer", a.issuer)
                    .put("accountName", a.accountName)
                    .put("secretBase32", a.secretBase32)
                    .put("algorithm", a.algorithm.label)
                    .put("digits", a.digits)
                    .put("periodSec", a.periodSec),
            )
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(arr.toString())) }
    }
}
