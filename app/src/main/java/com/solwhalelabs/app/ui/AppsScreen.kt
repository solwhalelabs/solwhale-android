package com.solwhalelabs.app.ui

import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.billing.PlanTier
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry
import com.solwhalelabs.app.i18n.LocalAppStrings

data class SuiteRow(
    val toolId: String,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val accent: Color,
    val showsLiveStatus: Boolean = false,
    val tierBadge: String? = null,
    val tileColor: Color = SolWhaleColors.IconTile,
)

enum class ToolsFilter(val label: String) {
    ALL("All"),
    DEVICE("Device"),
    VAULT("Vault"),
}

val protectionRows = listOf(
    SuiteRow(
        toolId = "device-shield",
        title = "Device Shield",
        subtitle = "Lock down settings",
        icon = SuiteIcon.SHIELD_EYE,
        accent = SolWhaleColors.HudCyan,
        tierBadge = "Core",
        tileColor = SolWhaleColors.HudCyan,
    ),
    SuiteRow(
        toolId = "usb-drive-scanner",
        title = "USB & Drive Scanner",
        subtitle = "Inspect plugged devices",
        icon = SuiteIcon.USB,
        accent = SolWhaleColors.HudEmerald,
        tierBadge = "Core",
        tileColor = SolWhaleColors.HudEmerald,
    ),
    SuiteRow(
        toolId = "room-sweep",
        title = "Room Sweep",
        subtitle = "Find Wi-Fi cameras",
        icon = SuiteIcon.ROOM,
        accent = SolWhaleColors.HudSky,
        tierBadge = "Shield",
        tileColor = SolWhaleColors.HudSky,
    ),
    SuiteRow(
        toolId = "stalker-tracker",
        title = "Tracker Scanner",
        subtitle = "Spot hidden AirTags",
        icon = SuiteIcon.CLOCK,
        accent = SolWhaleColors.HudRose,
        tierBadge = "Shield",
        tileColor = SolWhaleColors.HudRose,
    ),
)

val utilityRows = listOf(
    SuiteRow(
        toolId = "passgen",
        title = "PassGen Vault",
        subtitle = "Encrypted on-device vault",
        icon = SuiteIcon.KEY,
        accent = SolWhaleColors.HudViolet,
        tierBadge = "Core",
        tileColor = SolWhaleColors.HudViolet,
    ),
    SuiteRow(
        toolId = "scam-scanner",
        title = "Scam Shield",
        subtitle = "Check links & texts",
        icon = SuiteIcon.SCAM,
        accent = SolWhaleColors.HudAmber,
        showsLiveStatus = true,
        tierBadge = "Shield",
        tileColor = SolWhaleColors.HudAmber,
    ),
    SuiteRow(
        toolId = "exif-stripper",
        title = "Photo Cleaner",
        subtitle = "Strip photo GPS",
        icon = SuiteIcon.PHOTO,
        accent = SolWhaleColors.HudSky,
        tierBadge = "Core",
        tileColor = SolWhaleColors.HudSky,
    ),
    SuiteRow(
        toolId = "leak-watch",
        title = "Leak Watch",
        subtitle = "Watch email leaks",
        icon = SuiteIcon.LEAK,
        accent = SolWhaleColors.HudCyan,
        tierBadge = "Shield",
        tileColor = SolWhaleColors.HudCyan,
    ),
)

val securitySuiteRows = protectionRows + utilityRows

internal fun visibleToolLockBadge(tierBadge: String?, activeTier: PlanTier): String? {
    val req = when (tierBadge?.lowercase()) {
        "shield" -> PlanTier.SHIELD
        "command" -> PlanTier.COMMAND
        "apex" -> PlanTier.APEX
        else -> PlanTier.CORE
    }
    return if (req.rank > activeTier.rank) tierBadge else null
}

internal fun filterSuiteRows(filter: ToolsFilter, query: String): List<SuiteRow> {
    val base = when (filter) {
        ToolsFilter.ALL -> securitySuiteRows
        ToolsFilter.DEVICE -> protectionRows
        ToolsFilter.VAULT -> utilityRows
    }
    val q = query.trim().lowercase()
    if (q.isEmpty()) return base
    return base.filter { row ->
        row.title.lowercase().contains(q) || row.subtitle.lowercase().contains(q)
    }
}

