package com.solwhalelabs.app.ui.tools

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.wiretap.ExposureLevel
import com.solwhalelabs.app.tools.wiretap.WiretapCheckEngine
import com.solwhalelabs.app.tools.wiretap.WiretapInput
import com.solwhalelabs.app.tools.wiretap.WiretapReport
import com.solwhalelabs.app.tools.wiretap.WiretapRow
import com.solwhalelabs.app.tools.wiretap.WiretapSettings
import com.solwhalelabs.app.tools.wiretap.WiretapStatus
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.security.KeyStore
import java.time.LocalDate

private fun readWiretapInput(context: Context): WiretapInput {
    val cr = context.contentResolver
    val aliases = runCatching {
        val ks = KeyStore.getInstance("AndroidCAStore")
        ks.load(null)
        ks.aliases().toList()
    }.getOrNull()

    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val proxy = runCatching { cm?.defaultProxy }.getOrNull()
    var proxyHost = proxy?.host
    var proxyPort = proxy?.port
    if (proxyHost.isNullOrBlank()) {
        proxyHost = System.getProperty("http.proxyHost")
        proxyPort = System.getProperty("http.proxyPort")?.toIntOrNull()
    }

    val vpn = runCatching {
        val active = cm?.activeNetwork ?: return@runCatching false
        val caps = cm.getNetworkCapabilities(active)
        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true) return@runCatching true
        cm.allNetworks.any { n -> cm.getNetworkCapabilities(n)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }.getOrNull()

    val dnsMode = runCatching { Settings.Global.getString(cr, "private_dns_mode") }.getOrNull()
    val dnsSpecifier = runCatching { Settings.Global.getString(cr, "private_dns_specifier") }.getOrNull()

    val services = runCatching {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)?.map { info ->
            val label = runCatching { info.resolveInfo?.loadLabel(context.packageManager)?.toString() }.getOrNull()
            label?.takeIf { it.isNotBlank() } ?: info.id ?: "Unknown service"
        }?.distinct()
    }.getOrNull()

    val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
    val lock = runCatching { km?.isDeviceSecure }.getOrNull()
    val dev = runCatching { Settings.Global.getInt(cr, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED) }.getOrNull()
    val adb = runCatching { Settings.Global.getInt(cr, Settings.Global.ADB_ENABLED) }.getOrNull()

    return WiretapInput(
        caAliases = aliases,
        proxyHost = proxyHost,
        proxyPort = proxyPort,
        vpnActive = vpn,
        dnsMode = dnsMode,
        dnsSpecifier = dnsSpecifier,
        accessibilityServices = services,
        screenLockSet = lock,
        developerOptions = dev,
        adbEnabled = adb,
        securityPatch = Build.VERSION.SECURITY_PATCH,
        today = LocalDate.now(),
    )
}

