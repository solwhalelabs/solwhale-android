package com.solwhalelabs.app.tools.wifiradar

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import java.net.Inet4Address
import java.net.NetworkInterface

enum class RouterCheckTone { OK, CHECK, RISK }

data class RouterCheckItem(
    val id: String,
    val title: String,
    val value: String,
    val detail: String,
    val tone: RouterCheckTone,
)

data class WifiRouterSnapshot(
    val connected: Boolean,
    val isWifi: Boolean,
    val ssid: String?,
    val securityLabel: String,
    val isOpenOrWeak: Boolean,
    val localIp: String?,
    val gatewayIp: String?,
    val dnsServers: List<String>,
    val privateDnsActive: Boolean,
    val nearbyNetworkCount: Int,
    val duplicateSsidCount: Int,
)

data class WifiRouterReport(
    val headline: String,
    val summary: String,
    val overallTone: RouterCheckTone,
    val items: List<RouterCheckItem>,
)

object WifiRouterCheckEngine {

    /** Pure-Kotlin evaluator for live on-device Wi-Fi & Router checks. */
    fun evaluate(snap: WifiRouterSnapshot): WifiRouterReport {
        val items = mutableListOf<RouterCheckItem>()

        // 1. Connected Network
        val netItem = when {
            !snap.connected -> RouterCheckItem(
                id = "network",
                title = "Connected network",
                value = "Offline",
                detail = "No active Wi-Fi or mobile connection detected.",
                tone = RouterCheckTone.CHECK,
            )
            !snap.isWifi -> RouterCheckItem(
                id = "network",
                title = "Connected network",
                value = "Mobile data",
                detail = "Connect to a Wi-Fi network to inspect router and local LAN settings.",
                tone = RouterCheckTone.OK,
            )
            else -> {
                val name = snap.ssid?.takeIf { it.isNotBlank() && it != "<unknown ssid>" } ?: "Wi-Fi connected"
                RouterCheckItem(
                    id = "network",
                    title = "Connected network",
                    value = name,
                    detail = if (snap.isOpenOrWeak) "Unencrypted or weak Wi-Fi detected." else "Active local Wi-Fi link.",
                    tone = if (snap.isOpenOrWeak) RouterCheckTone.RISK else RouterCheckTone.OK,
                )
            }
        }
        items += netItem

        // 2. Encryption & Security
        val secItem = when {
            !snap.isWifi -> RouterCheckItem(
                id = "encryption",
                title = "Encryption & security",
                value = "Cellular",
                detail = "Mobile carrier link active instead of local Wi-Fi.",
                tone = RouterCheckTone.OK,
            )
            snap.isOpenOrWeak -> RouterCheckItem(
                id = "encryption",
                title = "Encryption & security",
                value = snap.securityLabel,
                detail = "Traffic on open or WEP Wi-Fi can be snooped locally. Switch to WPA2/WPA3.",
                tone = RouterCheckTone.RISK,
            )
            else -> RouterCheckItem(
                id = "encryption",
                title = "Encryption & security",
                value = snap.securityLabel,
                detail = "Encrypted Wi-Fi link active.",
                tone = RouterCheckTone.OK,
            )
        }
        items += secItem

        // 3. Local IP & Router Gateway
        val gw = snap.gatewayIp?.takeIf { it.isNotBlank() }
        val ip = snap.localIp?.takeIf { it.isNotBlank() }
        items += RouterCheckItem(
            id = "gateway",
            title = "Local IP & router gateway",
            value = listOfNotNull(ip, gw?.let { "GW $it" }).joinToString(" · ").ifBlank { "Unavailable" },
            detail = if (gw != null) "Router gateway detected at $gw." else "No local router gateway reported on this link.",
            tone = if (ip != null) RouterCheckTone.OK else RouterCheckTone.CHECK,
        )

        // 4. DNS Resolver
        val dnsText = snap.dnsServers.take(2).joinToString(", ").ifBlank { "System default" }
        items += RouterCheckItem(
            id = "dns",
            title = "DNS resolver",
            value = if (snap.privateDnsActive) "Encrypted DNS (DoT)" else dnsText,
            detail = if (snap.privateDnsActive) {
                "Encrypted DNS-over-TLS is enabled on this device."
            } else {
                "Using $dnsText. Turn on DNS-over-TLS in Android Network settings for extra protection."
            },
            tone = if (snap.privateDnsActive) RouterCheckTone.OK else RouterCheckTone.CHECK,
        )

        // 5. Nearby & LAN Exposure
        items += RouterCheckItem(
            id = "lan",
            title = "Nearby & LAN exposure",
            value = if (snap.nearbyNetworkCount > 0) "${snap.nearbyNetworkCount} nearby APs" else "Quiet airspace",
            detail = if (snap.nearbyNetworkCount > 15) {
                "Crowded Wi-Fi area with many nearby access points."
            } else {
                "Normal local Wi-Fi density around this device."
            },
            tone = if (snap.nearbyNetworkCount > 20) RouterCheckTone.CHECK else RouterCheckTone.OK,
        )

        // 6. Evil-Twin Wi-Fi Check
        val twinTone = when {
            snap.duplicateSsidCount > 1 -> RouterCheckTone.RISK
            snap.duplicateSsidCount == 1 -> RouterCheckTone.CHECK
            else -> RouterCheckTone.OK
        }
        items += RouterCheckItem(
            id = "eviltwin",
            title = "Evil-Twin Wi-Fi check",
            value = if (snap.duplicateSsidCount > 0) "${snap.duplicateSsidCount} duplicate SSID(s)" else "No clone spotted",
            detail = if (snap.duplicateSsidCount > 0) {
                "Multiple access points share a network name nearby. Double-check before connecting."
            } else {
                "No duplicate Wi-Fi clone detected in the current scan."
            },
            tone = twinTone,
        )

        val riskCount = items.count { it.tone == RouterCheckTone.RISK }
        val checkCount = items.count { it.tone == RouterCheckTone.CHECK }
        val overall = when {
            riskCount > 0 -> RouterCheckTone.RISK
            checkCount > 0 -> RouterCheckTone.CHECK
            else -> RouterCheckTone.OK
        }
        val headline = when (overall) {
            RouterCheckTone.OK -> "Network looks clean"
            RouterCheckTone.CHECK -> "$checkCount item${if (checkCount == 1) "" else "s"} to review"
            RouterCheckTone.RISK -> "$riskCount network risk${if (riskCount == 1) "" else "s"} spotted"
        }
        val okCount = items.count { it.tone == RouterCheckTone.OK }
        val summary = when {
            riskCount == 0 && checkCount == 0 -> "All " + items.size + " live checks clear."
            else -> "$okCount of " + items.size + " clear · $riskCount risk" + (if (riskCount == 1) "" else "s") + ", $checkCount to review."
        }
        return WifiRouterReport(headline, summary, overall, items)
    }

