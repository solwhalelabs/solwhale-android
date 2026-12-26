package com.solwhalelabs.app.ui

import com.solwhalelabs.app.ui.tools.SolWhaleSwitch

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import com.solwhalelabs.app.auth.AuthApiClient
import com.solwhalelabs.app.auth.EntitlementTier
import com.solwhalelabs.app.auth.PasskeyClient
import com.solwhalelabs.app.auth.PasskeyMessages
import com.solwhalelabs.app.auth.PasskeyOutcome
import com.solwhalelabs.app.auth.AuthCallbackResult
import com.solwhalelabs.app.auth.OAuthPkceStore
import com.solwhalelabs.app.auth.AuthResult
import com.solwhalelabs.app.auth.AuthSession
import com.solwhalelabs.app.billing.BillingProducts
import com.solwhalelabs.app.billing.PlanTier
import kotlinx.coroutines.launch
import com.solwhalelabs.app.billing.BillingState
import com.solwhalelabs.app.tools.scam.ScamShieldPrefs
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.InputGuard
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
import com.solwhalelabs.app.data.ScanInputDetector
import com.solwhalelabs.app.data.ShareText
import com.solwhalelabs.app.data.SolWhaleApi
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry
import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.i18n.AppLanguage
import com.solwhalelabs.app.i18n.LanguagePickerDialog
import com.solwhalelabs.app.i18n.LanguageStore
import com.solwhalelabs.app.i18n.LocalAppStrings
import com.solwhalelabs.app.i18n.stringsFor
import com.solwhalelabs.app.ui.tools.AppPermissionSpyScreen
import com.solwhalelabs.app.ui.tools.CanaryTrapScreen
import com.solwhalelabs.app.ui.tools.DataBrokerTakedownScreen
import com.solwhalelabs.app.ui.tools.EvilTwinWifiScreen
import com.solwhalelabs.app.ui.tools.HackersEyeScreen
import com.solwhalelabs.app.ui.tools.MicCameraTripwireScreen
import com.solwhalelabs.app.ui.tools.BurnerAliasScreen
import com.solwhalelabs.app.ui.tools.DisguiseModeScreen
import com.solwhalelabs.app.ui.tools.DrainerSimulatorScreen
import com.solwhalelabs.app.ui.tools.IntruderLogScreen
import com.solwhalelabs.app.ui.tools.StalkerTrackerScreen
import com.solwhalelabs.app.ui.tools.GhostRadarScreen
import com.solwhalelabs.app.ui.tools.LiveLeakXRayScreen
import com.solwhalelabs.app.ui.tools.PhotoGpsXRayScreen
import com.solwhalelabs.app.ui.tools.SecretDeadDropScreen
import com.solwhalelabs.app.ui.tools.SpoofCeoScreen
import com.solwhalelabs.app.ui.tools.UsbGuardScreen
import com.solwhalelabs.app.ui.tools.UsernameHunterScreen
import com.solwhalelabs.app.ui.tools.LeakWatchToolScreen
import com.solwhalelabs.app.ui.tools.LinkUnshortenerScreen
import com.solwhalelabs.app.ui.tools.PanicWipeToolScreen
import com.solwhalelabs.app.ui.tools.ShadowMapToolScreen
import com.solwhalelabs.app.ui.tools.TotpAuthenticatorScreen
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.ui.tools.ExifStripperToolScreen
import com.solwhalelabs.app.ui.tools.PassGenToolScreen
import com.solwhalelabs.app.ui.tools.QrDetonatorToolScreen
import com.solwhalelabs.app.ui.tools.ScamScannerToolScreen
import com.solwhalelabs.app.ui.tools.WifiRadarToolScreen
import com.solwhalelabs.app.ui.tools.PasswordLeakToolScreen
import com.solwhalelabs.app.ui.tools.FakeEmailToolScreen
import com.solwhalelabs.app.ui.tools.DeviceHealthToolScreen
import com.solwhalelabs.app.ui.tools.DeviceShieldToolScreen
import com.solwhalelabs.app.ui.tools.UsbDriveScannerToolScreen
import com.solwhalelabs.app.ui.tools.RoomSweepToolScreen
import com.solwhalelabs.app.settings.AppLockPolicy
import com.solwhalelabs.app.settings.AppSettingsStore
import com.solwhalelabs.app.settings.AutoLockTimeout
import com.solwhalelabs.app.settings.CommunityProfileStore
import com.solwhalelabs.app.ui.tools.SecureScreenCounter
import com.solwhalelabs.app.ui.tools.WiretapCheckToolScreen

const val APP_VERSION_LABEL = com.solwhalelabs.app.BuildConfig.VERSION_NAME

enum class AppTab(val label: String, val glyph: Glyph) {
    HOME("Home", Glyph.HOME),
    SCAN("Scan", Glyph.SCAN),
    APPS("Tools", Glyph.APPS),
    COMMUNITY("Community", Glyph.COMMUNITY),
    ACCOUNT("Account", Glyph.ACCOUNT),
}

/** Platform actions supplied by MainActivity. */
class AppActions(
    val onOpenExternal: (String) -> Unit,
    val onOpenEmail: (String) -> Unit,
    val onShare: (String, String) -> Unit,
    val onShareImage: (Uri) -> Unit,
    val isAppInstalled: (String) -> Boolean,
    val onLaunchApp: (String) -> Boolean,
    val loadRecent: () -> List<RecentCheck>,
    val loadChecksRun: () -> Int,
    val recordCheck: (String, String) -> Pair<List<RecentCheck>, Int>,
    val removeRecentCheck: (RecentCheck) -> List<RecentCheck>,
    val clearRecentChecks: () -> Unit,
    val loadRecentRisks: () -> Map<String, Boolean> = { emptyMap() },
    val recordRecentRisk: (String, String, Boolean) -> Unit = { _, _, _ -> },
    val loadLastScanRisk: () -> Boolean = { false },
    val saveLastScanRisk: (Boolean) -> Unit = {},
    val loadLastDeviceExposure: () -> Int? = { null },
    val saveLastDeviceExposure: (Int) -> Unit = {},
    val passgenWords: List<String>,
    val onCopySensitive: (String) -> Unit,
    val onWipeClipboard: (String) -> Unit,
    val onSetScreenshotBlock: (Boolean) -> Unit,
    val onOpenCustomTab: (String) -> Unit,
    val billingState: StateFlow<BillingState> = MutableStateFlow(BillingState()),
    val onSubscribe: (String) -> Unit = {},
    val onRestorePurchases: () -> Unit = {},
    val onClearBillingStatus: () -> Unit = {},
    val authClient: AuthApiClient = AuthApiClient(),
    val loadAuthSession: () -> AuthSession? = { null },
    val saveAuthSession: (AuthSession) -> Unit = {},
    val clearAuthSession: () -> Unit = {},
    val authCallbackFlow: StateFlow<AuthCallbackResult?> = MutableStateFlow(null),
    val onConsumeAuthCallback: () -> Unit = {},
)

