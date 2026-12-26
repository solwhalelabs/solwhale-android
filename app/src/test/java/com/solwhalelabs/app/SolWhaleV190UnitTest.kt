package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.tools.burner.AliasMode
import com.solwhalelabs.app.tools.burner.AliasStatus
import com.solwhalelabs.app.tools.burner.BurnerAliasEngine
import com.solwhalelabs.app.tools.burner.BurnerAliasEntry
import com.solwhalelabs.app.tools.burner.BurnerAliasStore
import com.solwhalelabs.app.tools.disguise.DisguisePreset
import com.solwhalelabs.app.tools.drainer.DrainerSimulatorEngine
import com.solwhalelabs.app.tools.intruder.IntruderAttemptType
import com.solwhalelabs.app.tools.intruder.IntruderLogStore
import com.solwhalelabs.app.tools.passgen.VaultBlobStore
import com.solwhalelabs.app.tools.usbguard.PowerSource
import com.solwhalelabs.app.tools.usbguard.UsbGuardAnalyzer
import com.solwhalelabs.app.tools.usbguard.UsbGuardLevel
import com.solwhalelabs.app.tools.usbguard.UsbSnapshot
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

private class MemBlobStoreV190 : VaultBlobStore {
    var blob: String? = null
    override fun readBlob(): String? = blob
    override fun writeBlob(value: String) { blob = value }
    override fun clear() { blob = null }
}

private object TestCipherV190 : AesGcmCipher {
    override fun encrypt(plaintext: String): String = "enc19:" + plaintext.reversed()
    override fun decrypt(payload: String): String? =
        if (payload.startsWith("enc19:")) payload.removePrefix("enc19:").reversed() else null
}

class SolWhaleV190UnitTest {

