package com.solwhalelabs.app.tools.totp

import java.net.URLDecoder
import java.nio.ByteBuffer
import java.util.Locale
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.pow

enum class TotpAlgorithm(val hmacName: String, val label: String) {
    SHA1("HmacSHA1", "SHA1"),
    SHA256("HmacSHA256", "SHA256"),
    SHA512("HmacSHA512", "SHA512"),
    ;
    companion object {
        fun fromString(raw: String?): TotpAlgorithm = when (raw?.trim()?.uppercase(Locale.ROOT)) {
            "SHA256", "HMACSHA256" -> SHA256
            "SHA512", "HMACSHA512" -> SHA512
            else -> SHA1
        }
    }
}

data class TotpAccount(
    val id: String,
    val issuer: String,
    val accountName: String,
    val secretBase32: String,
    val algorithm: TotpAlgorithm = TotpAlgorithm.SHA1,
    val digits: Int = 6,
    val periodSec: Int = 30,
)

/** Offline RFC 6238 TOTP generator and otpauth:// URI parser. */
object TotpEngine {
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun decodeBase32(input: String): ByteArray? {
        val clean = input.uppercase(Locale.ROOT).replace(" ", "").replace("-", "").trimEnd('=')
        if (clean.isEmpty()) return null
        val out = ByteArray((clean.length * 5) / 8)
        var buffer = 0
        var bitsLeft = 0
        var outIdx = 0
        for (ch in clean) {
            val v = BASE32_ALPHABET.indexOf(ch)
            if (v < 0) return null
            buffer = (buffer shl 5) or v
            bitsLeft += 5
            if (bitsLeft >= 8) {
                bitsLeft -= 8
                if (outIdx < out.size) {
                    out[outIdx++] = ((buffer ushr bitsLeft) and 0xFF).toByte()
                }
            }
        }
        return if (outIdx == 0) null else out.copyOf(outIdx)
    }

    fun generateCode(
        secretBase32: String,
        epochSeconds: Long = System.currentTimeMillis() / 1000L,
        periodSec: Int = 30,
        digits: Int = 6,
        algorithm: TotpAlgorithm = TotpAlgorithm.SHA1,
    ): String? {
        val key = decodeBase32(secretBase32) ?: return null
        val safePeriod = if (periodSec > 0) periodSec else 30
        val safeDigits = digits.coerceIn(6, 8)
        val counter = epochSeconds / safePeriod
        val msg = ByteBuffer.allocate(8).putLong(counter).array()
        val mac = Mac.getInstance(algorithm.hmacName)
        mac.init(SecretKeySpec(key, algorithm.hmacName))
        val hash = mac.doFinal(msg)
        val offset = hash[hash.size - 1].toInt() and 0x0F
        val binary = ((hash[offset].toInt() and 0x7F) shl 24) or
            ((hash[offset + 1].toInt() and 0xFF) shl 16) or
            ((hash[offset + 2].toInt() and 0xFF) shl 8) or
            (hash[offset + 3].toInt() and 0xFF)
        val mod = 10.0.pow(safeDigits).toInt()
        val otp = binary % mod
        return otp.toString().padStart(safeDigits, '0')
    }

    fun remainingSeconds(epochSeconds: Long = System.currentTimeMillis() / 1000L, periodSec: Int = 30): Int {
        val p = if (periodSec > 0) periodSec else 30
        return p - (epochSeconds % p).toInt()
    }

    /** Parses otpauth://totp/Issuer:account?secret=BASE32&issuer=Issuer&algorithm=SHA1&digits=6&period=30 */
    fun parseOtpAuthUri(rawUri: String, id: String = java.util.UUID.randomUUID().toString()): TotpAccount? {
        val trimmed = rawUri.trim()
        if (!trimmed.startsWith("otpauth://totp/", ignoreCase = true)) return null
        val afterScheme = trimmed.substring("otpauth://totp/".length)
        val labelPart = afterScheme.substringBefore("?")
        val queryPart = afterScheme.substringAfter("?", "")
        val params = LinkedHashMap<String, String>()
        for (pair in queryPart.split("&")) {
            if (pair.isBlank()) continue
            val k = pair.substringBefore("=").lowercase(Locale.ROOT)
            val v = runCatching { URLDecoder.decode(pair.substringAfter("=", ""), "UTF-8") }.getOrDefault("")
            params[k] = v
        }
        val secret = params["secret"]?.trim()?.uppercase(Locale.ROOT)?.replace(" ", "").orEmpty()
        if (decodeBase32(secret) == null) return null
        val decodedLabel = runCatching { URLDecoder.decode(labelPart, "UTF-8") }.getOrDefault(labelPart)
        val labelIssuer = if (decodedLabel.contains(":")) decodedLabel.substringBefore(":").trim() else ""
        val accountName = if (decodedLabel.contains(":")) decodedLabel.substringAfter(":").trim() else decodedLabel.trim()
        val issuer = params["issuer"]?.trim().orEmpty().ifBlank { labelIssuer.ifBlank { "Account" } }
        val algo = TotpAlgorithm.fromString(params["algorithm"])
        val digits = params["digits"]?.toIntOrNull()?.coerceIn(6, 8) ?: 6
        val period = params["period"]?.toIntOrNull()?.coerceIn(10, 120) ?: 30
        return TotpAccount(
            id = id,
            issuer = issuer,
            accountName = accountName.ifBlank { issuer },
            secretBase32 = secret,
            algorithm = algo,
            digits = digits,
            periodSec = period,
        )
    }
}
