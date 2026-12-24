package com.solwhalelabs.app.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/** Pure-JVM AES-256-GCM codec (random 12-byte IV per entry, 128-bit auth tag). */
interface AesGcmCipher {
    fun encrypt(plaintext: String): String
    fun decrypt(encoded: String): String?
}

class AesGcmCodec(
    private val keyProvider: () -> SecretKey,
    private val rng: SecureRandom = SecureRandom(),
) : AesGcmCipher {
    override fun encrypt(plaintext: String): String {
        val iv = ByteArray(IV_BYTES)
        rng.nextBytes(iv)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val out = ByteArray(iv.size + ct.size)
        System.arraycopy(iv, 0, out, 0, iv.size)
        System.arraycopy(ct, 0, out, iv.size, ct.size)
        return Base64.getEncoder().encodeToString(out)
    }

    override fun decrypt(encoded: String): String? = runCatching {
        val raw = Base64.getDecoder().decode(encoded.trim())
        if (raw.size <= IV_BYTES + 16) return null
        val iv = raw.copyOfRange(0, IV_BYTES)
        val ct = raw.copyOfRange(IV_BYTES, raw.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, iv))
        String(cipher.doFinal(ct), Charsets.UTF_8)
    }.getOrNull()

    companion object {
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val IV_BYTES = 12
        private const val TAG_BITS = 128

        fun withRawKey(keyBytes: ByteArray): AesGcmCodec {
            require(keyBytes.size == 32) { "AES-256 key must be 32 bytes" }
            val spec = SecretKeySpec(keyBytes.copyOf(), "AES")
            return AesGcmCodec({ spec })
        }
    }
}

/** Android Keystore backed AES-256-GCM master key for zero-knowledge on-device storage. */
object VaultCrypto : AesGcmCipher {
    const val KEY_ALIAS = "solwhale_vault_master_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"

    private val codec = AesGcmCodec(::getOrCreateKey)

    override fun encrypt(plaintext: String): String = codec.encrypt(plaintext)

    override fun decrypt(encoded: String): String? = codec.decrypt(encoded)

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (ks.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        gen.init(spec)
        return gen.generateKey()
    }

    /** Destroys the Android Keystore master key during Panic Wipe so all ciphertext is unrecoverable. */
    fun destroyKey(): Boolean = runCatching {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (ks.containsAlias(KEY_ALIAS)) {
            ks.deleteEntry(KEY_ALIAS)
        }
        true
    }.getOrDefault(false)
}
