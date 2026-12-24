package com.solwhalelabs.app.ui.tools

import android.content.Context
import android.os.Build
import android.provider.Settings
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.leakwatch.LeakWatchStore
import com.solwhalelabs.app.tools.passgen.PasswordVaultStore
import com.solwhalelabs.app.tools.permspy.PermissionSpyAnalyzer
import com.solwhalelabs.app.tools.quickcheck.QuickCheckEngine
import com.solwhalelabs.app.tools.quickcheck.QuickCheckRow
import com.solwhalelabs.app.tools.quickcheck.QuickCheckStepState
import com.solwhalelabs.app.tools.quickcheck.QuickCheckTarget
import com.solwhalelabs.app.tools.wifiradar.RouterCheckTone
import com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.security.KeyStore

@Composable
fun QuickCheckScreen(
    onClose: () -> Unit,
    onOpenTarget: (QuickCheckTarget) -> Unit,
    onSweepCompleted: (exposureCount: Int) -> Unit = {},
) {
    val context = LocalContext.current
    var runNonce by remember { mutableIntStateOf(0) }
    var rows by remember { mutableStateOf(QuickCheckEngine.initialRows()) }
    var running by remember { mutableStateOf(true) }

    LaunchedEffect(runNonce) {
        running = true
        val working = QuickCheckEngine.initialRows().toMutableList()
        rows = working.toList()

        // Step 1: Device & Wiretap Check
        working[0] = working[0].copy(state = QuickCheckStepState.CHECKING, statusLabel = "Checking…")
        rows = working.toList()
        delay(220)
        val deviceRow = withContext(Dispatchers.Default) { runDeviceWiretapCheck(context) }
        working[0] = deviceRow
        rows = working.toList()

        // Step 2: Wi-Fi & Router Check
        working[1] = working[1].copy(state = QuickCheckStepState.CHECKING, statusLabel = "Checking…")
        rows = working.toList()
        delay(220)
        val wifiRow = withContext(Dispatchers.Default) { runWifiRouterCheck(context) }
        working[1] = wifiRow
        rows = working.toList()

        // Step 3: App Permissions Check
        working[2] = working[2].copy(state = QuickCheckStepState.CHECKING, statusLabel = "Checking…")
        rows = working.toList()
        delay(220)
        val permsRow = withContext(Dispatchers.Default) { runAppPermissionsCheck(context) }
        working[2] = permsRow
        rows = working.toList()

        // Step 4: Vault & Leak Watch Status
        working[3] = working[3].copy(state = QuickCheckStepState.CHECKING, statusLabel = "Checking…")
        rows = working.toList()
        delay(200)
        val vaultRow = withContext(Dispatchers.Default) { runVaultLeakWatchCheck(context) }
        working[3] = vaultRow
        rows = working.toList()

        running = false
        val exposures = working.count { it.state == QuickCheckStepState.RISK }
        onSweepCompleted(exposures)
    }

    val summary = QuickCheckEngine.summarize(rows)
    val summaryTone = when (summary.overallState) {
        QuickCheckStepState.OK -> LiveCheckTone.OK
        QuickCheckStepState.REVIEW -> LiveCheckTone.CHECK
        QuickCheckStepState.RISK -> LiveCheckTone.RISK
        else -> LiveCheckTone.IDLE
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding(),
    ) {
        NativeToolTopBar(title = "Quick Check", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSubtitle("Unified 4-part on-device check across wiretap, Wi-Fi, permissions, and local vault.")

            // Unified Hero Summary Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(18.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            summary.headline,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            summary.detail,
                            color = SolWhaleColors.TextSecondary,
                            fontSize = 13.sp,
                        )
                    }
                    LiveStatusPill(
                        label = when (summary.overallState) {
                            QuickCheckStepState.OK -> "OK"
                            QuickCheckStepState.REVIEW -> "Review"
                            QuickCheckStepState.RISK -> "Risk"
                            else -> "${summary.completedCount}/${summary.totalCount}"
                        },
                        tone = summaryTone,
                    )
                }

                LinearProgressIndicator(
                    progress = { summary.completedCount.toFloat() / summary.totalCount.coerceAtLeast(1) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = when (summary.overallState) {
                        QuickCheckStepState.RISK -> Color(0xFFFF5C7A)
                        QuickCheckStepState.REVIEW -> Color(0xFFF0B35A)
                        else -> Color(0xFF3DD6C0)
                    },
                    trackColor = Color(0xFF232733),
                )

                ToolPillButton(
                    label = if (running) "Running checks…" else "Run again",
                    primary = !running,
                    enabled = !running,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { runNonce += 1 },
                )
            }

            Text(
                "Checks — tap any row to open",
                color = Color(0xFF8B92A5),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
            )

            // Grouped Drill-Down Rows (NordVPN style)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp)),
            ) {
                rows.forEachIndexed { idx, row ->
                    val tone = when (row.state) {
                        QuickCheckStepState.OK -> LiveCheckTone.OK
                        QuickCheckStepState.REVIEW -> LiveCheckTone.CHECK
                        QuickCheckStepState.RISK -> LiveCheckTone.RISK
                        else -> LiveCheckTone.IDLE
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTarget(row.target) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                row.title,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                row.subtitle,
                                color = SolWhaleColors.TextSecondary,
                                fontSize = 12.sp,
                                lineHeight = 16.sp,
                            )
                        }
                        if (row.state == QuickCheckStepState.CHECKING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = Color(0xFF6EA8FF),
                            )
                        } else {
                            LiveStatusPill(row.statusLabel, tone)
                        }
                        Text("›", color = SolWhaleColors.Chevron, fontSize = 18.sp)
                    }
                    if (idx < rows.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.RowDivider)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun runDeviceWiretapCheck(context: Context): QuickCheckRow {
    val adbEnabled = runCatching {
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) == 1
    }.getOrDefault(false)
    val proxyHost = runCatching { System.getProperty("http.proxyHost").orEmpty() }.getOrDefault("")
    val userCerts = runCatching {
        val ks = KeyStore.getInstance("AndroidCAStore").apply { load(null) }
        ks.aliases().toList().count { it.startsWith("user:") }
    }.getOrDefault(0)
    val rooted = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su").any { runCatching { File(it).exists() }.getOrDefault(false) }

    val issues = buildList {
        if (rooted) add("root binary")
        if (userCerts > 0) add("$userCerts custom cert")
        if (proxyHost.isNotBlank()) add("HTTP proxy")
        if (adbEnabled) add("USB debugging")
    }
    return when {
        rooted || userCerts > 0 -> QuickCheckRow(
            "device",
            "Device & Wiretap Check",
            "Spotted: ${issues.joinToString(", ")}. Tap to inspect wiretap details.",
            QuickCheckStepState.RISK,
            "Risk",
            QuickCheckTarget.WIRETAP,
        )
        issues.isNotEmpty() -> QuickCheckRow(
            "device",
            "Device & Wiretap Check",
            "Review: ${issues.joinToString(", ")}. Patch ${Build.VERSION.SECURITY_PATCH}.",
            QuickCheckStepState.REVIEW,
            "Review",
            QuickCheckTarget.WIRETAP,
        )
        else -> QuickCheckRow(
            "device",
            "Device & Wiretap Check",
            "No root, proxy, USB debug, or custom cert detected.",
            QuickCheckStepState.OK,
            "OK",
            QuickCheckTarget.WIRETAP,
        )
    }
}

