package com.solwhalelabs.app

import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.tools.tracker.TrackerBrand
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.homeQuickActions
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.securitySuiteRows
import com.solwhalelabs.app.ui.tabletSidebarSections
import com.solwhalelabs.app.ui.utilityRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV250UnitTest {

    private val apple = StalkerTrackerClassifier.APPLE_COMPANY_ID
    private val base = "-0000-1000-8000-00805f9b34fb"

    private fun uuid(short: String) = "0000$short$base"

    /** 27-byte Apple Offline Finding payload: 0x12 0x19 <status> + 24 bytes. */
    private fun appleOffline(status: String) = "1219" + status + "ab".repeat(24)

    private fun classify(
        name: String? = null,
        manufacturerId: Int? = null,
        payloadHex: String? = null,
        serviceUuids: List<String> = emptyList(),
        serviceDataHex: Map<String, String> = emptyMap(),
    ) = StalkerTrackerClassifier.classify(
        name = name,
        manufacturerId = manufacturerId,
        payloadHex = payloadHex,
        serviceUuids = serviceUuids,
        rssi = -60,
        deviceId = "AA:BB:CC:00:00:01",
        serviceDataHex = serviceDataHex,
    )

    @Test
    fun versionIs250() {
        assertEquals("2.8.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 28"))
        assertTrue(gradle.contains("versionName = \"2.8.0\""))
    }

    @Test
    fun airPodsProximityPairingIsIgnored() {
        assertNull(classify(manufacturerId = apple, payloadHex = "071901" + "00".repeat(20)))
        assertNull(classify(name = "AirPods Pro", manufacturerId = apple, payloadHex = "0719" + "30".repeat(25)))
    }

    @Test
    fun applePhonesTabletsMacsAndWatchesAreIgnored() {
        // status 0x00 -> device type bits 0x00 = Apple device running Find My
        assertNull(classify(manufacturerId = apple, payloadHex = appleOffline("00")))
        assertNull(classify(name = "iPhone", manufacturerId = apple, payloadHex = appleOffline("04")))
        // bare 0x12 with a different length is not the Offline Finding frame
        assertNull(classify(manufacturerId = apple, payloadHex = "120200"))
        assertNull(classify(manufacturerId = apple, payloadHex = "1210" + "00".repeat(20)))
    }

    @Test
    fun airPodsWithFindMyStatusBitsAreIgnored() {
        // status 0x30 -> device type bits 0x30 = AirPods
        assertNull(classify(manufacturerId = apple, payloadHex = appleOffline("30")))
        assertNull(classify(manufacturerId = apple, payloadHex = appleOffline("35")))
    }

    @Test
    fun shortAppleOfflineFindingFrameIsIgnored() {
        // Correct prefix and AirTag bits, but shorter than 27 bytes.
        assertNull(classify(manufacturerId = apple, payloadHex = "12191000aabbccddeeff"))
    }

    @Test
    fun separatedAirTagIsDetected() {
        val hit = classify(manufacturerId = apple, payloadHex = appleOffline("10"))
        assertNotNull(hit)
        assertEquals(TrackerBrand.APPLE_FIND_MY, hit!!.brand)
    }

    @Test
    fun thirdPartyFindMyTrackerIsDetected() {
        val hit = classify(manufacturerId = apple, payloadHex = appleOffline("20"))
        assertNotNull(hit)
        assertEquals(TrackerBrand.APPLE_FIND_MY, hit!!.brand)
    }

    @Test
    fun genericEddystoneBeaconIsIgnored() {
        // Eddystone URL frame 0x10 on 0xFEAA
        assertNull(
            classify(
                serviceUuids = listOf(uuid("feaa")),
                serviceDataHex = mapOf(uuid("feaa") to "10ee01676f6f676c6503636f6d00"),
            ),
        )
        // Eddystone UID / TLM frames
        assertNull(classify(serviceUuids = listOf(uuid("feaa")), serviceDataHex = mapOf(uuid("feaa") to "00ee" + "11".repeat(18))))
        assertNull(classify(serviceUuids = listOf(uuid("feaa")), serviceDataHex = mapOf(uuid("feaa") to "2000" + "11".repeat(12))))
        // 0xFEAA advertised with no service data at all
        assertNull(classify(serviceUuids = listOf(uuid("feaa"))))
        // FMDN frame type but too short
        assertNull(classify(serviceUuids = listOf(uuid("feaa")), serviceDataHex = mapOf(uuid("feaa") to "40" + "11".repeat(10))))
        // 0xFCF1 without tracker payload
        assertNull(classify(serviceUuids = listOf(uuid("fcf1"))))
    }

    @Test
    fun googleFmdnEidFrameIsDetected() {
        // Normal-mode 0x40 (nearby Android phones, tablets, Pixel Buds, Fast Pair) must be ignored
        val normalMode = "40" + "22".repeat(20) + "00"
        assertNull(
            classify(
                serviceUuids = listOf(uuid("feaa")),
                serviceDataHex = mapOf(uuid("feaa") to normalMode),
            ),
        )
        // Separated Unwanted Tracking Protection 0x41 (>= 22 bytes) IS detected
        val unwanted = "41" + "22".repeat(20) + "00"
        assertEquals(
            TrackerBrand.GOOGLE_FMDN,
            classify(serviceDataHex = mapOf(uuid("feaa") to unwanted))?.brand,
        )
        assertEquals(
            TrackerBrand.GOOGLE_FMDN,
            classify(serviceUuids = listOf(uuid("fcf1")), serviceDataHex = mapOf(uuid("fcf1") to "01aabb"))?.brand,
        )
    }

    @Test
    fun smartTagTileChipoloAndPebblebeeNeedServiceUuids() {
        assertEquals(TrackerBrand.SAMSUNG_SMARTTAG, classify(serviceUuids = listOf(uuid("fd5a")))?.brand)
        assertEquals(TrackerBrand.TILE, classify(serviceUuids = listOf(uuid("feed")))?.brand)
        assertEquals(TrackerBrand.TILE, classify(serviceUuids = listOf(uuid("feec")))?.brand)
        assertEquals(TrackerBrand.CHIPOLO, classify(serviceUuids = listOf(uuid("fe33")))?.brand)
        assertEquals(TrackerBrand.CHIPOLO, classify(serviceUuids = listOf(uuid("fd65")))?.brand)
        assertEquals(TrackerBrand.PEBBLEBEE, classify(serviceUuids = listOf(uuid("fd44")))?.brand)

        // Loose name matching must no longer flag ordinary gear.
        assertNull(classify(name = "Tile Floor Lamp"))
        assertNull(classify(name = "Chipolo speaker"))
        assertNull(classify(name = "Pebblebee"))
        assertNull(classify(name = "SmartTag"))
        assertNull(classify(name = "My Tracker"))
        assertNull(classify(name = "iTag"))
        assertNull(classify(manufacturerId = StalkerTrackerClassifier.SAMSUNG_COMPANY_ID, payloadHex = "4204010203"))
        // A 128-bit vendor UUID that merely contains "feed" is not Tile.
        assertNull(classify(serviceUuids = listOf("feedfeed-1234-5678-8000-00805f9b34fb")))
    }

    @Test
    fun toolsListsShowOnlyCoreEight() {
        val core = listOf(
            "device-shield", "usb-drive-scanner", "room-sweep", "stalker-tracker",
            "passgen", "scam-scanner", "exif-stripper", "leak-watch",
        )
        assertEquals(core, securitySuiteRows.map { it.toolId })
        assertEquals(listOf("Device Shield", "USB & Drive Scanner", "Room Sweep", "Tracker Scanner"), protectionRows.map { it.title })
        assertEquals(listOf("PassGen Vault", "Scam Shield", "Photo Cleaner", "Leak Watch"), utilityRows.map { it.title })
        assertEquals(core, ToolDirectory.listedEntries.map { it.id })
        assertEquals(core, ToolDirectory.listedInCategory(com.solwhalelabs.app.data.ToolCategory.ALL).map { it.id })

        val sidebarTools = tabletSidebarSections
            .filter { it.title == "DEVICE & NETWORK" || it.title == "SECURITY & VAULT" }
            .flatMap { it.items }
            .map { it.id }
        assertEquals(core, sidebarTools)
        val sidebarIds = tabletSidebarSections.flatMap { it.items }.map { it.id }
        listOf("wiretap-check", "ghost-radar", "hackers-eye", "data-brokers", "panic-wipe", "spoof-ceo", "drainer-sim", "shadow-map", "wifi-radar", "usb-guard", "tab-apps").forEach {
            assertFalse("$it should be hidden", it in sidebarIds)
        }
        assertTrue("plans" in sidebarIds)
        assertTrue("tab-account" in sidebarIds)

        val quick = homeQuickActions.mapNotNull { it.toolId }
        assertTrue(core.containsAll(quick))
        val home = File("src/main/java/com/solwhalelabs/app/ui/HomeScreen.kt").readText()
        assertFalse(home.contains("wiretap-check"))
        val app = File("src/main/java/com/solwhalelabs/app/ui/SolWhaleApp.kt").readText()
        assertFalse(app.contains("onQuickCheck = { activeNativeTool = NativeToolKind.QUICK_CHECK }"))
    }

    @Test
    fun trackerScreenCopyIsMinimalAndHonest() {
        val screen = File("src/main/java/com/solwhalelabs/app/ui/tools/StalkerTrackerScreen.kt").readText()
        assertTrue(screen.contains("NativeToolTopBar(title = \"Tracker Scanner\""))
        assertTrue(screen.contains("No separated trackers found"))
        assertTrue(screen.contains("Nearby phones and AirPods are ignored."))
        assertTrue(screen.contains("serviceDataHex = serviceDataHex"))
        assertFalse(screen.contains("Sweeps on-device for AirTag"))
        assertFalse(screen.contains("Stalker Tracker Sweep"))
    }
}
