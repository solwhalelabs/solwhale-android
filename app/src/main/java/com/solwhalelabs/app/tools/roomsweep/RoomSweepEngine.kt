package com.solwhalelabs.app.tools.roomsweep

import android.content.Context
import com.solwhalelabs.app.tools.wifiradar.DiscoveredDevice
import com.solwhalelabs.app.tools.wifiradar.LanScannerEngine
import com.solwhalelabs.app.tools.wifiradar.LanValidator
import com.solwhalelabs.app.tools.wifiradar.NetworkSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import kotlin.math.abs
import kotlin.math.sqrt

// ── Wi-Fi camera sweep ──────────────────────────────────────────────────────

enum class CameraFlagLevel { FLAGGED, NOTE, CLEAR }

data class RoomDevice(
    val ip: String,
    val vendor: String?,
    val macAddress: String?,
    val hostname: String?,
    val openPorts: List<Int>,
    val level: CameraFlagLevel,
    val reasons: List<String>,
    val nextStep: String,
    val isSelf: Boolean,
    val isGateway: Boolean,
)

data class RoomSweepProgress(
    val stage: String,
    val probed: Int,
    val total: Int,
    val devicesFound: Int,
    val liveDevices: List<RoomDevice>,
)

data class RoomSweepResult(
    val subnet: String?,
    val devicesChecked: Int,
    val flagged: List<RoomDevice>,
    val others: List<RoomDevice>,
    val verdict: String,
    val summary: String,
    val selfDevice: RoomDevice? = null,
)

object RoomSweepEngine {

    const val VERDICT_CLEAR = "No camera signatures found"
    const val VERDICT_REVIEW = "Review flagged devices"

    /** Camera and streaming ports checked on every device found on the local network. */
    val CAMERA_PORTS: List<Int> = listOf(554, 8554, 8000, 8080, 80, 443, 8899, 37777, 8081)

    /** Ports that strongly suggest a video stream or camera control service. */
    val STREAM_PORTS: Set<Int> = setOf(554, 8554, 37777)

    fun portLabel(port: Int): String = when (port) {
        554 -> "554 RTSP video stream"
        8554 -> "8554 RTSP video stream"
        37777 -> "37777 camera recorder"
        8000 -> "8000 camera control"
        80 -> "80 web page"
        8080 -> "8080 web page"
        8081 -> "8081 web page"
        443 -> "443 HTTPS web page"
        8899 -> "8899 ONVIF camera control"
        else -> port.toString()
    }

    private val hostnameVendors: List<Pair<String, String>> = listOf(
        "hikvision" to "Hikvision", "dahua" to "Dahua", "reolink" to "Reolink", "wyze" to "Wyze",
        "tuya" to "Tuya", "espressif" to "Espressif", "esp_" to "Espressif", "esp32" to "Espressif",
        "axis" to "Axis", "amcrest" to "Amcrest", "ezviz" to "Ezviz", "foscam" to "Foscam",
        "xiaomi" to "Xiaomi / Mijia", "mijia" to "Xiaomi / Mijia", "chuangmi" to "Xiaomi / Mijia",
        "ipcam" to "IP camera", "ipc-" to "IP camera",
    )

    fun vendorFromHostname(hostname: String?): String? {
        val h = hostname?.lowercase() ?: return null
        return hostnameVendors.firstOrNull { h.contains(it.first) }?.second
    }