private fun runWifiRouterCheck(context: Context): QuickCheckRow {
    val snap = WifiRouterCheckEngine.captureLiveSnapshot(context)
    val report = WifiRouterCheckEngine.evaluate(snap)
    val state = when (report.overallTone) {
        RouterCheckTone.RISK -> QuickCheckStepState.RISK
        RouterCheckTone.CHECK -> QuickCheckStepState.REVIEW
        RouterCheckTone.OK -> QuickCheckStepState.OK
    }
    val label = when (report.overallTone) {
        RouterCheckTone.RISK -> "Risk"
        RouterCheckTone.CHECK -> "Review"
        RouterCheckTone.OK -> "OK"
    }
    return QuickCheckRow(
        id = "wifi",
        title = "Wi-Fi & Router Check",
        subtitle = "${report.headline} · ${report.summary}",
        state = state,
        statusLabel = label,
        target = QuickCheckTarget.WIFI_ROUTER,
    )
}

private fun runAppPermissionsCheck(context: Context): QuickCheckRow {
    val alerts = runCatching { PermissionSpyAnalyzer.scanDevice(context) }.getOrDefault(emptyList())
    val highCount = alerts.count { it.level == com.solwhalelabs.app.tools.permspy.SpyRiskLevel.HIGH }
    val medCount = alerts.count { it.level == com.solwhalelabs.app.tools.permspy.SpyRiskLevel.MEDIUM }
    return when {
        highCount > 0 -> QuickCheckRow(
            "perms",
            "App Permissions Check",
            "$highCount app${if (highCount == 1) "" else "s"} with broad mic, camera, or location access.",
            QuickCheckStepState.RISK,
            "Risk",
            QuickCheckTarget.PERMISSIONS,
        )
        medCount > 0 -> QuickCheckRow(
            "perms",
            "App Permissions Check",
            "$medCount app${if (medCount == 1) "" else "s"} with sensitive permissions worth reviewing.",
            QuickCheckStepState.REVIEW,
            "Review",
            QuickCheckTarget.PERMISSIONS,
        )
        else -> QuickCheckRow(
            "perms",
            "App Permissions Check",
            "No high-risk permission clusters found across installed apps.",
            QuickCheckStepState.OK,
            "OK",
            QuickCheckTarget.PERMISSIONS,
        )
    }
}

private fun runVaultLeakWatchCheck(context: Context): QuickCheckRow {
    val vaultCount = runCatching { PasswordVaultStore(context).loadAll().size }.getOrDefault(0)
    val leakCount = runCatching { LeakWatchStore(context).loadAll().size }.getOrDefault(0)
    return if (vaultCount == 0 && leakCount == 0) {
        QuickCheckRow(
            "vault",
            "Vault & Leak Watch Status",
            "Local encrypted storage ready. Add an email, phone, or login to watch.",
            QuickCheckStepState.REVIEW,
            "Setup",
            QuickCheckTarget.VAULT_LEAK_WATCH,
        )
    } else {
        QuickCheckRow(
            "vault",
            "Vault & Leak Watch Status",
            "$vaultCount vault login${if (vaultCount == 1) "" else "s"} · $leakCount Leak Watch item${if (leakCount == 1) "" else "s"} encrypted on-device.",
            QuickCheckStepState.OK,
            "OK",
            QuickCheckTarget.VAULT_LEAK_WATCH,
        )
    }
}
