package com.solwhalelabs.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry

data class SuiteRow(
    val toolId: String,
    val title: String,
    val subtitle: String,
    val icon: SuiteIcon,
    val accent: Color,
    val showsLiveStatus: Boolean = false,
    val tierBadge: String? = null,
)

val protectionRows = listOf(
    SuiteRow(
        toolId = "room-sweep",
        title = "Room Sweep",
        subtitle = "Spot hidden cameras & Wi-Fi devices",
        icon = SuiteIcon.ROOM,
        accent = SolWhaleColors.AccentSky,
        tierBadge = "Shield",
    ),
    SuiteRow(
        toolId = "wiretap-check",
        title = "Phone Wiretap Check",
        subtitle = "Scan for taps, spyware & risky settings",
        icon = SuiteIcon.TAP,
        accent = SolWhaleColors.AccentCoral,
        tierBadge = "Core",
    ),
    SuiteRow(
        toolId = "scam-scanner",
        title = "Scam Shield",
        subtitle = "Check messages, QR codes & emails",
        icon = SuiteIcon.SCAM,
        accent = SolWhaleColors.AccentCoral,
        showsLiveStatus = true,
        tierBadge = "Shield",
    ),
    SuiteRow(
        toolId = "shadow-map",
        title = "Shadow Map",
        subtitle = "Map exposed domains & mail",
        icon = SuiteIcon.MAP,
        accent = SolWhaleColors.AccentEmerald,
        tierBadge = "Command",
    ),
)

val utilityRows = listOf(
    SuiteRow(
        toolId = "passgen",
        title = "PassGen",
        subtitle = "Passwords, passphrases & leak check",
        icon = SuiteIcon.KEY,
        accent = SolWhaleColors.AccentAmber,
        tierBadge = "Core",
    ),
    SuiteRow(
        toolId = "exif-stripper",
        title = "Photo Cleaner",
        subtitle = "Strip hidden GPS & camera data",
        icon = SuiteIcon.PHOTO,
        accent = SolWhaleColors.AccentBlue,
        tierBadge = "Core",
    ),
)

val securitySuiteRows = protectionRows + utilityRows

@Composable
fun AppsScreen(
    scamShieldActive: Boolean,
    onOpenApp: (ToolEntry) -> Unit,
    onOpenShadowMap: () -> Unit,
    onOpenX: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        ScreenTitle("Tools")
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(8.dp))
            SectionLabel("Protection")
            GroupedContainer {
                protectionRows.forEachIndexed { index, row ->
                    if (index > 0) GroupDivider()
                    val pill = if (row.showsLiveStatus) {
                        if (scamShieldActive) "On" else "Off"
                    } else null
                    val tone = if (scamShieldActive) StatusTone.GREEN else StatusTone.SLATE
                    GroupedRow(
                        icon = row.icon,
                        accent = row.accent,
                        title = row.title,
                        subtitle = row.subtitle,
                        tierBadge = row.tierBadge,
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
            SectionLabel("Utilities")
            GroupedContainer {
                utilityRows.forEachIndexed { index, row ->
                    if (index > 0) GroupDivider()
                    GroupedRow(
                        icon = row.icon,
                        accent = row.accent,
                        title = row.title,
                        subtitle = row.subtitle,
                        tierBadge = row.tierBadge,
                        onClick = { ToolDirectory.byId(row.toolId)?.let(onOpenApp) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
            SectionLabel("More from SolWhale")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.SHIELD_EYE,
                    accent = Color(0xFF14B8A6),
                    tileColor = Color(0xFF0A4D56),
                    tileBorder = Color(0xFF14B8A6).copy(alpha = 0.35f),
                    glyphColor = Color(0xFFE6FFFA),
                    title = "NullSpy",
                    subtitle = "Zero-internet spyware scanner",
                    onClick = { ToolDirectory.byId("nullspy")?.let(onOpenApp) },
                )
                GroupDivider()
                GroupedRow(
                    icon = SuiteIcon.X_MARK,
                    accent = Color.White,
                    tileColor = Color(0xFF1F2437),
                    title = "@solwhalelabs on X",
                    subtitle = "Security drops & updates",
                    onClick = onOpenX,
                )
            }
            Spacer(modifier = Modifier.height(28.dp))
        }
    }
}