    /** Classify one device from its maker and the camera ports it has open. */
    fun classify(
        ip: String,
        mac: String?,
        hostname: String?,
        openPorts: List<Int>,
        isSelf: Boolean = false,
        isGateway: Boolean = false,
        knownVendor: String? = null,
    ): RoomDevice {
        val vendor = CameraOuiDb.lookup(mac) ?: vendorFromHostname(hostname) ?: knownVendor
        val ports = openPorts.filter { it in CAMERA_PORTS }.distinct().sorted()
        val reasons = mutableListOf<String>()
        var level = CameraFlagLevel.CLEAR

        if (!isSelf) {
            val streamOpen = ports.filter { it in STREAM_PORTS }
            val cameraMaker = vendor != null && vendor in CameraOuiDb.cameraMakers
            val iotMaker = vendor != null && !cameraMaker
            if (cameraMaker) {
                reasons += "Made by " + vendor + ", a camera maker."
                level = CameraFlagLevel.FLAGGED
            }
            if (streamOpen.isNotEmpty()) {
                reasons += "Open video streaming " + (if (streamOpen.size == 1) "port " else "ports ") + streamOpen.joinToString(", ") + "."
                level = CameraFlagLevel.FLAGGED
            }
            if (8000 in ports && (cameraMaker || streamOpen.isNotEmpty())) {
                reasons += "Port 8000 is open, often used by camera control apps."
            }
            if (level != CameraFlagLevel.FLAGGED && iotMaker) {
                val webPorts = ports.filter { it == 80 || it == 8080 || it == 8081 || it == 8000 }
                if (webPorts.isNotEmpty() && !isGateway) {
                    reasons += vendor + " makes small Wi-Fi modules used in many smart cameras and plugs, and this device has a web page open."
                    level = CameraFlagLevel.FLAGGED
                } else {
                    reasons += vendor + " makes small Wi-Fi modules used in many smart home devices, including cameras."
                    level = CameraFlagLevel.NOTE
                }
            }
            if (level == CameraFlagLevel.CLEAR && !isGateway && ports.any { it == 8000 }) {
                reasons += "Port 8000 is open, often used by camera control apps."
                level = CameraFlagLevel.NOTE
            }
        }

        val nextStep = when {
            isSelf -> "This is your own phone."
            level == CameraFlagLevel.FLAGGED ->
                "Check whether you or the host set up this device. If nobody recognises it, look for a camera or recorder nearby and ask the host."
            level == CameraFlagLevel.NOTE ->
                "Probably a smart home device. Check that you or the host recognise it."
            isGateway -> "This is the Wi-Fi router."
            else -> "No camera maker or video streaming port seen."
        }
        return RoomDevice(ip, vendor, mac, hostname, ports, level, reasons, nextStep, isSelf, isGateway)
    }

