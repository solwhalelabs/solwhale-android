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
    val pill: String,
    val tone: StatusTone,
    val subtitle: String,
    val icon: SuiteIcon,
    val accent: Color,
)

val securitySuiteRows = listOf(
    SuiteRow("room-sweep", "Room Sweep", "On-device", StatusTone.GREEN, "Spot hidden Wi-Fi cameras & sensors", SuiteIcon.ROOM, SolWhaleColors.AccentSky),
    SuiteRow("wiretap-check", "Phone Wiretap Check", "On-device", StatusTone.GREEN, "Scan for traffic taps & spyware hooks", SuiteIcon.TAP, SolWhaleColors.AccentCoral),
    SuiteRow("scam-scanner", "Scam Scanner", "Offline", StatusTone.SLATE, "Analyse texts, links, and WhatsApps", SuiteIcon.SCAM, SolWhaleColors.AccentCoral),
    SuiteRow("wifi-radar", "Wi-Fi Radar", "On-device", StatusTone.GREEN, "Scan devices on your Wi-Fi", SuiteIcon.WIFI, SolWhaleColors.AccentTeal),
    SuiteRow("passgen", "PassGen", "Offline", StatusTone.SLATE, "Generate strong offline passwords", SuiteIcon.KEY, SolWhaleColors.AccentAmber),
    SuiteRow("qr-detonator", "QR & Link Check", "Offline", StatusTone.SLATE, "Inspect links before you open", SuiteIcon.QR, SolWhaleColors.AccentViolet),
    SuiteRow("exif-stripper", "Photo Cleaner", "Offline", StatusTone.SLATE, "Strip hidden GPS & camera data", SuiteIcon.PHOTO, SolWhaleColors.AccentBlue),
    SuiteRow("shadow-map", "Shadow Map", "Ready", StatusTone.GREEN, "Map exposed domains & mail", SuiteIcon.MAP, SolWhaleColors.AccentEmerald),
    SuiteRow("password-leak-check", "Password Leak Check", "On-device", StatusTone.GREEN, "Check if a password was leaked", SuiteIcon.LEAK, SolWhaleColors.AccentRose),
    SuiteRow("fake-email-check", "Fake Email Check", "Ready", StatusTone.GREEN, "Spot spoofed senders & fake invoices", SuiteIcon.MAIL, SolWhaleColors.AccentSky),
    SuiteRow("device-health-check", "Device Health Check", "On-device", StatusTone.GREEN, "Flag risky phone security settings", SuiteIcon.PHONE, SolWhaleColors.AccentLime),
)

@Composable
fun AppsScreen(
    isInstalled: (String) -> Boolean,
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
            SectionLabel("Your security suite")
            GroupedContainer {
                securitySuiteRows.forEachIndexed { index, row ->
                    if (index > 0) GroupDivider()
                    GroupedRow(
                        icon = row.icon,
                        accent = row.accent,
                        title = row.title,
                        subtitle = row.subtitle,
                        pill = row.pill,
                        pillTone = row.tone,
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

            Spacer(modifier = Modifier.height(16.dp))
            SectionLabel("Companion & Community")
            GroupedContainer {
                GroupedRow(
                    icon = SuiteIcon.SHIELD_EYE,
                    accent = Color(0xFF0B0C0F),
                    glyphColor = Color(0xFF062E2A),
                    tileColor = Color(0xFF2DD4BF),
                    tileBorder = Color(0xFF14B8A6),
                    title = "NullSpy",
                    subtitle = if (isInstalled("com.solwhalelabs.phonescanner")) "Zero-internet spyware scanner" else "Zero-internet spyware scanner",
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
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
