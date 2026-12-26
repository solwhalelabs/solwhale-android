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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.solwhalelabs.app.tools.deviceshield.DeviceHardeningScanner
import com.solwhalelabs.app.tools.deviceshield.DeviceShieldReport
import com.solwhalelabs.app.tools.deviceshield.LockdownChecklist
import com.solwhalelabs.app.tools.deviceshield.LockdownChecklistPrefs
import com.solwhalelabs.app.tools.deviceshield.LockdownItem
import com.solwhalelabs.app.tools.deviceshield.ShieldCheck
import com.solwhalelabs.app.tools.deviceshield.ShieldLevel
import com.solwhalelabs.app.tools.deviceshield.ShieldRow
import com.solwhalelabs.app.tools.deviceshield.ShieldSettings
import com.solwhalelabs.app.tools.deviceshield.ShieldTone
import com.solwhalelabs.app.ui.Chevron
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.IconTile
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone
import com.solwhalelabs.app.ui.SuiteIcon
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun scanShield(context: Context): DeviceShieldReport? = try {
    DeviceHardeningScanner.evaluate(DeviceHardeningScanner.read(context))
} catch (e: Exception) {
    null
}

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
    } catch (e: ActivityNotFoundException) {
        false
    } catch (e: SecurityException) {
        false
    } catch (e: Exception) {
        false
    }
    if (!opened) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            // Nothing else to open.
        } catch (e: Exception) {
            // Never crash on an OEM Settings quirk.
        }
    }
}

private fun iconFor(check: ShieldCheck): Pair<SuiteIcon, Color> = when (check) {
    ShieldCheck.USB_DEBUGGING -> SuiteIcon.PHONE to ToolsPalette.Blue
    ShieldCheck.WIRELESS_DEBUGGING -> SuiteIcon.WIFI to ToolsPalette.Blue
    ShieldCheck.DEVELOPER_OPTIONS -> SuiteIcon.DOC to ToolsPalette.Violet
    ShieldCheck.SCREEN_LOCK -> SuiteIcon.KEY to ToolsPalette.Teal
    ShieldCheck.USER_CERTIFICATES -> SuiteIcon.DOC to ToolsPalette.Amber
    ShieldCheck.DEVICE_ADMINS -> SuiteIcon.SHIELD_EYE to ToolsPalette.Violet
    ShieldCheck.ACCESSIBILITY -> SuiteIcon.USER to ToolsPalette.Teal
    ShieldCheck.VPN -> SuiteIcon.LINK to ToolsPalette.Blue
}

private fun pillTone(tone: ShieldTone): StatusTone = when (tone) {
    ShieldTone.GOOD -> StatusTone.GREEN
    ShieldTone.ATTENTION -> StatusTone.SLATE
    ShieldTone.INFO -> StatusTone.SLATE
    ShieldTone.UNKNOWN -> StatusTone.SLATE
}

