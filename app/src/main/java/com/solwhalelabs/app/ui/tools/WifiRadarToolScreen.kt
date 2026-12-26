package com.solwhalelabs.app.ui.tools

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.solwhalelabs.app.tools.wifiradar.WifiChecklistLogic
import com.solwhalelabs.app.tools.wifiradar.WifiChecklistPrefs
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.SectionLabel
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.wifiradar.DiscoveredDevice
import com.solwhalelabs.app.tools.wifiradar.LanScanProgress
import com.solwhalelabs.app.tools.wifiradar.LanScannerEngine
import com.solwhalelabs.app.tools.wifiradar.LanValidator
import com.solwhalelabs.app.tools.wifiradar.NetworkSnapshot
import com.solwhalelabs.app.tools.wifiradar.PortCheckResult
import com.solwhalelabs.app.tools.wifiradar.RiskSeverity
import com.solwhalelabs.app.tools.wifiradar.WifiDefenceEvaluator
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WifiRadarToolScreen(
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val engine = remember(context) { LanScannerEngine(context) }

    var subTab by remember { mutableIntStateOf(0) } // 0 = Radar, 1 = Ports, 2 = Wi-Fi
    var snapshot by remember { mutableStateOf<NetworkSnapshot?>(null) }
    var scanProgress by remember { mutableStateOf(LanScanProgress()) }
    var portTargetIp by remember { mutableStateOf("") }
    var portRunning by remember { mutableStateOf(false) }
    var portResult by remember { mutableStateOf<PortCheckResult?>(null) }
    var portError by remember { mutableStateOf<String?>(null) }

    fun refreshSnapshot() {
        val snap = engine.inspectCurrentNetwork()
        snapshot = snap
        if (portTargetIp.isBlank() && !snap.gatewayIp.isNullOrBlank()) {
            portTargetIp = snap.gatewayIp
        }
    }

    LaunchedEffect(Unit) {
        refreshSnapshot()
    }

    fun buildShareSummary(): String = buildString {
        appendLine("SolWhale Wi-Fi Radar")
        val snap = snapshot
        if (snap != null && snap.isWifiConnected) {
            appendLine("Subnet: ${snap.subnetCidr ?: "Unknown"} | Gateway: ${snap.gatewayIp ?: "Unknown"}")
            appendLine("Devices discovered: ${scanProgress.devices.size}")
        } else {
            appendLine("Not connected to Wi-Fi.")
        }
        portResult?.let { pr ->
            appendLine("Port check (${pr.targetIp}): ${pr.openRisks.size} risky port(s) open")
        }
        appendLine("https://solwhalelabs.com/")
        append("@solwhalelabs")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "SolWhale Wi-Fi Radar",
            onClose = onClose,
            onShare = { onShare("SolWhale Wi-Fi Radar", buildShareSummary()) },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "On-device scan of devices on your Wi-Fi, router exposure and Wi-Fi defence check. Zero location permissions.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            ToolSegmentRow(
                labels = listOf("Radar", "Ports", "Wi-Fi"),
                selectedIndex = subTab,
                onSelect = { subTab = it },
            )

            when (subTab) {
                0 -> {
                    val snap = snapshot
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SolWhaleColors.SurfaceLow,
                        border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (snap?.isWifiConnected == true) "Wi-Fi Connected" else "Wi-Fi Not Connected",
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                ToolBadge(
                                    label = snap?.subnetCidr ?: "Offline",
                                    bg = SolWhaleColors.SurfaceElevated,
                                    fg = SolWhaleColors.TextSecondary,
                                )
                            }
                            Text(
                                text = "Local IP: ${snap?.localIp ?: "—"}   Gateway: ${snap?.gatewayIp ?: "—"}",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                ToolPillButton(
                                    label = if (scanProgress.isScanning) "Scanning..." else "Scan local Wi-Fi",
                                    primary = true,
                                    enabled = !scanProgress.isScanning && snap?.isWifiConnected == true,
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val current = engine.inspectCurrentNetwork()
                                        snapshot = current
                                        scanProgress = LanScanProgress(isScanning = true, scannedHosts = 0, totalHosts = 254, devices = emptyList(), statusText = "Scanning local subnet...")
                                        scope.launch {
                                            val devices = engine.scanLocalSubnet(current) { scanned, total, found ->
                                                scanProgress = LanScanProgress(
                                                    isScanning = scanned < total,
                                                    scannedHosts = scanned,
                                                    totalHosts = total,
                                                    devices = found,
                                                    statusText = if (scanned < total) "Scanning $scanned / $total hosts..." else "Found ${found.size} device(s) on local Wi-Fi.",
                                                )
                                            }
                                            scanProgress = LanScanProgress(
                                                isScanning = false,
                                                scannedHosts = 254,
                                                totalHosts = 254,
                                                devices = devices,
                                                statusText = "Scan complete — ${devices.size} device(s) discovered.",
                                            )
                                        }
                                    },
                                )
                                ToolPillButton(
                                    label = "Refresh",
                                    primary = false,
                                    onClick = ::refreshSnapshot,
                                )
                            }
                            if (scanProgress.isScanning) {
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { (scanProgress.scannedHosts.toFloat() / scanProgress.totalHosts.coerceAtLeast(1)).coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(),
                                    color = SolWhaleColors.TextPrimary,
                                    trackColor = SolWhaleColors.HairlineStrong,
                                )
                            }
                            Text(
                                text = scanProgress.statusText,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }

                    if (scanProgress.devices.isNotEmpty()) {
                        Text(
                            text = "DISCOVERED DEVICES (${scanProgress.devices.size})",
                            color = SolWhaleColors.Placeholder,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            scanProgress.devices.forEach { dev ->
                                DeviceRowCard(
                                    device = dev,
                                    onInspectPorts = {
                                        portTargetIp = dev.ip
                                        subTab = 1
                                    },
                                )
                            }
                        }
                    }
                }

                1 -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SolWhaleColors.SurfaceLow,
                        border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Authorised LAN Port Check",
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Checks common exposed router and camera ports (Telnet, FTP, SMB, RTSP, HTTP admin) on a local network IP you own.",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                            OutlinedTextField(
                                value = portTargetIp,
                                onValueChange = { portTargetIp = it; portError = null },
                                singleLine = true,
                                placeholder = { Text("192.168.1.1", color = SolWhaleColors.Placeholder) },
                                trailingIcon = if (portTargetIp.isNotEmpty()) {
                                    {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    portTargetIp = ""
                                                    portError = null
                                                    portResult = null
                                                }
                                                .semantics { contentDescription = "Clear target IP" },
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                                        }
                                    }
                                } else null,
                                modifier = Modifier.fillMaxWidth(),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = SolWhaleColors.TextPrimary,
                                    unfocusedTextColor = SolWhaleColors.TextPrimary,
                                    focusedBorderColor = SolWhaleColors.FocusBorder,
                                    unfocusedBorderColor = SolWhaleColors.HairlineStrong,
                                    focusedContainerColor = SolWhaleColors.Canvas,
                                    unfocusedContainerColor = SolWhaleColors.Canvas,
                                ),
                            )
                            if (portError != null) {
                                Text(portError!!, color = SolWhaleColors.BadgeCriticalFg, fontSize = 12.sp)
                            }
                            ToolPillButton(
                                label = if (portRunning) "Checking ports..." else "Run risky port check",
                                primary = true,
                                enabled = !portRunning,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val ip = portTargetIp.trim()
                                    if (!LanValidator.isRfc1918LanIp(ip)) {
                                        portError = "Enter a local network IPv4 address (10.x, 172.16-31.x, or 192.168.x)."
                                        return@ToolPillButton
                                    }
                                    portError = null
                                    portRunning = true
                                    scope.launch {
                                        portResult = engine.scanHostPorts(ip)
                                        portRunning = false
                                    }
                                },
                            )
                        }
                    }

                    portResult?.let { res ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = SolWhaleColors.SurfaceLow,
                            border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(res.targetIp, color = SolWhaleColors.TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
                                    val badge = if (res.openRisks.isEmpty()) SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
                                    else SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
                                    ToolBadge(
                                        label = if (res.openRisks.isEmpty()) "0 Risky Ports Open" else "${res.openRisks.size} Exposed",
                                        bg = badge.first,
                                        fg = badge.second,
                                    )
                                }
                                Text(
                                    text = "Checked ${res.checkedPorts.size} ports in ${res.durationMs}ms.",
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 12.sp,
                                )
                                res.openRisks.forEach { risk ->
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SolWhaleColors.Canvas)
                                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "Port ${risk.port} (${risk.serviceName}) — ${risk.warningTitle}",
                                            color = SolWhaleColors.TextPrimary,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(risk.plainWarning, color = SolWhaleColors.TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                                        Text("Fix: ${risk.fixStep}", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    val snap = snapshot
                    val secEval = WifiDefenceEvaluator.evaluateSecurity(snap?.securityTypeCode, snap?.isWifiConnected == true)
                    val dnsEval = WifiDefenceEvaluator.evaluateDnsAndPortal(snap?.dnsServers.orEmpty(), snap?.gatewayIp, snap?.isCaptivePortal == true, snap?.isWifiConnected == true)

                    AssessmentCard(
                        title = "Wi-Fi Encryption: ${secEval.securityLabel}",
                        severity = secEval.severity,
                        headline = secEval.headline,
                        detail = secEval.detail,
                    )
                    AssessmentCard(
                        title = "DNS Resolver Check",
                        severity = dnsEval.severity,
                        headline = dnsEval.headline,
                        detail = dnsEval.detail,
                    )
                    RouterHardeningChecklistCard(gatewayIp = snap?.gatewayIp)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DeviceRowCard(
    device: DiscoveredDevice,
    onInspectPorts: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspectPorts),
        shape = RoundedCornerShape(14.dp),
        color = SolWhaleColors.SurfaceLow,
        border = BorderStroke(1.dp, SolWhaleColors.Hairline),
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = device.ip,
                    color = SolWhaleColors.TextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                val tag = when {
                    device.isGateway -> "Gateway"
                    device.isSelf -> "This device"
                    else -> device.category.label
                }
                ToolBadge(tag, SolWhaleColors.SurfaceElevated, SolWhaleColors.TextSecondary)
            }
            val meta = listOfNotNull(
                device.vendor,
                device.hostname?.takeIf { it != device.ip },
                device.macAddress,
            ).joinToString(" · ")
            if (meta.isNotEmpty()) {
                Text(meta, color = SolWhaleColors.TextMuted, fontSize = 12.sp)
            }
            if (device.openQuickPorts.isNotEmpty()) {
                Text(
                    text = "Open ports: ${device.openQuickPorts.joinToString(", ")} · Tap to run full port check",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 11.sp,
                )
            }
        }
    }
}

