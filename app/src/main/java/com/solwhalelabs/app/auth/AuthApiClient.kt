package com.solwhalelabs.app.auth

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

data class AuthUser(
    val email: String,
    val marketingOptIn: Boolean,
    val xUsername: String? = null,
    val authProvider: String = "email",
    val needsEmail: Boolean = false,
    val entitlementTier: String = EntitlementTier.CORE,
)

sealed class AuthResult<out T> {
    data class Ok<T>(val data: T) : AuthResult<T>()
    data class Err(
        val message: String,
        val statusCode: Int = -1,
        val isUnauthorized: Boolean = false,
    ) : AuthResult<Nothing>()
}

sealed class AuthCallbackResult {
    data class Code(
        val code: String,
        val state: String,
    ) : AuthCallbackResult()

    data class Error(val message: String) : AuthCallbackResult()
    data object Ignored : AuthCallbackResult()
}

/**
 * PKCE + state store for OAuth sign-in flows.
 *
 * Kept in memory and mirrored to app-private storage so the Google/GitHub callback still
 * matches after Android recreates the Activity or kills the process while the browser
 * Custom Tab is in front. The pending pair expires after [MAX_AGE_MS] and is consumed once.
 */
object OAuthPkceStore {
    private val rng = SecureRandom()
    @Volatile private var pendingState: String? = null
    @Volatile private var pendingVerifier: String? = null
    @Volatile private var pendingCreatedAt: Long = 0L
    @Volatile private var prefs: android.content.SharedPreferences? = null

    private const val PREFS = "solwhale_oauth_pkce"
    private const val KEY_STATE = "pending_state"
    private const val KEY_VERIFIER = "pending_verifier"
    private const val KEY_CREATED = "pending_created_at"
    const val MAX_AGE_MS: Long = 15 * 60 * 1000L

    data class PkceParams(val state: String, val codeVerifier: String, val codeChallenge: String)

    /** Binds app-private storage. Call once from Activity.onCreate before handling any callback. */
    fun attach(context: android.content.Context) {
        try {
            val app = context.applicationContext ?: context
            prefs = app.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
        } catch (e: Exception) {
            prefs = null
        }
        restore()
    }

    private fun restore() {
        if (pendingState != null && pendingVerifier != null) return
        val p = prefs ?: return
        try {
            val st = p.getString(KEY_STATE, null)
            val vf = p.getString(KEY_VERIFIER, null)
            val at = p.getLong(KEY_CREATED, 0L)
            if (!st.isNullOrEmpty() && !vf.isNullOrEmpty()) {
                pendingState = st
                pendingVerifier = vf
                pendingCreatedAt = at
            }
        } catch (e: Exception) {
            // Ignore unreadable storage; the in-memory values still apply.
        }
    }

    private fun persist() {
        val p = prefs ?: return
        try {
            val e = p.edit()
            val st = pendingState
            val vf = pendingVerifier
            if (st == null || vf == null) {
                e.remove(KEY_STATE).remove(KEY_VERIFIER).remove(KEY_CREATED)
            } else {
                e.putString(KEY_STATE, st).putString(KEY_VERIFIER, vf).putLong(KEY_CREATED, pendingCreatedAt)
            }
            // commit() so the values are on disk before the browser takes over the screen.
            e.commit()
        } catch (ex: Exception) {
            // Storage failure must never break sign-in.
        }
    }

    private fun expired(now: Long): Boolean =
        pendingCreatedAt > 0L && (now - pendingCreatedAt > MAX_AGE_MS || now < pendingCreatedAt - MAX_AGE_MS)

    fun createChallenge(): PkceParams {
        val stateBytes = ByteArray(32).also { rng.nextBytes(it) }
        val verifierBytes = ByteArray(48).also { rng.nextBytes(it) }
        val enc = Base64.getUrlEncoder().withoutPadding()
        val state = enc.encodeToString(stateBytes)
        val verifier = enc.encodeToString(verifierBytes)
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = enc.encodeToString(digest)
        pendingState = state
        pendingVerifier = verifier
        pendingCreatedAt = System.currentTimeMillis()
        persist()
        return PkceParams(state, verifier, challenge)
    }

    /** Validates callback state in constant time and consumes the stored PKCE verifier once. */
    fun consumeVerifier(returnedState: String): String? = consumeVerifier(returnedState, System.currentTimeMillis())

