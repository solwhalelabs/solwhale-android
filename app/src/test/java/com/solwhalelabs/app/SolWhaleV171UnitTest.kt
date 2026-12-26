package com.solwhalelabs.app

import com.solwhalelabs.app.auth.AuthApiClient
import com.solwhalelabs.app.auth.AuthCallbackParser
import com.solwhalelabs.app.auth.AuthCallbackResult
import com.solwhalelabs.app.auth.AuthProtocol
import com.solwhalelabs.app.auth.AuthResult
import com.solwhalelabs.app.auth.AuthSession
import com.solwhalelabs.app.auth.EntitlementTier
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.i18n.AppLanguage
import com.solwhalelabs.app.i18n.stringsFor
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV171UnitTest {
    @Test
    fun versionIsV171() {
        assertEquals("2.7.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 27"))
        assertTrue(gradle.contains("""versionName = "2.7.0""""))
        assertTrue(gradle.contains("androidx.credentials:credentials:1.3.0"))
        assertTrue(gradle.contains("androidx.credentials:credentials-play-services-auth:1.3.0"))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
    }

    @Test
    fun xSignInRemovedAndPasskeyAddedOnSignIn() {
        val signIn = File("src/main/java/com/solwhalelabs/app/ui/SignInScreen.kt").readText()
        assertFalse(signIn.contains("Continue with X"))
        assertFalse(signIn.contains("onContinueWithX"))
        assertTrue(signIn.contains("Continue with Google"))
        assertTrue(signIn.contains("Continue with GitHub"))
        assertTrue(signIn.contains("strings.passkeySignIn"))
        assertTrue(signIn.contains("PasskeyIcon("))
        val api = File("src/main/java/com/solwhalelabs/app/auth/AuthApiClient.kt").readText()
        assertFalse(api.contains("/auth/x/start"))
    }

    @Test
    fun entitlementTierParsedFromVerifyCodeMeAndCallback() {
        val verify = AuthProtocol.parseVerifyCode(
            200,
            """{"ok":true,"token":"tok123456","user":{"email":"owner@example.com","marketing_opt_in":false},"entitlement_tier":"apex"}""",
        )
        assertTrue(verify is AuthResult.Ok)
        assertEquals("apex", (verify as AuthResult.Ok).data.entitlementTier)

        val verifyNested = AuthProtocol.parseVerifyCode(
            200,
            """{"ok":true,"token":"tok123456","user":{"email":"owner@example.com","marketing_opt_in":false,"entitlement_tier":"APEX"}}""",
        )
        assertEquals("apex", (verifyNested as AuthResult.Ok).data.entitlementTier)

        val plain = AuthProtocol.parseVerifyCode(
            200,
            """{"ok":true,"token":"tok123456","user":{"email":"user@example.com","marketing_opt_in":false}}""",
        )
        assertEquals("core", (plain as AuthResult.Ok).data.entitlementTier)

        val me = AuthProtocol.parseUserResponse(200, """{"ok":true,"user":{"email":"owner@example.com","entitlement_tier":"apex"}}""")
        assertEquals("apex", (me as AuthResult.Ok).data.entitlementTier)

        // Deep-link token/entitlement_tier injection MUST be rejected (Security F-01)
        val cb = AuthCallbackParser.parse("solwhale://auth/callback?token=ghtok&provider=google&entitlement_tier=apex")
        assertTrue(cb is AuthCallbackResult.Error)
    }

    @Test
    fun apexEntitlementUnlocksEverythingAlongsidePlayBilling() {
        assertTrue(EntitlementTier.isApex("apex"))
        assertFalse(EntitlementTier.isApex("core"))
        assertFalse(EntitlementTier.isApex(null))
        assertEquals(PlanTier.APEX, EntitlementTier.effectiveTier(PlanTier.CORE, "apex"))
        assertTrue(EntitlementTier.effectiveTier(PlanTier.CORE, "apex").hasShieldAccess)
        assertEquals("Apex", EntitlementTier.effectiveTier(PlanTier.CORE, "apex").displayName)
        assertEquals(PlanTier.SHIELD, EntitlementTier.effectiveTier(PlanTier.SHIELD, "core"))
        assertEquals(PlanTier.COMMAND, EntitlementTier.effectiveTier(PlanTier.COMMAND, null))
        assertEquals(PlanTier.APEX, EntitlementTier.effectiveTier(PlanTier.APEX, "core"))
        val session = AuthSession(token = "t", email = "a@example.com", marketingOptIn = false, entitlementTier = "apex")
        assertTrue(EntitlementTier.isApex(session.entitlementTier))
    }

    @Test
    fun passkeyOptionsAndCredentialPayloadParsing() {
        val flat = AuthProtocol.extractPasskeyOptions(200, """{"challenge":"abc","rpId":"solwhalelabs.com"}""")
        assertTrue(flat is AuthResult.Ok)
        assertTrue((flat as AuthResult.Ok).data.contains("\"challenge\""))

        val wrapped = AuthProtocol.extractPasskeyOptions(200, """{"ok":true,"publicKey":{"challenge":"xyz","rpId":"solwhalelabs.com"}}""")
        assertTrue((wrapped as AuthResult.Ok).data.contains("xyz"))

        val options = AuthProtocol.extractPasskeyOptions(200, """{"ok":true,"options":{"publicKey":{"challenge":"q1"}}}""")
        assertTrue((options as AuthResult.Ok).data.contains("q1"))

        assertTrue(AuthProtocol.extractPasskeyOptions(200, """{"ok":true}""") is AuthResult.Err)
        assertTrue(AuthProtocol.extractPasskeyOptions(404, """{"ok":false,"error":"not_found"}""") is AuthResult.Err)

        val cred = """{"id":"abc","rawId":"abc","type":"public-key","response":{"clientDataJSON":"e30","authenticatorData":"AA","signature":"BB"}}"""
        assertTrue(AuthProtocol.passkeyVerifyBody(cred)!!.contains("authenticatorData"))
        assertNull(AuthProtocol.passkeyVerifyBody("not json"))

        val login = AuthProtocol.parseVerifyCode(
            200,
            """{"ok":true,"token":"pktok12345","user":{"email":"owner@example.com","auth_provider":"passkey"},"entitlement_tier":"apex"}""",
        )
        assertEquals("apex", (login as AuthResult.Ok).data.entitlementTier)
        assertEquals("pktok12345", login.data.token)
    }

    @Test
    fun passkeyStringsExistInAll14Languages() {
        assertEquals(14, AppLanguage.entries.size)
        for (lang in AppLanguage.entries) {
            val s = stringsFor(lang)
            listOf(s.passkeySignIn, s.addPasskey, s.addPasskeySubtitle, s.passkeySaved, s.passkeyCancelled, s.passkeyNoneFound, s.passkeyUnavailable)
                .forEach { assertTrue(lang.code, it.isNotBlank()) }
        }
        assertEquals("Passkey saved on this device", stringsFor(AppLanguage.EN).passkeySaved)
        assertEquals("Add a passkey", stringsFor(AppLanguage.EN).addPasskey)
    }
}
