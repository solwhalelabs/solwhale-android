package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.tools.emailcheck.EmailCheckLevel
import com.solwhalelabs.app.tools.emailcheck.FakeEmailEngine
import com.solwhalelabs.app.tools.health.DeviceHealthEngine
import com.solwhalelabs.app.tools.health.DeviceHealthInput
import com.solwhalelabs.app.tools.health.HealthStatus
import com.solwhalelabs.app.tools.pwleak.PasswordLeakEngine
import com.solwhalelabs.app.ui.StatusTone
import com.solwhalelabs.app.ui.securitySuiteRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SolWhaleV13UnitTest {

    @Test
    fun passwordLeak_sha1PrefixAndSuffixSplit() {
        val sha1 = PasswordLeakEngine.sha1Hex("password")
        assertEquals("5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8", sha1)
        val (prefix, suffix) = PasswordLeakEngine.splitHash(sha1)
        assertEquals("5BAA6", prefix)
        assertEquals(35, suffix.length)
        assertEquals(PasswordLeakEngine.ENDPOINT + prefix, "https://api.pwnedpasswords.com/range/5BAA6")
    }

    @Test
    fun passwordLeak_parsesRangeResponseAndIgnoresPadding() {
        val body = "0018A45C4D1DEF81644B54AB7F969B88D65:1\r\n1E4C9B93F3F0682250B6CF8331B7EE68FD8:9659365\r\nABCDEF0000000000000000000000000000:0\r\n"
        assertEquals(9659365L, PasswordLeakEngine.parseRangeResponse(body, "1e4c9b93f3f0682250b6cf8331b7ee68fd8"))
        assertEquals(0L, PasswordLeakEngine.parseRangeResponse(body, "ABCDEF0000000000000000000000000000"))
        assertEquals(0L, PasswordLeakEngine.parseRangeResponse(body, "FFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFFF"))
        val leaked = PasswordLeakEngine.buildResult(9659365L)
        assertTrue(leaked.leaked)
        assertTrue(leaked.headline.contains("9,659,365"))
        assertTrue(leaked.advice.isNotEmpty())
        val clean = PasswordLeakEngine.buildResult(0L)
        assertFalse(clean.leaked)
        assertEquals("Not found in known leak lists.", clean.headline)
    }

    @Test
    fun fakeEmail_normalisesDomainsAndDetectsHeaders() {
        assertEquals("example.com", FakeEmailEngine.normaliseDomain(" Billing@Example.com "))
        assertEquals("example.co.uk", FakeEmailEngine.normaliseDomain("https://www.example.co.uk/path"))
        assertNull(FakeEmailEngine.normaliseDomain("not a domain"))
        assertNull(FakeEmailEngine.normaliseDomain("localhost"))
        assertTrue(FakeEmailEngine.looksLikeHeaders("From: a@example.com\nSubject: Hi"))
        assertFalse(FakeEmailEngine.looksLikeHeaders("example.com"))
    }

    @Test
    fun fakeEmail_parsesDohAndAssessesSpfDmarc() {
        val body = """{"Status":0,"Answer":[{"name":"example.com","type":16,"TTL":300,"data":"\"v=spf1 include:_spf.example.net -all\""},{"name":"example.com","type":1,"data":"1.2.3.4"}]}"""
        val txt = FakeEmailEngine.parseDohTxt(body)
        assertEquals(1, txt.size)
        assertEquals("v=spf1 include:_spf.example.net -all", txt[0])

        val good = FakeEmailEngine.evaluateDomain("example.com", txt, listOf("v=DMARC1; p=reject; rua=mailto:d@example.com"))
        assertEquals(EmailCheckLevel.NO_RED_FLAGS, good.level)
        assertEquals("reject", FakeEmailEngine.assessDmarc(listOf("v=DMARC1; p=reject")).policy)

        val gaps = FakeEmailEngine.evaluateDomain("example.com", emptyList(), emptyList())
        assertEquals(EmailCheckLevel.CAUTION, gaps.level)
        assertEquals(2, gaps.indicators.size)

        val open = FakeEmailEngine.evaluateDomain("example.com", listOf("v=spf1 +all"), listOf("v=DMARC1; p=none"))
        assertEquals(EmailCheckLevel.HIGH, open.level)
    }

    @Test
    fun fakeEmail_headerAnalysisFlagsMismatchAndAuthFailures() {
        val spoofed = listOf(
            "Return-Path: <bounce@example.net>",
            "Authentication-Results: mx.example.org; spf=fail smtp.mailfrom=example.net; dkim=fail; dmarc=fail",
            "From: \"Accounts\" <billing@example.com>",
            "Reply-To: attacker@example.org",
            "Subject: Invoice overdue",
        ).joinToString("\r\n")
        val r = FakeEmailEngine.analyseHeaders(spoofed)
        assertEquals("example.com", r.target)
        assertEquals(EmailCheckLevel.HIGH, r.level)
        assertTrue(r.indicators.any { it.title == "Reply-To differs from From" })
        assertTrue(r.indicators.any { it.title.startsWith("SPF check") })
        assertTrue(r.indicators.any { it.title.startsWith("DMARC check") })
        assertTrue(r.indicators.any { it.title == "No DKIM signature" })

        val clean = listOf(
            "Return-Path: <bounce@example.com>",
            "Authentication-Results: mx.example.org; spf=pass; dkim=pass; dmarc=pass",
            "DKIM-Signature: v=1; a=rsa-sha256; d=example.com;",
            "From: Team <hello@example.com>",
            "Subject: Hello",
        ).joinToString("\n")
        assertEquals(EmailCheckLevel.NO_RED_FLAGS, FakeEmailEngine.analyseHeaders(clean).level)

        val folded = "From: Team\n <hello@example.com>\nSubject: x"
        assertEquals("example.com", FakeEmailEngine.domainOfAddress(FakeEmailEngine.unfoldHeaders(folded).first { it.first == "from" }.second))
    }

    @Test
    fun deviceHealth_evaluatesPatchLockDeveloperAndAdb() {
        val today = LocalDate.of(2026, 12, 24)
        assertEquals(23L, DeviceHealthEngine.patchAgeDays("2026-12-01", today))
        assertNull(DeviceHealthEngine.patchAgeDays(null, today))

        val good = DeviceHealthEngine.evaluate(
            DeviceHealthInput("2026-12-01", true, 0, 0, "15", 35, today),
        )
        assertEquals(5, good.size)
        assertEquals(0, DeviceHealthEngine.actionCount(good))

        val risky = DeviceHealthEngine.evaluate(
            DeviceHealthInput("2025-01-01", false, 1, 1, "11", 30, today),
        )
        assertEquals(5, DeviceHealthEngine.actionCount(risky))
        assertTrue(risky.all { it.status == HealthStatus.ACTION })

        val unknown = DeviceHealthEngine.evaluate(
            DeviceHealthInput(null, null, null, null, null, 34, today),
        )
        assertEquals(0, DeviceHealthEngine.actionCount(unknown))
        assertEquals(4, unknown.count { it.status == HealthStatus.UNKNOWN })
    }

    @Test
    fun toolsTab_suiteRowsMatchSpecAndDirectory() {
        assertEquals(
            listOf("Room Sweep", "Phone Wiretap Check", "Scam Shield", "Shadow Map", "Leak Watch", "Data-Broker Takedown", "Panic Wipe", "Stalker Tracker Sweep", "Evil-Twin Wi-Fi Trap", "Mic & Camera Tripwire", "Device Shield", "USB & Drive Scanner", "USB Juice-Jacking Guard", "Fake-Vault Intruder Log", "Ghost Radar", "Spoof-a-CEO Simulator", "Live Leak X-Ray", "PassGen Vault", "2FA Authenticator", "App Permission Spy", "Link Unshortener", "Photo Cleaner", "Hacker's-Eye Dossier", "Canary Trap Link", "Disguise Mode", "Email Tag & Domain Aliases", "Wallet Drainer Simulator", "Secret Dead-Drop", "Username Ghost Hunter", "Photo GPS X-Ray"),
            securitySuiteRows.map { it.title },
        )
        securitySuiteRows.forEach { row ->
            val words = row.subtitle.split(" ").size
            val maxWords = 9
            assertTrue("subtitle word count for ${row.title}: $words", words in 3..maxWords)
            assertTrue(ToolDirectory.byId(row.toolId) != null)
        }
        assertTrue(securitySuiteRows.first { it.toolId == "scam-scanner" }.showsLiveStatus)
        assertEquals(1, securitySuiteRows.count { it.showsLiveStatus })
        assertEquals(ToolTarget.NativeTool(NativeToolKind.PASSWORD_LEAK), ToolDirectory.byId("password-leak-check")?.target)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.FAKE_EMAIL), ToolDirectory.byId("fake-email-check")?.target)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.DEVICE_HEALTH), ToolDirectory.byId("device-health-check")?.target)
        assertTrue("password-leak-check" in ToolDirectory.search("password leak").map { it.id })
        assertTrue("fake-email-check" in ToolDirectory.search("spoofed").map { it.id })
        assertTrue("device-health-check" in ToolDirectory.search("usb debugging").map { it.id })
    }

    @Test
    fun v13CopyContainsZeroBannedWords() {
        val today = LocalDate.of(2026, 12, 24)
        val corpus = buildString {
            securitySuiteRows.forEach { appendLine(it.title); appendLine(it.subtitle) }
            ToolDirectory.entries.forEach { appendLine(it.title); appendLine(it.subtitle) }
            listOf(0L, 1L, 42L).forEach { c ->
                val r = PasswordLeakEngine.buildResult(c)
                appendLine(r.headline); r.advice.forEach { appendLine(it) }
            }
            listOf(
                FakeEmailEngine.evaluateDomain("example.com", emptyList(), emptyList()),
                FakeEmailEngine.evaluateDomain("example.com", listOf("v=spf1 +all"), listOf("v=DMARC1; p=reject")),
                FakeEmailEngine.analyseHeaders("From: a@example.com"),
            ).forEach { r ->
                appendLine(r.headline); r.facts.forEach { appendLine(it.second) }
                r.indicators.forEach { appendLine(it.title); appendLine(it.detail) }
            }
            DeviceHealthEngine.evaluate(DeviceHealthInput("2024-01-01", false, 1, 1, "11", 30, today)).forEach {
                appendLine(it.title); appendLine(it.detail)
            }
        }
        val banned = listOf(
            "\\bvip\\b", "\\bfree\\b", "\\bsafe\\b", "\\bsafety\\b", "\\baudits?\\b",
            "\\bfindings?\\b", "\\bguaranteed?\\b", "risk-free", "\\bverified\\b", "\\bscore\\b",
            "\\breliab\\w*", "\\bpublic(ly)?\\b", "\\bprivate\\b", "\\bbeta\\b", "\\bv2\\b",
            "ai agents", "\\bexclusive\\b", "\\binternal\\b", "\\bexpert\\b", "\\bspecialist\\b",
            "coming soon", "\\bsignals\\b", "\\busually\\b", "not financial advice", "security headers",
        )
        for (pattern in banned) {
            assertFalse("Banned pattern matched: $pattern", Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(corpus))
        }
    }
}
