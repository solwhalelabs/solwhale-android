package com.solwhalelabs.app.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.provider.Settings
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.core.content.ContextCompat
import com.solwhalelabs.app.tools.eviltwin.EvilTwinAnalyzer
import com.solwhalelabs.app.tools.eviltwin.EvilTwinBaselineStore
import com.solwhalelabs.app.tools.eviltwin.EvilTwinReport
import com.solwhalelabs.app.tools.eviltwin.TrapSeverity
import com.solwhalelabs.app.tools.eviltwin.WifiObservation
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette

@Composable
fun EvilTwinWifiScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val baselineStore = remember(context) { EvilTwinBaselineStore(context) }
    var baselines by remember { mutableStateOf(baselineStore.loadAll()) }
    var report by remember { mutableStateOf<EvilTwinReport?>(null) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.NEARBY_WIFI_DEVICES, Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    fun runScan(permissionGranted: Boolean) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm == null) {
            statusNote = "Wi-Fi hardware is unavailable on this device."
            return
        }
        if (!wm.isWifiEnabled) {
            statusNote = "Wi-Fi is turned off. Turn on Wi-Fi to inspect nearby networks."
            return
        }
        val observations = mutableListOf<WifiObservation>()
        if (permissionGranted) {
            @Suppress("DEPRECATION")
            runCatching { wm.startScan() }
            val results = runCatching { wm.scanResults }.getOrDefault(emptyList())
            results.forEach { sr ->
                @Suppress("DEPRECATION")
                val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    sr.wifiSsid?.toString()?.trim('"').orEmpty()
                } else {
                    sr.SSID.orEmpty()
                }
                if (ssid.isNotBlank()) {
                    observations.add(
                        WifiObservation(
                            ssid = ssid,
                            apId = sr.BSSID.orEmpty(),
                            capabilities = sr.capabilities.orEmpty(),
                            rssi = sr.level,
                            frequencyMhz = sr.frequency,
                        ),
                    )
                }
            }
            statusNote = if (observations.isEmpty()) {
                "Android returned no nearby Wi-Fi list yet. Turn on Location if needed, or try again in a few seconds."
            } else {
                null
            }
        } else {
            @Suppress("DEPRECATION")
            val info = runCatching { wm.connectionInfo }.getOrNull()
            val ssid = info?.ssid?.trim('"').orEmpty()
            if (ssid.isNotBlank() && ssid != "<unknown ssid>") {
                observations.add(
                    WifiObservation(
                        ssid = ssid,
                        apId = info?.bssid.orEmpty(),
                        capabilities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            when (runCatching { info?.currentSecurityType }.getOrNull()) {
                                android.net.wifi.WifiInfo.SECURITY_TYPE_OPEN -> "OPEN"
                                android.net.wifi.WifiInfo.SECURITY_TYPE_WEP -> "WEP"
                                android.net.wifi.WifiInfo.SECURITY_TYPE_SAE -> "WPA3"
                                android.net.wifi.WifiInfo.SECURITY_TYPE_PSK -> "WPA2"
                                else -> "UNKNOWN"
                            }
                        } else {
                            "UNKNOWN"
                        },
                        rssi = info?.rssi ?: -60,
                    ),
                )
                statusNote = "Location permission was declined, so only your current Wi-Fi network could be checked."
            } else {
                statusNote = "Allow location / nearby Wi-Fi permission to inspect all nearby networks for duplicate-name traps."
            }
        }
        report = EvilTwinAnalyzer.analyze(observations, baselines)
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { res ->
        val ok = res[Manifest.permission.ACCESS_FINE_LOCATION] == true
        runScan(ok)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Evil-Twin Wi-Fi Trap", onClose = onClose)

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
                    text = "Spot fake Wi-Fi hotspots",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Checks nearby Wi-Fi names on-device for duplicate network names with missing passwords, sudden open-network downgrades, and lookalike bait hotspots.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = {
                            if (!hasShieldAccess) {
                                onRequireShield("Evil-Twin Wi-Fi Trap")
                                return@Button
                            }
                            val ok = requiredPerms.any {
                                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                            }
                            if (ok) runScan(true) else permLauncher.launch(requiredPerms)
                        },
                        modifier = Modifier.weight(1f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SolWhaleColors.ButtonPrimaryBg, contentColor = SolWhaleColors.ButtonPrimaryFg),
                    ) {
                        Text("Scan nearby Wi-Fi", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_WIFI_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Wi-Fi Settings", color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            }

            if (statusNote != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(statusNote!!, color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
                }
            }

            report?.let { r ->
                val summaryColor = when {
                    r.highCount > 0 -> ToolsPalette.RiskCoral
                    r.cautionCount > 0 -> ToolsPalette.Amber
                    else -> ToolsPalette.ProtectedEmerald
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, summaryColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(r.summary, color = summaryColor, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (r.alerts.any { it.encryption.isEncrypted }) {
                        OutlinedButton(
                            onClick = {
                                val trusted = r.alerts
                                    .filter { it.severity == TrapSeverity.LOW && it.encryption.isEncrypted }
                                    .associate { it.ssid to it.encryption }
                                baselineStore.saveBaseline(trusted)
                                baselines = baselineStore.loadAll()
                                statusNote = "Saved ${trusted.size} encrypted network${if (trusted.size == 1) "" else "s"} to your local baseline."
                            },
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Save encrypted networks as baseline (${baselines.size})", color = SolWhaleColors.TextPrimary, fontSize = 12.sp)
                        }
                    }
                }

                r.alerts.forEach { alert ->
                    val accent = when (alert.severity) {
                        TrapSeverity.HIGH -> ToolsPalette.RiskCoral
                        TrapSeverity.MEDIUM -> ToolsPalette.Amber
                        TrapSeverity.LOW -> ToolsPalette.ProtectedEmerald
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
                            Text(alert.ssid, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(alert.severity.label, color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(alert.headline, color = SolWhaleColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text(alert.detail, color = SolWhaleColors.TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
