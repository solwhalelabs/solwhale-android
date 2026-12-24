package com.solwhalelabs.app.tools.brokers

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONObject

data class BrokerProfileState(
    val fullName: String = "",
    val email: String = "",
    val requestedDates: Map<String, String> = emptyMap(),
)

private class PrefsBrokerBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_data_broker_profile"
        private const val KEY_BLOB = "enc_blob_v1"
    }
}

/** Zero-knowledge on-device encrypted store for Data-Broker Takedown profile & request timestamps. */
class DataBrokerProfileStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsBrokerBlobStore(context), VaultCrypto)

    fun load(): BrokerProfileState {
        val enc = blobStore.readBlob() ?: return BrokerProfileState()
        val json = cipher.decrypt(enc) ?: return BrokerProfileState()
        return runCatching {
            val root = JSONObject(json)
            val reqObj = root.optJSONObject("requested")
            val map = buildMap {
                if (reqObj != null) {
                    val keys = reqObj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        val v = reqObj.optString(k)
                        if (v.isNotBlank()) put(k, v)
                    }
                }
            }
            BrokerProfileState(
                fullName = root.optString("fullName"),
                email = root.optString("email"),
                requestedDates = map,
            )
        }.getOrDefault(BrokerProfileState())
    }

    fun save(state: BrokerProfileState) {
        val root = JSONObject().apply {
            put("fullName", state.fullName)
            put("email", state.email)
            val reqObj = JSONObject()
            state.requestedDates.forEach { (k, v) -> reqObj.put(k, v) }
            put("requested", reqObj)
        }
        runCatching { blobStore.writeBlob(cipher.encrypt(root.toString())) }
    }

    fun wipeAll() {
        blobStore.clear()
    }
}
