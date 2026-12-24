package com.solwhalelabs.app

import androidx.compose.ui.graphics.Color
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.ui.ToolsPalette
import com.solwhalelabs.app.ui.scanModePills
import com.solwhalelabs.app.ui.securitySuiteRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV154UnitTest {

    private val scan = File("src/main/java/com/solwhalelabs/app/ui/ScanScreen.kt").readText()
    private val app = File("src/main/java/com/solwhalelabs/app/ui/SolWhaleApp.kt").readText()

    @Test
    fun scanTab_hasCompactModePillsUnderSearchBar() {
        assertEquals(
            listOf(CheckType.WEBSITE to "Website & Email", CheckType.WALLET to "Wallet", CheckType.AI_APP to "AI App"),
            scanModePills,
        )
        assertTrue(scan.contains("scanModePills.forEach"))
        val bar = scan.indexOf("contentDescription = \"Run scan\"")
        val pills = scan.indexOf("scanModePills.forEach")
        val wallet = scan.indexOf("if (selectedCheck == CheckType.WALLET)")
        val recent = scan.indexOf("SectionLabel(\"Recent scans\")")
        assertTrue(bar in 0 until pills)
        assertTrue(pills < wallet)
        assertTrue(wallet < recent)
        assertTrue(scan.contains("\"solana\" to \"Solana\", \"ethereum\" to \"Ethereum\", \"base\" to \"Base\""))
    }

    @Test
    fun scanTab_hasNoScanModesChevronListOrDuplicateRows() {
        assertFalse(scan.contains("\"Scan modes\""))
        assertFalse(scan.contains("ScanModes.rows"))
        assertFalse(scan.contains("\"Wi-Fi & Router\""))
        assertFalse(scan.contains("Attack-Surface Shadow Map"))
        assertFalse(scan.contains("shadowMapUrl"))
        assertFalse(scan.contains("onOpenWifiRadar"))
        assertFalse(app.contains("onOpenWifiRadar"))
        assertFalse(scan.contains("horizontalScroll"))
    }

    @Test
    fun roomSweep_andEveryPushedToolScreen_haveBackButton() {
        val chrome = File("src/main/java/com/solwhalelabs/app/ui/tools/NativeToolChrome.kt").readText()
        assertTrue(chrome.contains("LineIcon(Glyph.BACK"))
        assertTrue(chrome.contains(".clickable(onClick = onClose)"))
        assertTrue(chrome.contains("contentDescription = \"Back\""))
        val room = File("src/main/java/com/solwhalelabs/app/ui/tools/RoomSweepToolScreen.kt").readText()
        assertTrue(room.contains("NativeToolTopBar(title = \"Room Sweep\", onClose = onClose)"))
        listOf(
            "tools/WiretapCheckToolScreen.kt",
            "tools/ScamScannerToolScreen.kt",
            "tools/PassGenToolScreen.kt",
            "tools/ExifStripperToolScreen.kt",
            "tools/WifiRadarToolScreen.kt",
            "tools/QrDetonatorToolScreen.kt",
            "tools/DeviceHealthToolScreen.kt",
            "tools/PasswordLeakToolScreen.kt",
            "tools/FakeEmailToolScreen.kt",
            "PlansScreen.kt",
        ).forEach { f ->
            val src = File("src/main/java/com/solwhalelabs/app/ui/" + f).readText()
            assertTrue(f + " missing top bar back", src.contains("NativeToolTopBar(") && src.contains("onClose = onClose"))
        }
        val web = File("src/main/java/com/solwhalelabs/app/ui/InAppToolView.kt").readText()
        assertTrue(web.contains("Glyph.BACK, \"Back\""))
        assertTrue(app.contains("NativeToolKind.ROOM_SWEEP -> RoomSweepToolScreen("))
    }

    @Test
    fun build_isV154WithPlayBilling830AndV153PaletteIntact() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 12"))
        assertTrue(gradle.contains("versionName = \"1.5.4\""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
        assertTrue(app.contains("\"SolWhale v1.5.4\""))
        assertEquals(Color(0xFF1B82FF), ToolsPalette.ElectricBlue)
        assertEquals(
            listOf(ToolsPalette.ElectricBlue, ToolsPalette.CoralRed, ToolsPalette.WarmOrange, ToolsPalette.EmeraldTeal, ToolsPalette.PunchyViolet, ToolsPalette.ElectricBlue),
            securitySuiteRows.map { it.tileColor },
        )
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("android.permission.CAMERA"))
        assertFalse(manifest.contains("android.permission.READ_SMS"))
    }

    @Test
    fun mainSources_containZeroExternalCheckoutUrlsAndZeroBannedWords() {
        val banned = listOf(
            "\\bvip\\b", "\\bfree\\b", "\\baudits?\\b", "\\bguarantee", "\\bsafe\\b", "\\bsafety\\b",
            "\\bverified\\b", "\\bbeta\\b", "\\bexclusive\\b", "\\bpublic(ly)?\\b", "\\bscores?\\b",
            "\\bfindings?\\b", "\\busually\\b", "\\bsignals\\b", "\\breliab", "\\binternal\\b",
            "\\bexpert\\b", "\\bspecialist\\b", "coming soon",
        ).map { Regex(it, RegexOption.IGNORE_CASE) }
        val literal = Regex("\"((?:[^\"\\\\\n]|\\\\.)*)\"")
        val problems = mutableListOf<String>()
        File("src/main").walkTopDown().filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }.forEach { f ->
            val text = f.readText()
            if (text.contains("solwhalelabs.com/services", ignoreCase = true) || text.contains("gumroad.com", ignoreCase = true)) {
                problems.add(f.path + " external checkout")
            }
            if (f.extension != "kt") return@forEach
            f.readLines().forEach { line ->
                if (line.trimStart().startsWith("//") || line.trimStart().startsWith("*") || line.trimStart().startsWith("import ")) return@forEach
                literal.findAll(line).forEach { m ->
                    val v = m.groupValues[1]
                    banned.forEach { b -> if (b.containsMatchIn(v)) problems.add(f.path + ": " + v) }
                }
            }
        }
        assertTrue(problems.toString(), problems.isEmpty())
    }
}
