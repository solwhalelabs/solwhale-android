package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.tools.canary.CanaryTemplate
import com.solwhalelabs.app.tools.canary.CanaryTrapEngine
import com.solwhalelabs.app.tools.canary.CanaryTrapEntry
import com.solwhalelabs.app.tools.canary.CanaryTrapStore
import com.solwhalelabs.app.tools.dossier.DossierTargetKind
import com.solwhalelabs.app.tools.dossier.ExposureLevel
import com.solwhalelabs.app.tools.dossier.HackersEyeEngine
import com.solwhalelabs.app.tools.eviltwin.EvilTwinAnalyzer
import com.solwhalelabs.app.tools.eviltwin.TrapSeverity
import com.solwhalelabs.app.tools.eviltwin.WifiEncryption
import com.solwhalelabs.app.tools.eviltwin.WifiObservation
import com.solwhalelabs.app.tools.passgen.PasswordVaultStore
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.tools.passgen.VaultPasswordEntry
import com.solwhalelabs.app.tools.tracker.ProximityBand
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.tools.tracker.TrackerBrand
import com.solwhalelabs.app.tools.tripwire.MicCameraTripwireAnalyzer
import com.solwhalelabs.app.tools.tripwire.SensorAccessLevel
import com.solwhalelabs.app.tools.tripwire.SensorAppInput
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.utilityRows
import com.solwhalelabs.app.vault.AesGcmCipher
import com.solwhalelabs.app.vault.PinKvStore
import com.solwhalelabs.app.vault.VaultLockManager
import com.solwhalelabs.app.vault.VaultUnlockMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private class MemPinKvV180 : PinKvStore {
    private val map = mutableMapOf<String, String>()
    override fun getString(key: String): String? = map[key]
    override fun putString(key: String, value: String) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun clear() { map.clear() }
}

private class MemBlobStoreV180 : VaultBlobStore {
    var blob: String? = null
    override fun readBlob(): String? = blob
    override fun writeBlob(value: String) { blob = value }
    override fun clear() { blob = null }
}

private object TestCipherV180 : AesGcmCipher {
    override fun encrypt(plaintext: String): String = "enc:" + plaintext.reversed()
    override fun decrypt(payload: String): String? =
        if (payload.startsWith("enc:")) payload.removePrefix("enc:").reversed() else null
}

class SolWhaleV180UnitTest {

