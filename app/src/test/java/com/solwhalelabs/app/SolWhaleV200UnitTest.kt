package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.i18n.AppLanguage
import com.solwhalelabs.app.i18n.stringsFor
import com.solwhalelabs.app.tools.deaddrop.DeadDropCrypto
import com.solwhalelabs.app.tools.deaddrop.DeadDropNote
import com.solwhalelabs.app.tools.deaddrop.DeadDropStore
import com.solwhalelabs.app.tools.deaddrop.PngStegoEngine
import com.solwhalelabs.app.tools.ghostradar.GhostRadarEngine
import com.solwhalelabs.app.tools.ghostradar.RadarCategory
import com.solwhalelabs.app.tools.ghostradar.RadarRisk
import com.solwhalelabs.app.tools.leakxray.LeakXRayEngine
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.tools.photoxray.MetadataExposure
import com.solwhalelabs.app.tools.photoxray.PhotoExifAnalyzer
import com.solwhalelabs.app.tools.photoxray.PhotoMetadataSnapshot
import com.solwhalelabs.app.tools.spoof.SpoofDomainAnalyzer
import com.solwhalelabs.app.tools.spoof.SpoofRiskLevel
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.tools.username.HandleStatus
import com.solwhalelabs.app.tools.username.UsernameHunterEngine
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.utilityRows
import com.solwhalelabs.app.vault.AesGcmCipher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class MemBlobStoreV200 : VaultBlobStore {
    var blob: String? = null
    override fun readBlob(): String? = blob
    override fun writeBlob(value: String) { blob = value }
    override fun clear() { blob = null }
}

private object TestCipherV200 : AesGcmCipher {
    override fun encrypt(plaintext: String): String = "enc20:" + plaintext.reversed()
    override fun decrypt(payload: String): String? =
        if (payload.startsWith("enc20:")) payload.removePrefix("enc20:").reversed() else null
}

class SolWhaleV200UnitTest {

