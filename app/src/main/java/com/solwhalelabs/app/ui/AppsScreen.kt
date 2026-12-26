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
        toolId = "device-shield",
        title = "Device Shield",
        subtitle = "Hardening & Settings checks",
        icon = SuiteIcon.SHIELD_EYE,
        accent = SolWhaleColors.AccentTeal,
        tierBadge = "Core",
        tileColor = ToolsPalette.Teal,
    ),
    SuiteRow(
        toolId = "usb-drive-scanner",
        title = "USB & Drive Scanner",
        subtitle = "USB-C devices & drive check",
        icon = SuiteIcon.USB,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Core",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "room-sweep",
        title = "Room Sweep",
        subtitle = "Local Wi-Fi devices & ports",
        icon = SuiteIcon.ROOM,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
    SuiteRow(
        toolId = "stalker-tracker",
        title = "Tracker Scanner",
        subtitle = "Separated AirTag & tag sweep",
        icon = SuiteIcon.CLOCK,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
    ),
)

val utilityRows = listOf(
    SuiteRow(
        toolId = "passgen",
        title = "PassGen Vault",
        subtitle = "Local passwords & 2FA codes",
        icon = SuiteIcon.KEY,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Core",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "scam-scanner",
        title = "Scam Shield",
        subtitle = "Check links, texts & QR codes",
        icon = SuiteIcon.SCAM,
        accent = SolWhaleColors.AccentCoral,
        showsLiveStatus = true,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Amber,
    ),
    SuiteRow(
        toolId = "exif-stripper",
        title = "Photo Cleaner",
        subtitle = "Strip EXIF & GPS metadata",
        icon = SuiteIcon.PHOTO,
        accent = SolWhaleColors.AccentBlue,
        tierBadge = "Core",
        tileColor = ToolsPalette.Violet,
    ),
    SuiteRow(
        toolId = "leak-watch",
        title = "Leak Watch",
        subtitle = "Check exposed emails & leaks",
        icon = SuiteIcon.LEAK,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
        tileColor = ToolsPalette.Blue,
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
            SectionLabel("Device & Network")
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
            SectionLabel("Security & Vault")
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