    /** Captures a real on-device Wi-Fi & Router snapshot without ever throwing. */
    fun captureLiveSnapshot(context: Context): WifiRouterSnapshot {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = runCatching { cm?.activeNetwork }.getOrNull()
        val caps = runCatching { activeNet?.let { cm?.getNetworkCapabilities(it) } }.getOrNull()
        val linkProps = runCatching { activeNet?.let { cm?.getLinkProperties(it) } }.getOrNull()
        val connected = caps != null
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        @Suppress("DEPRECATION")
        val rawSsid = runCatching { wm?.connectionInfo?.ssid?.trim('"') }.getOrNull()
        val localIp = runCatching {
            linkProps?.linkAddresses
                ?.mapNotNull { it.address as? Inet4Address }
                ?.firstOrNull { !it.isLoopbackAddress }
                ?.hostAddress
                ?: NetworkInterface.getNetworkInterfaces()?.toList()
                    ?.flatMap { it.inetAddresses.toList() }
                    ?.filterIsInstance<Inet4Address>()
                    ?.firstOrNull { !it.isLoopbackAddress && it.isSiteLocalAddress }
                    ?.hostAddress
        }.getOrNull()

        val gatewayIp = runCatching {
            linkProps?.routes
                ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
                ?.gateway
                ?.hostAddress
        }.getOrNull()

        val dnsServers = runCatching {
            linkProps?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
        }.getOrDefault(emptyList())

        val privateDnsActive = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                linkProps?.isPrivateDnsActive == true
            } else {
                false
            }
        }.getOrDefault(false)

        val scanResults = runCatching { wm?.scanResults.orEmpty() }.getOrDefault(emptyList())
        val ssidCounts = mutableMapOf<String, Int>()
        var openOrWeak = false
        var securityLabel = if (isWifi) "Unavailable (enable Location to scan)" else "Cellular"

        scanResults.forEach { sr ->
            @Suppress("DEPRECATION")
            val name = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.trim('"').orEmpty()
            } else {
                sr.SSID.orEmpty()
            }
            if (name.isNotBlank()) {
                ssidCounts[name] = (ssidCounts[name] ?: 0) + 1
                if (name == rawSsid) {
                    val capStr = sr.capabilities.orEmpty().uppercase()
                    when {
                        capStr.contains("WPA3") || capStr.contains("SAE") -> {
                            securityLabel = "WPA3"
                            openOrWeak = false
                        }
                        capStr.contains("WPA2") || capStr.contains("RSN") -> {
                            securityLabel = "WPA2"
                            openOrWeak = false
                        }
                        capStr.contains("WEP") -> {
                            securityLabel = "WEP (weak)"
                            openOrWeak = true
                        }
                        !capStr.contains("WPA") && !capStr.contains("EAP") -> {
                            securityLabel = "Open (unencrypted)"
                            openOrWeak = true
                        }
                    }
                }
            }
        }

        val duplicateSsidCount = ssidCounts.values.count { it > 1 }
        return WifiRouterSnapshot(
            connected = connected,
            isWifi = isWifi,
            ssid = rawSsid,
            securityLabel = securityLabel,
            isOpenOrWeak = openOrWeak,
            localIp = localIp,
            gatewayIp = gatewayIp,
            dnsServers = dnsServers,
            privateDnsActive = privateDnsActive,
            nearbyNetworkCount = scanResults.size,
            duplicateSsidCount = duplicateSsidCount,
        )
    }
}
