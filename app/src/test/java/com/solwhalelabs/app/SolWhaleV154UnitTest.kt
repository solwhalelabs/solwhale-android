package com.solwhalelabs.app

import androidx.compose.ui.graphics.Color
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.ui.ToolsPalette
import com.solwhalelabs.app.ui.dedicatedScannerRows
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
    fun scanTab_v154PillsWereReplacedByDedicatedScannersInV155() {
        assertEquals(
            listOf(CheckType.WEBSITE to "Website & Email", CheckType.WALLET to "Wallet", CheckType.AI_APP to "AI App"),
            dedicatedScannerRows.map { it.check to it.title },
        )
        assertFalse(scan.contains("scanModePills"))
        assertTrue(scan.contains("dedicatedScannerRows.forEach { row ->"))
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
        val code = Regex("versionCode = (\\d+)").find(gradle)!!.groupValues[1].toInt()
        assertTrue("versionCode must be >= 12", code >= 12)
        assertTrue(gradle.contains("versionName = "))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
        assertTrue(app.contains("APP_VERSION_LABEL") && app.contains("BuildConfig.VERSION_NAME"))
        assertEquals(Color(0xFF6EA8FF), ToolsPalette.ElectricBlue)
        assertEquals(
            listOf(ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Blue, ToolsPalette.Teal, ToolsPalette.Amber, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Teal, ToolsPalette.Blue, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Blue, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Violet, ToolsPalette.Blue, ToolsPalette.Teal),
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
