package com.solwhalelabs.app.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.solwhalelabs.app.data.CheckType
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
import com.solwhalelabs.app.data.ToolCategory
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry
import com.solwhalelabs.app.tools.roomsweep.RoomSweepEngine

/** Real device protection state for the Home hero orbital core. */
enum class ProtectionState { PROTECTED, ATTENTION, RISK }

fun homeProtectionState(scamShieldOn: Boolean, lastDeviceExposure: Int?): ProtectionState = when {
    lastDeviceExposure != null && lastDeviceExposure > 0 -> ProtectionState.RISK
    lastDeviceExposure == 0 -> ProtectionState.PROTECTED
    else -> ProtectionState.ATTENTION
}

/** Restrained top radial ambient HUD glow. */
fun Modifier.ambientTopGlow(strength: Float = 1f): Modifier = futuristicAmbientGlow(strength)

@Composable
fun HomeTopBar(
    planName: String,
    onOpenPlans: () -> Unit,
    lastDeviceExposure: Int? = null,
    onOpenSettings: () -> Unit = {},
) {
    val statusText = when {
        lastDeviceExposure != null && lastDeviceExposure > 0 -> "ACTION NEEDED"
        else -> "SHIELD READY"
    }
    val statusAccent = when {
        lastDeviceExposure != null && lastDeviceExposure > 0 -> SolWhaleColors.HudAmber
        else -> SolWhaleColors.HudCyan
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HudPulsingDot(color = SolWhaleColors.HudCyan, size = 7.dp)
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "SOLWHALE",
                color = SolWhaleColors.TextPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.4.sp,
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HudMonoChip(text = statusText, accent = statusAccent)
            Box(
                modifier = Modifier
                    .heightIn(min = 28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SolWhaleColors.GlassCardAlt)
                    .border(1.dp, hudGlassBorderBrush(SolWhaleColors.HudSky, 0.28f), RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenPlans)
                    .padding(horizontal = 11.dp, vertical = 5.dp)
                    .semantics { contentDescription = "Current plan $planName, see plans" },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = planName,
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(SolWhaleColors.GlassCardAlt)
                    .border(1.dp, SolWhaleColors.GroupBorder, CircleShape)
                    .clickable(onClick = onOpenSettings)
                    .semantics { contentDescription = "Settings" },
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(Glyph.SETTINGS, SolWhaleColors.TextSecondary, size = 16.dp, strokeWidth = 1.7.dp)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    recent: List<RecentCheck>,
    checksRun: Int,
    onOpenTool: (ToolEntry) -> Unit,
    onScanDomain: (String) -> Unit,
    onOpenRecent: (RecentCheck) -> Unit,
    onRemoveRecent: (RecentCheck) -> Unit = {},
    onClearRecent: () -> Unit = {},
    onOpenAppsTab: () -> Unit,
    onOpenX: () -> Unit,
    scamShieldOn: Boolean = false,
    lastDeviceExposure: Int? = null,
    recentRisk: Map<String, Boolean> = emptyMap(),
    onOpenScanTab: () -> Unit = {},
    onScanLink: () -> Unit = {},
    onQuickCheck: () -> Unit = { ToolDirectory.byId("device-shield")?.let(onOpenTool) },
    scrollState: ScrollState = rememberScrollState(),
) {
    val context = LocalContext.current
    val state = homeProtectionState(scamShieldOn, lastDeviceExposure)
    val networkSnap = remember(context) {
        runCatching { RoomSweepEngine.inspectNetwork(context) }.getOrNull()
    }
    val heroAccent = when (state) {
        ProtectionState.PROTECTED -> SolWhaleColors.HudEmerald
        ProtectionState.ATTENTION -> SolWhaleColors.HudCyan
        ProtectionState.RISK -> SolWhaleColors.HudAmber
    }
    val statusReadout = when {
        lastDeviceExposure == null -> "Device posture ready"
        lastDeviceExposure == 0 -> "All posture checks locked"
        lastDeviceExposure == 1 -> "1 setting needs review"
        else -> "$lastDeviceExposure settings need review"
    }
    val deviceTelemetry = when {
        lastDeviceExposure == null -> "Check"
        lastDeviceExposure == 0 -> "Locked"
        else -> "$lastDeviceExposure review"
    }
    val deviceAccent = when {
        lastDeviceExposure == null -> SolWhaleColors.HudCyan
        lastDeviceExposure == 0 -> SolWhaleColors.HudEmerald
        else -> SolWhaleColors.HudAmber
    }
    val networkTelemetry = if (networkSnap?.isWifiConnected == true) "Wi-Fi" else "Scan"
    val networkAccent = if (networkSnap?.isWifiConnected == true) SolWhaleColors.HudSky else SolWhaleColors.HudViolet

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .futuristicAmbientGlow(1.0f, heroAccent)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        // 1. Hero Orbital Shield Core Card
        HudGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 26.dp,
            accent = heroAccent,
            borderAlpha = 0.28f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HudMonoChip(text = "LIVE", accent = heroAccent)
                    HudMonoChip(text = "LOCAL", accent = SolWhaleColors.HudSky)
                }

                Spacer(modifier = Modifier.height(10.dp))

                OrbitalRadarCore(
                    accent = heroAccent,
                    diameter = 188.dp,
                    sweepDurationMs = 6400,
                    centerGlyph = Glyph.SHIELD,
                )

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = statusReadout,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.2).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Sleek glowing pill CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    SolWhaleColors.HudCyan.copy(alpha = 0.22f),
                                    SolWhaleColors.HudSky.copy(alpha = 0.28f),
                                    SolWhaleColors.HudIndigo.copy(alpha = 0.24f),
                                ),
                            ),
                        )
                        .border(
                            1.dp,
                            Brush.horizontalGradient(
                                colors = listOf(
                                    SolWhaleColors.HudCyan.copy(alpha = 0.72f),
                                    SolWhaleColors.HudSky.copy(alpha = 0.55f),
                                ),
                            ),
                            RoundedCornerShape(999.dp),
                        )
                        .clickable(onClick = onQuickCheck),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Run Quick Scan",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 2. Live Telemetry Strip (3 compact horizontal glass pills)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TelemetryPill(
                label = "Device",
                value = deviceTelemetry,
                accent = deviceAccent,
                modifier = Modifier.weight(1f),
                onClick = { ToolDirectory.byId("device-shield")?.let(onOpenTool) },
            )
            TelemetryPill(
                label = "Network",
                value = networkTelemetry,
                accent = networkAccent,
                modifier = Modifier.weight(1f),
                onClick = { ToolDirectory.byId("room-sweep")?.let(onOpenTool) },
            )
            TelemetryPill(
                label = "Trackers",
                value = "Scan",
                accent = SolWhaleColors.HudRose,
                modifier = Modifier.weight(1f),
                onClick = { ToolDirectory.byId("stalker-tracker")?.let(onOpenTool) },
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // 3. Quick Launch Bento Grid (2x2 compact futuristic glass tiles)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "QUICK LAUNCH",
                color = SolWhaleColors.TextMuted,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                letterSpacing = 1.4.sp,
            )
            Text(
                text = "All 8",
                color = SolWhaleColors.HudCyan,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenAppsTab)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        homeQuickActions.chunked(2).forEachIndexed { rowIndex, pair ->
            if (rowIndex > 0) Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                pair.forEach { action ->
                    FuturisticQuickTile(
                        action = action,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            when (action.toolId) {
                                null -> onScanLink()
                                else -> ToolDirectory.byId(action.toolId)?.let(onOpenTool)
                            }
                        },
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }

        if (recent.isNotEmpty()) {
            Spacer(modifier = Modifier.height(20.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "RECENT SCANS",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 1.4.sp,
                )
                Text(
                    text = "See all",
                    color = SolWhaleColors.HudSky,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenScanTab)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            HudGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                accent = SolWhaleColors.HudSky,
                borderAlpha = 0.18f,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    recent.take(3).forEachIndexed { index, item ->
                        if (index > 0) GroupDivider()
                        val check = CheckType.entries.firstOrNull { it.id == item.checkId }
                        val (icon, hue) = recentScanTile(check)
                        val risk = recentRisk[recentRiskKey(item)]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenRecent(item) }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SmallTintTile(icon, hue)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.target,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = check?.pillLabel ?: "Check",
                                    color = SolWhaleColors.TextMuted,
                                    fontSize = 11.5.sp,
                                )
                            }
                            if (risk != null) {
                                Spacer(modifier = Modifier.width(8.dp))
                                ResultPill(risk)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))
        XPill(onClick = onOpenX, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(modifier = Modifier.height(22.dp))
    }
}