    internal fun consumeVerifier(returnedState: String, now: Long): String? {
        restore()
        val expected = pendingState ?: return null
        val verifier = pendingVerifier ?: return null
        if (expired(now)) {
            clear()
            return null
        }
        if (!MessageDigest.isEqual(expected.toByteArray(Charsets.UTF_8), returnedState.toByteArray(Charsets.UTF_8))) {
            return null
        }
        clear()
        return verifier
    }

    fun clear() {
        pendingState = null
        pendingVerifier = null
        pendingCreatedAt = 0L
        persist()
    }

    /** Test hook: drops the in-memory copy only, simulating Activity/process recreation. */
    internal fun dropMemoryForTest() {
        pendingState = null
        pendingVerifier = null
        pendingCreatedAt = 0L
    }
}

/** Pure JVM parser for solwhale://auth/callback deep links returned by Google or GitHub sign-in. */
object AuthCallbackParser {
    const val SCHEME = "solwhale"
    const val HOST = "auth"
    const val PATH = "/callback"

    fun parse(rawUri: String?): AuthCallbackResult {
        if (rawUri.isNullOrBlank()) return AuthCallbackResult.Ignored
        val uri = runCatching { URI(rawUri.trim()) }.getOrNull() ?: return AuthCallbackResult.Ignored
        if (!uri.scheme.equals(SCHEME, ignoreCase = true)) return AuthCallbackResult.Ignored
        if (!uri.host.equals(HOST, ignoreCase = true)) return AuthCallbackResult.Ignored
        val path = uri.path.orEmpty().trimEnd('/')
        if (path != PATH) return AuthCallbackResult.Ignored

        val params = parseQuery(uri.rawQuery.orEmpty())
        val error = params["error"]?.trim().orEmpty()
        if (error.isNotEmpty()) {
            val friendly = when (error.lowercase()) {
                "access_denied", "cancelled", "canceled", "user_cancelled" ->
                    "Sign-in was cancelled. Try again or continue with email."
                "not_configured", "unavailable" ->
                    "This sign-in option is temporarily unavailable. Continue with email instead."
                else ->
                    "Could not complete sign-in. Try again or continue with email."
            }
            return AuthCallbackResult.Error(friendly)
        }
        // F-01: Accept ONLY one-time OAuth code + state; never trust raw token or entitlement_tier from deep-link URLs
        val code = params["code"]?.trim().orEmpty()
        val state = params["state"]?.trim().orEmpty()
        if (code.isEmpty() || state.isEmpty()) {
            return AuthCallbackResult.Error("Could not complete sign-in. Try again or continue with email.")
        }
        return AuthCallbackResult.Code(code = code, state = state)
    }

    private fun parseQuery(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (part in rawQuery.split('&')) {
            if (part.isEmpty()) continue
            val idx = part.indexOf('=')
            val key = decode(if (idx >= 0) part.substring(0, idx) else part)
            val value = if (idx >= 0) decode(part.substring(idx + 1)) else ""
            if (key.isNotEmpty()) out[key] = value
        }
        return out
    }

    private fun decode(s: String): String =
        runCatching { URLDecoder.decode(s, "UTF-8") }.getOrDefault(s)
}

/** Pure validation helpers matching the SolWhale Auth Worker contract. */
object AuthValidator {
    private val EMAIL_REGEX = Regex(
        """^[a-z0-9.!#$%&'*+/=?^_`{|}~-]+@[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?)+$"""
    )
    private val CODE_REGEX = Regex("""^\d{6}$""")

    fun normaliseEmail(raw: String): String? {
        val e = raw.trim().lowercase()
        if (e.isEmpty() || e.length > 254 || e.contains("..")) return null
        return if (EMAIL_REGEX.matches(e)) e else null
    }

    fun normaliseCode(raw: String): String = raw.filter { it.isDigit() }.take(6)

    fun isValidCode(raw: String): Boolean = CODE_REGEX.matches(raw.trim())
}

/** Pure JSON request builders and response parsers for https://auth.solwhalelabs.com. */
object AuthProtocol {
    fun requestCodeBody(email: String): String =
        JSONObject().put("email", email).toString()

    fun verifyCodeBody(email: String, code: String, marketingOptIn: Boolean): String =
        JSONObject()
            .put("email", email)
            .put("code", code)
            .put("marketing_opt_in", marketingOptIn)
            .toString()

    fun completeEmailBody(email: String, marketingOptIn: Boolean): String =
        JSONObject()
            .put("email", email)
            .put("marketing_opt_in", marketingOptIn)
            .toString()

