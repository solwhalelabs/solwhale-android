package com.solwhalelabs.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.InputGuard
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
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

const val APP_VERSION_LABEL = "SolWhale v1.2.0"

enum class AppTab(val label: String, val glyph: Glyph) {
    HOME("Home", Glyph.HOME),
    SCAN("Scan", Glyph.SCAN),
    APPS("Apps", Glyph.APPS),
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
    val passgenWords: List<String>,
    val onCopySensitive: (String) -> Unit,
    val onWipeClipboard: (String) -> Unit,
    val onSetScreenshotBlock: (Boolean) -> Unit,
)

@Composable
fun SolWhaleApp(actions: AppActions) {
    var activeTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var webTarget by remember { mutableStateOf<WebTarget?>(null) }
    var activeNativeTool by remember { mutableStateOf<NativeToolKind?>(null) }
    var scanLaunch by remember { mutableStateOf<ScanLaunch?>(null) }
    var launchNonce by remember { mutableIntStateOf(0) }
    var recent by remember { mutableStateOf(actions.loadRecent()) }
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

    fun openRecent(item: RecentCheck) {
        val check = CheckType.entries.firstOrNull { it.id == item.checkId } ?: CheckType.WEBSITE
        val q = if (check == CheckType.WIFI_ROUTER) "" else item.target
        launchScan(check, q, check != CheckType.WIFI_ROUTER && q.isNotBlank())
    }

    fun openTool(tool: ToolEntry) {
        when (val t = tool.target) {
            is ToolTarget.NativeCheck -> {
                activeNativeTool = null
                launchScan(t.check, "", false)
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

    val nativeTool = activeNativeTool
    if (nativeTool != null) {
        BackHandler { activeNativeTool = null }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SolWhaleColors.Canvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            when (nativeTool) {
                NativeToolKind.PASSGEN -> PassGenToolScreen(
                    words = actions.passgenWords,
                    onCopySensitive = actions.onCopySensitive,
                    onWipeClipboard = actions.onWipeClipboard,
                    onSetScreenshotBlock = actions.onSetScreenshotBlock,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.WIFI_RADAR -> WifiRadarToolScreen(
                    onShare = actions.onShare,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.SCAM_SCANNER -> ScamScannerToolScreen(
                    onShare = actions.onShare,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.QR_DETONATOR -> QrDetonatorToolScreen(
                    onOpenExternal = actions.onOpenExternal,
                    onShare = actions.onShare,
                    onClose = { activeNativeTool = null },
                )
                NativeToolKind.EXIF_STRIPPER -> ExifStripperToolScreen(
                    onShareImage = actions.onShareImage,
                    onClose = { activeNativeTool = null },
                )
            }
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
                HomeTopBar(onSignIn = { openWeb("Sign in", Catalog.LOGIN_URL) })
            }
            Box(modifier = Modifier.weight(1f)) {
                when (activeTab) {
                    AppTab.HOME -> HomeScreen(
                        recent = recent,
                        checksRun = checksRun,
                        onOpenTool = ::openTool,
                        onScanDomain = { domain -> launchScan(CheckType.WEBSITE, domain, true) },
                        onOpenRecent = ::openRecent,
                        onOpenAppsTab = { activeTab = AppTab.APPS },
                        onOpenX = { actions.onOpenExternal(ShareText.X_URL) },
                    )
                    AppTab.SCAN -> ScanScreen(
                        api = api,
                        onOpenUrl = { url ->
                            if (staysInApp(url)) openWeb("SolWhale", url) else actions.onOpenExternal(url)
                        },
                        onNavigatePlans = { openWeb("Plans & Lockdowns", Catalog.SERVICES_URL) },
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
                        onShareResult = { result ->
                            actions.onShare(
                                result.checkType.title,
                                ShareText.buildResult(result.checkType.title, result.target, result.headline),
                            )
                        },
                        recent = recent,
                        onOpenRecent = ::openRecent,
                    )
                    AppTab.APPS -> AppsScreen(
                        isInstalled = actions.isAppInstalled,
                        onOpenApp = ::openTool,
                    )
                    AppTab.ACCOUNT -> AccountScreen(
                        onOpenWeb = ::openWeb,
                        onOpenExternal = actions.onOpenExternal,
                        onOpenEmail = actions.onOpenEmail,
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
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding(),
    ) {
        HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.NavHairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AppTab.entries.forEach { tab ->
                val selected = tab == activeTab
                val tint = if (selected) SolWhaleColors.TextPrimary else SolWhaleColors.Placeholder
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(tab) }
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    LineIcon(tab.glyph, tint, size = 22.dp, strokeWidth = 1.6.dp)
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
    onOpenWeb: (String, String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onOpenEmail: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = "Account",
            color = SolWhaleColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
        )
        Spacer(modifier = Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SolWhaleColors.SurfaceLow,
            border = BorderStroke(1.dp, SolWhaleColors.Hairline),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = "Sign in to SolWhale",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Manage your monitored domains, reports, and active Watchdog plans at solwhalelabs.com.",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = { onOpenWeb("Sign in", Catalog.LOGIN_URL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolWhaleColors.ButtonPrimaryBg,
                        contentColor = SolWhaleColors.ButtonPrimaryFg,
                    ),
                ) {
                    Text("Sign in", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { onOpenWeb("Account", Catalog.ACCOUNT_URL) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SolWhaleColors.HairlineStrong),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SolWhaleColors.TextPrimary),
                ) {
                    Text("Open account portal", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SolWhaleColors.SurfaceLow,
            border = BorderStroke(1.dp, SolWhaleColors.Hairline),
        ) {
            Column {
                AccountLinkRow(
                    title = "Plans & Lockdowns",
                    subtitle = "solwhalelabs.com/services/",
                    onClick = { onOpenWeb("Plans & Lockdowns", Catalog.SERVICES_URL) },
                )
                HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.Hairline)
                AccountLinkRow(
                    title = "@solwhalelabs on X",
                    subtitle = "x.com/solwhalelabs",
                    onClick = { onOpenExternal(ShareText.X_URL) },
                )
                HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.Hairline)
                AccountLinkRow(
                    title = "Terms",
                    subtitle = "solwhalelabs.com/terms/",
                    onClick = { onOpenWeb("Terms", Catalog.TERMS_URL) },
                )
                HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.Hairline)
                AccountLinkRow(
                    title = "Privacy Policy",
                    subtitle = "solwhalelabs.com/privacy/",
                    onClick = { onOpenWeb("Privacy Policy", Catalog.PRIVACY_URL) },
                )
                HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.Hairline)
                AccountLinkRow(
                    title = "Support",
                    subtitle = Catalog.SUPPORT_EMAIL,
                    onClick = { onOpenEmail(Catalog.SUPPORT_EMAIL) },
                )
                HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.Hairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Version", color = SolWhaleColors.TextSecondary, fontSize = 14.sp)
                    Text(APP_VERSION_LABEL, color = SolWhaleColors.TextMuted, fontSize = 14.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = Catalog.FOOTER_TEXT,
            color = SolWhaleColors.Placeholder,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun AccountLinkRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.height(2.dp))
            Text(text = subtitle, color = SolWhaleColors.TextMuted, fontSize = 12.sp)
        }
        LineIcon(Glyph.ARROW_RIGHT, SolWhaleColors.TextMuted, size = 16.dp)
    }
}
