package com.solwhalelabs.app.vault

import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Which vault was unlocked by the user's PIN or biometric check. */
enum class VaultUnlockMode {
    REAL,
    DECOY,
}

/** Minimal key-value store for JVM-testable PIN persistence. */
interface PinKvStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String) {}
    fun clear()
}

private class PrefsPinKvStore(context: Context) : PinKvStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }
    override fun clear() {
        prefs.edit().clear().apply()
    }
    companion object {
        private const val PREFS_NAME = "solwhale_vault_pin"
    }
}

/** Pure PBKDF2-HMAC-SHA256 6-digit PIN hasher & verifier (never stores plaintext PIN). */
object PinHasher {
    private const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val SALT_BYTES = 16
    private val PIN_REGEX = Regex("""^\d{6}$""")

    fun isValidPin(raw: String): Boolean = PIN_REGEX.matches(raw.trim())

    fun hashPin(pin: String, rng: SecureRandom = SecureRandom()): String {
        require(isValidPin(pin)) { "PIN must be 6 digits" }
        val salt = ByteArray(SALT_BYTES)
        rng.nextBytes(salt)
        val derived = derive(pin, salt)
        val b64 = Base64.getEncoder()
        return ITERATIONS.toString() + ":" + b64.encodeToString(salt) + ":" + b64.encodeToString(derived)
    }

    fun verifyPin(pin: String, stored: String?): Boolean {
        if (!isValidPin(pin) || stored.isNullOrBlank()) return false
        val parts = stored.split(":")
        if (parts.size != 3) return false
        val iters = parts[0].toIntOrNull() ?: return false
        val salt = runCatching { Base64.getDecoder().decode(parts[1]) }.getOrNull() ?: return false
        val expected = runCatching { Base64.getDecoder().decode(parts[2]) }.getOrNull() ?: return false
        val actual = derive(pin, salt, iters)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}

/** Shared lock manager for PassGen Vault and 2FA Authenticator (BiometricPrompt + 6-digit PIN + optional Duress PIN). */
class VaultLockManager(private val store: PinKvStore) {
    constructor(context: Context) : this(PrefsPinKvStore(context))

    fun hasPin(): Boolean = !store.getString(KEY_PIN_HASH).isNullOrBlank()

    fun setPin(pin: String): Boolean {
        if (!PinHasher.isValidPin(pin)) return false
        if (hasDuressPin() && verifyDuressPin(pin)) return false
        store.putString(KEY_PIN_HASH, PinHasher.hashPin(pin))
        return true
    }

    fun verifyPin(pin: String): Boolean = PinHasher.verifyPin(pin, store.getString(KEY_PIN_HASH))

    fun hasDuressPin(): Boolean = !store.getString(KEY_DURESS_PIN_HASH).isNullOrBlank()

    /** Sets a secondary 6-digit Duress PIN hashed separately; must differ from the primary PIN. */
    fun setDuressPin(pin: String): Boolean {
        if (!PinHasher.isValidPin(pin)) return false
        if (hasPin() && verifyPin(pin)) return false
        store.putString(KEY_DURESS_PIN_HASH, PinHasher.hashPin(pin))
        return true
    }

    fun verifyDuressPin(pin: String): Boolean = PinHasher.verifyPin(pin, store.getString(KEY_DURESS_PIN_HASH))

    fun clearDuressPin() {
        store.remove(KEY_DURESS_PIN_HASH)
    }

    /** Returns REAL for primary PIN, DECOY for Duress PIN, or null when incorrect. */
    fun unlockWithPin(pin: String): VaultUnlockMode? = when {
        verifyPin(pin) -> VaultUnlockMode.REAL
        verifyDuressPin(pin) -> VaultUnlockMode.DECOY
        else -> null
    }

    fun wipePin() {
        store.clear()
    }

    companion object {
        private const val KEY_PIN_HASH = "pin_hash_v1"
        private const val KEY_DURESS_PIN_HASH = "duress_pin_hash_v1"

        fun canUseBiometrics(context: Context): Boolean {
            val bm = BiometricManager.from(context)
            val res = bm.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
            )
            return res == BiometricManager.BIOMETRIC_SUCCESS
        }

        fun promptBiometric(
            activity: FragmentActivity,
            title: String = "Unlock SolWhale Vault",
            subtitle: String = "Use fingerprint or face to unlock on-device secrets",
            onSuccess: () -> Unit,
            onError: (String) -> Unit,
        ) {
            val executor = ContextCompat.getMainExecutor(activity)
            val prompt = BiometricPrompt(
                activity,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                        onSuccess()
                    }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                        if (errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                            errorCode != BiometricPrompt.ERROR_USER_CANCELED
                        ) {
                            onError(errString.toString())
                        }
                    }
                },
            )
            val info = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButtonText("Use PIN")
                .build()
            prompt.authenticate(info)
        }
    }
}
