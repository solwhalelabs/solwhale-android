package com.solwhalelabs.app.ui.tools

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.solwhalelabs.app.tools.scam.IndicatorLevel
import com.solwhalelabs.app.tools.scam.ScamAlert
import com.solwhalelabs.app.tools.scam.ScamScanResult
import com.solwhalelabs.app.tools.scam.ScamScannerEngine
import com.solwhalelabs.app.tools.scam.ScamShieldPrefs
import com.solwhalelabs.app.tools.scam.ScamVerdict
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone

/**
 * Unified Scam Shield Hub:
 *  - Tab 0: Live Shield & Texts (opt-in NotificationListenerService + Flagged alerts + manual paste scanner)
 *  - Tab 1: Camera QR Scan (Google Play Services Code Scanner, zero CAMERA permission + paste fallback)
 *  - Tab 2: Fake Email Check (domain SPF/DMARC + raw header parser)
 */
@Composable
fun ScamScannerToolScreen(
    initialTab: Int = 0,
    hasShieldAccess: Boolean = false,
    onRequireShield: (String) -> Unit = {},
    onOpenExternal: (String) -> Unit = {},
    onShare: (String, String) -> Unit,
    onShieldStateChanged: () -> Unit = {},
    onClose: () -> Unit,
) {
    var tab by remember { mutableIntStateOf(initialTab.coerceIn(0, 2)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "Scam Shield",
            onClose = onClose,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSegmentRow(
                labels = listOf("Live & Texts", "QR Scan", "Fake Email"),
                selectedIndex = tab,
                onSelect = { tab = it },
            )

            when (tab) {
                0 -> LiveAndTextScamTab(
                    hasShieldAccess = hasShieldAccess,
                    onRequireShield = onRequireShield,
                    onShare = onShare,
                    onShieldStateChanged = onShieldStateChanged,
                )
                1 -> QrDetonatorContent(
                    onOpenExternal = onOpenExternal,
                    onShare = onShare,
                )
                else -> FakeEmailContent(
                    onShare = onShare,
                )
            }
        }
    }
}

@Composable
private fun LiveAndTextScamTab(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onShieldStateChanged: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val shieldPrefs = remember { ScamShieldPrefs(context) }

    var shieldEnabled by remember { mutableStateOf(shieldPrefs.isEnabled()) }
    var listenerGranted by remember { mutableStateOf(shieldPrefs.isListenerGranted()) }
    var alerts by remember { mutableStateOf<List<ScamAlert>>(shieldPrefs.alerts()) }
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ScamScanResult?>(null) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Optional: alerts still appear in-app even if notifications are denied */ },
    )

    fun openListenerSettings() {
        val ok = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.isSuccess
        if (!ok) {
            runCatching {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    val isActive = shieldEnabled && listenerGranted

    // Opt-in Live Scam Shield card
    GroupedContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Live Scam Shield",
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        StatusPill(
                            label = when {
                                !hasShieldAccess -> "Shield"
                                isActive -> "On"
                                else -> "Off"
                            },
                            tone = if (hasShieldAccess && isActive) StatusTone.GREEN else StatusTone.SLATE,
                        )
                    }
                    Text(
                        text = "Inspects incoming SMS, WhatsApp, Telegram & Messenger alerts 100% on-device.",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
                Switch(
                    checked = hasShieldAccess && shieldEnabled,
                    onCheckedChange = { checked ->
                        if (checked && !hasShieldAccess) {
                            onRequireShield("Live Scam Shield")
                            return@Switch
                        }
                        shieldEnabled = checked
                        shieldPrefs.setEnabled(checked)
                        listenerGranted = shieldPrefs.isListenerGranted()
                        onShieldStateChanged()
                        if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasPerm) {
                                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = SolWhaleColors.Canvas,
                        checkedTrackColor = SolWhaleColors.SoftLight,
                    ),
                )
            }

            if (shieldEnabled && !listenerGranted) {
                Text(
                    text = "Grant notification access so SolWhale can inspect incoming alerts locally. Message text never leaves your phone.",
                    color = SolWhaleColors.BadgeHighFg,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Refresh status",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                listenerGranted = shieldPrefs.isListenerGranted()
                                alerts = shieldPrefs.alerts()
                                onShieldStateChanged()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    CompactAction(
                        label = "Notification access",
                        onClick = { openListenerSettings() },
                    )
                }
            } else if (isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Active on this device",
                        color = SolWhaleColors.PillGreenFg,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = "Refresh",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                listenerGranted = shieldPrefs.isListenerGranted()
                                alerts = shieldPrefs.alerts()
                                onShieldStateChanged()
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }

    // Flagged alerts card with Clear button
    if (alerts.isNotEmpty()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                SectionLabel("Flagged alerts")
            }
            Text(
                text = "Clear",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        shieldPrefs.clearAlerts()
                        alerts = emptyList()
                    }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
        GroupedContainer {
            alerts.take(10).forEachIndexed { idx, alert ->
                if (idx > 0) GroupDivider(inset = 18.dp)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = alert.appName,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        StatusPill(
                            label = if (alert.verdict == ScamVerdict.HIGH_RISK) "High risk" else "Suspicious",
                            tone = StatusTone.SLATE,
                        )
                    }
                    Text(
                        text = alert.snippet,
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
        }
    }

    // Manual Paste message or link scanner
    SectionLabel("Paste message or link")

    OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        minLines = 3,
        maxLines = 7,
        placeholder = {
            Text(
                "Paste suspicious SMS, WhatsApp, or link...",
                color = SolWhaleColors.Placeholder,
                fontSize = 13.sp,
            )
        },
        trailingIcon = if (input.isNotEmpty()) {
            {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            input = ""
                            result = null
                        }
                        .semantics { contentDescription = "Clear message input" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                }
            }
        } else null,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = DarkFieldColors(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolPillButton(
            label = "Paste",
            onClick = {
                val clip = clipboard.getText()?.text.orEmpty()
                if (clip.isNotBlank()) {
                    input = clip
                    result = ScamScannerEngine.analyse(clip)
                }
            },
        )
        CompactAction(
            label = "Analyse",
            enabled = input.isNotBlank(),
            onClick = { result = ScamScannerEngine.analyse(input) },
        )
    }

    result?.let { res ->
        val (badgeBg, badgeFg) = when (res.verdict) {
            ScamVerdict.HIGH_RISK -> SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
            ScamVerdict.SUSPICIOUS -> SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
            ScamVerdict.NO_COMMON_RED_FLAGS -> SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SolWhaleColors.GroupSurface,
            border = BorderStroke(1.dp, SolWhaleColors.GroupBorder),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ToolBadge(label = res.verdict.label, bg = badgeBg, fg = badgeFg)
                    Text(
                        text = "${res.extractedUrls.size} link${if (res.extractedUrls.size == 1) "" else "s"}",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 12.sp,
                    )
                }

                Text(
                    text = res.headline,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 21.sp,
                )

                if (res.indicators.isNotEmpty()) {
                    res.indicators.forEach { ind ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SolWhaleColors.Canvas)
                                .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = ind.title,
                                color = if (ind.level == IndicatorLevel.HIGH) SolWhaleColors.BadgeCriticalFg else SolWhaleColors.BadgeHighFg,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = ind.detail,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Share result",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { onShare("Scam Shield", res.shareSummary()) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "Clear",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { result = null }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
}
