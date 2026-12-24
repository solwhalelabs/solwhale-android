package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.shadowmap.ShadowMapEngine
import com.solwhalelabs.app.tools.shadowmap.ShadowMapReport
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val ShadowQuickDomains = listOf("example.com", "cloudflare.com", "github.com")
private val ShadowStages = listOf("DNS & Subdomains", "Email Spoofing", "TLS & Web Exposure", "Summary")

@Composable
fun ShadowMapToolScreen(
    onClose: () -> Unit,
    onShare: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var domainInput by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var activeStage by remember { mutableIntStateOf(-1) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<ShadowMapReport?>(null) }
    var recentDomains by remember { mutableStateOf(ShadowQuickDomains) }

    fun runMap(targetRaw: String = domainInput) {
        val norm = ShadowMapEngine.normaliseDomain(targetRaw)
        if (norm == null) {
            errorMsg = "Enter a valid domain such as example.com"
            return
        }
        domainInput = norm
        scope.launch {
            loading = true
            errorMsg = null
            report = null
            activeStage = 0
            try {
                val stageJob = launch {
                    delay(350)
                    if (loading) activeStage = 1
                    delay(400)
                    if (loading) activeStage = 2
                }
                val result = ShadowMapEngine.scan(norm).getOrThrow()
                stageJob.cancel()
                activeStage = 3
                report = result
                recentDomains = (listOf(norm) + recentDomains.filterNot { it == norm }).take(5)
            } catch (_: Exception) {
                errorMsg = "Could not map that domain right now. Check your connection and try again."
                activeStage = -1
            } finally {
                loading = false
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        NativeToolTopBar(
            title = "Shadow Map",
            onClose = onClose,
            onShare = report?.let { r -> { onShare("Shadow Map", buildShareSummary(r)) } },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSubtitle("Map a domain’s DNS records, email spoofing posture, subdomains, and TLS exposure.")

            // Grok-style sleek centered command bar
            SolWhaleCommandBar(
                value = domainInput,
                onValueChange = { domainInput = it; errorMsg = null },
                placeholder = "Enter a domain to map",
                actionLabel = "Map",
                loading = loading,
                keyboardType = KeyboardType.Uri,
                onSubmit = { runMap() },
            )

            // Quick-check / recent domain chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                recentDomains.forEach { chip ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFF16181F))
                            .border(1.dp, Color(0xFF242731), RoundedCornerShape(999.dp))
                            .clickable(enabled = !loading) { runMap(chip) }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(chip, color = Color(0xFFC8CEDB), fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)
            }

            // Live 4-stage progress stepper
            if (loading || activeStage >= 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SolWhaleColors.GroupSurface)
                        .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShadowStages.forEachIndexed { idx, label ->
                        val done = !loading && report != null || idx < activeStage
                        val current = loading && idx == activeStage
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                label,
                                color = if (done || current) SolWhaleColors.TextPrimary else SolWhaleColors.TextMuted,
                                fontSize = 13.sp,
                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            )
                            when {
                                current -> CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = Color(0xFF6EA8FF),
                                )
                                done -> LiveStatusPill("Done", LiveCheckTone.OK)
                                else -> LiveStatusPill("Queued", LiveCheckTone.IDLE)
                            }
                        }
                    }
                }
            }

            val r = report
            if (r != null) {
                val mailTone = when {
                    r.mailPosture.hasSpf && r.mailPosture.hasDmarc -> LiveCheckTone.OK
                    r.mailPosture.hasSpf || r.mailPosture.hasDmarc -> LiveCheckTone.CHECK
                    else -> LiveCheckTone.RISK
                }
                val mailLabel = when (mailTone) {
                    LiveCheckTone.OK -> "Low"
                    LiveCheckTone.CHECK -> "Medium"
                    else -> "High"
                }
                val tlsTone = when {
                    r.tlsProbe.reachable && r.tlsProbe.hasHsts -> LiveCheckTone.OK
                    r.tlsProbe.reachable -> LiveCheckTone.CHECK
                    else -> LiveCheckTone.RISK
                }
                val tlsLabel = when (tlsTone) {
                    LiveCheckTone.OK -> "Low"
                    LiveCheckTone.CHECK -> "Medium"
                    else -> "High"
                }

                // Summary card
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(SolWhaleColors.GroupSurface)
                        .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp)),
                ) {
                    ShadowResultRow(
                        title = "Email spoofing exposure",
                        detail = "SPF: ${if (r.mailPosture.hasSpf) "Present" else "Missing"} · DMARC: ${r.mailPosture.dmarcPolicy ?: if (r.mailPosture.hasDmarc) "Present" else "Missing"}",
                        pillLabel = mailLabel,
                        tone = mailTone,
                    )
                    HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.RowDivider)
                    ShadowResultRow(
                        title = "TLS & web exposure",
                        detail = if (r.tlsProbe.reachable) {
                            "HTTPS reachable (HTTP ${r.tlsProbe.statusCode ?: 200}) · HSTS ${if (r.tlsProbe.hasHsts) "enabled" else "not set"}"
                        } else {
                            "HTTPS endpoint unreachable"
                        },
                        pillLabel = tlsLabel,
                        tone = tlsTone,
                    )
                    HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.RowDivider)
                    ShadowResultRow(
                        title = "Discovered subdomains",
                        detail = "${r.subdomains.size} certificate-transparency hosts · ${r.aRecords.size} IPv4 · ${r.mxRecords.size} mail hosts",
                        pillLabel = if (r.subdomains.size > 20) "Medium" else "Low",
                        tone = if (r.subdomains.size > 20) LiveCheckTone.CHECK else LiveCheckTone.OK,
                    )
                }

                if (r.highlights.isNotEmpty()) {
                    ShadowCard(title = "Summary highlights") {
                        r.highlights.forEach { h ->
                            Text("• $h", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                }

                ShadowCard(title = "DNS records") {
                    RecordLine("A", r.aRecords)
                    RecordLine("AAAA", r.aaaaRecords)
                    RecordLine("MX", r.mxRecords)
                    RecordLine("NS", r.nsRecords)
                    RecordLine("CAA", r.caaRecords)
                }

                if (r.subdomains.isNotEmpty()) {
                    ShadowCard(title = "Subdomains (${r.subdomains.size})") {
                        r.subdomains.take(25).forEach { sub ->
                            Text(sub, color = Color(0xFF6EA8FF), fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShadowResultRow(title: String, detail: String, pillLabel: String, tone: LiveCheckTone) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        LiveStatusPill(pillLabel, tone)
    }
}

@Composable
private fun ShadowCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(SolWhaleColors.GroupSurface)
            .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun RecordLine(type: String, values: List<String>) {
    val text = if (values.isEmpty()) "None" else values.take(4).joinToString(", ")
    Text("$type: $text", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
}

private fun buildShareSummary(r: ShadowMapReport): String = buildString {
    appendLine("SolWhale Shadow Map — ${r.domain}")
    appendLine("SPF: ${if (r.mailPosture.hasSpf) "Yes" else "No"} | DMARC: ${r.mailPosture.dmarcPolicy ?: if (r.mailPosture.hasDmarc) "Yes" else "No"}")
    appendLine("HTTPS: ${if (r.tlsProbe.reachable) "Reachable (${r.tlsProbe.statusCode})" else "Unreachable"} | HSTS: ${r.tlsProbe.hasHsts}")
    appendLine("Subdomains discovered: ${r.subdomains.size}")
}
