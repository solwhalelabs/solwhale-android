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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.scam.IndicatorLevel
import com.solwhalelabs.app.tools.scam.ScamScanResult
import com.solwhalelabs.app.tools.scam.ScamScannerEngine
import com.solwhalelabs.app.tools.scam.ScamVerdict
import com.solwhalelabs.app.ui.SolWhaleColors

@Composable
fun ScamScannerToolScreen(
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val clipboard = LocalClipboardManager.current
    var input by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<ScamScanResult?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(
            title = "Scam Text & Link Scanner",
            onClose = onClose,
            onShare = result?.let { res ->
                { onShare("Scam Text & Link Scanner", res.shareSummary()) }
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
                text = "Paste any suspicious SMS, WhatsApp message, email or link. Analysed 100% on-device with zero network calls.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                minLines = 4,
                maxLines = 8,
                placeholder = {
                    Text(
                        "Paste suspicious message or link here...",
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
                    label = "Analyse",
                    primary = true,
                    enabled = input.isNotBlank(),
                    modifier = Modifier.weight(1f),
                    onClick = { result = ScamScannerEngine.analyse(input) },
                )
                ToolPillButton(
                    label = "Paste",
                    primary = false,
                    onClick = {
                        val pasted = clipboard.getText()?.text.orEmpty()
                        if (pasted.isNotBlank()) {
                            input = pasted
                            result = ScamScannerEngine.analyse(pasted)
                        }
                    },
                )
                ToolPillButton(
                    label = "Clear",
                    primary = false,
                    onClick = {
                        input = ""
                        result = null
                    },
                )
            }

            result?.let { res ->
                val (bg, fg) = when (res.verdict) {
                    ScamVerdict.HIGH_RISK -> SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
                    ScamVerdict.SUSPICIOUS -> SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
                    ScamVerdict.NO_COMMON_RED_FLAGS -> SolWhaleColors.BadgeClearBg to SolWhaleColors.BadgeClearFg
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = SolWhaleColors.SurfaceLow,
                    border = BorderStroke(1.dp, SolWhaleColors.Hairline),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Verdict",
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            ToolBadge(res.verdict.label, bg, fg)
                        }
                        Text(
                            text = res.headline,
                            color = SolWhaleColors.TextPrimary,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            fontWeight = FontWeight.Medium,
                        )

                        if (res.indicators.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                res.indicators.forEach { ind ->
                                    val (ib, ifg) = if (ind.level == IndicatorLevel.HIGH) {
                                        SolWhaleColors.BadgeCriticalBg to SolWhaleColors.BadgeCriticalFg
                                    } else {
                                        SolWhaleColors.BadgeHighBg to SolWhaleColors.BadgeHighFg
                                    }
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(SolWhaleColors.Canvas)
                                            .border(1.dp, SolWhaleColors.Hairline, RoundedCornerShape(12.dp))
                                            .padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = ind.title,
                                                color = SolWhaleColors.TextPrimary,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.weight(1f),
                                            )
                                            ToolBadge(ind.level.label, ib, ifg)
                                        }
                                        Text(
                                            text = ind.detail,
                                            color = SolWhaleColors.TextMuted,
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                        )
                                    }
                                }
                            }
                        }

                        ToolPillButton(
                            label = "Share warning",
                            primary = false,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onShare("Scam Text & Link Scanner", res.shareSummary()) },
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
