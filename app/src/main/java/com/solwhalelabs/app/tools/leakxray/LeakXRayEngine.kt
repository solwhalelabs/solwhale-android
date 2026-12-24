package com.solwhalelabs.app.tools.leakxray

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

data class PasswordLeakVerdict(
    val prefix5: String,
    val breachCount: Int,
    val exposed: Boolean,
    val headline: String,
    val steps: List<String>,
)

data class EmailLeakVerdict(
    val email: String,
    val breaches: List<String>,
    val checkedOk: Boolean,
    val headline: String,
    val steps: List<String>,
)

/**
 * Pure-Kotlin k-anonymity password breach checker & keyless email breach checker.
 * Password check NEVER transmits the raw password or full SHA-1 hash — only the first 5 hex chars.
 * Zero server storage.
 */
object LeakXRayEngine {
    private const val HIBP_RANGE_URL = "https://api.pwnedpasswords.com/range/"
    private const val XPOSED_EMAIL_URL = "https://api.xposedornot.com/v1/check-email/"
    private const val TIMEOUT_MS = 8_000
    private val EMAIL_REGEX = Regex("""^[a-z0-9._%+-]+@(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$""")

    fun isValidEmail(raw: String): Boolean = EMAIL_REGEX.matches(raw.trim().lowercase(Locale.ROOT))

    fun sha1HexUpper(password: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(password.toByteArray(Charsets.UTF_8))
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            sb.append(String.format(Locale.ROOT, "%02X", b.toInt() and 0xFF))
        }
        return sb.toString()
    }

    fun splitKAnonymity(password: String): Pair<String, String> {
        val full = sha1HexUpper(password)
        return full.substring(0, 5) to full.substring(5)
    }

    fun parseHibpRange(rangeBody: String, suffix35: String): Int {
        val target = suffix35.trim().uppercase(Locale.ROOT)
        for (line in rangeBody.lineSequence()) {
            val parts = line.trim().split(":")
            if (parts.size == 2 && parts[0].trim().uppercase(Locale.ROOT) == target) {
                return parts[1].trim().toIntOrNull() ?: 0
            }
        }
        return 0
    }

    fun buildPasswordVerdict(prefix5: String, count: Int): PasswordLeakVerdict {
        val exposed = count > 0
        val headline = if (exposed) {
            "Seen $count time${if (count == 1) "" else "s"} in known data breaches."
        } else {
            "Not seen in known breach lists."
        }
        val steps = if (exposed) {
            listOf(
                "Stop using this password immediately on every account.",
                "Generate a unique random password in PassGen Vault.",
                "Turn on a passkey or 2FA Authenticator on important accounts.",
            )
        } else {
            listOf(
                "Use a unique password for every site so one breach never unlocks another.",
                "Turn on passkeys or 2FA wherever offered.",
            )
        }
        return PasswordLeakVerdict(prefix5, count, exposed, headline, steps)
    }

    fun parseXposedOrNotJson(email: String, httpCode: Int, body: String?): EmailLeakVerdict {
        val baseSteps = listOf(
            "Rotate passwords on any affected account using PassGen Vault.",
            "Enable passkeys or 2FA Authenticator on your main inbox.",
            "Use Burner Email Aliases for future sign-ups so leaks are easy to isolate.",
        )
        if (httpCode == 404) {
            return EmailLeakVerdict(
                email = email,
                breaches = emptyList(),
                checkedOk = true,
                headline = "No breach records returned for $email.",
                steps = listOf("Keep using unique passwords and passkeys on every important account."),
            )
        }
        if (httpCode !in 200..299 || body.isNullOrBlank()) {
            return EmailLeakVerdict(
                email = email,
                breaches = emptyList(),
                checkedOk = false,
                headline = "Could not confirm right now (service busy or offline). Try again shortly.",
                steps = baseSteps,
            )
        }
        val names = runCatching {
            val obj = JSONObject(body)
            val err = obj.optString("Error")
            if (err.contains("Not found", ignoreCase = true)) {
                return EmailLeakVerdict(
                    email = email,
                    breaches = emptyList(),
                    checkedOk = true,
                    headline = "No breach records returned for $email.",
                    steps = listOf("Keep using unique passwords and passkeys on every important account."),
                )
            }
            val outer = obj.optJSONArray("breaches")
            buildList {
                if (outer != null) {
                    for (i in 0 until outer.length()) {
                        val inner = outer.optJSONArray(i)
                        if (inner != null) {
                            for (j in 0 until inner.length()) {
                                val s = inner.optString(j).trim()
                                if (s.isNotEmpty()) add(s)
                            }
                        } else {
                            val s = outer.optString(i).trim()
                            if (s.isNotEmpty()) add(s)
                        }
                    }
                }
            }.distinct()
        }.getOrDefault(emptyList())

        val headline = if (names.isEmpty()) {
            "No breach records returned for $email."
        } else {
            "Found in ${names.size} known breach${if (names.size == 1) "" else "es"}."
        }
        return EmailLeakVerdict(email, names, true, headline, baseSteps)
    }

    suspend fun checkPassword(password: String): PasswordLeakVerdict? = withContext(Dispatchers.IO) {
        if (password.isEmpty()) return@withContext null
        val (prefix5, suffix35) = splitKAnonymity(password)
        runCatching {
            val conn = (URL(HIBP_RANGE_URL + prefix5).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Add-Padding", "true")
                setRequestProperty("User-Agent", "SolWhale-App/2.0")
            }
            try {
                if (conn.responseCode !in 200..299) return@withContext null
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val count = parseHibpRange(body, suffix35)
                buildPasswordVerdict(prefix5, count)
            } finally {
                conn.disconnect()
            }
        }.getOrNull()
    }

    suspend fun checkEmail(rawEmail: String): EmailLeakVerdict = withContext(Dispatchers.IO) {
        val email = rawEmail.trim().lowercase(Locale.ROOT)
        runCatching {
            val enc = URLEncoder.encode(email, "UTF-8")
            val conn = (URL(XPOSED_EMAIL_URL + enc).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("User-Agent", "SolWhale-App/2.0")
            }
            try {
                val code = conn.responseCode
                val body = runCatching {
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    stream?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
                parseXposedOrNotJson(email, code, body)
            } finally {
                conn.disconnect()
            }
        }.getOrElse {
            parseXposedOrNotJson(email, 0, null)
        }
    }
}
