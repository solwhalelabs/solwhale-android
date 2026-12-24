package com.solwhalelabs.app

import androidx.compose.ui.graphics.Color
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.ScanInputDetector
import com.solwhalelabs.app.ui.ToolsPalette
import com.solwhalelabs.app.ui.dedicatedScannerRows
import com.solwhalelabs.app.ui.homeQuickActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV155UnitTest {

    private val ui = "src/main/java/com/solwhalelabs/app/ui/"
    private val scan = File(ui + "ScanScreen.kt").readText()
    private val app = File(ui + "SolWhaleApp.kt").readText()
    private val home = File(ui + "HomeScreen.kt").readText()
    private val dedicated = File(ui + "DedicatedScannerScreen.kt").readText()

    @Test
    fun scanTab_hasUniversalSearchBarAndNoModeTogglePills() {
        assertTrue(scan.contains("\"Paste any website, email, wallet, or app URL...\""))
        assertTrue(scan.contains("ScanInputDetector.detect(query)"))
        assertFalse(scan.contains("scanModePills"))
        assertFalse(scan.contains("scan mode\""))
        assertTrue(scan.contains("ToolsPalette.ElectricBlue else SolWhaleColors.PillSlateBg"))
    }

    @Test
    fun scanTab_listsThreeDedicatedScannersWithVividTilesThatPushScreens() {
        assertTrue(scan.contains("SectionLabel(\"Dedicated scanners\")"))
        assertEquals(
            listOf(
                Triple("Website & Email", CheckType.WEBSITE, ToolsPalette.ElectricBlue),
                Triple("Wallet", CheckType.WALLET, ToolsPalette.EmeraldTeal),
                Triple("AI App", CheckType.AI_APP, ToolsPalette.PunchyViolet),
            ),
            dedicatedScannerRows.map { Triple(it.title, it.check, it.tileColor) },
        )
        assertTrue(scan.contains("onClick = { onOpenScanner(row.check) }"))
        assertTrue(app.contains("onOpenScanner = { check -> openScanner(check) }"))
        assertTrue(app.contains("DedicatedScannerScreen("))
        val dedicatedIdx = scan.indexOf("SectionLabel(\"Dedicated scanners\")")
        val recentIdx = scan.indexOf("SectionLabel(\"Recent scans\")")
        assertTrue(dedicatedIdx in 0 until recentIdx)
        assertTrue(scan.contains("recentScanTile(check)"))
    }

    @Test
    fun dedicatedScannerScreens_haveTopBarAndWalletChainSelector() {
        assertTrue(dedicated.contains("NativeToolTopBar(title = dedicatedScannerTitle(check), onClose = onClose)"))
        assertTrue(dedicated.contains("\"solana\" to \"Solana\", \"ethereum\" to \"Ethereum\", \"base\" to \"Base\""))
        assertTrue(dedicated.contains("CheckType.WALLET -> api.scanWallet(query, walletChain)"))
        assertTrue(dedicated.contains("\"Website & Email Scanner\"") && dedicated.contains("\"Wallet Scanner\"") && dedicated.contains("\"AI App Scanner\""))
    }

    @Test
    fun nativeToolTopBar_ownsStatusBarInsetWithoutDoublePadding() {
        val chrome = File(ui + "tools/NativeToolChrome.kt").readText()
        assertTrue(chrome.contains(".statusBarsPadding()"))
        // Plans overlay and native tool overlay no longer pad the status bar themselves.
        val plansBlock = app.substringAfter("if (showPlans) {").substringBefore("PlansScreen(")
        assertFalse(plansBlock.contains("statusBarsPadding()"))
        val toolBlock = app.substringAfter("val nativeTool = activeNativeTool").substringBefore("when (nativeTool) {")
        assertFalse(toolBlock.contains("statusBarsPadding()"))
    }

    @Test
    fun home_usesVibrantSolidIconTiles() {
        assertEquals(
            listOf(ToolsPalette.ElectricBlue, ToolsPalette.ElectricBlue, ToolsPalette.CoralRed, ToolsPalette.WarmOrange, ToolsPalette.PunchyViolet),
            homeQuickActions.map { it.tileColor },
        )
        assertTrue(home.contains("homeQuickActions.forEachIndexed"))
        assertTrue(home.contains("glyphColor = ToolsPalette.White"))
        assertTrue(home.contains("tileCornerRadius = 12.dp"))
        assertFalse(home.contains("ShortcutPill(\"Website hack check\")"))
        assertEquals(Color(0xFF1B82FF), ToolsPalette.ElectricBlue)
        assertEquals(Color(0xFF00BFA5), ToolsPalette.EmeraldTeal)
        assertEquals(Color(0xFF8B5CF6), ToolsPalette.PunchyViolet)
        assertEquals(Color(0xFFFF3B5C), ToolsPalette.CoralRed)
        assertEquals(Color(0xFFFF6B00), ToolsPalette.WarmOrange)
    }

    @Test
    fun autoDetect_classifiesDomainsEmailsWalletsAndAiApps() {
        assertEquals(CheckType.WEBSITE, ScanInputDetector.detect("example.com").check)
        assertEquals(CheckType.WEBSITE, ScanInputDetector.detect("https://shop.example.co.uk/cart").check)
        assertEquals(CheckType.WEBSITE, ScanInputDetector.detect("name@example.com").check)
        val sol = ScanInputDetector.detect("9WzDXwBbmkg8ZTbNMqUxvQRAyrZzDsGYdLVL9zYtAWWM")
        assertEquals(CheckType.WALLET, sol.check)
        assertEquals("solana", sol.walletChain)
        val evm = ScanInputDetector.detect("0x742d35Cc6634C0532925a3b844Bc454e4438f44e")
        assertEquals(CheckType.WALLET, evm.check)
        assertEquals("ethereum", evm.walletChain)
        listOf(
            "my-app.lovable.app",
            "https://cool-site.vercel.app/",
            "demo.replit.app",
            "project.bolt.new",
            "landing.netlify.app",
        ).forEach { assertEquals(it, CheckType.AI_APP, ScanInputDetector.detect(it).check) }
    }

    @Test
    fun build_isV155WithPlayBilling830AndNoCameraOrSms() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 13"))
        assertTrue(gradle.contains("versionName = \"1.5.5\""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
        assertTrue(app.contains("\"SolWhale v1.5.5\""))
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
