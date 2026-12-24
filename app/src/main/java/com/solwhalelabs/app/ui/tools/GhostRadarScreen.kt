package com.solwhalelabs.app.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.content.Intent
import android.location.LocationManager
import android.net.wifi.WifiManager
import android.provider.Settings
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.solwhalelabs.app.tools.ghostradar.GhostRadarEngine
import com.solwhalelabs.app.tools.ghostradar.RadarCategory
import com.solwhalelabs.app.tools.ghostradar.RadarRisk
import com.solwhalelabs.app.tools.ghostradar.RadarTarget
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GhostRadarScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var selectedCategory by remember { mutableStateOf(RadarCategory.ALL) }
    var targets by remember { mutableStateOf<List<RadarTarget>>(emptyList()) }
    var activeBleCb by remember { mutableStateOf<ScanCallback?>(null) }
    var timerJob by remember { mutableStateOf<Job?>(null) }
    var macInput by remember { mutableStateOf("") }
    var macLookupResult by remember { mutableStateOf<String?>(null) }

    val perms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.NEARBY_WIFI_DEVICES,
                Manifest.permission.ACCESS_FINE_LOCATION,
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.ACCESS_FINE_LOCATION)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopRadar() {
        timerJob?.cancel()
        timerJob = null
        val cb = activeBleCb
        activeBleCb = null
        if (cb != null) {
            runCatching {
                val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                bm?.adapter?.bluetoothLeScanner?.stopScan(cb)
            }
        }
        scanning = false
    }

    @SuppressLint("MissingPermission")
    fun startRadarNow() {
        stopRadar()
        val found = linkedMapOf<String, RadarTarget>()
        hasScanned = true
        scanning = true
        statusText = "Sweeping nearby Wi-Fi and Bluetooth anomalies for 12 seconds…"

        // 1. Local Wi-Fi scan
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        if (wm != null && wm.isWifiEnabled) {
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
                val t = GhostRadarEngine.classifyWifi(ssid, sr.BSSID.orEmpty(), sr.level, sr.capabilities.orEmpty())
                if (t != null) found[t.id] = t
            }
            targets = GhostRadarEngine.sortTargets(found.values)
        }

        // 2. Local BLE scan
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val scanner = bm?.adapter?.takeIf { it.isEnabled }?.bluetoothLeScanner
        if (scanner != null) {
            val mainHandler = Handler(Looper.getMainLooper())
            val cb = object : ScanCallback() {
                private fun handleResult(result: ScanResult) {
                    try {
                        val record = result.scanRecord ?: return
                        val uuids = record.serviceUuids?.map { it.uuid.toString() }.orEmpty()
                        val mfg = record.manufacturerSpecificData
                        val safeName = record.deviceName
                        val safeMac = runCatching { result.device?.address }.getOrNull().orEmpty()
                        var matched: RadarTarget? = null
                        if (mfg != null && mfg.size() > 0) {
                            for (i in 0 until mfg.size()) {
                                val id = mfg.keyAt(i)
                                val hex = StalkerTrackerClassifier.bytesToHex(mfg.valueAt(i))
                                matched = GhostRadarEngine.classifyBle(
                                    name = safeName,
                                    mac = safeMac,
                                    manufacturerId = id,
                                    payloadHex = hex,
                                    serviceUuids = uuids,
                                    rssi = result.rssi,
                                )
                                if (matched != null) break
                            }
                        }
                        if (matched == null) {
                            matched = GhostRadarEngine.classifyBle(
                                name = safeName,
                                mac = safeMac,
                                manufacturerId = null,
                                payloadHex = null,
                                serviceUuids = uuids,
                                rssi = result.rssi,
                            )
                        }
                        if (matched != null) {
                            val hit = matched
                            mainHandler.post {
                                found[hit.id] = hit
                                targets = GhostRadarEngine.sortTargets(found.values)
                            }
                        }
                    } catch (_: Throwable) {}
                }

                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handleResult(result)
                }

                override fun onBatchScanResults(results: MutableList<ScanResult>) {
                    try { results.forEach { handleResult(it) } } catch (_: Throwable) {}
                }

                override fun onScanFailed(errorCode: Int) {
                    try {
                        mainHandler.post {
                            scanning = false
                            statusText = "Bluetooth scan could not start. Check Bluetooth is on and try again."
                        }
                    } catch (_: Throwable) {}
                }
            }
            activeBleCb = cb
            try {
                scanner.startScan(null, ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(), cb)
            } catch (_: Throwable) {
                scanning = false
                statusText = "Bluetooth scan permission is needed for live radar."
            }
        }

        timerJob = scope.launch {
            delay(12_000L)
            stopRadar()
            statusText = if (targets.isEmpty()) {
                "Radar sweep complete. No hidden Wi-Fi hotspots, camera prefixes, or tracker beacons spotted."
            } else {
                "Radar sweep complete. Spotted ${targets.size} item${if (targets.size == 1) "" else "s"} nearby."
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { res ->
        if (res.values.any { it }) {
            startRadarNow()
        } else {
            statusText = "Radio permissions were declined. You can still use the offline hardware prefix lookup below."
        }
    }

    DisposableEffect(Unit) { onDispose { stopRadar() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Ghost Radar", onClose = onClose)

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
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Unified Wi-Fi & Bluetooth radar", color = SolWhaleColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "Sweeps locally for unnamed Wi-Fi access points, common hidden-camera and IoT hardware prefixes, and nearby tracker beacons. Nothing leaves your phone.",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                )
                Button(
                    onClick = {
                        if (!hasShieldAccess) {
                            onRequireShield("Ghost Radar")
                            return@Button
                        }
                        if (scanning) {
                            stopRadar()
                            statusText = "Radar sweep stopped."
                        } else {
                            val anyGranted = perms.any {
                                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                            }
                            if (anyGranted) startRadarNow() else permLauncher.launch(perms)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (scanning) Color(0xFFB91C1C) else SolWhaleColors.ButtonPrimaryBg,
                        contentColor = if (scanning) Color.White else SolWhaleColors.ButtonPrimaryFg,
                    ),
                ) {
                    Text(if (scanning) "Stop radar" else "Start 12s radar sweep", fontWeight = FontWeight.SemiBold)
                }
            }

            if (statusText != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(statusText!!, color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                RadarCategory.entries.forEach { cat ->
                    val active = cat == selectedCategory
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) ToolsPalette.PrimaryBlue else Color(0xFF1B1D23))
                            .border(1.dp, if (active) ToolsPalette.PrimaryBlue else Color(0xFF2A2E3B), RoundedCornerShape(10.dp))
                            .clickable { selectedCategory = cat }
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                    ) {
                        Text(cat.label, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }

            val visible = remember(targets, selectedCategory) {
                if (selectedCategory == RadarCategory.ALL) targets else targets.filter { it.category == selectedCategory }
            }

            if (visible.isNotEmpty()) {
                visible.forEach { item ->
                    val accent = when (item.risk) {
                        RadarRisk.HIGH -> ToolsPalette.RiskCoral
                        RadarRisk.MEDIUM -> ToolsPalette.Amber
                        RadarRisk.LOW -> ToolsPalette.Blue
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, accent.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(item.title, color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("${item.risk.label} · ${"▮".repeat(item.signalBars)}${"▯".repeat(4 - item.signalBars)}", color = accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Text(item.subtitle, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        Text(item.guidance, color = SolWhaleColors.TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
            } else if (hasScanned && !scanning) {
                Text("No items matched this filter.", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
            }

            // Offline hardware prefix lookup
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF141519))
                    .border(1.dp, Color(0xFF232630), RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Offline hardware prefix lookup", color = SolWhaleColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    shape = RoundedCornerShape(14.dp),
                    value = macInput,
                    onValueChange = { macInput = it; macLookupResult = null },
                    label = { Text("Hardware address or prefix") },
                    placeholder = { Text("e.g. 44:19:B6 or 2C:AA:8E:11:22:33") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = DarkFieldColors(),
                )
                OutlinedButton(
                    onClick = {
                        val prefix = GhostRadarEngine.normaliseOuiPrefix(macInput)
                        macLookupResult = if (prefix == null) {
                            "Enter at least 6 hex characters (e.g. 44:19:B6)."
                        } else {
                            val match = GhostRadarEngine.lookupOui(prefix)
                            if (match != null) "$prefix matches: $match" else "$prefix is not in the camera / IoT watchlist."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Check prefix offline", color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                }
                if (macLookupResult != null) {
                    Text(macLookupResult!!, color = ToolsPalette.Blue, fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
