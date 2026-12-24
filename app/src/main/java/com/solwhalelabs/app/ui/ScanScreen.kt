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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.ApiOutcome
import com.solwhalelabs.app.data.CheckItem
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.InputGuard
import com.solwhalelabs.app.data.RiskLevel
import com.solwhalelabs.app.data.ScanModes
import com.solwhalelabs.app.data.ScanInputDetector
import com.solwhalelabs.app.data.ScanResult
import com.solwhalelabs.app.data.SolWhaleApi
import com.solwhalelabs.app.data.WifiChecklist
import kotlinx.coroutines.launch

@Composable
internal fun ScanScreen(
    api: SolWhaleApi,
    onOpenUrl: (String) -> Unit,
    onNavigatePlans: () -> Unit,
    launch: ScanLaunch? = null,
    onLaunchHandled: () -> Unit = {},
    onCheckCompleted: (CheckType, String) -> Unit = { _, _ -> },
    onScanRisk: (CheckType, String, Boolean) -> Unit = { _, _, _ -> },
    onShareResult: (ScanResult) -> Unit = {},
    recent: List<com.solwhalelabs.app.data.RecentChecks.RecentCheck> = emptyList(),
    onOpenRecent: (com.solwhalelabs.app.data.RecentChecks.RecentCheck) -> Unit = {},
    onRemoveRecent: (com.solwhalelabs.app.data.RecentChecks.RecentCheck) -> Unit = {},
    onClearRecent: () -> Unit = {},
    onOpenScanner: (CheckType) -> Unit = {},
    recentRisk: Map<String, Boolean> = emptyMap(),
) {
    var selectedCheck by rememberSaveable { mutableStateOf(CheckType.WEBSITE) }
    var query by rememberSaveable { mutableStateOf("") }
    var walletChain by rememberSaveable { mutableStateOf("solana") }
    var wifiFlags by remember { mutableStateOf(setOf<String>()) }
    var loading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var scanResult by remember { mutableStateOf<ScanResult?>(null) }
    val scope = rememberCoroutineScope()
    var pendingAutoRun by remember { mutableStateOf(false) }

    fun runCheck() {
        if (loading) return
        errorMessage = null
        // Only auto-detect from the default Website tab; NEVER overwrite explicit Store, Packages, AI App, Breach, or Base wallet selections!
        if (selectedCheck == CheckType.WEBSITE && query.isNotBlank()) {
            val detected = ScanInputDetector.detect(query)
            if (detected.check == CheckType.WALLET || detected.check == CheckType.BREACH) {
                selectedCheck = detected.check
                if (detected.check == CheckType.WALLET) walletChain = detected.walletChain
            }
        }
        if (selectedCheck == CheckType.WIFI_ROUTER) {
            val wifiResult = WifiChecklist.evaluate(wifiFlags)
            scanResult = wifiResult
            onCheckCompleted(CheckType.WIFI_ROUTER, "Wi-Fi & router")
            onScanRisk(CheckType.WIFI_ROUTER, "Wi-Fi & router", wifiResult.riskLevel != RiskLevel.CLEAR)
            return
        }
        loading = true
        scope.launch {
            val outcome = when (selectedCheck) {
                CheckType.WEBSITE -> if (InputGuard.isValidEmail(query)) api.scanBreach(query) else api.scanWebsite(query)
                CheckType.AI_APP -> api.scanAiApp(query)
                CheckType.STORE -> api.scanStore(query)
                CheckType.WALLET -> api.scanWallet(query, walletChain)
                CheckType.PACKAGES -> api.scanPackages(query)
                CheckType.BREACH -> api.scanBreach(query)
                CheckType.WIFI_ROUTER -> ApiOutcome.Success(WifiChecklist.evaluate(wifiFlags))
            }
            loading = false
            when (outcome) {
                is ApiOutcome.Success -> {
                    errorMessage = null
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

    LaunchedEffect(launch?.nonce) {
        val l = launch ?: return@LaunchedEffect
        selectedCheck = l.check
        query = l.query
        walletChain = l.walletChain
        errorMessage = null
        scanResult = null
        pendingAutoRun = l.autoRun
        onLaunchHandled()
    }

    LaunchedEffect(pendingAutoRun) {
        if (pendingAutoRun) {
            pendingAutoRun = false
            runCheck()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .ambientTopGlow(strength = 0.55f)
            .verticalScroll(rememberScrollState())
                .imePadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = "What should we check?",
            color = SolWhaleColors.TextPrimary,
            fontSize = 27.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Paste anything and we detect the scan type.",
            color = SolWhaleColors.TextMuted,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(modifier = Modifier.height(22.dp))

        // Unified pill scan bar with an inline submit arrow
        val barReady = if (selectedCheck == CheckType.WIFI_ROUTER) true else query.isNotBlank()
        val submit: () -> Unit = {
            if (selectedCheck == CheckType.WIFI_ROUTER || query.isNotBlank()) runCheck()
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(SolWhaleColors.GroupSurface)
                .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(28.dp))
                .padding(start = 18.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LineIcon(Glyph.SCAN, SolWhaleColors.TextMuted, size = 20.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty() && selectedCheck != CheckType.WIFI_ROUTER) {
                    Text(
                        text = if (selectedCheck == CheckType.WIFI_ROUTER) ScanModes.placeholderFor(selectedCheck) else UNIVERSAL_SCAN_PLACEHOLDER,
                        color = SolWhaleColors.Placeholder,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (selectedCheck != CheckType.WIFI_ROUTER) {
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
                            keyboardType = when (selectedCheck) {
                                CheckType.BREACH -> KeyboardType.Email
                                CheckType.WEBSITE, CheckType.AI_APP, CheckType.STORE -> KeyboardType.Uri
                                else -> KeyboardType.Text
                            },
                            imeAction = ImeAction.Search,
                            autoCorrectEnabled = false,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { submit() }, onGo = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { contentDescription = "Scan input" },
                    )
                } else {
                    Text(
                        text = selectedCheck.pillLabel,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 16.sp,
                        maxLines = 1,
                    )
                }
            }
            if (query.isNotBlank() && selectedCheck != CheckType.WIFI_ROUTER) {
                val detectedLabel = when (ScanInputDetector.detect(query).check) {
                    CheckType.WALLET -> "Wallet"
                    CheckType.AI_APP -> "AI App"
                    else -> if (InputGuard.isValidEmail(query)) "Email" else "Website"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(ToolsPalette.PrimaryBlue.copy(alpha = 0.16f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(detectedLabel, color = ToolsPalette.Blue, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            if (query.isNotEmpty() && selectedCheck != CheckType.WIFI_ROUTER) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            query = ""
                            errorMessage = null
                        }
                        .semantics { contentDescription = "Clear scan input" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(if (barReady && !loading) ToolsPalette.PrimaryBlue else SolWhaleColors.PillSlateBg)
                    .clickable(enabled = barReady && !loading) { submit() }
                    .semantics { contentDescription = "Run scan" },
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ToolsPalette.White,
                    )
                } else {
                    LineIcon(
                        Glyph.ARROW_UP,
                        if (barReady) ToolsPalette.White else SolWhaleColors.ArrowIdleFg,
                        size = 18.dp,
                        strokeWidth = 2.dp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            dedicatedScannerRows.forEach { row ->
                ScannerTypeCard(
                    row = row,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenScanner(row.check) },
                )
            }
        }

        if (selectedCheck == CheckType.WIFI_ROUTER) {
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = SolWhaleColors.GroupSurface,
                border = BorderStroke(1.dp, SolWhaleColors.GroupBorder),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    WifiChecklistCard(
                        flaggedIds = wifiFlags,
                        onToggle = { id, checked ->
                            wifiFlags = if (checked) wifiFlags + id else wifiFlags - id
                        },
                    )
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

        Spacer(modifier = Modifier.height(4.dp))

        if (recent.isEmpty() && scanResult == null) {
            Spacer(modifier = Modifier.height(24.dp))
            SectionLabel("Recent scans")
            Text(
                text = "Your recent scans will appear here.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                modifier = Modifier.padding(start = 6.dp),
            )
        }

        if (recent.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) { SectionLabel("Recent scans") }
                Text(
                    text = "Clear",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClearRecent)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            GroupedContainer {
                recent.take(5).forEachIndexed { index, item ->
                    if (index > 0) GroupDivider()
                    val check = CheckType.entries.firstOrNull { it.id == item.checkId }
                    val (recentIcon, recentColor) = recentScanTile(check)
                    val risk = recentRisk[recentRiskKey(item)]
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenRecent(item) }
                            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SmallTintTile(recentIcon, recentColor)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.target,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(check?.pillLabel ?: "Check", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                        }
                        if (risk != null) {
                            Spacer(modifier = Modifier.width(8.dp))
                            ResultPill(risk)
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { onRemoveRecent(item) }
                                .semantics { contentDescription = "Remove recent check" },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 15.dp)
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@Composable
internal fun WifiChecklistCard(
    flaggedIds: Set<String>,
    onToggle: (String, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Toggle any item that applies to your router, Wi-Fi, or smart cameras:",
            color = SolWhaleColors.TextSecondary,
            fontSize = 13.sp,
        )
        WifiChecklist.questions.forEach { q ->
            val checked = flaggedIds.contains(q.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SolWhaleColors.SurfaceElevated)
                    .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
                    .clickable { onToggle(q.id, !checked) }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = q.title,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = q.prompt,
                        color = SolWhaleColors.TextMuted,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Switch(
                    checked = checked,
                    onCheckedChange = { onToggle(q.id, it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SolWhaleColors.ButtonPrimaryFg,
                        checkedTrackColor = SolWhaleColors.ButtonPrimaryBg,
                        uncheckedThumbColor = SolWhaleColors.TextMuted,
                        uncheckedTrackColor = SolWhaleColors.Canvas,
                        uncheckedBorderColor = SolWhaleColors.HairlineStrong,
                    ),
                )
            }
        }
    }
}

@Composable
internal fun ScanResultSection(
    result: ScanResult,
    onOpenUrl: (String) -> Unit,
    onNavigatePlans: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SolWhaleColors.SurfaceLow,
        border = BorderStroke(1.dp, SolWhaleColors.Hairline),
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RiskBadge(level = result.riskLevel)
                Text(
                    text = result.target,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 12.dp),
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = result.headline,
                color = SolWhaleColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = result.summaryLine,
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 19.sp,
            )

            if (result.metadata.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    result.metadata.take(3).forEach { (k, v) ->
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SolWhaleColors.SurfaceElevated)
                                .padding(10.dp),
                        ) {
                            Text(text = k, color = SolWhaleColors.TextMuted, fontSize = 11.sp)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = v,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            result.recommendedPlan?.let { plan ->
                Spacer(modifier = Modifier.height(16.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = SolWhaleColors.SurfaceElevated,
                    border = BorderStroke(1.dp, SolWhaleColors.HairlineStrong),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "Recommended Lockdown",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = plan.title + " (" + plan.priceLabel + ")",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = plan.summary,
                            color = SolWhaleColors.TextMuted,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onNavigatePlans,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SolWhaleColors.ButtonPrimaryBg,
                                    contentColor = SolWhaleColors.ButtonPrimaryFg,
                                ),
                            ) {
                                Text("Get Plan", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                            OutlinedButton(
                                onClick = onNavigatePlans,
                                modifier = Modifier.heightIn(min = 48.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, SolWhaleColors.HairlineStrong),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = SolWhaleColors.TextPrimary,
                                ),
                            ) {
                                Text("All Plans", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    if (result.items.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            result.items.forEach { item ->
                CheckItemCard(item = item)
            }
        }
    }

    if (result.nextSteps.isNotEmpty()) {
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = SolWhaleColors.SurfaceLow,
            border = BorderStroke(1.dp, SolWhaleColors.Hairline),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Priority Action Steps",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(10.dp))
                result.nextSteps.forEachIndexed { idx, step ->
                    Text(
                        text = (idx + 1).toString() + ". " + step,
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
internal fun CheckItemCard(item: CheckItem) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SolWhaleColors.SurfaceLow,
        border = BorderStroke(1.dp, SolWhaleColors.Hairline),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f).padding(end = 10.dp),
                )
                RiskBadge(level = item.risk)
            }
            if (item.detail.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.detail,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
            if (item.action.isNotBlank() && item.risk != RiskLevel.CLEAR) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Fix: " + item.action,
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }
}

@Composable
internal fun RiskBadge(level: RiskLevel) {
    val (bg, fg) = when (level) {
        RiskLevel.CRITICAL -> SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
        RiskLevel.HIGH -> SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
        RiskLevel.MEDIUM, RiskLevel.LOW -> SolWhaleColors.BadgeMediumBg to SolWhaleColors.BadgeMediumFg
        RiskLevel.CLEAR -> SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = level.label.uppercase(),
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.6.sp,
        )
    }
}


/** Request from Home / recent checks to open the Scan tab pre-filled (and optionally run). */
data class ScanLaunch(
    val check: CheckType,
    val query: String,
    val autoRun: Boolean,
    val nonce: Int,
    val walletChain: String = "solana",
)

/** Placeholder for the universal Scan search bar (v1.5.5). */
internal const val UNIVERSAL_SCAN_PLACEHOLDER = "Paste a website, email, wallet or AI app"

/** Side-by-side scanner card on the Scan tab (v1.6.0). */
@Composable
internal fun ScannerTypeCard(row: DedicatedScannerRow, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(shape)
            .background(SolWhaleColors.GroupSurface)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconTile(icon = row.icon, accent = row.tileColor, tileColor = row.tileColor)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = row.title,
            color = SolWhaleColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}
