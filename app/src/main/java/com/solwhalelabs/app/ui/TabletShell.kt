package com.solwhalelabs.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.NativeToolKind

/** Width breakpoint for the SolWhale futuristic two-pane tablet shell. */
const val TABLET_MIN_WIDTH_DP = 600

fun isTabletLayout(widthDp: Int): Boolean = widthDp >= TABLET_MIN_WIDTH_DP

/** True when a screen is rendered inside the right detail pane of the tablet shell. */
val LocalIsTabletPane = compositionLocalOf { false }

sealed class TabletDestination {
    data class Tab(val tab: AppTab) : TabletDestination()
    data class Tool(val tool: NativeToolKind) : TabletDestination()
    data object Plans : TabletDestination()
    data object Settings : TabletDestination()
}

data class TabletSidebarItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val destination: TabletDestination,
    val accent: Color = SolWhaleColors.HudCyan,
)

data class TabletSidebarSection(
    val title: String,
    val items: List<TabletSidebarItem>,
)

val tabletSidebarSections: List<TabletSidebarSection> = listOf(
    TabletSidebarSection(
        title = "HOME",
        items = listOf(
            TabletSidebarItem(
                id = "tab-home",
                title = "Overview",
                subtitle = "Live posture HUD",
                icon = SuiteIcon.SHIELD_EYE,
                destination = TabletDestination.Tab(AppTab.HOME),
                accent = SolWhaleColors.HudCyan,
            ),
            TabletSidebarItem(
                id = "tab-scan",
                title = "URL & Leak Scan",
                subtitle = "Websites & wallets",
                icon = SuiteIcon.MAP,
                destination = TabletDestination.Tab(AppTab.SCAN),
                accent = SolWhaleColors.HudSky,
            ),
            TabletSidebarItem(
                id = "tab-community",
                title = "Community",
                subtitle = "c/SolWhale & Solflaires",
                icon = SuiteIcon.COMMUNITY,
                destination = TabletDestination.Tab(AppTab.COMMUNITY),
                accent = SolWhaleColors.HudCyan,
            ),
        ),
    ),
    TabletSidebarSection(
        title = "DEVICE & NETWORK",
        items = listOf(
            TabletSidebarItem(
                id = "device-shield",
                title = "Device Shield",
                subtitle = "Lock down settings",
                icon = SuiteIcon.SHIELD_EYE,
                destination = TabletDestination.Tool(NativeToolKind.DEVICE_SHIELD),
                accent = SolWhaleColors.HudCyan,
            ),
            TabletSidebarItem(
                id = "usb-drive-scanner",
                title = "USB & Drive Scanner",
                subtitle = "Inspect plugged devices",
                icon = SuiteIcon.USB,
                destination = TabletDestination.Tool(NativeToolKind.USB_DRIVE_SCANNER),
                accent = SolWhaleColors.HudEmerald,
            ),
            TabletSidebarItem(
                id = "room-sweep",
                title = "Room Sweep",
                subtitle = "Find Wi-Fi cameras",
                icon = SuiteIcon.ROOM,
                destination = TabletDestination.Tool(NativeToolKind.ROOM_SWEEP),
                accent = SolWhaleColors.HudSky,
            ),
            TabletSidebarItem(
                id = "stalker-tracker",
                title = "Tracker Scanner",
                subtitle = "Spot hidden AirTags",
                icon = SuiteIcon.CLOCK,
                destination = TabletDestination.Tool(NativeToolKind.STALKER_TRACKER),
                accent = SolWhaleColors.HudRose,
            ),
        ),
    ),
    TabletSidebarSection(
        title = "SECURITY & VAULT",
        items = listOf(
            TabletSidebarItem(
                id = "passgen",
                title = "PassGen Vault",
                subtitle = "Encrypted on-device vault",
                icon = SuiteIcon.KEY,
                destination = TabletDestination.Tool(NativeToolKind.PASSGEN),
                accent = SolWhaleColors.HudViolet,
            ),
            TabletSidebarItem(
                id = "scam-scanner",
                title = "Scam Shield",
                subtitle = "Check links & texts",
                icon = SuiteIcon.SCAM,
                destination = TabletDestination.Tool(NativeToolKind.SCAM_SCANNER),
                accent = SolWhaleColors.HudAmber,
            ),
            TabletSidebarItem(
                id = "exif-stripper",
                title = "Photo Cleaner",
                subtitle = "Strip photo GPS",
                icon = SuiteIcon.PHOTO,
                destination = TabletDestination.Tool(NativeToolKind.EXIF_STRIPPER),
                accent = SolWhaleColors.HudSky,
            ),
            TabletSidebarItem(
                id = "leak-watch",
                title = "Leak Watch",
                subtitle = "Watch email leaks",
                icon = SuiteIcon.LEAK,
                destination = TabletDestination.Tool(NativeToolKind.LEAK_WATCH),
                accent = SolWhaleColors.HudCyan,
            ),
        ),
    ),
    TabletSidebarSection(
        title = "ACCOUNT",
        items = listOf(
            TabletSidebarItem(
                id = "plans",
                title = "Plans",
                subtitle = "Core, Shield, Command, Apex",
                icon = SuiteIcon.LEAK,
                destination = TabletDestination.Plans,
                accent = SolWhaleColors.HudSky,
            ),
            TabletSidebarItem(
                id = "tab-account",
                title = "Account",
                subtitle = "Email, passkey & profile",
                icon = SuiteIcon.USER,
                destination = TabletDestination.Tab(AppTab.ACCOUNT),
                accent = SolWhaleColors.HudViolet,
            ),
            TabletSidebarItem(
                id = "settings",
                title = "Settings",
                subtitle = "App icon, lock & privacy",
                icon = SuiteIcon.SETTINGS,
                destination = TabletDestination.Settings,
                accent = SolWhaleColors.HudCyan,
            ),
        ),
    ),
)