@Composable
fun DeviceShieldToolScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf(scanShield(context)) }
    var expanded by remember { mutableStateOf<String?>(null) }
    val checklistPrefs = remember { LockdownChecklistPrefs(context) }
    var done by remember { mutableStateOf(checklistPrefs.doneIds()) }

    fun refresh() {
        scope.launch {
            report = withContext(Dispatchers.IO) { scanShield(context) }
        }
    }

    // Re-read when the user comes back from a Settings page.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                report = scanShield(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Device Shield", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
        ) {
            ShieldSummary(report = report, onRefresh = { refresh() })
            Spacer(modifier = Modifier.height(20.dp))

            SectionLabel("Checks")
            val rows = report?.rows.orEmpty()
            GroupedContainer {
                if (rows.isEmpty()) {
                    ShieldPlainRow(title = "Checks unavailable", subtitle = "Tap refresh to retry", onClick = { refresh() })
                }
                rows.forEachIndexed { i, row ->
                    if (i > 0) GroupDivider()
                    ShieldCheckRow(
                        row = row,
                        expanded = expanded == row.check.id,
                        onClick = {
                            if (row.items.isNotEmpty()) {
                                expanded = if (expanded == row.check.id) null else row.check.id
                            } else if (row.tone != ShieldTone.GOOD) {
                                openShieldSettings(context, row.check.settings)
                            }
                        },
                        onOpenSettings = { openShieldSettings(context, row.check.settings) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) { SectionLabel("Lockdown checklist") }
                Text(
                    text = LockdownChecklist.progressLabel(done),
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(end = 6.dp, bottom = 10.dp),
                )
            }
            GroupedContainer {
                LockdownChecklist.items.forEachIndexed { i, item ->
                    if (i > 0) GroupDivider()
                    LockdownRow(
                        item = item,
                        checked = item.id in done,
                        onToggle = { done = checklistPrefs.toggle(item.id) },
                        onOpenSettings = { openShieldSettings(context, item.settings) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShieldSummary(report: DeviceShieldReport?, onRefresh: () -> Unit) {
    val status = report?.status
    val pill = status?.label ?: "Unknown"
    val tone = if (status == ShieldLevel.LOCKED) StatusTone.GREEN else StatusTone.SLATE
    val subtitle = when {
        report == null -> "Tap refresh to retry"
        report.attentionCount == 0 -> "All checks locked down"
        report.attentionCount == 1 -> "1 item to review"
        else -> "${report.attentionCount} items to review"
    }
    GroupedContainer {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(SuiteIcon.SHIELD_EYE, ToolsPalette.Teal, tileColor = ToolsPalette.Teal)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (report == null) "Device Shield" else "${report.level}% hardened",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(pill, tone)
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(text = subtitle, color = SolWhaleColors.TextMuted, fontSize = 13.sp, maxLines = 1)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(SolWhaleColors.SurfaceElevated)
                    .border(1.dp, SolWhaleColors.Hairline, CircleShape)
                    .clickable(onClick = onRefresh)
                    .semantics { contentDescription = "Refresh" },
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Glyph.RELOAD, SolWhaleColors.TextPrimary, size = 18.dp)
            }
        }
    }
}

@Composable
private fun ShieldPlainRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 70.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(SuiteIcon.SHIELD_EYE, ToolsPalette.Blue, tileColor = ToolsPalette.Blue)
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = SolWhaleColors.TextMuted, fontSize = 13.sp)
        }
        Chevron()
    }
}

@Composable
private fun ShieldCheckRow(
    row: ShieldRow,
    expanded: Boolean,
    onClick: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val (icon, hue) = iconFor(row.check)
    val tappable = row.items.isNotEmpty() || row.tone != ShieldTone.GOOD
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = tappable, onClick = onClick)
                .heightIn(min = 70.dp)
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconTile(icon, hue, tileColor = hue)
            Spacer(modifier = Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.check.label,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StatusPill(row.pill.label, pillTone(row.tone))
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = row.subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (tappable) {
                Spacer(modifier = Modifier.width(8.dp))
                Chevron()
            }
        }
        if (expanded && row.items.isNotEmpty()) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 72.dp, end = 16.dp, bottom = 12.dp)) {
                row.items.take(8).forEach { name ->
                    Text(
                        text = name,
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 2.dp),
                    )
                }
                if (row.check.settings != ShieldSettings.NONE) {
                    Text(
                        text = "Open Settings  \u203A",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenSettings)
                            .padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LockdownRow(
    item: LockdownItem,
    checked: Boolean,
    onToggle: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
            .heightIn(min = 62.dp)
            .padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(if (checked) ToolsPalette.ProtectedEmerald.copy(alpha = 0.22f) else Color.Transparent)
                .border(1.5.dp, if (checked) ToolsPalette.ProtectedEmerald else SolWhaleColors.HairlineStrong, CircleShape)
                .semantics { contentDescription = if (checked) "Done" else "Not done" },
            contentAlignment = Alignment.Center,
        ) {
            if (checked) {
                Text(text = "\u2713", color = ToolsPalette.ProtectedEmerald, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = item.label,
            color = if (checked) SolWhaleColors.TextMuted else SolWhaleColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (item.settings != ShieldSettings.NONE) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenSettings)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
            ) {
                Chevron()
            }
        }
    }
}
