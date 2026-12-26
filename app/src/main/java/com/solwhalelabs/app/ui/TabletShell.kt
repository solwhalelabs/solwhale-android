package com.solwhalelabs.app.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.R
import com.solwhalelabs.app.data.NativeToolKind

/** Width breakpoint for the SolWhale Desktop-style two-pane tablet shell. */
const val TABLET_MIN_WIDTH_DP = 600

fun isTabletLayout(widthDp: Int): Boolean = widthDp >= TABLET_MIN_WIDTH_DP

/** True when a screen is rendered inside the right detail pane of the tablet shell. */
val LocalIsTabletPane = compositionLocalOf { false }

sealed class TabletDestination {
    data class Tab(val tab: AppTab) : TabletDestination()
    data class Tool(val tool: NativeToolKind) : TabletDestination()
    data object Plans : TabletDestination()
}

data class TabletSidebarItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val destination: TabletDestination,
)

data class TabletSidebarSection(
    val title: String,
    val items: List<TabletSidebarItem>,
)

val tabletSidebarSections: List<TabletSidebarSection> = listOf(
    TabletSidebarSection(
        title = "PROTECTION",
        items = listOf(
            TabletSidebarItem(
                id = "tab-home",
                title = "Overview",
                subtitle = "Device posture & quick scan",
                icon = SuiteIcon.SHIELD_EYE,
                destination = TabletDestination.Tab(AppTab.HOME),
            ),
            TabletSidebarItem(
                id = "tab-scan",
                title = "URL & Leak Scan",
                subtitle = "Websites, emails & wallets",
                icon = SuiteIcon.MAP,
                destination = TabletDestination.Tab(AppTab.SCAN),
            ),
            TabletSidebarItem(
                id = "device-shield",
                title = "Device Shield",
                subtitle = "USB, debug & admin posture",
                icon = SuiteIcon.PHONE,
                destination = TabletDestination.Tool(NativeToolKind.DEVICE_SHIELD),
            ),
            TabletSidebarItem(
                id = "wiretap-check",
                title = "Wiretap Check",
                subtitle = "Spyware & risky settings",
                icon = SuiteIcon.TAP,
                destination = TabletDestination.Tool(NativeToolKind.WIRETAP_CHECK),
            ),
            TabletSidebarItem(
                id = "scam-scanner",
                title = "Scam Shield",
                subtitle = "Messages, QR & links",
                icon = SuiteIcon.SCAM,
                destination = TabletDestination.Tool(NativeToolKind.SCAM_SCANNER),
            ),
        ),
    ),
    TabletSidebarSection(
        title = "USB & NETWORK",
        items = listOf(
            TabletSidebarItem(
                id = "usb-drive-scanner",
                title = "USB & Drive Scanner",
                subtitle = "USB-C hardware & drives",
                icon = SuiteIcon.USB,
                destination = TabletDestination.Tool(NativeToolKind.USB_DRIVE_SCANNER),
            ),
            TabletSidebarItem(
                id = "room-sweep",
                title = "Room Sweep",
                subtitle = "LAN devices & cameras",
                icon = SuiteIcon.ROOM,
                destination = TabletDestination.Tool(NativeToolKind.ROOM_SWEEP),
            ),
            TabletSidebarItem(
                id = "wifi-radar",
                title = "Wi-Fi Radar",
                subtitle = "Nearby networks & risk",
                icon = SuiteIcon.WIFI,
                destination = TabletDestination.Tool(NativeToolKind.WIFI_RADAR),
            ),
            TabletSidebarItem(
                id = "usb-guard",
                title = "USB Guard",
                subtitle = "Charging data access",
                icon = SuiteIcon.PHONE,
                destination = TabletDestination.Tool(NativeToolKind.USB_GUARD),
            ),
        ),
    ),
    TabletSidebarSection(
        title = "VAULT & TOOLS",
        items = listOf(
            TabletSidebarItem(
                id = "passgen",
                title = "PassGen Vault",
                subtitle = "Passwords & encrypted vault",
                icon = SuiteIcon.KEY,
                destination = TabletDestination.Tool(NativeToolKind.PASSGEN),
            ),
            TabletSidebarItem(
                id = "totp-auth",
                title = "2FA Authenticator",
                subtitle = "Offline 6-digit codes",
                icon = SuiteIcon.CLOCK,
                destination = TabletDestination.Tool(NativeToolKind.TOTP_AUTH),
            ),
            TabletSidebarItem(
                id = "exif-stripper",
                title = "Photo Cleaner",
                subtitle = "Strip EXIF & GPS data",
                icon = SuiteIcon.PHOTO,
                destination = TabletDestination.Tool(NativeToolKind.EXIF_STRIPPER),
            ),
            TabletSidebarItem(
                id = "tab-apps",
                title = "All Tools",
                subtitle = "Full on-device toolkit",
                icon = SuiteIcon.DOC,
                destination = TabletDestination.Tab(AppTab.APPS),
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
            ),
            TabletSidebarItem(
                id = "tab-account",
                title = "Account",
                subtitle = "Email, passkey & language",
                icon = SuiteIcon.USER,
                destination = TabletDestination.Tab(AppTab.ACCOUNT),
            ),
        ),
    ),
)