fun resolveActiveSidebarId(
    activeTab: AppTab,
    activeNativeTool: NativeToolKind?,
    showPlans: Boolean,
    showSettings: Boolean = false,
): String {
    if (showSettings) return "settings"
    if (showPlans) return "plans"
    if (activeNativeTool != null) {
        val direct = tabletSidebarSections.flatMap { it.items }
            .firstOrNull { (it.destination as? TabletDestination.Tool)?.tool == activeNativeTool }
        return direct?.id ?: ""
    }
    return when (activeTab) {
        AppTab.HOME -> "tab-home"
        AppTab.SCAN -> "tab-scan"
        AppTab.APPS -> ""
        AppTab.COMMUNITY -> "tab-community"
        AppTab.ACCOUNT -> "tab-account"
    }
}

@Composable
fun TabletTwoPaneShell(
    planName: String,
    activeSidebarId: String,
    onSelectDestination: (TabletDestination) -> Unit,
    onOpenAccount: () -> Unit,
    onOpenSettings: () -> Unit = {},
    detailContent: @Composable () -> Unit,
) {
    val sidebarScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding(),
    ) {
        // Futuristic obsidian-glass top HUD bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SolWhaleColors.NavBar)
                .statusBarsPadding(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 20.dp, vertical = 10.dp),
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
                    Spacer(modifier = Modifier.width(10.dp))
                    HudMonoChip(text = "v$APP_VERSION_LABEL", accent = SolWhaleColors.HudSky)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HudMonoChip(text = "SHIELD READY", accent = SolWhaleColors.HudCyan)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SolWhaleColors.GlassCardAlt)
                            .border(1.dp, hudGlassBorderBrush(SolWhaleColors.HudSky, 0.28f), RoundedCornerShape(999.dp))
                            .clickable(onClick = { onSelectDestination(TabletDestination.Plans) })
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = planName,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SolWhaleColors.GlassCardAlt)
                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenSettings),
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(Glyph.SETTINGS, SolWhaleColors.TextSecondary, size = 17.dp, strokeWidth = 1.7.dp)
                    }
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SolWhaleColors.GlassCardAlt)
                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenAccount),
                        contentAlignment = Alignment.Center,
                    ) {
                        SuiteGlyph(SuiteIcon.USER, SolWhaleColors.TextSecondary, 17.dp)
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.NavHairline)
        }

        // Two-pane body
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            // Left obsidian-glass HUD sidebar
            Column(
                modifier = Modifier
                    .width(268.dp)
                    .fillMaxHeight()
                    .background(SolWhaleColors.NavBar)
                    .futuristicAmbientGlow(0.55f, SolWhaleColors.HudCyan)
                    .verticalScroll(sidebarScroll)
                    .padding(horizontal = 12.dp, vertical = 14.dp),
            ) {
                tabletSidebarSections.forEachIndexed { sIdx, section ->
                    if (sIdx > 0) Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = section.title,
                        color = SolWhaleColors.TextMuted,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = FontFamily.Monospace,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    section.items.forEach { item ->
                        val active = item.id == activeSidebarId
                        val rowShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(rowShape)
                                .background(
                                    if (active) {
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                SolWhaleColors.HudCyan.copy(alpha = 0.16f),
                                                SolWhaleColors.GlassCardAlt.copy(alpha = 0.90f),
                                            ),
                                        )
                                    } else {
                                        Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                                    },
                                )
                                .border(
                                    1.dp,
                                    if (active) SolWhaleColors.HudCyan.copy(alpha = 0.34f) else Color.Transparent,
                                    rowShape,
                                )
                                .clickable { onSelectDestination(item.destination) },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height(22.dp)
                                            .clip(RoundedCornerShape(99.dp))
                                            .background(SolWhaleColors.HudCyan),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                HudIconPod(
                                    icon = item.icon,
                                    accent = if (active) SolWhaleColors.HudCyan else item.accent,
                                    size = 32.dp,
                                    glyphSize = 16.dp,
                                    cornerRadius = 9.dp,
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = if (active) SolWhaleColors.TextPrimary else SolWhaleColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.subtitle,
                                        color = SolWhaleColors.TextMuted,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Chevron()
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(20.dp))
            }

            // Subtle vertical cyan-tinted hairline divider
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(SolWhaleColors.NavHairline),
            )

            // Right detail pane with generous centered max-width
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .background(SolWhaleColors.Canvas),
                contentAlignment = Alignment.TopCenter,
            ) {
                Box(
                    modifier = Modifier
                        .widthIn(max = 920.dp)
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                ) {
                    CompositionLocalProvider(LocalIsTabletPane provides true) {
                        detailContent()
                    }
                }
            }
        }
    }
}
