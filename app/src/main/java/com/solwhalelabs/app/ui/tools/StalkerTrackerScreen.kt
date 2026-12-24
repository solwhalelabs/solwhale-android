package com.solwhalelabs.app.ui.tools

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import com.solwhalelabs.app.tools.tracker.DetectedTracker
import com.solwhalelabs.app.tools.tracker.ProximityBand
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.ToolsPalette
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun StalkerTrackerScreen(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var trackers by remember { mutableStateOf<List<DetectedTracker>>(emptyList()) }
    var activeCallback by remember { mutableStateOf<ScanCallback?>(null) }
    var timerJob by remember { mutableStateOf<Job?>(null) }

    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.BLUETOOTH, Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        timerJob?.cancel()
        timerJob = null
        val cb = activeCallback
        activeCallback = null
        if (cb != null) {
            runCatching {
                val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                bm?.adapter?.bluetoothLeScanner?.stopScan(cb)
            }
        }
        scanning = false
    }

    @SuppressLint("MissingPermission")
    fun startScanNow() {
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
        if (adapter == null) {
            statusMessage = "This device does not support Bluetooth scanning."
            return
        }
        if (!adapter.isEnabled) {
            statusMessage = "Bluetooth is turned off. Turn on Bluetooth to sweep for nearby trackers."
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            statusMessage = "Bluetooth scanner is currently unavailable. Try again in a moment."
            return
        }

        stopScan()
        trackers = emptyList()
        hasScanned = true
        scanning = true
        statusMessage = "Sweeping nearby Bluetooth trackers for 15 seconds…"

        val mainHandler = Handler(Looper.getMainLooper())
        val foundById = linkedMapOf<String, DetectedTracker>()
        val cb = object : ScanCallback() {
            private fun handleResult(result: ScanResult) {
                try {
                    val record = result.scanRecord ?: return
                    val uuids = record.serviceUuids?.map { it.uuid.toString() }.orEmpty()
                    val mfgData = record.manufacturerSpecificData
                    // NEVER call result.device?.name — requires BLUETOOTH_CONNECT on Android 12+
                    val safeName = record.deviceName
                    val safeAddr = runCatching { result.device?.address }.getOrNull().orEmpty()
                    var matched: DetectedTracker? = null
                    if (mfgData != null && mfgData.size() > 0) {
                        for (i in 0 until mfgData.size()) {
                            val id = mfgData.keyAt(i)
                            val hex = StalkerTrackerClassifier.bytesToHex(mfgData.valueAt(i))
                            matched = StalkerTrackerClassifier.classify(
                                name = safeName,
                                manufacturerId = id,
                                payloadHex = hex,
                                serviceUuids = uuids,
                                rssi = result.rssi,
                                deviceId = safeAddr,
                            )
                            if (matched != null) break
                        }
                    }
                    if (matched == null) {
                        matched = StalkerTrackerClassifier.classify(
                            name = safeName,
                            manufacturerId = null,
                            payloadHex = null,
                            serviceUuids = uuids,
                            rssi = result.rssi,
                            deviceId = safeAddr,
                        )
                    }
                    if (matched != null) {
                        val hit = matched
                        mainHandler.post {
                            foundById[hit.id] = hit
                            trackers = foundById.values.sortedByDescending { it.rssi }
                        }
                    }
                } catch (_: Throwable) {
                    // Never crash on malformed BLE packet or restricted device metadata
                }
            }

            override fun onScanResult(callbackType: Int, result: ScanResult) {
                handleResult(result)
            }

            override fun onBatchScanResults(results: MutableList<ScanResult>) {
                try {
                    results.forEach { handleResult(it) }
                } catch (_: Throwable) {}
            }

            override fun onScanFailed(errorCode: Int) {
                try {
                    mainHandler.post {
                        scanning = false
                        statusMessage = "Bluetooth scan could not start. Check Bluetooth is on and try again."
                    }
                } catch (_: Throwable) {}
            }
        }
        activeCallback = cb
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        runCatching {
            scanner.startScan(null, settings, cb)
        }.onFailure {
            scanning = false
            statusMessage = "Bluetooth permission is needed to sweep for nearby trackers."
            return
        }

        timerJob = scope.launch {
            delay(15_000L)
            stopScan()
            statusMessage = if (trackers.isEmpty()) {
                "Sweep complete. No nearby Bluetooth trackers were spotted."
            } else {
                "Sweep complete. Spotted ${trackers.size} nearby Bluetooth tracker${if (trackers.size == 1) "" else "s"}."
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val granted = results.values.all { it }
        if (granted) {
            startScanNow()
        } else {
            statusMessage = "Bluetooth permission was declined. Allow nearby Bluetooth scanning to sweep for trackers."
        }
    }

    DisposableEffect(Unit) {
        onDispose { stopScan() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas),
    ) {
        NativeToolTopBar(title = "Stalker Tracker Sweep", onClose = onClose)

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
                    text = "Nearby Bluetooth trackers",
                    color = SolWhaleColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "Sweeps on-device for AirTag, SmartTag, Tile, Chipolo, Pebblebee, and Google Find My trackers around you. Nothing leaves your phone.",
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
                                onRequireShield("Stalker Tracker Sweep")
                                return@Button
                            }
                            if (scanning) {
                                stopScan()
                                statusMessage = "Sweep stopped."
                            } else {
                                val allGranted = requiredPerms.all {
                                    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                                }
                                if (allGranted) startScanNow() else permLauncher.launch(requiredPerms)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (scanning) Color(0xFFB91C1C) else SolWhaleColors.ButtonPrimaryBg,
                            contentColor = if (scanning) Color.White else SolWhaleColors.ButtonPrimaryFg,
                        ),
                    ) {
                        Text(
                            text = if (scanning) "Stop sweep" else "Start 15s sweep",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                )
                            }
                        },
                        modifier = Modifier.height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Bluetooth", color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                    }
                }
            }

            if (statusMessage != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, Color(0xFF232630), RoundedCornerShape(14.dp))
                        .padding(14.dp),
                ) {
                    Text(statusMessage!!, color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                }
            }

            if (trackers.isNotEmpty()) {
                trackers.forEach { t ->
                    val badgeColor = when (t.proximity) {
                        ProximityBand.VERY_CLOSE -> ToolsPalette.RiskCoral
                        ProximityBand.NEARBY -> ToolsPalette.Amber
                        ProximityBand.FAR -> ToolsPalette.Blue
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF141519))
                            .border(1.dp, badgeColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = t.displayName,
                                color = SolWhaleColors.TextPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = t.proximity.label,
                                color = badgeColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(t.reason, color = SolWhaleColors.TextSecondary, fontSize = 12.sp)
                        t.nextSteps.forEach { step ->
                            Text("• $step", color = SolWhaleColors.TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
            } else if (hasScanned && !scanning) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF141519))
                        .border(1.dp, ToolsPalette.ProtectedEmerald.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("All clear in this sweep", color = ToolsPalette.ProtectedEmerald, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        "No nearby AirTag, SmartTag, Tile, Chipolo, Pebblebee, or Google Find My trackers responded. If you feel followed, move to a second location and run another sweep.",
                        color = SolWhaleColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