fun resolveActiveSidebarId(
    activeTab: AppTab,
    activeNativeTool: NativeToolKind?,
    showPlans: Boolean,
): String {
    if (showPlans) return "plans"
    if (activeNativeTool != null) {
        val direct = tabletSidebarSections.flatMap { it.items }
            .firstOrNull { (it.destination as? TabletDestination.Tool)?.tool == activeNativeTool }
        return direct?.id ?: "tab-apps"
    }
    return when (activeTab) {
        AppTab.HOME -> "tab-home"
        AppTab.SCAN -> "tab-scan"
        AppTab.APPS -> "tab-apps"
        AppTab.ACCOUNT -> "tab-account"
    }
}

@Composable
fun TabletTwoPaneShell(
    planName: String,
    activeSidebarId: String,
    onSelectDestination: (TabletDestination) -> Unit,
    onOpenAccount: () -> Unit,
    detailContent: @Composable () -> Unit,
) {
    val sidebarScroll = rememberScrollState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding(),
    ) {
        // Top header bar matching SolWhale Desktop v2.1.0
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
                    Image(
                        painter = painterResource(R.drawable.solwhale_logo),
                        contentDescription = "SolWhale logo",
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(7.dp)),
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "SolWhale",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SolWhaleColors.SurfaceElevated)
                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = "v$APP_VERSION_LABEL",
                            color = SolWhaleColors.TextMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SolWhaleColors.GroupSurface)
                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(999.dp))
                            .padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(SolWhaleColors.PillGreenFg),
                        )
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = "Local · On-Device",
                            color = SolWhaleColors.TextSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(SolWhaleColors.SurfaceElevated)
                            .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenAccount)
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = planName,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.NavHairline)
        }

        // Body: persistent left sidebar + right detail pane
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .width(284.dp)
                    .fillMaxHeight()
                    .background(SolWhaleColors.Canvas)
                    .verticalScroll(sidebarScroll)
                    .padding(horizontal = 14.dp, vertical = 16.dp),
            ) {
                tabletSidebarSections.forEachIndexed { secIdx, section ->
                    if (secIdx > 0) Spacer(modifier = Modifier.height(18.dp))
                    Text(
                        text = section.title,
                        color = SolWhaleColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        modifier = Modifier.padding(start = 6.dp, bottom = 8.dp),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(SolWhaleColors.GroupSurface)
                            .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(14.dp)),
                    ) {
                        section.items.forEachIndexed { idx, item ->
                            if (idx > 0) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(SolWhaleColors.RowDivider),
                                )
                            }
                            val active = item.id == activeSidebarId
                            val rowBg = if (active) Color(0xFF1D222E) else Color.Transparent
                            val tileBg = if (active) Color.White else SolWhaleColors.IconTile
                            val tileFg = if (active) Color(0xFF0A0B0E) else SolWhaleColors.TextSecondary
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg)
                                    .clickable { onSelectDestination(item.destination) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(tileBg)
                                        .border(
                                            width = 1.dp,
                                            color = if (active) Color.White else SolWhaleColors.IconTileBorder,
                                            shape = RoundedCornerShape(8.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    SuiteGlyph(item.icon, tileFg, size = 16.dp)
                                }
                                Spacer(modifier = Modifier.width(11.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        color = SolWhaleColors.TextPrimary,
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

            // Subtle vertical hairline divider between sidebar and detail pane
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
