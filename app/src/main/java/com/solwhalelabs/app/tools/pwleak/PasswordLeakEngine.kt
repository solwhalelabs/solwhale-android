package com.solwhalelabs.app.tools.pwleak

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Locale

data class PasswordLeakResult(
    val leaked: Boolean,
    val count: Long,
    val headline: String,
    val advice: List<String>,
)

/**
 * k-anonymity password leak lookup. Only the first 5 hex characters of the SHA-1 hash
 * are sent; the password and the full hash never leave the device.
 */
object PasswordLeakEngine {

    const val ENDPOINT = "https://api.pwnedpasswords.com/range/"
    private const val TIMEOUT_MS = 5000
    private const val MAX_BYTES = 2_000_000

    fun sha1Hex(password: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(password.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { String.format(Locale.ROOT, "%02X", it.toInt() and 0xFF) }
    }

    fun splitHash(sha1: String): Pair<String, String> {
        val upper = sha1.uppercase(Locale.ROOT)
        return upper.substring(0, 5) to upper.substring(5)
    }

    /** Returns the leak count for [suffix] from a range response body, or 0 if absent. */
    fun parseRangeResponse(body: String, suffix: String): Long {
        val wanted = suffix.uppercase(Locale.ROOT)
        for (raw in body.lineSequence()) {
            val line = raw.trim()
            if (line.isEmpty()) continue
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val s = line.substring(0, idx).trim().uppercase(Locale.ROOT)
            if (s == wanted) {
                return line.substring(idx + 1).trim().toLongOrNull() ?: 0L
            }
        }
        return 0L
    }

    fun buildResult(count: Long): PasswordLeakResult = if (count > 0) {
        PasswordLeakResult(
            leaked = true,
            count = count,
            headline = if (count == 1L) "Seen once in known leak lists." else "Seen ${formatCount(count)} times in known leak lists.",
            advice = listOf(
                "Stop using this password anywhere.",
                "Change it on every account that uses it, starting with email and banking.",
                "Use a different strong password for each account.",
                "Turn on two-step sign-in where it is offered.",
            ),
        )
    } else {
        PasswordLeakResult(
            leaked = false,
            count = 0L,
            headline = "Not found in known leak lists.",
            advice = listOf(
                "Keep using a different password for each account.",
                "A long passphrase is harder to guess than a short password.",
                "Turn on two-step sign-in where it is offered.",
            ),
        )
    }

    fun formatCount(count: Long): String = String.format(Locale.UK, "%,d", count)

    suspend fun check(password: String): PasswordLeakResult = withContext(Dispatchers.IO) {
        val (prefix, suffix) = splitHash(sha1Hex(password))
        val conn = (URL(ENDPOINT + prefix).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            instanceFollowRedirects = false
            setRequestProperty("Add-Padding", "true")
            setRequestProperty("User-Agent", "SolWhale-PasswordLeakCheck/1.3")
        }
        try {
            val code = conn.responseCode
            if (code != 200) error("The leak list service returned HTTP $code.")
            val body = conn.inputStream.use { input ->
                val buf = ByteArray(8192)
                val out = java.io.ByteArrayOutputStream()
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_BYTES) break
                }
                out.toString("UTF-8")
            }
            buildResult(parseRangeResponse(body, suffix))
        } finally {
            conn.disconnect()
        }
    }
}