    fun preferencesBody(marketingOptIn: Boolean): String =
        JSONObject().put("marketing_opt_in", marketingOptIn).toString()

    fun parseRequestCode(status: Int, body: String): AuthResult<Int> {
        if (status !in 200..299) return errorFor(status, body)
        val obj = parseObj(body) ?: return AuthResult.Err("Unexpected response from SolWhale.", status)
        if (!obj.optBoolean("ok", false)) return errorFor(status, body)
        return AuthResult.Ok(obj.optInt("expires_in_seconds", 600))
    }

    fun parseVerifyCode(status: Int, body: String): AuthResult<AuthSession> {
        if (status !in 200..299) return errorFor(status, body)
        val obj = parseObj(body) ?: return AuthResult.Err("Unexpected response from SolWhale.", status)
        if (!obj.optBoolean("ok", false)) return errorFor(status, body)
        val token = obj.optString("token", "").trim()
        val user = obj.optJSONObject("user")
        val email = user?.optString("email", "")?.trim()?.lowercase().orEmpty()
        if (token.isEmpty() || email.isEmpty()) {
            return AuthResult.Err("Unexpected sign-in response. Please try again.", status)
        }
        val optIn = user?.optBoolean("marketing_opt_in", false) ?: false
        val xUsername = optNullableString(user, "x_username")?.removePrefix("@")
        val provider = optNullableString(user, "auth_provider") ?: "email"
        return AuthResult.Ok(
            AuthSession(
                token = token,
                email = email,
                marketingOptIn = optIn,
                xUsername = xUsername,
                authProvider = provider,
                needsEmail = false,
                entitlementTier = parseEntitlementTier(obj, user),
            )
        )
    }

    fun parseUserResponse(status: Int, body: String): AuthResult<AuthUser> {
        if (status !in 200..299) return errorFor(status, body)
        val obj = parseObj(body) ?: return AuthResult.Err("Unexpected response from SolWhale.", status)
        if (!obj.optBoolean("ok", false)) return errorFor(status, body)
        val user = obj.optJSONObject("user")
            ?: return AuthResult.Err("Unexpected response from SolWhale.", status)
        val email = optNullableString(user, "email")?.lowercase().orEmpty()
        val xUsername = optNullableString(user, "x_username")?.removePrefix("@")
        val provider = optNullableString(user, "auth_provider")?.lowercase() ?: if (xUsername != null) "x" else "email"
        val needsEmail = if (user.has("needs_email")) {
            user.optBoolean("needs_email", email.isEmpty())
        } else {
            email.isEmpty()
        }
        if (email.isEmpty() && !needsEmail) {
            return AuthResult.Err("Unexpected response from SolWhale.", status)
        }
        return AuthResult.Ok(
            AuthUser(
                email = email,
                marketingOptIn = user.optBoolean("marketing_opt_in", false),
                xUsername = xUsername,
                authProvider = provider,
                needsEmail = needsEmail,
                entitlementTier = parseEntitlementTier(obj, user),
            )
        )
    }

    fun parseDeleteAccount(status: Int, body: String): AuthResult<Boolean> {
        if (status !in 200..299) return errorFor(status, body)
        val obj = parseObj(body) ?: return AuthResult.Err("Unexpected response from SolWhale.", status)
        if (!obj.optBoolean("ok", false)) return errorFor(status, body)
        return AuthResult.Ok(obj.optBoolean("deleted", true))
    }

    internal fun errorFor(status: Int, body: String): AuthResult.Err {
        if (status == -1) {
            return AuthResult.Err(
                message = body.ifBlank { "Could not reach SolWhale. Check your connection and try again." },
                statusCode = -1,
            )
        }
        val serverMsg = parseObj(body)?.optString("error", "")?.trim().orEmpty()
        val fallback = when (status) {
            400 -> "Check your input and try again."
            401 -> "Your session or code is no longer valid."
            429 -> "Too many attempts. Please wait a few minutes and try again."
            in 500..599 -> "SolWhale sign-in is temporarily unavailable. Please try again shortly."
            else -> "Something went wrong. Please try again."
        }
        return AuthResult.Err(
            message = serverMsg.ifBlank { fallback },
            statusCode = status,
            isUnauthorized = status == 401,
        )
    }

    /** Reads entitlement_tier from the top level or the nested user object; defaults to "core". */
    fun parseEntitlementTier(obj: JSONObject?, user: JSONObject?): String =
        EntitlementTier.normalise(optNullableString(obj, "entitlement_tier") ?: optNullableString(user, "entitlement_tier"))

