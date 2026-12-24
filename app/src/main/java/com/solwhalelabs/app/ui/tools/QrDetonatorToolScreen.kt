package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.qr.PayloadType
import com.solwhalelabs.app.tools.qr.QrInspectionResult
import com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine
import com.solwhalelabs.app.tools.qr.RedirectTraceResult
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.launch

@Composable
fun QrDetonatorToolScreen(
    onOpenExternal: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf("") }
    var inspection by remember { mutableStateOf<QrInspectionResult?>(null) }
    var tracing by remember { mutableStateOf(false) }
    var traceResult by remember { mutableStateOf<RedirectTraceResult?>(null) }

    fun runInspect(text: String) {
        inspection = QrLinkDetonatorEngine.inspect(text)
        traceResult = null
    }

    fun buildShareText(res: QrInspectionResult): String = buildString {
        appendLine("SolWhale QR & Link Detonator")
        appendLine("Type: ${res.payloadType.label}")
        res.host?.let { appendLine("Host: $it") }
        traceResult?.finalHost?.let { appendLine("Final redirect host: $it") }
        res.warnings.take(4).forEach { appendLine("- $it") }
        appendLine("https://solwhalelabs.com/")
        append("@solwhalelabs")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "QR & Link Detonator",
            onClose = onClose,
            onShare = inspection?.let { res ->
                { onShare("QR & Link Detonator", buildShareText(res)) }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Paste any QR payload or link to inspect its scheme, host, punycode, redirect parameters and destination before opening.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                minLines = 3,
                maxLines = 6,
                placeholder = {
                    Text(
                        "Paste QR text, shortened link, or URL...",
                        color = SolWhaleColors.Placeholder,
                        fontSize = 13.sp,
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = SolWhaleColors.TextPrimary,
                    unfocusedTextColor = SolWhaleColors.TextPrimary,
                    focusedBorderColor = SolWhaleColors.FocusBorder,
                    unfocusedBorderColor = SolWhaleColors.HairlineStrong,
                    focusedContainerColor = SolWhaleColors.SurfaceLow,
                    unfocusedContainerColor = SolWhaleColors.SurfaceLow,
                ),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ToolPillButton(
                    label = "Inspect",
                    primary = true,
                    enabled = input.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    onClick = { runInspect(input) },
                )
                ToolPillButton(
                    label = "Paste",
                    primary = false,
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) {
                            input = pasted
                            runInspect(pasted)
                        }
                    },
                )
                ToolPillButton(
                    label = "Clear",
                    primary = false,
                    onClick = {
                        input = ""
                        inspection = null
                        traceResult = null
                    },
                )
            }

            inspection?.let { res ->
                val (badgeBg, badgeFg) = when {
                    res.payloadType == PayloadType.DANGEROUS_SCHEME ->
                        SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
                    res.warnings.isNotEmpty() ->
                        SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
                    else ->
                        SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SolWhaleColors.SurfaceLow,
                    border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Payload Type", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                            ToolBadge(res.payloadType.label, badgeBg, badgeFg)
                        }

                        res.scheme?.let { DetailRow("Scheme", it) }
                        res.host?.let { DetailRow("Host", it, mono = true) }
                        res.port?.let { DetailRow("Port", it.toString(), mono = true) }
                        res.path?.let { DetailRow("Path", it, mono = true) }
                        res.wifiPayload?.let { wifi ->
                            DetailRow("SSID", wifi.ssid.ifBlank { "(hidden)" })
                            DetailRow("Encryption", wifi.security)
                            DetailRow("Password", if (wifi.hasPassword) "Present (masked)" else "None")
                        }

                        if (res.warnings.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            res.warnings.forEach { w ->
                                Text(
                                    text = "• $w",
                                    color = SolWhaleColors.BadgeHighFg,
                                    fontSize = 12.sp,
                                    lineHeight = 17.sp,
                                )
                            }
                        }

                        if (res.queryParams.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "QUERY PARAMETERS (${res.queryParams.size})",
                                color = SolWhaleColors.Placeholder,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            res.queryParams.forEach { qp ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SolWhaleColors.Canvas)
                                        .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(10.dp))
                                        .padding(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(qp.key, color = SolWhaleColors.TextPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                        if (qp.isRedirect) {
                                            ToolBadge("Redirect", SolWhaleColors.BadgeHighBg, SolWhaleColors.BadgeHighFg)
                                        } else if (qp.isTracking) {
                                            ToolBadge("Tracking", SolWhaleColors.BadgeMediumBg, SolWhaleColors.BadgeMediumFg)
                                        }
                                    }
                                    if (qp.value.isNotEmpty()) {
                                        Text(qp.value, color = SolWhaleColors.TextMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                                    }
                                }
                            }
                        }

                        if (res.canTraceRedirects) {
                            Spacer(modifier = Modifier.height(6.dp))
                            ToolPillButton(
                                label = if (tracing) "Tracing HTTPS redirects..." else "Preview HTTPS redirects (HEAD only)",
                                primary = false,
                                enabled = !tracing,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val urlToTrace = if (res.raw.startsWith("https://", true)) res.raw else "https://${res.raw}"
                                    tracing = true
                                    scope.launch {
                                        traceResult = QrLinkDetonatorEngine.traceRedirects(urlToTrace)
                                        tracing = false
                                    }
                                },
                            )
                        }

                        traceResult?.let { tr ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(SolWhaleColors.Canvas)
                                    .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "REDIRECT TRACE (${tr.hops.size} hop${if (tr.hops.size == 1) "" else "s"})",
                                    color = SolWhaleColors.Placeholder,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                tr.hops.forEachIndexed { idx, hop ->
                                    Text(
                                        text = "${idx + 1}. [${hop.statusCode}] ${hop.host}",
                                        color = SolWhaleColors.TextSecondary,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                    )
                                }
                                tr.finalHost?.let { fh ->
                                    Text(
                                        text = "Final destination host: $fh",
                                        color = SolWhaleColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                                tr.error?.let { err ->
                                    Text(err, color = SolWhaleColors.BadgeHighFg, fontSize = 12.sp)
                                }
                            }
                        }

                        if (res.canOpenInBrowser) {
                            Spacer(modifier = Modifier.height(6.dp))
                            ToolPillButton(
                                label = "Open in browser",
                                primary = false,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val target = if (res.raw.startsWith("http://", true) || res.raw.startsWith("https://", true)) {
                                        res.raw
                                    } else {
                                        "https://${res.raw}"
                                    }
                                    onOpenExternal(target)
                                },
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String, mono: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, color = SolWhaleColors.TextMuted, fontSize = 12.sp)
        Text(
            text = value,
            color = SolWhaleColors.TextPrimary,
            fontSize = 12.sp,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            fontWeight = FontWeight.Medium,
        )
    }
}
