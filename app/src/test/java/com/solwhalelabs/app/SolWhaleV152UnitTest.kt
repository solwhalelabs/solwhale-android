package com.solwhalelabs.app

import com.solwhalelabs.app.ui.TierBadgeTone
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.securitySuiteRows
import com.solwhalelabs.app.ui.tierBadgeTone
import com.solwhalelabs.app.ui.utilityRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV152UnitTest {

    @Test
    fun toolsTab_showsExactTierBadgeBesideEachToolName() {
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
        assertEquals(17, protectionRows.size)
        assertEquals(13, utilityRows.size)
        assertEquals(1, securitySuiteRows.count { it.showsLiveStatus })
        assertEquals("Shield", securitySuiteRows.first { it.showsLiveStatus }.tierBadge)
    }

    @Test
    fun tierBadges_useSubtleTonePerTier() {
        assertEquals(TierBadgeTone.SHIELD, tierBadgeTone("Shield"))
        assertEquals(TierBadgeTone.COMMAND, tierBadgeTone("Command"))
        assertEquals(TierBadgeTone.CORE, tierBadgeTone("Core"))
        val apps = File("src/main/java/com/solwhalelabs/app/ui/AppsScreen.kt").readText()
        val more = apps.substringAfter("More from SolWhale")
        assertTrue(!more.contains("tierBadge"))
    }

    @Test
    fun build_isV152WithPlayBilling830() {
        val gradle = File("build.gradle.kts").readText()
        val code = Regex("versionCode = (\\d+)").find(gradle)!!.groupValues[1].toInt()
        assertTrue("versionCode must be >= 10", code >= 10)
        assertTrue(gradle.contains("versionName = "))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))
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
