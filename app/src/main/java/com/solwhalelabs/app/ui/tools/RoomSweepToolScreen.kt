package com.solwhalelabs.app.ui.tools

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solwhalelabs.app.tools.roomsweep.CameraFlagLevel
import com.solwhalelabs.app.tools.roomsweep.RoomDevice
import androidx.compose.ui.text.font.FontFamily
import com.solwhalelabs.app.tools.roomsweep.RoomSweepEngine
import com.solwhalelabs.app.tools.roomsweep.RoomSweepProgress
import com.solwhalelabs.app.tools.roomsweep.RoomSweepResult
import com.solwhalelabs.app.ui.Glyph
import com.solwhalelabs.app.ui.HudGlassCard
import com.solwhalelabs.app.ui.HudMonoChip
import com.solwhalelabs.app.ui.HudPulsingDot
import com.solwhalelabs.app.ui.OrbitalRadarCore
import kotlinx.coroutines.Job
import com.solwhalelabs.app.tools.roomsweep.SpikeLevel
import androidx.compose.ui.text.style.TextOverflow
import com.solwhalelabs.app.tools.wifiradar.LanValidator
import com.solwhalelabs.app.tools.wifiradar.WifiRouterCheckEngine
import com.solwhalelabs.app.ui.GroupDivider
import com.solwhalelabs.app.ui.GroupedContainer
import com.solwhalelabs.app.ui.SectionLabel
import com.solwhalelabs.app.ui.SolWhaleColors
import com.solwhalelabs.app.ui.StatusPill
import com.solwhalelabs.app.ui.StatusTone
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.min

private fun oneDecimal(v: Float): String = String.format(Locale.UK, "%.1f", v)

