package com.solwhalelabs.app.tools.wifiradar

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger

class LanScannerEngine(private val context: Context) {

    fun inspectCurrentNetwork(): NetworkSnapshot {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

        val activeNetwork = runCatching { cm?.activeNetwork }.getOrNull()
        val caps = activeNetwork?.let { cm?.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val isCaptivePortal = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) == true
        val linkProps = activeNetwork?.let { cm?.getLinkProperties(it) }

        var localIp = linkProps?.linkAddresses
            ?.map { it.address }
            ?.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
            ?.hostAddress

        var gatewayIp = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway
            ?.hostAddress

        val dnsServers = linkProps?.dnsServers
            ?.mapNotNull { it.hostAddress }
            ?.distinct()
            .orEmpty()

        @Suppress("DEPRECATION")
        val wifiInfo = runCatching { wm?.connectionInfo }.getOrNull()
        val linkSpeed = wifiInfo?.linkSpeed?.takeIf { it > 0 }

        if (localIp == null && wifiInfo != null && wifiInfo.ipAddress != 0) {
            localIp = LanValidator.intToIpv4LittleEndian(wifiInfo.ipAddress)
        }
        if (gatewayIp == null && wm != null) {
            @Suppress("DEPRECATION")
            val dhcpGateway = runCatching { wm.dhcpInfo?.gateway ?: 0 }.getOrDefault(0)
            if (dhcpGateway != 0) {
                gatewayIp = LanValidator.intToIpv4LittleEndian(dhcpGateway)
            }
        }

        val securityTypeCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && wifiInfo != null) {
            runCatching { wifiInfo.currentSecurityType }.getOrNull()
        } else {
            null
        }

        val subnetCidr = localIp?.let { LanValidator.subnetCidr24(it) }

