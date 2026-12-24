package com.solwhalelabs.app

import com.solwhalelabs.app.data.ApiOutcome
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.InputGuard
import com.solwhalelabs.app.data.RiskLevel
import com.solwhalelabs.app.data.WifiChecklist
import com.solwhalelabs.app.data.WorkerParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolWhaleUnitTest {

    @Test
    fun sanitizeUrl_normalizesAndRejectsInvalid() {
        assertEquals("https://example.com", InputGuard.sanitizeUrl("example.com"))
        assertEquals("https://app.example.com/path", InputGuard.sanitizeUrl("https://app.example.com/path"))
        assertNull(InputGuard.sanitizeUrl(""))
        assertNull(InputGuard.sanitizeUrl("not a url"))
        assertNull(InputGuard.sanitizeUrl("localhost"))
    }

    @Test
    fun walletSecretGuard_rejectsSeedPhrasesAndPrivateKeysLocally() {
        val twelveWordSeed = "abandon ability able about above absent absorb abstract absurd abuse access accident"
        val twentyFourWordSeed = "$twelveWordSeed $twelveWordSeed"
        val evmPrivKeyHex = "a".repeat(64)
        val evmPrivKeyPrefixed = "0x" + "b".repeat(64)
        val solanaByteArray = "[" + List(64) { 12 }.joinToString(",") + "]"
        val base58Secret = "5".repeat(88)

        assertTrue(InputGuard.looksLikeWalletSecret(twelveWordSeed))
        assertTrue(InputGuard.looksLikeWalletSecret(twentyFourWordSeed))
        assertTrue(InputGuard.looksLikeWalletSecret(evmPrivKeyHex))
        assertTrue(InputGuard.looksLikeWalletSecret(evmPrivKeyPrefixed))
        assertTrue(InputGuard.looksLikeWalletSecret(solanaByteArray))
        assertTrue(InputGuard.looksLikeWalletSecret(base58Secret))
        assertTrue(InputGuard.looksLikeWalletSecret("xprv9s21ZrQH143K3QTDL4LXw2F7HEK3wJUD2nW2nRk4stbPy6cq3jPPqjiChkVvvNKmPGJxWUtg6LnF5kejMRNNU3TGtRBeJgk33yuGBxrMPHi"))

        // Valid wallet addresses must NOT be rejected as secrets
        assertFalse(InputGuard.looksLikeWalletSecret("0xd8dA6BF26964aF9D7eEd9e03E53415D37aA96045"))
        assertFalse(InputGuard.looksLikeWalletSecret("11111111111111111111111111111111"))
    }

    @Test
    fun walletAddressValidation_worksForSolanaAndEvm() {
        assertTrue(InputGuard.isValidEvmAddress("0xd8dA6BF26964aF9D7eEd9e03E53415D37aA96045"))
        assertFalse(InputGuard.isValidEvmAddress("0x1234"))
        assertTrue(InputGuard.isValidSolanaAddress("So11111111111111111111111111111111111111112"))
        assertFalse(InputGuard.isValidSolanaAddress("bad-addr"))
        assertEquals("ethereum", InputGuard.detectWalletChain("0xd8dA6BF26964aF9D7eEd9e03E53415D37aA96045"))
        assertEquals("solana", InputGuard.detectWalletChain("So11111111111111111111111111111111111111112"))
    }

    @Test
    fun githubRepoAndEmailValidation() {
        assertTrue(InputGuard.isValidGithubRepoUrl("https://github.com/solwhalelabs/solwhale-android"))
        assertFalse(InputGuard.isValidGithubRepoUrl("https://example.com/a/b"))
        assertTrue(InputGuard.isValidEmail("team@example.com"))
        assertFalse(InputGuard.isValidEmail("not-an-email"))
    }

    @Test
    fun parseWebsiteScan_scrubsHeaderJargonAndParsesChecks() {
        val raw = """
            {
              "url": "https://example.com",
              "finalUrl": "https://example.com/",
              "httpStatus": 200,
              "ttfbMs": 142,
              "counts": {"fail": 1, "warn": 1, "pass": 1},
              "checks": [
                {"id": "dmarc", "status": "fail", "title": "DMARC record missing", "detail": "Attackers can spoof invoices.", "fixHint": "Publish a DMARC reject policy."},
                {"id": "csp", "status": "warn", "title": "Missing headers for browser", "detail": "Security headers not set.", "fixHint": "Add browser protection."}
              ]
            }
        """.trimIndent()

        val outcome = WorkerParser.parseWebsiteScan(200, raw)
        assertTrue(outcome is ApiOutcome.Success)
        val res = (outcome as ApiOutcome.Success).result
        assertEquals(RiskLevel.HIGH, res.riskLevel)
        assertEquals("fake-invoice-lockdown-99", res.recommendedPlan?.id)
        val combinedText = res.items.joinToString(" ") { it.title + " " + it.detail }.lowercase()
        assertFalse(combinedText.contains("security headers"))
        assertFalse(combinedText.contains("missing headers"))
    }

    @Test
    fun parseAiAppAndStoreAndWalletAndPackageScans() {
        val aiRaw = """
            {"status":"ok","url":"https://demo.lovable.app","builder":"Lovable","checks":[{"id":"env","title":"Exposed .env file","severity":"critical","detail":"Secrets readable.","action":"Remove .env"}]}
        """.trimIndent()
        val aiOut = WorkerParser.parseAiAppScan(200, aiRaw) as ApiOutcome.Success
        assertEquals(RiskLevel.CRITICAL, aiOut.result.riskLevel)
        assertEquals("ai-app-lockdown-149", aiOut.result.recommendedPlan?.id)

        val storeRaw = """
            {"status":"ok","url":"https://shop.example.com","platform":"Shopify","checks":[{"id":"frame","title":"Checkout framing open","severity":"medium","detail":"Can be framed.","action":"Block framing"}]}
        """.trimIndent()
        val storeOut = WorkerParser.parseStoreScan(200, storeRaw) as ApiOutcome.Success
        assertEquals(RiskLevel.MEDIUM, storeOut.result.riskLevel)
        assertEquals("store-lockdown-149", storeOut.result.recommendedPlan?.id)

        val walletRaw = """
            {"status":"ok","chain":"solana","address":"So11111111111111111111111111111111111111112","riskLevel":"ok","flaggedCount":0,"checks":[{"id":"owner","severity":"ok","title":"System owned","detail":"Standard wallet."}],"revokeSteps":["Keep hardware backup."]}
        """.trimIndent()
        val walletOut = WorkerParser.parseWalletScan(200, walletRaw) as ApiOutcome.Success
        assertEquals(RiskLevel.CLEAR, walletOut.result.riskLevel)

        val pkgRaw = """
            {"status":"ok","source":"github.com/org/repo (main branch)","riskLevel":"high","dependenciesFound":12,"packagesChecked":10,"checks":[{"id":"postinstall","severity":"high","title":"Suspicious postinstall","detail":"Runs curl.","action":"Remove package."}],"fixSteps":["Use npm ci --ignore-scripts."]}
        """.trimIndent()
        val pkgOut = WorkerParser.parsePackageScan(200, pkgRaw) as ApiOutcome.Success
        assertEquals(RiskLevel.HIGH, pkgOut.result.riskLevel)
        assertEquals(1, pkgOut.result.items.size)
    }

    @Test
    fun parseBreachScan_failsClosedOn503NeverReportsClean() {
        val body503 = """{"status":"error","error":"Breach lookup is temporarily unavailable. Try again in a moment."}"""
        val out503 = WorkerParser.parseBreachScan("user@example.com", 503, body503)
        assertTrue(out503 is ApiOutcome.Failure)
        assertTrue((out503 as ApiOutcome.Failure).isTemporary)

        val bodyClean = """{"status":"clean","breached":false,"count":0,"partial":false,"sourcesChecked":["XposedOrNot"],"sourcesUnavailable":[]}"""
        val outClean = WorkerParser.parseBreachScan("user@example.com", 200, bodyClean)
        assertTrue(outClean is ApiOutcome.Success)
        assertEquals(RiskLevel.CLEAR, (outClean as ApiOutcome.Success).result.riskLevel)

        val bodyHit = """{"status":"breached","breached":true,"count":2,"breaches":[{"name":"ExampleLeak","date":"2024","dataClasses":["Emails","Passwords"]}],"sourcesChecked":["XposedOrNot"],"sourcesUnavailable":[]}"""
        val outHit = WorkerParser.parseBreachScan("user@example.com", 200, bodyHit)
        assertTrue(outHit is ApiOutcome.Success)
        assertEquals(RiskLevel.HIGH, (outHit as ApiOutcome.Success).result.riskLevel)
    }

    @Test
    fun wifiChecklist_evaluatesExposuresAccurately() {
        val clean = WifiChecklist.evaluate(emptySet())
        assertEquals(RiskLevel.CLEAR, clean.riskLevel)

        val critical = WifiChecklist.evaluate(setOf("camera_rtsp", "default_creds"))
        assertEquals(RiskLevel.CRITICAL, critical.riskLevel)
        assertEquals(2, critical.nextSteps.size)
    }

    @Test
    fun allEightGumroadPlanUrlsMatchExactly() {
        val expected = setOf(
            "https://solwhalelabs.gumroad.com/l/website-watchdog-19",
            "https://solwhalelabs.gumroad.com/l/agency-scanner-99",
            "https://solwhalelabs.gumroad.com/l/ai-app-watch-49",
            "https://solwhalelabs.gumroad.com/l/store-skimmer-watch-99",
            "https://solwhalelabs.gumroad.com/l/ai-app-lockdown-149",
            "https://solwhalelabs.gumroad.com/l/store-lockdown-149",
            "https://solwhalelabs.gumroad.com/l/fake-invoice-lockdown-99",
            "https://solwhalelabs.gumroad.com/l/ddos-bot-lockdown-249",
        )
        assertEquals(8, Catalog.allPlans.size)
        assertEquals(expected, Catalog.allPlans.map { it.checkoutUrl }.toSet())
        assertNotNull(Catalog.planById("ddos-bot-lockdown-249"))
    }

    @Test
    fun uiStringsContainZeroBannedWords() {
        val corpus = buildString {
            CheckType.entries.forEach {
                appendLine(it.pillLabel)
                appendLine(it.title)
                appendLine(it.subtitle)
                appendLine(it.placeholder)
                appendLine(it.buttonLabel)
            }
            Catalog.allPlans.forEach {
                appendLine(it.title)
                appendLine(it.priceLabel)
                appendLine(it.summary)
            }
            WifiChecklist.questions.forEach {
                appendLine(it.title)
                appendLine(it.prompt)
                appendLine(it.detail)
                appendLine(it.action)
            }
            appendLine(Catalog.FOOTER_TEXT)
        }.lowercase()

        val banned = listOf(
            "\\bvip\\b",
            "\\bfree\\b",
            "\\bsafe\\b",
            "\\bsafety\\b",
            "\\baudits?\\b",
            "\\bfindings?\\b",
            "\\bguaranteed?\\b",
            "risk-free",
            "\\bverified\\b",
            "\\bscore\\b",
            "\\breliab\\w*",
            "\\bpublic(ly)?\\b",
            "\\bbeta\\b",
            "\\bv2\\b",
            "ai agents",
            "\\bexclusive\\b",
            "\\binternal\\b",
            "\\bexpert\\b",
            "\\bspecialist\\b",
            "coming soon",
            "\\bsignals\\b",
            "\\busually\\b",
            "not financial advice",
            "security headers",
            "missing headers",
        )
        for (pattern in banned) {
            assertFalse(
                "Banned pattern matched in UI corpus: $pattern",
                Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(corpus),
            )
        }
    }
}
