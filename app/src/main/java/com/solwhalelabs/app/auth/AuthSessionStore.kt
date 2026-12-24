package com.solwhalelabs.app.auth

import android.content.Context
import com.solwhalelabs.app.vault.VaultCrypto

data class AuthSession(
    val token: String,
    val email: String,
    val marketingOptIn: Boolean,
    val xUsername: String? = null,
    val authProvider: String = "email",
    val needsEmail: Boolean = false,
    val entitlementTier: String = EntitlementTier.CORE,
)

/** Minimal key-value backing store so AuthSessionStore can be unit-tested on the JVM. */
interface AuthKvStore {
    fun getString(key: String): String?
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun putSession(session: AuthSession)
    fun putBoolean(key: String, value: Boolean)
    fun clearAll()
}

private class PrefsAuthKvStore(context: Context) : AuthKvStore {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getString(key: String): String? {
        val raw = prefs.getString(key, null) ?: return null
        if (key == AuthSessionStore.KEY_TOKEN && raw.startsWith(ENC_PREFIX)) {
            return VaultCrypto.decrypt(raw.removePrefix(ENC_PREFIX))
        }
        return raw
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = prefs.getBoolean(key, defaultValue)

    override fun putSession(session: AuthSession) {
        prefs.edit()
            .putString(
                AuthSessionStore.KEY_TOKEN,
                runCatching { ENC_PREFIX + VaultCrypto.encrypt(session.token) }.getOrDefault(session.token),
            )
            .putString(AuthSessionStore.KEY_EMAIL, session.email)
            .putBoolean(AuthSessionStore.KEY_MARKETING, session.marketingOptIn)
            .putString(AuthSessionStore.KEY_X_USERNAME, session.xUsername ?: "")
            .putString(AuthSessionStore.KEY_AUTH_PROVIDER, session.authProvider)
            .putBoolean(AuthSessionStore.KEY_NEEDS_EMAIL, session.needsEmail)
            .putString(AuthSessionStore.KEY_ENTITLEMENT_TIER, session.entitlementTier)
            .apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun clearAll() {
        prefs.edit()
            .remove(AuthSessionStore.KEY_TOKEN)
            .remove(AuthSessionStore.KEY_EMAIL)
            .remove(AuthSessionStore.KEY_MARKETING)
            .remove(AuthSessionStore.KEY_X_USERNAME)
            .remove(AuthSessionStore.KEY_AUTH_PROVIDER)
            .remove(AuthSessionStore.KEY_NEEDS_EMAIL)
            .remove(AuthSessionStore.KEY_ENTITLEMENT_TIER)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "solwhale_auth_session"
        private const val ENC_PREFIX = "enc:"
    }
}

/** Local on-device session storage for SolWhale email, Google & GitHub sign-in. */
class AuthSessionStore(private val store: AuthKvStore) {
    constructor(context: Context) : this(PrefsAuthKvStore(context))

    fun load(): AuthSession? {
        val token = store.getString(KEY_TOKEN)?.trim().orEmpty()
        if (token.isEmpty()) return null
        val email = store.getString(KEY_EMAIL)?.trim()?.lowercase().orEmpty()
        val needsEmail = store.getBoolean(KEY_NEEDS_EMAIL, email.isEmpty())
        if (email.isEmpty() && !needsEmail) return null
        val optIn = store.getBoolean(KEY_MARKETING, false)
        val xUser = store.getString(KEY_X_USERNAME)?.trim()?.removePrefix("@")?.ifBlank { null }
        val provider = store.getString(KEY_AUTH_PROVIDER)?.trim()?.lowercase().orEmpty().ifBlank {
            if (xUser != null) "x" else "email"
        }
        return AuthSession(
            token = token,
            email = email,
            marketingOptIn = optIn,
            xUsername = xUser,
            authProvider = provider,
            needsEmail = needsEmail || email.isEmpty(),
            entitlementTier = EntitlementTier.normalise(store.getString(KEY_ENTITLEMENT_TIER)),
        )
    }

    fun save(session: AuthSession) {
        val token = session.token.trim()
        val email = session.email.trim().lowercase()
        val needsEmail = session.needsEmail || email.isEmpty()
        if (token.isEmpty()) return
        val cleanX = session.xUsername?.trim()?.removePrefix("@")?.ifBlank { null }
        val provider = session.authProvider.trim().lowercase().ifBlank { if (cleanX != null) "x" else "email" }
        store.putSession(
            AuthSession(
                token = token,
                email = email,
                marketingOptIn = session.marketingOptIn,
                xUsername = cleanX,
                authProvider = provider,
                needsEmail = needsEmail,
                entitlementTier = EntitlementTier.normalise(session.entitlementTier),
            )
        )
    }

    fun updateMarketingOptIn(optIn: Boolean): AuthSession? {
        val current = load() ?: return null
        store.putBoolean(KEY_MARKETING, optIn)
        return current.copy(marketingOptIn = optIn)
    }

    fun clear() {
        store.clearAll()
    }

    companion object {
        internal const val KEY_TOKEN = "auth_token"
        internal const val KEY_EMAIL = "auth_email"
        internal const val KEY_MARKETING = "auth_marketing_opt_in"
        internal const val KEY_X_USERNAME = "auth_x_username"
        internal const val KEY_AUTH_PROVIDER = "auth_provider"
        internal const val KEY_NEEDS_EMAIL = "auth_needs_email"
        internal const val KEY_ENTITLEMENT_TIER = "auth_entitlement_tier"
    }
}
