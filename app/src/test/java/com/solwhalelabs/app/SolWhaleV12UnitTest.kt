package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolCategory
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.tools.exif.ExifStripperEngine
import com.solwhalelabs.app.tools.passgen.EntropyMath
import com.solwhalelabs.app.tools.passgen.PassphraseGenerator
import com.solwhalelabs.app.tools.passgen.PassphraseOptions
import com.solwhalelabs.app.tools.passgen.Separator
import com.solwhalelabs.app.tools.passgen.PasswordGenerator
import com.solwhalelabs.app.tools.passgen.PasswordOptions
import com.solwhalelabs.app.tools.passgen.TokenGenerator
import com.solwhalelabs.app.tools.passgen.TokenKind
import com.solwhalelabs.app.tools.qr.PayloadType
import com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine
import com.solwhalelabs.app.tools.scam.ScamScannerEngine
import com.solwhalelabs.app.tools.scam.ScamVerdict
import com.solwhalelabs.app.tools.wifiradar.LanValidator
import com.solwhalelabs.app.tools.wifiradar.OuiVendorDb
import com.solwhalelabs.app.tools.wifiradar.PortRiskCatalog
import com.solwhalelabs.app.tools.wifiradar.RiskSeverity
import com.solwhalelabs.app.tools.wifiradar.SsdpParser
import com.solwhalelabs.app.tools.wifiradar.WifiDefenceEvaluator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV12UnitTest {

    // ─── PassGen tests ──────────────────────────────────────────────────────────

    @Test
    fun passgen_passwordGeneratorHonoursLengthAndCharSets() {
        val opts = PasswordOptions(length = 24, uppercase = true, lowercase = true, digits = true, symbols = true, excludeAmbiguous = true)
        val pw = PasswordGenerator().generate(opts)
        assertEquals(24, pw.length)
        assertFalse(pw.any { it in "0O1lI" })
        assertTrue(PasswordGenerator.entropyBits(opts) > 100.0)
    }

    @Test
    fun passgen_wordlistAssetHas2048UniqueWordsAndGeneratesPassphrase() {
        val asset = File("src/main/assets/wordlist.txt")
        assertTrue("wordlist.txt asset must exist", asset.exists())
        val words = PassphraseGenerator.parseWordlist(asset.readText())
        assertEquals(2048, words.size)
        val pg = PassphraseGenerator(words)
        val phrase = pg.generate(PassphraseOptions(wordCount = 5, separator = Separator.HYPHEN, capitalise = true, appendDigit = true))
        val parts = phrase.split("-")
        assertEquals(6, parts.size)
        assertTrue(parts.first().first().isUpperCase())
        assertTrue(pg.entropyBits(PassphraseOptions(wordCount = 5)) >= 55.0)
    }

    @Test
    fun passgen_tokenGeneratorFormatsAndEntropy() {
        val hex256 = TokenGenerator().generate(TokenKind.HEX_256)
        assertEquals(64, hex256.length)
        assertTrue(hex256.all { it in "0123456789abcdef" })
        val hex512 = TokenGenerator().generate(TokenKind.HEX_512)
        assertEquals(128, hex512.length)
        val b64 = TokenGenerator().generate(TokenKind.BASE64URL)
        assertEquals(43, b64.length)
        val uuid = TokenGenerator().generate(TokenKind.UUID_V4)
        assertEquals(36, uuid.length)
        assertEquals('4', uuid[14])
        val pin = TokenGenerator().generate(TokenKind.PIN, pinDigits = 8)
        assertEquals(8, pin.length)
        assertTrue(pin.all { it.isDigit() })
        assertTrue(EntropyMath.formatBits(128.0).contains("128.0"))
        assertTrue(EntropyMath.crackTime(128.0).isNotBlank())
    }

    // ─── Wi-Fi Radar tests ──────────────────────────────────────────────────────

    @Test
    fun wifiRadar_rfc1918ValidationAndCidrGeneration() {
        assertTrue(LanValidator.isRfc1918LanIp("192.168.1.1"))
        assertTrue(LanValidator.isRfc1918LanIp("10.0.0.42"))
        assertTrue(LanValidator.isRfc1918LanIp("172.16.5.9"))
        assertFalse(LanValidator.isRfc1918LanIp("8.8.8.8"))
        assertFalse(LanValidator.isRfc1918LanIp("172.32.0.1"))
        assertFalse(LanValidator.isRfc1918LanIp("127.0.0.1"))
        assertFalse(LanValidator.isRfc1918LanIp("not-an-ip"))

        val hosts = LanValidator.generateSlash24Hosts("192.168.1.44")
        assertEquals(254, hosts.size)
        assertEquals("192.168.1.1", hosts.first())
        assertEquals("192.168.1.254", hosts.last())
    }

    @Test
    fun wifiRadar_ouiVendorLookupAndSsdpParser() {
        assertNotNull(OuiVendorDb.lookup("B8:27:EB:11:22:33"))
        assertNull(OuiVendorDb.lookup("00:00:00:00:00:00"))

        val ssdp = """
            HTTP/1.1 200 OK
            LOCATION: http://192.168.1.1:1900/rootDesc.xml
            SERVER: Linux/3.14 UPnP/1.0 TP-Link/1.0
            ST: upnp:rootdevice
        """.trimIndent()
        val parsed = SsdpParser.parseResponse(ssdp)
        assertNotNull(parsed)
        assertTrue(parsed!!.summaryBanner!!.contains("TP-Link", ignoreCase = true))
        assertTrue(PortRiskCatalog.RISKY_PORTS.any { it.port == 23 }) // Telnet
        assertTrue(PortRiskCatalog.RISKY_PORTS.any { it.port == 554 }) // RTSP
    }

    @Test
    fun wifiRadar_defenceEvaluatorCoversOpenAndEncryptedWifi() {
        val openEval = WifiDefenceEvaluator.evaluateSecurity(0, true)
        assertEquals(RiskSeverity.CRITICAL, openEval.severity)
        val dnsEval = WifiDefenceEvaluator.evaluateDnsAndPortal(listOf("1.1.1.1"), "192.168.1.1", false, true)
        assertNotNull(dnsEval.headline)
        assertTrue(WifiDefenceEvaluator.HARDENING_CHECKLIST.isNotEmpty())
    }

    // ─── Scam Text & Link Scanner tests ─────────────────────────────────────────

    @Test
    fun scamScanner_flagsHighRiskPhishingAndCryptoLures() {
        val sms = "URGENT: Your Royal Mail missed parcel has a customs fee. Pay within 24 hours at https://royalmail-customs.xyz/login"
        val res = ScamScannerEngine.analyse(sms)
        assertEquals(ScamVerdict.HIGH_RISK, res.verdict)
        assertTrue(res.indicators.size >= 3)
        assertTrue(res.extractedUrls.contains("https://royalmail-customs.xyz/login"))

        val crypto = "Claim your airdrop now! Enter your 12-word seed phrase at https://phantom-airdrop.top/connect"
        val cryptoRes = ScamScannerEngine.analyse(crypto)
        assertEquals(ScamVerdict.HIGH_RISK, cryptoRes.verdict)
        assertTrue(cryptoRes.shareSummary().contains("@solwhalelabs"))
    }

    @Test
    fun scamScanner_flagsPunycodeRawIpShortenerAndUserInfo() {
        assertEquals(ScamVerdict.HIGH_RISK, ScamScannerEngine.analyse("Visit https://xn--pypal-4ve.com/login").verdict)
        assertEquals(ScamVerdict.HIGH_RISK, ScamScannerEngine.analyse("Click http://185.220.101.4/verify").verdict)
        assertEquals(ScamVerdict.HIGH_RISK, ScamScannerEngine.analyse("Login at https://paypal.com@evil.xyz/signin").verdict)
        assertEquals(ScamVerdict.SUSPICIOUS, ScamScannerEngine.analyse("See details: https://bit.ly/3xYz99").verdict)
    }

    @Test
    fun scamScanner_cleanMessageHasNoCommonRedFlags() {
        val res = ScamScannerEngine.analyse("Hey, are we still meeting for coffee at 3pm tomorrow?")
        assertEquals(ScamVerdict.NO_COMMON_RED_FLAGS, res.verdict)
        assertTrue(res.indicators.isEmpty())
    }

    // ─── QR & Link Detonator tests ──────────────────────────────────────────────

    @Test
    fun qrDetonator_classifiesSchemesAndBlocksDangerousOnes() {
        val js = QrLinkDetonatorEngine.inspect("javascript:alert(1)")
        assertEquals(PayloadType.DANGEROUS_SCHEME, js.payloadType)
        assertFalse(js.canOpenInBrowser)
        assertFalse(js.canTraceRedirects)

        val intent = QrLinkDetonatorEngine.inspect("intent://scan/#Intent;scheme=zxing;end")
        assertEquals(PayloadType.DANGEROUS_SCHEME, intent.payloadType)
        assertFalse(intent.canOpenInBrowser)

        val wifi = QrLinkDetonatorEngine.inspect("WIFI:T:WPA;S:CoffeeShop;P:secret123;;")
        assertEquals(PayloadType.WIFI_CONFIG, wifi.payloadType)
        assertEquals("CoffeeShop", wifi.wifiPayload?.ssid)
        assertTrue(wifi.wifiPayload?.hasPassword == true)

        val sol = QrLinkDetonatorEngine.inspect("solana:7xKXtg2CW87d97TXJSDpbD5jBkheTqA83TZRuJosgAsU?amount=1")
        assertEquals(PayloadType.PAYMENT_CRYPTO, sol.payloadType)

        val tel = QrLinkDetonatorEngine.inspect("tel:+441234567890")
        assertEquals(PayloadType.PHONE_SMS, tel.payloadType)
    }

    @Test
    fun qrDetonator_parsesRedirectAndTrackingParamsAndBlocksLocalHosts() {
        val url = "https://example.com/go?redirect=https%3A%2F%2Fevil.xyz&utm_source=qr"
        val res = QrLinkDetonatorEngine.inspect(url)
        assertEquals(PayloadType.HTTPS_URL, res.payloadType)
        assertEquals("example.com", res.host)
        assertTrue(res.canTraceRedirects)
        assertTrue(res.canOpenInBrowser)
        assertTrue(res.queryParams.any { it.key == "redirect" && it.isRedirect })
        assertTrue(res.queryParams.any { it.key == "utm_source" && it.isTracking })
        assertTrue(res.warnings.any { it.contains("redirect", ignoreCase = true) })

        // Local/RFC1918 hosts must be blocked from redirect trace
        assertTrue(QrLinkDetonatorEngine.isBlockedLocalHost("localhost"))
        assertTrue(QrLinkDetonatorEngine.isBlockedLocalHost("127.0.0.1"))
        assertTrue(QrLinkDetonatorEngine.isBlockedLocalHost("192.168.1.1"))
        assertTrue(QrLinkDetonatorEngine.isBlockedLocalHost("10.0.0.1"))
        assertTrue(QrLinkDetonatorEngine.isBlockedLocalHost("169.254.169.254"))
        assertFalse(QrLinkDetonatorEngine.isBlockedLocalHost("solwhalelabs.com"))

        val local = QrLinkDetonatorEngine.inspect("https://192.168.1.1/admin")
        assertFalse(local.canTraceRedirects)
    }

    // ─── EXIF Ghost Photo Stripper tests ────────────────────────────────────────

    @Test
    fun exifStripper_formatsGpsAndBuildsMetadataSummary() {
        val gps = ExifStripperEngine.formatGps(51.5074, -0.1278)
        assertTrue(gps.contains("51.50740"))
        assertTrue(gps.contains("N"))
        assertTrue(gps.contains("0.12780"))
        assertTrue(gps.contains("W"))

        val summary = ExifStripperEngine.buildSummaryFromMap(
            rawTags = mapOf(
                "Make" to "Google",
                "Model" to "Pixel 9",
                "DateTimeOriginal" to "2026:12:24 12:00:00",
                "Software" to "HDR+ 1.0",
            ),
            latLong = doubleArrayOf(51.5074, -0.1278),
            orientation = 6, // ROTATE_90
        )
        assertTrue(summary.hasGps)
        assertTrue(summary.hasIdentifyingMetadata)
        assertEquals("Google", summary.cameraMake)
        assertEquals("Pixel 9", summary.cameraModel)
        assertEquals(6, summary.tagCount) // GPS, Make, Model, Date, Software, Orientation
        assertEquals(90f, ExifStripperEngine.rotationDegreesForOrientation(6), 0.01f)
        assertTrue(ExifStripperEngine.buildCleanFilename(123456L).endsWith(".jpg"))

        val clean = ExifStripperEngine.buildSummaryFromMap(emptyMap())
        assertFalse(clean.hasGps)
        assertFalse(clean.hasIdentifyingMetadata)
        assertEquals(0, clean.tagCount)
    }

    // ─── Unified v1.2.0 Directory & Banned-Word Compliance ──────────────────────

    @Test
    fun v12Directory_findsAllNewMergedToolsAndShadowMap() {
        fun ids(q: String) = ToolDirectory.search(q).map { it.id }

        assertEquals("passgen", ids("passgen").first())
        assertTrue(ToolDirectory.byId("passgen")?.target == ToolTarget.NativeTool(NativeToolKind.PASSGEN))

        assertEquals("wifi-radar", ids("radar").first())
        assertTrue(ToolDirectory.byId("wifi-radar")?.target == ToolTarget.NativeTool(NativeToolKind.WIFI_RADAR))

        assertEquals("scam-scanner", ids("scam").first())
        assertTrue("scam-scanner" in ids("smishing"))
        assertTrue("scam-scanner" in ids("sms"))

        assertEquals("qr-detonator", ids("qr").first())
        assertTrue("qr-detonator" in ids("detonator"))

        assertEquals("exif-stripper", ids("exif").first())
        assertTrue("exif-stripper" in ids("gps"))
        assertTrue("exif-stripper" in ids("metadata"))

        assertEquals("shadow-map", ids("shadow").first())
        assertTrue("shadow-map" in ids("subdomain"))
        assertTrue("shadow-map" in ids("attack surface"))
        assertEquals(
            ToolTarget.WebPage("https://solwhalelabs.com/shadow-map/"),
            ToolDirectory.byId("shadow-map")?.target,
        )
        assertTrue(ToolCategory.BUSINESS in ToolDirectory.byId("shadow-map")!!.categories)
        assertTrue(ToolCategory.WEBSITES in ToolDirectory.byId("shadow-map")!!.categories)
    }

    @Test
    fun v12EnginesAndDirectoryContainZeroBannedWords() {
        val scamHigh = ScamScannerEngine.analyse("URGENT account suspended https://royalmail-pay.xyz/login")
        val scamClean = ScamScannerEngine.analyse("See you soon")
        val qrWarn = QrLinkDetonatorEngine.inspect("http://bit.ly/abc?redirect=https://evil.xyz")
        val qrDanger = QrLinkDetonatorEngine.inspect("javascript:alert(1)")

        val corpus = buildString {
            ToolDirectory.entries.forEach {
                appendLine(it.title)
                appendLine(it.subtitle)
                appendLine(it.keywords.joinToString(" "))
            }
            appendLine(scamHigh.headline)
            appendLine(scamHigh.shareSummary())
            scamHigh.indicators.forEach { appendLine(it.title); appendLine(it.detail) }
            appendLine(scamClean.headline)
            qrWarn.warnings.forEach { appendLine(it) }
            qrDanger.warnings.forEach { appendLine(it) }
            WifiDefenceEvaluator.HARDENING_CHECKLIST.forEach { appendLine(it.title); appendLine(it.detail) }
        }

        val banned = listOf(
            "\\bvip\\b", "\\bfree\\b", "\\bsafe\\b", "\\bsafety\\b", "\\baudits?\\b",
            "\\bfindings?\\b", "\\bguaranteed?\\b", "risk-free", "\\bverified\\b", "\\bscore\\b",
            "\\breliab\\w*", "\\bpublic(ly)?\\b", "\\bprivate\\b(?!\\s+key)", "\\bbeta\\b", "\\bv2\\b",
            "ai agents", "\\bexclusive\\b", "\\binternal\\b", "\\bexpert\\b", "\\bspecialist\\b",
            "coming soon", "\\bsignals\\b", "\\busually\\b", "not financial advice", "security headers",
        )
        for (pattern in banned) {
            assertFalse(
                "Banned pattern matched in v1.2 corpus: $pattern",
                Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(corpus),
            )
        }
    }
}
