package com.solwhalelabs.app.ui.tools

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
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
import com.solwhalelabs.app.tools.tripwire.MicCameraTripwireAnalyzer
import com.solwhalelabs.app.tools.tripwire.SensorAccessLevel
import com.solwhalelabs.app.tools.tripwire.SensorAppInput
import com.solwhalelabs.app.tools.tripwire.TripwireReport
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import androidx.compose.foundation.layout.size
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun MicCameraTripwireScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var checkedLabel by remember { mutableStateOf<String?>(null) }
    var report by remember { mutableStateOf<TripwireReport?>(null) }

    fun runTripwireCheck() {
        if (scanning) return
        scope.launch {
            scanning = true
            val (rep, total) = withContext(Dispatchers.Default) {
                val pm = context.packageManager
        val packages: List<PackageInfo> = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledPackages(PackageManager.GET_PERMISSIONS)
            }
        }.getOrDefault(emptyList())

        val inputs = packages.mapNotNull { pkg ->
            val appInfo = pkg.applicationInfo ?: return@mapNotNull null
            val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val req = pkg.requestedPermissions.orEmpty()
            val flags = pkg.requestedPermissionsFlags ?: IntArray(0)
            val granted = mutableSetOf<String>()
            val requested = mutableSetOf<String>()
            for (i in req.indices) {
                val p = req[i]
                requested.add(p)
                if (i < flags.size && (flags[i] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0) {
                    granted.add(p)
                }
            }
            val label = runCatching { pm.getApplicationLabel(appInfo).toString() }.getOrDefault(pkg.packageName)
            SensorAppInput(
                appName = label,
                packageName = pkg.packageName,
                grantedPermissions = granted,
                requestedPermissions = requested,
                isSystemApp = isSys,
            )
        }
                MicCameraTripwireAnalyzer.analyze(inputs) to packages.size
            }
            report = rep
            checkedLabel = "Scanned $total apps · just now"
            scanning = false
        }
    }

    LaunchedEffect(Unit) { runTripwireCheck() }

    fun openPrivacyDashboard() {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent("android.intent.action.REVIEW_PERMISSION_USAGE").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_PRIVACY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(primary) }.onFailure {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_PRIVACY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }
        }
    }

    fun openAppDetails(packageName: String) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Mic & Camera Tripwire", onClose = onClose)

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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "Microphone & camera access check",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Lists installed apps that hold microphone or camera access, highlights risky background combinations, and opens Android's live sensor Privacy Dashboard in one tap. SolWhale itself never requests camera or mic access.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        if (!hasShieldAccess) {
                            onRequireShield("Mic & Camera Tripwire")
                            return@Button
                        }
                        runTripwireCheck()
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                ) {
                    Text("Check installed apps", fontWeight = FontWeight.SemiBold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { openPrivacyDashboard() },
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Privacy Dashboard", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_PRIVACY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.weight(1f).height(42.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Sensor Toggles", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                    }
                }
            }

            report?.let { r ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(r.summary, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Mic + Cam: ${r.micAndCameraCount}", color = ToolsPalette.RiskCoral, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Mic only: ${r.micOnlyCount}", color = ToolsPalette.Amber, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("Cam only: ${r.cameraOnlyCount}", color = ToolsPalette.Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                r.entries.forEach { app ->
                    val accent = when (app.level) {
                        SensorAccessLevel.ELEVATED_COMBO -> ToolsPalette.RiskCoral
                        SensorAccessLevel.BOTH_MIC_CAM -> ToolsPalette.Amber
                        SensorAccessLevel.MIC_ONLY -> ToolsPalette.Blue
                        SensorAccessLevel.CAMERA_ONLY -> ToolsPalette.Teal
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = app.appName,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(app.level.label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(app.reason, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { openAppDetails(app.packageName) }) {
                                Text("Open App Settings", color = ToolsPalette.Blue, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