private fun openWiretapSettings(context: Context, target: WiretapSettings) {
    val action = when (target) {
        WiretapSettings.ACCESSIBILITY -> Settings.ACTION_ACCESSIBILITY_SETTINGS
        WiretapSettings.SECURITY -> Settings.ACTION_SECURITY_SETTINGS
        WiretapSettings.DEVELOPER -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        WiretapSettings.WIFI -> Settings.ACTION_WIFI_SETTINGS
        WiretapSettings.WIRELESS -> Settings.ACTION_WIRELESS_SETTINGS
        WiretapSettings.NONE -> return
    }
    val ok = runCatching { context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    if (!ok) runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
fun WiretapCheckToolScreen(onClose: () -> Unit, onCompleted: (exposureCount: Int) -> Unit = {}) {
    val context = LocalContext.current
    var scanning by remember { mutableStateOf(false) }
    var step by remember { mutableIntStateOf(0) }
    var report by remember { mutableStateOf<WiretapReport?>(null) }
    var runId by remember { mutableIntStateOf(0) }

    LaunchedEffect(runId) {
        if (runId == 0) return@LaunchedEffect
        scanning = true
        report = null
        step = 0
        val result = withContext(Dispatchers.IO) {
            runCatching { WiretapCheckEngine.evaluate(readWiretapInput(context)) }.getOrNull()
        }
        // Smooth step-by-step sweep across the six checks, about 1.8 s in total.
        for (i in 1..6) {
            delay(300)
            step = i
        }
        report = result
        result?.let { r -> onCompleted(r.rows.count { it.status == WiretapStatus.WARNING }) }
        scanning = false
    }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Phone Wiretap Check", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Checks this phone for settings and apps that could redirect or watch your traffic. Everything stays on this device.",
                color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp,
            )

            val rep = report
            if (rep == null && !scanning) {
                GroupedContainer {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                        Text("Six checks, one tap", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(8.dp))
                        WiretapCheckEngine.stepTitles.forEachIndexed { i, t ->
                            Text((i + 1).toString() + ".  " + t, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    CompactAction(label = "Start check", onClick = { runId++ })
                }
            }

            if (scanning) {
                GroupedContainer {
                    Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Checking…", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        WiretapCheckEngine.stepTitles.forEachIndexed { i, t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(t, color = if (i < step) SolWhaleColors.TextPrimary else SolWhaleColors.TextMuted, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                if (i < step) StatusPill("Done", StatusTone.GREEN)
                            }
                        }
                        ScanBar(progress = step / 6f)
                    }
                }
            }

            if (rep != null && !scanning) {
                ExposureRing(rep)
                SectionLabel("Checks")
                GroupedContainer {
                    rep.rows.forEachIndexed { i, row ->
                        if (i > 0) GroupDivider(inset = 18.dp)
                        WiretapRowBlock(row) { openWiretapSettings(context, row.settings) }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    CompactAction(label = "Check again", onClick = { runId++ })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ScanBar(progress: Float) {
    val animated by animateFloatAsState(targetValue = progress, animationSpec = tween(280), label = "scan")
    val track = SolWhaleColors.IconTile
    val fill = SolWhaleColors.AccentTeal
    Canvas(modifier = Modifier.fillMaxWidth().height(6.dp)) {
        val r = size.height / 2f
        drawRoundRect(track, Offset.Zero, Size(size.width, size.height), androidx.compose.ui.geometry.CornerRadius(r, r))
        drawRoundRect(fill, Offset.Zero, Size(size.width * animated, size.height), androidx.compose.ui.geometry.CornerRadius(r, r))
    }
}

@Composable
private fun ExposureRing(report: WiretapReport) {
    val target = if (report.index == 0) 1f else report.index / 100f
    val animated by animateFloatAsState(targetValue = target, animationSpec = tween(900), label = "ring")
    val ringColor = when (report.level) {
        ExposureLevel.LOW -> ToolsPalette.ProtectedEmerald
        ExposureLevel.REVIEW -> SolWhaleColors.AccentAmber
        ExposureLevel.HIGH -> SolWhaleColors.AccentCoral
    }
    val track = SolWhaleColors.IconTile
    GroupedContainer {
        Column(modifier = Modifier.fillMaxWidth().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.size(168.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val inset = stroke / 2f
                    drawArc(
                        color = track, startAngle = -90f, sweepAngle = 360f, useCenter = false,
                        topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                    if (animated > 0f) {
                        drawArc(
                            color = ringColor, startAngle = -90f, sweepAngle = 360f * animated, useCenter = false,
                            topLeft = Offset(inset, inset), size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(report.index.toString(), color = SolWhaleColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.SemiBold)
                    Text("of 100", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text("Phone Exposure Index", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(report.level.label, if (report.level == ExposureLevel.LOW) StatusTone.GREEN else StatusTone.SLATE)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = when (report.level) {
                    ExposureLevel.LOW -> "Nothing unusual stood out in these checks."
                    ExposureLevel.REVIEW -> "Some items are worth a look. Open Settings on any row marked Review."
                    ExposureLevel.HIGH -> "Several items could expose your traffic or screen. Review each marked row."
                },
                color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun WiretapRowBlock(row: WiretapRow, onOpenSettings: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(row.title, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            StatusPill(row.status.label, if (row.status == WiretapStatus.PASS) StatusTone.GREEN else StatusTone.SLATE)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(row.detail, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        row.items.forEach {
            Text("• " + it, color = SolWhaleColors.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (row.settings != WiretapSettings.NONE && row.status != WiretapStatus.PASS) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Fix in Settings  ›",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenSettings)
                    .padding(vertical = 4.dp),
            )
        }
    }
}