    @Test
    fun versionManifestAndDirectoryConfiguredForV180() {
        assertEquals("2.6.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 26"))
        assertTrue(gradle.contains("""versionName = "2.6.0""""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertFalse(manifest.contains("BIND_DEVICE_ADMIN"))
        assertFalse(manifest.contains("READ_SMS"))
        assertFalse(manifest.contains("android.permission.CAMERA"))
        assertFalse(manifest.contains("android.permission.RECORD_AUDIO"))
        assertTrue(manifest.contains("BLUETOOTH_SCAN"))
        assertTrue(manifest.contains("neverForLocation"))

        val allIds = (protectionRows + utilityRows).map { it.toolId }.toSet()
        listOf("stalker-tracker", "evil-twin-wifi", "hackers-eye", "canary-trap", "mic-cam-tripwire").forEach { id ->
            assertNotNull("Missing directory entry: $id", ToolDirectory.byId(id))
            assertNotNull("Missing ToolDirectory entry: $id", ToolDirectory.byId(id))
        }
        assertTrue(NativeToolKind.entries.map { it.id }.containsAll(listOf("stalker-tracker", "evil-twin-wifi", "hackers-eye", "canary-trap", "mic-cam-tripwire")))
    }

    @Test
    fun decoyVaultDuressPinIsolationAndWipe() {
        val lock = VaultLockManager(MemPinKvV180())
        assertTrue(lock.setPin("123456"))
        // Duress PIN must differ from primary PIN
        assertFalse(lock.setDuressPin("123456"))
        assertTrue(lock.setDuressPin("654321"))
        assertTrue(lock.hasDuressPin())

        assertEquals(VaultUnlockMode.REAL, lock.unlockWithPin("123456"))
        assertEquals(VaultUnlockMode.DECOY, lock.unlockWithPin("654321"))
        assertNull(lock.unlockWithPin("999999"))

        val realStore = PasswordVaultStore(MemBlobStoreV180(), TestCipherV180)
        val decoyStore = PasswordVaultStore(MemBlobStoreV180(), TestCipherV180)

        realStore.upsert(VaultPasswordEntry("r1", "Crypto Exchange", "alice@example.com", "RealSecret!99"))
        decoyStore.seedIfEmpty(PasswordVaultStore.defaultDecoyEntries())

        assertEquals(1, realStore.loadAll().size)
        assertTrue(decoyStore.loadAll().none { it.label == "Crypto Exchange" })
        assertTrue(decoyStore.loadAll().any { it.label == "Home Wi-Fi" })

        // Panic Wipe shreds both PINs and both stores
        lock.wipePin()
        realStore.wipeAll()
        decoyStore.wipeAll()
        assertFalse(lock.hasPin())
        assertFalse(lock.hasDuressPin())
        assertTrue(realStore.loadAll().isEmpty())
        assertTrue(decoyStore.loadAll().isEmpty())
    }

    @Test
    fun stalkerTrackerClassifierDetectsMajorBrandsAndIgnoresNormalDevices() {
        val airtag = StalkerTrackerClassifier.classify(
            name = null,
            manufacturerId = StalkerTrackerClassifier.APPLE_COMPANY_ID,
            payloadHex = "1219" + "10" + "00".repeat(24),
            serviceUuids = emptyList(),
            rssi = -48,
            deviceId = "AA:BB:CC:11:22:33",
        )
        assertNotNull(airtag)
        assertEquals(TrackerBrand.APPLE_FIND_MY, airtag!!.brand)
        assertEquals(ProximityBand.VERY_CLOSE, airtag.proximity)

        val smartTag = StalkerTrackerClassifier.classify(
            name = "SmartTag2",
            manufacturerId = null,
            payloadHex = null,
            serviceUuids = listOf("0000fd5a-0000-1000-8000-00805f9b34fb"),
            rssi = -65,
        )
        assertEquals(TrackerBrand.SAMSUNG_SMARTTAG, smartTag?.brand)
        assertEquals(ProximityBand.NEARBY, smartTag?.proximity)

        val tile = StalkerTrackerClassifier.classify(
            name = null,
            manufacturerId = null,
            payloadHex = null,
            serviceUuids = listOf("0000feed-0000-1000-8000-00805f9b34fb"),
            rssi = -85,
        )
        assertEquals(TrackerBrand.TILE, tile?.brand)
        assertEquals(ProximityBand.FAR, tile?.proximity)

        val chipolo = StalkerTrackerClassifier.classify(
            name = "Chipolo ONE",
            manufacturerId = null,
            payloadHex = null,
            serviceUuids = listOf("0000fe33-0000-1000-8000-00805f9b34fb"),
            rssi = -70,
        )
        assertEquals(TrackerBrand.CHIPOLO, chipolo?.brand)

        val headphones = StalkerTrackerClassifier.classify(
            name = "Sony WH-1000XM5",
            manufacturerId = 0x012D,
            payloadHex = "01020304",
            serviceUuids = listOf("0000110b-0000-1000-8000-00805f9b34fb"),
            rssi = -50,
        )
        assertNull(headphones)
    }

    @Test
    fun evilTwinAnalyzerDetectsDuplicateDowngradeAndBaselineDrop() {
        val observations = listOf(
            WifiObservation("CafeWiFi", "aa:bb:cc:00:00:01", "[WPA2-PSK-CCMP][ESS]", -55),
            WifiObservation("CafeWiFi", "aa:bb:cc:00:00:02", "[ESS]", -42),
            WifiObservation("OfficeNet", "11:22:33:44:55:66", "[ESS]", -60),
            WifiObservation("HomeSecure", "77:88:99:aa:bb:cc", "[WPA3-SAE][ESS]", -50),
        )
        val baselines = mapOf("OfficeNet" to WifiEncryption.WPA2)
        val report = EvilTwinAnalyzer.analyze(observations, baselines)

        assertEquals(3, report.totalNetworks)
        assertEquals(2, report.highCount)
        assertEquals(TrapSeverity.HIGH, report.alerts.first { it.ssid == "CafeWiFi" }.severity)
        assertEquals(TrapSeverity.HIGH, report.alerts.first { it.ssid == "OfficeNet" }.severity)
        assertEquals(TrapSeverity.LOW, report.alerts.first { it.ssid == "HomeSecure" }.severity)
    }

    @Test
    fun hackersEyeEngineParsesTargetsAndBuildsActionableReports() {
        assertEquals(DossierTargetKind.DOMAIN to "example.com", HackersEyeEngine.normaliseTarget("https://EXAMPLE.COM/login"))
        assertEquals(DossierTargetKind.EMAIL to "alex@example.com", HackersEyeEngine.normaliseTarget("Alex@Example.com"))
        assertEquals(DossierTargetKind.HANDLE to "solwhale", HackersEyeEngine.normaliseTarget("@SolWhale"))
        assertNull(HackersEyeEngine.normaliseTarget("   "))

        val domainReport = HackersEyeEngine.buildDomainReport(
            domain = "example.com",
            aRecords = listOf("93.184.216.34"),
            mxRecords = listOf("10 mail.example.com"),
            txtRecords = emptyList(),
            dmarcRecords = emptyList(),
            httpsReachable = true,
            hasHsts = false,
        )
        assertTrue(domainReport.items.any { it.level == ExposureLevel.HIGH })
        assertTrue(domainReport.lockdownSteps.isNotEmpty())

        val emailReport = HackersEyeEngine.buildEmailReport(
            email = "alex@example.com",
            domain = "example.com",
            mxRecords = listOf("10 mail.example.com"),
            hasSpf = true,
            hasDmarc = true,
            hasGravatar = true,
        )
        assertTrue(emailReport.items.any { it.detail.contains("Gravatar") })

        val handleReport = HackersEyeEngine.buildHandleReport("alexdev", listOf("GitHub", "Reddit"))
        assertTrue(handleReport.items.any { it.level == ExposureLevel.HIGH })
    }

    @Test
    fun canaryTrapEngineAndEncryptedStoreRoundTrip() {
        val t1 = CanaryTrapEngine.generateTokenId()
        val t2 = CanaryTrapEngine.generateTokenId()
        assertTrue(t1.startsWith("sw-c-"))
        assertNotEquals(t1, t2)

        val customUrl = CanaryTrapEngine.buildTrapUrl(t1, "https://hooks.example.com/alert")
        assertEquals("https://hooks.example.com/alert/$t1", customUrl)
        val note = CanaryTrapEngine.buildDecoyNote("Tax Folder Decoy", CanaryTemplate.TAX_FOLDER, customUrl)
        assertTrue(note.contains(customUrl))
        assertTrue(CanaryTrapEngine.placementGuide(CanaryTemplate.SEED_NOTE).isNotEmpty())

        val blob = MemBlobStoreV180()
        val store = CanaryTrapStore(blob, TestCipherV180)
        val entry = CanaryTrapEntry("c1", "Tax Folder Decoy", CanaryTemplate.TAX_FOLDER, t1, customUrl, note)
        store.add(entry)
        assertTrue(blob.blob!!.startsWith("enc:"))
        assertEquals(1, store.loadAll().size)
        assertEquals(t1, store.loadAll().first().tokenId)

        store.wipeAll()
        assertTrue(store.loadAll().isEmpty())
    }

    @Test
    fun micCameraTripwireRanksRiskyCombosAndExcludesSystemApps() {
        val apps = listOf(
            SensorAppInput(
                appName = "System Camera",
                packageName = "com.android.camera",
                grantedPermissions = setOf(MicCameraTripwireAnalyzer.PERM_CAMERA, MicCameraTripwireAnalyzer.PERM_RECORD_AUDIO),
                requestedPermissions = emptySet(),
                isSystemApp = true,
            ),
            SensorAppInput(
                appName = "Flashlight Overlay",
                packageName = "com.suspicious.flash",
                grantedPermissions = setOf(MicCameraTripwireAnalyzer.PERM_RECORD_AUDIO, "android.permission.SYSTEM_ALERT_WINDOW"),
                requestedPermissions = emptySet(),
                isSystemApp = false,
            ),
            SensorAppInput(
                appName = "Video Chat",
                packageName = "com.chat.video",
                grantedPermissions = setOf(MicCameraTripwireAnalyzer.PERM_CAMERA, MicCameraTripwireAnalyzer.PERM_RECORD_AUDIO),
                requestedPermissions = emptySet(),
                isSystemApp = false,
            ),
            SensorAppInput(
                appName = "QR Reader",
                packageName = "com.qr.reader",
                grantedPermissions = setOf(MicCameraTripwireAnalyzer.PERM_CAMERA),
                requestedPermissions = emptySet(),
                isSystemApp = false,
            ),
        )
        val report = MicCameraTripwireAnalyzer.analyze(apps)
        assertEquals(3, report.totalAppsChecked)
        assertEquals(3, report.entries.size)
        assertEquals(1, report.elevatedCount)
        assertEquals(1, report.micAndCameraCount)
        assertEquals("Flashlight Overlay", report.entries[0].appName)
        assertEquals(SensorAccessLevel.ELEVATED_COMBO, report.entries[0].level)
        assertEquals("Video Chat", report.entries[1].appName)
        assertEquals(SensorAccessLevel.BOTH_MIC_CAM, report.entries[1].level)
        assertEquals("QR Reader", report.entries[2].appName)
        assertEquals(SensorAccessLevel.CAMERA_ONLY, report.entries[2].level)
    }
}
