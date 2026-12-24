package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.pwleak.PasswordLeakEngine
import com.solwhalelabs.app.tools.pwleak.PasswordLeakResult
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone
import kotlinx.coroutines.launch

@Composable
fun PasswordLeakToolScreen(
    onSetScreenshotBlock: (Boolean) -> Unit,
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    DisposableEffect(Unit) {
        onSetScreenshotBlock(true)
        onDispose { onSetScreenshotBlock(false) }
    }
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<PasswordLeakResult?>(null) }

    fun run() {
        if (password.isEmpty() || loading) return
        loading = true
        error = null
        result = null
        val pw = password
        scope.launch {
            runCatching { PasswordLeakEngine.check(pw) }
                .onSuccess { result = it }
                .onFailure { error = "Could not reach the leak list. Check your connection and try again." }
            loading = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(
            title = "Password Leak Check",
            onClose = onClose,
            onShare = result?.let { r ->
                { onShare("Password Leak Check", "Password Leak Check\n${r.headline}\nhttps://solwhalelabs.com/\n@solwhalelabs") }
            },
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "Only the first 5 characters of a one-way hash are sent, so the password itself never leaves your phone.",
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
            OutlinedTextField(
                value = password,
                onValueChange = { password = it; result = null; error = null },
                singleLine = true,
                placeholder = { Text("Enter a password", color = SolWhaleColors.Placeholder, fontSize = 14.sp) },
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    Text(
                        text = if (visible) "Hide" else "Show",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { visible = !visible }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                },
                shape = RoundedCornerShape(14.dp),
                colors = DarkFieldColors(),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                CompactAction("Check", enabled = password.isNotEmpty(), loading = loading, onClick = ::run)
            }
            error?.let { Text(it, color = SolWhaleColors.BadgeHighFg, fontSize = 13.sp) }
            result?.let { r ->
                GroupedContainer {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (r.leaked) "Found in leaks" else "Not found",
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            StatusPill(
                                if (r.leaked) PasswordLeakEngine.formatCount(r.count) + "\u00D7" else "No match",
                                if (r.leaked) StatusTone.SLATE else StatusTone.GREEN,
                            )
                        }
                        Text(r.headline, color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                    }
                }
                SectionLabel("What to do")
                GroupedContainer {
                    r.advice.forEachIndexed { i, a ->
                        if (i > 0) GroupDivider(inset = 18.dp)
                        Text(a, color = SolWhaleColors.TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}
