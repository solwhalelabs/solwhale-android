package com.solwhalelabs.app.ui.tools

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.solwhalelabs.app.tools.deviceshield.DeviceHardeningScanner
import com.solwhalelabs.app.tools.deviceshield.DeviceShieldReport
import com.solwhalelabs.app.tools.deviceshield.DeviceShieldStepProgress
import com.solwhalelabs.app.tools.deviceshield.LockdownChecklist
import com.solwhalelabs.app.tools.deviceshield.LockdownChecklistPrefs
import com.solwhalelabs.app.tools.deviceshield.LockdownItem
import com.solwhalelabs.app.tools.deviceshield.ShieldCheck
import com.solwhalelabs.app.tools.deviceshield.ShieldLevel
import com.solwhalelabs.app.tools.deviceshield.ShieldRow
import com.solwhalelabs.app.tools.deviceshield.ShieldSettings
import com.solwhalelabs.app.tools.deviceshield.ShieldStepResult
import com.solwhalelabs.app.tools.deviceshield.ShieldTone
import com.solwhalelabs.app.ui.Chevron
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.HudGlassCard
import com.solwhalelabs.app.ui.HudIconPod
import com.solwhalelabs.app.ui.HudMonoChip
import com.solwhalelabs.app.ui.HudPulsingDot
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.OrbitalRadarCore
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone
import com.solwhalelabs.app.ui.SuiteIcon
import com.solwhalelabs.app.ui.futuristicAmbientGlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Opens the matching system Settings page; falls back to the main Settings screen. */
internal fun openShieldSettings(context: Context, target: ShieldSettings) {
    val action = when (target) {
        ShieldSettings.DEVELOPER -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
        ShieldSettings.SECURITY -> Settings.ACTION_SECURITY_SETTINGS
        ShieldSettings.ACCESSIBILITY -> Settings.ACTION_ACCESSIBILITY_SETTINGS
        ShieldSettings.VPN -> Settings.ACTION_VPN_SETTINGS
        ShieldSettings.NONE -> return
    }
    val opened = try {
        context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    } catch (_: Exception) {
        false
    }
    if (!opened) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Exception) {
            // Never crash on an OEM Settings quirk.
        }
    }
}

private fun iconFor(check: ShieldCheck): Pair<SuiteIcon, Color> = when (check) {
    ShieldCheck.USB_DEBUGGING -> SuiteIcon.PHONE to SolWhaleColors.HudCyan
    ShieldCheck.WIRELESS_DEBUGGING -> SuiteIcon.WIFI to SolWhaleColors.HudSky
    ShieldCheck.DEVELOPER_OPTIONS -> SuiteIcon.DOC to SolWhaleColors.HudViolet
    ShieldCheck.SCREEN_LOCK -> SuiteIcon.KEY to SolWhaleColors.HudEmerald
    ShieldCheck.USER_CERTIFICATES -> SuiteIcon.DOC to SolWhaleColors.HudAmber
    ShieldCheck.DEVICE_ADMINS -> SuiteIcon.SHIELD_EYE to SolWhaleColors.HudViolet
    ShieldCheck.ACCESSIBILITY -> SuiteIcon.USER to SolWhaleColors.HudCyan
    ShieldCheck.VPN -> SuiteIcon.LINK to SolWhaleColors.HudSky
    ShieldCheck.ENCRYPTED_DNS -> SuiteIcon.WIFI to SolWhaleColors.HudEmerald
    ShieldCheck.RISKY_APPS -> SuiteIcon.SHIELD_EYE to SolWhaleColors.HudRose
}

private fun toneColor(tone: ShieldTone): Color = when (tone) {
    ShieldTone.GOOD -> SolWhaleColors.HudEmerald
    ShieldTone.ATTENTION -> SolWhaleColors.HudRose
    ShieldTone.INFO -> SolWhaleColors.HudAmber
    ShieldTone.UNKNOWN -> SolWhaleColors.TextMuted
}

private fun pillTone(tone: ShieldTone): StatusTone = when (tone) {
    ShieldTone.GOOD -> StatusTone.GREEN
    ShieldTone.ATTENTION -> StatusTone.SLATE
    ShieldTone.INFO -> StatusTone.SLATE
    ShieldTone.UNKNOWN -> StatusTone.SLATE
}

