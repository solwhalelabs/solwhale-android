package com.solwhalelabs.app

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.tools.deviceshield.DeviceHardeningScanner
import com.solwhalelabs.app.tools.deviceshield.DeviceShieldInput
import com.solwhalelabs.app.tools.deviceshield.LockdownChecklist
import com.solwhalelabs.app.tools.deviceshield.LockdownChecklistPrefs
import com.solwhalelabs.app.tools.deviceshield.ShieldCheck
import com.solwhalelabs.app.tools.deviceshield.ShieldLevel
import com.solwhalelabs.app.tools.deviceshield.ShieldPill
import com.solwhalelabs.app.tools.deviceshield.ShieldSettings
import com.solwhalelabs.app.ui.SolWhaleTheme
import com.solwhalelabs.app.ui.protectionRows
import com.solwhalelabs.app.ui.tools.DeviceShieldToolScreen
import com.solwhalelabs.app.ui.tools.openShieldSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SolWhaleDeviceShieldUnitTest {

    @get:Rule
    val rule = createComposeRule()

    private fun locked() = DeviceShieldInput(
        adbEnabled = 0,
        wirelessDebugging = 0,
        developerOptions = 0,
        screenLockSet = true,
        caAliases = listOf("system:1", "system:2"),
        deviceAdmins = emptyList(),
        accessibilityServices = emptyList(),
        vpnActive = false,
    )

    private fun row(input: DeviceShieldInput, check: ShieldCheck) =
        DeviceHardeningScanner.evaluate(input).rows.first { it.check == check }

    @Test
    fun fullyLockedPhone_isHundredAndLocked() {
        val report = DeviceHardeningScanner.evaluate(locked())
        assertEquals(10, report.rows.size)
        assertEquals(ShieldCheck.entries.toList(), report.rows.map { it.check })
        assertEquals(100, report.level)
        assertEquals(ShieldLevel.LOCKED, report.status)
        assertEquals(0, report.attentionCount)
        assertEquals(10, report.lockedCount)
        assertEquals(ShieldPill.LOCKED, row(locked(), ShieldCheck.USB_DEBUGGING).pill)
        assertEquals(ShieldPill.NONE, row(locked(), ShieldCheck.USER_CERTIFICATES).pill)
        assertEquals(ShieldPill.NONE, row(locked(), ShieldCheck.VPN).pill)
    }

    @Test
    fun usbAndWirelessDebugging_flagExposed() {
        val usb = row(locked().copy(adbEnabled = 1), ShieldCheck.USB_DEBUGGING)
        assertEquals(ShieldPill.EXPOSED, usb.pill)
        assertEquals(ShieldSettings.DEVELOPER, usb.check.settings)
        assertTrue(usb.needsAttention)

        val wifi = row(locked().copy(wirelessDebugging = 1), ShieldCheck.WIRELESS_DEBUGGING)
        assertEquals(ShieldPill.EXPOSED, wifi.pill)
        assertEquals(ShieldSettings.DEVELOPER, wifi.check.settings)

        val report = DeviceHardeningScanner.evaluate(locked().copy(adbEnabled = 1, wirelessDebugging = 1))
        assertEquals(60, report.level)
        assertEquals(ShieldLevel.EXPOSED, report.status)
        assertEquals(2, report.attentionCount)
    }

    @Test
    fun developerOptionsAndScreenLock_rules() {
        assertEquals(ShieldPill.EXPOSED, row(locked().copy(developerOptions = 1), ShieldCheck.DEVELOPER_OPTIONS).pill)
        assertEquals(92, DeviceHardeningScanner.evaluate(locked().copy(developerOptions = 1)).level)

        val noLock = row(locked().copy(screenLockSet = false), ShieldCheck.SCREEN_LOCK)
        assertEquals(ShieldPill.EXPOSED, noLock.pill)
        assertEquals("No screen lock", noLock.subtitle)
        assertEquals(ShieldSettings.SECURITY, noLock.check.settings)
        assertEquals(75, DeviceHardeningScanner.evaluate(locked().copy(screenLockSet = false)).level)
    }

    @Test
    fun userCertificates_onlyCountUserAliases() {
        assertEquals(
            listOf("user:abc", " user:def"),
            DeviceHardeningScanner.userCertificateAliases(listOf("system:1", "user:abc", " user:def")),
        )
        val one = row(locked().copy(caAliases = listOf("system:9", "user:abc")), ShieldCheck.USER_CERTIFICATES)
        assertEquals(ShieldPill.EXPOSED, one.pill)
        assertEquals("1 added certificate", one.subtitle)
        assertEquals(listOf("abc"), one.items)
        assertEquals(ShieldSettings.SECURITY, one.check.settings)

        val two = row(locked().copy(caAliases = listOf("user:a", "user:b")), ShieldCheck.USER_CERTIFICATES)
        assertEquals("2 added certificates", two.subtitle)
        assertTrue(two.weight > one.weight)
    }

    @Test
    fun adminsAccessibilityAndVpn_showActive() {
        val admins = row(locked().copy(deviceAdmins = listOf("com.example.mdm")), ShieldCheck.DEVICE_ADMINS)
        assertEquals(ShieldPill.ACTIVE, admins.pill)
        assertEquals("1 admin app", admins.subtitle)
        assertEquals(listOf("com.example.mdm"), admins.items)

        val a11y = row(locked().copy(accessibilityServices = listOf("Reader", "Talk")), ShieldCheck.ACCESSIBILITY)
        assertEquals(ShieldPill.ACTIVE, a11y.pill)
        assertEquals("2 services enabled", a11y.subtitle)
        assertEquals(ShieldSettings.ACCESSIBILITY, a11y.check.settings)

        val vpn = row(locked().copy(vpnActive = true), ShieldCheck.VPN)
        assertEquals(ShieldPill.ACTIVE, vpn.pill)
        assertEquals(ShieldSettings.VPN, vpn.check.settings)

        val report = DeviceHardeningScanner.evaluate(
            locked().copy(deviceAdmins = listOf("a"), accessibilityServices = listOf("b"), vpnActive = true),
        )
        assertEquals(83, report.level)
        assertEquals(ShieldLevel.REVIEW, report.status)
        assertEquals(3, report.attentionCount)
    }

    @Test
    fun unreadableValues_areUnknownAndDoNotPenalise() {
        val report = DeviceHardeningScanner.evaluate(
            DeviceShieldInput(null, null, null, null, null, null, null, null, null, null),
        )
        assertTrue(report.rows.all { it.pill == ShieldPill.UNKNOWN })
        assertEquals(100, report.level)
        assertEquals(0, report.attentionCount)
        assertEquals(ShieldLevel.REVIEW, report.status)
    }

    @Test
    fun worstCase_levelNeverBelowZero() {
        val report = DeviceHardeningScanner.evaluate(
            DeviceShieldInput(
                adbEnabled = 1,
                wirelessDebugging = 1,
                developerOptions = 1,
                screenLockSet = false,
                caAliases = listOf("user:a", "user:b", "user:c"),
                deviceAdmins = listOf("x", "y"),
                accessibilityServices = listOf("s"),
                vpnActive = true,
            ),
        )
        assertTrue(report.level in 0..100)
        assertEquals(ShieldLevel.EXPOSED, report.status)
        assertEquals(8, report.attentionCount)
    }

    @Test
    fun reader_runsWithoutCrashingAndReturnsEightRows() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val input = DeviceHardeningScanner.read(context)
        val report = DeviceHardeningScanner.evaluate(input)
        assertEquals(10, report.rows.size)
        assertTrue(report.level in 0..100)
    }

    @Test
    fun settingsDeepLinks_openTargetThenFallBackToSettings() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val app = shadowOf(context as android.app.Application)
        openShieldSettings(context, ShieldSettings.DEVELOPER)
        assertEquals(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, app.nextStartedActivity?.action)
        openShieldSettings(context, ShieldSettings.SECURITY)
        assertEquals(Settings.ACTION_SECURITY_SETTINGS, app.nextStartedActivity?.action)
        openShieldSettings(context, ShieldSettings.ACCESSIBILITY)
        assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, app.nextStartedActivity?.action)
        openShieldSettings(context, ShieldSettings.VPN)
        assertEquals(Settings.ACTION_VPN_SETTINGS, app.nextStartedActivity?.action)
        openShieldSettings(context, ShieldSettings.NONE)
        assertEquals(null, app.nextStartedActivity)
    }

    @Test
    fun lockdownChecklist_hasFourShortItemsAndPersistsLocally() {
        assertEquals(4, LockdownChecklist.items.size)
        LockdownChecklist.items.forEach { assertTrue(it.label.split(" ").size in 3..5) }
        assertEquals("0 of 4 done", LockdownChecklist.progressLabel(emptySet()))
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = LockdownChecklistPrefs(context)
        val after = prefs.toggle("usb_locked")
        assertTrue("usb_locked" in after)
        assertTrue("usb_locked" in LockdownChecklistPrefs(context).doneIds())
        assertFalse("usb_locked" in prefs.toggle("usb_locked"))
        assertEquals("1 of 4 done", LockdownChecklist.progressLabel(setOf("revoke_debug", "unknown")))
    }

    @Test
    fun deviceShield_isWiredIntoToolsListAsCore() {
        assertEquals(ToolTarget.NativeTool(NativeToolKind.DEVICE_SHIELD), ToolDirectory.byId("device-shield")?.target)
        val suiteRow = protectionRows.firstOrNull { it.toolId == "device-shield" }
        assertNotNull(suiteRow)
        assertEquals("Core", suiteRow!!.tierBadge)
        assertTrue("device-shield" in ToolDirectory.search("wireless debugging").map { it.id })
        assertTrue("device-shield" in ToolDirectory.search("lockdown").map { it.id })
    }

    @Test
    fun deviceShieldScreen_rendersChecksAndChecklist() {
        rule.setContent {
            SolWhaleTheme {
                DeviceShieldToolScreen(onClose = {})
            }
        }
        rule.onNodeWithText("Device Shield").assertExists()
        rule.onNodeWithText("USB debugging").assertExists()
        rule.onNodeWithText("Wireless debugging").assertExists()
        rule.onNodeWithText("Screen lock").assertExists()
        rule.onNodeWithText("User certificates").assertExists()
        rule.onNodeWithText("Device admins").assertExists()
        rule.onNodeWithText("Lockdown checklist").assertExists()
        rule.onNodeWithText("Revoke USB debugging keys").assertExists()
        assertTrue(rule.onAllNodesWithText("On-device checks").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun deviceShieldCopy_hasNoBannedWordsOrNetworkCalls() {
        val banned = listOf(
            "\\bguarantee", "\\baudit", "\\bfinding", "\\bbeta\\b", "\\bfree\\b", "\\bpublic",
            "\\bexclusive\\b", "\\bsafe\\b", "\\bsafety\\b", "\\bverified\\b", "coming soon",
            "\\bvip\\b", "\\bprivate\\b", "\\bscores?\\b",
        ).map { Regex(it, RegexOption.IGNORE_CASE) }
        val files = listOf(
            "src/main/java/com/solwhalelabs/app/tools/deviceshield/DeviceHardeningScanner.kt",
            "src/main/java/com/solwhalelabs/app/tools/deviceshield/LockdownChecklistPrefs.kt",
            "src/main/java/com/solwhalelabs/app/ui/tools/DeviceShieldToolScreen.kt",
        )
        val literal = Regex("\"((?:[^\"\\\\\n]|\\\\.)*)\"")
        for (path in files) {
            val text = java.io.File(path).readText()
            assertFalse(path, text.contains("http://") || text.contains("https://") || text.contains("HttpURLConnection") || text.contains("OkHttp"))
            literal.findAll(text).forEach { m ->
                banned.forEach { b -> assertFalse(path + ": " + m.groupValues[1], b.containsMatchIn(m.groupValues[1])) }
            }
        }
    }

    @Test
    fun lockdownChecklist_autoResolvesWhenDebuggingAndAdminsLocked() {
        val clean = DeviceHardeningScanner.evaluate(
            DeviceShieldInput(
                adbEnabled = 0,
                wirelessDebugging = 0,
                developerOptions = 0,
                screenLockSet = true,
                caAliases = emptyList(),
                deviceAdmins = emptyList(),
                accessibilityServices = emptyList(),
                vpnActive = true,
            ),
        )
        val resolved = LockdownChecklist.autoResolvedIds(clean)
        assertTrue("revoke_debug" in resolved)
        assertTrue("review_admins" in resolved)
        assertFalse("backup_encrypted" in resolved)

        val exposed = DeviceHardeningScanner.evaluate(
            DeviceShieldInput(
                adbEnabled = 1,
                wirelessDebugging = 0,
                developerOptions = 1,
                screenLockSet = true,
                caAliases = emptyList(),
                deviceAdmins = listOf("com.example.admin"),
                accessibilityServices = emptyList(),
                vpnActive = false,
            ),
        )
        assertTrue(LockdownChecklist.autoResolvedIds(exposed).isEmpty())
    }

    @Test
    fun lockdownChecklist_everyItemHasShortToggleGuideAndMarkDoneIsIdempotent() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = LockdownChecklistPrefs(ctx)
        for (item in LockdownChecklist.items) {
            assertTrue("Missing toggle guide for ${item.id}", item.toggleGuide.isNotBlank())
        }
        val first = prefs.markDone("backup_encrypted")
        val second = prefs.markDone("backup_encrypted")
        assertTrue("backup_encrypted" in first)
        assertEquals(first, second)
    }

    @Test
    fun deviceShieldScreen_showsFixAllAndFixPills() {
        rule.setContent {
            SolWhaleTheme {
                DeviceShieldToolScreen(onClose = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Fix All").assertExists()
        assertTrue(rule.onAllNodesWithText("Fix").fetchSemanticsNodes().size >= 4)
    }
}
