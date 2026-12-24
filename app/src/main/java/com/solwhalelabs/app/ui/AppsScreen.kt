package com.solwhalelabs.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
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
import com.solwhalelabs.app.data.ToolTarget

data class SuiteApp(
    val toolId: String,
    val name: String,
    val summary: String,
    val packageName: String,
)

val suiteApps = listOf(
    SuiteApp(
        toolId = "nullspy",
        name = "NullSpy",
        summary = "Offline phone scanner that checks Android for hidden spyware and stalkerware.",
        packageName = "com.solwhalelabs.phonescanner",
    ),
    SuiteApp(
        toolId = "wifi-radar",
        name = "SolWhale Wi-Fi Radar",
        summary = "On-device radar for your local network, router exposure and nearby devices.",
        packageName = "com.solwhalelabs.wifiradar",
    ),
    SuiteApp(
        toolId = "passgen",
        name = "SolWhale PassGen",
        summary = "Offline password, passphrase and token generator.",
        packageName = "com.solwhalelabs.passgen",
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
            text = "SolWhale Android Suite",
            color = SolWhaleColors.TextPrimary,
            fontSize = 24.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Companion apps that protect your phone, Wi-Fi and passwords.",
            color = SolWhaleColors.TextMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
        )
        Spacer(modifier = Modifier.height(20.dp))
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
                                LineIcon(
                                    when (app.toolId) {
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

