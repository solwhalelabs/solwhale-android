package com.solwhalelabs.app.ui.tools

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.platform.LocalContext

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.username.HandleStatus
import com.solwhalelabs.app.tools.username.PlatformCheckResult
import com.solwhalelabs.app.tools.username.UsernameHunterEngine
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.launch

@Composable
fun UsernameHunterScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onOpenExternal: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var handle by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<PlatformCheckResult>>(emptyList()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Username Ghost Hunter", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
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
                Text("Spot exposed or impersonated handles", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Checks 12 major platforms directly from your phone to see where a username appears. Zero searches are stored on our servers.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                OutlinedTextField(
                    shape = RoundedCornerShape(14.dp),
                    value = handle,
                    onValueChange = { handle = it; errorMsg = null },
                    label = { Text("Username or @handle") },
                    placeholder = { Text("e.g. solwhale") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = DarkFieldColors(),
                )
                if (errorMsg != null) Text(errorMsg!!, color = ToolsPalette.RiskCoral, fontSize = 12.sp)
                Button(
                    onClick = {
                        if (!hasShieldAccess) { onRequireShield("Username Ghost Hunter"); return@Button }
                        if (UsernameHunterEngine.normaliseHandle(handle) == null) {
                            errorMsg = "Enter a valid handle (2–32 letters, numbers, dots, underscores, or hyphens)."
                            return@Button
                        }
                        loading = true
                        errorMsg = null
                        scope.launch {
                            results = UsernameHunterEngine.hunt(handle)
                            loading = false
                        }
                    },
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Text("Check 12 platforms", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            if (results.isNotEmpty()) {
                val found = results.count { it.status == HandleStatus.FOUND }
                val notFound = results.count { it.status == HandleStatus.NOT_FOUND }
                val unconfirmed = results.count { it.status == HandleStatus.UNCONFIRMED }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Found: $found", color = ToolsPalette.RiskCoral, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Not found: $notFound", color = ToolsPalette.ProtectedEmerald, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("Unconfirmed: $unconfirmed", color = ToolsPalette.Amber, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }

                results.forEach { r ->
                    val accent = when (r.status) {
                        HandleStatus.FOUND -> ToolsPalette.RiskCoral
                        HandleStatus.NOT_FOUND -> ToolsPalette.ProtectedEmerald
                        HandleStatus.UNCONFIRMED -> ToolsPalette.Amber
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .clickable { onOpenExternal(r.url) }
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(r.platform, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(r.status.label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(r.detail, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