@Composable
fun DeviceShieldToolScreen(
    onClose: () -> Unit,
    onCompleted: (Int) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var liveProgress by remember { mutableStateOf<DeviceShieldStepProgress?>(null) }
    var lastSteps by remember { mutableStateOf<List<ShieldStepResult>>(emptyList()) }
    var report by remember { mutableStateOf<DeviceShieldReport?>(null) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val checklistPrefs = remember { LockdownChecklistPrefs(context) }
    var done by remember { mutableStateOf(checklistPrefs.doneIds()) }
    var scanJob by remember { mutableStateOf<Job?>(null) }

    fun runDeepScan() {
        scanJob?.cancel()
        scanning = true
        liveProgress = null
        scanJob = scope.launch {
            val result = runCatching {
                DeviceHardeningScanner.scanStepByStep(context) { step ->
                    scope.launch(Dispatchers.Main) {
                        liveProgress = step
                        lastSteps = step.completed
                    }
                }
            }.getOrNull()
            if (result != null) {
                report = result
                onCompleted(result.attentionCount)
            }
            scanning = false
        }
    }

    LaunchedEffect(Unit) {
        runDeepScan()
    }

    // Re-scan when returning from Android Settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && report != null && !scanning) {
                runDeepScan()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            scanJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .futuristicAmbientGlow(0.85f, SolWhaleColors.HudCyan),
    ) {
        NativeToolTopBar(title = "Device Shield", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Live step-by-step futuristic checklist HUD while scanning
            if (scanning || liveProgress != null && report == null) {
                val prog = liveProgress
                val stepIdx = prog?.stepIndex ?: 0
                val total = prog?.totalSteps ?: ShieldCheck.entries.size
                val frac = if (total > 0) (stepIdx.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                val stepLabel = prog?.currentLabel ?: "Starting on-device checks"

                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    accent = SolWhaleColors.HudCyan,
                    borderAlpha = 0.30f,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                HudPulsingDot(color = SolWhaleColors.HudCyan, size = 6.dp)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "LIVE INSPECTION",
                                    color = SolWhaleColors.HudCyan,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 1.1.sp,
                                )
                            }
                            HudMonoChip(text = "$stepIdx/$total", accent = SolWhaleColors.HudCyan)
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OrbitalRadarCore(
                            accent = SolWhaleColors.HudCyan,
                            diameter = 128.dp,
                            sweepDurationMs = 2200,
                            centerGlyph = Glyph.SHIELD,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "$stepIdx/$total · $stepLabel",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { frac },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = SolWhaleColors.HudCyan,
                            trackColor = SolWhaleColors.SurfaceElevated,
                        )
                        if (prog != null && prog.completed.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                prog.completed.forEach { step ->
                                    StepTelemetryRow(step)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            val r = report
            if (r == null && !scanning) {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    accent = SolWhaleColors.HudSky,
                ) {
                    Text(
                        text = "Could not read device settings.",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            } else if (r != null) {
                ShieldSummaryCard(
                    report = r,
                    totalDurationMs = lastSteps.sumOf { it.durationMs }.takeIf { it > 0L },
                    scanning = scanning,
                    onRefresh = ::runDeepScan,
                )
                Spacer(modifier = Modifier.height(18.dp))
                SectionLabel("On-device checks")
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 20.dp,
                    accent = SolWhaleColors.HudSky,
                    borderAlpha = 0.20f,
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        val durByCheck = lastSteps.associate { it.check to it.durationMs }
                        r.rows.forEachIndexed { index, row ->
                            if (index > 0) GroupDivider()
                            ShieldCheckRow(
                                row = row,
                                durationMs = durByCheck[row.check],
                                expanded = expanded == row.check.id,
                                onToggle = {
                                    expanded = if (expanded == row.check.id) null else row.check.id
                                },
                                onOpenSettings = { openShieldSettings(context, row.check.settings) },
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Lockdown checklist",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                )
                Text(
                    text = LockdownChecklist.progressLabel(done),
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
            HudGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                accent = SolWhaleColors.HudEmerald,
                borderAlpha = 0.18f,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    LockdownChecklist.items.forEachIndexed { index, item ->
                        if (index > 0) GroupDivider()
                        ChecklistRow(
                            item = item,
                            checked = item.id in done,
                            onToggle = { done = checklistPrefs.toggle(item.id) },
                            onOpenSettings = { openShieldSettings(context, item.settings) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}

@Composable
private fun StepTelemetryRow(step: ShieldStepResult) {
    val c = toneColor(step.tone)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(SolWhaleColors.InputSurface.copy(alpha = 0.72f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(c),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = step.label,
                color = SolWhaleColors.TextSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "${step.pill.label} · ${step.durationMs}ms",
            color = c,
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ShieldSummaryCard(
    report: DeviceShieldReport,
    totalDurationMs: Long?,
    scanning: Boolean,
    onRefresh: () -> Unit,
) {
    val accent = when (report.status) {
        ShieldLevel.LOCKED -> SolWhaleColors.HudEmerald
        ShieldLevel.REVIEW -> SolWhaleColors.HudAmber
        ShieldLevel.EXPOSED -> SolWhaleColors.HudRose
    }
    val summary = when {
        report.attentionCount == 0 && report.status == ShieldLevel.LOCKED ->
            "All ${report.rows.size} checks locked"
        report.attentionCount == 0 ->
            "${report.lockedCount} of ${report.rows.size} checks locked"
        report.attentionCount == 1 -> "1 item to review"
        else -> "${report.attentionCount} items to review"
    }
    HudGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        accent = accent,
        borderAlpha = 0.28f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudIconPod(
                icon = SuiteIcon.SHIELD_EYE,
                accent = accent,
                size = 46.dp,
                glyphSize = 23.dp,
                cornerRadius = 14.dp,
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = report.status.label,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    HudMonoChip(text = "${report.level}/100", accent = accent)
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = if (totalDurationMs != null) "$summary · ${totalDurationMs}ms" else summary,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                SolWhaleColors.HudCyan.copy(alpha = 0.20f),
                                SolWhaleColors.HudSky.copy(alpha = 0.22f),
                            ),
                        ),
                    )
                    .border(1.dp, SolWhaleColors.HudCyan.copy(alpha = 0.45f), RoundedCornerShape(999.dp))
                    .clickable(enabled = !scanning, onClick = onRefresh)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (scanning) "Scanning" else "Rescan",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun ShieldCheckRow(
    row: ShieldRow,
    durationMs: Long?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val (icon, accent) = iconFor(row.check)
    val canOpen = row.check.settings != ShieldSettings.NONE
    val hasDetails = row.items.isNotEmpty()
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clickable { if (hasDetails) onToggle() else if (canOpen) onOpenSettings() }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudIconPod(icon = icon, accent = accent, size = 38.dp, glyphSize = 18.dp, cornerRadius = 11.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = row.check.label,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (durationMs != null) "${row.subtitle} · ${durationMs}ms" else row.subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            StatusPill(row.pill.label, pillTone(row.tone))
            if (canOpen) {
                Spacer(modifier = Modifier.width(6.dp))
                Chevron()
            }
        }
        if (expanded && hasDetails) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 64.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.items.forEach { name ->
                    Text(
                        text = name,
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (canOpen) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Open Settings",
                        color = SolWhaleColors.HudCyan,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenSettings)
                            .padding(vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChecklistRow(
    item: LockdownItem,
    checked: Boolean,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onToggle)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) SolWhaleColors.HudEmerald else Color.Transparent)
                .border(
                    width = 1.5.dp,
                    color = if (checked) SolWhaleColors.HudEmerald else SolWhaleColors.HairlineStrong,
                    shape = CircleShape,
                )
                .semantics { contentDescription = if (checked) "Done" else "Not done" },
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Text("✓", color = Color(0xFF05070B), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = item.label,
            color = if (checked) SolWhaleColors.TextMuted else SolWhaleColors.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.settings != ShieldSettings.NONE) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .heightIn(min = 32.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SolWhaleColors.SurfaceElevated)
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Settings",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}
