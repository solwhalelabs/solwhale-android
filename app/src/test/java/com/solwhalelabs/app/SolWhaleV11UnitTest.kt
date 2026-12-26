package com.solwhalelabs.app

import com.solwhalelabs.app.data.DomainDetector
import com.solwhalelabs.app.data.RecentChecks
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
import com.solwhalelabs.app.data.ShareText
import com.solwhalelabs.app.data.ToolCategory
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolWhaleV11UnitTest {

    private fun ids(query: String): List<String> = ToolDirectory.search(query).map { it.id }

    @Test
    fun directory_hasAllEighteenToolsWithAntiHackingSubtitles() {
        assertEquals(47, ToolDirectory.entries.size)
        assertEquals(47, ToolDirectory.entries.map { it.id }.toSet().size)
        ToolDirectory.entries.forEach {
            assertTrue(it.title.isNotBlank())
            assertTrue(it.subtitle.isNotBlank())
            assertTrue(it.categories.isNotEmpty())
        }
    }

    @Test
    fun search_plainEnglishKeywordsFindTheRightTools() {
        assertTrue("hack", "website-hack-check" in ids("hack"))
        assertTrue("hack -> nullspy", "nullspy" in ids("hack"))
        assertTrue("wifi", "wifi-router-check" in ids("wifi"))
        assertTrue("wifi radar", "wifi-radar" in ids("wifi"))
        assertTrue("shopify", ids("shopify").contains("store-hack-check"))
        assertEquals("store-hack-check", ids("shopify").first())
        assertEquals("wallet-drainer-check", ids("wallet").first())
        assertTrue("password -> passgen", "passgen" in ids("password"))
        assertTrue("password -> breach", "breach-check" in ids("password"))
        assertTrue("spyware", "nullspy" in ids("spyware"))
        assertEquals("breach-check", ids("breach").first())
        assertEquals("ddos-bot-lockdown", ids("ddos").first())
        assertEquals("package-check", ids("npm").first())
        assertEquals("ai-app-check", ids("ai app").first())
        assertEquals("ai-app-check", ids("lovable").first())
        assertEquals("ai-app-check", ids("bolt").first())
        assertEquals("ai-app-check", ids("cursor").first())
        assertEquals("fake-invoice-spoofing", ids("invoice").first())
        assertTrue("spoof", "fake-invoice-spoofing" in ids("spoof"))
        assertEquals("website-watchdog", ids("watchdog").first())
        assertEquals("agency-scanner", ids("agency").first())
        assertTrue("camera", "wifi-router-check" in ids("camera"))
        assertTrue("hijack", "website-hack-check" in ids("hijack"))
        assertTrue("email", "breach-check" in ids("email"))
        assertTrue("skimmer", "store-hack-check" in ids("skimmer"))
        assertTrue("phone", "nullspy" in ids("phone"))
        assertTrue("drainer", "wallet-drainer-check" in ids("drainer"))
        assertTrue("crypto", "wallet-drainer-check" in ids("crypto"))
        assertTrue("bot", "ddos-bot-lockdown" in ids("bot"))
        assertTrue("package", "package-check" in ids("package"))
        assertTrue("router", "wifi-router-check" in ids("router"))
        assertTrue("leak", "breach-check" in ids("leak"))
        assertTrue("case-insensitive", "wifi-router-check" in ids("WI-FI"))
        assertTrue("partial prefix", "store-hack-check" in ids("shop"))
    }

    @Test
    fun search_blankReturnsAllAndUnknownReturnsEmpty() {
        assertEquals(47, ToolDirectory.search("").size)
        assertEquals(47, ToolDirectory.search("   ").size)
        assertTrue(ToolDirectory.search("zzqxv").isEmpty())
    }

    @Test
    fun categoryFiltering_returnsOnlyToolsInThatCategory() {
        assertEquals(47, ToolDirectory.inCategory(ToolCategory.ALL).size)
        val crypto = ToolDirectory.inCategory(ToolCategory.CRYPTO).map { it.id }
        assertEquals(listOf("wallet-drainer-check", "totp-auth", "drainer-sim"), crypto)
        val apps = ToolDirectory.inCategory(ToolCategory.APPS).map { it.id }
        assertEquals(setOf("nullspy", "passgen", "wifi-radar", "scam-scanner", "qr-detonator", "exif-stripper", "password-leak-check", "device-health-check", "room-sweep", "wiretap-check", "device-shield", "usb-drive-scanner"), apps.toSet())
        val personal = ToolDirectory.inCategory(ToolCategory.PERSONAL).map { it.id }
        assertTrue(personal.containsAll(listOf("nullspy", "wifi-router-check", "breach-check")))
        assertFalse(personal.contains("agency-scanner"))
        val business = ToolDirectory.inCategory(ToolCategory.BUSINESS).map { it.id }
        assertTrue(business.containsAll(listOf("store-hack-check", "fake-invoice-spoofing", "agency-scanner")))
        ToolCategory.entries.filter { it != ToolCategory.ALL }.forEach { cat ->
            assertTrue("category $cat should not be empty", ToolDirectory.inCategory(cat).isNotEmpty())
        }
        assertEquals(listOf("wallet-drainer-check", "drainer-sim"), ToolDirectory.search("wallet", ToolCategory.CRYPTO).map { it.id })
        assertTrue(ToolDirectory.search("wallet", ToolCategory.APPS).isEmpty())
    }

    @Test
    fun domainDetection_acceptsDomainsAndUrls() {
        assertEquals("example.com", DomainDetector.normaliseDomain("example.com"))
        assertEquals("myshop.co.uk", DomainDetector.normaliseDomain("https://myshop.co.uk/path"))
        assertEquals("myshop.co.uk", DomainDetector.normaliseDomain("  HTTPS://WWW.MyShop.co.uk/path?q=1#x "))
        assertEquals("acme-payments.com", DomainDetector.normaliseDomain("http://acme-payments.com:8080/login"))
        assertEquals("your-app.lovable.app", DomainDetector.normaliseDomain("your-app.lovable.app"))
        assertTrue(DomainDetector.looksLikeDomain("sub.domain.example.io"))
    }

    @Test
    fun domainDetection_rejectsKeywordsEmailsAndJunk() {
        listOf(
            "hack", "wifi", "ai app", "shopify store", "password", "", "   ",
            "me@example.com", "user@site.co.uk", "localhost", "-bad.com", "bad-.com",
            "example.c", "ftp://example.com", "192.168.1", "example..com", ".com",
        ).forEach { input ->
            assertNull("should not be a domain: '$input'", DomainDetector.normaliseDomain(input))
        }
    }

    @Test
    fun recentChecks_dedupeMoveToTopAndLimit() {
        var list = emptyList<RecentCheck>()
        list = RecentChecks.add(list, RecentCheck("website", "example.com"))
        list = RecentChecks.add(list, RecentCheck("website", "shop.co.uk"))
        list = RecentChecks.add(list, RecentCheck("breach", "me@example.com"))
        assertEquals(listOf("me@example.com", "shop.co.uk", "example.com"), list.map { it.target })

        // duplicate (case-insensitive) moves to the top without growing the list
        list = RecentChecks.add(list, RecentCheck("website", "EXAMPLE.com"))
        assertEquals(3, list.size)
        assertEquals("EXAMPLE.com", list.first().target)

        // same target under a different check is kept separately
        list = RecentChecks.add(list, RecentCheck("store", "example.com"))
        assertEquals(4, list.size)

        // blank targets are ignored
        assertEquals(list, RecentChecks.add(list, RecentCheck("website", "   ")))

        for (i in 1..12) list = RecentChecks.add(list, RecentCheck("website", "site$i.com"))
        assertEquals(RecentChecks.LIMIT, list.size)
        assertEquals("site12.com", list.first().target)
        assertEquals(3, RecentChecks.add(list, RecentCheck("website", "x.com"), limit = 3).size)
    }

    @Test
    fun recentChecks_encodeDecodeRoundTrip() {
        val entry = RecentCheck("website", "example.com")
        assertEquals(entry, RecentChecks.decode(entry.encode()))
        assertNull(RecentChecks.decode("garbage"))
        val all = listOf(entry, RecentCheck("breach", "me@example.com"))
        assertEquals(all, RecentChecks.decodeAll(all.map { it.encode() }))
    }

    @Test
    fun checksRunCounter_incrementsAndLabels() {
        assertEquals(1, RecentChecks.incrementCounter(0))
        assertEquals(4, RecentChecks.incrementCounter(3))
        assertEquals(1, RecentChecks.incrementCounter(-5))
        assertEquals("", RecentChecks.counterLabel(0))
        assertEquals("1 check run", RecentChecks.counterLabel(1))
        assertEquals("7 checks run", RecentChecks.counterLabel(7))
    }

    @Test
    fun shareText_includesTitleUrlAndHandle() {
        assertEquals(
            "Breach Check\nhttps://solwhalelabs.com/breach-check/\n@solwhalelabs",
            ShareText.build("Breach Check", "https://solwhalelabs.com/breach-check/"),
        )
        assertEquals("SolWhale\n@solwhalelabs", ShareText.build("  ", null))
        assertEquals("Store Hack Check\n@solwhalelabs", ShareText.build("Store Hack Check", " "))
        val result = ShareText.buildResult("Website & Email Hack Check", "example.com", "No takeover exposure found")
        assertTrue(result.startsWith("Website & Email Hack Check\nexample.com"))
        assertTrue(result.endsWith("@solwhalelabs"))
        assertTrue(result.contains("https://solwhalelabs.com/"))
        assertEquals("https://x.com/solwhalelabs", ShareText.X_URL)
    }

    @Test
    fun placeholderHints_rotateThroughFourCleanPrompts() {
        assertEquals(4, ToolDirectory.placeholderHints.size)
        assertTrue(ToolDirectory.placeholderHints.first().startsWith("Search a tool or website"))
        assertTrue(ToolDirectory.placeholderHints.any { it.contains("online store") })
        assertTrue(ToolDirectory.placeholderHints.any { it.contains("Wi-Fi router") })
        assertTrue(ToolDirectory.placeholderHints.any { it.contains("email leaked") })
    }

    @Test
    fun suiteAppTargets_pointAtCorrectPackages() {
        val packages = ToolDirectory.entries.mapNotNull { (it.target as? ToolTarget.AndroidApp)?.packageName }
        assertEquals(
            setOf("com.solwhalelabs.phonescanner"),
            packages.toSet(),
        )
    }

    @Test
    fun v11StringsContainZeroBannedWords() {
        val corpus = buildString {
            ToolDirectory.entries.forEach {
                appendLine(it.title)
                appendLine(it.subtitle)
                appendLine(it.keywords.joinToString(" "))
            }
            ToolDirectory.placeholderHints.forEach { appendLine(it) }
            ToolCategory.entries.forEach { appendLine(it.label) }
            appendLine(ShareText.build("SolWhale", "https://solwhalelabs.com/"))
            appendLine(RecentChecks.counterLabel(3))
        }
        val banned = listOf(
            "\\bvip\\b", "\\bfree\\b", "\\bsafe\\b", "\\bsafety\\b", "\\baudits?\\b",
            "\\bfindings?\\b", "\\bguaranteed?\\b", "risk-free", "\\bverified\\b", "\\bscore\\b",
            "\\breliab\\w*", "\\bpublic(ly)?\\b", "\\bprivate\\b", "\\bbeta\\b", "\\bv2\\b",
            "ai agents", "\\bexclusive\\b", "\\binternal\\b", "\\bexpert\\b", "\\bspecialist\\b",
            "coming soon", "\\bsignals\\b", "\\busually\\b", "not financial advice", "security headers",
        )
        for (pattern in banned) {
            assertFalse(
                "Banned pattern matched in v1.1 corpus: $pattern",
                Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(corpus),
            )
        }
    }
}
