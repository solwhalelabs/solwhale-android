package com.solwhalelabs.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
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

val protectionRows = listOf(
    SuiteRow(
        toolId = "room-sweep",
        title = "Room Sweep",
        subtitle = "Spot hidden cameras & Wi-Fi devices",
        icon = SuiteIcon.ROOM,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "wiretap-check",
        title = "Phone Wiretap Check",
        subtitle = "Scan for taps, spyware & risky settings",
        icon = SuiteIcon.TAP,
        accent = SolWhaleColors.AccentCoral,
        tierBadge = "Core",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "scam-scanner",
        title = "Scam Shield",
        subtitle = "Check messages, QR codes & emails",
        icon = SuiteIcon.SCAM,
        accent = SolWhaleColors.AccentCoral,
        showsLiveStatus = true,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "shadow-map",
        title = "Shadow Map",
        subtitle = "Domain records, email security & subdomains",
        icon = SuiteIcon.MAP,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Command",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "leak-watch",
        title = "Leak Watch",
        subtitle = "Watch emails, phones & cards",
        icon = SuiteIcon.LEAK,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "data-brokers",
        title = "Data-Broker Takedown",
        subtitle = "Remove personal broker listings",
        icon = SuiteIcon.DOC,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "panic-wipe",
        title = "Panic Wipe",
        subtitle = "Shred local vault & scans",
        icon = SuiteIcon.PHONE,
        accent = SolWhaleColors.AccentCoral,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "stalker-tracker",
        title = "Stalker Tracker Sweep",
        subtitle = "Spot nearby Bluetooth trackers",
        icon = SuiteIcon.CLOCK,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "evil-twin-wifi",
        title = "Evil-Twin Wi-Fi Trap",
        subtitle = "Spot fake hotspots & password downgrades",
        icon = SuiteIcon.WIFI,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Command",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "mic-cam-tripwire",
        title = "Mic & Camera Tripwire",
        subtitle = "Apps with mic & camera",
        icon = SuiteIcon.SHIELD_EYE,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "device-shield",
        title = "Device Shield",
        subtitle = "Lock down USB, debug & admin access",
        icon = SuiteIcon.SHIELD_EYE,
        accent = SolWhaleColors.AccentTeal,
        tierBadge = "Core",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "usb-drive-scanner",
        title = "USB & Drive Scanner",
        subtitle = "Scan USB-C drives, cables & backups",
        icon = SuiteIcon.USB,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Core",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "usb-guard",
        title = "USB Juice-Jacking Guard",
        subtitle = "Spot USB chargers asking for data access",
        icon = SuiteIcon.PHONE,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "intruder-log",
        title = "Fake-Vault Intruder Log",
        subtitle = "Encrypted log of wrong PINs & decoy opens",
        icon = SuiteIcon.SHIELD_EYE,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Command",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "ghost-radar",
        title = "Ghost Radar",
        subtitle = "Spot hidden Wi-Fi, camera prefixes & beacons",
        icon = SuiteIcon.ROOM,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Command",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "spoof-ceo",
        title = "Spoof-a-CEO Simulator",
        subtitle = "Check domain email spoofing",
        icon = SuiteIcon.MAIL,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Command",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "live-leak-xray",
        title = "Live Leak X-Ray",
        subtitle = "Check password & email leaks",
        icon = SuiteIcon.LEAK,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Teal,
    ),
)

