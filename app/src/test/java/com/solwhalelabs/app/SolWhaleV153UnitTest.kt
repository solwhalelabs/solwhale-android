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
        assertEquals(Color(0xFF1B82FF), ToolsPalette.ElectricBlue)
        assertEquals(Color(0xFF00BFA5), ToolsPalette.EmeraldTeal)
        assertEquals(Color(0xFF8B5CF6), ToolsPalette.PunchyViolet)
        assertEquals(Color(0xFFFF3B5C), ToolsPalette.CoralRed)
        assertEquals(Color(0xFFFF6B00), ToolsPalette.WarmOrange)
        assertEquals(Color(0xFFFFFFFF), ToolsPalette.White)
    }

    @Test
    fun toolsTab_mapsVividSolidTilesToEachTool() {
        assertEquals(
            mapOf(
                "Room Sweep" to ToolsPalette.ElectricBlue,
                "Phone Wiretap Check" to ToolsPalette.CoralRed,
                "Scam Shield" to ToolsPalette.WarmOrange,
                "Shadow Map" to ToolsPalette.EmeraldTeal,
                "PassGen" to ToolsPalette.PunchyViolet,
                "Photo Cleaner" to ToolsPalette.ElectricBlue,
            ),
            securitySuiteRows.associate { it.title to it.tileColor },
        )
        assertEquals(
            mapOf(
                "Room Sweep" to "Shield",
                "Phone Wiretap Check" to "Core",
                "Scam Shield" to "Shield",
                "Shadow Map" to "Command",
                "PassGen" to "Core",
                "Photo Cleaner" to "Core",
            ),
            securitySuiteRows.associate { it.title to it.tierBadge },
        )
        val apps = File("src/main/java/com/solwhalelabs/app/ui/AppsScreen.kt").readText()
        val nullSpy = apps.substringAfter("title = \"NullSpy\"").let { apps.substringBefore("title = \"NullSpy\"") }
        assertTrue(nullSpy.contains("tileColor = ToolsPalette.EmeraldTeal"))
        assertTrue(apps.contains("tileColor = ToolsPalette.XTile"))
        assertTrue(apps.contains("glyphColor = ToolsPalette.White"))
        assertTrue(apps.contains("tileCornerRadius = 12.dp"))
    }

    @Test
    fun tierBadges_areBrighterForShieldAndCommand() {
        val gl = File("src/main/java/com/solwhalelabs/app/ui/GroupedList.kt").readText()
        assertTrue(gl.contains("TierBadgeTone.SHIELD -> ToolsPalette.ElectricBlue.copy(alpha = 0.24f)"))
        assertTrue(gl.contains("TierBadgeTone.COMMAND -> ToolsPalette.PunchyViolet.copy(alpha = 0.24f)"))
        assertTrue(gl.contains("Color(0xFF7CC0FF)"))
        assertTrue(gl.contains("Color(0xFFC4B5FD)"))
        assertTrue(gl.contains("TierBadgeTone.CORE -> Color(0xFF23262F)"))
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
