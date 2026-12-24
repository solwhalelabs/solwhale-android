package com.solwhalelabs.app.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.data.Catalog
import com.solwhalelabs.app.data.ToolDirectory
import com.solwhalelabs.app.data.ToolEntry

data class BuiltInToolCard(
    val toolId: String,
    val name: String,
    val badge: String,
    val summary: String,
)

data class SuiteApp(
    val toolId: String,
    val name: String,
    val summary: String,
    val packageName: String,
)

val builtInTools = listOf(
    BuiltInToolCard(
        toolId = "passgen",
        name = "SolWhale PassGen",
        badge = "Built-in · Offline",
        summary = "Offline SecureRandom password, 2,048-word passphrase & token generator with 30s clipboard wipe.",
    ),
    BuiltInToolCard(
        toolId = "wifi-radar",
        name = "SolWhale Wi-Fi Radar",
        badge = "Built-in · On-device",
        summary = "RFC1918 local network scanner, SSDP discovery, OUI vendor lookup, port check & Wi-Fi defence.",
    ),
    BuiltInToolCard(
        toolId = "scam-scanner",
        name = "Scam Text & Link Scanner",
        badge = "Built-in · Offline",
        summary = "Analyse suspicious SMS, WhatsApp messages and links for phishing lures and lookalike domains.",
    ),
    BuiltInToolCard(
        toolId = "qr-detonator",
        name = "QR & Link Detonator",
        badge = "Built-in · Inspect first",
        summary = "Decode QR payloads, inspect punycode & redirect parameters, and preview HTTPS redirects before opening.",
    ),
    BuiltInToolCard(
        toolId = "exif-stripper",
        name = "EXIF Photo Stripper",
        badge = "Built-in · Zero storage perm",
        summary = "View and strip hidden GPS coordinates, camera model and timestamp EXIF metadata before sharing photos.",
    ),
)

val suiteApps = listOf(
    SuiteApp(
        toolId = "nullspy",
        name = "NullSpy",
        summary = "Standalone offline phone scanner with zero INTERNET permission that checks Android for hidden spyware and stalkerware.",
        packageName = "com.solwhalelabs.phonescanner",
    ),
)

@Composable
fun AppsScreen(
    isInstalled: (String) -> Boolean,
    onOpenApp: (ToolEntry) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            text = "Built-In Protection Tools",
            color = SolWhaleColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Native on-device tools built directly into SolWhale — open them in one tap without leaving the app.",
            color = SolWhaleColors.TextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(modifier = Modifier.height(18.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            builtInTools.forEach { item ->
                val tool = ToolDirectory.byId(item.toolId) ?: return@forEach
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SolWhaleColors.SurfaceLow,
                    border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SolWhaleColors.Canvas)
                                    .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                LineIcon(
                                    when (item.toolId) {
                                        "wifi-radar" -> Glyph.SCAN
                                        "passgen" -> Glyph.PLUS
                                        else -> Glyph.SHIELD
                                    },
                                    SolWhaleColors.TextPrimary,
                                    size = 22.dp,
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.name,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = item.badge,
                                    color = SolWhaleColors.Placeholder,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = item.summary,
                            color = SolWhaleColors.TextMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 46.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SolWhaleColors.ButtonPrimaryBg)
                                .clickable { onOpenApp(tool) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "Open",
                                color = SolWhaleColors.ButtonPrimaryFg,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(26.dp))
        Text(
            text = "STANDALONE COMPANION APP",
            color = SolWhaleColors.Placeholder,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 1.2.sp,
        )
        Spacer(modifier = Modifier.height(10.dp))

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            suiteApps.forEach { app ->
                val tool = ToolDirectory.byId(app.toolId) ?: return@forEach
                val installed = isInstalled(app.packageName)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SolWhaleColors.SurfaceLow,
                    border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SolWhaleColors.Canvas)
                                    .border(1.dp, SolWhaleColors.HairlineStrong, RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                LineIcon(Glyph.SHIELD, SolWhaleColors.TextPrimary, size = 22.dp)
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.name,
                                    color = SolWhaleColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = app.packageName,
                                    color = SolWhaleColors.Placeholder,
                                    fontSize = 11.sp,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = app.summary,
                            color = SolWhaleColors.TextMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (installed) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.Canvas)
                                .border(
                                    1.dp,
                                    if (installed) SolWhaleColors.ButtonPrimaryBg else SolWhaleColors.HairlineStrong,
                                    RoundedCornerShape(12.dp),
                                )
                                .clickable { onOpenApp(tool) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = if (installed) "Open" else "Get app",
                                color = if (installed) SolWhaleColors.ButtonPrimaryFg else SolWhaleColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(28.dp))
        Text(
            text = Catalog.FOOTER_TEXT,
            color = SolWhaleColors.Placeholder,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}
