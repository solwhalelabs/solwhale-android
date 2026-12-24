package com.solwhalelabs.app

import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.ScanModeAction
import com.solwhalelabs.app.data.ScanModes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolWhaleV131UnitTest {

    @Test
    fun scanModes_matchSpecOrderTitlesAndSubtitles() {
        val rows = ScanModes.rows
        assertEquals(6, rows.size)
        assertEquals(
            listOf("Website & Email", "AI App", "Online Store", "Wi-Fi & Router", "Wallet", "Attack-Surface Shadow Map"),
            rows.map { it.title },
        )
        assertEquals(
            listOf(
                "Check hijacking, spoofing & DDoS",
                "Spot leaked keys & exposed routes",
                "Check checkout & domain hijacking",
                "Inspect local network & ports",
                "Check token & approval exposure",
                "Map exposed domains & mail",
            ),
            rows.map { it.subtitle },
        )
        rows.forEach { row ->
            val words = row.subtitle.split(" ").size
            assertTrue(row.title + " subtitle word count " + words, words in 3..6)
        }
    }

    @Test
    fun scanModes_actionsAndDefaultMode() {
        val byId = ScanModes.rows.associateBy { it.id }
        assertEquals(ScanModeAction.SELECT, byId.getValue("website").action)
        assertEquals(CheckType.WEBSITE, byId.getValue("website").check)
        assertEquals(CheckType.AI_APP, byId.getValue("ai_app").check)
        assertEquals(CheckType.STORE, byId.getValue("store").check)
        assertEquals(CheckType.WALLET, byId.getValue("wallet").check)
        assertEquals(ScanModeAction.OPEN_WIFI_RADAR, byId.getValue("wifi_router").action)
        assertNull(byId.getValue("wifi_router").check)
        assertEquals(ScanModeAction.OPEN_SHADOW_MAP, byId.getValue("shadow_map").action)
        assertEquals(CheckType.WEBSITE, ScanModes.DEFAULT_CHECK)
    }

    @Test
    fun scanBar_placeholdersAreModeAware() {
        assertEquals("Enter domain, URL, or wallet...", ScanModes.placeholderFor(CheckType.WEBSITE))
        CheckType.entries.forEach { check ->
            assertTrue(ScanModes.placeholderFor(check).isNotBlank())
        }
    }

    @Test
    fun shadowMapUrl_carriesDomainOnlyWhenPresent() {
        assertEquals("https://solwhalelabs.com/shadow-map/", ScanModes.shadowMapUrl(""))
        assertEquals("https://solwhalelabs.com/shadow-map/", ScanModes.shadowMapUrl("not a domain"))
        assertEquals("https://solwhalelabs.com/shadow-map/?domain=example.com", ScanModes.shadowMapUrl("https://www.example.com/login"))
    }

    @Test
    fun scanScreenSource_hasPillBarAndNoRunCheckPill() {
        val src = java.io.File("src/main/java/com/solwhalelabs/app/ui/ScanScreen.kt").readText()
        assertTrue(!src.contains("\"Scan modes\""))
        assertTrue(src.contains("\"Recent scans\""))
        assertTrue(!src.contains("\"Active\""))
        assertTrue(!src.contains("\"Run check\""))
        assertTrue(!src.contains("\"Explore\""))
        assertTrue(!src.contains("horizontalScroll"))
        assertTrue(!src.contains("©"))
    }
}
