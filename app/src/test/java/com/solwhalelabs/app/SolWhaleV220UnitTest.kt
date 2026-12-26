package com.solwhalelabs.app

import androidx.compose.ui.graphics.Color
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.tools.dossier.HackersEyeEngine
import com.solwhalelabs.app.tools.roomsweep.RoomSweepEngine
import com.solwhalelabs.app.tools.username.HandleStatus
import com.solwhalelabs.app.tools.username.UsernameHunterEngine
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.visibleToolLockBadge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV220UnitTest {

    @Test
    fun versionAndManifestContract_v220() {
        assertEquals("2.4.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 24"))
        assertTrue(gradle.contains("""versionName = "2.4.0""""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("android.intent.action.MAIN"))
        assertTrue(manifest.contains("android.intent.category.LAUNCHER"))
        listOf(
            "BIND_DEVICE_ADMIN",
            "READ_SMS",
            "android.permission.CAMERA",
            "RECORD_AUDIO",
            "ACCESS_BACKGROUND_LOCATION",
            "READ_EXTERNAL_STORAGE",
            "WRITE_EXTERNAL_STORAGE",
            "READ_MEDIA_IMAGES",
            "QUERY_ALL_PACKAGES",
        ).forEach { perm ->
            assertFalse("Forbidden permission found: $perm", manifest.contains(perm))
        }
    }

    @Test
    fun theme_primaryButtonIsCobaltNotBrightWhite() {
        val theme = File("src/main/java/com/solwhalelabs/app/ui/Theme.kt").readText()
        assertTrue(theme.contains("ButtonPrimaryBg") && theme.contains("0xFF1D4ED8"))
        assertTrue(theme.contains("ButtonPrimaryFg") && theme.contains("0xFFFFFFFF"))
    }

    @Test
    fun visibleToolLockBadge_hidesUnlockedTiersAndShowsOnlyLocked() {
        assertNull(visibleToolLockBadge("Core", PlanTier.CORE))
        assertNull(visibleToolLockBadge("Core", PlanTier.SHIELD))
        assertNull(visibleToolLockBadge("Shield", PlanTier.SHIELD))
        assertNull(visibleToolLockBadge("Shield", PlanTier.COMMAND))
        assertNull(visibleToolLockBadge("Command", PlanTier.COMMAND))
        assertEquals("Shield", visibleToolLockBadge("Shield", PlanTier.CORE))
        assertEquals("Command", visibleToolLockBadge("Command", PlanTier.CORE))
        assertEquals("Command", visibleToolLockBadge("Command", PlanTier.SHIELD))
    }

    @Test
    fun roomSweep_separatesSelfDeviceFromOthers() {
        val self = RoomSweepEngine.classify("192.168.1.5", null, null, emptyList(), isSelf = true)
        val other = RoomSweepEngine.classify("192.168.1.22", null, null, emptyList())
        val result = RoomSweepEngine.buildResult("192.168.1.0/24", listOf(self, other))
        assertEquals("192.168.1.5", result.selfDevice?.ip)
        assertFalse(result.others.any { it.isSelf })
        assertEquals(listOf("192.168.1.22"), result.others.map { it.ip })
    }

    @Test
    fun hackersEye_cleansTrailingDotsAndSkipsConsumerMx() {
        assertEquals("mx1.example.com", HackersEyeEngine.cleanDnsValue("mx1.example.com."))
        assertEquals("v=spf1 -all", HackersEyeEngine.cleanDnsValue("\"v=spf1 -all\""))
        assertTrue("gmail.com" in HackersEyeEngine.CONSUMER_MAIL_DOMAINS)
        assertTrue("outlook.com" in HackersEyeEngine.CONSUMER_MAIL_DOMAINS)
        assertTrue("icloud.com" in HackersEyeEngine.CONSUMER_MAIL_DOMAINS)
        assertTrue("proton.me" in HackersEyeEngine.CONSUMER_MAIL_DOMAINS)
    }

    @Test
    fun usernameHunter_unconfirmedUsesOpenToCheckLabel() {
        assertEquals("Open to check", HandleStatus.UNCONFIRMED.label)
        val src = File("src/main/java/com/solwhalelabs/app/tools/username/UsernameHunterEngine.kt").readText()
        assertFalse(src.contains("blocked or rate-limited"))
    }
}
