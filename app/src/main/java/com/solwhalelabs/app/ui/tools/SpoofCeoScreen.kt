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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.spoof.SpoofDomainAnalyzer
import com.solwhalelabs.app.tools.spoof.SpoofDomainReport
import com.solwhalelabs.app.tools.spoof.SpoofRiskLevel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.launch

@Composable
fun SpoofCeoScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var domainInput by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedMsg by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<SpoofDomainReport?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Spoof-a-CEO Simulator", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Check fake-CEO & invoice spoof risk", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Passively inspects SPF, DKIM, and DMARC records on your domain to see whether an attacker could impersonate your CEO or send forged invoices. Never sends any email.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                OutlinedTextField(
                    shape = RoundedCornerShape(14.dp),
                    value = domainInput,
                    onValueChange = { domainInput = it; errorMsg = null },
                    label = { Text("Company or personal domain") },
                    placeholder = { Text("e.g. yourcompany.com") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Uri, imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                    colors = DarkFieldColors(),
                )
                if (errorMsg != null) Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                Button(
                    onClick = {
                        if (!hasShieldAccess) { onRequireShield("Spoof-a-CEO Simulator"); return@Button }
                        if (SpoofDomainAnalyzer.normaliseDomain(domainInput) == null) {
                            errorMsg = "Enter a valid domain name (e.g. company.com)."
                            return@Button
                        }
                        loading = true
                        errorMsg = null
                        copiedMsg = null
                        scope.launch {
                            val res = SpoofDomainAnalyzer.inspectDomain(domainInput)
                            loading = false
                            if (res == null) errorMsg = "Could not inspect DNS records right now." else report = res
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Check Spoof Risk", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            report?.let { r ->
                val accent = when (r.risk) {
                    SpoofRiskLevel.CRITICAL, SpoofRiskLevel.HIGH -> ToolsPalette.RiskCoral
                    SpoofRiskLevel.MEDIUM -> ToolsPalette.Amber
                    SpoofRiskLevel.LOW -> ToolsPalette.ProtectedEmerald
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Spoof Risk", color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                        Text(r.risk.label, color = accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(r.headline, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("SPF: ${r.spf.policy}", color = if (r.spf.strong) ToolsPalette.ProtectedEmerald else ToolsPalette.Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("DMARC: ${r.dmarc.policy}", color = if (r.dmarc.strong) ToolsPalette.ProtectedEmerald else ToolsPalette.RiskCoral, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    val dkimText = if (r.dkim.foundSelectors.isEmpty()) "No common selectors spotted" else "Selectors found: ${r.dkim.foundSelectors.joinToString(", ")}"
                    Text("DKIM: $dkimText", color = if (r.dkim.foundSelectors.isNotEmpty()) ToolsPalette.ProtectedEmerald else ToolsPalette.Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Fix steps", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    r.fixSteps.forEach { step ->
                        Text("• $step", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    Text(r.recommendedDmarcRecord, color = ToolsPalette.Blue, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    OutlinedButton(
                        onClick = {
                            onCopyText(r.recommendedDmarcRecord)
                            copiedMsg = "Recommended DMARC record copied."
                        },
                        modifier = Modifier.fillMaxWidth().height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Copy recommended DMARC TXT", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                    }
                    if (copiedMsg != null) Text(copiedMsg!!, color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