    @Test
    fun versionManifestAliasesAndDirectoryConfiguredForV190() {
        assertEquals("2.8.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 28"))
        assertTrue(gradle.contains("""versionName = "2.8.0""""))
        assertTrue(gradle.contains("com.android.billingclient:billing:8.3.0"))

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:name=".LauncherSolWhale""""))
        assertTrue(manifest.contains("""android:name=".LauncherCalculator""""))
        assertTrue(manifest.contains("""android:name=".LauncherNotes""""))
        assertTrue(manifest.contains("""android:targetActivity=".MainActivity""""))
        assertFalse(manifest.contains("BIND_DEVICE_ADMIN"))
        assertFalse(manifest.contains("READ_SMS"))
        assertFalse(manifest.contains("android.permission.CAMERA"))
        assertFalse(manifest.contains("android.permission.RECORD_AUDIO"))
        assertFalse(manifest.contains("ACCESS_BACKGROUND_LOCATION"))

        assertEquals(listOf("solwhale", "solwhale_blue", "calculator", "notes"), DisguisePreset.entries.map { it.id })

        val allIds = (protectionRows + utilityRows).map { it.toolId }.toSet()
        listOf("disguise-mode", "burner-aliases", "usb-guard", "intruder-log", "drainer-sim").forEach { id ->
            assertNotNull("Missing directory entry: $id", ToolDirectory.byId(id))
            assertNotNull("Missing ToolDirectory entry: $id", ToolDirectory.byId(id))
        }
        assertTrue(
            NativeToolKind.entries.map { it.id }.containsAll(
                listOf("disguise-mode", "burner-aliases", "usb-guard", "intruder-log", "drainer-sim"),
            ),
        )
    }

    @Test
    fun burnerAliasEngineAndEncryptedStoreWorkAndWipe() {
        val plus = BurnerAliasEngine.generatePlusAlias("alex@example.com", "Mega Airline!")
        assertNotNull(plus)
        assertTrue(plus!!.startsWith("alex+mega-airline."))
        assertTrue(plus.endsWith("@example.com"))

        val custom = BurnerAliasEngine.generateCustomDomainAlias("https://mail.mydomain.uk/", "Coffee Club")
        assertNotNull(custom)
        assertTrue(custom!!.startsWith("coffee-club."))
        assertTrue(custom.endsWith("@mail.mydomain.uk"))

        assertNull(BurnerAliasEngine.generatePlusAlias("not-an-email", "Shop"))
        assertNull(BurnerAliasEngine.generateCustomDomainAlias("bad", "Shop"))

        val blob = MemBlobStoreV190()
        val store = BurnerAliasStore(blob, TestCipherV190)
        store.add(BurnerAliasEntry("b1", "Mega Airline", plus, AliasMode.PLUS_TAG))
        assertTrue(blob.blob!!.startsWith("enc19:"))
        assertEquals(AliasStatus.ACTIVE, store.loadAll().first().status)

        val leaked = store.updateStatus("b1", AliasStatus.LEAKED)
        assertEquals(AliasStatus.LEAKED, leaked.first().status)

        store.wipeAll()
        assertTrue(store.loadAll().isEmpty())
    }

    @Test
    fun usbGuardAnalyzerDistinguishesPowerOnlyFromDataChannels() {
        val wall = UsbGuardAnalyzer.evaluate(UsbSnapshot(PowerSource.AC, usbConnected = false, usbConfigured = false))
        assertEquals(UsbGuardLevel.CLEAR, wall.level)

        val wireless = UsbGuardAnalyzer.evaluate(UsbSnapshot(PowerSource.WIRELESS, usbConnected = false, usbConfigured = false))
        assertEquals(UsbGuardLevel.CLEAR, wireless.level)

        val chargeOnly = UsbGuardAnalyzer.evaluate(UsbSnapshot(PowerSource.USB, usbConnected = true, usbConfigured = false))
        assertEquals(UsbGuardLevel.CHARGE_ONLY, chargeOnly.level)

        val mtp = UsbGuardAnalyzer.evaluate(UsbSnapshot(PowerSource.USB, usbConnected = true, usbConfigured = true, mtpEnabled = true))
        assertEquals(UsbGuardLevel.DATA_WARNING, mtp.level)
        assertTrue(mtp.activeChannels.any { it.contains("MTP") })

        val adb = UsbGuardAnalyzer.evaluate(UsbSnapshot(PowerSource.USB, usbConnected = true, usbConfigured = true, adbEnabled = true))
        assertEquals(UsbGuardLevel.DATA_WARNING, adb.level)
        assertTrue(adb.activeChannels.any { it.contains("ADB") })
    }

    @Test
    fun intruderLogStoreRecordsWrongPinAndDecoyOpensAndShreds() {
        val blob = MemBlobStoreV190()
        val store = IntruderLogStore(blob, TestCipherV190)
        store.record(IntruderAttemptType.WRONG_PIN, "Wrong PIN entered", nowMs = 1_000L)
        store.record(IntruderAttemptType.DECOY_OPEN, "Duress PIN entered", nowMs = 2_000L)

        assertTrue(blob.blob!!.startsWith("enc19:"))
        val all = store.loadAll()
        assertEquals(2, all.size)
        assertEquals(IntruderAttemptType.DECOY_OPEN, all[0].attemptType)
        assertTrue(all[0].decoyTriggered)
        assertEquals(IntruderAttemptType.WRONG_PIN, all[1].attemptType)
        assertFalse(all[1].decoyTriggered)

        store.wipeAll()
        assertTrue(store.loadAll().isEmpty())

        val panicSrc = File("src/main/java/com/solwhalelabs/app/tools/panic/PanicWipeController.kt").readText()
        assertTrue(panicSrc.contains("BurnerAliasStore(appCtx).wipeAll()"))
        assertTrue(panicSrc.contains("IntruderLogStore(appCtx).wipeAll()"))
        assertTrue(panicSrc.contains("DisguiseModeManager.restoreDefault(appCtx)"))
    }

    @Test
    fun walletDrainerSimulatorCoversTrapsAndLegitimateTxsWithoutBannedWords() {
        val scenarios = DrainerSimulatorEngine.scenarios
        assertEquals(6, scenarios.size)
        assertEquals(4, scenarios.count { it.isTrap })
        assertEquals(2, scenarios.count { !it.isTrap })

        val results = scenarios.associate { s ->
            s.id to DrainerSimulatorEngine.evaluateChoice(s, userRejected = s.isTrap)
        }
        assertTrue(results.values.all { it.correct })
        assertEquals("6 of 6 spotted", DrainerSimulatorEngine.progressSummary(results))

        val wrong = DrainerSimulatorEngine.evaluateChoice(scenarios.first { it.isTrap }, userRejected = false)
        assertFalse(wrong.correct)
    }
}
