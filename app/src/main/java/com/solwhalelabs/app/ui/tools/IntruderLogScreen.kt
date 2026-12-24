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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.intruder.IntruderAttemptType
import com.solwhalelabs.app.tools.intruder.IntruderLogStore
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import com.solwhalelabs.app.vault.VaultUnlockMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IntruderLogScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { IntruderLogStore(context) }
    var unlockMode by remember { mutableStateOf<VaultUnlockMode?>(null) }
    var entries by remember(unlockMode) {
        mutableStateOf(if (unlockMode == VaultUnlockMode.REAL) store.loadAll() else emptyList())
    }
    val fmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale.UK) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Fake-Vault Intruder Log", onClose = onClose)

        if (!hasShieldAccess) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Upgrade to Command to view encrypted logs of failed Vault PINs and Decoy Vault opens.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                )
                OutlinedButton(
                    onClick = { onRequireShield("Fake-Vault Intruder Log") },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("See plans", color = SolWhaleColors.TextPrimary)
                }
            }
            return
        }

        if (unlockMode == null) {
            VaultUnlockGate(
                title = "Unlock Intruder Log",
                subtitle = "Logs stay encrypted on this device with zero camera capture",
                onUnlocked = {},
                onUnlockedMode = { mode ->
                    unlockMode = mode
                    entries = if (mode == VaultUnlockMode.REAL) store.loadAll() else emptyList()
                },
            )
            return
        }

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
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Encrypted vault attempt log", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Records wrong PassGen Vault PINs and Duress PIN decoy opens locally on this device. Nothing is ever uploaded and the camera is never used.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
            }

            if (entries.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, ToolsPalette.ProtectedEmerald.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(16.dp),
                ) {
                    Text("No unauthorised attempts recorded.", color = ToolsPalette.ProtectedEmerald, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            } else {
                entries.forEach { entry ->
                    val accent = if (entry.attemptType == IntruderAttemptType.DECOY_OPEN) ToolsPalette.RiskCoral else ToolsPalette.Amber
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(entry.attemptType.label, color = accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(fmt.format(Date(entry.timestampMs)), color = SolWhaleColors.TextMuted, fontSize = 11.sp)
                        }
                        if (entry.decoyTriggered) {
                            Text("Decoy Vault was shown while real entries stayed hidden.", color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        } else if (entry.note.isNotBlank()) {
                            Text(entry.note, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        }
                    }
                }
                OutlinedButton(
                    onClick = {
                        store.clear()
                        entries = emptyList()
                    },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text("Clear log", color = ToolsPalette.RiskCoral, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
