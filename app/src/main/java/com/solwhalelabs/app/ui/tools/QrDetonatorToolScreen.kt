package com.solwhalelabs.app.ui.tools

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.solwhalelabs.app.tools.qr.PayloadType
import com.solwhalelabs.app.tools.qr.QrInspectionResult
import com.solwhalelabs.app.tools.qr.QrLinkDetonatorEngine
import com.solwhalelabs.app.tools.qr.RedirectTraceResult
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone
import kotlinx.coroutines.launch

@Composable
fun QrDetonatorToolScreen(
    onOpenExternal: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "QR & Link Check", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            QrDetonatorContent(onOpenExternal = onOpenExternal, onShare = onShare)
        }
    }
}

@Composable
fun QrDetonatorContent(
    onOpenExternal: (String) -> Unit,
    onShare: (String, String) -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    var input by remember { mutableStateOf("") }
    var scanNotice by remember { mutableStateOf<String?>(null) }
    var inspection by remember { mutableStateOf<QrInspectionResult?>(null) }
    var tracing by remember { mutableStateOf(false) }
    var traceResult by remember { mutableStateOf<RedirectTraceResult?>(null) }

    fun runInspect(text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return
        scanNotice = null
        inspection = QrLinkDetonatorEngine.inspect(trimmed)
        traceResult = null
    }

    fun startCameraScan() {
        scanNotice = null
        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
            .enableAutoZoom()
            .build()
        val scanner = GmsBarcodeScanning.getClient(context, options)
        scanner.startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.trim().orEmpty()
                if (raw.isNotEmpty()) {
                    input = raw
                    runInspect(raw)
                } else {
                    scanNotice = "No readable payload was inside that QR code."
                }
            }
            .addOnCanceledListener {
                scanNotice = null
            }
            .addOnFailureListener {
                scanNotice = "Downloading camera QR scanner from Google Play Services — try again in a few seconds, or paste the link below."
            }
    }

    // Prominent primary camera QR scan card (zero CAMERA permission via Play Services Code Scanner)
    GroupedContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Camera QR Scanner",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "Inspect QR codes before opening — no copy-paste needed.",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                CompactAction(label = "Scan QR Code", onClick = { startCameraScan() })
            }
            scanNotice?.let { msg ->
                Text(
                    text = msg,
                    color = SolWhaleColors.BadgeHighFg,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                )
            }
        }
    }

    // Compact secondary fallback for links from texts/emails
    Text(
        text = "Or paste a link",
        color = SolWhaleColors.TextMuted,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 4.dp),
    )

    OutlinedTextField(
        value = input,
        onValueChange = { input = it },
        singleLine = true,
        placeholder = {
            Text(
                "https://... or QR payload",
                color = SolWhaleColors.Placeholder,
                fontSize = 13.sp,
            )
        },
        trailingIcon = if (input.isNotEmpty()) {
            {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable {
                            input = ""
                            inspection = null
                            traceResult = null
                        }
                        .semantics { contentDescription = "Clear link input" },
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                }
            }
        } else null,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = DarkFieldColors(),
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolPillButton(
            label = "Paste",
            onClick = {
                val clip = clipboard.getText()?.text.orEmpty()
                if (clip.isNotBlank()) {
                    input = clip
                    runInspect(clip)
                }
            },
        )
        CompactAction(
            label = "Inspect",
            enabled = input.isNotBlank(),
            onClick = { runInspect(input) },
        )
    }

    inspection?.let { res ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = SolWhaleColors.GroupSurface,
            border = BorderStroke(1.dp, SolWhaleColors.GroupBorder),
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = res.payloadType.label,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    StatusPill(
                        label = when {
                            (res.payloadType == PayloadType.DANGEROUS_SCHEME) -> "Blocked"
                            res.warnings.isNotEmpty() -> "Caution"
                            else -> "Inspected"
                        },
                        tone = if (!(res.payloadType == PayloadType.DANGEROUS_SCHEME) && res.warnings.isEmpty()) StatusTone.GREEN else StatusTone.SLATE,
                    )
                }

                res.scheme?.let {
                    Text("Scheme: $it", color = SolWhaleColors.TextSecondary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                res.host?.let {
                    Text("Host: $it", color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                }
                res.path?.takeIf { it.isNotBlank() && it != "/" }?.let {
                    Text("Path: $it", color = SolWhaleColors.TextMuted, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                }

                if (res.warnings.isNotEmpty()) {
                    res.warnings.forEach { warn ->
                        Text(
                            text = "• $warn",
                            color = SolWhaleColors.BadgeHighFg,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                } else {
                    Text(
                        text = "No obvious link manipulation markers detected. Still confirm the domain before signing in or paying.",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }

                if (res.canTraceRedirects) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ToolPillButton(
                            label = if (tracing) "Tracing..." else "Preview redirects",
                            onClick = {
                                if (!tracing) {
                                    tracing = true
                                    scope.launch {
                                        val urlToTrace = if (res.raw.startsWith("https://", true)) res.raw else "https://${res.raw}"
                                        traceResult = QrLinkDetonatorEngine.traceRedirects(urlToTrace)
                                        tracing = false
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f),
                        )
                        ToolPillButton(
                            label = "Open link",
                            onClick = {
                                val target = if (res.raw.startsWith("http://", true) || res.raw.startsWith("https://", true)) {
                                    res.raw
                                } else {
                                    "https://${res.raw}"
                                }
                                onOpenExternal(target)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                traceResult?.let { tr ->
                    Text(
                        text = tr.finalHost?.let { "Final destination host: $it (${tr.hops.size} hop${if (tr.hops.size == 1) "" else "s"})" }
                            ?: (tr.error ?: "Could not preview redirects."),
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Share result",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                val summary = buildString {
                                    appendLine("SolWhale QR & Link Check")
                                    appendLine("Type: ${res.payloadType.label}")
                                    res.host?.let { appendLine("Host: $it") }
                                    res.warnings.take(4).forEach { appendLine("- $it") }
                                    appendLine("https://solwhalelabs.com/")
                                    append("@solwhalelabs")
                                }
                                onShare("QR & Link Check", summary)
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "Clear",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                inspection = null
                                traceResult = null
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
