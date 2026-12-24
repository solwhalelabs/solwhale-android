package com.solwhalelabs.app

import com.solwhalelabs.app.auth.AuthApiClient
import com.solwhalelabs.app.auth.AuthCallbackParser
import com.solwhalelabs.app.auth.AuthCallbackResult
import com.solwhalelabs.app.auth.AuthKvStore
import com.solwhalelabs.app.auth.AuthProtocol
import com.solwhalelabs.app.auth.AuthResult
import com.solwhalelabs.app.auth.AuthSession
import com.solwhalelabs.app.auth.AuthSessionStore
import com.solwhalelabs.app.auth.AuthTransport
import com.solwhalelabs.app.auth.AuthValidator
import com.solwhalelabs.app.ui.ProtectionState
import com.solwhalelabs.app.ui.SIGN_IN_MARKETING_LABEL
import com.solwhalelabs.app.ui.homeProtectionState
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class FakeAuthKvStore : AuthKvStore {
    private val strings = mutableMapOf<String, String>()
    private val bools = mutableMapOf<String, Boolean>()

    override fun getString(key: String): String? = strings[key]
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = bools[key] ?: defaultValue
    override fun putSession(session: AuthSession) {
        strings[AuthSessionStore.KEY_TOKEN] = session.token
        strings[AuthSessionStore.KEY_EMAIL] = session.email
        bools[AuthSessionStore.KEY_MARKETING] = session.marketingOptIn
        strings[AuthSessionStore.KEY_X_USERNAME] = session.xUsername ?: ""
        strings[AuthSessionStore.KEY_AUTH_PROVIDER] = session.authProvider
        bools[AuthSessionStore.KEY_NEEDS_EMAIL] = session.needsEmail
    }
    override fun putBoolean(key: String, value: Boolean) {
        bools[key] = value
    }
    override fun clearAll() {
        strings.clear()
        bools.clear()
    }
}

private class RecordingTransport(
    private val responder: (method: String, url: String, body: String?, bearer: String?) -> Pair<Int, String>,
) : AuthTransport {
    var lastMethod: String? = null
    var lastUrl: String? = null
    var lastBody: String? = null
    var lastBearer: String? = null

    override fun request(method: String, url: String, jsonBody: String?, bearerToken: String?): Pair<Int, String> {
        lastMethod = method
        lastUrl = url
        lastBody = jsonBody
        lastBearer = bearerToken
        return responder(method, url, jsonBody, bearerToken)
    }
}

