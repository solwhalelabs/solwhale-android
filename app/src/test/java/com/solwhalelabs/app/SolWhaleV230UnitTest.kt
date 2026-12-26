package com.solwhalelabs.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.solwhalelabs.app.auth.OAuthPkceStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SolWhaleV230UnitTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        OAuthPkceStore.attach(context)
        OAuthPkceStore.clear()
    }

    @Test
    fun pkce_survivesActivityOrProcessRecreation() {
        val pkce = OAuthPkceStore.createChallenge()
        // Simulate the process being killed while the Custom Tab is open.
        OAuthPkceStore.dropMemoryForTest()
        OAuthPkceStore.attach(context)
        assertEquals(pkce.codeVerifier, OAuthPkceStore.consumeVerifier(pkce.state))
        // Consumed once, including from storage.
        OAuthPkceStore.dropMemoryForTest()
        assertNull(OAuthPkceStore.consumeVerifier(pkce.state))
    }

    @Test
    fun pkce_wrongStateAfterRecreationIsRejectedWithoutConsuming() {
        val pkce = OAuthPkceStore.createChallenge()
        OAuthPkceStore.dropMemoryForTest()
        assertNull(OAuthPkceStore.consumeVerifier("not-the-state"))
        assertEquals(pkce.codeVerifier, OAuthPkceStore.consumeVerifier(pkce.state))
    }

    @Test
    fun pkce_clearRemovesPersistedPair() {
        val pkce = OAuthPkceStore.createChallenge()
        OAuthPkceStore.clear()
        OAuthPkceStore.dropMemoryForTest()
        assertNull(OAuthPkceStore.consumeVerifier(pkce.state))
    }

    @Test
    fun version_is230() {
        assertEquals("2.4.0", com.solwhalelabs.app.ui.APP_VERSION_LABEL)
    }
}
