package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.PlansCatalog
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.tools.scam.ScamAlert
import com.solwhalelabs.app.tools.scam.ScamVerdict
import com.solwhalelabs.app.tools.scam.ScamShieldFilter
import com.solwhalelabs.app.tools.wifiradar.WifiChecklistLogic
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.securitySuiteRows
import com.solwhalelabs.app.ui.utilityRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV141UnitTest {

    @Test
    fun scamShieldFilter_filtersSelfAndShortAndDeduplicates() {
        assertFalse(ScamShieldFilter.shouldInspect("com.solwhalelabs.app", "com.solwhalelabs.app", "Urgent bank notice click https://evil.test"))
        assertFalse(ScamShieldFilter.shouldInspect("com.whatsapp", "com.solwhalelabs.app", "hi"))
        assertTrue(ScamShieldFilter.shouldInspect("com.whatsapp", "com.solwhalelabs.app", "Your parcel is held, pay fee now"))

        val key = ScamShieldFilter.dedupeKey("com.whatsapp", "Parcel held pay £2 at http://x.test")
        assertTrue(ScamShieldFilter.isDuplicate(key, key, 1000L, 5000L))
        assertFalse(ScamShieldFilter.isDuplicate(key, key, 1000L, 20_000L))
        assertFalse(ScamShieldFilter.isDuplicate(key, "other", 1000L, 5000L))

        val snippet = ScamShieldFilter.maskSnippet("  Hello\n\tworld  ", maxLen = 12)
        assertEquals("Hello world", snippet)
        val clipped = ScamShieldFilter.maskSnippet("a".repeat(50), maxLen = 10)
        assertEquals(10, clipped.length)
        assertTrue(clipped.endsWith("…"))
    }

    @Test
    fun scamShieldFilter_capsAlertsAndPreservesOrder() {
        var list = emptyList<ScamAlert>()
        for (i in 1..30) {
            list = ScamShieldFilter.addAlert(
                list,
                ScamAlert("id-$i", i * 1000L, "WhatsApp", "com.whatsapp", "Msg $i", ScamVerdict.HIGH_RISK, "Suspicious link"),
            )
        }
        assertEquals(ScamShieldFilter.MAX_ALERTS, list.size)
        assertEquals("id-30", list.first().id)
    }

    @Test
    fun wifiChecklistLogic_gatewayUrlDnsAndProgress() {
        assertEquals("http://192.168.0.1", WifiChecklistLogic.gatewayUrl("192.168.0.1"))
        assertEquals("http://192.168.1.1", WifiChecklistLogic.gatewayUrl(null))
        assertEquals("http://192.168.1.1", WifiChecklistLogic.gatewayUrl("not-an-ip"))
        assertTrue(WifiChecklistLogic.isDnsItem("dns_tls"))
        assertFalse(WifiChecklistLogic.isDnsItem("wpa3"))
        assertEquals("1dot1dot1dot1.cloudflare-dns.com", WifiChecklistLogic.DOT_HOSTNAME)
        assertEquals("2 of 6 done", WifiChecklistLogic.progressLabel(2, 6))
    }

    @Test
    fun plansCatalog_hasAllTiersForGooglePlayBilling() {
        assertEquals(3, PlansCatalog.carouselCards.size)
        assertEquals(listOf("Shield", "Command", "Apex"), PlansCatalog.carouselCards.map { it.name })
        assertEquals("https://play.google.com/store/account/subscriptions", PlansCatalog.PLAY_SUBSCRIPTIONS_URL)
    }

    @Test
    fun toolsTab_isCleanFourTwoTwoWithLivePillOnlyOnScamShield() {
        assertEquals(17, protectionRows.size)
        assertEquals(listOf("Room Sweep", "Phone Wiretap Check", "Scam Shield", "Shadow Map", "Leak Watch", "Data-Broker Takedown", "Panic Wipe", "Stalker Tracker Sweep", "Evil-Twin Wi-Fi Trap", "Mic & Camera Tripwire", "Device Shield", "USB & Drive Scanner", "USB Juice-Jacking Guard", "Fake-Vault Intruder Log", "Ghost Radar", "Spoof-a-CEO Simulator", "Live Leak X-Ray"), protectionRows.map { it.title })
        assertEquals(13, utilityRows.size)
        assertEquals(listOf("PassGen Vault", "2FA Authenticator", "App Permission Spy", "Link Unshortener", "Photo Cleaner", "Hacker's-Eye Dossier", "Canary Trap Link", "Disguise Mode", "Email Tag & Domain Aliases", "Wallet Drainer Simulator", "Secret Dead-Drop", "Username Ghost Hunter", "Photo GPS X-Ray"), utilityRows.map { it.title })
        assertEquals(1, securitySuiteRows.count { it.showsLiveStatus })
        assertEquals("scam-scanner", securitySuiteRows.first { it.showsLiveStatus }.toolId)

        // All individual tools stay searchable and route directly to their hub/tab
        assertEquals(ToolTarget.NativeTool(NativeToolKind.QR_DETONATOR), ToolDirectory.byId("qr-detonator")?.target)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.FAKE_EMAIL), ToolDirectory.byId("fake-email-check")?.target)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.PASSWORD_LEAK), ToolDirectory.byId("password-leak-check")?.target)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.WIFI_RADAR), ToolDirectory.byId("wifi-radar")?.target)
    }

    @Test
    fun manifest_hasNoCameraAndNoReadSms() {
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse("CAMERA permission must NOT be declared", manifest.contains("android.permission.CAMERA"))
        assertFalse("READ_SMS permission must NOT be declared", manifest.contains("android.permission.READ_SMS"))
        assertTrue(manifest.contains("BIND_NOTIFICATION_LISTENER_SERVICE"))
        assertTrue(manifest.contains("POST_NOTIFICATIONS"))
    }
}
