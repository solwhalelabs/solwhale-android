package com.solwhalelabs.app.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.unshortener.LinkUnshortenerEngine
import com.solwhalelabs.app.tools.unshortener.UnshortenResult
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.launch

@Composable
fun LinkUnshortenerScreen(
    onOpenExternal: (String) -> Unit,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var urlInput by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<UnshortenResult?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Link Unshortener", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Reveal where bit.ly, t.co, or tinyurl links actually lead before opening them. Local network addresses are blocked and trackers are removed.",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
            )
            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it; errorMsg = null },
                label = { Text("Shortened link") },
                placeholder = { Text("https://t.co/...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFF3B82F6),
                    unfocusedBorderColor = Color(0xFF262A35),
                    focusedTextColor = SolWhaleColors.TextPrimary,
                    unfocusedTextColor = SolWhaleColors.TextPrimary,
                ),
            )
            Button(
                onClick = {
                    scope.launch {
                        loading = true
                        errorMsg = null
                        LinkUnshortenerEngine.expand(urlInput).onSuccess { result = it }
                            .onFailure { errorMsg = it.message ?: "Unable to expand link" }
                        loading = false
                    }
                },
                enabled = !loading && urlInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B82F6)),
            ) {
                if (loading) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.height(20.dp))
                else Text("Expand link", fontWeight = FontWeight.SemiBold)
            }
            if (errorMsg != null) Text(errorMsg!!, color = Color(0xFFFF5C7A), fontSize = 12.sp)

            result?.let { r ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Final destination host", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text(r.finalHost, color = Color(0xFF10B981), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(r.cleanedFinalUrl, color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                    if (r.strippedTrackers.isNotEmpty()) {
                        Text("Stripped trackers: ${r.strippedTrackers.joinToString(", ")}", color = Color(0xFF60A5FA), fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = { onOpenExternal(r.cleanedFinalUrl) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Open destination", color = SolWhaleColors.TextPrimary)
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
                    Text("Redirect chain (${r.hops.size} hops)", color = SolWhaleColors.TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    r.hops.forEach { hop ->
                        Text("${hop.index}. [${hop.statusCode}] ${hop.url}", color = SolWhaleColors.TextPrimary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
