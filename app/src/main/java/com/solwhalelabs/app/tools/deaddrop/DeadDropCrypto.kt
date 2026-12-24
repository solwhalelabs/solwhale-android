package com.solwhalelabs.app.tools.deaddrop

import java.nio.ByteBuffer
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Pure-Kotlin passphrase-based AES-256-GCM crypto for Secret Dead-Drop notes & PNG steganography.
 * Format: "SWDD" (4B) + salt (16B) + iv (12B) + ciphertext+16B GCM tag.
 */
object DeadDropCrypto {
    private val MAGIC = byteArrayOf('S'.code.toByte(), 'W'.code.toByte(), 'D'.code.toByte(), 'D'.code.toByte())
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val ITERATIONS = 120_000
    const val ENVELOPE_PREFIX = "SWDD1:"

    fun encryptBytes(
        plaintext: ByteArray,
        passphrase: String,
        rng: SecureRandom = SecureRandom(),
    ): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty" }
        val salt = ByteArray(SALT_LEN).also { rng.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { rng.nextBytes(it) }
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val ct = cipher.doFinal(plaintext)
        return ByteBuffer.allocate(MAGIC.size + SALT_LEN + IV_LEN + ct.size)
            .put(MAGIC)
            .put(salt)
            .put(iv)
            .put(ct)
            .array()
    }

    fun decryptBytes(blob: ByteArray, passphrase: String): ByteArray? {
        if (passphrase.isEmpty()) return null
        val minLen = MAGIC.size + SALT_LEN + IV_LEN + 16
        if (blob.size < minLen) return null
        for (i in MAGIC.indices) {
            if (blob[i] != MAGIC[i]) return null
        }
        val salt = blob.copyOfRange(MAGIC.size, MAGIC.size + SALT_LEN)
        val iv = blob.copyOfRange(MAGIC.size + SALT_LEN, MAGIC.size + SALT_LEN + IV_LEN)
        val ct = blob.copyOfRange(MAGIC.size + SALT_LEN + IV_LEN, blob.size)
        return runCatching {
            val key = deriveKey(passphrase, salt)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
            cipher.doFinal(ct)
        }.getOrNull()
    }

    fun encryptEnvelope(plaintext: String, passphrase: String): String {
        val raw = encryptBytes(plaintext.toByteArray(Charsets.UTF_8), passphrase)
        return ENVELOPE_PREFIX + Base64.getEncoder().encodeToString(raw)
    }

    fun decryptEnvelope(envelope: String, passphrase: String): String? {
        val trimmed = envelope.trim()
        if (!trimmed.startsWith(ENVELOPE_PREFIX)) return null
        val raw = runCatching { Base64.getDecoder().decode(trimmed.removePrefix(ENVELOPE_PREFIX)) }.getOrNull() ?: return null
        return decryptBytes(raw, passphrase)?.toString(Charsets.UTF_8)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
