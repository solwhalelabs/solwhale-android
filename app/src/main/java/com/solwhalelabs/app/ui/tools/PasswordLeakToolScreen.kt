package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.pwleak.PasswordLeakEngine
import com.solwhalelabs.app.tools.pwleak.PasswordLeakResult
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.launch

@Composable
fun PasswordLeakToolScreen(
    onSetScreenshotBlock: (Boolean) -> Unit,
    onShare: (String, String) -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Password Leak Check", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            PasswordLeakContent(onSetScreenshotBlock = onSetScreenshotBlock, onShare = onShare)
        }
    }
}

@Composable
fun PasswordLeakContent(
    onSetScreenshotBlock: (Boolean) -> Unit,
    onShare: (String, String) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<PasswordLeakResult?>(null) }

    DisposableEffect(Unit) {
        onSetScreenshotBlock(true)
        onDispose {
            password = ""
            onSetScreenshotBlock(false)
        }
    }

    fun runCheck() {
        if (password.isEmpty() || loading) return
        loading = true
        error = null
        result = null
        val candidate = password
        scope.launch {
            runCatching { PasswordLeakEngine.check(candidate) }
                .onSuccess { result = it }
                .onFailure { error = "Could not reach the breach list. Check your connection and try again." }
            loading = false
        }
    }

    Text(
        text = "Your password never leaves your phone. Only the first 5 characters of a one-way hash are sent over HTTPS.",
        color = SolWhaleColors.TextMuted,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )

    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        placeholder = { Text("Enter password to check", color = SolWhaleColors.Placeholder, fontSize = 14.sp) },
        trailingIcon = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 6.dp)) {
                if (password.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable {
                                password = ""
                                result = null
                                error = null
                            }
                            .semantics { contentDescription = "Clear password input" },
                        contentAlignment = Alignment.Center,
                    ) {
                        LineIcon(Glyph.CLOSE, SolWhaleColors.TextMuted, size = 14.dp)
                    }
                }
                Text(
                    text = if (visible) "Hide" else "Show",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { visible = !visible }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = DarkFieldColors(),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onSearch = { runCheck() }),
    )

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        CompactAction(label = "Check password", enabled = password.isNotEmpty() && !loading, loading = loading, onClick = { runCheck() })
    }

    error?.let {
        Text(it, color = SolWhaleColors.BadgeHighFg, fontSize = 13.sp, lineHeight = 18.sp)
    }

    result?.let { res ->
        GroupedContainer {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (res.leaked) "Leaked" else "Not found",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    ResultLevelPill(
                        label = if (res.leaked) "${PasswordLeakEngine.formatCount(res.count)} leaks" else "Clear",
                        high = res.leaked,
                        caution = false,
                    )
                }
                Text(res.headline, color = SolWhaleColors.TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                res.advice.forEach { tip ->
                    Text("• $tip", color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Share result",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable {
                                onShare("Password Leak Check", "Password Leak Check\n${res.headline}\nhttps://solwhalelabs.com/\n@solwhalelabs")
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "Clear",
                        color = SolWhaleColors.TextMuted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { result = null }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(8.dp))
}