class SolWhaleV161UnitTest {
    private fun projectRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".")
        return if (File(cwd, "src/main").exists()) cwd else File(cwd, "app")
    }

    private fun readText(rel: String): String = File(projectRoot(), rel).readText()

    @Test
    fun validator_emailAndCode() {
        assertEquals("alice@example.com", AuthValidator.normaliseEmail("  Alice@Example.COM "))
        assertNull(AuthValidator.normaliseEmail(""))
        assertNull(AuthValidator.normaliseEmail("not-an-email"))
        assertNull(AuthValidator.normaliseEmail("a..b@example.com"))
        assertNull(AuthValidator.normaliseEmail("a@localhost"))
        assertEquals("123456", AuthValidator.normaliseCode("12 34-5678"))
        assertTrue(AuthValidator.isValidCode("004819"))
        assertFalse(AuthValidator.isValidCode("12345"))
        assertFalse(AuthValidator.isValidCode("12345a"))
    }

    @Test
    fun callbackParser_handlesSuccessNeedsEmailAndErrors() {
        val ok = AuthCallbackParser.parse(
            "solwhale://auth/callback?token=abcdef123456&needs_email=false&x_username=solwhalelabs"
        )
        assertTrue(ok is AuthCallbackResult.Success)
        ok as AuthCallbackResult.Success
        assertEquals("abcdef123456", ok.token)
        assertFalse(ok.needsEmail)
        assertEquals("solwhalelabs", ok.xUsername)

        val needs = AuthCallbackParser.parse(
            "solwhale://auth/callback?token=tok999&needs_email=true&x_username=%40alice_x"
        )
        assertTrue(needs is AuthCallbackResult.Success)
        needs as AuthCallbackResult.Success
        assertTrue(needs.needsEmail)
        assertEquals("alice_x", needs.xUsername)

        val cancelled = AuthCallbackParser.parse("solwhale://auth/callback?error=access_denied")
        assertTrue(cancelled is AuthCallbackResult.Error)
        assertTrue((cancelled as AuthCallbackResult.Error).message.contains("cancelled"))

        val missingTok = AuthCallbackParser.parse("solwhale://auth/callback?needs_email=true")
        assertTrue(missingTok is AuthCallbackResult.Error)

        assertEquals(AuthCallbackResult.Ignored, AuthCallbackParser.parse("https://solwhalelabs.com/"))
        assertEquals(AuthCallbackResult.Ignored, AuthCallbackParser.parse(null))
    }

    @Test
    fun sessionStore_persistsUpdatesAndClears() {
        val store = AuthSessionStore(FakeAuthKvStore())
        assertNull(store.load())

        val s = AuthSession(token = "t1", email = "User@Example.com", marketingOptIn = false)
        store.save(s)
        val loaded = store.load()
        assertNotNull(loaded)
        assertEquals("t1", loaded!!.token)
        assertEquals("user@example.com", loaded.email)
        assertFalse(loaded.marketingOptIn)
        assertFalse(loaded.needsEmail)

        val updated = store.updateMarketingOptIn(true)
        assertTrue(updated!!.marketingOptIn)
        assertTrue(store.load()!!.marketingOptIn)

        // X session with needsEmail = true and blank email
        store.save(AuthSession(token = "tx", email = "", marketingOptIn = false, xUsername = "@bob", authProvider = "x", needsEmail = true))
        val xLoaded = store.load()!!
        assertEquals("bob", xLoaded.xUsername)
        assertEquals("x", xLoaded.authProvider)
        assertTrue(xLoaded.needsEmail)

        store.clear()
        assertNull(store.load())
    }

    @Test
    fun authApiClient_requestVerifyMeCompletePrefsAndDelete() = runBlocking {
        val t1 = RecordingTransport { _, _, _, _ -> 200 to """{"ok":true,"expires_in_seconds":600}""" }
        val api1 = AuthApiClient("https://auth.solwhalelabs.com", t1)
        val reqRes = api1.requestCode("  Alice@Example.com ")
        assertTrue(reqRes is AuthResult.Ok && reqRes.data == 600)
        assertEquals("POST", t1.lastMethod)
        assertEquals("https://auth.solwhalelabs.com/auth/request-code", t1.lastUrl)
        assertEquals("alice@example.com", JSONObject(t1.lastBody!!).getString("email"))

        val t2 = RecordingTransport { _, _, _, _ ->
            200 to """{"ok":true,"token":"tok64","user":{"email":"alice@example.com","marketing_opt_in":true}}"""
        }
        val api2 = AuthApiClient("https://auth.solwhalelabs.com", t2)
        val verRes = api2.verifyCode("alice@example.com", "123456", true)
        assertTrue(verRes is AuthResult.Ok)
        val session = (verRes as AuthResult.Ok).data
        assertEquals("tok64", session.token)
        assertEquals("alice@example.com", session.email)
        assertTrue(session.marketingOptIn)
        assertTrue(JSONObject(t2.lastBody!!).getBoolean("marketing_opt_in"))

        val tMe = RecordingTransport { _, _, _, _ ->
            200 to """{"ok":true,"user":{"email":"","marketing_opt_in":false,"x_username":"alice_x","auth_provider":"x","needs_email":true}}"""
        }
        val meRes = AuthApiClient("https://auth.solwhalelabs.com", tMe).me("tok64")
        assertTrue(meRes is AuthResult.Ok)
        val meUser = (meRes as AuthResult.Ok).data
        assertEquals("alice_x", meUser.xUsername)
        assertEquals("x", meUser.authProvider)
        assertTrue(meUser.needsEmail)
        assertEquals("tok64", tMe.lastBearer)

        val tComp = RecordingTransport { _, _, _, _ ->
            200 to """{"ok":true,"user":{"email":"alice@example.com","marketing_opt_in":true,"x_username":"alice_x","auth_provider":"x","needs_email":false}}"""
        }
        val compRes = AuthApiClient("https://auth.solwhalelabs.com", tComp).completeEmail("tok64", "alice@example.com", true)
        assertTrue(compRes is AuthResult.Ok)
        assertEquals("POST", tComp.lastMethod)
        assertEquals("https://auth.solwhalelabs.com/auth/complete-email", tComp.lastUrl)
        assertEquals("tok64", tComp.lastBearer)
        assertFalse((compRes as AuthResult.Ok).data.needsEmail)

        val tPref = RecordingTransport { _, _, _, _ ->
            200 to """{"ok":true,"user":{"email":"alice@example.com","marketing_opt_in":false}}"""
        }
        val prefRes = AuthApiClient("https://auth.solwhalelabs.com", tPref).updatePreferences("tok64", false)
        assertTrue(prefRes is AuthResult.Ok)
        assertEquals("PATCH", tPref.lastMethod)
        assertEquals("https://auth.solwhalelabs.com/auth/preferences", tPref.lastUrl)
        assertFalse(JSONObject(tPref.lastBody!!).getBoolean("marketing_opt_in"))

        val tDel = RecordingTransport { _, _, _, _ -> 200 to """{"ok":true,"deleted":true}""" }
        val delRes = AuthApiClient("https://auth.solwhalelabs.com", tDel).deleteAccount("tok64")
        assertTrue(delRes is AuthResult.Ok && delRes.data)
        assertEquals("DELETE", tDel.lastMethod)
        assertEquals("https://auth.solwhalelabs.com/auth/account", tDel.lastUrl)
        assertEquals("tok64", tDel.lastBearer)
    }

    @Test
    fun authProtocol_errorHandling401_429_500_offline() {
        val e401 = AuthProtocol.parseVerifyCode(401, """{"ok":false,"error":"That code is incorrect or has expired."}""")
        assertTrue(e401 is AuthResult.Err && e401.isUnauthorized && e401.statusCode == 401)

        val e429 = AuthProtocol.parseRequestCode(429, """{"ok":false,"error":"Too many attempts."}""")
        assertTrue(e429 is AuthResult.Err && e429.statusCode == 429 && !e429.isUnauthorized)

        val e503 = AuthProtocol.parseUserResponse(503, "")
        assertTrue(e503 is AuthResult.Err && e503.statusCode == 503 && e503.message.isNotBlank())

        val offline = AuthProtocol.parseDeleteAccount(-1, "Could not reach SolWhale.")
        assertTrue(offline is AuthResult.Err && offline.statusCode == -1)
    }

    @Test
    fun homeProtectionState_reflectsDeviceCheckAndScamShieldOnly() {
        // (a) Clean Phone Wiretap Check (0) + Scam Shield Off -> ATTENTION (even if an earlier URL scan flagged risk!)
        assertEquals(ProtectionState.ATTENTION, homeProtectionState(scamShieldOn = false, lastDeviceExposure = 0))
        // (b) Clean Phone Wiretap Check (0) + Scam Shield On -> PROTECTED
        assertEquals(ProtectionState.PROTECTED, homeProtectionState(scamShieldOn = true, lastDeviceExposure = 0))
        // (c) Phone Wiretap Check exposure > 0 -> RISK
        assertEquals(ProtectionState.RISK, homeProtectionState(scamShieldOn = true, lastDeviceExposure = 25))
        assertEquals(ProtectionState.RISK, homeProtectionState(scamShieldOn = false, lastDeviceExposure = 10))
        // (d) No Phone Wiretap Check run yet -> ATTENTION
        assertEquals(ProtectionState.ATTENTION, homeProtectionState(scamShieldOn = true, lastDeviceExposure = null))
        assertEquals(ProtectionState.ATTENTION, homeProtectionState(scamShieldOn = false, lastDeviceExposure = null))
    }

    @Test
    fun wiretapCheck_zeroExposureDrawsFullEmeraldRing() {
        val wire = readText("src/main/java/com/solwhalelabs/app/ui/tools/WiretapCheckToolScreen.kt")
        assertTrue(wire.contains("if (report.index == 0) 1f else report.index / 100f"))
        assertTrue(wire.contains("ExposureLevel.LOW -> ToolsPalette.ProtectedEmerald"))
    }

    @Test
    fun signInAndManifest_v161Contract() {
        val gradle = readText("build.gradle.kts")
        val manifest = readText("src/main/AndroidManifest.xml")
        val signIn = readText("src/main/java/com/solwhalelabs/app/ui/SignInScreen.kt")
        val app = readText("src/main/java/com/solwhalelabs/app/ui/SolWhaleApp.kt")

        assertTrue(gradle.contains("versionCode = 18"))
        assertTrue(gradle.contains("""versionName = "1.8.0""""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
        assertTrue(app.contains("""APP_VERSION_LABEL = "v1.8.0""""))

        // Deep link & permissions guardrails
        assertTrue(manifest.contains("""android:launchMode="singleTop""""))
        assertTrue(manifest.contains("""android:scheme="solwhale""""))
        assertTrue(manifest.contains("""android:host="auth""""))
        assertTrue(manifest.contains("""android:pathPrefix="/callback""""))
        assertFalse(manifest.contains("READ_SMS"))
        assertFalse(manifest.contains("android.permission.CAMERA"))

        // Sign-in screen requirements
        assertEquals("Send me security alerts and updates", SIGN_IN_MARKETING_LABEL)
        assertFalse(signIn.contains("Continue with X"))
        assertFalse(signIn.contains("onContinueWithX"))
        assertFalse(signIn.contains("SuiteIcon.X_MARK"))
        assertTrue(signIn.contains("Continue with email"))
        assertTrue(signIn.contains("""title = "Welcome","""))
        assertTrue(signIn.contains("Continue with an account or your email"))
        assertTrue(signIn.contains("Continue with Google"))
        assertTrue(signIn.contains("Continue with GitHub"))
        assertTrue(signIn.contains("R.drawable.ic_google_g"))
        assertTrue(signIn.contains("R.drawable.ic_github_mark"))
        assertFalse(signIn.contains("Sign in to SolWhale"))
        assertFalse(signIn.contains("showWordmark"))
        assertTrue(signIn.contains("authAmbientBackground()"))
        assertTrue(signIn.contains("Check your inbox"))
        assertTrue(signIn.contains("Verify & continue"))
        assertTrue(signIn.contains("Resend code"))
        assertTrue(signIn.contains("Change email"))
        assertTrue(signIn.contains("Add your email"))
        assertTrue(signIn.contains("mutableStateOf(false)"))
        assertTrue(signIn.contains("Catalog.TERMS_URL"))
        assertTrue(signIn.contains("Catalog.PRIVACY_URL"))

        // Account screen requirements
        assertTrue(app.contains("Sign out"))
        assertTrue(app.contains("Delete account"))
        assertTrue(app.contains("Delete account?"))
        assertTrue(app.contains("Security alerts & updates"))
        assertFalse(app.contains("© 2026"))
    }

    @Test
    fun socialAuthStartUrls_andGenericCallbackErrors() {
        assertEquals("https://auth.solwhalelabs.com/auth/google/start", AuthApiClient.GOOGLE_AUTH_START_URL)
        assertEquals("https://auth.solwhalelabs.com/auth/github/start", AuthApiClient.GITHUB_AUTH_START_URL)
        val cancelled = AuthCallbackParser.parse("solwhale://auth/callback?error=access_denied&provider=google")
        assertTrue(cancelled is AuthCallbackResult.Error)
        assertEquals("Sign-in was cancelled. Try again or continue with email.", (cancelled as AuthCallbackResult.Error).message)
        val ok = AuthCallbackParser.parse("solwhale://auth/callback?token=ghtok&needs_email=false")
        assertTrue(ok is AuthCallbackResult.Success)
    }

    @Test
    fun polish_usesRealWhaleLogoOnSignInAndHome() {
        val signIn = readText("src/main/java/com/solwhalelabs/app/ui/SignInScreen.kt")
        val home = readText("src/main/java/com/solwhalelabs/app/ui/HomeScreen.kt")
        assertTrue(signIn.contains("painterResource(R.drawable.solwhale_logo)"))
        assertFalse(signIn.contains("LineIcon(Glyph.SHIELD"))
        assertTrue(home.contains("painterResource(R.drawable.solwhale_logo)"))
        assertTrue(signIn.contains("""text = "SolWhale Labs","""))
        assertTrue(home.contains("""text = "SolWhale Labs","""))
        assertFalse(signIn.contains("""text = "SolWhale","""))
        assertFalse(home.contains("""text = "SolWhale","""))
        val logo = File(projectRoot(), "src/main/res/drawable-nodpi/solwhale_logo.png")
        assertTrue(logo.exists())
        val bytes = logo.readBytes()
        fun be(i: Int) = ((bytes[i].toInt() and 0xFF) shl 24) or ((bytes[i + 1].toInt() and 0xFF) shl 16) or
            ((bytes[i + 2].toInt() and 0xFF) shl 8) or (bytes[i + 3].toInt() and 0xFF)
        assertEquals(256, be(16))
        assertEquals(256, be(20))
    }
}