    /** Pulls the WebAuthn options JSON out of a passkey options response. */
    fun extractPasskeyOptions(status: Int, body: String): AuthResult<String> {
        if (status !in 200..299) return errorFor(status, body)
        val obj = parseObj(body) ?: return AuthResult.Err("Unexpected response from SolWhale.", status)
        if (obj.has("ok") && !obj.optBoolean("ok", false)) return errorFor(status, body)
        val candidates = listOfNotNull(
            obj.optJSONObject("publicKey"),
            obj.optJSONObject("options")?.optJSONObject("publicKey"),
            obj.optJSONObject("options"),
            obj,
        )
        val chosen = candidates.firstOrNull { it.has("challenge") }
            ?: return AuthResult.Err("Passkeys are not available right now. Continue with email instead.", status)
        return AuthResult.Ok(chosen.toString())
    }

    /** Returns the credential JSON from Credential Manager if it is valid JSON, otherwise null. */
    fun passkeyVerifyBody(credentialJson: String): String? =
        runCatching { JSONObject(credentialJson).toString() }.getOrNull()

    private fun optNullableString(obj: JSONObject?, key: String): String? {
        if (obj == null || !obj.has(key) || obj.isNull(key)) return null
        return obj.optString(key, "").trim().ifBlank { null }
    }

    private fun parseObj(body: String): JSONObject? = runCatching { JSONObject(body) }.getOrNull()
}

interface AuthTransport {
    fun request(
        method: String,
        url: String,
        jsonBody: String? = null,
        bearerToken: String? = null,
    ): Pair<Int, String>
}

class HttpAuthTransport : AuthTransport {
    override fun request(
        method: String,
        url: String,
        jsonBody: String?,
        bearerToken: String?,
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 12_000
                readTimeout = 18_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "SolWhale-Android/" + com.solwhalelabs.app.BuildConfig.VERSION_NAME)
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer " + bearerToken.trim())
                }
                if (jsonBody != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { it.write(jsonBody) }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            val text = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            code to text
        } catch (_: Exception) {
            -1 to "Could not reach SolWhale. Check your connection and try again."
        } finally {
            conn?.disconnect()
        }
    }
}

