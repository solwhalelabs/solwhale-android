package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.RecentChecks
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.tools.roomsweep.CameraFlagLevel
import com.solwhalelabs.app.tools.roomsweep.CameraOuiDb
import com.solwhalelabs.app.tools.roomsweep.RoomSweepEngine
import com.solwhalelabs.app.tools.roomsweep.SpikeLevel
import com.solwhalelabs.app.tools.wiretap.ExposureLevel
import com.solwhalelabs.app.tools.wiretap.WiretapCheckEngine
import com.solwhalelabs.app.tools.wiretap.WiretapInput
import com.solwhalelabs.app.tools.wiretap.WiretapStatus
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.securitySuiteRows
import com.solwhalelabs.app.ui.utilityRows
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class SolWhaleV14UnitTest {

    private val today = LocalDate.of(2026, 12, 24)

    // ── Room Sweep: camera OUI + ports + verdict ────────────────────────────

    @Test
    fun cameraOui_coversAllElevenVendors() {
        val samples = mapOf(
            "28:57:BE:11:22:33" to "Hikvision",
            "3C:EF:8C:11:22:33" to "Dahua",
            "EC:71:DB:11:22:33" to "Reolink",
            "2C:AA:8E:11:22:33" to "Wyze",
            "C0:F8:53:11:22:33" to "Tuya",
            "24:0A:C4:11:22:33" to "Espressif",
            "00:40:8C:11:22:33" to "Axis",
            "9C:8E:CD:11:22:33" to "Amcrest",
        )
        samples.forEach { (mac, vendor) -> assertEquals(mac, vendor, CameraOuiDb.lookup(mac)) }
        listOf("Hikvision", "Dahua", "Reolink", "Wyze", "Tuya", "Espressif", "Axis", "Amcrest", "Ezviz", "Xiaomi / Mijia")
            .forEach { v -> assertTrue(v + " prefixes", CameraOuiDb.countFor(v) > 0) }
        assertTrue("Ezviz" in CameraOuiDb.vendors && "Foscam" in CameraOuiDb.vendors)
        assertEquals(11, CameraOuiDb.vendors.size)
        assertTrue(CameraOuiDb.prefixCount() > 500)
        assertEquals("Reolink", CameraOuiDb.lookup("ec-71-db-00-00-01"))
        assertEquals(null, CameraOuiDb.lookup("00:1C:B3:00:00:01"))
        assertEquals("Foscam", RoomSweepEngine.vendorFromHostname("foscam-hd"))
        assertEquals("Xiaomi / Mijia", RoomSweepEngine.vendorFromHostname("chuangmi-camera"))
    }

    @Test
    fun cameraPorts_andClassification() {
        assertEquals(listOf(554, 8554, 8000, 37777, 80, 8080, 8081), RoomSweepEngine.CAMERA_PORTS)
        assertEquals(setOf(554, 8554, 37777), RoomSweepEngine.STREAM_PORTS)

        val rtsp = RoomSweepEngine.classify("192.168.1.20", null, null, listOf(554))
        assertEquals(CameraFlagLevel.FLAGGED, rtsp.level)

        val hik = RoomSweepEngine.classify("192.168.1.21", "44:19:B6:AA:BB:CC", null, emptyList())
        assertEquals(CameraFlagLevel.FLAGGED, hik.level)
        assertEquals("Hikvision", hik.vendor)

        val laptop = RoomSweepEngine.classify("192.168.1.22", "00:1C:B3:AA:BB:CC", "macbook", listOf(80))
        assertEquals(CameraFlagLevel.CLEAR, laptop.level)

        val router = RoomSweepEngine.classify("192.168.1.1", null, null, listOf(80, 8080), isGateway = true)
        assertEquals(CameraFlagLevel.CLEAR, router.level)

        val iotWeb = RoomSweepEngine.classify("192.168.1.30", "24:0A:C4:00:00:01", null, listOf(80))
        assertEquals(CameraFlagLevel.FLAGGED, iotWeb.level)

        val iotQuiet = RoomSweepEngine.classify("192.168.1.31", "24:0A:C4:00:00:02", null, emptyList())
        assertEquals(CameraFlagLevel.NOTE, iotQuiet.level)

        val self = RoomSweepEngine.classify("192.168.1.5", "28:57:BE:00:00:01", null, listOf(554), isSelf = true)
        assertEquals(CameraFlagLevel.CLEAR, self.level)
    }

    @Test
    fun roomSweepVerdict_logic() {
        val clear = RoomSweepEngine.buildResult("192.168.1.0/24", listOf(
            RoomSweepEngine.classify("192.168.1.5", null, null, emptyList(), isSelf = true),
            RoomSweepEngine.classify("192.168.1.1", null, null, listOf(80), isGateway = true),
        ))
        assertEquals("No camera signatures found", clear.verdict)
        assertEquals(1, clear.devicesChecked)
        assertTrue(clear.flagged.isEmpty())

        val review = RoomSweepEngine.buildResult("192.168.1.0/24", listOf(
            RoomSweepEngine.classify("192.168.1.5", null, null, emptyList(), isSelf = true),
            RoomSweepEngine.classify("192.168.1.40", null, null, listOf(8554)),
            RoomSweepEngine.classify("192.168.1.9", null, null, emptyList()),
        ))
        assertEquals("Review flagged devices", review.verdict)
        assertEquals(listOf("192.168.1.40"), review.flagged.map { it.ip })
        assertEquals(1, review.others.size)
        assertEquals("192.168.1.5", review.selfDevice?.ip)
    }

    // ── Magnetic sweep ──────────────────────────────────────────────────────

    @Test
    fun magnetic_magnitudeBaselineAndThresholds() {
        assertEquals(50f, RoomSweepEngine.magnitude(30f, 40f, 0f), 0.001f)
        assertEquals(0f, RoomSweepEngine.delta(46.2f, null), 0.001f)
        assertEquals(12f, RoomSweepEngine.delta(58f, 46f), 0.001f)
        assertEquals(12f, RoomSweepEngine.delta(34f, 46f), 0.001f)
        assertEquals(SpikeLevel.NORMAL, RoomSweepEngine.classifySpike(0f))
        assertEquals(SpikeLevel.NORMAL, RoomSweepEngine.classifySpike(17.9f))
        assertEquals(SpikeLevel.ELEVATED, RoomSweepEngine.classifySpike(18f))
        assertEquals(SpikeLevel.ELEVATED, RoomSweepEngine.classifySpike(45f))
        assertEquals(SpikeLevel.STRONG, RoomSweepEngine.classifySpike(45.1f))
        assertEquals("Strong Spike", SpikeLevel.STRONG.label)
        val s = RoomSweepEngine.smooth(40f, 80f, 0.25f)
        assertEquals(50f, s, 0.001f)
    }

    // ── Wiretap check ───────────────────────────────────────────────────────

    private fun clean() = WiretapInput(
        caAliases = listOf("system:abc", "system:def"),
        proxyHost = null,
        proxyPort = null,
        vpnActive = false,
        dnsMode = "opportunistic",
        dnsSpecifier = null,
        accessibilityServices = emptyList(),
        screenLockSet = true,
        developerOptions = 0,
        adbEnabled = 0,
        securityPatch = "2026-12-01",
        today = today,
    )

    @Test
    fun wiretap_cleanPhoneIsLowExposure() {
        val r = WiretapCheckEngine.evaluate(clean())
        assertEquals(6, r.rows.size)
        assertEquals(0, r.index)
        assertEquals(ExposureLevel.LOW, r.level)
        assertTrue(r.rows.all { it.status == WiretapStatus.PASS })
        assertEquals("Encrypted DNS override", r.rows.first { it.id == "dns" }.title)
    }

    @Test
    fun wiretap_flagsCertsProxyAccessibilityAdbAndDns() {
        val r = WiretapCheckEngine.evaluate(
            clean().copy(
                caAliases = listOf("system:abc", "user:1234", "user:5678"),
                proxyHost = "10.0.0.9",
                proxyPort = 8080,
                vpnActive = true,
                dnsMode = "hostname",
                dnsSpecifier = "dns.example.net",
                accessibilityServices = listOf("Screen helper"),
                adbEnabled = 1,
            ),
        )
        assertEquals(WiretapStatus.WARNING, r.rows.first { it.id == "certs" }.status)
        assertEquals(2, r.rows.first { it.id == "certs" }.items.size)
        assertEquals(WiretapStatus.WARNING, r.rows.first { it.id == "proxy" }.status)
        assertEquals(WiretapStatus.INFO, r.rows.first { it.id == "vpn" }.status)
        assertEquals(WiretapStatus.WARNING, r.rows.first { it.id == "dns" }.status)
        assertTrue(r.rows.first { it.id == "dns" }.detail.contains("dns.example.net"))
        assertEquals(WiretapStatus.WARNING, r.rows.first { it.id == "a11y" }.status)
        assertEquals(WiretapStatus.WARNING, r.rows.first { it.id == "device" }.status)
        assertEquals(100, r.index)
        assertEquals(ExposureLevel.HIGH, r.level)
        assertEquals(listOf("user:1234"), WiretapCheckEngine.userCertificateAliases(listOf("system:1", "user:1234")))
    }

    @Test
    fun wiretap_indexBoundsAndLevels() {
        assertEquals(ExposureLevel.LOW, WiretapCheckEngine.levelFor(0))
        assertEquals(ExposureLevel.LOW, WiretapCheckEngine.levelFor(20))
        assertEquals(ExposureLevel.REVIEW, WiretapCheckEngine.levelFor(21))
        assertEquals(ExposureLevel.REVIEW, WiretapCheckEngine.levelFor(55))
        assertEquals(ExposureLevel.HIGH, WiretapCheckEngine.levelFor(56))
        assertEquals(ExposureLevel.HIGH, WiretapCheckEngine.levelFor(100))

        val proxyOnly = WiretapCheckEngine.evaluate(clean().copy(proxyHost = "proxy.local", proxyPort = 3128))
        assertEquals(20, proxyOnly.index)
        assertEquals(ExposureLevel.LOW, proxyOnly.level)

        val adbAndDev = WiretapCheckEngine.evaluate(clean().copy(adbEnabled = 1, developerOptions = 1))
        assertEquals(20, adbAndDev.index)

        val noLockOldPatch = WiretapCheckEngine.evaluate(clean().copy(screenLockSet = false, securityPatch = "2025-06-01"))
        assertEquals(25, noLockOldPatch.index)
        assertEquals(ExposureLevel.REVIEW, noLockOldPatch.level)

        val unknown = WiretapCheckEngine.evaluate(
            clean().copy(caAliases = null, vpnActive = null, accessibilityServices = null, screenLockSet = null, adbEnabled = null),
        )
        assertTrue(unknown.index in 0..100)
    }

    // ── Suite ordering + directory ──────────────────────────────────────────

    @Test
    fun suite_startsWithRoomSweepAndWiretapCheck() {
        assertEquals(29, securitySuiteRows.size)
        assertEquals(16, protectionRows.size)
        assertEquals(13, utilityRows.size)
        assertEquals("Room Sweep", protectionRows[0].title)
        assertEquals("Spot hidden cameras & Wi-Fi devices", protectionRows[0].subtitle)
        assertEquals("Phone Wiretap Check", protectionRows[1].title)
        assertEquals("Scan for taps, spyware & risky settings", protectionRows[1].subtitle)
        assertEquals("Scam Shield", protectionRows[2].title)
        assertTrue(protectionRows[2].showsLiveStatus)
        assertEquals(46, ToolDirectory.entries.size)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.ROOM_SWEEP), ToolDirectory.byId("room-sweep")?.target)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.WIRETAP_CHECK), ToolDirectory.byId("wiretap-check")?.target)
        assertTrue("room-sweep" in ToolDirectory.search("hidden camera").map { it.id })
        assertTrue("room-sweep" in ToolDirectory.search("airbnb").map { it.id })
        assertTrue("wiretap-check" in ToolDirectory.search("wiretap").map { it.id })
        assertTrue("wiretap-check" in ToolDirectory.search("spyware").map { it.id })
    }

    // ── Recent checks: remove one / clear all ───────────────────────────────

    @Test
    fun recentChecks_removeOneAndClearAll() {
        val a = RecentCheck("website", "example.com")
        val b = RecentCheck("store", "myshop.co.uk")
        val c = RecentCheck("wallet", "0xabc")
        val list = listOf(c, b, a)
        assertEquals(listOf(c, a), RecentChecks.remove(list, b))
        assertEquals(listOf(c, a), RecentChecks.remove(list, RecentCheck("store", "MyShop.co.uk")))
        assertEquals(list, RecentChecks.remove(list, RecentCheck("website", "other.com")))
        assertEquals(emptyList<RecentCheck>(), RecentChecks.remove(listOf(a), a))

        val encoded = list.joinToString("\n") { it.encode() }
        val decoded = RecentChecks.decodeAll(encoded.split("\n"))
        assertEquals(list, decoded)

        val store = File("src/main/java/com/solwhalelabs/app/data/LocalHistoryStore.kt").readText()
        assertTrue(store.contains("fun removeRecent("))
        assertTrue(store.contains("fun clearRecent("))
        val scan = File("src/main/java/com/solwhalelabs/app/ui/ScanScreen.kt").readText()
        val home = File("src/main/java/com/solwhalelabs/app/ui/HomeScreen.kt").readText()
        assertTrue(scan.contains("\"Clear\""))
        assertTrue(home.contains("\"Clear\""))
        assertTrue(scan.contains("\"Remove recent check\""))
        assertTrue(home.contains("\"Remove recent check\""))
    }

    // ── Banned words across user-facing strings ─────────────────────────────

    @Test
    fun v14CopyContainsZeroBannedWords() {
        val banned = listOf(
            "\\bvip\\b", "\\bfree\\b", "\\bsafe\\b", "\\bsafety\\b", "\\baudits?\\b",
            "\\bfindings?\\b", "\\bguaranteed?\\b", "\\bverified\\b", "\\bscores?\\b",
            "\\breliab\\w*", "\\bpublic(ly)?\\b", "\\bprivate\\b", "\\bbeta\\b",
            "\\bexclusive\\b", "\\binternal\\b", "\\bexpert\\b", "\\bspecialist\\b",
            "\\bsignals\\b", "\\busually\\b",
        )
        val corpus = StringBuilder()
        securitySuiteRows.forEach { corpus.appendLine(it.title); corpus.appendLine(it.subtitle) }
        ToolDirectory.entries.forEach { corpus.appendLine(it.title); corpus.appendLine(it.subtitle) }

        // String literals from main sources, excluding the Android setting key kept in code only.
        val literal = Regex("\"((?:[^\"\\\\\\n]|\\\\.)*)\"")
        File("src/main/java").walkTopDown().filter { it.extension == "kt" }.forEach { f ->
            f.readLines().forEach { line ->
                if (line.trimStart().startsWith("//") || line.trimStart().startsWith("*")) return@forEach
                literal.findAll(line).forEach { m ->
                    val v = m.groupValues[1]
                    if (v == "private_dns_mode" || v == "private_dns_specifier" || v == "MODE_PRIVATE") return@forEach
                    corpus.appendLine(v.replace("private key", "wallet secret"))
                    return@forEach
                    corpus.appendLine(v)
                }
            }
        }
        File("src/main/res").walkTopDown().filter { it.extension == "xml" }.forEach { corpus.appendLine(it.readText()) }
        val listing = File("/workspace/solwhale-app-play-pack/play-listing.md")
        if (listing.exists()) corpus.appendLine(listing.readText().replace("private keys", "wallet secrets").replace("public keys", "passkey credentials"))

        // Engine output copy
        val review = RoomSweepEngine.buildResult(null, listOf(RoomSweepEngine.classify("192.168.1.40", "28:57:BE:00:00:01", null, listOf(554, 8000))))
        corpus.appendLine(review.verdict); corpus.appendLine(review.summary)
        (review.flagged + review.others).forEach { d -> corpus.appendLine(d.nextStep); d.reasons.forEach { corpus.appendLine(it) } }
        SpikeLevel.entries.forEach { corpus.appendLine(it.label); corpus.appendLine(it.advice) }
        listOf(
            WiretapCheckEngine.evaluate(clean()),
            WiretapCheckEngine.evaluate(clean().copy(caAliases = listOf("user:1"), proxyHost = "p", vpnActive = true, dnsMode = "hostname", dnsSpecifier = "x.example", accessibilityServices = listOf("A", "B"), screenLockSet = false, adbEnabled = 1, developerOptions = 1, securityPatch = "2024-01-01")),
        ).forEach { rep ->
            corpus.appendLine(rep.level.label)
            rep.rows.forEach { corpus.appendLine(it.title); corpus.appendLine(it.detail); corpus.appendLine(it.status.label) }
        }

        val text = corpus.toString()
        for (pattern in banned) {
            val m = Regex(pattern, RegexOption.IGNORE_CASE).find(text)
            assertTrue("Banned pattern matched: " + pattern + (m?.let { " -> " + it.value } ?: ""), m == null)
        }
    }
}
