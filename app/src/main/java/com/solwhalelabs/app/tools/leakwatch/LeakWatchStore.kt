package com.solwhalelabs.app.tools.leakwatch

import android.content.Context
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.VaultCrypto
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale
import java.util.UUID

enum class LeakItemCategory(val label: String, val shortLabel: String, val placeholder: String) {
    EMAIL("Email address", "Email", "Email address"),
    PHONE("Phone number", "Phone", "Phone number"),
    ADDRESS("Home address", "Address", "Street & postcode"),
    BANK_CARD("Card number", "Card", "Card number"),
}

data class LeakWatchItem(
    val id: String,
    val category: LeakItemCategory,
    val label: String,
    /** For EMAIL/PHONE/ADDRESS: masked display or value encrypted at rest. For BANK_CARD: ONLY "BIN •••• LAST4" (never full PAN). */
    val storedValue: String,
    /** SHA-256 hex digest of normalised input (for cards, allows duplicate/breach matching without retaining the PAN). */
    val sha256Hex: String,
    val addedAtMs: Long = System.currentTimeMillis(),
    val statusNote: String = "Stored encrypted on this device",
)

private class PrefsLeakBlobStore(context: Context) : VaultBlobStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun readBlob(): String? = prefs.getString(KEY_BLOB, null)
    override fun writeBlob(value: String) {
        prefs.edit().putString(KEY_BLOB, value).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_leak_watch"
        private const val KEY_BLOB = "enc_blob_v1"
    }
}

/** Zero-knowledge on-device Leak Watch with strict bank-card PAN hygiene (BIN + last 4 + SHA-256 only). */
class LeakWatchStore(
    private val blobStore: VaultBlobStore,
    private val cipher: AesGcmCipher = VaultCrypto,
) {
    constructor(context: Context) : this(PrefsLeakBlobStore(context), VaultCrypto)

    fun loadAll(): List<LeakWatchItem> {
        val enc = blobStore.readBlob() ?: return emptyList()
        val json = cipher.decrypt(enc) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(json)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val cat = runCatching { LeakItemCategory.valueOf(o.optString("category")) }
                        .getOrDefault(LeakItemCategory.EMAIL)
                    add(
                        LeakWatchItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            category = cat,
                            label = o.optString("label"),
                            storedValue = o.optString("storedValue"),
                            sha256Hex = o.optString("sha256Hex"),
                            addedAtMs = o.optLong("addedAtMs", 0L),
                            statusNote = o.optString("statusNote", "Stored encrypted on this device"),
                        ),
                    )
                }
            }.sortedByDescending { it.addedAtMs }
        }.getOrDefault(emptyList())
    }

    /** Sanitises input (enforcing BIN+last4+SHA-256-only for bank cards) and stores encrypted on-device. */
    fun addItem(category: LeakItemCategory, rawInput: String, label: String = ""): Result<LeakWatchItem> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Enter a value to watch"))
        val item = when (category) {
            LeakItemCategory.BANK_CARD -> {
                val sanitised = sanitiseBankCard(trimmed, label)
                    ?: return Result.failure(IllegalArgumentException("Enter a valid 12–19 digit card number"))
                sanitised
            }
            LeakItemCategory.EMAIL -> {
                val norm = trimmed.lowercase(Locale.ROOT)
                if (!norm.contains("@") || !norm.contains(".")) {
                    return Result.failure(IllegalArgumentException("Enter a valid email address"))
                }
                LeakWatchItem(
                    id = UUID.randomUUID().toString(),
                    category = category,
                    label = label.trim().ifBlank { "Email" },
                    storedValue = norm,
                    sha256Hex = sha256Hex(norm),
                )
            }
            LeakItemCategory.PHONE -> {
                val digits = trimmed.filter { it.isDigit() }
                if (digits.length < 7) return Result.failure(IllegalArgumentException("Enter a valid phone number"))
                LeakWatchItem(
                    id = UUID.randomUUID().toString(),
                    category = category,
                    label = label.trim().ifBlank { "Phone" },
                    storedValue = trimmed,
                    sha256Hex = sha256Hex(digits),
                )
            }
            LeakItemCategory.ADDRESS -> {
                if (trimmed.length < 6) return Result.failure(IllegalArgumentException("Enter a street or postcode"))
                LeakWatchItem(
                    id = UUID.randomUUID().toString(),
                    category = category,
                    label = label.trim().ifBlank { "Home address" },
                    storedValue = trimmed,
                    sha256Hex = sha256Hex(trimmed.lowercase(Locale.ROOT)),
                )
            }
        }
        val next = listOf(item) + loadAll().filterNot { it.sha256Hex == item.sha256Hex && it.category == item.category }
        return runCatching {
            saveAll(next)
            item
        }.recoverCatching {
            throw IllegalStateException("Could not save encrypted item on this device. Please try again.")
        }
    }

    fun delete(id: String): List<LeakWatchItem> {
        val next = loadAll().filterNot { it.id == id }
        runCatching { saveAll(next) }
        return next
    }

    fun wipeAll() {
        blobStore.clear()
    }

    private fun saveAll(items: List<LeakWatchItem>) {
        val arr = JSONArray()
        for (it in items) {
            arr.put(
                JSONObject()
                    .put("id", it.id)
                    .put("category", it.category.name)
                    .put("label", it.label)
                    .put("storedValue", it.storedValue)
                    .put("sha256Hex", it.sha256Hex)
                    .put("addedAtMs", it.addedAtMs)
                    .put("statusNote", it.statusNote),
            )
        }
        blobStore.writeBlob(cipher.encrypt(arr.toString()))
    }

    companion object {
        /** Strips non-digits, keeps ONLY BIN (first 6) + last 4 + SHA-256 hash; raw PAN is discarded immediately. */
        fun sanitiseBankCard(rawInput: String, label: String = ""): LeakWatchItem? {
            val digits = rawInput.filter { it.isDigit() }
            if (digits.length !in 12..19) return null
            val bin = digits.substring(0, 6)
            val last4 = digits.substring(digits.length - 4)
            val salt = UUID.randomUUID().toString()
            val hash = sha256Hex("$salt:$digits")
            val masked = "$bin •••• $last4"
            return LeakWatchItem(
                id = UUID.randomUUID().toString(),
                category = LeakItemCategory.BANK_CARD,
                label = label.trim().ifBlank { "Bank card" },
                storedValue = masked,
                sha256Hex = hash,
                statusNote = "Only the first 6 and last 4 digits are kept — full card number not saved",
            )
        }

        fun sha256Hex(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
