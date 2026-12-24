package com.solwhalelabs.app

import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.data.PlansCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV151UnitTest {

    @Test
    fun carousel_hasThreeCardsWithCommandMostPopularInCentre() {
        val cards = PlansCatalog.carouselCards
        assertEquals(3, cards.size)
        assertEquals(listOf("Shield", "Command", "Apex"), cards.map { it.name })
        assertEquals(listOf(PlanTier.SHIELD, PlanTier.COMMAND, PlanTier.APEX), cards.map { it.tier })
        assertEquals(1, PlansCatalog.INITIAL_PAGE)
        assertTrue(cards[PlansCatalog.INITIAL_PAGE].mostPopular)
        assertEquals(1, cards.count { it.mostPopular })
        assertEquals("Most popular", PlansCatalog.MOST_POPULAR_LABEL)
    }

    @Test
    fun carousel_cardsHaveExactBulletsCtasAndPlayProducts() {
        val (shield, command, apex) = PlansCatalog.carouselCards
        assertEquals(listOf("Live Scam Shield for incoming SMS & WhatsApp", "Room Sweep hidden camera & magnetic sensor scans", "Wi-Fi Radar & router hardening checks", "Personal breach & leaked-password alerts", "Unlimited Phone Wiretap & fake-email checks"), shield.bullets)
        assertEquals(listOf("Everything in Shield", "Continuous Shadow Map watch (up to 5 domains)", "Fake invoice & email spoofing alerts", "Exposed login, API & store checkout monitoring", "Monthly plain-English exposure report", "Priority support when an alert fires"), command.bullets)
        assertEquals(listOf("Everything in Command", "Unlimited domains, subdomains & cloud endpoints", "Lookalike domain & brand impersonation alerts", "Weekly security reports", "Priority spoofed-site & scam takedown help", "Direct lockdown guidance on new exposures"), apex.bullets)
        assertEquals(listOf("Get Shield", "Get Command", "Get Apex"), PlansCatalog.carouselCards.map { it.ctaLabel })
        assertEquals(listOf(5, 6, 6), PlansCatalog.carouselCards.map { it.bullets.size })
        assertEquals(
            listOf(BillingProducts.SHIELD_MONTHLY, BillingProducts.COMMAND_MONTHLY, BillingProducts.APEX_MONTHLY),
            PlansCatalog.carouselCards.map { it.productId },
        )
        assertEquals(listOf("$4.99/mo", "$9.99/mo", "$19.99/mo"), PlansCatalog.carouselCards.map { it.fallbackPrice })
        assertEquals("Billed via Google Play · Cancel any time", PlansCatalog.BILLING_CAPTION)
        assertEquals("Get Shield", PlansCatalog.UPGRADE_SHEET_CTA)
    }

    @Test
    fun upgradeSheet_usesShortGetShieldCta() {
        val sheet = File("src/main/java/com/solwhalelabs/app/ui/UpgradeBottomSheet.kt").readText()
        assertTrue(sheet.contains("UPGRADE_SHEET_CTA"))
        assertFalse(sheet.contains("Subscribe with Google Play"))
    }

    @Test
    fun build_usesPlayBillingLibrary8OrNewer() {
        val gradle = File("build.gradle.kts").readText()
        val m = Regex("com\\.android\\.billingclient:billing(?:-ktx)?:(\\d+)\\.(\\d+)\\.(\\d+)").find(gradle)
        assertTrue("billing-ktx dependency missing", m != null)
        assertTrue("Play Billing must be >= 8.0.0", m!!.groupValues[1].toInt() >= 8)
        val code = Regex("versionCode = (\\d+)").find(gradle)!!.groupValues[1].toInt()
        assertTrue("versionCode must be >= 9", code >= 9)
        assertTrue(gradle.contains("versionName = "))
    }

    @Test
    fun mainSources_containZeroExternalCheckoutUrlsAndZeroBannedWords() {
        val banned = listOf(
            "\\bvip\\b", "\\bfree\\b", "\\baudits?\\b", "\\bguarantee", "\\bsafe\\b", "\\bsafety\\b",
            "\\bverified\\b", "\\bbeta\\b", "\\bexclusive\\b", "\\bpublic(ly)?\\b", "\\bscores?\\b",
            "\\bfindings?\\b", "\\busually\\b", "\\bsignals\\b", "\\breliab", "\\binternal\\b",
            "\\bexpert\\b", "\\bspecialist\\b",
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
