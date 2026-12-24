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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.permspy.PermissionSpyAnalyzer
import com.solwhalelabs.app.tools.permspy.SpyRiskLevel
import com.solwhalelabs.app.ui.SolWhaleColors

@Composable
fun AppPermissionSpyScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    var alerts by remember { mutableStateOf(PermissionSpyAnalyzer.scanDevice(context)) }

    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "App Permission Spy", onClose = onClose)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                "Scans installed user apps on this device for high-risk spyware and stalkerware permission combinations (e.g. Microphone + Background Location, or SMS + Call Logs).",
                color = SolWhaleColors.TextSecondary,
                fontSize = 13.sp,
            )
            Button(
                onClick = { alerts = PermissionSpyAnalyzer.scanDevice(context) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
            ) {
                Text("Rescan installed apps", fontWeight = FontWeight.SemiBold)
            }

            if (alerts.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF1F382E), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                ) {
                    Text("No risky user-app permission combos detected.", color = Color(0xFF10B981), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Android may hide some apps from this check. You can review sensitive permissions in system Settings any time.", color = SolWhaleColors.TextMuted, fontSize = 12.sp)
                }
            } else {
                alerts.forEach { alert ->
                    val badgeColor = if (alert.level == SpyRiskLevel.HIGH) Color(0xFFFF5C7A) else Color(0xFFF59E0B)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(alert.appLabel, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text(alert.level.name, color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(alert.packageName, color = SolWhaleColors.TextMuted, fontSize = 11.sp)
                        Text("Matched: ${alert.matchedPermissions.joinToString(", ")}", color = Color(0xFF60A5FA), fontSize = 12.sp)
                        alert.reasons.forEach { r ->
                            Text("• $r", color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        }
                        OutlinedButton(
                            onClick = { PermissionSpyAnalyzer.openAppSettings(context, alert.packageName) },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Open App Settings", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
