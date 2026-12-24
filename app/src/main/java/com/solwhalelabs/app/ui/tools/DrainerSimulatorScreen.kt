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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.drainer.DrainerSimulatorEngine
import com.solwhalelabs.app.tools.drainer.SimulationEvaluation
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette

@Composable
fun DrainerSimulatorScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scenarios = DrainerSimulatorEngine.scenarios
    var index by remember { mutableIntStateOf(0) }
    var results by remember { mutableStateOf<Map<String, SimulationEvaluation>>(emptyMap()) }
    val current = scenarios[index]
    val eval = results[current.id]

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Wallet Drainer Simulator", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Scenario ${index + 1} of ${scenarios.size}", color = SolWhaleColors.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(DrainerSimulatorEngine.progressSummary(results), color = ToolsPalette.Blue, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Simulated wallet prompt · 100% offline", color = ToolsPalette.Amber, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(current.title, color = SolWhaleColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(current.promptSummary, color = SolWhaleColors.TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)

                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF0E1015))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Site: ${current.siteDomain}", color = ToolsPalette.Blue, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text("Action: ${current.actionLabel}", color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text("Spender / Recipient: ${current.spenderOrRecipient}", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    Text("Allowance / Amount: ${current.allowanceOrAmount}", color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("Network fee: ${current.estimatedFee}", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                }

                if (eval == null) {
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                if (!hasShieldAccess) {
                                    onRequireShield("Wallet Drainer Simulator")
                                    return@Button
                                }
                                results = results + (current.id to DrainerSimulatorEngine.evaluateChoice(current, userRejected = true))
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFB91C1C), contentColor = Color.White),
                        ) {
                            Text("Reject trap", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = {
                                if (!hasShieldAccess) {
                                    onRequireShield("Wallet Drainer Simulator")
                                    return@OutlinedButton
                                }
                                results = results + (current.id to DrainerSimulatorEngine.evaluateChoice(current, userRejected = false))
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("Approve", color = SolWhaleColors.TextPrimary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            if (eval != null) {
                val accent = if (eval.correct) ToolsPalette.ProtectedEmerald else ToolsPalette.RiskCoral
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = if (eval.correct) "Good call" else "Watch out — missed this one",
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(current.verdictHeadline, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    current.redFlags.forEach { flag ->
                        Text("• $flag", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                    Text("Takeaway: ${current.takeaway}", color = ToolsPalette.Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (index > 0) {
                            OutlinedButton(
                                onClick = { index -= 1 },
                                modifier = Modifier.weight(1f).height(44.dp),
                                shape = RoundedCornerShape(12.dp),
                            ) {
                                Text("Previous", color = SolWhaleColors.TextPrimary)
                            }
                        }
                        Button(
                            onClick = {
                                if (index < scenarios.lastIndex) {
                                    index += 1
                                } else {
                                    index = 0
                                    results = emptyMap()
                                }
                            },
                            modifier = Modifier.weight(1f).height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                        ) {
                            Text(if (index < scenarios.lastIndex) "Next scenario" else "Restart drill", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