    @Test
    fun versionManifestPermissionsAndDirectoryConfiguredForV200() {
        assertEquals("2.5.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 25"))
        assertTrue(gradle.contains("""versionName = "2.5.0""""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))

        val manifest = File("src/main/AndroidManifest.xml").readText()
        listOf(
            "BIND_DEVICE_ADMIN",
            "READ_SMS",
            "android.permission.CAMERA",
            "android.permission.RECORD_AUDIO",
            "ACCESS_BACKGROUND_LOCATION",
            "READ_EXTERNAL_STORAGE",
            "WRITE_EXTERNAL_STORAGE",
            "READ_MEDIA_IMAGES",
        ).forEach { forbidden ->
            assertFalse("Forbidden permission in manifest: $forbidden", manifest.contains(forbidden))
        }

        val allIds = (protectionRows + utilityRows).map { it.toolId }.toSet()
        val v200Ids = listOf("ghost-radar", "secret-dead-drop", "username-hunter", "photo-gps-xray", "spoof-ceo", "live-leak-xray")
        v200Ids.forEach { id ->
            assertNotNull("Missing directory entry: $id", ToolDirectory.byId(id))
            assertNotNull("Missing ToolDirectory entry: $id", ToolDirectory.byId(id))
        }
        assertTrue(NativeToolKind.entries.map { it.id }.containsAll(v200Ids))

        val panicSrc = File("src/main/java/com/solwhalelabs/app/tools/panic/PanicWipeController.kt").readText()
        assertTrue(panicSrc.contains("DeadDropStore(appCtx).wipeAll()"))

        AppLanguage.entries.forEach { lang ->
            val st = stringsFor(lang)
            listOf(st.toolGhostRadar, st.toolSecretDeadDrop, st.toolUsernameHunter, st.toolPhotoGpsXRay, st.toolSpoofCeo, st.toolLiveLeakXRay)
                .forEach { assertTrue("Blank translation for $lang", it.isNotBlank()) }
        }
    }

    @Test
    fun ghostRadarClassifiesOuiHiddenWifiAndTrackers() {
        assertEquals("Hikvision Camera", GhostRadarEngine.lookupOui("44:19:b6:aa:bb:cc"))
        assertEquals("Wyze Camera", GhostRadarEngine.lookupOui("2CAA8E112233"))
        assertNull(GhostRadarEngine.lookupOui("12:34:56:78:9A:BC"))

        val hiddenStrong = GhostRadarEngine.classifyWifi("", "12:34:56:78:9A:BC", -54)
        assertNotNull(hiddenStrong)
        assertEquals(RadarCategory.HIDDEN_WIFI, hiddenStrong!!.category)
        assertEquals(RadarRisk.HIGH, hiddenStrong.risk)
        assertEquals(4, hiddenStrong.signalBars)

        val camWifi = GhostRadarEngine.classifyWifi("RoomCam", "44:19:B6:01:02:03", -60)
        assertEquals(RadarCategory.CAMERA_IOT, camWifi?.category)

        val airtag = GhostRadarEngine.classifyBle(
            name = null,
            mac = "AA:BB:CC:DD:EE:FF",
            manufacturerId = StalkerTrackerClassifier.APPLE_COMPANY_ID,
            payloadHex = "1219" + "10" + "00".repeat(24),
            serviceUuids = emptyList(),
            rssi = -52,
        )
        assertEquals(RadarCategory.TRACKER_BEACON, airtag?.category)
        assertEquals(RadarRisk.HIGH, airtag?.risk)
    }

    @Test
    fun deadDropCryptoStegoAndStoreRoundTripAndRejectTampering() {
        val env = DeadDropCrypto.encryptEnvelope("Meet at Pier 4 at 09:00", "correct-horse-99")
        assertTrue(env.startsWith("SWDD1:"))
        assertEquals("Meet at Pier 4 at 09:00", DeadDropCrypto.decryptEnvelope(env, "correct-horse-99"))
        assertNull(DeadDropCrypto.decryptEnvelope(env, "wrong-passphrase"))

        // PNG Stego round-trip on ARGB IntArray
        val pixels = IntArray(60 * 60) { 0xFF336699.toInt() }
        val payload = DeadDropCrypto.encryptBytes("Top secret dead-drop".toByteArray(Charsets.UTF_8), "pass1234")
        val stego = PngStegoEngine.embed(pixels, payload)
        assertNotNull(stego)
        val extracted = PngStegoEngine.extract(stego!!)
        assertNotNull(extracted)
        assertEquals("Top secret dead-drop", DeadDropCrypto.decryptBytes(extracted!!, "pass1234")?.toString(Charsets.UTF_8))

        // Tampered pixel breaks GCM authentication tag
        val tampered = stego.copyOf()
        tampered[40] = tampered[40] xor 0x00010101
        val tamperedExtracted = PngStegoEngine.extract(tampered)
        assertTrue(tamperedExtracted == null || DeadDropCrypto.decryptBytes(tamperedExtracted, "pass1234") == null)

        // Capacity limit
        val tiny = IntArray(8) { 0xFF000000.toInt() }
        assertNull(PngStegoEngine.embed(tiny, payload))

        // Encrypted store & wipe
        val blob = MemBlobStoreV200()
        val store = DeadDropStore(blob, TestCipherV200)
        store.add(DeadDropNote("d1", "Pier 4", env))
        assertEquals(1, store.loadAll().size)
        store.wipeAll()
        assertTrue(store.loadAll().isEmpty())
    }

    @Test
    fun usernameHunterNormalisesAndClassifiesHttpResponsesHonestly() {
        assertEquals("solwhale", UsernameHunterEngine.normaliseHandle("@solwhale"))
        assertNull(UsernameHunterEngine.normaliseHandle("bad handle!"))
        assertEquals(12, UsernameHunterEngine.buildTargets("solwhale").size)

        assertEquals(HandleStatus.FOUND, UsernameHunterEngine.classifyHttpResponse("GitHub", 200, "<html>solwhale</html>"))
        assertEquals(HandleStatus.NOT_FOUND, UsernameHunterEngine.classifyHttpResponse("GitHub", 404, ""))
        assertEquals(HandleStatus.NOT_FOUND, UsernameHunterEngine.classifyHttpResponse("Hacker News", 200, "No such user."))
        assertEquals(HandleStatus.UNCONFIRMED, UsernameHunterEngine.classifyHttpResponse("X", 403, ""))
        assertEquals(HandleStatus.UNCONFIRMED, UsernameHunterEngine.classifyHttpResponse("Instagram", 429, ""))
    }

    @Test
    fun photoExifAnalyzerParsesDmsAndFlagsGpsExposure() {
        val lat = PhotoExifAnalyzer.parseDmsToDecimal("51/1,30/1,0/1", "N")
        val lon = PhotoExifAnalyzer.parseDmsToDecimal("0/1,7/1,3900/100", "W")
        assertNotNull(lat)
        assertNotNull(lon)
        assertEquals(51.5, lat!!, 0.001)
        assertTrue(lon!! < 0.0)

        val high = PhotoExifAnalyzer.analyze(
            PhotoMetadataSnapshot(width = 4032, height = 3024, latitude = lat, longitude = lon, cameraMake = "Google", cameraModel = "Pixel 9"),
        )
        assertEquals(MetadataExposure.HIGH, high.exposure)
        assertTrue(high.hasGps)
        assertNotNull(high.gpsSummary)

        val clean = PhotoExifAnalyzer.analyze(PhotoMetadataSnapshot(width = 1920, height = 1080))
        assertEquals(MetadataExposure.LOW, clean.exposure)
        assertFalse(clean.hasGps)
    }

    @Test
    fun spoofDomainAnalyzerEvaluatesSpfDmarcAndDkimRisks() {
        assertEquals("example.com", SpoofDomainAnalyzer.normaliseDomain("ceo@Example.COM"))

        val critical = SpoofDomainAnalyzer.evaluate("example.com", emptyList(), emptyList(), emptyList())
        assertEquals(SpoofRiskLevel.CRITICAL, critical.risk)

        val high = SpoofDomainAnalyzer.evaluate(
            "example.com",
            listOf("v=spf1 include:_spf.google.com ~all"),
            listOf("v=DMARC1; p=none; rua=mailto:dmarc@example.com"),
            listOf("google"),
        )
        assertEquals(SpoofRiskLevel.HIGH, high.risk)

        val low = SpoofDomainAnalyzer.evaluate(
            "example.com",
            listOf("v=spf1 include:_spf.google.com -all"),
            listOf("v=DMARC1; p=reject; pct=100"),
            listOf("google"),
        )
        assertEquals(SpoofRiskLevel.LOW, low.risk)
    }

    @Test
    fun leakXRayEngineSplitsSha1KAnonymityAndParsesBreaches() {
        // Known SHA-1("password") = 5BAA61E4C9B93F3F0682250B6CF8331B7EE68FD8
        val (prefix5, suffix35) = LeakXRayEngine.splitKAnonymity("password")
        assertEquals("5BAA6", prefix5)
        assertEquals("1E4C9B93F3F0682250B6CF8331B7EE68FD8", suffix35)

        val rangeBody = listOf("00000000000000000000000000000000000:1", "1E4C9B93F3F0682250B6CF8331B7EE68FD8:9545824").joinToString("\n")
        assertEquals(9545824, LeakXRayEngine.parseHibpRange(rangeBody, suffix35))
        assertEquals(0, LeakXRayEngine.parseHibpRange(rangeBody, "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"))

        val found = LeakXRayEngine.parseXposedOrNotJson("a@example.com", 200, """{"breaches":[["LinkedIn","Adobe"]]}""")
        assertTrue(found.checkedOk)
        assertEquals(listOf("LinkedIn", "Adobe"), found.breaches)

        val notFound = LeakXRayEngine.parseXposedOrNotJson("a@example.com", 404, """{"Error":"Not found"}""")
        assertTrue(notFound.checkedOk)
        assertTrue(notFound.breaches.isEmpty())

        val offline = LeakXRayEngine.parseXposedOrNotJson("a@example.com", 503, null)
        assertFalse(offline.checkedOk)
    }

    // ---- Critical v2.0.0 Fixes: AndroidKeyStore IV + Leak Watch + All Encrypted Stores + Pricing + Tap Flow ----

    @Test
    fun aesGcmCodecUsesProviderGeneratedRandomIvAndRoundTrips() {
        val key = ByteArray(32) { (it * 7 + 13).toByte() }
        val codec = com.solwhalelabs.app.vault.AesGcmCodec.withRawKey(key)
        val c1 = codec.encrypt("+35799000000")
        val c2 = codec.encrypt("+35799000000")
        assertTrue("Provider must generate a fresh random IV per encryption", c1 != c2)
        assertEquals("+35799000000", codec.decrypt(c1))
        assertEquals("+35799000000", codec.decrypt(c2))
        assertNull("Tampered ciphertext must fail authentication", codec.decrypt(c1.dropLast(2) + "AA"))
    }

    @Test
    fun leakWatchStoreHandlesInternationalPhoneAndFailsGracefullyOnCipherError() {
        val mem = object : com.solwhalelabs.app.tools.passgen.VaultBlobStore {
            var blob: String? = null
            override fun readBlob(): String? = blob
            override fun writeBlob(value: String) { blob = value }
            override fun clear() { blob = null }
        }
        val codec = com.solwhalelabs.app.vault.AesGcmCodec.withRawKey(ByteArray(32) { (it + 1).toByte() })
        val store = com.solwhalelabs.app.tools.leakwatch.LeakWatchStore(mem, codec)

        val phoneRes = store.addItem(com.solwhalelabs.app.tools.leakwatch.LeakItemCategory.PHONE, "+35799000000", "Cyprus Mobile")
        assertTrue(phoneRes.isSuccess)
        assertEquals("+35799000000", phoneRes.getOrThrow().storedValue)
        val loaded = store.loadAll()
        assertEquals(1, loaded.size)
        assertEquals("+35799000000", loaded.first().storedValue)

        // Ensure a failing cipher returns Result.failure instead of crashing the app
        val brokenCipher = object : com.solwhalelabs.app.vault.AesGcmCipher {
            override fun encrypt(plaintext: String): String = throw java.security.InvalidAlgorithmParameterException("Simulated keystore error")
            override fun decrypt(encoded: String): String? = null
        }
        val brokenStore = com.solwhalelabs.app.tools.leakwatch.LeakWatchStore(mem, brokenCipher)
        val failRes = brokenStore.addItem(com.solwhalelabs.app.tools.leakwatch.LeakItemCategory.PHONE, "+35799000000", "")
        assertTrue("Broken cipher must return Result.failure rather than throwing", failRes.isFailure)
    }

    @Test
    fun pricingLadderAndBillingTapActionMatchV200() {
        assertEquals("$0", com.solwhalelabs.app.billing.PlanTier.CORE.fallbackPrice)
        assertEquals("$4.99/mo", com.solwhalelabs.app.billing.PlanTier.SHIELD.fallbackPrice)
        assertEquals("$9.99/mo", com.solwhalelabs.app.billing.PlanTier.COMMAND.fallbackPrice)
        assertEquals("$19.99/mo", com.solwhalelabs.app.billing.PlanTier.APEX.fallbackPrice)

        assertEquals(
            com.solwhalelabs.app.billing.BillingTapAction.RECONNECT_AND_LAUNCH,
            com.solwhalelabs.app.billing.BillingProducts.decideTapAction(isBillingReady = false, hasProductDetails = false),
        )
        assertEquals(
            com.solwhalelabs.app.billing.BillingTapAction.REQUERY_AND_LAUNCH,
            com.solwhalelabs.app.billing.BillingProducts.decideTapAction(isBillingReady = true, hasProductDetails = false),
        )
        assertEquals(
            com.solwhalelabs.app.billing.BillingTapAction.LAUNCH_NOW,
            com.solwhalelabs.app.billing.BillingProducts.decideTapAction(isBillingReady = true, hasProductDetails = true),
        )
    }
}
