package com.solwhalelabs.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.ApiOutcome
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.RiskLevel
import com.solwhalelabs.app.data.InputGuard
import com.solwhalelabs.app.data.ScanResult
import com.solwhalelabs.app.data.SolWhaleApi
import com.solwhalelabs.app.ui.tools.NativeToolTopBar
import kotlinx.coroutines.launch

/** A request to open one dedicated scanner screen, optionally pre-filled and run. */
data class ScannerLaunch(
    val check: CheckType,
    val query: String = "",
    val autoRun: Boolean = false,
    val walletChain: String = "solana",
    val nonce: Int = 0,
)

internal fun dedicatedScannerTitle(check: CheckType): String = when (check) {
    CheckType.WALLET -> "Wallet Scanner"
    CheckType.AI_APP -> "AI App Scanner"
    CheckType.STORE -> "Online Store Scanner"
    CheckType.PACKAGES -> "Packages Scanner"
    CheckType.BREACH -> "Email Breach Scanner"
    else -> "Website & Email Scanner"
}

internal fun dedicatedScannerColor(check: CheckType): Color = when (check) {
    CheckType.WALLET -> ToolsPalette.Teal
    CheckType.AI_APP -> ToolsPalette.Violet
    else -> ToolsPalette.Blue
}

/** Colour-coded tile for a recent scan, matching its scan type. */
internal fun recentScanTile(check: CheckType?): Pair<SuiteIcon, Color> = when (check) {
    CheckType.WALLET -> SuiteIcon.KEY to ToolsPalette.EmeraldTeal
    CheckType.AI_APP -> SuiteIcon.QR to ToolsPalette.PunchyViolet
    CheckType.WIFI_ROUTER -> SuiteIcon.WIFI to ToolsPalette.Blue
    else -> SuiteIcon.LINK to ToolsPalette.ElectricBlue
}

/** The three dedicated scanners listed on the Scan tab (v1.5.5). */
internal data class DedicatedScannerRow(
    val check: CheckType,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val tileColor: Color,
)

internal val dedicatedScannerRows: List<DedicatedScannerRow> = listOf(
    DedicatedScannerRow(CheckType.WEBSITE, "Website & Email", "Check hijacking, spoofing & DDoS", SuiteIcon.LINK, ToolsPalette.ElectricBlue),
    DedicatedScannerRow(CheckType.WALLET, "Wallet", "Check token & approval exposure", SuiteIcon.KEY, ToolsPalette.EmeraldTeal),
    DedicatedScannerRow(CheckType.AI_APP, "AI App", "Spot leaked keys & exposed routes", SuiteIcon.QR, ToolsPalette.PunchyViolet),
)

private fun examplesFor(check: CheckType): List<String> = when (check) {
    CheckType.WALLET -> emptyList()
    CheckType.AI_APP -> listOf("my-app.lovable.app", "my-site.vercel.app", "my-app.replit.app")
    CheckType.STORE -> listOf("shop.example.com", "store.brand.co")
    CheckType.PACKAGES -> listOf("npm:lodash", "pypi:requests")
    CheckType.BREACH -> listOf("name@example.com")
    else -> listOf("example.com", "https://shop.example.com", "name@example.com")
}

private fun placeholderFor(check: CheckType): String = when (check) {
    CheckType.WALLET -> "Paste Solana or 0x wallet address"
    CheckType.AI_APP -> "Enter AI app URL..."
    CheckType.STORE -> "Enter online store URL..."
    CheckType.PACKAGES -> "Enter package name (npm/PyPI)..."
    CheckType.BREACH -> "Enter email address..."
    else -> "Enter domain, URL, or email..."
}

