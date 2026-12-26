package com.solwhalelabs.app

import androidx.compose.ui.graphics.Color
import com.solwhalelabs.app.ui.ToolsPalette
import com.solwhalelabs.app.ui.securitySuiteRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV153UnitTest {

    @Test
    fun palette_hasExactVividReferenceColoursAndWhiteIcons() {
        assertEquals(Color(0xFF6EA8FF), ToolsPalette.ElectricBlue)
        assertEquals(Color(0xFF3DD6C0), ToolsPalette.EmeraldTeal)
        assertEquals(Color(0xFFA996F0), ToolsPalette.PunchyViolet)
        assertEquals(ToolsPalette.Amber, ToolsPalette.CoralRed)
        assertEquals(ToolsPalette.Amber, ToolsPalette.WarmOrange)
        assertEquals(Color(0xFFFFFFFF), ToolsPalette.White)
    }

    @Test
    fun toolsTab_mapsVividSolidTilesToEachTool() {
        assertEquals(
            mapOf(
                "Room Sweep" to ToolsPalette.ElectricBlue,
                "Phone Wiretap Check" to ToolsPalette.Amber,
                "Scam Shield" to ToolsPalette.Amber,
                "Shadow Map" to ToolsPalette.EmeraldTeal,
                "Leak Watch" to ToolsPalette.Blue,
                "Data-Broker Takedown" to ToolsPalette.Teal,
                "Panic Wipe" to ToolsPalette.Amber,
                "Stalker Tracker Sweep" to ToolsPalette.Blue,
                "Evil-Twin Wi-Fi Trap" to ToolsPalette.Amber,
                "Mic & Camera Tripwire" to ToolsPalette.Teal,
                "Device Shield" to ToolsPalette.Teal,
                "USB & Drive Scanner" to ToolsPalette.Blue,
                "USB Juice-Jacking Guard" to ToolsPalette.Blue,
                "Fake-Vault Intruder Log" to ToolsPalette.Amber,
                "Ghost Radar" to ToolsPalette.Blue,
                "Spoof-a-CEO Simulator" to ToolsPalette.Amber,
                "Live Leak X-Ray" to ToolsPalette.Teal,
                "PassGen Vault" to ToolsPalette.PunchyViolet,
                "2FA Authenticator" to ToolsPalette.Blue,
                "App Permission Spy" to ToolsPalette.Amber,
                "Link Unshortener" to ToolsPalette.Teal,
                "Photo Cleaner" to ToolsPalette.Violet,
                "Hacker's-Eye Dossier" to ToolsPalette.Teal,
                "Canary Trap Link" to ToolsPalette.Violet,
                "Disguise Mode" to ToolsPalette.Blue,
                "Email Tag & Domain Aliases" to ToolsPalette.Teal,
                "Wallet Drainer Simulator" to ToolsPalette.Violet,
                "Secret Dead-Drop" to ToolsPalette.Violet,
                "Username Ghost Hunter" to ToolsPalette.Blue,
                "Photo GPS X-Ray" to ToolsPalette.Teal,
            ),
            securitySuiteRows.associate { it.title to it.tileColor },
        )
        assertEquals(
            mapOf(
                "Room Sweep" to "Shield",
                "Phone Wiretap Check" to "Core",
                "Scam Shield" to "Shield",
                "Shadow Map" to "Command",
                "Leak Watch" to "Shield",
                "Data-Broker Takedown" to "Shield",
                "Panic Wipe" to "Shield",
                "Stalker Tracker Sweep" to "Shield",
                "Evil-Twin Wi-Fi Trap" to "Command",
                "Mic & Camera Tripwire" to "Shield",
                "Device Shield" to "Core",
                "USB & Drive Scanner" to "Core",
                "USB Juice-Jacking Guard" to "Shield",
                "Fake-Vault Intruder Log" to "Command",
                "Ghost Radar" to "Command",
                "Spoof-a-CEO Simulator" to "Command",
                "Live Leak X-Ray" to "Shield",
                "PassGen Vault" to "Core",
                "2FA Authenticator" to "Core",
                "App Permission Spy" to "Core",
                "Link Unshortener" to "Core",
                "Photo Cleaner" to "Core",
                "Hacker's-Eye Dossier" to "Command",
                "Canary Trap Link" to "Command",
                "Disguise Mode" to "Command",
                "Email Tag & Domain Aliases" to "Shield",
                "Wallet Drainer Simulator" to "Command",
                "Secret Dead-Drop" to "Command",
                "Username Ghost Hunter" to "Shield",
                "Photo GPS X-Ray" to "Core",
            ),
            securitySuiteRows.associate { it.title to it.tierBadge },
        )
        val apps = File("src/main/java/com/solwhalelabs/app/ui/AppsScreen.kt").readText()
        val nullSpy = apps.substringAfter("title = \"NullSpy\"").let { apps.substringBefore("title = \"NullSpy\"") }
        assertTrue(nullSpy.contains("tileColor = ToolsPalette.Amber"))
        assertTrue(apps.contains("tileColor = ToolsPalette.XTile"))
        assertTrue(apps.contains("tileCornerRadius = 12.dp"))
        assertTrue(apps.contains("tileCornerRadius = 12.dp"))
    }

    @Test
    fun tierBadges_areBrighterForShieldAndCommand() {
        val gl = File("src/main/java/com/solwhalelabs/app/ui/GroupedList.kt").readText()
        assertTrue(gl.contains("TierBadgeTone.SHIELD -> ToolsPalette.PrimaryBlue.copy(alpha = 0.18f)"))
        assertTrue(gl.contains("TierBadgeTone.COMMAND -> Color(0xFF8B5CF6).copy(alpha = 0.18f)"))
        assertTrue(gl.contains("Color(0xFF8FBBFF)"))
        assertTrue(gl.contains("Color(0xFFC4B5FD)"))
        assertTrue(gl.contains("TierBadgeTone.CORE -> Color.White.copy(alpha = 0.08f)"))
    }

    @Test
    fun build_isV153WithPlayBilling830() {
        val gradle = File("build.gradle.kts").readText()
        val code = Regex("versionCode = (\\d+)").find(gradle)!!.groupValues[1].toInt()
        assertTrue("versionCode must be >= 11", code >= 11)
        assertTrue(gradle.contains("versionName = "))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(!manifest.contains("android.permission.CAMERA"))
        assertTrue(!manifest.contains("android.permission.READ_SMS"))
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