    fun buildResult(subnet: String?, devices: List<RoomDevice>): RoomSweepResult {
        val flagged = devices.filter { it.level == CameraFlagLevel.FLAGGED }
            .sortedBy { LanValidator.ipSortKey(it.ip) }
        val selfDev = devices.firstOrNull { it.isSelf }?.let { d ->
            val mfg = runCatching { android.os.Build.MANUFACTURER }.getOrNull().orEmpty().trim()
            val mdl = runCatching { android.os.Build.MODEL }.getOrNull().orEmpty().trim()
            val phoneName = listOf(mfg.replaceFirstChar { it.uppercase() }, mdl).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "This phone" }
            d.copy(vendor = phoneName, hostname = phoneName)
        }
        val others = devices.filter { !it.isSelf && it.level != CameraFlagLevel.FLAGGED }
            .sortedWith(compareByDescending<RoomDevice> { it.level == CameraFlagLevel.NOTE }.thenBy { LanValidator.ipSortKey(it.ip) })
        val checked = devices.count { !it.isSelf }
        val verdict = if (flagged.isEmpty()) VERDICT_CLEAR else VERDICT_REVIEW
        val summary = when {
            checked == 0 -> "No other devices answered on this Wi-Fi network."
            flagged.isEmpty() -> checked.toString() + " device" + (if (checked == 1) "" else "s") + " checked on this Wi-Fi network. Cameras that are offline, on another network, or store video locally will not show up."
            else -> flagged.size.toString() + " of " + checked + " devices look like cameras or smart devices worth checking. A flagged device can still be a legitimate camera or smart plug."
        }
        return RoomSweepResult(subnet, checked, flagged, others, verdict, summary, selfDev)
    }

    fun inspectNetwork(context: Context): NetworkSnapshot = LanScannerEngine(context).inspectCurrentNetwork()

    /** Finds devices on the local /24 network, then checks camera ports on each one. */
    suspend fun sweep(
        context: Context,
        snapshot: NetworkSnapshot,
        onProgress: (Int, Int) -> Unit,
    ): RoomSweepResult = sweepLive(context, snapshot) { prog ->
        onProgress(prog.probed, prog.total)
    }

    /** Full /24 sweep with live per-stage, per-host, and per-port telemetry. */
    suspend fun sweepLive(
        context: Context,
        snapshot: NetworkSnapshot,
        onProgress: (RoomSweepProgress) -> Unit,
    ): RoomSweepResult = withContext(Dispatchers.IO) {
        val totalHosts = 254
        onProgress(RoomSweepProgress("Checking gateway & subnet", 0, totalHosts, 0, emptyList()))
        val scanner = LanScannerEngine(context)
        onProgress(RoomSweepProgress("Running SSDP & mDNS discovery", 0, totalHosts, 0, emptyList()))
        val found: List<DiscoveredDevice> = scanner.scanLocalSubnet(snapshot) { scanned, total, partialDevices ->
            val preview = partialDevices.map { d ->
                classify(
                    ip = d.ip,
                    mac = d.macAddress,
                    hostname = d.hostname ?: d.ssdpBanner,
                    openPorts = d.openQuickPorts,
                    isSelf = d.isSelf,
                    isGateway = d.isGateway,
                    knownVendor = d.vendor?.let { v -> if (v.contains("Axis")) "Axis" else null },
                )
            }
            onProgress(
                RoomSweepProgress(
                    stage = "Probing local hosts",
                    probed = scanned,
                    total = total.coerceAtLeast(1),
                    devicesFound = preview.count { !it.isSelf },
                    liveDevices = preview.filterNot { it.isSelf },
                ),
            )
        }

        val liveLock = Any()
        val probedDevices = mutableListOf<RoomDevice>()
        onProgress(
            RoomSweepProgress(
                stage = "Checking camera ports (RTSP/HTTP)",
                probed = totalHosts,
                total = totalHosts,
                devicesFound = found.count { !it.isSelf },
                liveDevices = found.filterNot { it.isSelf }.map { d ->
                    classify(
                        ip = d.ip,
                        mac = d.macAddress,
                        hostname = d.hostname ?: d.ssdpBanner,
                        openPorts = d.openQuickPorts,
                        isSelf = d.isSelf,
                        isGateway = d.isGateway,
                        knownVendor = d.vendor?.let { v -> if (v.contains("Axis")) "Axis" else null },
                    )
                },
            ),
        )

        val devices = coroutineScope {
            found.map { d ->
                async {
                    val ports = if (d.isSelf) emptyList() else probeCameraPorts(d.ip)
                    val classified = classify(
                        ip = d.ip,
                        mac = d.macAddress,
                        hostname = d.hostname ?: d.ssdpBanner,
                        openPorts = (ports + d.openQuickPorts).distinct(),
                        isSelf = d.isSelf,
                        isGateway = d.isGateway,
                        knownVendor = d.vendor?.let { v -> if (v.contains("Axis")) "Axis" else null },
                    )
                    val snapList = synchronized(liveLock) {
                        probedDevices += classified
                        probedDevices.filterNot { it.isSelf }.sortedBy { LanValidator.ipSortKey(it.ip) }
                    }
                    onProgress(
                        RoomSweepProgress(
                            stage = "Checking camera ports (RTSP/HTTP)",
                            probed = totalHosts,
                            total = totalHosts,
                            devicesFound = snapList.size,
                            liveDevices = snapList,
                        ),
                    )
                    classified
                }
            }.awaitAll()
        }
        onProgress(
            RoomSweepProgress(
                stage = "Matching device vendors",
                probed = totalHosts,
                total = totalHosts,
                devicesFound = devices.count { !it.isSelf },
                liveDevices = devices.filterNot { it.isSelf },
            ),
        )
        buildResult(snapshot.subnetCidr, devices)
    }

    private fun probeCameraPorts(ip: String): List<Int> {
        if (!LanValidator.isRfc1918LanIp(ip)) return emptyList()
        return CAMERA_PORTS.filter { port ->
            try {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ip, port), 350)
                    true
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    // ── Magnetic sensor sweep ───────────────────────────────────────────────

    fun magnitude(x: Float, y: Float, z: Float): Float = sqrt(x * x + y * y + z * z)

    /** Change from the baseline, in µT. Uses the size of the change in either direction. */
    fun delta(magnitude: Float, baseline: Float?): Float =
        if (baseline == null) 0f else abs(magnitude - baseline)

    fun classifySpike(deltaUt: Float): SpikeLevel = when {
        deltaUt < 18f -> SpikeLevel.NORMAL
        deltaUt <= 45f -> SpikeLevel.ELEVATED
        else -> SpikeLevel.STRONG
    }

    /** Smooths noisy sensor readings with an exponential moving average. */
    fun smooth(previous: Float?, sample: Float, alpha: Float = 0.25f): Float =
        if (previous == null) sample else previous + alpha * (sample - previous)
}

enum class SpikeLevel(val label: String, val advice: String) {
    NORMAL("Normal", "Close to the room's background level."),
    ELEVATED("Elevated", "Something magnetic is nearby. Move slowly to find where it peaks."),
    STRONG("Strong Spike", "A strong magnet or powered device is very close. Take a closer look."),
}
