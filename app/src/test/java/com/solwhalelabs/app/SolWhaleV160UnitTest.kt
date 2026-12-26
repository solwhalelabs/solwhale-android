package com.solwhalelabs.app

import androidx.compose.ui.graphics.Color
import com.solwhalelabs.app.ui.ProtectionState
import com.solwhalelabs.app.ui.ToolsPalette
import com.solwhalelabs.app.ui.dedicatedScannerRows
import com.solwhalelabs.app.ui.homeQuickActions
import com.solwhalelabs.app.ui.homeProtectionState
import com.solwhalelabs.app.ui.securitySuiteRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV160UnitTest {

    private val ui = "src/main/java/com/solwhalelabs/app/ui/"
    private fun src(f: String) = File(ui + f).readText()

    @Test
    fun palette_isTintedGlassWithFourHuesAndRiskOnlyCoral() {
        assertEquals(Color(0xFF6EA8FF), ToolsPalette.Blue)
        assertEquals(Color(0xFFF0B35A), ToolsPalette.Amber)
        assertEquals(Color(0xFF3DD6C0), ToolsPalette.Teal)
        assertEquals(Color(0xFFA996F0), ToolsPalette.Violet)
        assertEquals(Color(0xFFFF5C7A), ToolsPalette.RiskCoral)
        assertEquals(Color(0xFF1B1D23), ToolsPalette.TileBase)
        val gl = src("GroupedList.kt")
        assertTrue(gl.contains(".background(hue.copy(alpha = 0.14f))"))
        assertTrue(gl.contains("hue.copy(alpha = 0.24f), shape"))
        assertTrue(gl.contains("strokeDp = 1.75.dp"))
        // No solid neon fills remain in tiles.
        listOf("AppsScreen.kt", "ScanScreen.kt", "HomeScreen.kt", "SolWhaleApp.kt", "DedicatedScannerScreen.kt").forEach {
            assertFalse(it, src(it).contains("glyphColor = ToolsPalette.White"))
        }
        assertEquals(
            listOf(ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Blue, ToolsPalette.Teal, ToolsPalette.Amber, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Teal, ToolsPalette.Blue, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Blue, ToolsPalette.Amber, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Blue, ToolsPalette.Teal, ToolsPalette.Violet, ToolsPalette.Violet, ToolsPalette.Blue, ToolsPalette.Teal),
            securitySuiteRows.map { it.tileColor },
        )
    }

    @Test
    fun home_isProtectionDashboardWithoutSearchOrToolList() {
        val home = src("HomeScreen.kt")
        assertTrue(home.contains("ambientTopGlow()"))
        assertTrue(home.contains("HeroStatusCard("))
        assertTrue(home.contains(".size(88.dp)"))
        assertTrue(home.contains("\"Run Quick Check\""))
        assertTrue(home.contains("ToolDirectory.byId(\"wiretap-check\")"))
        assertTrue(home.contains("homeQuickActions.chunked(2)"))
        assertEquals(listOf("Scan a link", "Room Sweep", "Wiretap Check", "PassGen"), homeQuickActions.map { it.title })
        assertTrue(home.contains("SectionLabel(\"Recent activity\")"))
        assertTrue(home.contains("recent.take(3)"))
        assertTrue(home.contains("\"See all\""))
        assertFalse(home.contains("SearchPill("))
        assertFalse(home.contains("What do you want"))
        assertFalse(home.contains("protect today"))
        val app = src("SolWhaleApp.kt")
        assertTrue(app.contains("HomeTopBar(planName = effectiveTier.displayName, onOpenPlans = { showPlans = true })"))
    }

    @Test
    fun protectionState_usesRealStateOnly() {
        assertEquals(ProtectionState.PROTECTED, homeProtectionState(scamShieldOn = true, lastDeviceExposure = 0))
        assertEquals(ProtectionState.PROTECTED, homeProtectionState(scamShieldOn = false, lastDeviceExposure = 0))
        assertEquals(ProtectionState.RISK, homeProtectionState(scamShieldOn = true, lastDeviceExposure = 25))
        assertEquals(ProtectionState.RISK, homeProtectionState(scamShieldOn = false, lastDeviceExposure = 25))
        val home = src("HomeScreen.kt")
        assertFalse(home.lowercase().contains("score"))
    }

    @Test
    fun scan_isCentredUniversalScannerWithThreeCards() {
        val scan = src("ScanScreen.kt")
        assertTrue(scan.contains("\"What should we check?\""))
        assertTrue(scan.contains("\"Paste a website, email, wallet or AI app\""))
        assertTrue(scan.contains("ambientTopGlow(strength = 0.55f)"))
        assertTrue(scan.contains("ScanInputDetector.detect(query)"))
        assertTrue(scan.contains("ScannerTypeCard("))
        assertFalse(scan.contains("SectionLabel(\"Dedicated scanners\")"))
        assertFalse(scan.contains("scanModePills"))
        assertEquals(listOf(ToolsPalette.Blue, ToolsPalette.Teal, ToolsPalette.Violet), dedicatedScannerRows.map { it.tileColor })
        val dedicated = src("DedicatedScannerScreen.kt")
        assertTrue(dedicated.contains("NativeToolTopBar(title = dedicatedScannerTitle(check), onClose = onClose)"))
        assertTrue(dedicated.contains("\"solana\" to \"Solana\", \"ethereum\" to \"Ethereum\", \"base\" to \"Base\""))
        assertTrue(src("tools/NativeToolChrome.kt").contains(".statusBarsPadding()"))
    }

    @Test
    fun tools_isCalmCatalogueWithoutGlow() {
        val apps = src("AppsScreen.kt")
        assertFalse(apps.contains("ambientTopGlow"))
        listOf("strings.toolsProtectionGroup", "strings.toolsUtilitiesGroup", "\"More from SolWhale\"", "visibleToolLockBadge(row.tierBadge, activeTier)").forEach { assertTrue(it, apps.contains(it)) }
    }

    @Test
    fun account_hasPlanCardSeePlansAndNoCopyrightFooter() {
        val app = src("SolWhaleApp.kt")
        val account = app.substringAfter("private fun AccountScreen(")
        assertTrue(account.contains("\"Current plan\""))
        assertTrue(account.contains("\"See plans\""))
        assertTrue(account.contains("\"Manage in Google Play\""))
        assertTrue(account.contains("\"Restore purchases\""))
        listOf("\"Privacy\"", "\"Terms\"", "\"Refunds\"", "\"Support\"").forEach { assertTrue(it, account.contains(it)) }
        assertTrue(account.contains("APP_VERSION_LABEL"))
        assertFalse(account.contains("\u00A9"))
        assertFalse(account.contains("©"))
        assertFalse(account.contains("Current plan: "))
    }

    @Test
    fun build_isV160WithPlayBilling830AndNoCameraOrSms() {
        val gradle = File("build.gradle.kts").readText()
        val code = Regex("versionCode\\s*=\\s*(\\d+)").find(gradle)!!.groupValues[1].toInt()
        assertTrue(code >= 14)
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
        assertTrue(src("SolWhaleApp.kt").contains("APP_VERSION_LABEL") && src("SolWhaleApp.kt").contains("BuildConfig.VERSION_NAME"))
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
            "\\bexpert\\b", "\\bspecialist\\b", "\\bprivate\\b(?! key)", "\\bv2\\b", "ai agents", "coming soon",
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
