package com.solwhalelabs.app.tools.passgen

import java.security.SecureRandom
import kotlin.math.log2

enum class TokenKind(val label: String, val entropyBits: Double) {
    HEX_256("256-bit Hex Key", 256.0),
    HEX_512("512-bit Hex Key", 512.0),
    BASE64URL("Base64URL Token", 256.0),
    UUID_V4("UUID v4", 122.0),
    PIN("Numeric PIN", 0.0),
}

/** API key, hex, Base64URL, UUID v4 and PIN generators backed by [SecureRandom]. */
class TokenGenerator(val random: SecureRandom = SecureRandom()) {

    companion object {
        const val BASE64URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        const val HEX = "0123456789abcdef"
        val PIN_LENGTHS = listOf(4, 6, 8)

        fun pinEntropyBits(digits: Int): Double = digits * log2(10.0)

        fun clampPinLength(digits: Int): Int = if (digits in PIN_LENGTHS) digits else 6
    }

    fun hexKey(bits: Int): String {
        require(bits > 0 && bits % 8 == 0) { "bits must be a positive multiple of 8" }
        val bytes = ByteArray(bits / 8)
        random.nextBytes(bytes)
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(HEX[v ushr 4])
            sb.append(HEX[v and 0x0F])
        }
        return sb.toString()
    }

    /** 256-bit token encoded as 43 Base64URL characters without padding. */
    fun base64UrlToken(bytes: Int = 32): String {
        val data = ByteArray(bytes)
        random.nextBytes(data)
        val sb = StringBuilder()
        var buffer = 0
        var bitsInBuffer = 0
        for (b in data) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF)
            bitsInBuffer += 8
            while (bitsInBuffer >= 6) {
                bitsInBuffer -= 6
                sb.append(BASE64URL_ALPHABET[(buffer shr bitsInBuffer) and 0x3F])
            }
        }
        if (bitsInBuffer > 0) {
            sb.append(BASE64URL_ALPHABET[(buffer shl (6 - bitsInBuffer)) and 0x3F])
        }
        return sb.toString()
    }

    fun uuidV4(): String {
        val b = ByteArray(16)
        random.nextBytes(b)
        b[6] = ((b[6].toInt() and 0x0F) or 0x40).toByte()
        b[8] = ((b[8].toInt() and 0x3F) or 0x80).toByte()
        val hex = b.joinToString("") { String.format("%02x", it.toInt() and 0xFF) }
        return hex.substring(0, 8) + "-" + hex.substring(8, 12) + "-" + hex.substring(12, 16) + "-" +
            hex.substring(16, 20) + "-" + hex.substring(20)
    }

    fun pin(digits: Int): String {
        val n = clampPinLength(digits)
        return (0 until n).map { random.nextInt(10).toString() }.joinToString("")
    }

    fun generate(kind: TokenKind, pinDigits: Int = 6): String = when (kind) {
        TokenKind.HEX_256 -> hexKey(256)
        TokenKind.HEX_512 -> hexKey(512)
        TokenKind.BASE64URL -> base64UrlToken()
        TokenKind.UUID_V4 -> uuidV4()
        TokenKind.PIN -> pin(pinDigits)
    }

    fun entropyOf(kind: TokenKind, pinDigits: Int = 6): Double =
        if (kind == TokenKind.PIN) pinEntropyBits(clampPinLength(pinDigits)) else kind.entropyBits
}
