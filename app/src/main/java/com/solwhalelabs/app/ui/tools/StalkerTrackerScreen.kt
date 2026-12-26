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
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.solwhalelabs.app.tools.tracker.DetectedTracker
import com.solwhalelabs.app.tools.tracker.ProximityBand
import com.solwhalelabs.app.tools.tracker.StalkerTrackerClassifier
import com.solwhalelabs.app.tools.tracker.TrackerSoundEngine
import com.solwhalelabs.app.tools.tracker.TrackerSoundState
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.HudGlassCard
import com.solwhalelabs.app.ui.HudMonoChip
import com.solwhalelabs.app.ui.HudPulsingDot
import com.solwhalelabs.app.ui.LineIcon
import com.solwhalelabs.app.ui.OrbitalRadarCore
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.futuristicAmbientGlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

const val BLE_LISTEN_WINDOW_SECONDS = 12
private const val BLE_LISTEN_WINDOW_MS = BLE_LISTEN_WINDOW_SECONDS * 1000L

@SuppressLint("MissingPermission")
@Composable
fun StalkerTrackerScreen(
    hasShieldAccess: Boolean = true,
    onRequireShield: (String) -> Unit = {},
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var scanning by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var trackers by remember { mutableStateOf<List<DetectedTracker>>(emptyList()) }
    var packetsInspected by remember { mutableIntStateOf(0) }
    var elapsedMs by remember { mutableLongStateOf(0L) }
    var activeCallback by remember { mutableStateOf<ScanCallback?>(null) }
    var timerJob by remember { mutableStateOf<Job?>(null) }

    val soundEngine = remember { TrackerSoundEngine(context.applicationContext, mainHandler) }
    val soundStates = remember { mutableStateMapOf<String, TrackerSoundState>() }
    var pendingSoundTracker by remember { mutableStateOf<DetectedTracker?>(null) }

    val requiredPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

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

    fun startScanNow() {
        if (scanning) return
        val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = bm?.adapter
        if (adapter == null) {
            statusMessage = "Bluetooth is unavailable on this device."
            return
        }
        if (!adapter.isEnabled) {
            statusMessage = "Turn on Bluetooth to sweep for nearby trackers."
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            statusMessage = "Bluetooth Low Energy scanner is unavailable."
            return
        }
        soundEngine.stopSound()
        soundStates.clear()
        trackers = emptyList()
        packetsInspected = 0
        elapsedMs = 0L
        statusMessage = null
        scanning = true
        hasScanned = true

        val foundById = linkedMapOf<String, DetectedTracker>()
        val packetCounter = AtomicInteger(0)
        val scanStartMs = SystemClock.elapsedRealtime()

        val cb = object : ScanCallback() {
            private fun handleResult(result: ScanResult) {
                try {
                    val count = packetCounter.incrementAndGet()
                    val record = result.scanRecord
                    val mfgData = record?.manufacturerSpecificData
                    val uuids = record?.serviceUuids?.mapNotNull { it?.uuid?.toString() }.orEmpty()
                    val serviceDataHex = buildMap<String, String> {
                        record?.serviceData?.forEach { (parcelUuid, bytes) ->
                            val key = parcelUuid?.uuid?.toString() ?: return@forEach
                            if (bytes != null && bytes.isNotEmpty()) {
                                put(key, StalkerTrackerClassifier.bytesToHex(bytes))
                            }
                        }
                    }
                    val safeName = record?.deviceName ?: runCatching { result.device?.name }.getOrNull()
                    val safeAddr = runCatching { result.device?.address }.getOrNull() ?: "ble-${result.hashCode()}"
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
                                serviceDataHex = serviceDataHex,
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
                            serviceDataHex = serviceDataHex,
                        )
                    }
                    val hit = matched
                    mainHandler.post {
                        packetsInspected = count
                        if (hit != null) {
                            val prev = foundById[hit.dedupKey]
                            foundById[hit.dedupKey] = if (prev != null) {
                                hit.copy(seenCount = prev.seenCount + 1)
                            } else {
                                hit
                            }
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

        // Real 12-second continuous BLE listening window with live elapsed telemetry
        timerJob = scope.launch {
            while (isActive) {
                val nowElapsed = (SystemClock.elapsedRealtime() - scanStartMs).coerceAtMost(BLE_LISTEN_WINDOW_MS)
                elapsedMs = nowElapsed
                if (nowElapsed >= BLE_LISTEN_WINDOW_MS) break
                delay(200L)
            }
            stopScan()
            val totalPackets = packetCounter.get()
            packetsInspected = totalPackets
            statusMessage = if (trackers.isEmpty()) {
                "$totalPackets Bluetooth packets inspected · No separated trackers found"
            } else {
                "$totalPackets Bluetooth packets inspected · ${trackers.size} tracker${if (trackers.size == 1) "" else "s"} matched"
            }
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { results ->
        val scanGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            results[Manifest.permission.BLUETOOTH_SCAN] == true
        } else {
            results.values.all { it }
        }
        if (scanGranted) {
            startScanNow()
        } else {
            statusMessage = "Bluetooth permission was declined. Allow nearby Bluetooth scanning to sweep for trackers."
        }
    }

    val connectPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val target = pendingSoundTracker
        pendingSoundTracker = null
        if (granted && target != null) {
            soundEngine.playSound(target)
        } else if (target != null) {
            soundStates[target.dedupKey] = TrackerSoundState.Error(
                com.solwhalelabs.app.tools.tracker.TrackerSoundError.PERMISSION_DENIED,
            )
        }
    }

    fun triggerPlaySound(tracker: DetectedTracker) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !soundEngine.hasConnectPermission()) {
            pendingSoundTracker = tracker
            connectPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
            return
        }
        soundEngine.playSound(tracker)
    }

    DisposableEffect(soundEngine) {
        soundEngine.setStateListener { id, st ->
            soundStates[id] = st
        }
        onDispose {
            stopScan()
            soundEngine.release()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SolWhaleColors.Canvas)
            .futuristicAmbientGlow(0.85f, SolWhaleColors.HudCyan),
    ) {
        NativeToolTopBar(title = "Tracker Scanner", onClose = onClose)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HudGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                accent = if (scanning) SolWhaleColors.HudCyan else SolWhaleColors.HudRose,
                borderAlpha = 0.28f,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HudPulsingDot(
                                color = if (scanning) SolWhaleColors.HudCyan else SolWhaleColors.HudRose,
                                size = 6.dp,
                                animate = scanning,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (scanning) "LISTENING BLE" else "SEPARATED TRACKERS",
                                color = if (scanning) SolWhaleColors.HudCyan else SolWhaleColors.TextMuted,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 1.1.sp,
                            )
                        }
                        val elapsedSec = ((elapsedMs + 500L) / 1000L).toInt().coerceIn(0, BLE_LISTEN_WINDOW_SECONDS)
                        HudMonoChip(
                            text = if (scanning) String.format("%02ds / %02ds", elapsedSec, BLE_LISTEN_WINDOW_SECONDS) else "${BLE_LISTEN_WINDOW_SECONDS}s WINDOW",
                            accent = if (scanning) SolWhaleColors.HudCyan else SolWhaleColors.HudSky,
                        )
                    }

                    if (scanning) {
                        OrbitalRadarCore(
                            accent = SolWhaleColors.HudCyan,
                            diameter = 148.dp,
                            sweepDurationMs = 2600,
                            centerGlyph = Glyph.SCAN,
                        )
                        val progress = (elapsedMs.toFloat() / BLE_LISTEN_WINDOW_MS.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = SolWhaleColors.HudCyan,
                            trackColor = SolWhaleColors.SurfaceElevated,
                        )
                        Text(
                            text = "$packetsInspected Bluetooth packets inspected · ${trackers.size} tracker${if (trackers.size == 1) "" else "s"} matched",
                            color = SolWhaleColors.TextSecondary,
                            fontSize = 12.sp,
                            fontFamily = FontFamily.Monospace,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                if (!hasShieldAccess) {
                                    onRequireShield("Tracker Scanner")
                                    return@Button
                                }
                                if (scanning) {
                                    stopScan()
                                    statusMessage = "Sweep stopped · $packetsInspected Bluetooth packets inspected"
                                } else {
                                    val allGranted = requiredPerms.all {
                                        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                                    }
                                    if (allGranted) startScanNow() else permLauncher.launch(requiredPerms)
                                }
                            },
                            modifier = Modifier.weight(1f).height(46.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (scanning) Color(0xFF9F1239) else SolWhaleColors.ButtonPrimaryBg,
                                contentColor = Color.White,
                            ),
                        ) {
                            Text(
                                text = if (scanning) "Stop" else "Start ${BLE_LISTEN_WINDOW_SECONDS}s sweep",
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
                            shape = RoundedCornerShape(999.dp),
                        ) {
                            Text("Bluetooth", color = SolWhaleColors.TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }

            if (statusMessage != null) {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    accent = SolWhaleColors.HudSky,
                    borderAlpha = 0.20f,
                ) {
                    Text(
                        text = statusMessage!!,
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 12.5.sp,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }

            if (trackers.isNotEmpty()) {
                trackers.forEach { t ->
                    val badgeColor = when (t.proximity) {
                        ProximityBand.VERY_CLOSE -> SolWhaleColors.HudRose
                        ProximityBand.NEARBY -> SolWhaleColors.HudAmber
                        ProximityBand.FAR -> SolWhaleColors.HudSky
                    }
                    HudGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 18.dp,
                        accent = badgeColor,
                        borderAlpha = 0.42f,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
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
                                HudMonoChip(text = t.proximity.shortTag, accent = badgeColor)
                            }
                            val macTag = StalkerTrackerClassifier.shortMac(t.bleAddress)
                            val pktLabel = if (t.seenCount == 1) "1 packet" else "${t.seenCount} packets"
                            Text(
                                text = "MAC $macTag · ${t.rssi} dBm · $pktLabel",
                                color = SolWhaleColors.TextSecondary,
                                fontSize = 11.5.sp,
                                fontFamily = FontFamily.Monospace,
                            )
                            val soundState = soundStates[t.dedupKey] ?: TrackerSoundState.Idle
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                when (soundState) {
                                    is TrackerSoundState.Connecting -> {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SolWhaleColors.HudCyan.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, SolWhaleColors.HudCyan.copy(alpha = 0.45f)),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                HudPulsingDot(color = SolWhaleColors.HudCyan, size = 6.dp)
                                                Text(
                                                    text = "Connecting…",
                                                    color = SolWhaleColors.HudCyan,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                    is TrackerSoundState.Beeping -> {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SolWhaleColors.HudEmerald.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, SolWhaleColors.HudEmerald.copy(alpha = 0.48f)),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                HudPulsingDot(color = SolWhaleColors.HudEmerald, size = 6.dp)
                                                Text(
                                                    text = "Beeping",
                                                    color = SolWhaleColors.HudEmerald,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SolWhaleColors.HudRose.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, SolWhaleColors.HudRose.copy(alpha = 0.50f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { soundEngine.stopSound() },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            ) {
                                                LineIcon(
                                                    glyph = Glyph.STOP,
                                                    tint = SolWhaleColors.HudRose,
                                                    size = 13.dp,
                                                    strokeWidth = 1.8.dp,
                                                )
                                                Text(
                                                    text = "Stop",
                                                    color = SolWhaleColors.HudRose,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                    is TrackerSoundState.Idle,
                                    is TrackerSoundState.Error,
                                    -> {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = SolWhaleColors.HudCyan.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, SolWhaleColors.HudCyan.copy(alpha = 0.52f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { triggerPlaySound(t) },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            ) {
                                                LineIcon(
                                                    glyph = Glyph.SOUND,
                                                    tint = SolWhaleColors.HudCyan,
                                                    size = 14.dp,
                                                    strokeWidth = 1.7.dp,
                                                )
                                                Text(
                                                    text = "Play Sound",
                                                    color = SolWhaleColors.TextPrimary,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                        if (soundState is TrackerSoundState.Error) {
                                            HudMonoChip(
                                                text = soundState.label,
                                                accent = SolWhaleColors.HudAmber,
                                            )
                                        }
                                    }
                                }
                            }

                        }
                    }
                }
            } else if (hasScanned && !scanning) {
                HudGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    accent = SolWhaleColors.HudEmerald,
                    borderAlpha = 0.36f,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "No separated trackers found",
                            color = SolWhaleColors.HudEmerald,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "Nearby phones and AirPods are ignored.",
                            color = SolWhaleColors.TextSecondary,
                            fontSize = 13.sp,
                            lineHeight = 18.sp,
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
        }
    }
}