val utilityRows = listOf(
    SuiteRow(
        toolId = "passgen",
        title = "PassGen Vault",
        subtitle = "Generator, leak check & encrypted vault",
        icon = SuiteIcon.KEY,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Core",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "totp-auth",
        title = "2FA Authenticator",
        subtitle = "Offline 6-digit login codes",
        icon = SuiteIcon.CLOCK,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Core",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "permission-spy",
        title = "App Permission Spy",
        subtitle = "Spot stalkerware & risky permission combos",
        icon = SuiteIcon.SHIELD_EYE,
        accent = SolWhaleColors.AccentCoral,
        tierBadge = "Core",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "link-unshortener",
        title = "Link Unshortener",
        subtitle = "Expand short links & strip trackers",
        icon = SuiteIcon.LINK,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Core",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "exif-stripper",
        title = "Photo Cleaner",
        subtitle = "Strip hidden GPS & camera data",
        icon = SuiteIcon.PHOTO,
        accent = SolWhaleColors.AccentBlue,
        tierBadge = "Core",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "hackers-eye",
        title = "Hacker's-Eye Dossier",
        subtitle = "See what is visible online for your domain",
        icon = SuiteIcon.MAP,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Command",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "canary-trap",
        title = "Canary Trap Link",
        subtitle = "Decoy notes & alert links for your files",
        icon = SuiteIcon.LINK,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Command",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "disguise-mode",
        title = "Disguise Mode",
        subtitle = "Switch launcher icon to Calculator or Notes",
        icon = SuiteIcon.USER,
        accent = SolWhaleColors.AccentBlue,
        tierBadge = "Command",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "burner-aliases",
        title = "Email Tag & Domain Aliases",
        subtitle = "Track sign-up email tags",
        icon = SuiteIcon.MAIL,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "drainer-sim",
        title = "Wallet Drainer Simulator",
        subtitle = "Practice spotting crypto drainer traps offline",
        icon = SuiteIcon.SCAM,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Command",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "secret-dead-drop",
        title = "Secret Dead-Drop",
        subtitle = "Locked notes & hidden PNG messages offline",
        icon = SuiteIcon.KEY,
        accent = SolWhaleColors.AccentBlue,
        tierBadge = "Command",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "username-hunter",
        title = "Username Ghost Hunter",
        subtitle = "Check 12 platforms for exposed or copied handles",
        icon = SuiteIcon.USER,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "photo-gps-xray",
        title = "Photo GPS X-Ray",
        subtitle = "Inspect & strip photo GPS",
        icon = SuiteIcon.PHOTO,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Core",
        tileColor = ToolsPalette.Teal,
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

@Composable
fun AppsScreen(
    scamShieldActive: Boolean,
    onOpenApp: (ToolEntry) -> Unit,
    onOpenShadowMap: () -> Unit,
    onOpenX: () -> Unit,
    activeTier: PlanTier = PlanTier.CORE,
    scrollState: ScrollState = rememberScrollState(),
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        val strings = LocalAppStrings.current
        ScreenTitle(strings.toolsTitle)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            SectionLabel(strings.toolsProtectionGroup)
            GroupedContainer {
                protectionRows.forEachIndexed { index, row ->
                    if (index > 0) GroupDivider()
                    val pill = if (row.showsLiveStatus) {
                        if (scamShieldActive) "On" else "Off"
                    } else null
                    val tone = if (scamShieldActive) StatusTone.EMERALD else StatusTone.SLATE
                    GroupedRow(
                        icon = row.icon,
                        accent = row.accent,
                        title = row.title,
                        subtitle = row.subtitle,
                        tierBadge = visibleToolLockBadge(row.tierBadge, activeTier),
                        tileColor = row.tileColor,
                        tileBorder = row.tileColor,
                        tileCornerRadius = 12.dp,
                        pill = pill,
                        pillTone = tone,
                        onClick = {
                            if (row.toolId == "shadow-map") {
                                onOpenShadowMap()
                            } else {
                                ToolDirectory.byId(row.toolId)?.let(onOpenApp)
                            }
                        },
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel(strings.toolsUtilitiesGroup)
            GroupedContainer {
                utilityRows.forEachIndexed { index, row ->
                    if (index > 0) GroupDivider()
                    GroupedRow(
                        icon = row.icon,
                        accent = row.accent,
                        title = row.title,
                        subtitle = row.subtitle,
                        tierBadge = visibleToolLockBadge(row.tierBadge, activeTier),
                        tileColor = row.tileColor,
                        tileBorder = row.tileColor,
                        tileCornerRadius = 12.dp,
                        onClick = { ToolDirectory.byId(row.toolId)?.let(onOpenApp) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel("More from SolWhale")
            GroupedContainer {

                GroupedRow(
                    icon = SuiteIcon.X_MARK,
                    accent = Color.White,
                    tileColor = ToolsPalette.XTile,
                    tileCornerRadius = 12.dp,
                    title = "@solwhalelabs on X",
                    subtitle = "Security drops & updates",
                    onClick = onOpenX,
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
