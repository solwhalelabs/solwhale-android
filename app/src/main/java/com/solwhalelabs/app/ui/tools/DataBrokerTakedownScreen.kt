package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.brokers.DataBrokerCatalog
import com.solwhalelabs.app.tools.brokers.DataBrokerChecklistStore
import com.solwhalelabs.app.tools.brokers.ErasureRegime
import com.solwhalelabs.app.ui.SolWhaleColors

@Composable
fun DataBrokerTakedownScreen(
    onOpenExternal: (String) -> Unit,
    onCopyText: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val checklist = remember(context) { DataBrokerChecklistStore(context) }
    var completed by remember { mutableStateOf(checklist.completedIds()) }
    var regime by remember { mutableStateOf(ErasureRegime.UK_GDPR) }
    var nameInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var cityInput by remember { mutableStateOf("") }
    var copiedNote by remember { mutableStateOf<String?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Data-Broker Takedown", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Remove your name, address, and phone number from major people-search brokers. Progress stays strictly on this device (${completed.size}/${DataBrokerCatalog.brokers.size} completed).",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Article 17 Right to Erasure generator", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErasureRegime.entries.forEach { r ->
                        val active = r == regime
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) Color(0xFF1A2438) else Color(0xFF181A20))
                                .border(1.dp, if (active) Color(0xFF3B82F6) else Color(0xFF262A35), RoundedCornerShape(10.dp))
                                .clickable { regime = r }
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(r.label, color = if (active) Color(0xFF60A5FA) else SolWhaleColors.TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                OutlinedTextField(
                    value = nameInput, onValueChange = { nameInput = it }, label = { Text("Your name (local only)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF3B82F6), unfocusedBorderColor = Color(0xFF262A35), focusedTextColor = SolWhaleColors.TextPrimary, unfocusedTextColor = SolWhaleColors.TextPrimary),
                )
                OutlinedTextField(
                    value = emailInput, onValueChange = { emailInput = it }, label = { Text("Your email (local only)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF3B82F6), unfocusedBorderColor = Color(0xFF262A35), focusedTextColor = SolWhaleColors.TextPrimary, unfocusedTextColor = SolWhaleColors.TextPrimary),
                )
                OutlinedTextField(
                    value = cityInput, onValueChange = { cityInput = it }, label = { Text("City or postcode (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Color(0xFF3B82F6), unfocusedBorderColor = Color(0xFF262A35), focusedTextColor = SolWhaleColors.TextPrimary, unfocusedTextColor = SolWhaleColors.TextPrimary),
                )
                if (copiedNote != null) {
                    Text(copiedNote!!, color = Color(0xFF10B981), fontSize = 12.sp)
                }
            }

            DataBrokerCatalog.brokers.forEach { broker ->
                val done = broker.id in completed
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, if (done) Color(0xFF1F382E) else Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = done,
                            onCheckedChange = { completed = checklist.toggle(broker.id) },
                            colors = CheckboxDefaults.colors(checkedColor = Color(0xFF10B981)),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${broker.name} · ${broker.region}", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(broker.summary, color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onOpenExternal(broker.optOutUrl) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Opt-out page", color = SolWhaleColors.TextPrimary, fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                val (subj, body) = DataBrokerCatalog.buildErasureTemplate(regime, broker.name, nameInput, emailInput, cityInput)
                                onCopyText("$subj\n\n$body")
                                copiedNote = "Copied ${regime.label} notice for ${broker.name} (${broker.privacyEmail})"
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Copy GDPR text", color = Color(0xFF60A5FA), fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = {
                                val (subj, body) = DataBrokerCatalog.buildErasureTemplate(regime, broker.name, nameInput, emailInput, cityInput)
                                onShare(subj, "To: ${broker.privacyEmail}\n\n$body")
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                        ) { Text("Email", color = SolWhaleColors.TextPrimary, fontSize = 12.sp) }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
