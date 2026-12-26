package com.solwhalelabs.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.solwhalelabs.app.data.CheckType
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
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
import androidx.compose.ui.res.painterResource
import com.solwhalelabs.app.R
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.DomainDetector
import com.solwhalelabs.app.data.RecentChecks
import com.solwhalelabs.app.data.RecentChecks.RecentCheck
import com.solwhalelabs.app.data.ToolCategory
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry
import kotlinx.coroutines.delay


/** Real device protection state for the Home hero ring (Phone Wiretap Check + Scam Shield only). */
enum class ProtectionState { PROTECTED, ATTENTION, RISK }

fun homeProtectionState(scamShieldOn: Boolean, lastDeviceExposure: Int?): ProtectionState = when {
    lastDeviceExposure != null && lastDeviceExposure > 0 -> ProtectionState.RISK
    lastDeviceExposure == 0 -> ProtectionState.PROTECTED
    else -> ProtectionState.ATTENTION
}

/** Soft blue-to-violet ambient glow at the top of a screen (Home, faint on Scan). */
fun Modifier.ambientTopGlow(strength: Float = 1f): Modifier = this.drawBehind {
    val radius = 420.dp.toPx()
    drawRect(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color(0xFF2F7BFF).copy(alpha = 0.22f * strength),
                0.55f to Color(0xFF7C5CFF).copy(alpha = 0.08f * strength),
                1f to Color.Transparent,
            ),
            center = Offset(size.width / 2f, 0f),
            radius = radius,
        ),
    )
}