@Composable
private fun TelemetryPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    HudGlassCard(
        modifier = modifier.heightIn(min = 58.dp),
        cornerRadius = 16.dp,
        accent = accent,
        borderAlpha = 0.22f,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = label.uppercase(),
                    color = SolWhaleColors.TextMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = value,
                color = SolWhaleColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FuturisticQuickTile(
    action: HomeQuickAction,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    HudGlassCard(
        modifier = modifier.heightIn(min = 114.dp),
        cornerRadius = 20.dp,
        accent = action.tileColor,
        borderAlpha = 0.24f,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                HudIconPod(icon = action.icon, accent = action.tileColor, size = 38.dp, glyphSize = 19.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(action.tileColor.copy(alpha = 0.85f)),
                    )
                    Chevron()
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Column {
                Text(
                    text = action.title,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = action.subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 11.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** Small 32dp tinted glass tile used in compact recent rows. */
@Composable
fun SmallTintTile(icon: SuiteIcon, hue: Color) {
    HudIconPod(icon = icon, accent = hue, size = 32.dp, glyphSize = 16.dp, cornerRadius = 10.dp)
}

/** Result status pill for a recent scan: Clear (emerald) or Risk (rose). */
@Composable
fun ResultPill(risk: Boolean) {
    val c = if (risk) SolWhaleColors.HudRose else SolWhaleColors.HudEmerald
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(c.copy(alpha = 0.14f))
            .border(1.dp, c.copy(alpha = 0.26f), RoundedCornerShape(999.dp))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = if (risk) "Risk" else "Clear",
            color = c,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

fun recentRiskKey(item: RecentCheck): String = item.checkId + "|" + item.target.trim().lowercase()

@Composable
fun XPill(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(SolWhaleColors.GlassCard)
            .border(1.dp, hudGlassBorderBrush(SolWhaleColors.HudSky, 0.20f), RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { contentDescription = "SolWhale Labs on X" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(Glyph.X_LOGO, SolWhaleColors.TextSecondary, size = 13.dp, strokeWidth = 1.6.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "@solwhalelabs",
            color = SolWhaleColors.TextSecondary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
fun ToolCard(
    tool: ToolEntry,
    onClick: () -> Unit,
    highlighted: Boolean = false,
) {
    HudGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        accent = if (highlighted) SolWhaleColors.HudCyan else SolWhaleColors.HudSky,
        borderAlpha = if (highlighted) 0.40f else 0.18f,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = tool.title, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tool.subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            LineIcon(Glyph.ARROW_RIGHT, SolWhaleColors.HudCyan, size = 17.dp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolSheet(
    recent: List<RecentCheck>,
    onDismiss: () -> Unit,
    onOpenTool: (ToolEntry) -> Unit,
    onOpenRecent: (RecentCheck) -> Unit,
    onRemoveRecent: (RecentCheck) -> Unit = {},
    onClearRecent: () -> Unit = {},
) {
    var category by rememberSaveable { mutableStateOf(ToolCategory.ALL) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = SolWhaleColors.GlassCard,
        contentColor = SolWhaleColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "All tools",
                color = SolWhaleColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToolCategory.entries.forEach { cat ->
                    val active = cat == category
                    Box(
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) SolWhaleColors.HudCyan.copy(alpha = 0.18f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (active) SolWhaleColors.HudCyan.copy(alpha = 0.55f) else SolWhaleColors.HairlineStrong,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { category = cat }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) SolWhaleColors.TextPrimary else SolWhaleColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(ToolDirectory.listedInCategory(category), key = { it.id }) { tool ->
                    ToolCard(tool = tool, onClick = { onOpenTool(tool) })
                }
            }
        }
    }
}

/** Home Quick Launch Bento actions (Core 4 high-frequency tools). */
internal data class HomeQuickAction(
    val toolId: String?,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val tileColor: Color,
)

internal val homeQuickActions: List<HomeQuickAction> = listOf(
    HomeQuickAction("device-shield", "Device Shield", "Lock down settings", SuiteIcon.SHIELD_EYE, SolWhaleColors.HudCyan),
    HomeQuickAction("stalker-tracker", "Tracker Scanner", "Spot hidden AirTags", SuiteIcon.CLOCK, SolWhaleColors.HudRose),
    HomeQuickAction("room-sweep", "Room Sweep", "Find Wi-Fi cameras", SuiteIcon.ROOM, SolWhaleColors.HudSky),
    HomeQuickAction("usb-drive-scanner", "USB & Drive", "Inspect plugged devices", SuiteIcon.USB, SolWhaleColors.HudEmerald),
)
