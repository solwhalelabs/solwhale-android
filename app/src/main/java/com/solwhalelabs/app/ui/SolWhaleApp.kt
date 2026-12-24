package com.solwhalelabs.app.ui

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.solwhalelabs.app.billing.BillingProducts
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
import com.solwhalelabs.app.data.NativeToolKind
import com.solwhalelabs.app.data.ToolTarget
import com.solwhalelabs.app.ui.tools.ExifStripperToolScreen
import com.solwhalelabs.app.ui.tools.PassGenToolScreen
import com.solwhalelabs.app.ui.tools.QrDetonatorToolScreen
import com.solwhalelabs.app.ui.tools.ScamScannerToolScreen
import com.solwhalelabs.app.ui.tools.WifiRadarToolScreen
import com.solwhalelabs.app.ui.tools.PasswordLeakToolScreen
import com.solwhalelabs.app.ui.tools.FakeEmailToolScreen
import com.solwhalelabs.app.ui.tools.DeviceHealthToolScreen
import com.solwhalelabs.app.ui.tools.RoomSweepToolScreen
import com.solwhalelabs.app.ui.tools.WiretapCheckToolScreen

const val APP_VERSION_LABEL = "SolWhale v1.6.0"

enum class AppTab(val label: String, val glyph: Glyph) {
    HOME("Home", Glyph.HOME),
    SCAN("Scan", Glyph.SCAN),
    APPS("Tools", Glyph.APPS),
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
    val passgenWords: List<String>,
    val onCopySensitive: (String) -> Unit,
    val onWipeClipboard: (String) -> Unit,
    val onSetScreenshotBlock: (Boolean) -> Unit,
    val onOpenCustomTab: (String) -> Unit,
    val billingState: StateFlow<BillingState> = MutableStateFlow(BillingState()),
    val onSubscribe: (String) -> Unit = {},
    val onRestorePurchases: () -> Unit = {},
    val onClearBillingStatus: () -> Unit = {},
)

@Composable
fun SolWhaleApp(actions: AppActions) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var webTarget by remember { mutableStateOf<WebTarget?>(null) }
    var activeNativeTool by remember { mutableStateOf<NativeToolKind?>(null) }
    var activeScanner by remember { mutableStateOf<ScannerLaunch?>(null) }
    var scannerNonce by remember { mutableIntStateOf(0) }
    val billingState by actions.billingState.collectAsState()
    val hasShieldAccess = billingState.activeTier.hasShieldAccess
    var showPlans by remember { mutableStateOf(false) }
    var upgradeFeature by remember { mutableStateOf<String?>(null) }
    var scamShieldActive by remember { mutableStateOf(ScamShieldPrefs(context).isActive()) }

    LaunchedEffect(hasShieldAccess) {
        if (hasShieldAccess && upgradeFeature != null) {
            upgradeFeature = null
        }
    }

    LaunchedEffect(activeTab, activeNativeTool) {
        scamShieldActive = ScamShieldPrefs(context).isActive()
    }
    var scanLaunch by remember { mutableStateOf<ScanLaunch?>(null) }
    var launchNonce by remember { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf(actions.loadRecent()) }
    var recentRisks by remember { mutableStateOf(actions.loadRecentRisks()) }
    var lastScanRisk by remember { mutableStateOf(actions.loadLastScanRisk()) }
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

    fun openWeb(title: String, url: String) {
        webTarget = WebTarget(title, url)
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

    if (showPlans) {
        BackHandler { showPlans = false }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .navigationBarsPadding(),
        ) {
            PlansScreen(
                billingState = billingState,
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
                    onRequireShield = { upgradeFeature = it },
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.WIFI_RADAR -> RoomSweepToolScreen(
                    initialTab = 1,
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = { upgradeFeature = it },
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
                    onRequireShield = { upgradeFeature = it },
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
                    onRequireShield = { upgradeFeature = it },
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
                    onRequireShield = { upgradeFeature = it },
                )
                NativeToolKind.PLANS -> {
                    activeNativeTool = null
                    showPlans = true
                }
                NativeToolKind.EXIF_STRIPPER -> ExifStripperToolScreen(
                    onShareImage = actions.onShareImage,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.DEVICE_HEALTH,
                NativeToolKind.WIRETAP_CHECK -> WiretapCheckToolScreen(
                    onClose = { activeNativeTool = null },
                )
            }
        }
        upgradeFeature?.let { feature ->
            UpgradeBottomSheet(
                featureName = feature,
                billingState = billingState,
                onSubscribeShield = { actions.onSubscribe(BillingProducts.SHIELD_MONTHLY) },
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
                HomeTopBar(planName = billingState.activeTier.displayName, onOpenPlans = { showPlans = true })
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
                        lastScanFlaggedRisk = lastScanRisk,
                        recentRisk = recentRisks,
                        onOpenScanTab = { activeTab = AppTab.SCAN },
                        onScanLink = { openScanner(CheckType.WEBSITE) },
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
                        onOpenApp = ::openTool,
                        onOpenShadowMap = { actions.onOpenCustomTab(ToolDirectory.SITE + "/shadow-map/") },
                        onOpenX = { actions.onOpenExternal(ShareText.X_URL) },
                    )
                    AppTab.ACCOUNT -> AccountScreen(
                        currentPlanName = billingState.activeTier.displayName,
                        onOpenPlans = { showPlans = true },
                        onOpenWeb = ::openWeb,
                        onOpenExternal = actions.onOpenExternal,
                        onOpenEmail = actions.onOpenEmail,
                        onManageInGooglePlay = { actions.onOpenExternal(BillingProducts.PLAY_SUBSCRIPTIONS_URL) },
                        onRestorePurchases = actions.onRestorePurchases,
                        restoring = billingState.isLoading,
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
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val tint = if (selected) Color.White else SolWhaleColors.NavInactive
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelect(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(56.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) SolWhaleColors.NavPill else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(tab.glyph, tint, size = 22.dp, strokeWidth = 1.6.dp)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountScreen(
    currentPlanName: String,
    onOpenPlans: () -> Unit,
    onOpenWeb: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenEmail: (String) -> Unit,
    onManageInGooglePlay: () -> Unit = {},
    onRestorePurchases: () -> Unit = {},
    restoring: Boolean = false,
) {
    val paid = currentPlanName != "Core"
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        ScreenTitle("Account")
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            val cardShape = RoundedCornerShape(24.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(SolWhaleColors.GroupSurface)
                    .border(
                        1.dp,
                        if (paid) ToolsPalette.PrimaryBlue.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.08f),
                        cardShape,
                    )
                    .padding(20.dp),
            ) {
                Text("Current plan", color = SolWhaleColors.TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = currentPlanName,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 28.sp,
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
                    showChevron = false,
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