/** Dedicated pushed scanner screen with its own top bar, input, scan button and results. */
@Composable
internal fun DedicatedScannerScreen(
    launch: ScannerLaunch,
    api: SolWhaleApi,
    onClose: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onNavigatePlans: () -> Unit,
    onCheckCompleted: (CheckType, String) -> Unit,
    onScanRisk: (CheckType, String, Boolean) -> Unit = { _, _, _ -> },
    onShareResult: (ScanResult) -> Unit,
) {
    val check = launch.check
    val accent = dedicatedScannerColor(check)
    var query by rememberSaveable(launch.nonce) { mutableStateOf(launch.query) }
    var walletChain by rememberSaveable(launch.nonce) { mutableStateOf(launch.walletChain) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var scanResult by remember { mutableStateOf<ScanResult?>(null) }
    val scope = rememberCoroutineScope()

    fun runScan() {
        if (loading || query.isBlank()) return
        errorMessage = null
        loading = true
        scope.launch {
            val outcome = when (check) {
                CheckType.WALLET -> api.scanWallet(query, walletChain)
                CheckType.AI_APP -> api.scanAiApp(query)
                CheckType.STORE -> api.scanStore(query)
                CheckType.PACKAGES -> api.scanPackages(query)
                CheckType.BREACH -> api.scanBreach(query)
                else -> if (InputGuard.isValidEmail(query)) api.scanBreach(query) else api.scanWebsite(query)
            }
            loading = false
            when (outcome) {
                is ApiOutcome.Success -> {
                    scanResult = outcome.result
                    onCheckCompleted(outcome.result.checkType, outcome.result.target.ifBlank { query.trim() })
                    onScanRisk(outcome.result.checkType, outcome.result.target.ifBlank { query.trim() }, outcome.result.riskLevel != RiskLevel.CLEAR)
                }
                is ApiOutcome.Failure -> {
                    scanResult = null
                    errorMessage = outcome.message
                }
            }
        }
    }

    LaunchedEffect(launch.nonce) {
        if (launch.autoRun && launch.query.isNotBlank()) runScan()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = dedicatedScannerTitle(check), onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val row = dedicatedScannerRows.firstOrNull { it.check == check } ?: dedicatedScannerRows[0]
                IconTile(
                    icon = row.icon,
                    accent = accent,
                    tileColor = accent,
                    tileBorder = accent,
                    cornerRadius = 12.dp,
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column {
                    Text(row.title, color = SolWhaleColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(row.subtitle, color = SolWhaleColors.TextMuted, fontSize = 13.sp)
                }
            }
            Spacer(modifier = Modifier.height(18.dp))

            if (check == CheckType.WALLET) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("solana" to "Solana", "ethereum" to "Ethereum", "base" to "Base").forEach { (id, label) ->
                        val active = walletChain == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 40.dp)
                                .clip(RoundedCornerShape(50))
                                .background(if (active) ToolsPalette.EmeraldTeal.copy(alpha = 0.20f) else SolWhaleColors.GroupSurface)
                                .border(
                                    1.dp,
                                    if (active) ToolsPalette.EmeraldTeal.copy(alpha = 0.70f) else SolWhaleColors.GroupBorder,
                                    RoundedCornerShape(50),
                                )
                                .clickable { walletChain = id },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                color = if (active) Color(0xFF5EEAD4) else SolWhaleColors.TextSecondary,
                                fontSize = 13.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
                    .padding(start = 18.dp, end = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) {
                        Text(
                            text = placeholderFor(check),
                            color = SolWhaleColors.Placeholder,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = {
                            query = it
                            if (errorMessage != null) errorMessage = null
                        },
                        singleLine = true,
                        textStyle = TextStyle(color = SolWhaleColors.TextPrimary, fontSize = 16.sp),
                        cursorBrush = SolidColor(SolWhaleColors.TextPrimary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (check == CheckType.WALLET) KeyboardType.Text else KeyboardType.Uri,
                            imeAction = ImeAction.Search,
                            autoCorrectEnabled = false,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { runScan() }, onGo = { runScan() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Scanner input" },
                    )
                }
                if (query.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable {
                                query = ""
                                errorMessage = null
                            }
                            .semantics { contentDescription = "Clear scanner input" },
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            val ready = query.isNotBlank() && !loading
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (ready) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.ButtonPrimaryBg.copy(alpha = 0.35f))
                    .clickable(enabled = ready) { runScan() }
                    .semantics { contentDescription = "Run scan" },
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SolWhaleColors.ButtonPrimaryFg)
                } else {
                    Text("Scan", color = SolWhaleColors.ButtonPrimaryFg, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            val examples = examplesFor(check)
            if (examples.isNotEmpty() && scanResult == null) {
                Spacer(modifier = Modifier.height(20.dp))
                SectionLabel("Try an example")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    examples.forEach { ex ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 38.dp)
                                .clip(RoundedCornerShape(50))
                                .background(SolWhaleColors.GroupSurface)
                                .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(50))
                                .clickable {
                                    query = ex
                                    errorMessage = null
                                }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = ex,
                                color = SolWhaleColors.TextSecondary,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = SolWhaleColors.BadgeCriticalBg,
                    border = BorderStroke(1.dp, SolWhaleColors.HairlineStrong),
                ) {
                    Text(
                        text = errorMessage ?: "",
                        color = SolWhaleColors.BadgeCriticalFg,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }

            val res = scanResult
            if (res != null) {
                Spacer(modifier = Modifier.height(20.dp))
                ScanResultSection(
                    result = res,
                    onOpenUrl = onOpenUrl,
                    onNavigatePlans = onNavigatePlans,
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
                            .clickable { onShareResult(res) }
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LineIcon(Glyph.SHARE, SolWhaleColors.TextPrimary, size = 16.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share result", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                    Box(
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable { scanResult = null }
                            .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("Clear", color = SolWhaleColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