@Composable
private fun AssessmentCard(
    title: String,
    severity: RiskSeverity,
    headline: String,
    detail: String,
) {
    val (bg, fg) = when (severity) {
        RiskSeverity.CRITICAL -> SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
        RiskSeverity.HIGH -> SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
        RiskSeverity.MEDIUM -> SolWhaleColors.BadgeMediumBg to SolWhaleColors.BadgeMediumFg
        RiskSeverity.CLEAR -> SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SolWhaleColors.SurfaceLow,
        border = BorderStroke(1.dp, SolWhaleColors.Hairline),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                ToolBadge(severity.label, bg, fg)
            }
            Text(headline, color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
            Text(detail, color = SolWhaleColors.TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}


@Composable
internal fun RouterHardeningChecklistCard(gatewayIp: String?) {
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var report by remember {
        mutableStateOf(
            com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine.evaluate(
                com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine.captureLiveSnapshot(context),
            ),
        )
    }
    val scope = rememberCoroutineScope()
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var scanCount by remember { mutableIntStateOf(0) }

    fun runLiveNetworkScan() {
        if (scanning) return
        scanning = true
        scanStatus = null
        scope.launch {
            try {
                val snap = withContext(Dispatchers.IO) {
                    com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine.captureLiveSnapshot(context)
                }
                report = com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine.evaluate(snap)

                // Also sweep the local subnet so the tap always produces a visible result.
                val lan = LanScannerEngine(context)
                val net = withContext(Dispatchers.IO) { lan.inspectCurrentNetwork() }
                val ip = net.localIp
                scanStatus = if (!net.isWifiConnected || ip == null || !LanValidator.isRfc1918LanIp(ip)) {
                    "Connect to Wi-Fi, then scan"
                } else {
                    val devices = lan.scanLocalSubnet(net) { _, _, _ -> }
                    scanCount++
                    val n = devices.size
                    (if (n == 1) "1 device found" else "$n devices found") + " \u00B7 scan $scanCount"
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                scanStatus = "Scan could not finish. Try again"
            } finally {
                scanning = false
            }
        }
    }

    val overallTone = when (report.overallTone) {
        com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.OK -> LiveCheckTone.OK
        com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.CHECK -> LiveCheckTone.CHECK
        com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.RISK -> LiveCheckTone.RISK
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Live summary header + single crisp "Scan network" pill
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(SolWhaleColors.GroupSurface)
                .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(report.headline, color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(report.summary, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                }
                LiveStatusPill(
                    label = when (report.overallTone) {
                        com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.OK -> "OK"
                        com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.CHECK -> "Check"
                        com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.RISK -> "Risk"
                    },
                    tone = overallTone,
                )
            }
            ToolPillButton(
                label = if (scanning) "Scanning network…" else "Scan network",
                primary = true,
                enabled = !scanning,
                modifier = Modifier.fillMaxWidth(),
                onClick = ::runLiveNetworkScan,
            )
            scanStatus?.let { status ->
                Text(
                    text = status,
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }

        // Grouped NordVPN-style live result rows (ZERO manual checkboxes)
        GroupedContainer {
            report.items.forEachIndexed { idx, item ->
                if (idx > 0) GroupDivider(inset = 16.dp)
                val rowTone = when (item.tone) {
                    com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.OK -> LiveCheckTone.OK
                    com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.CHECK -> LiveCheckTone.CHECK
                    com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.RISK -> LiveCheckTone.RISK
                }
                val pillText = when (item.tone) {
                    com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.OK -> "OK"
                    com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.CHECK -> "Check"
                    com.solwhalelabs.app.tools.wifiradar.RouterCheckTone.RISK -> "Risk"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(item.title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(item.value, color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text(item.detail, color = SolWhaleColors.TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                    LiveStatusPill(pillText, rowTone)
                }
            }
        }
    }
}
