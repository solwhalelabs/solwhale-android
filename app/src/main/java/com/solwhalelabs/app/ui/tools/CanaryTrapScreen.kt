package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.canary.CanaryTemplate
import com.solwhalelabs.app.tools.canary.CanaryTrapEngine
import com.solwhalelabs.app.tools.canary.CanaryTrapEntry
import com.solwhalelabs.app.tools.canary.CanaryTrapStore
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import java.util.UUID

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CanaryTrapScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { CanaryTrapStore(context) }
    var traps by remember { mutableStateOf(store.loadAll()) }
    var selectedTemplate by remember { mutableStateOf(CanaryTemplate.TAX_FOLDER) }
    var label by remember { mutableStateOf(CanaryTemplate.TAX_FOLDER.defaultTitle) }
    var customAlertUrl by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedNotice by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Canary Trap Link", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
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
                Text(
                    text = "Defensive decoy notes & links",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Create a harmless decoy note to plant inside your own cloud folder, notes app, or inbox. If an intruder opens the link, your alert endpoint warns you immediately. Saved encrypted on this device.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CanaryTemplate.entries.forEach { tpl ->
                        val active = tpl == selectedTemplate
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) ToolsPalette.PrimaryBlue else Color(0xFF1B1D23))
                                .border(1.dp, if (active) ToolsPalette.PrimaryBlue else Color(0xFF2A2E3B), RoundedCornerShape(10.dp))
                                .clickable {
                                    selectedTemplate = tpl
                                    label = tpl.defaultTitle
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = tpl.label,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it; errorMsg = null },
                    label = { Text("Canary label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ToolsPalette.PrimaryBlue,
                        unfocusedBorderColor = Color(0xFF262A35),
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                    ),
                )

                OutlinedTextField(
                    value = customAlertUrl,
                    onValueChange = { customAlertUrl = it; errorMsg = null },
                    label = { Text("Your HTTPS alert webhook URL (optional)") },
                    placeholder = { Text("https://hooks.example.com/canary") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ToolsPalette.PrimaryBlue,
                        unfocusedBorderColor = Color(0xFF262A35),
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                    ),
                )

                if (errorMsg != null) {
                    Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                }
                if (copiedNotice != null) {
                    Text(copiedNotice!!, color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)
                }

                Button(
                    onClick = {
                        if (!hasShieldAccess) {
                            onRequireShield("Canary Trap Link")
                            return@Button
                        }
                        if (label.isBlank()) {
                            errorMsg = "Give your canary trap a clear label."
                            return@Button
                        }
                        if (!CanaryTrapEngine.isValidCustomAlertUrl(customAlertUrl)) {
                            errorMsg = "Alert URL must start with https:// and contain no spaces."
                            return@Button
                        }
                        val tokenId = CanaryTrapEngine.generateTokenId()
                        val url = CanaryTrapEngine.buildTrapUrl(tokenId, customAlertUrl)
                        val body = CanaryTrapEngine.buildDecoyNote(label.trim(), selectedTemplate, url)
                        val entry = CanaryTrapEntry(
                            id = UUID.randomUUID().toString(),
                            label = label.trim(),
                            template = selectedTemplate,
                            tokenId = tokenId,
                            alertUrl = url,
                            decoyBody = body,
                        )
                        traps = store.add(entry)
                        copiedNotice = "Canary trap created and encrypted on this device."
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ToolsPalette.PrimaryBlue),
                ) {
                    Text("Create canary trap", fontWeight = FontWeight.SemiBold)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("How to plant it", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                CanaryTrapEngine.placementGuide(selectedTemplate).forEach { step ->
                    Text("• $step", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }

            if (traps.isEmpty()) {
                Text(
                    "No canary traps saved yet. Every trap stays encrypted locally on this device.",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                )
            } else {
                traps.forEach { trap ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(trap.label, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Token ID: ${trap.tokenId}", color = ToolsPalette.Blue, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Text(trap.alertUrl, color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = {
                                onCopyText(trap.decoyBody)
                                copiedNotice = "Decoy note copied."
                            }) {
                                Text("Copy note", color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)
                            }
                            TextButton(onClick = {
                                onCopyText(trap.alertUrl)
                                copiedNotice = "Canary link copied."
                            }) {
                                Text("Copy link", color = ToolsPalette.Blue, fontSize = 12.sp)
                            }
                            TextButton(onClick = { traps = store.delete(trap.id) }) {
                                Text("Delete", color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
