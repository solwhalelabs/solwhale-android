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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.leakxray.EmailLeakVerdict
import com.solwhalelabs.app.tools.leakxray.LeakXRayEngine
import com.solwhalelabs.app.tools.leakxray.PasswordLeakVerdict
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.launch

@Composable
fun LiveLeakXRayScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var tab by remember { mutableIntStateOf(0) } // 0 = Password, 1 = Email
    var passwordInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var pwVerdict by remember { mutableStateOf<PasswordLeakVerdict?>(null) }
    var emailVerdict by remember { mutableStateOf<EmailLeakVerdict?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Live Leak X-Ray", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Password Check", "Email Check").forEachIndexed { idx, label ->
                    val active = tab == idx
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) ToolsPalette.PrimaryBlue else Color(0xFF1B1D23))
                            .border(1.dp, if (active) ToolsPalette.PrimaryBlue else Color(0xFF2A2E3B), RoundedCornerShape(10.dp))
                            .clickable { tab = idx; errorMsg = null }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(label, color = Color.White, fontSize = 13.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            if (tab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Check a password without sending it", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Your password is hashed locally on this device and only the first 5 characters of the hash are queried. The password itself never leaves your phone.",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    OutlinedTextField(
                        shape = RoundedCornerShape(14.dp),
                        value = passwordInput,
                        onValueChange = { passwordInput = it; errorMsg = null },
                        label = { Text("Password to check") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password, imeAction = androidx.compose.ui.text.input.ImeAction.Done),
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth(),
                        colors = DarkFieldColors(),
                    )
                    if (errorMsg != null) Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                    Button(
                        onClick = {
                            if (!hasShieldAccess) { onRequireShield("Live Leak X-Ray"); return@Button }
                            if (passwordInput.isEmpty()) {
                                errorMsg = "Enter a password to check."
                                return@Button
                            }
                            loading = true
                            errorMsg = null
                            scope.launch {
                                val res = LeakXRayEngine.checkPassword(passwordInput)
                                loading = false
                                if (res == null) errorMsg = "Could not reach the breach list right now. Check your connection."
                                else pwVerdict = res
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else Text("Check password exposure", fontWeight = FontWeight.SemiBold)
                    }
                }

                pwVerdict?.let { v ->
                    val accent = if (v.exposed) ToolsPalette.RiskCoral else ToolsPalette.ProtectedEmerald
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(v.headline, color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        v.steps.forEach { s ->
                            Text("• $s", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Check email breach history", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "Looks up known data breaches for your email address directly from your phone. Nothing is stored on SolWhale servers.",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                    OutlinedTextField(
                        shape = RoundedCornerShape(14.dp),
                        value = emailInput,
                        onValueChange = { emailInput = it; errorMsg = null },
                        label = { Text("Email address") },
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Email, imeAction = androidx.compose.ui.text.input.ImeAction.Search),
                        placeholder = { Text("you@example.com") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = DarkFieldColors(),
                    )
                    if (errorMsg != null) Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                    Button(
                        onClick = {
                            if (!hasShieldAccess) { onRequireShield("Live Leak X-Ray"); return@Button }
                            if (!LeakXRayEngine.isValidEmail(emailInput)) {
                                errorMsg = "Enter a valid email address."
                                return@Button
                            }
                            loading = true
                            errorMsg = null
                            scope.launch {
                                emailVerdict = LeakXRayEngine.checkEmail(emailInput)
                                loading = false
                            }
                        },
                        enabled = !loading,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                    ) {
                        if (loading) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                        else Text("Check email breaches", fontWeight = FontWeight.SemiBold)
                    }
                }

                emailVerdict?.let { v ->
                    val accent = when {
                        !v.checkedOk -> ToolsPalette.Amber
                        v.breaches.isNotEmpty() -> ToolsPalette.RiskCoral
                        else -> ToolsPalette.ProtectedEmerald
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
                        Text(v.headline, color = accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        if (v.breaches.isNotEmpty()) {
                            Text("Breaches: ${v.breaches.take(12).joinToString(", ")}", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                        }
                        v.steps.forEach { s ->
                            Text("• $s", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