@Composable
fun RoomSweepToolScreen(
    initialTab: Int = 0,
    hasShieldAccess: Boolean = false,
    onRequireShield: (String) -> Unit = {},
    onClose: () -> Unit,
) {
    var mode by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    Column(modifier = Modifier.fillMaxSize().background(SolWhaleColors.Canvas)) {
        NativeToolTopBar(title = "Room Sweep", onClose = onClose)
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ToolSegmentRow(
                labels = listOf("Magnetic Sweep", "Wi-Fi & Router"),
                selectedIndex = mode,
                onSelect = { mode = it },
            )
            if (mode == 0) {
                MagneticSweepPanel(hasShieldAccess = hasShieldAccess, onRequireShield = onRequireShield)
            } else {
                CameraAndRouterPanel(hasShieldAccess = hasShieldAccess, onRequireShield = onRequireShield)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun CameraAndRouterPanel(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
) {
    val context = LocalContext.current
    val initialSnapshot = remember { RoomSweepEngine.inspectNetwork(context) }
    var wifiSnap by remember { mutableStateOf(WifiRouterCheckEngine.captureLiveSnapshot(context)) }
    val scope = rememberCoroutineScope()
    var scanning by remember { mutableStateOf(false) }
    var liveProgress by remember { mutableStateOf<RoomSweepProgress?>(null) }
    var result by remember { mutableStateOf<RoomSweepResult?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var sweepJob by remember { mutableStateOf<Job?>(null) }

    fun stopSweep() {
        sweepJob?.cancel()
        sweepJob = null
        scanning = false
    }

    DisposableEffect(Unit) {
        onDispose { stopSweep() }
    }

    fun start() {
        if (!hasShieldAccess) {
            onRequireShield("Room Sweep")
            return
        }
        if (scanning) {
            stopSweep()
            return
        }
        error = null
        wifiSnap = WifiRouterCheckEngine.captureLiveSnapshot(context)
        val snapshot = RoomSweepEngine.inspectNetwork(context)
        val ip = snapshot.localIp
        if (ip == null || !LanValidator.isRfc1918LanIp(ip)) {
            result = null
            error = "Connect to the room's Wi-Fi first, then start the sweep."
            return
        }
        scanning = true
        liveProgress = RoomSweepProgress("Checking gateway & subnet", 0, 254, 0, emptyList())
        result = null
        sweepJob = scope.launch {
            runCatching {
                val mainHandler = Handler(Looper.getMainLooper())
                RoomSweepEngine.sweepLive(context, snapshot) { prog ->
                    mainHandler.post { liveProgress = prog }
                }
            }.onSuccess { res ->
                result = res
            }.onFailure { t ->
                if (t !is kotlinx.coroutines.CancellationException) {
                    error = "The sweep could not finish. Check the Wi-Fi connection and try again."
                }
            }
            scanning = false
        }
    }

    val ssidLabel = wifiSnap.ssid
        ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
        ?: if (wifiSnap.isWifi) "Wi-Fi" else "Offline"
    val encryptionLabel = if (wifiSnap.isWifi) wifiSnap.securityLabel else "No Wi-Fi"
    val encryptionAccent = if (wifiSnap.isWifi && !wifiSnap.isOpenOrWeak) {
        SolWhaleColors.HudEmerald
    } else if (wifiSnap.isOpenOrWeak) {
        SolWhaleColors.HudRose
    } else {
        SolWhaleColors.HudAmber
    }
    val gatewayLabel = (wifiSnap.gatewayIp ?: initialSnapshot.gatewayIp)
        ?.takeIf { it.isNotBlank() }
        ?.let { "GW $it" }
        ?: "No GW"

    HudGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        accent = SolWhaleColors.HudSky,
        borderAlpha = 0.24f,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HudPulsingDot(
                color = if (wifiSnap.isWifi) SolWhaleColors.HudEmerald else SolWhaleColors.HudAmber,
                size = 6.dp,
            )
            Text(
                text = ssidLabel,
                color = SolWhaleColors.TextPrimary,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            HudMonoChip(text = encryptionLabel, accent = encryptionAccent)
            HudMonoChip(text = gatewayLabel, accent = SolWhaleColors.HudSky)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudMonoChip(
            text = initialSnapshot.subnetCidr ?: "LOCAL WI-FI",
            accent = SolWhaleColors.HudSky,
        )
        CompactAction(
            label = if (scanning) "Stop" else "Run Room Sweep",
            enabled = true,
            loading = false,
            onClick = { start() },
        )
    }
    if (scanning) {
        val prog = liveProgress
        val probed = prog?.probed ?: 0
        val total = (prog?.total ?: 254).coerceAtLeast(1)
        val frac = (probed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
        val foundCount = prog?.devicesFound ?: 0
        HudGlassCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 22.dp,
            accent = SolWhaleColors.HudSky,
            borderAlpha = 0.30f,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HudPulsingDot(color = SolWhaleColors.HudSky, size = 6.dp)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = (prog?.stage ?: "Probing local hosts").uppercase(),
                            color = SolWhaleColors.HudSky,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            letterSpacing = 0.8.sp,
                        )
                    }
                    HudMonoChip(text = "$probed/$total", accent = SolWhaleColors.HudCyan)
                }
                OrbitalRadarCore(
                    accent = SolWhaleColors.HudSky,
                    diameter = 124.dp,
                    sweepDurationMs = 2400,
                    centerGlyph = Glyph.SCAN,
                )
                LinearProgressIndicator(
                    progress = { frac },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = SolWhaleColors.HudCyan,
                    trackColor = SolWhaleColors.SurfaceElevated,
                )
                Text(
                    text = "$probed / $total addresses probed · $foundCount device${if (foundCount == 1) "" else "s"} found",
                    color = SolWhaleColors.TextSecondary,
                    fontSize = 12.5.sp,
                    fontFamily = FontFamily.Monospace,
                )
            }
        }
        val liveDevices = prog?.liveDevices.orEmpty()
        if (liveDevices.isNotEmpty()) {
            SectionLabel("Live hosts responding")
            GroupedContainer {
                liveDevices.forEachIndexed { i, d ->
                    if (i > 0) GroupDivider(inset = 18.dp)
                    DeviceBlock(d)
                }
            }
        }
    }
    error?.let { Text(it, color = SolWhaleColors.BadgeHighFg, fontSize = 13.sp, lineHeight = 18.sp) }

    val res = result
    if (res != null) {
        val review = res.flagged.isNotEmpty()
        GroupedContainer {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(res.verdict, color = SolWhaleColors.TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    StatusPill(if (review) "Review" else "Clear", if (review) StatusTone.SLATE else StatusTone.GREEN)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(res.summary, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        if (res.flagged.isNotEmpty()) {
            SectionLabel("Flagged devices")
            GroupedContainer {
                res.flagged.forEachIndexed { i, d ->
                    if (i > 0) GroupDivider(inset = 18.dp)
                    DeviceBlock(d)
                }
            }
        }
        if (res.others.isNotEmpty()) {
            SectionLabel("Other devices")
            GroupedContainer {
                res.others.forEachIndexed { i, d ->
                    if (i > 0) GroupDivider(inset = 18.dp)
                    DeviceBlock(d)
                }
            }
        }
    }
}

@Composable
private fun DeviceBlock(d: RoomDevice) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(d.ip, color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            val (label, tone) = when {
                d.isSelf -> "This phone" to StatusTone.SLATE
                d.level == CameraFlagLevel.FLAGGED -> "Review" to StatusTone.SLATE
                d.level == CameraFlagLevel.NOTE -> "Note" to StatusTone.SLATE
                else -> "Clear" to StatusTone.GREEN
            }
            StatusPill(label, tone)
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Maker: " + (d.vendor ?: "Unknown"),
            color = SolWhaleColors.TextSecondary,
            fontSize = 13.sp,
        )
        if (d.openPorts.isNotEmpty()) {
            Text(
                text = "Open ports: " + d.openPorts.joinToString(", ") { RoomSweepEngine.portLabel(it) },
                color = SolWhaleColors.TextMuted,
                fontSize = 13.sp,
                lineHeight = 18.sp,
            )
        }
        d.reasons.forEach { Text(it, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp) }
        Spacer(modifier = Modifier.height(4.dp))
        Text(d.nextStep, color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun MagneticSweepPanel(
    hasShieldAccess: Boolean,
    onRequireShield: (String) -> Unit,
) {
    if (!hasShieldAccess) {
        GroupedContainer {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Magnetic & Wi-Fi Room Sweep",
                        color = SolWhaleColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    StatusPill("Shield", StatusTone.SLATE)
                }
                Text(
                    text = "Scan rooms for hidden lenses, magnetic spikes and suspicious Wi-Fi cameras with SolWhale Shield.",
                    color = SolWhaleColors.TextMuted,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    CompactAction(
                        label = "Unlock with Shield",
                        onClick = { onRequireShield("Room Sweep") },
                    )
                }
            }
        }
        return
    }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val sensor = remember { sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) }

    var magnitude by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var baseline by remember { mutableStateOf<Float?>(null) }
    var hapticsOn by remember { mutableStateOf(true) }
    val lastLevel = remember { mutableStateOf(SpikeLevel.NORMAL) }
    val lastBuzz = remember { longArrayOf(0L) }

    DisposableEffect(sensor) {
        if (sensorManager == null || sensor == null) {
            onDispose { }
        } else {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    if (event.values.size < 3) return
                    val m = RoomSweepEngine.magnitude(event.values[0], event.values[1], event.values[2])
                    magnitude = RoomSweepEngine.smooth(if (hasReading) magnitude else null, m)
                    hasReading = true
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
            onDispose { sensorManager.unregisterListener(listener) }
        }
    }

    if (sensor == null) {
        GroupedContainer {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("No magnetic sensor", color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "This phone has no magnetic field sensor, so the Magnetic Sweep is not available. Use the Wi-Fi Camera Sweep instead.",
                    color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp,
                )
            }
        }
        return
    }

    val delta = RoomSweepEngine.delta(magnitude, baseline)
    val level = if (baseline == null) SpikeLevel.NORMAL else RoomSweepEngine.classifySpike(delta)

    // Gentle haptic pulse when the reading climbs into a higher level, throttled.
    androidx.compose.runtime.LaunchedEffect(level) {
        val previous = lastLevel.value
        lastLevel.value = level
        if (hapticsOn && level.ordinal > previous.ordinal) {
            val now = System.currentTimeMillis()
            if (now - lastBuzz[0] > 700L) {
                lastBuzz[0] = now
                haptics.performHapticFeedback(
                    if (level == SpikeLevel.STRONG) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove,
                )
            }
        }
    }

    Text(
        text = "Uses the phone's magnetic sensor to react to nearby magnets, speakers and powered devices.",
        color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp,
    )

    GroupedContainer {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = if (hasReading) oneDecimal(magnitude) else "—",
                    color = SolWhaleColors.TextPrimary, fontSize = 44.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("µT", color = SolWhaleColors.TextMuted, fontSize = 18.sp, modifier = Modifier.padding(bottom = 8.dp))
            }
            Spacer(modifier = Modifier.height(6.dp))
            StatusPill(
                if (baseline == null) "Calibrate to start" else level.label,
                if (baseline != null && level == SpikeLevel.NORMAL) StatusTone.GREEN else StatusTone.SLATE,
            )
            Spacer(modifier = Modifier.height(16.dp))
            MagneticMeter(magnitude = magnitude, baseline = baseline, level = level)
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = if (baseline == null) "Hold the phone still, away from metal, and tap Calibrate baseline."
                else "Baseline " + oneDecimal(baseline ?: 0f) + " µT  ·  Change " + oneDecimal(delta) + " µT",
                color = SolWhaleColors.TextMuted, fontSize = 13.sp,
            )
            if (baseline != null) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(level.advice, color = SolWhaleColors.TextSecondary, fontSize = 13.sp)
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        CompactAction(
            label = if (baseline == null) "Calibrate baseline" else "Recalibrate baseline",
            enabled = hasReading,
            onClick = { baseline = magnitude; lastLevel.value = SpikeLevel.NORMAL },
        )
    }

    GroupedContainer {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Vibration on spikes", color = SolWhaleColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("A gentle pulse when the reading rises.", color = SolWhaleColors.TextMuted, fontSize = 13.sp)
            }
            SolWhaleSwitch(
                checked = hapticsOn,
                onCheckedChange = { hapticsOn = it },
            )
        }
    }

    SectionLabel("Sweep tips")
    GroupedContainer {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Sweep slowly near mirrors, clocks, outlets, and smoke detectors.", color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            Text("Hidden cameras often use small magnets to stay in place.", color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            Text("Speakers, chargers and metal frames can also cause spikes.", color = SolWhaleColors.TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun MagneticMeter(magnitude: Float, baseline: Float?, level: SpikeLevel) {
    // Scale: 0..120 µT across the bar.
    val fraction = min(1f, magnitude / 120f)
    val animated by animateFloatAsState(targetValue = fraction, animationSpec = tween(180), label = "meter")
    val baseFraction = baseline?.let { min(1f, it / 120f) }
    val fill = when (level) {
        SpikeLevel.NORMAL -> SolWhaleColors.AccentEmerald
        SpikeLevel.ELEVATED -> SolWhaleColors.AccentAmber
        SpikeLevel.STRONG -> SolWhaleColors.AccentCoral
    }
    val track = SolWhaleColors.IconTile
    val marker = SolWhaleColors.TextSecondary
    Canvas(modifier = Modifier.fillMaxWidth().height(18.dp)) {
        val r = size.height / 2f
        drawRoundRect(track, Offset.Zero, Size(size.width, size.height), CornerRadius(r, r))
        if (animated > 0f) {
            drawRoundRect(fill, Offset.Zero, Size(size.width * animated, size.height), CornerRadius(r, r))
        }
        if (baseFraction != null) {
            val x = size.width * baseFraction
            drawLine(marker, Offset(x, -4f), Offset(x, size.height + 4f), strokeWidth = 3f)
        }
    }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0", color = SolWhaleColors.TextMuted, fontSize = 11.sp)
            Text("120 µT", color = SolWhaleColors.TextMuted, fontSize = 11.sp)
        }
    }
}