class AuthApiClient(
    private val baseUrl: String = AUTH_BASE_URL,
    private val transport: AuthTransport = HttpAuthTransport(),
) {
    suspend fun requestCode(rawEmail: String): AuthResult<Int> = withContext(Dispatchers.IO) {
        val email = AuthValidator.normaliseEmail(rawEmail)
            ?: return@withContext AuthResult.Err("Enter a valid email address.", 400)
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/request-code",
            jsonBody = AuthProtocol.requestCodeBody(email),
        )
        AuthProtocol.parseRequestCode(status, body)
    }

    suspend fun verifyCode(
        rawEmail: String,
        rawCode: String,
        marketingOptIn: Boolean,
    ): AuthResult<AuthSession> = withContext(Dispatchers.IO) {
        val email = AuthValidator.normaliseEmail(rawEmail)
            ?: return@withContext AuthResult.Err("Enter a valid email address.", 400)
        val code = AuthValidator.normaliseCode(rawCode)
        if (!AuthValidator.isValidCode(code)) {
            return@withContext AuthResult.Err("Enter the 6-digit code.", 400)
        }
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/verify-code",
            jsonBody = AuthProtocol.verifyCodeBody(email, code, marketingOptIn),
        )
        AuthProtocol.parseVerifyCode(status, body)
    }

    suspend fun exchangeOAuthCode(
        code: String,
        codeVerifier: String,
        state: String,
    ): AuthResult<AuthSession> = withContext(Dispatchers.IO) {
        val bodyJson = JSONObject()
            .put("code", code.trim())
            .put("code_verifier", codeVerifier.trim())
            .put("state", state.trim())
            .toString()
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/v1/auth/oauth/exchange",
            jsonBody = bodyJson,
        )
        AuthProtocol.parseVerifyCode(status, body)
    }

    suspend fun me(token: String): AuthResult<AuthUser> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) return@withContext AuthResult.Err("Not signed in.", 401, isUnauthorized = true)
        val (status, body) = transport.request(
            method = "GET",
            url = "$baseUrl/auth/me",
            bearerToken = clean,
        )
        AuthProtocol.parseUserResponse(status, body)
    }

    suspend fun completeEmail(
        token: String,
        rawEmail: String,
        marketingOptIn: Boolean,
    ): AuthResult<AuthUser> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) return@withContext AuthResult.Err("Not signed in.", 401, isUnauthorized = true)
        val email = AuthValidator.normaliseEmail(rawEmail)
            ?: return@withContext AuthResult.Err("Enter a valid email address.", 400)
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/complete-email",
            jsonBody = AuthProtocol.completeEmailBody(email, marketingOptIn),
            bearerToken = clean,
        )
        AuthProtocol.parseUserResponse(status, body)
    }

    suspend fun updatePreferences(token: String, marketingOptIn: Boolean): AuthResult<AuthUser> =
        withContext(Dispatchers.IO) {
            val clean = token.trim()
            if (clean.isEmpty()) return@withContext AuthResult.Err("Not signed in.", 401, isUnauthorized = true)
            val (status, body) = transport.request(
                method = "PATCH",
                url = "$baseUrl/auth/preferences",
                jsonBody = AuthProtocol.preferencesBody(marketingOptIn),
                bearerToken = clean,
            )
            AuthProtocol.parseUserResponse(status, body)
        }

    suspend fun deleteAccount(token: String): AuthResult<Boolean> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) return@withContext AuthResult.Err("Not signed in.", 401, isUnauthorized = true)
        val (status, body) = transport.request(
            method = "DELETE",
            url = "$baseUrl/auth/account",
            bearerToken = clean,
        )
        AuthProtocol.parseDeleteAccount(status, body)
    }

    suspend fun passkeyLoginOptions(): AuthResult<String> = withContext(Dispatchers.IO) {
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/passkey/login/options",
            jsonBody = "{}",
        )
        AuthProtocol.extractPasskeyOptions(status, body)
    }

    suspend fun passkeyLoginVerify(credentialJson: String): AuthResult<AuthSession> = withContext(Dispatchers.IO) {
        val payload = AuthProtocol.passkeyVerifyBody(credentialJson)
            ?: return@withContext AuthResult.Err("Could not read the passkey response. Try again.", 400)
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/passkey/login/verify",
            jsonBody = payload,
        )
        AuthProtocol.parseVerifyCode(status, body)
    }

    suspend fun passkeyRegisterOptions(token: String): AuthResult<String> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) return@withContext AuthResult.Err("Not signed in.", 401, isUnauthorized = true)
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/passkey/register/options",
            jsonBody = "{}",
            bearerToken = clean,
        )
        AuthProtocol.extractPasskeyOptions(status, body)
    }

    suspend fun passkeyRegisterVerify(token: String, credentialJson: String): AuthResult<Boolean> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) return@withContext AuthResult.Err("Not signed in.", 401, isUnauthorized = true)
        val payload = AuthProtocol.passkeyVerifyBody(credentialJson)
            ?: return@withContext AuthResult.Err("Could not read the passkey response. Try again.", 400)
        val (status, body) = transport.request(
            method = "POST",
            url = "$baseUrl/auth/passkey/register/verify",
            jsonBody = payload,
            bearerToken = clean,
        )
        if (status !in 200..299) return@withContext AuthProtocol.parseRequestCode(status, body).let {
            if (it is AuthResult.Err) it else AuthResult.Err("Could not save the passkey. Try again.", status)
        }
        val obj = runCatching { JSONObject(body) }.getOrNull()
        if (obj != null && obj.has("ok") && !obj.optBoolean("ok", false)) {
            return@withContext AuthResult.Err("Could not save the passkey. Try again.", status)
        }
        AuthResult.Ok(true)
    }

    companion object {
        const val AUTH_BASE_URL = "https://auth.solwhalelabs.com"
        const val GOOGLE_AUTH_START_URL = "$AUTH_BASE_URL/auth/google/start"
        const val GITHUB_AUTH_START_URL = "$AUTH_BASE_URL/auth/github/start"

        fun buildOAuthStartUrl(provider: String, pkce: OAuthPkceStore.PkceParams = OAuthPkceStore.createChallenge()): String {
            val redirect = URLEncoder.encode("solwhale://auth/callback", "UTF-8")
            val st = URLEncoder.encode(pkce.state, "UTF-8")
            val ch = URLEncoder.encode(pkce.codeChallenge, "UTF-8")
            return "$AUTH_BASE_URL/v1/auth/oauth/$provider/start?redirect_uri=$redirect&state=$st&code_challenge=$ch&code_challenge_method=S256"
        }
    }
}
