package com.solwhalelabs.app.ui
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.ApiOutcome
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.CheckItem
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.PlanCategory
import com.solwhalelabs.app.data.PlanItem
import com.solwhalelabs.app.data.RiskLevel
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
    onShareResult: (ScanResult) -> Unit = {},
    recent: List<com.solwhalelabs.app.data.RecentChecks.RecentCheck> = emptyList(),
    onOpenRecent: (com.solwhalelabs.app.data.RecentChecks.RecentCheck) -> Unit = {},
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
        if (selectedCheck == CheckType.WIFI_ROUTER) {
            val wifiResult = WifiChecklist.evaluate(wifiFlags)
            scanResult = wifiResult
            onCheckCompleted(CheckType.WIFI_ROUTER, "Wi-Fi & router")
            return
        }
        loading = true
        scope.launch {
            val outcome = when (selectedCheck) {
                CheckType.WEBSITE -> api.scanWebsite(query)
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SolWhale",
                color = SolWhaleColors.TextPrimary,
                fontSize = 24.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.5).sp,
            )
            Text(
                text = "Anti-Hacking Suite",
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Pill shortcuts for all 7 anti-hacking checks
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CheckType.entries.forEach { check ->
                val active = check == selectedCheck
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (active) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.SurfaceLow)
                        .border(
                            width = 1.dp,
                            color = if (active) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.HairlineStrong,
                            shape = RoundedCornerShape(999.dp),
                        )
                        .clickable {
                            selectedCheck = check
                            errorMessage = null
                            scanResult = null
                            query = ""
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = check.pillLabel,
                        color = if (active) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Scanner Card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SolWhaleColors.SurfaceLow,
            border = BorderStroke(1.dp, SolWhaleColors.Hairline),
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = selectedCheck.title,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = selectedCheck.subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(modifier = Modifier.height(16.dp))

                if (selectedCheck == CheckType.WIFI_ROUTER) {
                    WifiChecklistCard(
                        flaggedIds = wifiFlags,
                        onToggle = { id, checked ->
                            wifiFlags = if (checked) wifiFlags + id else wifiFlags - id
                        },
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                } else {
                    if (selectedCheck == CheckType.WALLET) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf("solana" to "Solana", "ethereum" to "Ethereum", "base" to "Base").forEach { (id, label) ->
                                val active = walletChain == id
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) SolWhaleColors.SurfaceElevated else Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (active) SolWhaleColors.TextPrimary else SolWhaleColors.HairlineStrong,
                                            RoundedCornerShape(10.dp),
                                        )
                                        .clickable { walletChain = id },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        color = if (active) SolWhaleColors.TextPrimary else SolWhaleColors.TextMuted,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = selectedCheck != CheckType.PACKAGES,
                        maxLines = if (selectedCheck == CheckType.PACKAGES) 4 else 1,
                        placeholder = {
                            Text(
                                text = selectedCheck.placeholder,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 14.sp,
                            )
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = SolWhaleColors.TextPrimary,
                            unfocusedTextColor = SolWhaleColors.TextPrimary,
                            focusedContainerColor = SolWhaleColors.SurfaceElevated,
                            unfocusedContainerColor = SolWhaleColors.SurfaceElevated,
                            focusedBorderColor = SolWhaleColors.TextPrimary,
                            unfocusedBorderColor = SolWhaleColors.HairlineStrong,
                            cursorColor = SolWhaleColors.TextPrimary,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = when (selectedCheck) {
                                CheckType.BREACH -> KeyboardType.Email
                                CheckType.WEBSITE, CheckType.AI_APP, CheckType.STORE -> KeyboardType.Uri
                                else -> KeyboardType.Text
                            },
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { runCheck() }),
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                }

                Button(
                    onClick = { runCheck() },
                    enabled = !loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolWhaleColors.ButtonPrimaryBg,
                        contentColor = SolWhaleColors.ButtonPrimaryFg,
                        disabledContainerColor = SolWhaleColors.HairlineStrong,
                        disabledContentColor = SolWhaleColors.TextMuted,
                    ),
                ) {
                    if (loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = SolWhaleColors.ButtonPrimaryFg,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Checking...", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    } else {
                        Text(selectedCheck.buttonLabel, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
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

        if (recent.isNotEmpty() && scanResult == null && !loading) {
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "RECENT CHECKS",
                color = SolWhaleColors.Placeholder,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recent.forEach { item ->
                    Box(
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(SolWhaleColors.SurfaceLow)
                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                            .clickable { onOpenRecent(item) }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(item.target, color = SolWhaleColors.TextSecondary, fontSize = 13.sp, maxLines = 1)
                    }
                }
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
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
                    .clickable { onShareResult(res) }
                    .padding(horizontal = 18.dp)
                    .align(Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LineIcon(Glyph.SHARE, SolWhaleColors.TextPrimary, size = 18.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Share result", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    val domain = com.solwhalelabs.app.data.DomainDetector.normaliseDomain(query)
                    val targetUrl = if (domain != null) {
                        "https://solwhalelabs.com/shadow-map/?domain=$domain"
                    } else {
                        "https://solwhalelabs.com/shadow-map/"
                    }
                    onOpenUrl(targetUrl)
                },
            shape = RoundedCornerShape(14.dp),
            color = SolWhaleColors.SurfaceLow,
            border = BorderStroke(1.dp, SolWhaleColors.Hairline),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Attack-Surface Shadow Map",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Map exposed subdomains, DNS & mail posture",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Open →",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = Catalog.FOOTER_TEXT,
            color = SolWhaleColors.TextMuted,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(12.dp))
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
                                onClick = { onOpenUrl(plan.checkoutUrl) },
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
