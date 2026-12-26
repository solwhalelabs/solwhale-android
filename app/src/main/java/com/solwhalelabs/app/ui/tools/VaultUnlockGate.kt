package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Context
import android.content.ContextWrapper
import androidx.fragment.app.FragmentActivity
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.vault.PinHasher
import com.solwhalelabs.app.vault.VaultLockManager
import com.solwhalelabs.app.tools.intruder.IntruderAttemptType
import com.solwhalelabs.app.tools.intruder.IntruderLogStore
import com.solwhalelabs.app.vault.VaultUnlockMode

@Composable
fun VaultUnlockGate(
    title: String,
    subtitle: String,
    onUnlocked: () -> Unit,
    onUnlockedMode: ((VaultUnlockMode) -> Unit)? = null,
    embeddedInScroll: Boolean = false,
) {
    val context = LocalContext.current
    SecureScreenEffect()
    val lockManager = remember(context) { VaultLockManager(context) }
    var hasPin by remember { mutableStateOf(lockManager.hasPin()) }
    val canBiometric = remember(context) { VaultLockManager.canUseBiometrics(context) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    var verifying by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(20.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF141519))
            .border(1.dp, Color(0xFF232630), RoundedCornerShape(18.dp))
            .then(if (embeddedInScroll) Modifier else Modifier.verticalScroll(rememberScrollState()).imePadding())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF1A2438)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Lock, contentDescription = null, tint = Color(0xFF60A5FA), modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text(title, color = SolWhaleColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))

        val hostActivity = remember(context) { context.findFragmentActivity() }
        if (hasPin && canBiometric && hostActivity != null) {
            Button(
                onClick = {
                    errorMsg = null
                    VaultLockManager.promptBiometric(
                        activity = hostActivity,
                        title = title,
                        subtitle = "Unlock your encrypted data",
                        onSuccess = {
                            onUnlockedMode?.invoke(VaultUnlockMode.REAL)
                            onUnlocked()
                        },
                        onError = { errorMsg = it },
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.size(8.dp))
                Text("Unlock with biometrics", fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = pinInput,
            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pinInput = it; errorMsg = null } },
            label = { Text(if (hasPin) "6-digit Vault PIN" else "Create a 6-digit Vault PIN") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            modifier = Modifier.fillMaxWidth(),
            colors = DarkFieldColors(),
        )

        if (!hasPin) {
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = pinConfirm,
                onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) { pinConfirm = it; errorMsg = null } },
                label = { Text("Confirm 6-digit PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.fillMaxWidth(),
                colors = DarkFieldColors(),
            )
        }

        if (errorMsg != null) {
            Spacer(Modifier.height(8.dp))
            Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)
        }

        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = {
                if (!hasPin) {
                    if (!PinHasher.isValidPin(pinInput)) {
                        errorMsg = "Enter a 6-digit PIN"
                    } else if (pinInput != pinConfirm) {
                        errorMsg = "PINs do not match"
                    } else {
                        lockManager.setPin(pinInput)
                        hasPin = true
                        onUnlockedMode?.invoke(VaultUnlockMode.REAL)
                        onUnlocked()
                    }
                } else {
                    val mode = lockManager.unlockWithPin(pinInput)
                    if (mode != null) {
                        if (mode == VaultUnlockMode.DECOY) {
                            runCatching { IntruderLogStore(context).record(IntruderAttemptType.DECOY_OPEN, "Duress PIN entered") }
                        }
                        onUnlockedMode?.invoke(mode)
                        onUnlocked()
                    } else {
                        runCatching { IntruderLogStore(context).record(IntruderAttemptType.WRONG_PIN, "Incorrect 6-digit PIN attempt") }
                        errorMsg = "Incorrect PIN"
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(if (hasPin) "Unlock with PIN" else "Set PIN & unlock", color = Color(0xFFF3F4F6))
        }

        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Encrypted on this device", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text("Unlocked with fingerprint or PIN · Never synced to servers", color = SolWhaleColors.TextMuted, fontSize = 11.sp)
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