@Composable
fun SolWhaleApp(actions: AppActions) {
    val context = LocalContext.current
    val languageStore = remember(context) { LanguageStore(context) }
    var appLanguage by remember { mutableStateOf(languageStore.load()) }
    var showLanguagePicker by remember { mutableStateOf(false) }
    val layoutDir = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
    CompositionLocalProvider(
        LocalAppStrings provides stringsFor(appLanguage),
        LocalLayoutDirection provides layoutDir,
    ) {
        if (showLanguagePicker) {
            LanguagePickerDialog(
                current = appLanguage,
                onSelect = {
                    appLanguage = it
                    languageStore.save(it)
                },
                onDismiss = { showLanguagePicker = false },
            )
        }
        SolWhaleAppContent(
            actions = actions,
            appLanguage = appLanguage,
            onOpenLanguagePicker = { showLanguagePicker = true },
        )
    }
}

@Composable
private fun SolWhaleAppContent(
    actions: AppActions,
    appLanguage: AppLanguage,
    onOpenLanguagePicker: () -> Unit,
    scrollState: ScrollState = rememberScrollState(),
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var webTarget by remember { mutableStateOf<WebTarget?>(null) }
    var activeNativeTool by remember { mutableStateOf<NativeToolKind?>(null) }
    var activeScanner by remember { mutableStateOf<ScannerLaunch?>(null) }
    var scannerNonce by remember { mutableIntStateOf(0) }
    val billingState by actions.billingState.collectAsState()
    var showPlans by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showProfileEditor by remember { mutableStateOf(false) }
    val settingsStore = remember(context) { AppSettingsStore(context) }
    var appSettings by remember { mutableStateOf(settingsStore.load()) }
    val profileStore = remember(context) { CommunityProfileStore(context) }
    var communityProfile by remember { mutableStateOf(profileStore.load()) }
    var appLocked by remember {
        mutableStateOf(
            AppLockPolicy.shouldLock(
                lockEnabled = appSettings.biometricLockEnabled,
                timeout = appSettings.autoLockTimeout,
                backgroundedAtMs = settingsStore.lastBackgroundedAt(),
                nowMs = System.currentTimeMillis(),
                isColdStart = true,
            ),
        )
    }
    val appLifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(appLifecycleOwner, appSettings.biometricLockEnabled, appSettings.autoLockTimeout) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    if (appSettings.biometricLockEnabled) {
                        settingsStore.recordBackgroundedAt(System.currentTimeMillis())
                    }
                }
                Lifecycle.Event.ON_START -> {
                    if (AppLockPolicy.shouldLock(
                            lockEnabled = appSettings.biometricLockEnabled,
                            timeout = appSettings.autoLockTimeout,
                            backgroundedAtMs = settingsStore.lastBackgroundedAt(),
                            nowMs = System.currentTimeMillis(),
                            isColdStart = false,
                        )
                    ) {
                        appLocked = true
                    }
                }
                else -> Unit
            }
        }
        appLifecycleOwner.lifecycle.addObserver(obs)
        onDispose { appLifecycleOwner.lifecycle.removeObserver(obs) }
    }
    var upgradeFeature by remember { mutableStateOf<Pair<String, PlanTier>?>(null) }
    var scamShieldActive by remember { mutableStateOf(ScamShieldPrefs(context).isActive()) }
    var authSession by remember { mutableStateOf(actions.loadAuthSession()) }
    val effectiveTier = EntitlementTier.effectiveTier(billingState.activeTier, authSession?.entitlementTier)
    val hasShieldAccess = effectiveTier.hasShieldAccess
    val hasCommandAccess = effectiveTier.rank >= PlanTier.COMMAND.rank
    var authCallbackError by remember { mutableStateOf<String?>(null) }
    var syncingSession by remember { mutableStateOf(false) }
    val homeScrollState = rememberScrollState()
    val appsScrollState = rememberScrollState()
    val accountScrollState = rememberScrollState()
    val pendingCallback by actions.authCallbackFlow.collectAsState()

    fun signOut() {
        actions.clearAuthSession()
        authSession = null
        showPlans = false
        activeNativeTool = null
        activeScanner = null
        webTarget = null
    }

    LaunchedEffect(pendingCallback) {
        when (val cb = pendingCallback) {
            is AuthCallbackResult.Code -> {
                actions.onConsumeAuthCallback()
                val verifier = OAuthPkceStore.consumeVerifier(cb.state)
                if (verifier == null) {
                    authCallbackError = "Sign-in session expired. Please try again."
                } else {
                    syncingSession = true
                    when (val ex = actions.authClient.exchangeOAuthCode(cb.code, verifier, cb.state)) {
                        is AuthResult.Ok -> {
                            actions.saveAuthSession(ex.data)
                            authSession = ex.data
                            authCallbackError = null
                        }
                        is AuthResult.Err -> {
                            authCallbackError = ex.message
                        }
                    }
                    syncingSession = false
                }
            }
            is AuthCallbackResult.Error -> {
                authCallbackError = cb.message
                actions.onConsumeAuthCallback()
            }
            else -> Unit
        }
    }

    LaunchedEffect(authSession?.token) {
        val current = authSession ?: return@LaunchedEffect
        syncingSession = current.email.isBlank()
        try {
            when (val me = actions.authClient.me(current.token)) {
                is AuthResult.Ok -> {
                    val synced = current.copy(
                        email = me.data.email.ifBlank { current.email },
                        marketingOptIn = me.data.marketingOptIn,
                        xUsername = me.data.xUsername ?: current.xUsername,
                        authProvider = me.data.authProvider,
                        needsEmail = me.data.needsEmail,
                        entitlementTier = me.data.entitlementTier,
                    )
                    actions.saveAuthSession(synced)
                    authSession = synced
                }
                is AuthResult.Err -> {
                    if (me.isUnauthorized) signOut()
                }
            }
        } finally {
            syncingSession = false
        }
    }

    if (appLocked) {
        AppLockOverlay(
            onUnlocked = {
                settingsStore.clearBackgroundedAt()
                appLocked = false
            },
        )
        return
    }

    val signedIn = authSession
    if (signedIn == null) {
        SignInScreen(
            authClient = actions.authClient,
            externalError = authCallbackError,
            onClearExternalError = { authCallbackError = null },
            onContinueWithGoogle = { actions.onOpenExternal(AuthApiClient.buildOAuthStartUrl("google")) },
            onContinueWithGitHub = { actions.onOpenExternal(AuthApiClient.buildOAuthStartUrl("github")) },
            onSignedIn = { session ->
                actions.saveAuthSession(session)
                authSession = session
                authCallbackError = null
            },
            onOpenExternal = actions.onOpenExternal,
            onOpenLanguagePicker = onOpenLanguagePicker,
        )
        return
    }
    if (!communityProfile.profileSetupComplete || showProfileEditor) {
        val suggested = signedIn.xUsername?.ifBlank { null }
            ?: signedIn.email.substringBefore("@").ifBlank { "whale" }
        if (showProfileEditor && communityProfile.profileSetupComplete) {
            BackHandler { showProfileEditor = false }
        }
        ProfileSetupScreen(
            initialProfile = communityProfile,
            suggestedHandle = suggested,
            isEditing = showProfileEditor && communityProfile.profileSetupComplete,
            onSave = { handle, colorHex, bio, photoPath ->
                communityProfile = profileStore.save(handle, colorHex, bio, photoPath)
                showProfileEditor = false
            },
            onClose = if (showProfileEditor && communityProfile.profileSetupComplete) {
                { showProfileEditor = false }
            } else null,
        )
        return
    }

    if (signedIn.needsEmail || (!syncingSession && signedIn.email.isBlank())) {
        CompleteEmailScreen(
            session = signedIn,
            authClient = actions.authClient,
            onCompleted = { completed ->
                actions.saveAuthSession(completed)
                authSession = completed
            },
            onSignOut = ::signOut,
            onOpenExternal = actions.onOpenExternal,
        )
        return
    }

    LaunchedEffect(effectiveTier) {
        val req = upgradeFeature
        if (req != null && effectiveTier.rank >= req.second.rank) {
            upgradeFeature = null
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                scamShieldActive = ScamShieldPrefs(context).isActive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(activeTab, activeNativeTool) {
        scamShieldActive = ScamShieldPrefs(context).isActive()
    }
    var scanLaunch by remember { mutableStateOf<ScanLaunch?>(null) }
    var launchNonce by remember { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf(actions.loadRecent()) }
    var recentRisks by remember { mutableStateOf(actions.loadRecentRisks()) }
    var lastScanRisk by remember { mutableStateOf(actions.loadLastScanRisk()) }
    var lastDeviceExposure by remember { mutableStateOf(actions.loadLastDeviceExposure()) }
    fun noteRisk(check: CheckType, target: String, risk: Boolean) {
        val stored = if (check == CheckType.BREACH) target.trim().lowercase() else target.trim()
        if (stored.isBlank() || InputGuard.looksLikeWalletSecret(stored)) return
        actions.recordRecentRisk(check.id, stored, risk)
        actions.saveLastScanRisk(risk)
        recentRisks = actions.loadRecentRisks()
        lastScanRisk = risk
    }
    var checksRun by remember { mutableIntStateOf(actions.loadChecksRun()) }
    val api = remember { SolWhaleApi() }

    fun openWeb(@Suppress("UNUSED_PARAMETER") title: String, url: String) {
        actions.onOpenCustomTab(url)
    }

    fun launchScan(check: CheckType, query: String, autoRun: Boolean) {
        launchNonce += 1
        scanLaunch = ScanLaunch(check, query, autoRun, launchNonce)
        webTarget = null
        activeTab = AppTab.SCAN
    }

    fun openScanner(check: CheckType, query: String = "", autoRun: Boolean = false, walletChain: String = "solana") {
        scannerNonce += 1
        webTarget = null
        activeNativeTool = null
        activeScanner = ScannerLaunch(check, query, autoRun, walletChain, scannerNonce)
    }

    fun openRecent(item: RecentCheck) {
        val check = CheckType.entries.firstOrNull { it.id == item.checkId } ?: CheckType.WEBSITE
        val q = if (check == CheckType.WIFI_ROUTER) "" else item.target
        if (check == CheckType.WEBSITE || check == CheckType.BREACH || check == CheckType.WALLET || check == CheckType.AI_APP) {
            openScanner(if (check == CheckType.BREACH) CheckType.WEBSITE else check, q, q.isNotBlank(), InputGuard.detectWalletChain(q))
            return
        }
        launchScan(check, q, check != CheckType.WIFI_ROUTER && q.isNotBlank())
    }

    fun openTool(tool: ToolEntry) {
        when (val t = tool.target) {
            is ToolTarget.NativeCheck -> {
                activeNativeTool = null
                if (t.check == CheckType.WEBSITE || t.check == CheckType.WALLET || t.check == CheckType.AI_APP || t.check == CheckType.BREACH) {
                    openScanner(if (t.check == CheckType.BREACH) CheckType.WEBSITE else t.check)
                } else {
                    launchScan(t.check, "", false)
                }
            }
            is ToolTarget.NativeTool -> {
                webTarget = null
                activeNativeTool = t.tool
            }
            is ToolTarget.WebPage -> {
                activeNativeTool = null
                openWeb(tool.title, t.url)
            }
            is ToolTarget.AndroidApp -> {
                if (!(actions.isAppInstalled(t.packageName) && actions.onLaunchApp(t.packageName))) {
                    if (t.fallbackUrl.startsWith(ToolDirectory.SITE)) {
                        openWeb(t.fallbackTitle, t.fallbackUrl)
                    } else {
                        actions.onOpenExternal(t.fallbackUrl)
                    }
                }
            }
            ToolTarget.AppsTab -> {
                webTarget = null
                activeTab = AppTab.APPS
            }
        }
    }

    @Composable
    fun RenderNativeTool(nativeTool: NativeToolKind) {
            when (nativeTool) {
                NativeToolKind.PASSGEN -> PassGenToolScreen(
                    words = actions.passgenWords,
                    onCopySensitive = actions.onCopySensitive,
                    onWipeClipboard = actions.onWipeClipboard,
                    onSetScreenshotBlock = actions.onSetScreenshotBlock,
                    onClose = { activeNativeTool = null },
                    initialTab = 0,
                    onShare = actions.onShare,
                )
                NativeToolKind.PASSWORD_LEAK -> PassGenToolScreen(
                    words = actions.passgenWords,
                    onCopySensitive = actions.onCopySensitive,
                    onWipeClipboard = actions.onWipeClipboard,
                    onSetScreenshotBlock = actions.onSetScreenshotBlock,
                    onClose = { activeNativeTool = null },
                    initialTab = 1,
                    onShare = actions.onShare,
                )
                NativeToolKind.ROOM_SWEEP -> RoomSweepToolScreen(
                    initialTab = 0,
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.WIFI_RADAR -> RoomSweepToolScreen(
                    initialTab = 1,
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.SCAM_SCANNER -> ScamScannerToolScreen(
                    onOpenExternal = actions.onOpenExternal,
                    onShare = actions.onShare,
                    onClose = {
                        scamShieldActive = ScamShieldPrefs(context).isActive()
                        activeNativeTool = null
                    },
                    initialTab = 0,
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                )
                NativeToolKind.QR_DETONATOR -> ScamScannerToolScreen(
                    onOpenExternal = actions.onOpenExternal,
                    onShare = actions.onShare,
                    onClose = {
                        scamShieldActive = ScamShieldPrefs(context).isActive()
                        activeNativeTool = null
                    },
                    initialTab = 1,
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                )
                NativeToolKind.FAKE_EMAIL -> ScamScannerToolScreen(
                    onOpenExternal = actions.onOpenExternal,
                    onShare = actions.onShare,
                    onClose = {
                        scamShieldActive = ScamShieldPrefs(context).isActive()
                        activeNativeTool = null
                    },
                    initialTab = 2,
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                )
                NativeToolKind.PLANS -> {
                    LaunchedEffect(Unit) {
                        activeNativeTool = null
                        showPlans = true
                    }
                }
                NativeToolKind.EXIF_STRIPPER -> ExifStripperToolScreen(
                    onShareImage = actions.onShareImage,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.QUICK_CHECK -> com.solwhalelabs.app.ui.tools.QuickCheckScreen(
                    onClose = { activeNativeTool = null },
                    onOpenTarget = { target ->
                        activeNativeTool = when (target) {
                            com.solwhalelabs.app.tools.quickcheck.QuickCheckTarget.WIRETAP -> NativeToolKind.WIRETAP_CHECK
                            com.solwhalelabs.app.tools.quickcheck.QuickCheckTarget.WIFI_ROUTER -> NativeToolKind.WIFI_RADAR
                            com.solwhalelabs.app.tools.quickcheck.QuickCheckTarget.PERMISSIONS -> NativeToolKind.PERMISSION_SPY
                            com.solwhalelabs.app.tools.quickcheck.QuickCheckTarget.VAULT_LEAK_WATCH -> NativeToolKind.LEAK_WATCH
                        }
                    },
                    onSweepCompleted = { exposures ->
                        actions.saveLastDeviceExposure(exposures)
                        lastDeviceExposure = exposures
                    },
                )
                NativeToolKind.DEVICE_HEALTH -> DeviceHealthToolScreen(
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.WIRETAP_CHECK -> WiretapCheckToolScreen(
                    onClose = { activeNativeTool = null },
                    onCompleted = { exposures ->
                        actions.saveLastDeviceExposure(exposures)
                        lastDeviceExposure = exposures
                    },
                )
                NativeToolKind.SHADOW_MAP -> ShadowMapToolScreen(
                    onClose = { activeNativeTool = null },
                    onShare = actions.onShare,
                )
                NativeToolKind.LEAK_WATCH -> LeakWatchToolScreen(
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.PANIC_WIPE -> PanicWipeToolScreen(
                    onClose = { activeNativeTool = null },
                    onDataShredded = {
                        recent = emptyList()
                        recentRisks = emptyMap()
                        lastScanRisk = false
                        signOut()
                    },
                )
                NativeToolKind.PERMISSION_SPY -> AppPermissionSpyScreen(
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.TOTP_AUTH -> TotpAuthenticatorScreen(
                    onCopySensitive = actions.onCopySensitive,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.LINK_UNSHORTENER -> LinkUnshortenerScreen(
                    onOpenExternal = actions.onOpenExternal,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.DATA_BROKERS -> DataBrokerTakedownScreen(
                    onClose = { activeNativeTool = null },
                    onOpenUrl = actions.onOpenExternal,
                    onCopyText = actions.onCopySensitive,
                )
                NativeToolKind.STALKER_TRACKER -> StalkerTrackerScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.EVIL_TWIN -> EvilTwinWifiScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.HACKERS_EYE -> HackersEyeScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.CANARY_TRAP -> CanaryTrapScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onCopyText = actions.onCopySensitive,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.MIC_CAM_TRIPWIRE -> MicCameraTripwireScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.DISGUISE_MODE -> DisguiseModeScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.BURNER_ALIASES -> BurnerAliasScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onCopyText = actions.onCopySensitive,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.DEVICE_SHIELD -> DeviceShieldToolScreen(
                    onClose = { activeNativeTool = null },
                    onCompleted = { exposures ->
                        actions.saveLastDeviceExposure(exposures)
                        lastDeviceExposure = exposures
                    },
                )
                NativeToolKind.USB_DRIVE_SCANNER -> UsbDriveScannerToolScreen(
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.USB_GUARD -> UsbGuardScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.INTRUDER_LOG -> IntruderLogScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.DRAINER_SIM -> DrainerSimulatorScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.GHOST_RADAR -> GhostRadarScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.SECRET_DEAD_DROP -> SecretDeadDropScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onCopyText = actions.onCopySensitive,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.USERNAME_HUNTER -> UsernameHunterScreen(
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                    onOpenExternal = actions.onOpenExternal,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.PHOTO_GPS_XRAY -> PhotoGpsXRayScreen(
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.SPOOF_CEO -> SpoofCeoScreen(
                    hasShieldAccess = hasCommandAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.COMMAND },
                    onCopyText = actions.onCopySensitive,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.LIVE_LEAK_XRAY -> LiveLeakXRayScreen(
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it to PlanTier.SHIELD },
                    onClose = { activeNativeTool = null },
                )
            }
    }

    @Composable
    fun RenderTabBody(tab: AppTab) {
                when (tab) {
                    AppTab.HOME -> HomeScreen(
                        recent = recent,
                        checksRun = checksRun,
                        onOpenTool = ::openTool,
                        onScanDomain = { domain -> openScanner(ScanInputDetector.detect(domain).check, domain, true, ScanInputDetector.detect(domain).walletChain) },
                        onOpenRecent = ::openRecent,
                        onRemoveRecent = { entry -> recent = actions.removeRecentCheck(entry) },
                        onClearRecent = { actions.clearRecentChecks(); recent = emptyList(); recentRisks = emptyMap(); lastScanRisk = false },
                        onOpenAppsTab = { activeTab = AppTab.APPS },
                        onOpenX = { actions.onOpenExternal(ShareText.X_URL) },
                        scamShieldOn = hasShieldAccess && scamShieldActive,
                        lastDeviceExposure = lastDeviceExposure,
                        recentRisk = recentRisks,
                        onOpenScanTab = { activeTab = AppTab.SCAN },
                        onScanLink = { openScanner(CheckType.WEBSITE) },
                        onQuickCheck = { activeNativeTool = NativeToolKind.DEVICE_SHIELD },
                        scrollState = homeScrollState,
                    )
                    AppTab.SCAN -> ScanScreen(
                        api = api,
                        onOpenUrl = { url ->
                            if (staysInApp(url)) openWeb("SolWhale", url) else actions.onOpenExternal(url)
                        },
                        onNavigatePlans = { showPlans = true },
                        launch = scanLaunch,
                        onLaunchHandled = { scanLaunch = null },
                        onCheckCompleted = { check, target ->
                            val stored = if (check == CheckType.BREACH) target.trim().lowercase() else target.trim()
                            if (stored.isNotBlank() && !InputGuard.looksLikeWalletSecret(stored)) {
                                val (r, c) = actions.recordCheck(check.id, stored)
                                recent = r
                                checksRun = c
                            }
                        },
                        onScanRisk = { check, target, risk -> noteRisk(check, target, risk) },
                        onShareResult = { result ->
                            actions.onShare(
                                result.checkType.title,
                                ShareText.buildResult(result.checkType.title, result.target, result.headline),
                            )
                        },
                        recent = recent,
                        onOpenRecent = ::openRecent,
                        onRemoveRecent = { entry -> recent = actions.removeRecentCheck(entry) },
                        onClearRecent = { actions.clearRecentChecks(); recent = emptyList(); recentRisks = emptyMap(); lastScanRisk = false },
                        onOpenScanner = { check -> openScanner(check) },
                        recentRisk = recentRisks,
                    )
                    AppTab.APPS -> AppsScreen(
                        scamShieldActive = hasShieldAccess && scamShieldActive,
                        activeTier = effectiveTier,
                        onOpenApp = ::openTool,
                        onOpenShadowMap = { activeNativeTool = NativeToolKind.SHADOW_MAP },
                        onOpenX = { actions.onOpenExternal(ShareText.X_URL) },
                        scrollState = appsScrollState,
                    )
                    AppTab.COMMUNITY -> CommunityScreen(
                        authSession = signedIn,
                        profile = communityProfile,
                        onOpenSignIn = { signOut() },
                        onEditProfile = { showProfileEditor = true },
                        onShare = actions.onShare,
                    )
                    AppTab.ACCOUNT -> AccountScreen(
                        authSession = signedIn,
                        authClient = actions.authClient,
                        onSessionUpdated = { updated ->
                            actions.saveAuthSession(updated)
                            authSession = updated
                        },
                        onSignOut = ::signOut,
                        currentPlanName = effectiveTier.displayName,
                        authClientForPasskey = actions.authClient,
                        onOpenPlans = { showPlans = true },
                        onOpenWeb = ::openWeb,
                        onOpenExternal = actions.onOpenExternal,
                        onOpenEmail = actions.onOpenEmail,
                        onManageInGooglePlay = { actions.onOpenExternal(BillingProducts.PLAY_SUBSCRIPTIONS_URL) },
                        onRestorePurchases = actions.onRestorePurchases,
                        restoring = billingState.isLoading,
                        currentLanguage = appLanguage,
                        onOpenLanguagePicker = onOpenLanguagePicker,
                        profileHandle = communityProfile.communityHandle,
                        onOpenSettings = { showSettings = true },
                        onOpenEditProfile = { showProfileEditor = true },
                        scrollState = accountScrollState,
                    )
                }
    }

    val isTablet = isTabletLayout(LocalConfiguration.current.screenWidthDp)
    if (isTablet) {
        BackHandler(enabled = showSettings || showPlans || activeScanner != null || activeNativeTool != null || webTarget != null || activeTab != AppTab.HOME) {
            when {
                showSettings -> showSettings = false
                showPlans -> showPlans = false
                activeScanner != null -> activeScanner = null
                activeNativeTool != null -> activeNativeTool = null
                webTarget != null -> webTarget = null
                else -> activeTab = AppTab.HOME
            }
        }
        TabletTwoPaneShell(
            planName = effectiveTier.displayName,
            activeSidebarId = resolveActiveSidebarId(activeTab, activeNativeTool, showPlans, showSettings),
            onSelectDestination = { dest ->
                activeScanner = null
                webTarget = null
                when (dest) {
                    is TabletDestination.Tab -> {
                        showSettings = false
                        showPlans = false
                        activeNativeTool = null
                        activeTab = dest.tab
                    }
                    is TabletDestination.Tool -> {
                        showSettings = false
                        showPlans = false
                        activeNativeTool = dest.tool
                    }
                    TabletDestination.Plans -> {
                        showSettings = false
                        activeNativeTool = null
                        showPlans = true
                    }
                    TabletDestination.Settings -> {
                        showPlans = false
                        activeNativeTool = null
                        showSettings = true
                    }
                }
            },
            onOpenAccount = {
                showSettings = false
                showPlans = false
                activeNativeTool = null
                activeScanner = null
                webTarget = null
                activeTab = AppTab.ACCOUNT
            },
            onOpenSettings = {
                showPlans = false
                activeNativeTool = null
                activeScanner = null
                webTarget = null
                showSettings = true
            },
        ) {
            val scanner = activeScanner
            val nativeTool = activeNativeTool
            val web = webTarget
            when {
                showSettings -> SettingsScreen(
                    settings = appSettings,
                    appLanguage = appLanguage,
                    profileHandle = communityProfile.communityHandle,
                    onOpenEditProfile = { showProfileEditor = true },
                    onToggleBiometricLock = { enabled ->
                        appSettings = settingsStore.setBiometricLockEnabled(enabled)
                    },
                    onSelectAutoLockTimeout = { timeout ->
                        appSettings = settingsStore.setAutoLockTimeout(timeout)
                    },
                    onToggleHideInRecents = { enabled ->
                        appSettings = settingsStore.setHideInRecents(enabled)
                        SecureScreenCounter.setGlobalSecure(context.findFragmentActivity(), enabled)
                    },
                    onOpenLanguagePicker = onOpenLanguagePicker,
                    onClearLocalData = {
                        actions.clearRecentChecks()
                        recent = emptyList()
                        recentRisks = emptyMap()
                        lastScanRisk = false
                    },
                    onClose = { showSettings = false },
                )
                showPlans -> PlansScreen(
                    billingState = billingState.copy(activeTier = effectiveTier),
                    onSubscribe = actions.onSubscribe,
                    onRestorePurchases = actions.onRestorePurchases,
                    onManageInGooglePlay = { actions.onOpenExternal(BillingProducts.PLAY_SUBSCRIPTIONS_URL) },
                    onClose = {
                        actions.onClearBillingStatus()
                        showPlans = false
                    },
                )
                scanner != null -> DedicatedScannerScreen(
                    launch = scanner,
                    api = api,
                    onClose = { activeScanner = null },
                    onOpenUrl = { url ->
                        activeScanner = null
                        if (staysInApp(url)) openWeb("SolWhale", url) else actions.onOpenExternal(url)
                    },
                    onNavigatePlans = {
                        activeScanner = null
                        showPlans = true
                    },
                    onCheckCompleted = { check, target ->
                        val stored = if (check == CheckType.BREACH) target.trim().lowercase() else target.trim()
                        if (stored.isNotBlank() && !InputGuard.looksLikeWalletSecret(stored)) {
                            val (r, c) = actions.recordCheck(check.id, stored)
                            recent = r
                            checksRun = c
                        }
                    },
                    onScanRisk = { check, target, risk -> noteRisk(check, target, risk) },
                    onShareResult = { result ->
                        actions.onShare(
                            result.checkType.title,
                            ShareText.buildResult(result.checkType.title, result.target, result.headline),
                        )
                    },
                )
                nativeTool != null -> RenderNativeTool(nativeTool)
                web != null -> InAppToolView(
                    target = web,
                    onClose = { webTarget = null },
                    onShare = actions.onShare,
                    onOpenExternal = actions.onOpenExternal,
                )
                else -> RenderTabBody(activeTab)
            }
        }
        upgradeFeature?.let { (feature, reqTier) ->
            UpgradeBottomSheet(
                featureName = feature,
                billingState = billingState,
                requiredTier = reqTier,
                onSubscribeShield = { actions.onSubscribe(reqTier.productId ?: BillingProducts.SHIELD_MONTHLY) },
                onComparePlans = {
                    upgradeFeature = null
                    activeNativeTool = null
                    showPlans = true
                },
                onRestorePurchases = actions.onRestorePurchases,
                onDismiss = {
                    actions.onClearBillingStatus()
                    upgradeFeature = null
                },
            )
        }
        return
    }

    if (showSettings) {
        BackHandler { showSettings = false }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            SettingsScreen(
                settings = appSettings,
                appLanguage = appLanguage,
                profileHandle = communityProfile.communityHandle,
                onOpenEditProfile = { showProfileEditor = true },
                onToggleBiometricLock = { enabled ->
                    appSettings = settingsStore.setBiometricLockEnabled(enabled)
                },
                onSelectAutoLockTimeout = { timeout ->
                    appSettings = settingsStore.setAutoLockTimeout(timeout)
                },
                onToggleHideInRecents = { enabled ->
                    appSettings = settingsStore.setHideInRecents(enabled)
                    SecureScreenCounter.setGlobalSecure(context.findFragmentActivity(), enabled)
                },
                onOpenLanguagePicker = onOpenLanguagePicker,
                onClearLocalData = {
                    actions.clearRecentChecks()
                    recent = emptyList()
                    recentRisks = emptyMap()
                    lastScanRisk = false
                },
                onClose = { showSettings = false },
            )
        }
        return
    }

    if (showPlans) {
        BackHandler { showPlans = false }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .navigationBarsPadding(),
        ) {
            PlansScreen(
                billingState = billingState.copy(activeTier = effectiveTier),
                onSubscribe = actions.onSubscribe,
                onRestorePurchases = actions.onRestorePurchases,
                onManageInGooglePlay = { actions.onOpenExternal(BillingProducts.PLAY_SUBSCRIPTIONS_URL) },
                onClose = {
                    actions.onClearBillingStatus()
                    showPlans = false
                },
            )
        }
        return
    }

    val scanner = activeScanner
    if (scanner != null) {
        BackHandler { activeScanner = null }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .navigationBarsPadding(),
        ) {
            DedicatedScannerScreen(
                launch = scanner,
                api = api,
                onClose = { activeScanner = null },
                onOpenUrl = { url ->
                    activeScanner = null
                    if (staysInApp(url)) openWeb("SolWhale", url) else actions.onOpenExternal(url)
                },
                onNavigatePlans = {
                    activeScanner = null
                    showPlans = true
                },
                onCheckCompleted = { check, target ->
                    val stored = if (check == CheckType.BREACH) target.trim().lowercase() else target.trim()
                    if (stored.isNotBlank() && !InputGuard.looksLikeWalletSecret(stored)) {
                        val (r, c) = actions.recordCheck(check.id, stored)
                        recent = r
                        checksRun = c
                    }
                },
                onScanRisk = { check, target, risk -> noteRisk(check, target, risk) },
                onShareResult = { result ->
                    actions.onShare(
                        result.checkType.title,
                        ShareText.buildResult(result.checkType.title, result.target, result.headline),
                    )
                },
            )
        }
        return
    }

    val nativeTool = activeNativeTool
    if (nativeTool != null) {
        BackHandler { activeNativeTool = null }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .navigationBarsPadding(),
        ) {
            RenderNativeTool(nativeTool)
        }
        upgradeFeature?.let { (feature, reqTier) ->
            UpgradeBottomSheet(
                featureName = feature,
                billingState = billingState,
                requiredTier = reqTier,
                onSubscribeShield = { actions.onSubscribe(reqTier.productId ?: BillingProducts.SHIELD_MONTHLY) },
                onComparePlans = {
                    upgradeFeature = null
                    activeNativeTool = null
                    showPlans = true
                },
                onRestorePurchases = actions.onRestorePurchases,
                onDismiss = {
                    actions.onClearBillingStatus()
                    upgradeFeature = null
                },
            )
        }
        return
    }

    val web = webTarget
    if (web != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            BackHandler { webTarget = null }
            InAppToolView(
                target = web,
                onClose = { webTarget = null },
                onShare = actions.onShare,
                onOpenExternal = actions.onOpenExternal,
            )
        }
        return
    }

    BackHandler(enabled = activeTab != AppTab.HOME) { activeTab = AppTab.HOME }

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
        containerColor = SolWhaleColors.Canvas,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            BottomNavBar(
                activeTab = activeTab,
                onSelect = { activeTab = it },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding(),
        ) {
            if (activeTab == AppTab.HOME) {
                HomeTopBar(planName = effectiveTier.displayName, onOpenPlans = { showPlans = true }, lastDeviceExposure = lastDeviceExposure, onOpenSettings = { showSettings = true })
            }
            Box(modifier = Modifier.weight(1f)) {
                when (activeTab) {
                    AppTab.HOME -> HomeScreen(
                        recent = recent,
                        checksRun = checksRun,
                        onOpenTool = ::openTool,
                        onScanDomain = { domain -> openScanner(ScanInputDetector.detect(domain).check, domain, true, ScanInputDetector.detect(domain).walletChain) },
                        onOpenRecent = ::openRecent,
                        onRemoveRecent = { entry -> recent = actions.removeRecentCheck(entry) },
                        onClearRecent = { actions.clearRecentChecks(); recent = emptyList(); recentRisks = emptyMap(); lastScanRisk = false },
                        onOpenAppsTab = { activeTab = AppTab.APPS },
                        onOpenX = { actions.onOpenExternal(ShareText.X_URL) },
                        scamShieldOn = hasShieldAccess && scamShieldActive,
                        lastDeviceExposure = lastDeviceExposure,
                        recentRisk = recentRisks,
                        onOpenScanTab = { activeTab = AppTab.SCAN },
                        onScanLink = { openScanner(CheckType.WEBSITE) },
                        onQuickCheck = { activeNativeTool = NativeToolKind.DEVICE_SHIELD },
                        scrollState = homeScrollState,
                    )
                    AppTab.SCAN -> ScanScreen(
                        api = api,
                        onOpenUrl = { url ->
                            if (staysInApp(url)) openWeb("SolWhale", url) else actions.onOpenExternal(url)
                        },
                        onNavigatePlans = { showPlans = true },
                        launch = scanLaunch,
                        onLaunchHandled = { scanLaunch = null },
                        onCheckCompleted = { check, target ->
                            val stored = if (check == CheckType.BREACH) target.trim().lowercase() else target.trim()
                            if (stored.isNotBlank() && !InputGuard.looksLikeWalletSecret(stored)) {
                                val (r, c) = actions.recordCheck(check.id, stored)
                                recent = r
                                checksRun = c
                            }
                        },
                        onScanRisk = { check, target, risk -> noteRisk(check, target, risk) },
                        onShareResult = { result ->
                            actions.onShare(
                                result.checkType.title,
                                ShareText.buildResult(result.checkType.title, result.target, result.headline),
                            )
                        },
                        recent = recent,
                        onOpenRecent = ::openRecent,
                        onRemoveRecent = { entry -> recent = actions.removeRecentCheck(entry) },
                        onClearRecent = { actions.clearRecentChecks(); recent = emptyList(); recentRisks = emptyMap(); lastScanRisk = false },
                        onOpenScanner = { check -> openScanner(check) },
                        recentRisk = recentRisks,
                    )
                    AppTab.APPS -> AppsScreen(
                        scamShieldActive = hasShieldAccess && scamShieldActive,
                        activeTier = effectiveTier,
                        onOpenApp = ::openTool,
                        onOpenShadowMap = { activeNativeTool = NativeToolKind.SHADOW_MAP },
                        onOpenX = { actions.onOpenExternal(ShareText.X_URL) },
                        scrollState = appsScrollState,
                    )
                    AppTab.COMMUNITY -> CommunityScreen(
                        authSession = signedIn,
                        profile = communityProfile,
                        onOpenSignIn = { signOut() },
                        onEditProfile = { showProfileEditor = true },
                        onShare = actions.onShare,
                    )
                    AppTab.ACCOUNT -> AccountScreen(
                        authSession = signedIn,
                        authClient = actions.authClient,
                        onSessionUpdated = { updated ->
                            actions.saveAuthSession(updated)
                            authSession = updated
                        },
                        onSignOut = ::signOut,
                        currentPlanName = effectiveTier.displayName,
                        authClientForPasskey = actions.authClient,
                        onOpenPlans = { showPlans = true },
                        onOpenWeb = ::openWeb,
                        onOpenExternal = actions.onOpenExternal,
                        onOpenEmail = actions.onOpenEmail,
                        onManageInGooglePlay = { actions.onOpenExternal(BillingProducts.PLAY_SUBSCRIPTIONS_URL) },
                        onRestorePurchases = actions.onRestorePurchases,
                        restoring = billingState.isLoading,
                        currentLanguage = appLanguage,
                        onOpenLanguagePicker = onOpenLanguagePicker,
                        profileHandle = communityProfile.communityHandle,
                        onOpenSettings = { showSettings = true },
                        onOpenEditProfile = { showProfileEditor = true },
                        scrollState = accountScrollState,
                    )
                }
            }
        }
    }
}

@Composable
private fun BottomNavBar(
    activeTab: AppTab,
    onSelect: (AppTab) -> Unit,
) {
    val strings = LocalAppStrings.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SolWhaleColors.NavBar)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.NavHairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val iconTint = if (selected) SolWhaleColors.HudCyan else SolWhaleColors.NavInactive
                val labelTint = if (selected) SolWhaleColors.TextPrimary else SolWhaleColors.NavInactive
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelect(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(46.dp)
                            .height(30.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) SolWhaleColors.HudCyan.copy(alpha = 0.14f)
                                else Color.Transparent,
                            )
                            .border(
                                1.dp,
                                if (selected) SolWhaleColors.HudCyan.copy(alpha = 0.36f)
                                else Color.Transparent,
                                RoundedCornerShape(999.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(tab.glyph, iconTint, size = 21.dp, strokeWidth = 1.65.dp)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = when (tab) { AppTab.HOME -> strings.navHome; AppTab.SCAN -> strings.navScan; AppTab.APPS -> strings.navTools; AppTab.COMMUNITY -> "Community"; AppTab.ACCOUNT -> strings.navAccount },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = labelTint,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountScreen(
    authSession: AuthSession,
    authClient: AuthApiClient,
    onSessionUpdated: (AuthSession) -> Unit,
    onSignOut: () -> Unit,
    currentPlanName: String,
    onOpenPlans: () -> Unit,
    onOpenWeb: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenEmail: (String) -> Unit,
    onManageInGooglePlay: () -> Unit,
    onRestorePurchases: () -> Unit,
    restoring: Boolean,
    currentLanguage: AppLanguage = AppLanguage.EN,
    onOpenLanguagePicker: () -> Unit = {},
    authClientForPasskey: AuthApiClient = authClient,
    profileHandle: String = "",
    onOpenSettings: () -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
) {
    val strings = LocalAppStrings.current
    val paid = currentPlanName != "Core"
    val scope = rememberCoroutineScope()
    var prefUpdating by remember { mutableStateOf(false) }
    var accountError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val passkeyContext = LocalContext.current
    var passkeyBusy by remember { mutableStateOf(false) }
    var passkeyStatus by remember { mutableStateOf<String?>(null) }
    fun addPasskey() {
        passkeyBusy = true
        passkeyStatus = null
        val messages = PasskeyMessages(
            cancelled = strings.passkeyCancelled,
            noneFound = strings.passkeyNoneFound,
            unavailable = strings.passkeyUnavailable,
        )
        scope.launch {
            when (val options = authClientForPasskey.passkeyRegisterOptions(authSession.token)) {
                is AuthResult.Err -> {
                    passkeyStatus = options.message
                    if (options.isUnauthorized) onSignOut()
                }
                is AuthResult.Ok -> when (val outcome = PasskeyClient.register(passkeyContext, options.data, messages)) {
                    is PasskeyOutcome.Failed -> if (!outcome.cancelled) passkeyStatus = outcome.message
                    is PasskeyOutcome.Ok -> when (val saved = authClientForPasskey.passkeyRegisterVerify(authSession.token, outcome.credentialJson)) {
                        is AuthResult.Ok -> passkeyStatus = strings.passkeySaved
                        is AuthResult.Err -> {
                            passkeyStatus = saved.message
                            if (saved.isUnauthorized) onSignOut()
                        }
                    }
                }
            }
            passkeyBusy = false
        }
    }
    var deletingAccount by remember { mutableStateOf(false) }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { if (!deletingAccount) showDeleteConfirm = false },
            containerColor = SolWhaleColors.GroupSurface,
            titleContentColor = SolWhaleColors.TextPrimary,
            textContentColor = SolWhaleColors.TextSecondary,
            title = {
                Text("Delete account?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            },
            text = {
                Text(
                    "This permanently deletes your SolWhale account and removes your email from updates. Any active Google Play subscription must still be cancelled in Google Play.",
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                )
            },
            confirmButton = {
                Button(
                    enabled = !deletingAccount,
                    onClick = {
                        deletingAccount = true
                        accountError = null
                        scope.launch {
                            val res = authClient.deleteAccount(authSession.token)
                            deletingAccount = false
                            when (res) {
                                is AuthResult.Ok -> {
                                    showDeleteConfirm = false
                                    onSignOut()
                                }
                                is AuthResult.Err -> {
                                    showDeleteConfirm = false
                                    if (res.isUnauthorized) {
                                        onSignOut()
                                    } else {
                                        accountError = res.message
                                    }
                                }
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB91C1C),
                        contentColor = Color.White,
                    ),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    if (deletingAccount) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Delete account", fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            dismissButton = {
                OutlinedButton(
                    enabled = !deletingAccount,
                    onClick = { showDeleteConfirm = false },
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Cancel", color = SolWhaleColors.TextPrimary)
                }
            },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .verticalScroll(scrollState),
    ) {
        Text(
            text = "Account",
            color = SolWhaleColors.TextPrimary,
            fontSize = 26.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.5).sp,
            modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 14.dp),
        )
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            val cardShape = RoundedCornerShape(22.dp)
            // Current plan card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
                    .padding(18.dp),
            ) {
                Text("Current plan", color = SolWhaleColors.TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = currentPlanName,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenPlans)
                            .padding(horizontal = 18.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("See plans", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (paid) "Billed through Google Play" else "Upgrade any time through Google Play",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                )
            }

            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel("Signed-in account")
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.08f), cardShape)
                    .padding(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(SuiteIcon.MAIL, ToolsPalette.Blue, ToolsPalette.Blue)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = authSession.email,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (authSession.authProvider == "x" && !authSession.xUsername.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(ToolsPalette.TileBase)
                                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                SuiteGlyph(SuiteIcon.X_MARK, Color.White, size = 10.dp)
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "@" + authSession.xUsername,
                                    color = SolWhaleColors.TextSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        } else {
                            Text(
                                text = when (authSession.authProvider) {
                                    "google" -> "Signed in with Google"
                                    "github" -> "Signed in with GitHub"
                                    else -> "Signed in with email"
                                },
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.Hairline)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Security alerts & updates",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (authSession.marketingOptIn) "Subscribed to email updates" else "Opted out of email updates",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    SolWhaleSwitch(
                        checked = authSession.marketingOptIn,
                        enabled = !prefUpdating,
                        onCheckedChange = { next ->
                            val previous = authSession
                            accountError = null
                            prefUpdating = true
                            onSessionUpdated(previous.copy(marketingOptIn = next))
                            scope.launch {
                                val res = authClient.updatePreferences(previous.token, next)
                                prefUpdating = false
                                when (res) {
                                    is AuthResult.Ok -> {
                                        onSessionUpdated(
                                            previous.copy(
                                                email = res.data.email.ifBlank { previous.email },
                                                marketingOptIn = res.data.marketingOptIn,
                                                xUsername = res.data.xUsername ?: previous.xUsername,
                                                authProvider = res.data.authProvider,
                                            )
                                        )
                                    }
                                    is AuthResult.Err -> {
                                        onSessionUpdated(previous)
                                        if (res.isUnauthorized) {
                                            onSignOut()
                                        } else {
                                            accountError = res.message
                                        }
                                    }
                                }
                            }
                        },
                    )
                }

                if (accountError != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = accountError!!,
                        color = ToolsPalette.RiskCoral,
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(ToolsPalette.TileBase)
                            .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                            .clickable(onClick = onSignOut),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Sign out", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 42.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(ToolsPalette.RiskCoral.copy(alpha = 0.14f))
                            .border(1.dp, ToolsPalette.RiskCoral.copy(alpha = 0.34f), RoundedCornerShape(999.dp))
                            .clickable { showDeleteConfirm = true },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Delete account", color = ToolsPalette.RiskCoral, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel("Settings & Profile")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.SETTINGS,
                    accent = SolWhaleColors.HudCyan,
                    tileColor = SolWhaleColors.HudCyan,
                    title = "Settings",
                    subtitle = "App icon, fingerprint lock & privacy",
                    onClick = onOpenSettings,
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.USER,
                    accent = ToolsPalette.Violet,
                    tileColor = ToolsPalette.Violet,
                    title = "Edit Profile",
                    subtitle = if (profileHandle.isNotBlank()) "u/" + profileHandle else "Set your c/SolWhale handle",
                    onClick = onOpenEditProfile,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel(strings.addPasskey)
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.KEY,
                    accent = ToolsPalette.Blue,
                    tileColor = ToolsPalette.Blue,
                    title = strings.addPasskey,
                    subtitle = passkeyStatus ?: strings.addPasskeySubtitle,
                    onClick = { if (!passkeyBusy) addPasskey() },
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel("Google Play billing")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.LINK,
                    accent = ToolsPalette.Blue,
                    tileColor = ToolsPalette.Blue,
                    title = "Manage in Google Play",
                    subtitle = "Change or cancel your subscription",
                    onClick = onManageInGooglePlay,
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.SHIELD_EYE,
                    accent = ToolsPalette.Teal,
                    tileColor = ToolsPalette.Teal,
                    title = "Restore purchases",
                    subtitle = if (restoring) "Checking Google Play…" else "Sync active plans on this device",
                    onClick = onRestorePurchases,
                )
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel("Help & legal")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.LEAK,
                    accent = ToolsPalette.Teal,
                    tileColor = ToolsPalette.Teal,
                    title = "Privacy",
                    subtitle = "solwhalelabs.com/privacy/",
                    onClick = { onOpenWeb("Privacy Policy", Catalog.PRIVACY_URL) },
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.DOC,
                    accent = ToolsPalette.Violet,
                    tileColor = ToolsPalette.Violet,
                    title = "Terms",
                    subtitle = "solwhalelabs.com/terms/",
                    onClick = { onOpenWeb("Terms", Catalog.TERMS_URL) },
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.DOC,
                    accent = ToolsPalette.Amber,
                    tileColor = ToolsPalette.Amber,
                    title = "Refunds",
                    subtitle = "Handled by Google Play",
                    onClick = onManageInGooglePlay,
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.LIFEBUOY,
                    accent = ToolsPalette.Blue,
                    tileColor = ToolsPalette.Blue,
                    title = "Support",
                    subtitle = Catalog.SUPPORT_EMAIL,
                    onClick = { onOpenEmail(Catalog.SUPPORT_EMAIL) },
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = APP_VERSION_LABEL,
                color = SolWhaleColors.Placeholder,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