        return NetworkSnapshot(
            isWifiConnected = isWifi,
            localIp = localIp,
            subnetCidr = subnetCidr,
            gatewayIp = gatewayIp,
            dnsServers = dnsServers,
            linkSpeedMbps = linkSpeed,
            securityTypeCode = securityTypeCode,
            isCaptivePortal = isCaptivePortal,
        )
    }

    suspend fun scanLocalSubnet(
        snapshot: NetworkSnapshot,
        onProgress: (scanned: Int, total: Int, devices: List<DiscoveredDevice>) -> Unit,
    ): List<DiscoveredDevice> = withContext(Dispatchers.IO) {
        val localIp = snapshot.localIp ?: return@withContext emptyList()
        val hosts = LanValidator.generateSlash24Hosts(localIp)
        if (hosts.isEmpty()) return@withContext emptyList()

        val arpMap = readLocalArpTableCleanly()
        val ssdpMap = discoverSsdpDevices(timeoutMs = 1400)
        val mdnsMap = discoverMdnsDevices(timeoutMs = 900)

        val semaphore = Semaphore(36)
        val scannedCounter = AtomicInteger(0)
        val foundLock = Any()
        val foundDevices = ArrayList<DiscoveredDevice>()

        coroutineScope {
            hosts.map { ip ->
                async {
                    semaphore.withPermit {
                        if (!isActive) return@withPermit
                        val isSelf = ip == localIp
                        val isGateway = ip == snapshot.gatewayIp
                        val ssdpInfo = ssdpMap[ip]
                        val mdnsName = mdnsMap[ip]
                        val mac = arpMap[ip]

                        val openQuickPorts = if (isSelf) {
                            emptyList()
                        } else {
                            probeQuickPorts(ip, timeoutMs = 170)
                        }

                        val reachable = isSelf || isGateway || ssdpInfo != null || mdnsName != null || mac != null ||
                            openQuickPorts.isNotEmpty() || isHostReachable(ip, timeoutMs = 170)

                        if (reachable) {
                            val ouiEntry = OuiVendorDb.lookup(mac)
                            val hostname = resolveReverseHostname(ip) ?: mdnsName
                            val category = PortRiskCatalog.classifyDeviceCategory(
                                isGateway = isGateway,
                                openPorts = openQuickPorts,
                                ouiHint = ouiEntry?.categoryHint,
                                hostname = hostname,
                                ssdpHint = ssdpInfo?.categoryHint,
                            )
                            val device = DiscoveredDevice(
                                ip = ip,
                                hostname = hostname,
                                macAddress = mac,
                                vendor = ouiEntry?.vendor,
                                category = category,
                                openQuickPorts = openQuickPorts,
                                ssdpBanner = ssdpInfo?.summaryBanner,
                                isGateway = isGateway,
                                isSelf = isSelf,
                            )
                            val snapshotList = synchronized(foundLock) {
                                foundDevices.add(device)
                                foundDevices.sortedWith(
                                    compareByDescending<DiscoveredDevice> { it.isGateway }
                                        .thenByDescending { it.isSelf }
                                        .thenBy { LanValidator.ipSortKey(it.ip) }
                                )
                            }
                            onProgress(scannedCounter.incrementAndGet(), hosts.size, snapshotList)
                        } else {
                            val count = scannedCounter.incrementAndGet()
                            if (count % 8 == 0 || count == hosts.size) {
                                val snapshotList = synchronized(foundLock) { foundDevices.toList() }
                                onProgress(count, hosts.size, snapshotList)
                            }
                        }
                    }
                }
            }.awaitAll()
        }

        synchronized(foundLock) {
            foundDevices.sortedWith(
                compareByDescending<DiscoveredDevice> { it.isGateway }
                    .thenByDescending { it.isSelf }
                    .thenBy { LanValidator.ipSortKey(it.ip) }
            )
        }
    }

    suspend fun scanHostPorts(targetIp: String): PortCheckResult = withContext(Dispatchers.IO) {
        require(LanValidator.isRfc1918LanIp(targetIp)) {
            "Only local RFC1918 LAN IPv4 addresses (10.x, 172.16-31.x, 192.168.x) can be checked."
        }
        val startMs = System.currentTimeMillis()
        val ports = PortRiskCatalog.allCheckedPortNumbers()

        val openSpecs = coroutineScope {
            ports.map { port ->
                async {
                    if (isTcpPortOpen(targetIp, port, timeoutMs = 420)) {
                        PortRiskCatalog.classifyPort(port)
                    } else {
                        null
                    }
                }
            }.awaitAll().filterNotNull()
        }.sortedBy { it.severity.ordinal }

        PortCheckResult(
            targetIp = targetIp,
            checkedPorts = ports,
            openRisks = openSpecs,
            durationMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
        )
    }

    private fun probeQuickPorts(ip: String, timeoutMs: Int): List<Int> {
        val open = ArrayList<Int>()
        for (port in PortRiskCatalog.QUICK_DISCOVERY_PORTS) {
            if (isTcpPortOpen(ip, port, timeoutMs)) {
                open.add(port)
            }
        }
        return open
    }

    private fun isTcpPortOpen(ip: String, port: Int, timeoutMs: Int): Boolean {
        return try {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(ip, port), timeoutMs)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun isHostReachable(ip: String, timeoutMs: Int): Boolean {
        return try {
            InetAddress.getByName(ip).isReachable(timeoutMs)
        } catch (_: Exception) {
            false
        }
    }

    private fun resolveReverseHostname(ip: String): String? {
        return try {
            val host = InetAddress.getByName(ip).canonicalHostName
            if (host.isNullOrBlank() || host == ip) null else host
        } catch (_: Exception) {
            null
        }
    }

    /** Android 10+ blocks /proc/net/arp via SELinux; rely on SSDP, mDNS/hostname, HTTP banners, and open ports instead. */
    private fun readLocalArpTableCleanly(): Map<String, String> = emptyMap()

    private fun discoverSsdpDevices(timeoutMs: Int): Map<String, SsdpDeviceInfo> {
        val discovered = HashMap<String, SsdpDeviceInfo>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 350
                val payload = SsdpParser.M_SEARCH_PAYLOAD.toByteArray(Charsets.UTF_8)
                val group = InetAddress.getByName(SsdpParser.MULTICAST_GROUP)
                val request = DatagramPacket(payload, payload.size, group, SsdpParser.MULTICAST_PORT)
                socket.send(request)

                val deadline = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(2048)
                while (System.currentTimeMillis() < deadline) {
                    val responsePacket = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(responsePacket)
                        val senderIp = responsePacket.address?.hostAddress ?: continue
                        if (!LanValidator.isRfc1918LanIp(senderIp)) continue
                        val text = String(responsePacket.data, 0, responsePacket.length, Charsets.UTF_8)
                        val parsed = SsdpParser.parseResponse(text)
                        if (parsed != null && !discovered.containsKey(senderIp)) {
                            discovered[senderIp] = parsed
                        }
                    } catch (_: Exception) {
                        // Socket timeout slice; continue until deadline
                    }
                }
            }
        }
        return discovered
    }

    /** Lightweight mDNS PTR query (224.0.0.251:5353) to discover local Wi-Fi cameras and IoT hosts. */
    private fun discoverMdnsDevices(timeoutMs: Int): Map<String, String> {
        val discovered = HashMap<String, String>()
        runCatching {
            DatagramSocket().use { socket ->
                socket.soTimeout = 250
                // Standard DNS query for _services._dns-sd._udp.local (PTR)
                val query = byteArrayOf(
                    0x00, 0x00, 0x00, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
                    0x09, '_'.code.toByte(), 's'.code.toByte(), 'e'.code.toByte(), 'r'.code.toByte(),
                    'v'.code.toByte(), 'i'.code.toByte(), 'c'.code.toByte(), 'e'.code.toByte(), 's'.code.toByte(),
                    0x07, '_'.code.toByte(), 'd'.code.toByte(), 'n'.code.toByte(), 's'.code.toByte(),
                    '-'.code.toByte(), 's'.code.toByte(), 'd'.code.toByte(),
                    0x04, '_'.code.toByte(), 'u'.code.toByte(), 'd'.code.toByte(), 'p'.code.toByte(),
                    0x05, 'l'.code.toByte(), 'o'.code.toByte(), 'c'.code.toByte(), 'a'.code.toByte(), 'l'.code.toByte(),
                    0x00, 0x00, 0x0c, 0x00, 0x01,
                )
                val group = InetAddress.getByName("224.0.0.251")
                socket.send(DatagramPacket(query, query.size, group, 5353))
                val deadline = System.currentTimeMillis() + timeoutMs
                val buffer = ByteArray(1536)
                while (System.currentTimeMillis() < deadline) {
                    val packet = DatagramPacket(buffer, buffer.size)
                    try {
                        socket.receive(packet)
                        val senderIp = packet.address?.hostAddress ?: continue
                        if (!LanValidator.isRfc1918LanIp(senderIp)) continue
                        if (!discovered.containsKey(senderIp)) {
                            val ascii = String(packet.data, 0, packet.length, Charsets.ISO_8859_1)
                                .replace(Regex("[^A-Za-z0-9._-]"), " ")
                                .trim()
                            val token = ascii.split(Regex("\\s+"))
                                .firstOrNull { it.length >= 4 && (it.contains(".local") || it.contains("_tcp") || it.contains("cam", true)) }
                            discovered[senderIp] = token?.take(42) ?: "mDNS device"
                        }
                    } catch (_: Exception) {
                        // Timeout slice; continue until deadline
                    }
                }
            }
        }
        return discovered
    }
}