@Composable
fun HomeTopBar(
    planName: String,
    onOpenPlans: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Real SolWhale whale logo brand mark, cleanly rounded.
            Image(
                painter = painterResource(R.drawable.solwhale_logo),
                contentDescription = "SolWhale logo",
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp)),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "SolWhale Labs",
                color = SolWhaleColors.TextPrimary,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
            )
        }
        Box(
            modifier = Modifier
                .heightIn(min = 34.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ToolsPalette.PrimaryBlue.copy(alpha = 0.16f))
                .border(1.dp, ToolsPalette.PrimaryBlue.copy(alpha = 0.36f), RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenPlans)
                .padding(horizontal = 14.dp, vertical = 7.dp)
                .semantics { contentDescription = "Current plan $planName, see plans" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = planName,
                color = Color(0xFF8FBBFF),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
            )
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
    val state = homeProtectionState(scamShieldOn, lastDeviceExposure)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .ambientTopGlow()
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp),
    ) {
        Spacer(modifier = Modifier.height(6.dp))
        HeroStatusCard(
            state = state,
            scamShieldOn = scamShieldOn,
            lastDeviceExposure = lastDeviceExposure,
            checksRun = checksRun,
            onQuickCheck = onQuickCheck,
        )
        Spacer(modifier = Modifier.height(20.dp))
        SectionLabel("Quick actions")
        homeQuickActions.chunked(2).forEachIndexed { rowIndex, pair ->
            if (rowIndex > 0) Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { action ->
                    BentoCard(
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
        Spacer(modifier = Modifier.height(22.dp))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.weight(1f)) { SectionLabel("Recent activity") }
            if (recent.isNotEmpty()) {
                Text(
                    text = "See all",
                    color = ToolsPalette.Blue,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenScanTab)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        GroupedContainer {
            if (recent.isEmpty()) {
                Text(
                    text = "Your recent checks will appear here.",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp),
                )
            }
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
                }
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
        XPill(onClick = onOpenX, modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(modifier = Modifier.height(20.dp))
    }
}

@Composable
private fun HeroStatusCard(
    state: ProtectionState,
    scamShieldOn: Boolean,
    lastDeviceExposure: Int?,
    checksRun: Int,
    onQuickCheck: () -> Unit,
) {
    val ring = when (state) {
        ProtectionState.PROTECTED -> ToolsPalette.ProtectedEmerald
        ProtectionState.ATTENTION -> ToolsPalette.AttentionAmber
        ProtectionState.RISK -> ToolsPalette.RiskCoral
    }
    val headline = when (state) {
        ProtectionState.PROTECTED -> "Protected"
        ProtectionState.ATTENTION -> "Needs attention"
        ProtectionState.RISK -> "Risk flagged"
    }
    val checksLabel = RecentChecks.counterLabel(checksRun)
    val devicePart = when {
        lastDeviceExposure == null -> "Run a phone check"
        lastDeviceExposure == 0 -> "Phone check clear"
        else -> "Phone check flagged exposure"
    }
    val statusLine = (if (scamShieldOn) "Scam Shield On" else "Scam Shield Off") +
        "  \u00B7  " + devicePart +
        (if (checksLabel.isNotEmpty()) "  \u00B7  " + checksLabel else "")
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SolWhaleColors.GroupSurface.copy(alpha = 0.92f))
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(88.dp), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(88.dp)) {
                    val stroke = 6.dp.toPx()
                    val inset = stroke / 2f
                    drawArc(
                        color = ring.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke),
                    )
                    drawArc(
                        color = ring,
                        startAngle = -90f,
                        sweepAngle = if (state == ProtectionState.PROTECTED) 360f else 270f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        style = Stroke(width = stroke, cap = StrokeCap.Round),
                    )
                }
                LineIcon(Glyph.SHIELD, ring, size = 34.dp, strokeWidth = 1.9.dp)
            }
            Spacer(modifier = Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = headline,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusLine,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(ToolsPalette.PrimaryBlue)
                .clickable(onClick = onQuickCheck),
            contentAlignment = Alignment.Center,
        ) {
            Text("Check device", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun BentoCard(action: HomeQuickAction, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .heightIn(min = 104.dp)
            .clip(shape)
            .background(SolWhaleColors.GroupSurface)
            .border(1.dp, Color.White.copy(alpha = 0.08f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        IconTile(icon = action.icon, accent = action.tileColor, tileColor = action.tileColor)
        Spacer(modifier = Modifier.height(10.dp))
        Column {
            Text(
                text = action.title,
                color = SolWhaleColors.TextPrimary,
                fontSize = 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = action.subtitle,
                color = SolWhaleColors.TextMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/** Small 32dp tinted glass tile used in compact recent rows. */
@Composable
fun SmallTintTile(icon: SuiteIcon, hue: Color) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(shape)
            .background(ToolsPalette.TileBase)
            .background(hue.copy(alpha = 0.14f))
            .border(1.dp, hue.copy(alpha = 0.24f), shape),
        contentAlignment = Alignment.Center,
    ) {
        SuiteGlyph(icon, hue, 17.dp, strokeDp = 1.5.dp)
    }
}

/** Result status pill for a recent scan: Clear (emerald) or Risk (coral). */
@Composable
fun ResultPill(risk: Boolean) {
    val c = if (risk) ToolsPalette.RiskCoral else ToolsPalette.ProtectedEmerald
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(c.copy(alpha = 0.14f))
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
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(999.dp))
            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .semantics { contentDescription = "SolWhale Labs on X" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LineIcon(Glyph.X_LOGO, SolWhaleColors.TextSecondary, size = 13.dp, strokeWidth = 1.6.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "@solwhalelabs",
            color = SolWhaleColors.TextSecondary,
            fontSize = 13.sp,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SolWhaleColors.SurfaceLow)
            .border(
                1.dp,
                if (highlighted) SolWhaleColors.FocusBorder else SolWhaleColors.Hairline,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = tool.title, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = tool.subtitle,
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        LineIcon(Glyph.ARROW_RIGHT, SolWhaleColors.TextMuted, size = 18.dp)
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
        containerColor = SolWhaleColors.SurfaceLow,
        contentColor = SolWhaleColors.TextPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "All tools & apps",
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
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (active) SolWhaleColors.ButtonPrimaryBg else Color.Transparent)
                            .border(
                                1.dp,
                                if (active) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.HairlineStrong,
                                RoundedCornerShape(999.dp),
                            )
                            .clickable { category = cat }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextSecondary,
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
                if (recent.isNotEmpty() && category == ToolCategory.ALL) {
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "RECENT CHECKS",
                                color = SolWhaleColors.Placeholder,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 1.4.sp,
                                modifier = Modifier.weight(1f).padding(start = 4.dp, bottom = 2.dp),
                            )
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
                    }
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recent.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
                                        .padding(start = 14.dp, end = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        item.target,
                                        color = SolWhaleColors.TextSecondary,
                                        fontSize = 13.sp,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clickable { onOpenRecent(item) }
                                            .padding(vertical = 9.dp),
                                    )
                                    Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .clickable { onRemoveRecent(item) }
                                .semantics { contentDescription = "Remove recent check" },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                        }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
                items(ToolDirectory.listedInCategory(category), key = { it.id }) { tool ->
                    ToolCard(tool = tool, onClick = { onOpenTool(tool) })
                }
            }
        }
    }
}

/** Home quick actions with vibrant solid icon tiles, matching the Tools tab colours (v1.5.5). */
internal data class HomeQuickAction(
    val toolId: String?,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val tileColor: androidx.compose.ui.graphics.Color,
)

internal val homeQuickActions: List<HomeQuickAction> = listOf(
    HomeQuickAction(null, "Scan a link", "Websites, email & wallets", SuiteIcon.LINK, ToolsPalette.Blue),
    HomeQuickAction("room-sweep", "Room Sweep", "Hidden cameras & Wi-Fi", SuiteIcon.ROOM, ToolsPalette.Blue),
    HomeQuickAction("device-shield", "Device Shield", "Hardening & Settings checks", SuiteIcon.SHIELD_EYE, ToolsPalette.Teal),
    HomeQuickAction("passgen", "PassGen", "Passwords & leak check", SuiteIcon.KEY, ToolsPalette.Violet),
)
