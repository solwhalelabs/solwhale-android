package com.solwhalelabs.app.ui.tools

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.permspy.PermissionSpyAlert
import com.solwhalelabs.app.tools.permspy.PermissionSpyAnalyzer
import com.solwhalelabs.app.tools.permspy.SpyRiskLevel
import com.solwhalelabs.app.ui.SolWhaleColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppPermissionSpyScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var scannedCount by remember { mutableIntStateOf(0) }
    var checkedLabel by remember { mutableStateOf<String?>(null) }
    var alerts by remember { mutableStateOf<List<PermissionSpyAlert>>(emptyList()) }

    fun runScan() {
        if (scanning) return
        scope.launch {
            scanning = true
            val (found, total) = withContext(Dispatchers.Default) {
                val res = PermissionSpyAnalyzer.scanDevice(context)
                val count = runCatching { context.packageManager.getInstalledPackages(0).size }.getOrDefault(res.size)
                res to maxOf(count, res.size)
            }
            alerts = found
            scannedCount = total
            checkedLabel = "Scanned $total apps · just now"
            scanning = false
        }
    }

    LaunchedEffect(Unit) { runScan() }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "App Permission Spy", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = ::runScan,
                    enabled = !scanning,
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolWhaleColors.ButtonPrimaryBg,
                        contentColor = SolWhaleColors.ButtonPrimaryFg,
                    ),
                ) {
                    if (scanning) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = SolWhaleColors.ButtonPrimaryFg)
                    } else {
                        Text("Rescan apps", fontWeight = FontWeight.SemiBold)
                    }
                }
                OutlinedButton(
                    onClick = {
                        val opened = runCatching {
                            context.startActivity(
                                Intent("android.intent.action.REVIEW_PERMISSION_USAGE")
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }.isSuccess
                        if (!opened) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_PRIVACY_SETTINGS)
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        }
                    },
                    modifier = Modifier.height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Open Permission Manager", color = SolWhaleColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            checkedLabel?.let { lbl ->
                Text(lbl, color = Color(0xFF3DD6C0), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }

            if (!scanning && alerts.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                ) {
                    Text(
                        "No high-risk permission clusters found across $scannedCount visible apps.",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                    )
                }
            }

            alerts.forEach { alert ->
                val accent = when (alert.level) {
                    SpyRiskLevel.HIGH -> Color(0xFFFF5C7A)
                    SpyRiskLevel.MEDIUM -> Color(0xFFF0B35A)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(alert.appLabel, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(if (alert.level == SpyRiskLevel.HIGH) "High" else "Review", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(alert.reasons.joinToString(" · "), color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", alert.packageName, null)
                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    },
                                )
                            }
                        },
                        modifier = Modifier.height(40.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("App settings", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