@Composable
fun AppsScreen(
    scamShieldActive: Boolean,
    onOpenApp: (ToolEntry) -> Unit,
    onOpenShadowMap: () -> Unit,
    onOpenX: () -> Unit,
    activeTier: PlanTier = PlanTier.CORE,
    scrollState: ScrollState = rememberScrollState(),
) {
    val strings = LocalAppStrings.current
    val isTablet = LocalIsTabletPane.current
    var query by rememberSaveable { mutableStateOf("") }
    var activeFilter by rememberSaveable { mutableStateOf(ToolsFilter.ALL) }
    val filteredRows = remember(activeFilter, query) { filterSuiteRows(activeFilter, query) }
    val columns = if (isTablet) 3 else 2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .futuristicAmbientGlow(0.85f, SolWhaleColors.HudCyan),
    ) {
        // Clean Futuristic Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = strings.toolsTitle,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                HudMonoChip(
                    text = String.format("%02d", filteredRows.size),
                    accent = SolWhaleColors.HudCyan,
                )
            }
            HudMonoChip(text = "8 TOOLS", accent = SolWhaleColors.HudSky)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
        ) {
            // Compact Dark-Glass Search Bar
            HudGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp),
                cornerRadius = 14.dp,
                accent = SolWhaleColors.HudSky,
                borderAlpha = 0.22f,
                surfaceColor = SolWhaleColors.InputSurface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineIcon(Glyph.SCAN, SolWhaleColors.TextMuted, size = 16.dp, strokeWidth = 1.6.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (query.isEmpty()) {
                            Text(
                                text = "Search tools",
                                color = SolWhaleColors.Placeholder,
                                fontSize = 13.5.sp,
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            textStyle = TextStyle(
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 13.5.sp,
                            ),
                            cursorBrush = SolidColor(SolWhaleColors.HudCyan),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    if (query.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(SolWhaleColors.SurfaceElevated)
                                .clickable { query = "" },
                            contentAlignment = Alignment.Center,
                        ) {
                            LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 11.dp, strokeWidth = 1.8.dp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Segmented Filter Pills (All / Device / Vault)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ToolsFilter.entries.forEach { filter ->
                    val selected = filter == activeFilter
                    val shape = RoundedCornerShape(999.dp)
                    Box(
                        modifier = Modifier
                            .heightIn(min = 34.dp)
                            .clip(shape)
                            .background(
                                if (selected) SolWhaleColors.HudCyan.copy(alpha = 0.18f)
                                else SolWhaleColors.GlassCard,
                            )
                            .border(
                                1.dp,
                                if (selected) SolWhaleColors.HudCyan.copy(alpha = 0.55f)
                                else SolWhaleColors.Hairline,
                                shape,
                            )
                            .clickable { activeFilter = filter }
                            .padding(horizontal = 16.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = filter.label,
                            color = if (selected) SolWhaleColors.TextPrimary else SolWhaleColors.TextMuted,
                            fontSize = 12.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Responsive 2-Column (Phone) / 3-Column (Tablet) Futuristic Bento Grid
            if (filteredRows.isEmpty()) {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    accent = SolWhaleColors.HudSky,
                    borderAlpha = 0.16f,
                ) {
                    Text(
                        text = "No matching tools",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 20.dp),
                    )
                }
            } else {
                filteredRows.chunked(columns).forEachIndexed { rowIdx, rowItems ->
                    if (rowIdx > 0) Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        rowItems.forEach { row ->
                            val isLiveOn = row.showsLiveStatus && scamShieldActive
                            val lockBadge = visibleToolLockBadge(row.tierBadge, activeTier)
                            ToolsBentoTile(
                                row = row,
                                liveActive = isLiveOn,
                                lockedLabel = lockBadge,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (row.toolId == "shadow-map") {
                                        onOpenShadowMap()
                                    } else {
                                        ToolDirectory.byId(row.toolId)?.let(onOpenApp)
                                    }
                                },
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))
            XPill(onClick = onOpenX, modifier = Modifier.align(Alignment.CenterHorizontally))
            Spacer(modifier = Modifier.height(26.dp))
        }
    }
}

@Composable
private fun ToolsBentoTile(
    row: SuiteRow,
    liveActive: Boolean,
    lockedLabel: String?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val dotColor = when {
        liveActive -> SolWhaleColors.HudEmerald
        lockedLabel != null -> SolWhaleColors.TextMuted.copy(alpha = 0.5f)
        else -> row.accent.copy(alpha = 0.85f)
    }
    HudGlassCard(
        modifier = modifier.heightIn(min = 134.dp),
        cornerRadius = 20.dp,
        accent = row.accent,
        borderAlpha = 0.24f,
        onClick = onClick,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                HudIconPod(
                    icon = row.icon,
                    accent = row.accent,
                    size = 42.dp,
                    glyphSize = 21.dp,
                    cornerRadius = 13.dp,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (liveActive) {
                        HudMonoChip(text = "ON", accent = SolWhaleColors.HudEmerald)
                    } else if (lockedLabel != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(SolWhaleColors.SurfaceElevated)
                                .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                                .padding(horizontal = 7.dp, vertical = 2.dp),
                        ) {
                            Text(
                                text = lockedLabel,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                    }
                    LineIcon(Glyph.ARROW_RIGHT, SolWhaleColors.TextMuted, size = 14.dp, strokeWidth = 1.6.dp)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Column {
                Text(
                    text = row.title,
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = row.subtitle,
                    color = SolWhaleColors.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
