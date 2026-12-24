package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.shadowmap.ShadowMapEngine
import com.solwhalelabs.app.tools.shadowmap.ShadowMapReport
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.launch

@Composable
fun ShadowMapToolScreen(
    onClose: () -> Unit,
    onShare: (String, String) -> Unit = { _, _ -> },
) {
    val scope = rememberCoroutineScope()
    var domainInput by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<ShadowMapReport?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "Shadow Map",
            onClose = onClose,
            onShare = report?.let {
                {
                    val r = it
                    val txt = buildString {
                        appendLine("SolWhale Shadow Map — ${r.domain}")
                        appendLine("A: ${r.aRecords.joinToString().ifEmpty { "none" }}")
                        appendLine("MX: ${r.mxRecords.joinToString().ifEmpty { "none" }}")
                        appendLine("SPF: ${r.mailPosture.hasSpf} | DMARC: ${r.mailPosture.hasDmarc} (${r.mailPosture.dmarcPolicy ?: "none"}) | DKIM: ${r.mailPosture.hasDkimSelector}")
                        appendLine("Subdomains observed: ${r.subdomains.size}")
                        r.highlights.forEach { h -> appendLine("• $h") }
                    }
                    onShare("Shadow Map — ${r.domain}", txt)
                }
            },
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Map DNS records, SPF/DMARC/DKIM mail posture, passive crt.sh subdomains, and live HTTPS reachability directly from your phone.",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
            )
            OutlinedTextField(
                value = domainInput,
                onValueChange = { domainInput = it; errorMsg = null },
                label = { Text("Domain (e.g. example.com)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF10B981),
                    unfocusedBorderColor = Color(0xFF262A35),
                    focusedTextColor = SolWhaleColors.TextPrimary,
                    unfocusedTextColor = SolWhaleColors.TextPrimary,
                ),
            )
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        errorMsg = null
                        ShadowMapEngine.scan(domainInput).onSuccess {
                            report = it
                        }.onFailure {
                            errorMsg = it.message ?: "Scan failed"
                        }
                        loading = false
                    }
                },
                enabled = !loading && domainInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
            ) {
                if (loading) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.height(20.dp))
                } else {
                    Text("Map attack surface", color = Color(0xFF06130E), fontWeight = FontWeight.SemiBold)
                }
            }

            if (errorMsg != null) {
                Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 13.sp)
            }

            report?.let { r ->
                ShadowCard("Posture summary") {
                    r.highlights.forEach { line ->
                        Text("• $line", color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                    }
                }
                ShadowCard("HTTPS & TLS") {
                    val status = if (r.tlsProbe.reachable) "Reachable (HTTP ${r.tlsProbe.statusCode})" else "Unreachable"
                    ShadowKv("Status", status, if (r.tlsProbe.reachable) Color(0xFF10B981) else Color(0xFFFF5C7A))
                    ShadowKv("HSTS header", if (r.tlsProbe.hasHsts) "Present" else "Missing", if (r.tlsProbe.hasHsts) Color(0xFF10B981) else Color(0xFFF59E0B))
                    r.tlsProbe.finalUrl?.let { ShadowKv("Final URL", it) }
                }
                ShadowCard("Mail authentication") {
                    ShadowKv("SPF", if (r.mailPosture.hasSpf) "Published" else "Missing", if (r.mailPosture.hasSpf) Color(0xFF10B981) else Color(0xFFFF5C7A))
                    ShadowKv("DMARC", if (r.mailPosture.hasDmarc) "Published (p=${r.mailPosture.dmarcPolicy ?: "?"})" else "Missing", if (r.mailPosture.hasDmarc) Color(0xFF10B981) else Color(0xFFFF5C7A))
                    ShadowKv("DKIM selector", if (r.mailPosture.hasDkimSelector) "Detected" else "Not on default selectors")
                }
                ShadowCard("DNS records (DoH)") {
                    ShadowList("A", r.aRecords)
                    ShadowList("AAAA", r.aaaaRecords)
                    ShadowList("MX", r.mxRecords)
                    ShadowList("NS", r.nsRecords)
                    ShadowList("CAA", r.caaRecords)
                    ShadowList("TXT", r.txtRecords.take(6))
                }
                ShadowCard("Certificate-transparency subdomains (${r.subdomains.size})") {
                    if (r.subdomains.isEmpty()) {
                        Text("No passive subdomains returned by crt.sh.", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                    } else {
                        r.subdomains.take(30).forEach { host ->
                            Text(host, color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ShadowCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF141519))
            .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(title, color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun ShadowKv(k: String, v: String, valueColor: Color = SolWhaleColors.TextPrimary) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(k, color = SolWhaleColors.TextMuted, fontSize = 12.sp)
        Text(v, color = valueColor, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ShadowList(label: String, items: List<String>) {
    Text("$label (${items.size})", color = Color(0xFF60A5FA), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    if (items.isEmpty()) {
        Text("—", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
    } else {
        items.forEach { Text(it, color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace) }
    }
}
