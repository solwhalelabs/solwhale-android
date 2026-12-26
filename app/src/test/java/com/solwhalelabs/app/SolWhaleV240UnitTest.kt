package com.solwhalelabs.app

import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.tools.usbscanner.RawUsbDevice
import com.solwhalelabs.app.tools.usbscanner.RawUsbInterface
import com.solwhalelabs.app.tools.usbscanner.ScannedFileEntry
import com.solwhalelabs.app.tools.usbscanner.UsbInterfaceKind
import com.solwhalelabs.app.tools.usbscanner.UsbOtgAnalyzer
import com.solwhalelabs.app.tools.usbscanner.UsbRiskLevel
import com.solwhalelabs.app.ui.APP_VERSION_LABEL
import com.solwhalelabs.app.ui.AppTab
import com.solwhalelabs.app.ui.TABLET_MIN_WIDTH_DP
import com.solwhalelabs.app.ui.isTabletLayout
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.resolveActiveSidebarId
import com.solwhalelabs.app.ui.tabletSidebarSections
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SolWhaleV240UnitTest {

    @Test
    fun usb_formatVidPid_formatsUppercaseHex() {
        assertEquals("0781:5581", UsbOtgAnalyzer.formatVidPid(0x0781, 0x5581))
        assertEquals("0000:FFFF", UsbOtgAnalyzer.formatVidPid(0, 0xFFFF))
    }

    @Test
    fun usb_classifyInterface_identifiesMajorClasses() {
        assertEquals(UsbInterfaceKind.MASS_STORAGE, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(8, 6, 80)))
        assertEquals(UsbInterfaceKind.HID_KEYBOARD, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(3, 1, 1)))
        assertEquals(UsbInterfaceKind.HID_MOUSE, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(3, 1, 2)))
        assertEquals(UsbInterfaceKind.CDC_SERIAL, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(2, 2, 1)))
        assertEquals(UsbInterfaceKind.ADB_DEBUG, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(255, 0x42, 0x01)))
        assertEquals(UsbInterfaceKind.VENDOR_SPECIFIC, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(255, 0, 0)))
        assertEquals(UsbInterfaceKind.HUB, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(9, 0, 0)))
        assertEquals(UsbInterfaceKind.AUDIO, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(1, 0, 0)))
        assertEquals(UsbInterfaceKind.VIDEO, UsbOtgAnalyzer.classifyInterface(RawUsbInterface(14, 0, 0)))
    }

    @Test
    fun usb_analyzeHardware_emptyReturnsCleanNoDevice() {
        val report = UsbOtgAnalyzer.analyzeHardware(emptyList())
        assertTrue(report.devices.isEmpty())
        assertEquals(UsbRiskLevel.CLEAN, report.overallLevel)
        assertEquals("No USB device connected", report.summaryLabel)
    }

    @Test
    fun usb_analyzeHardware_cleanFlashDriveIsClean() {
        val drive = RawUsbDevice(
            productName = "SanDisk Ultra",
            manufacturerName = "SanDisk",
            vendorId = 0x0781,
            productId = 0x5581,
            deviceClass = 0,
            interfaces = listOf(RawUsbInterface(8, 6, 80)),
        )
        val report = UsbOtgAnalyzer.analyzeHardware(listOf(drive))
        assertEquals(UsbRiskLevel.CLEAN, report.overallLevel)
        assertEquals(1, report.devices.size)
        assertEquals("0781:5581", report.devices[0].vidPid)
        assertEquals("Clean", report.devices[0].statusLabel)
    }

    @Test
    fun usb_analyzeHardware_compositeStoragePlusHidKeyboardFlagsRisk() {
        val badUsb = RawUsbDevice(
            productName = "USB Flash Drive",
            manufacturerName = "Generic",
            vendorId = 0x1234,
            productId = 0x5678,
            deviceClass = 0,
            interfaces = listOf(
                RawUsbInterface(8, 6, 80), // Mass Storage
                RawUsbInterface(3, 1, 1),  // HID Keyboard
            ),
        )
        val report = UsbOtgAnalyzer.analyzeHardware(listOf(badUsb))
        assertEquals(UsbRiskLevel.RISK, report.overallLevel)
        assertEquals("Risk", report.devices[0].statusLabel)
        assertEquals("Keyboard emulation detected", report.devices[0].note)
    }

    @Test
    fun usb_analyzeHardware_cableExposingHidKeyboardFlagsRisk() {
        val cable = RawUsbDevice(
            productName = "USB-C Charge Cable",
            manufacturerName = "Generic",
            vendorId = 0x05AC,
            productId = 0x12A8,
            deviceClass = 0,
            interfaces = listOf(RawUsbInterface(3, 1, 1)),
        )
        val report = UsbOtgAnalyzer.analyzeHardware(listOf(cable))
        assertEquals(UsbRiskLevel.RISK, report.overallLevel)
        assertEquals("Keyboard emulation detected", report.devices[0].note)
    }

    @Test
    fun usb_analyzeHardware_adbDebugInterfaceFlagsReview() {
        val phone = RawUsbDevice(
            productName = "Pixel 9",
            manufacturerName = "Google",
            vendorId = 0x18D1,
            productId = 0x4EE7,
            deviceClass = 0,
            interfaces = listOf(RawUsbInterface(255, 0x42, 0x01)),
        )
        val report = UsbOtgAnalyzer.analyzeHardware(listOf(phone))
        assertEquals(UsbRiskLevel.REVIEW, report.overallLevel)
        assertEquals("Review", report.devices[0].statusLabel)
        assertEquals("Active debug interface", report.devices[0].note)
    }

    @Test
    fun drive_detectsAutorunDoubleExtensionAndExecutables() {
        val entries = listOf(
            ScannedFileEntry("notes.txt", "notes.txt", 120),
            ScannedFileEntry("autorun.inf", "autorun.inf", 64),
            ScannedFileEntry("docs/invoice.pdf.exe", "invoice.pdf.exe", 4096),
            ScannedFileEntry("pics/photo.jpg.apk", "photo.jpg.apk", 8192),
            ScannedFileEntry("tools/installer.apk", "installer.apk", 2048),
            ScannedFileEntry("scripts/setup.sh", "setup.sh", 512),
        )
        val report = UsbOtgAnalyzer.analyzeDriveEntries("USB_DRIVE", entries)
        assertEquals(UsbRiskLevel.RISK, report.overallLevel)
        assertEquals(5, report.flags.size)
        assertTrue(report.flags.any { it.path == "autorun.inf" && it.level == UsbRiskLevel.RISK })
        assertTrue(report.flags.any { it.path == "docs/invoice.pdf.exe" && it.reason.contains("Double-extension") })
        assertTrue(report.flags.any { it.path == "pics/photo.jpg.apk" && it.reason.contains("Double-extension") })
        assertTrue(report.flags.any { it.path == "tools/installer.apk" && it.level == UsbRiskLevel.REVIEW })
        assertTrue(report.flags.any { it.path == "scripts/setup.sh" && it.level == UsbRiskLevel.REVIEW })
    }

    @Test
    fun drive_iphoneBackupEncryptedVsUnencrypted() {
        val entries = listOf(ScannedFileEntry("Manifest.plist", "Manifest.plist", 1024))
        val encryptedPlist = "<plist><dict><key>IsEncrypted</key><true/></dict></plist>"
        val cleanReport = UsbOtgAnalyzer.analyzeDriveEntries("Backup", entries, manifestPlistText = encryptedPlist)
        assertEquals(UsbRiskLevel.CLEAN, cleanReport.overallLevel)
        assertEquals(true, cleanReport.backupStatus?.encrypted)
        assertTrue(cleanReport.flags.isEmpty())

        val unencryptedPlist = "<plist><dict><key>IsEncrypted</key><false/></dict></plist>"
        val riskReport = UsbOtgAnalyzer.analyzeDriveEntries("Backup", entries, manifestPlistText = unencryptedPlist)
        assertEquals(UsbRiskLevel.RISK, riskReport.overallLevel)
        assertEquals(false, riskReport.backupStatus?.encrypted)
        assertTrue(riskReport.flags.any { it.reason.contains("Unencrypted") })
    }

    @Test
    fun drive_ndjsonSummaryCountsEntriesAndUniqueDomains() {
        val sample = """
            {"domain":"tracker.example.com","bundleID":"com.example.a"}
            {"domain":"api.example.com","bundleID":"com.example.a"}
            {"domain":"tracker.example.com","bundleID":"com.example.b"}
        """.trimIndent()
        val summary = UsbOtgAnalyzer.summarizeNdjson("report.ndjson", sample)
        assertEquals(3, summary.entryCount)
        assertEquals(2, summary.uniqueDomains)
    }

    @Test
    fun tablet_breakpointAndSidebarResolutionWorkCorrectly() {
        assertEquals(600, TABLET_MIN_WIDTH_DP)
        assertFalse(isTabletLayout(360))
        assertFalse(isTabletLayout(599))
        assertTrue(isTabletLayout(600))
        assertTrue(isTabletLayout(840))
        assertTrue(isTabletLayout(1280))

        assertEquals(listOf("PROTECTION", "USB & NETWORK", "VAULT & TOOLS", "ACCOUNT"), tabletSidebarSections.map { it.title })
        val allIds = tabletSidebarSections.flatMap { it.items }.map { it.id }
        assertEquals(allIds.size, allIds.toSet().size)
        assertTrue("usb-drive-scanner" in allIds)
        assertTrue("device-shield" in allIds)

        assertEquals("tab-home", resolveActiveSidebarId(AppTab.HOME, null, false))
        assertEquals("usb-drive-scanner", resolveActiveSidebarId(AppTab.HOME, NativeToolKind.USB_DRIVE_SCANNER, false))
        assertEquals("tab-apps", resolveActiveSidebarId(AppTab.HOME, NativeToolKind.GHOST_RADAR, false))
        assertEquals("plans", resolveActiveSidebarId(AppTab.HOME, null, true))
    }

    @Test
    fun v240_manifestDirectoryAndVersionAreWired() {
        assertEquals("2.4.0", APP_VERSION_LABEL)
        val gradle = File("build.gradle.kts").readText()
        assertTrue(gradle.contains("versionCode = 24"))
        assertTrue(gradle.contains("""versionName = "2.4.0""""))

        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android.hardware.usb.host""""))
        assertTrue(manifest.contains("""android:required="false""""))
        assertTrue(manifest.contains("""android:resizeableActivity="true""""))

        val entry = ToolDirectory.byId("usb-drive-scanner")
        assertNotNull(entry)
        assertEquals(ToolTarget.NativeTool(NativeToolKind.USB_DRIVE_SCANNER), entry?.target)
        val row = protectionRows.firstOrNull { it.toolId == "usb-drive-scanner" }
        assertNotNull(row)
        assertEquals("Core", row?.tierBadge)
        assertNull(UsbOtgAnalyzer.parseManifestEncryption("bplist00..."))
    }
}
