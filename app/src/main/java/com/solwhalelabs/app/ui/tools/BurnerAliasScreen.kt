package com.solwhalelabs.app.ui.tools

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.burner.AliasMode
import com.solwhalelabs.app.tools.burner.AliasStatus
import com.solwhalelabs.app.tools.burner.BurnerAliasEngine
import com.solwhalelabs.app.tools.burner.BurnerAliasEntry
import com.solwhalelabs.app.tools.burner.BurnerAliasStore
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import java.util.UUID

@Composable
fun BurnerAliasScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { BurnerAliasStore(context) }
    var entries by remember { mutableStateOf(store.loadAll()) }
    var mode by remember { mutableStateOf(AliasMode.PLUS_TAG) }
    var baseInput by remember { mutableStateOf("") }
    var serviceName by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Burner Email Aliases", onClose = onClose)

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
                    text = "Track who leaks your email",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Generate a unique tagged address for each website and keep an encrypted log on this device. If spam arrives, you immediately know which service shared it.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AliasMode.entries.forEach { m ->
                        val active = m == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) ToolsPalette.PrimaryBlue else Color(0xFF1B1D23))
                                .border(1.dp, if (active) ToolsPalette.PrimaryBlue else Color(0xFF2A2E3B), RoundedCornerShape(10.dp))
                                .clickable { mode = m; errorMsg = null }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(m.label, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                }

                OutlinedTextField(
                    value = baseInput,
                    onValueChange = { baseInput = it; errorMsg = null },
                    label = { Text(if (mode == AliasMode.PLUS_TAG) "Your email address" else "Your catch-all domain") },
                    placeholder = { Text(if (mode == AliasMode.PLUS_TAG) "name@example.com" else "mail.yourdomain.com") },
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
                    value = serviceName,
                    onValueChange = { serviceName = it; errorMsg = null },
                    label = { Text("Website or service name") },
                    placeholder = { Text("e.g. Airline, Shop, Newsletter") },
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
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ToolsPalette.PrimaryBlue,
                        unfocusedBorderColor = Color(0xFF262A35),
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                    ),
                )

                if (errorMsg != null) Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                if (notice != null) Text(notice!!, color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)

                Button(
                    onClick = {
                        if (!hasShieldAccess) {
                            onRequireShield("Burner Email Aliases")
                            return@Button
                        }
                        if (serviceName.isBlank()) {
                            errorMsg = "Enter the website or service name."
                            return@Button
                        }
                        val alias = if (mode == AliasMode.PLUS_TAG) {
                            BurnerAliasEngine.generatePlusAlias(baseInput, serviceName)
                        } else {
                            BurnerAliasEngine.generateCustomDomainAlias(baseInput, serviceName)
                        }
                        if (alias == null) {
                            errorMsg = if (mode == AliasMode.PLUS_TAG) "Enter a valid email address." else "Enter a valid domain name."
                            return@Button
                        }
                        entries = store.add(
                            BurnerAliasEntry(
                                id = UUID.randomUUID().toString(),
                                serviceName = serviceName.trim(),
                                alias = alias,
                                mode = mode,
                                note = note.trim(),
                            ),
                        )
                        onCopyText(alias)
                        serviceName = ""
                        note = ""
                        notice = "Alias created, saved encrypted on this device, and copied."
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ToolsPalette.PrimaryBlue),
                ) {
                    Text("Generate & copy alias", fontWeight = FontWeight.SemiBold)
                }
            }

            if (entries.isEmpty()) {
                Text("No aliases saved yet. Everything stays encrypted locally on this device.", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
            } else {
                entries.forEach { item ->
                    val statusColor = when (item.status) {
                        AliasStatus.ACTIVE -> ToolsPalette.ProtectedEmerald
                        AliasStatus.LEAKED -> ToolsPalette.RiskCoral
                        AliasStatus.RETIRED -> SolWhaleColors.TextMuted
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, statusColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(item.serviceName, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(item.status.label, color = statusColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(item.alias, color = ToolsPalette.Blue, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                        if (item.note.isNotBlank()) Text(item.note, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TextButton(onClick = { onCopyText(item.alias); notice = "Copied ${item.alias}" }) {
                                Text("Copy", color = ToolsPalette.ProtectedEmerald, fontSize = 12.sp)
                            }
                            if (item.status != AliasStatus.LEAKED) {
                                TextButton(onClick = { entries = store.updateStatus(item.id, AliasStatus.LEAKED) }) {
                                    Text("Mark as leaked", color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                                }
                            } else {
                                TextButton(onClick = { entries = store.updateStatus(item.id, AliasStatus.RETIRED) }) {
                                    Text("Retire", color = ToolsPalette.Amber, fontSize = 12.sp)
                                }
                            }
                            TextButton(onClick = { entries = store.delete(item.id) }) {
                                Text("Delete", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
