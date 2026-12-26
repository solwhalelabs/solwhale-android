package com.solwhalelabs.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.tools.deviceshield.DeviceHardeningScanner
import com.solwhalelabs.app.tools.deviceshield.DeviceShieldInput
import com.solwhalelabs.app.tools.deviceshield.ShieldCheck
import com.solwhalelabs.app.tools.deviceshield.ShieldPill
import com.solwhalelabs.app.tools.roomsweep.RoomSweepEngine
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.ToolsFilter
import com.solwhalelabs.app.ui.filterSuiteRows
import com.solwhalelabs.app.ui.homeQuickActions
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.securitySuiteRows
import com.solwhalelabs.app.ui.tabletSidebarSections
import com.solwhalelabs.app.ui.tools.BLE_LISTEN_WINDOW_SECONDS
import com.solwhalelabs.app.ui.utilityRows
import com.solwhalelabs.app.ui.visibleToolLockBadge
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SolWhaleV260UnitTest {

    @Test
    fun versionIs260() {
        assertEquals("2.7.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 27"))
        assertTrue(gradle.contains("""versionName = "2.7.0""""))
    }

    @Test
    fun futuristicHomeAndToolsContract() {
        val home = File("src/main/java/com/solwhalelabs/app/ui/HomeScreen.kt").readText()
        assertTrue(home.contains("OrbitalRadarCore("))
        assertTrue(home.contains("Run Quick Scan"))
        assertTrue(home.contains("TelemetryPill("))
        assertTrue(home.contains("SHIELD READY"))
        assertEquals(
            listOf("device-shield", "stalker-tracker", "room-sweep", "usb-drive-scanner"),
            homeQuickActions.map { it.toolId },
        )

        // Core 8 tools + filter & search
        assertEquals(8, securitySuiteRows.size)
        assertEquals(4, protectionRows.size)
        assertEquals(4, utilityRows.size)
        assertEquals(8, filterSuiteRows(ToolsFilter.ALL, "").size)
        assertEquals(4, filterSuiteRows(ToolsFilter.DEVICE, "").size)
        assertEquals(4, filterSuiteRows(ToolsFilter.VAULT, "").size)
        assertEquals(listOf("stalker-tracker"), filterSuiteRows(ToolsFilter.ALL, "airtag").map { it.toolId })
        assertEquals(listOf("exif-stripper"), filterSuiteRows(ToolsFilter.VAULT, "gps").map { it.toolId })

        // No tier pills on unlocked tools
        assertNull(visibleToolLockBadge("Core", PlanTier.CORE))
        assertNull(visibleToolLockBadge("Shield", PlanTier.SHIELD))

        // Tablet shell matches obsidian HUD + Core 8
        val tablet = File("src/main/java/com/solwhalelabs/app/ui/TabletShell.kt").readText()
        assertTrue(tablet.contains("HudPulsingDot("))
        assertTrue(tablet.contains("HudIconPod("))
        val sidebarCore = tabletSidebarSections
            .filter { it.title == "DEVICE & NETWORK" || it.title == "SECURITY & VAULT" }
            .flatMap { it.items }
            .map { it.id }
        assertEquals(securitySuiteRows.map { it.toolId }, sidebarCore)
    }

    @Test
    fun trackerScannerHas12SecondRealBleWindowAndLiveTelemetry() {
        assertEquals(12, BLE_LISTEN_WINDOW_SECONDS)
        val screen = File("src/main/java/com/solwhalelabs/app/ui/tools/StalkerTrackerScreen.kt").readText()
        assertTrue(screen.contains("OrbitalRadarCore("))
        assertTrue(screen.contains("Bluetooth packets inspected"))
        assertTrue(screen.contains("AtomicInteger"))
        assertTrue(screen.contains(""""Stop""""))
    }

    @Test
    fun roomSweepIncludesExtendedPortsMdnsAndLiveStages() {
        assertTrue(listOf(554, 8554, 8000, 8080, 80, 443, 8899).all { it in RoomSweepEngine.CAMERA_PORTS })
        val lan = File("src/main/java/com/solwhalelabs/app/tools/wifiradar/LanScannerEngine.kt").readText()
        assertTrue(lan.contains("discoverMdnsDevices"))
        assertTrue(lan.contains("224.0.0.251"))
        val engine = File("src/main/java/com/solwhalelabs/app/tools/roomsweep/RoomSweepEngine.kt").readText()
        assertTrue(engine.contains("sweepLive("))
        assertTrue(engine.contains("Checking camera ports (RTSP/HTTP)"))
        val screen = File("src/main/java/com/solwhalelabs/app/ui/tools/RoomSweepToolScreen.kt").readText()
        assertTrue(screen.contains("addresses probed"))
        assertTrue(screen.contains("OrbitalRadarCore("))
    }

    @Test
    fun deviceShieldDeepChecksAndLiveStepTelemetry() = runBlocking {
        assertEquals(10, ShieldCheck.entries.size)
        val dnsOff = DeviceHardeningScanner.evaluate(
            DeviceShieldInput(0, 0, 0, true, emptyList(), emptyList(), emptyList(), false, encryptedDnsMode = "off", riskyCapabilityApps = emptyList()),
        )
        assertEquals(ShieldPill.EXPOSED, dnsOff.rows.first { it.check == ShieldCheck.ENCRYPTED_DNS }.pill)

        val riskyApp = DeviceHardeningScanner.evaluate(
            DeviceShieldInput(0, 0, 0, true, emptyList(), emptyList(), emptyList(), false, encryptedDnsMode = "hostname", riskyCapabilityApps = listOf("OverlayTool")),
        )
        assertEquals(ShieldPill.ACTIVE, riskyApp.rows.first { it.check == ShieldCheck.RISKY_APPS }.pill)
        assertEquals(listOf("OverlayTool"), riskyApp.rows.first { it.check == ShieldCheck.RISKY_APPS }.items)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val stepsSeen = mutableListOf<Int>()
        val report = DeviceHardeningScanner.scanStepByStep(context) { prog ->
            stepsSeen += prog.stepIndex
        }
        assertEquals(10, report.rows.size)
        assertTrue(stepsSeen.contains(1) && stepsSeen.contains(10))
    }

    @Test
    fun zeroBannedWordsInNewV260UiFiles() {
        val banned = Regex(
            "\\b(guarantee\\w*|audit\\w*|finding\\w*|beta|free|public(ly)?|exclusive|safe|safety|verified|coming\\s+soon|vip|private)\\b",
            RegexOption.IGNORE_CASE,
        )
        val uiFiles = listOf(
            "src/main/java/com/solwhalelabs/app/ui/Theme.kt",
            "src/main/java/com/solwhalelabs/app/ui/HudComponents.kt",
            "src/main/java/com/solwhalelabs/app/ui/HomeScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/AppsScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/TabletShell.kt",
            "src/main/java/com/solwhalelabs/app/ui/tools/DeviceShieldToolScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/tools/RoomSweepToolScreen.kt",
            "src/main/java/com/solwhalelabs/app/ui/tools/StalkerTrackerScreen.kt",
        )
        uiFiles.forEach { path ->
            val text = File(path).readText()
            // Extract string literals only
            val literals = Regex("\"([^\"\\\n]|\\.)*\"").findAll(text).map { it.value }.toList()
            literals.forEach { lit ->
                assertFalse("Banned word in $path: $lit", banned.containsMatchIn(lit))
            }
        }
    }
}
