package app.wavepulse.wifi.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import app.wavepulse.wifi.domain.ChannelAnalyzer
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.WifiBand
import kotlin.random.Random

/**
 * Reads live Android Wi-Fi telemetry & nearby access points when permissions/Wi-Fi are available,
 * and gracefully generates realistic demo telemetry otherwise.
 */
class AndroidWifiMonitor(private val context: Context) {

    private val wifiManager: WifiManager? =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val rng = Random(System.currentTimeMillis())

    fun hasScanPermissions(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val nearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else true
        return fine || nearby
    }

    @SuppressLint("MissingPermission")
    fun readConnectedWifi(fallbackSsid: String = "WavePulse-Home"): ConnectedWifiInfo {
        val cm = connectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val linkProps = activeNetwork?.let { cm.getLinkProperties(it) }
        val onWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        val wm = wifiManager
        if (onWifi && wm != null) {
            val info: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                caps?.transportInfo as? WifiInfo ?: @Suppress("DEPRECATION") wm.connectionInfo
            } else {
                @Suppress("DEPRECATION") wm.connectionInfo
            }

            if (info != null && info.frequency > 0) {
                val rawSsid = info.ssid?.removePrefix("\"")?.removeSuffix("\"")
                    ?.takeIf { it.isNotBlank() && it != "<unknown ssid>" }
                val freq = info.frequency
                val channel = ChannelAnalyzer.frequencyToChannel(freq)
                val band = ChannelAnalyzer.frequencyToBand(freq)
                val linkSpeed = info.linkSpeed.coerceAtLeast(1)
                val tx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.txLinkSpeedMbps.takeIf { it > 0 } ?: linkSpeed
                } else linkSpeed
                val rx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    info.rxLinkSpeedMbps.takeIf { it > 0 } ?: linkSpeed
                } else linkSpeed
                val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    when (info.wifiStandard) {
                        ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                        ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 (802.11ax)"
                        ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                        ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                        else -> "Wi-Fi Legacy"
                    }
                } else "Wi-Fi 5/6"

                val ipv4 = linkProps?.linkAddresses
                    ?.firstOrNull { it.address.hostAddress?.contains('.') == true }
                    ?.address?.hostAddress
                    ?: @Suppress("DEPRECATION") NetworkFormatters.formatIntIp(info.ipAddress)

                @Suppress("DEPRECATION")
                val dhcp = runCatching { wm.dhcpInfo }.getOrNull()
                val gateway = linkProps?.routes?.firstOrNull { it.isDefaultRoute && it.gateway != null }
                    ?.gateway?.hostAddress
                    ?: dhcp?.gateway?.let { NetworkFormatters.formatIntIp(it) }
                    ?: "192.168.1.1"
                val dns = linkProps?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
                    .ifEmpty { listOf("1.1.1.1", "8.8.8.8") }
                val subnet = dhcp?.netmask?.takeIf { it != 0 }?.let { NetworkFormatters.formatIntIp(it) }
                    ?: "255.255.255.0"

                val security = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    when (info.currentSecurityType) {
                        WifiInfo.SECURITY_TYPE_SAE -> "WPA3-SAE"
                        WifiInfo.SECURITY_TYPE_PSK -> "WPA2-PSK"
                        WifiInfo.SECURITY_TYPE_OWE -> "Enhanced Open (OWE)"
                        WifiInfo.SECURITY_TYPE_OPEN -> "Open (Unsecured)"
                        WifiInfo.SECURITY_TYPE_WEP -> "WEP (Legacy)"
                        else -> "WPA2 / WPA3"
                    }
                } else "WPA2 / WPA3"

                return ConnectedWifiInfo(
                    ssid = rawSsid ?: fallbackSsid,
                    bssid = info.bssid ?: "02:00:00:00:00:00",
                    rssiDbm = info.rssi.coerceIn(-100, -25),
                    linkSpeedMbps = linkSpeed,
                    txSpeedMbps = tx,
                    rxSpeedMbps = rx,
                    frequencyMhz = freq,
                    channel = if (channel > 0) channel else 36,
                    band = band,
                    wifiStandard = standard,
                    security = security,
                    localIp = ipv4,
                    subnetMask = subnet,
                    gatewayIp = gateway,
                    dnsServers = dns,
                    isMetered = cm.isActiveNetworkMetered,
                    isLiveFromOs = true,
                    channelWidthMhz = if (band == WifiBand.BAND_2_4) 20 else 80
                )
            }
        }

        // Simulated fallback when running without live Wi-Fi or on an emulator
        val rssi = -48 + rng.nextInt(-3, 4)
        return ConnectedWifiInfo(
            ssid = fallbackSsid,
            bssid = "AC:15:A2:4D:8E:12",
            rssiDbm = rssi,
            linkSpeedMbps = 866 + rng.nextInt(-20, 45),
            txSpeedMbps = 780 + rng.nextInt(-20, 60),
            rxSpeedMbps = 866 + rng.nextInt(-15, 25),
            frequencyMhz = 5180,
            channel = 36,
            band = WifiBand.BAND_5,
            wifiStandard = "Wi-Fi 6 (802.11ax)",
            security = "WPA3-SAE / WPA2",
            localIp = "192.168.1.102",
            subnetMask = "255.255.255.0",
            gatewayIp = "192.168.1.1",
            dnsServers = listOf("1.1.1.1", "8.8.8.8"),
            isMetered = false,
            isLiveFromOs = false,
            channelWidthMhz = 80
        )
    }

    @SuppressLint("MissingPermission")
    fun scanNearbyNetworks(currentInfo: ConnectedWifiInfo): List<NearbyNetwork> {
        val wm = wifiManager
        if (hasScanPermissions() && wm != null) {
            runCatching { @Suppress("DEPRECATION") wm.startScan() }
            val results = runCatching { wm.scanResults }.getOrNull().orEmpty()
            if (results.isNotEmpty()) {
                return results.map { sr ->
                    val width = when (sr.channelWidth) {
                        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
                        ScanResult.CHANNEL_WIDTH_80MHZ -> 80
                        ScanResult.CHANNEL_WIDTH_160MHZ -> 160
                        ScanResult.CHANNEL_WIDTH_320MHZ -> 320
                        else -> 20
                    }
                    val sec = when {
                        sr.capabilities.contains("SAE", true) -> "WPA3-SAE"
                        sr.capabilities.contains("WPA2", true) -> "WPA2-PSK"
                        sr.capabilities.contains("WPA", true) -> "WPA"
                        sr.capabilities.contains("WEP", true) -> "WEP"
                        else -> "Open"
                    }
                    val apSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        sr.wifiSsid?.toString()?.removePrefix("\"")?.removeSuffix("\"")
                    } else {
                        @Suppress("DEPRECATION") sr.SSID
                    }
                    NearbyNetwork(
                        ssid = apSsid?.takeIf { it.isNotBlank() } ?: "Hidden Network",
                        bssid = sr.BSSID ?: "",
                        rssiDbm = sr.level,
                        frequencyMhz = sr.frequency,
                        channel = ChannelAnalyzer.frequencyToChannel(sr.frequency),
                        band = ChannelAnalyzer.frequencyToBand(sr.frequency),
                        channelWidthMhz = width,
                        security = sec,
                        isCurrent = sr.BSSID.equals(currentInfo.bssid, ignoreCase = true),
                        isLive = true
                    )
                }.sortedByDescending { it.rssiDbm }
            }
        }

        // Rich simulated RF environment for channel congestion visualizer
        return listOf(
            NearbyNetwork(currentInfo.ssid, currentInfo.bssid, currentInfo.rssiDbm, 5180, 36, WifiBand.BAND_5, 80, "WPA3-SAE", isCurrent = true),
            NearbyNetwork("Neighbor-Fiber5G", "50:C7:BF:11:42:9A", -62, 5200, 40, WifiBand.BAND_5, 80, "WPA2-PSK"),
            NearbyNetwork("Skyline_Mesh_5", "98:DA:C4:7B:03:2E", -74, 5745, 149, WifiBand.BAND_5, 80, "WPA3-SAE"),
            NearbyNetwork("StudioApt_5G", "04:D4:C4:30:F1:5C", -69, 5180, 36, WifiBand.BAND_5, 40, "WPA2-PSK"),
            NearbyNetwork("CoffeeHouse_Free", "18:E8:29:AA:08:11", -81, 5785, 157, WifiBand.BAND_5, 40, "Open"),
            NearbyNetwork("${currentInfo.ssid}-2G", "AC:15:A2:4D:8E:11", -44, 2462, 11, WifiBand.BAND_2_4, 20, "WPA3-SAE", isCurrent = true),
            NearbyNetwork("Airtel_Xstream_2.4", "50:C7:BF:12:88:01", -55, 2412, 1, WifiBand.BAND_2_4, 20, "WPA2-PSK"),
            NearbyNetwork("JioFiber-Home2G", "98:DA:C4:54:21:0C", -58, 2437, 6, WifiBand.BAND_2_4, 40, "WPA2-PSK"),
            NearbyNetwork("Apt402_WiFi", "04:D4:C4:88:09:DF", -63, 2437, 6, WifiBand.BAND_2_4, 20, "WPA2-PSK"),
            NearbyNetwork("TP-Link_Kitchen", "AC:15:A2:01:44:7B", -67, 2412, 1, WifiBand.BAND_2_4, 20, "WPA2-PSK"),
            NearbyNetwork("SmartDoorbell_Cam", "24:0A:C4:11:9A:02", -71, 2427, 4, WifiBand.BAND_2_4, 20, "WPA2-PSK"),
            NearbyNetwork("Printer_Direct", "3C:D9:2B:60:11:A8", -76, 2462, 11, WifiBand.BAND_2_4, 20, "WPA2-PSK")
        ).sortedByDescending { it.rssiDbm }
    }
}
