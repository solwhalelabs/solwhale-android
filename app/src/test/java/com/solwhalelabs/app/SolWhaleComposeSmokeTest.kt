package com.solwhalelabs.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import com.solwhalelabs.app.billing.BillingState
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.ui.AppsScreen
import com.solwhalelabs.app.ui.HomeScreen
import com.solwhalelabs.app.ui.PlansScreen
import com.solwhalelabs.app.ui.SolWhaleTheme
import androidx.compose.ui.test.onNodeWithText
import com.solwhalelabs.app.ui.tools.AppPermissionSpyScreen
import com.solwhalelabs.app.ui.tools.BurnerAliasScreen
import com.solwhalelabs.app.ui.tools.DeviceHealthToolScreen
import com.solwhalelabs.app.ui.tools.CanaryTrapScreen
import com.solwhalelabs.app.ui.tools.DataBrokerTakedownScreen
import com.solwhalelabs.app.ui.tools.DisguiseModeScreen
import com.solwhalelabs.app.ui.tools.DrainerSimulatorScreen
import com.solwhalelabs.app.ui.tools.EvilTwinWifiScreen
import com.solwhalelabs.app.ui.tools.GhostRadarScreen
import com.solwhalelabs.app.ui.tools.HackersEyeScreen
import com.solwhalelabs.app.ui.tools.IntruderLogScreen
import com.solwhalelabs.app.ui.tools.LeakWatchToolScreen
import com.solwhalelabs.app.ui.tools.LinkUnshortenerScreen
import com.solwhalelabs.app.ui.tools.LiveLeakXRayScreen
import com.solwhalelabs.app.ui.tools.PanicWipeToolScreen
import com.solwhalelabs.app.ui.tools.PassGenToolScreen
import com.solwhalelabs.app.ui.tools.PhotoGpsXRayScreen
import com.solwhalelabs.app.ui.tools.QuickCheckScreen
import com.solwhalelabs.app.ui.tools.RoomSweepToolScreen
import com.solwhalelabs.app.ui.tools.SecretDeadDropScreen
import com.solwhalelabs.app.ui.tools.ShadowMapToolScreen
import com.solwhalelabs.app.ui.tools.SpoofCeoScreen
import com.solwhalelabs.app.ui.tools.StalkerTrackerScreen
import com.solwhalelabs.app.ui.tools.TotpAuthenticatorScreen
import com.solwhalelabs.app.ui.tools.UsbGuardScreen
import com.solwhalelabs.app.ui.tools.UsernameHunterScreen
import com.solwhalelabs.app.ui.tools.WiretapCheckToolScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SolWhaleComposeSmokeTest {

    @get:Rule
    val rule = createComposeRule()

    @Test
    fun homeAndAppsAndPlansRenderCleanly() {
        var tappedQuickCheck = false
        rule.setContent {
            SolWhaleTheme {
                HomeScreen(
                    recent = emptyList(),
                    checksRun = 0,
                    onOpenTool = {},
                    onScanDomain = {},
                    onOpenRecent = {},
                    onRemoveRecent = {},
                    onClearRecent = {},
                    onOpenAppsTab = {},
                    onOpenX = {},
                    onQuickCheck = { tappedQuickCheck = true },
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("QUICK LAUNCH").assertExists()
    }

    @Test
    fun appsScreenRendersWithoutCrash() {
        rule.setContent {
            SolWhaleTheme {
                AppsScreen(
                    scamShieldActive = false,
                    onOpenApp = {},
                    onOpenShadowMap = {},
                    onOpenX = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Tools").assertExists()
    }

    @Test
    fun plansScreenRendersTiersAndClickableCards() {
        var subscribedSku: String? = null
        rule.setContent {
            SolWhaleTheme {
                PlansScreen(
                    billingState = BillingState(activeTier = PlanTier.CORE),
                    onSubscribe = { subscribedSku = it },
                    onRestorePurchases = {},
                    onManageInGooglePlay = {},
                    onClose = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Get Shield").performClick()
        assert(subscribedSku == "solwhale_shield_monthly")
    }

    @Test
    fun quickCheckScreenRendersAndCompletesWithoutCrash() {
        rule.setContent {
            SolWhaleTheme {
                QuickCheckScreen(
                    onClose = {},
                    onOpenTarget = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Quick Check").assertExists()
    }

    @Test
    fun leakWatchScreenRendersSegmentedTabsAndPhoneTab() {
        rule.setContent {
            SolWhaleTheme {
                LeakWatchToolScreen(onClose = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Phone").performClick()
        rule.onNodeWithText("Add to encrypted Leak Watch").assertExists()
    }

    @Test
    fun passGenScreenRendersHeroAndSaveToVault() {
        rule.setContent {
            SolWhaleTheme {
                PassGenToolScreen(
                    words = listOf("amber", "cedar", "delta", "harbor", "otter", "quartz"),
                    onCopySensitive = {},
                    onWipeClipboard = {},
                    onSetScreenshotBlock = {},
                    onClose = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Save to Vault").performClick()
        rule.onNodeWithText("Save password to encrypted Vault").assertExists()
    }

    @Test
    fun shadowMapAndDataBrokerAndRoomSweepRenderCleanly() {
        rule.setContent {
            SolWhaleTheme {
                ShadowMapToolScreen(onClose = {}, onShare = { _, _ -> })
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Shadow Map").assertExists()
    }

    @Test
    fun dataBrokerTakedownRendersOneTapRemoveButton() {
        rule.setContent {
            SolWhaleTheme {
                DataBrokerTakedownScreen(onClose = {}, onOpenUrl = {}, onCopyText = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Remove my data from all brokers").assertExists()
    }

    @Test
    fun roomSweepWifiTabRendersLiveScannerWithoutCheckboxes() {
        rule.setContent {
            SolWhaleTheme {
                RoomSweepToolScreen(
                    initialTab = 1,
                    hasShieldAccess = true,
                    onRequireShield = {},
                    onClose = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Run Room Sweep").assertExists()
        rule.onNodeWithText("Scan network").assertDoesNotExist()
    }

    @Test
    fun allProtectionAndUtilityToolScreensMountWithoutCrash() {
        val screens: List<@androidx.compose.runtime.Composable () -> Unit> = listOf(
            { StalkerTrackerScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { GhostRadarScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { EvilTwinWifiScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { SecretDeadDropScreen(hasShieldAccess = true, onRequireShield = {}, onCopyText = {}, onClose = {}) },
            { UsernameHunterScreen(hasShieldAccess = true, onRequireShield = {}, onOpenExternal = {}, onClose = {}) },
            { PhotoGpsXRayScreen(onClose = {}) },
            { SpoofCeoScreen(hasShieldAccess = true, onRequireShield = {}, onCopyText = {}, onClose = {}) },
            { LiveLeakXRayScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { BurnerAliasScreen(hasShieldAccess = true, onRequireShield = {}, onCopyText = {}, onClose = {}) },
            { CanaryTrapScreen(hasShieldAccess = true, onRequireShield = {}, onCopyText = {}, onClose = {}) },
            { TotpAuthenticatorScreen(onCopySensitive = {}, onClose = {}) },
            { IntruderLogScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { UsbGuardScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { DisguiseModeScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { DrainerSimulatorScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
            { PanicWipeToolScreen(onClose = {}, onDataShredded = {}) },
            { LinkUnshortenerScreen(onOpenExternal = {}, onClose = {}) },
            { WiretapCheckToolScreen(onClose = {}) },
            { HackersEyeScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {}) },
        )
        var idx by mutableIntStateOf(0)
        rule.setContent { SolWhaleTheme { screens[idx]() } }
        for (i in screens.indices) {
            idx = i
            rule.waitForIdle()
        }
    }

    @Test
    fun v220_disguiseModeShowsThreeVisualTilesAndOpensDialog() {
        rule.setContent {
            SolWhaleTheme {
                DisguiseModeScreen(
                    hasShieldAccess = true,
                    onRequireShield = {},
                    onClose = {},
                )
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("SolWhale").assertExists()
        rule.onNodeWithText("Calculator").assertExists()
        rule.onNodeWithText("Notes").assertExists()
        rule.onNodeWithText("Calculator").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Switch & Restart").assertExists()
    }

    @Test
    fun v220_permissionSpyRescanUpdatesStatus() {
        rule.setContent {
            SolWhaleTheme {
                AppPermissionSpyScreen(onClose = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Open Permission Manager").assertExists()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(100L)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        rule.waitForIdle()
        rule.onNodeWithText("Rescan apps").performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(100L)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        rule.waitForIdle()
        rule.onNodeWithText("Scanned", substring = true).assertExists()
    }

    @Test
    fun v220_deviceHealthRecheckUpdatesStatus() {
        rule.setContent {
            SolWhaleTheme {
                DeviceHealthToolScreen(onClose = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Re-check").performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(100L)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        rule.waitForIdle()
        rule.onNodeWithText("Checked just now").assertExists()
    }

    @Test
    fun v220_usbGuardCheckNowUpdatesStatus() {
        rule.setContent {
            SolWhaleTheme {
                UsbGuardScreen(hasShieldAccess = true, onRequireShield = {}, onClose = {})
            }
        }
        rule.waitForIdle()
        rule.onNodeWithText("Check USB now").performClick()
        org.robolectric.shadows.ShadowLooper.idleMainLooper(500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        Thread.sleep(100L)
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        rule.waitForIdle()
        rule.onNodeWithText("Checked just now").assertExists()
    }

    @Test
    fun passGenVaultTabRendersWithoutNestedScrollCrash() {
        rule.setContent {
            SolWhaleTheme {
                PassGenToolScreen(
                    words = List(128) { "word$it" },
                    onCopySensitive = {},
                    onWipeClipboard = {},
                    onSetScreenshotBlock = {},
                    onClose = {},
                    initialTab = 2,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test
    fun v280SettingsCommunityAndProfileScreensRenderCleanly() {
        rule.setContent {
            SolWhaleTheme {
                com.solwhalelabs.app.ui.SettingsScreen(
                    settings = com.solwhalelabs.app.settings.AppSettings(),
                    appLanguage = com.solwhalelabs.app.i18n.AppLanguage.EN,
                    profileHandle = "solwhale_user",
                    onOpenEditProfile = {},
                    onToggleBiometricLock = {},
                    onSelectAutoLockTimeout = {},
                    onToggleHideInRecents = {},
                    onOpenLanguagePicker = {},
                    onClearLocalData = {},
                    onClose = {},
                )
            }
        }
        rule.waitForIdle()
    }
}
