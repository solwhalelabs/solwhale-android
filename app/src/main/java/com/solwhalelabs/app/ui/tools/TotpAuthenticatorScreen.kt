package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.totp.TotpAccount
import com.solwhalelabs.app.tools.totp.TotpEngine
import com.solwhalelabs.app.tools.totp.TotpVaultStore
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.delay
import java.util.UUID

@Composable
fun TotpAuthenticatorScreen(
    onCopySensitive: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember(context) { TotpVaultStore(context) }
    var unlocked by remember { mutableStateOf(false) }
    var accounts by remember(unlocked) { mutableStateOf(if (unlocked) store.loadAll() else emptyList()) }
    var epochSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }
    var uriOrSecret by remember { mutableStateOf("") }
    var issuerInput by remember { mutableStateOf("") }
    var accountInput by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var copiedId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(unlocked) {
        while (unlocked) {
            epochSec = System.currentTimeMillis() / 1000L
            delay(1000L)
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "2FA Authenticator", onClose = onClose)
        if (!unlocked) {
            VaultUnlockGate(
                title = "Unlock 2FA Authenticator",
                subtitle = "Offline RFC 6238 codes stored encrypted on this device",
                onUnlocked = {
                    unlocked = true
                    accounts = store.loadAll()
                },
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    "Paste an otpauth://totp/... URI or enter a Base32 secret manually. Secrets stay encrypted in Android Keystore.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                )
                OutlinedTextField(
                    value = uriOrSecret,
                    onValueChange = { uriOrSecret = it; errorMsg = null },
                    label = { Text("otpauth:// URI or Base32 secret") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF3B82F6),
                        unfocusedBorderColor = Color(0xFF262A35),
                        focusedTextColor = SolWhaleColors.TextPrimary,
                        unfocusedTextColor = SolWhaleColors.TextPrimary,
                    ),
                )
                if (!uriOrSecret.trim().startsWith("otpauth://", ignoreCase = true)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = issuerInput,
                            onValueChange = { issuerInput = it },
                            label = { Text("Service") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF3B82F6),
                                unfocusedBorderColor = Color(0xFF262A35),
                                focusedTextColor = SolWhaleColors.TextPrimary,
                                unfocusedTextColor = SolWhaleColors.TextPrimary,
                            ),
                        )
                        OutlinedTextField(
                            value = accountInput,
                            onValueChange = { accountInput = it },
                            label = { Text("Account") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFF3B82F6),
                                unfocusedBorderColor = Color(0xFF262A35),
                                focusedTextColor = SolWhaleColors.TextPrimary,
                                unfocusedTextColor = SolWhaleColors.TextPrimary,
                            ),
                        )
                    }
                }
                if (errorMsg != null) {
                    Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        val raw = uriOrSecret.trim()
                        val parsed = if (raw.startsWith("otpauth://", ignoreCase = true)) {
                            TotpEngine.parseOtpAuthUri(raw)
                        } else {
                            if (TotpEngine.decodeBase32(raw) == null) null
                            else TotpAccount(
                                id = UUID.randomUUID().toString(),
                                issuer = issuerInput.trim().ifBlank { "Account" },
                                accountName = accountInput.trim().ifBlank { "2FA" },
                                secretBase32 = raw.uppercase().replace(" ", ""),
                            )
                        }
                        if (parsed == null) {
                            errorMsg = "Invalid otpauth:// URI or Base32 secret"
                        } else {
                            accounts = store.add(parsed)
                            uriOrSecret = ""
                            issuerInput = ""
                            accountInput = ""
                            errorMsg = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
                ) {
                    Text("Add 2FA account", fontWeight = FontWeight.SemiBold)
                }

                if (accounts.isEmpty()) {
                    Text("No 2FA accounts saved yet.", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
                } else {
                    accounts.forEach { acc ->
                        val code = TotpEngine.generateCode(acc.secretBase32, epochSec, acc.periodSec, acc.digits, acc.algorithm) ?: "------"
                        val rem = TotpEngine.remainingSeconds(epochSec, acc.periodSec)
                        val frac = rem.toFloat() / acc.periodSec.toFloat()
                        val formatted = if (code.length == 6) code.substring(0, 3) + " " + code.substring(3) else code
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF141519))
                                .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                                .clickable {
                                    onCopySensitive(code)
                                    copiedId = acc.id
                                }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${acc.issuer} · ${acc.accountName}", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                                Spacer(Modifier.height(4.dp))
                                Text(formatted, color = Color(0xFFF3F4F6), fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                                Text(if (copiedId == acc.id) "Copied to clipboard" else "Tap to copy", color = if (copiedId == acc.id) Color(0xFF10B981) else SolWhaleColors.TextMuted, fontSize = 11.sp)
                            }
                            Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val s = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(Color(0xFF232630), 0f, 360f, false, style = s)
                                    drawArc(if (rem <= 5) Color(0xFFFF5C7A) else Color(0xFF3B82F6), -90f, 360f * frac, false, style = s)
                                }
                                Text("${rem}s", color = SolWhaleColors.TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            TextButton(onClick = { accounts = store.delete(acc.id) }) {
                                Text("Remove", color = Color(0xFFFF5C7A), fontSize = 11.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
