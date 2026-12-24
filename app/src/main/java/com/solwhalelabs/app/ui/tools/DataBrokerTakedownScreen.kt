package com.solwhalelabs.app.ui.tools

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.brokers.BrokerProfileState
import com.solwhalelabs.app.tools.brokers.DataBrokerCatalog
import com.solwhalelabs.app.tools.brokers.DataBrokerProfileStore
import com.solwhalelabs.app.ui.SolWhaleColors
import java.time.LocalDate

@Composable
fun DataBrokerTakedownScreen(
    onClose: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onCopyText: (String) -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { DataBrokerProfileStore(context) }
    val initial = remember { store.load() }
    var nameInput by remember { mutableStateOf(initial.fullName) }
    var emailInput by remember { mutableStateOf(initial.email) }
    var requestedDates by remember { mutableStateOf(initial.requestedDates) }
    var feedback by remember { mutableStateOf<String?>(null) }

    val brokers = remember { DataBrokerCatalog.brokers }
    val requestedCount = requestedDates.size

    fun persist(name: String = nameInput, email: String = emailInput, dates: Map<String, String> = requestedDates) {
        store.save(BrokerProfileState(fullName = name.trim(), email = email.trim(), requestedDates = dates))
    }

    fun removeFromAllBrokers() {
        val cleanName = nameInput.trim()
        val cleanEmail = emailInput.trim()
        if (cleanName.isBlank() || !cleanEmail.contains("@")) {
            feedback = "Enter your full name and email address first."
            return
        }
        val today = LocalDate.now().toString()
        val updated = brokers.associate { it.id to today }
        requestedDates = updated
        persist(cleanName, cleanEmail, updated)

        val bccList = brokers.mapNotNull { it.privacyEmail?.takeIf { e -> e.isNotBlank() } }.distinct().toTypedArray()
        val subject = "Formal Data Deletion & Opt-Out Request (GDPR Art. 17 / CCPA)"
        val body = buildString {
            appendLine("To the Data Protection & Privacy Team,")
            appendLine()
            appendLine("Under GDPR Article 17, UK GDPR, and CCPA/CPRA, I formally request the complete erasure and permanent suppression of all personal data you hold about me, and that you stop selling or sharing my records with third parties.")
            appendLine()
            appendLine("Full name: $cleanName")
            appendLine("Email address: $cleanEmail")
            appendLine()
            appendLine("Please confirm deletion in writing within the statutory deadline (30 days under GDPR / 45 days under CCPA).")
            appendLine()
            appendLine("Regards,")
            appendLine(cleanName)
        }

        val primaryTo = bccList.firstOrNull() ?: cleanEmail
        val remainingBcc = if (bccList.size > 1) bccList.drop(1).toTypedArray() else emptyArray()
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:${Uri.encode(primaryTo)}")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(primaryTo))
            if (remainingBcc.isNotEmpty()) putExtra(Intent.EXTRA_BCC, remainingBcc)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        val launched = runCatching { context.startActivity(emailIntent) }.isSuccess
        if (launched) {
            feedback = "Prepared removal email for all ${brokers.size} brokers and marked them Requested ($today)."
        } else {
            onCopyText(body)
            feedback = "No email app found — copied the deletion request and marked all ${brokers.size} brokers Requested ($today)."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        NativeToolTopBar(title = "Data-Broker Takedown", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSubtitle("Send one pre-filled legal deletion request to all major people-search brokers.")

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SolWhaleFilledInput(
                    value = nameInput,
                    onValueChange = {
                        nameInput = it
                        feedback = null
                        persist(name = it)
                    },
                    label = "Full name",
                    placeholder = "Your full name",
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next,
                )
                SolWhaleFilledInput(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        feedback = null
                        persist(email = it)
                    },
                    label = "Email address",
                    placeholder = "Email address",
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Done,
                    onImeAction = ::removeFromAllBrokers,
                )
                ToolPillButton(
                    label = "Remove my data from all brokers",
                    primary = true,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = ::removeFromAllBrokers,
                )
                if (feedback != null) {
                    Text(
                        feedback!!,
                        color = Color(0xFF3DD6C0),
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Brokers (${brokers.size})",
                    color = Color(0xFF8B92A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "$requestedCount of ${brokers.size} requested",
                    color = if (requestedCount == brokers.size) Color(0xFF3DD6C0) else Color(0xFF8B92A5),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                )
            }

            // Compact NordVPN-style grouped list — ZERO checkboxes, ZERO 3-button rows
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(SolWhaleColors.GroupSurface)
                    .border(1.dp, SolWhaleColors.GroupBorder, RoundedCornerShape(16.dp)),
            ) {
                brokers.forEachIndexed { idx, broker ->
                    val reqDate = requestedDates[broker.id]
                    val isRequested = reqDate != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenUrl(broker.optOutUrl) }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                broker.name,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                if (isRequested) "${broker.region} · Requested $reqDate" else broker.region,
                                color = SolWhaleColors.TextMuted,
                                fontSize = 12.sp,
                            )
                        }
                        LiveStatusPill(
                            label = if (isRequested) "Requested" else "Ready",
                            tone = if (isRequested) LiveCheckTone.OK else LiveCheckTone.IDLE,
                        )
                        Text("›", color = SolWhaleColors.Chevron, fontSize = 18.sp)
                    }
                    if (idx < brokers.lastIndex) {
                        HorizontalDivider(thickness = 1.dp, color = SolWhaleColors.RowDivider)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }
}
