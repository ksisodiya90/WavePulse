package app.wavepulse.wifi.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.MloLink
import android.net.wifi.ScanResult
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import app.wavepulse.wifi.domain.ChannelAnalyzer
import app.wavepulse.wifi.domain.IeDecoder
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.model.DecodedIeInfo
import app.wavepulse.wifi.model.MloLinkInfo
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.ScanThrottleStatus
import app.wavepulse.wifi.model.WifiBand
import app.wavepulse.wifi.model.WifiReadiness
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.net.Inet4Address
import java.net.Inet6Address
import kotlin.coroutines.resume

/**
 * Real-only Android Wi-Fi monitor using:
 * - ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) on Android 12+ (API 31+)
 *   to obtain unredacted SSID, BSSID, RSSI, Tx/Rx speeds, standard, and security type.
 * - LinkProperties for real IPv4, IPv6, prefix length/subnet mask, default gateway, DNS.
 * - WifiManager.SCAN_RESULTS_AVAILABLE_ACTION receiver for fresh nearby AP scans and real channel width.
 * Never fabricates demo Wi-Fi telemetry or fake nearby networks.
 */
class AndroidWifiMonitor(private val context: Context) {

    private val appContext = context.applicationContext
    private val wifiManager: WifiManager? =
        appContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val locationManager: LocationManager? =
        appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    @Volatile
    private var latestCallbackNetwork: Network? = null

    @Volatile
    private var latestCallbackWifiInfo: WifiInfo? = null

    @Volatile
    private var latestCallbackCaps: NetworkCapabilities? = null

    @Volatile
    private var latestCallbackLinks: LinkProperties? = null

    /**
     * Returns the connected Wi-Fi Network so local router requests stay on the LAN interface
     * even when mobile data, dual-network acceleration, or Private DNS are enabled.
     */
    fun getWifiNetwork(): Network? {
        val cm = connectivityManager ?: return null
        val active = cm.activeNetwork
        if (active != null && cm.getNetworkCapabilities(active)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            return active
        }
        val cb = latestCallbackNetwork
        if (cb != null && cm.getNetworkCapabilities(cb)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
            return cb
        }
        @Suppress("DEPRECATION")
        return runCatching {
            cm.allNetworks.firstOrNull { net ->
                cm.getNetworkCapabilities(net)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
            }
        }.getOrNull()
    }

    fun checkReadiness(): WifiReadiness {
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val nearby = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else true
        val locOn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { locationManager?.isLocationEnabled == true }.getOrDefault(false)
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                    locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
            }.getOrDefault(false)
        }
        val wifiOn = runCatching { wifiManager?.isWifiEnabled == true }.getOrDefault(false)
        val cm = connectivityManager
        val activeCaps = cm?.activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val connected = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            latestCallbackCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        return WifiReadiness(
            hasFineLocation = fine,
            hasNearbyWifi = nearby,
            isLocationEnabled = locOn,
            isWifiEnabled = wifiOn,
            isWifiConnected = connected
        )
    }

    /**
     * Subscribes to live Wi-Fi capability & link changes with FLAG_INCLUDE_LOCATION_INFO on API 31+
     * so Android exposes real SSID/BSSID instead of <unknown ssid>.
     */
    fun observeConnectedWifi(): Flow<Unit> = callbackFlow {
        val cm = connectivityManager
        if (cm == null) {
            close()
            return@callbackFlow
        }

        val callback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) {
                    latestCallbackNetwork = network
                    latestCallbackLinks = cm.getLinkProperties(network)
                    trySend(Unit)
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    latestCallbackNetwork = network
                    latestCallbackCaps = caps
                    (caps.transportInfo as? WifiInfo)?.let { latestCallbackWifiInfo = it }
                    latestCallbackLinks = cm.getLinkProperties(network)
                    trySend(Unit)
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    latestCallbackNetwork = network
                    latestCallbackLinks = linkProperties
                    trySend(Unit)
                }

                override fun onLost(network: Network) {
                    if (latestCallbackNetwork == network) latestCallbackNetwork = null
                    latestCallbackCaps = null
                    latestCallbackWifiInfo = null
                    latestCallbackLinks = null
                    trySend(Unit)
                }
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    latestCallbackNetwork = network
                    latestCallbackLinks = cm.getLinkProperties(network)
                    trySend(Unit)
                }

                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    latestCallbackNetwork = network
                    latestCallbackCaps = caps
                    latestCallbackLinks = cm.getLinkProperties(network)
                    trySend(Unit)
                }

                override fun onLinkPropertiesChanged(network: Network, linkProperties: LinkProperties) {
                    latestCallbackNetwork = network
                    latestCallbackLinks = linkProperties
                    trySend(Unit)
                }

                override fun onLost(network: Network) {
                    if (latestCallbackNetwork == network) latestCallbackNetwork = null
                    latestCallbackCaps = null
                    latestCallbackLinks = null
                    trySend(Unit)
                }
            }
        }

        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()

        runCatching { cm.registerNetworkCallback(request, callback) }
        trySend(Unit)

        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }

    @SuppressLint("MissingPermission")
    fun readConnectedWifi(gatewayBanner: String? = null): ConnectedWifiInfo? {
        val cm = connectivityManager ?: return null
        val wm = wifiManager ?: return null

        val activeNetwork = cm.activeNetwork
        val activeCaps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        val onWifiActive = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        val caps = if (onWifiActive) activeCaps else latestCallbackCaps
        val linkProps = if (onWifiActive) cm.getLinkProperties(activeNetwork!!) else latestCallbackLinks

        if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) != true) {
            return null
        }

        // Prefer unredacted WifiInfo delivered by NetworkCallback(FLAG_INCLUDE_LOCATION_INFO)
        val callbackInfo = latestCallbackWifiInfo
        val syncInfo: WifiInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            (caps.transportInfo as? WifiInfo) ?: @Suppress("DEPRECATION") wm.connectionInfo
        } else {
            @Suppress("DEPRECATION") wm.connectionInfo
        }
        val info: WifiInfo = when {
            callbackInfo != null && isUsableSsid(callbackInfo.ssid) -> callbackInfo
            syncInfo != null && isUsableSsid(syncInfo.ssid) -> syncInfo
            callbackInfo != null && callbackInfo.frequency > 0 -> callbackInfo
            syncInfo != null && syncInfo.frequency > 0 -> syncInfo
            else -> return null
        }

        val rawSsid = info.ssid?.removePrefix("\"")?.removeSuffix("\"")
        val ssidRedacted = rawSsid.isNullOrBlank() || rawSsid == "<unknown ssid>"
        val readiness = checkReadiness()
        val displaySsid = when {
            !ssidRedacted -> rawSsid!!
            !readiness.hasFineLocation -> "Grant Location for SSID"
            !readiness.isLocationEnabled -> "Turn On Location for SSID"
            else -> "Hidden / Unknown SSID"
        }

        val bssid = info.bssid?.takeIf { it.isNotBlank() && it != "02:00:00:00:00:00" }
            ?: if (ssidRedacted) "Hidden by Android" else "Unavailable"

        val freq = info.frequency.takeIf { it > 0 } ?: 0
        val channel = ChannelAnalyzer.frequencyToChannel(freq)
        val band = ChannelAnalyzer.frequencyToBand(freq)
        val rssi = info.rssi.coerceIn(-127, 0)
        val bars = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { wm.calculateSignalLevel(rssi).coerceIn(0, 4) }.getOrDefault(0)
        } else {
            @Suppress("DEPRECATION")
            WifiManager.calculateSignalLevel(rssi, 5).coerceIn(0, 4)
        }

        val linkSpeed = info.linkSpeed.coerceAtLeast(0)
        val tx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.txLinkSpeedMbps.takeIf { it > 0 } ?: linkSpeed
        } else linkSpeed
        val rx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            info.rxLinkSpeedMbps.takeIf { it > 0 } ?: linkSpeed
        } else linkSpeed
        val maxTx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            info.maxSupportedTxLinkSpeedMbps.takeIf { it > 0 }
        } else null
        val maxRx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            info.maxSupportedRxLinkSpeedMbps.takeIf { it > 0 }
        } else null

        val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            when (info.wifiStandard) {
                ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7 (802.11be)"
                ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6 (802.11ax)"
                ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5 (802.11ac)"
                ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4 (802.11n)"
                ScanResult.WIFI_STANDARD_LEGACY -> "802.11a/b/g"
                else -> "Unknown"
            }
        } else "Wi-Fi (pre-API 30)"

        val security = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            when (info.currentSecurityType) {
                WifiInfo.SECURITY_TYPE_SAE -> "WPA3-SAE"
                WifiInfo.SECURITY_TYPE_PSK -> "WPA2-PSK"
                WifiInfo.SECURITY_TYPE_OWE -> "Enhanced Open (OWE)"
                WifiInfo.SECURITY_TYPE_OPEN -> "Open (Unsecured)"
                WifiInfo.SECURITY_TYPE_WEP -> "WEP (Legacy)"
                WifiInfo.SECURITY_TYPE_EAP, WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE, WifiInfo.SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT -> "WPA Enterprise (EAP)"
                else -> "Unknown"
            }
        } else {
            "Check AP Scan"
        }

        val ipv4Link = linkProps?.linkAddresses?.firstOrNull { it.address is Inet4Address }
        val ipv4 = ipv4Link?.address?.hostAddress
            ?: @Suppress("DEPRECATION") NetworkFormatters.formatIntIp(info.ipAddress)
        val prefixLen = ipv4Link?.prefixLength ?: 24
        val subnetFromPrefix = prefixLengthToMask(prefixLen)

        val ipv6List = linkProps?.linkAddresses
            ?.mapNotNull { la ->
                val addr = la.address
                if (addr is Inet6Address && !addr.isLinkLocalAddress) {
                    addr.hostAddress?.substringBefore("%")
                } else null
            }.orEmpty()

        @Suppress("DEPRECATION")
        val dhcp = runCatching { wm.dhcpInfo }.getOrNull()
        val gateway = linkProps?.routes
            ?.firstOrNull { it.isDefaultRoute && it.gateway is Inet4Address }
            ?.gateway?.hostAddress
            ?: dhcp?.gateway?.takeIf { it != 0 }?.let { NetworkFormatters.formatIntIp(it) }
            ?: "Unknown"
        val dhcpServer = dhcp?.serverAddress?.takeIf { it != 0 }?.let { NetworkFormatters.formatIntIp(it) }
        val leaseSec = dhcp?.leaseDuration?.takeIf { it > 0 }
        val dns = linkProps?.dnsServers?.mapNotNull { it.hostAddress }.orEmpty()
            .ifEmpty {
                buildList {
                    dhcp?.dns1?.takeIf { it != 0 }?.let { add(NetworkFormatters.formatIntIp(it)) }
                    dhcp?.dns2?.takeIf { it != 0 }?.let { add(NetworkFormatters.formatIntIp(it)) }
                }
            }
        val subnet = subnetFromPrefix
            ?: dhcp?.netmask?.takeIf { it != 0 }?.let { NetworkFormatters.formatIntIp(it) }
            ?: "255.255.255.0"

        // Read actual channel width from cached scan results matching connected BSSID
        val matchedWidth = if (readiness.canReadSsidAndScan && bssid != "Hidden by Android" && bssid != "Unavailable") {
            runCatching {
                wm.scanResults.firstOrNull { it.BSSID.equals(bssid, ignoreCase = true) }
                    ?.let { mapChannelWidth(it.channelWidth) }
            }.getOrNull()
        } else null

        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val captive = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)
        val vpnActive = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val privateDnsActive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.isPrivateDnsActive == true
        } else false
        val privateDnsServer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            linkProps?.privateDnsServerName?.takeIf { it.isNotBlank() }
        } else null
        val mtu = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            linkProps?.mtu?.takeIf { it > 0 }
        } else null
        val proxyHost = linkProps?.httpProxy?.host?.takeIf { it.isNotBlank() }
        val mloLinks = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                info.affiliatedMloLinks.map { link ->
                    val linkBand = when (link.band) {
                        ScanResult.WIFI_BAND_24_GHZ -> "2.4 GHz"
                        ScanResult.WIFI_BAND_5_GHZ -> "5 GHz"
                        ScanResult.WIFI_BAND_6_GHZ -> "6 GHz"
                        else -> "Band ${link.band}"
                    }
                    val st = when (link.state) {
                        MloLink.MLO_LINK_STATE_ACTIVE -> "Active"
                        MloLink.MLO_LINK_STATE_IDLE -> "Idle"
                        else -> "Unassociated"
                    }
                    MloLinkInfo(
                        bandLabel = linkBand,
                        channel = link.channel,
                        rssiDbm = link.rssi,
                        stateLabel = st
                    )
                }
            }.getOrDefault(emptyList())
        } else emptyList()

        return ConnectedWifiInfo(
            ssid = displaySsid,
            bssid = bssid,
            ssidRedacted = ssidRedacted,
            rssiDbm = rssi,
            signalBars = bars,
            linkSpeedMbps = linkSpeed,
            txSpeedMbps = tx,
            rxSpeedMbps = rx,
            maxTxSpeedMbps = maxTx,
            maxRxSpeedMbps = maxRx,
            frequencyMhz = freq,
            channel = channel,
            band = band,
            wifiStandard = standard,
            security = security,
            localIp = ipv4,
            ipv6Addresses = ipv6List,
            subnetMask = subnet,
            prefixLength = prefixLen,
            gatewayIp = gateway,
            dhcpServerIp = dhcpServer,
            leaseDurationSec = leaseSec,
            dnsServers = dns,
            isMetered = cm.isActiveNetworkMetered,
            internetValidated = validated,
            isCaptivePortal = captive,
            gatewayBanner = gatewayBanner,
            isLiveFromOs = true,
            channelWidthMhz = matchedWidth ?: 20,
            isPrivateDnsActive = privateDnsActive,
            privateDnsServer = privateDnsServer,
            mtu = mtu,
            isVpnActive = vpnActive,
            httpProxyHost = proxyHost,
            mloLinks = mloLinks
        )
    }

    private val scanTimestamps = ArrayDeque<Long>()

    fun getScanThrottleStatus(): ScanThrottleStatus {
        val now = System.currentTimeMillis()
        synchronized(scanTimestamps) {
            while (scanTimestamps.isNotEmpty() && now - scanTimestamps.first() > 120_000L) {
                scanTimestamps.removeFirst()
            }
            val count = scanTimestamps.size
            val nextSec = if (count >= 4) {
                ((120_000L - (now - scanTimestamps.first())) / 1000L).toInt().coerceAtLeast(1)
            } else 0
            return ScanThrottleStatus(scansInWindow = count, maxActiveScans = 4, windowSeconds = 120, nextSlotInSeconds = nextSec)
        }
    }

    /**
     * Suggests a saved Wi-Fi network profile via Android 10+ WifiNetworkSuggestion API.
     */
    fun suggestWifiProfile(ssid: String, password: String, security: String, hidden: Boolean): Result<String> {
        val wm = wifiManager ?: return Result.failure(IllegalStateException("Wi-Fi service unavailable"))
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return Result.failure(UnsupportedOperationException("WifiNetworkSuggestion requires Android 10+"))
        }
        if (ssid.isBlank()) return Result.failure(IllegalArgumentException("Enter a valid SSID"))
        return runCatching {
            val builder = android.net.wifi.WifiNetworkSuggestion.Builder()
                .setSsid(ssid.trim())
                .setIsHiddenSsid(hidden)
            when {
                security.contains("WPA3", true) && password.isNotEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    builder.setWpa3Passphrase(password)
                }
                password.isNotEmpty() && !security.contains("Open", true) -> {
                    builder.setWpa2Passphrase(password)
                }
            }
            val status = wm.addNetworkSuggestions(listOf(builder.build()))
            when (status) {
                WifiManager.STATUS_NETWORK_SUGGESTIONS_SUCCESS -> "Suggested \"$ssid\" to Android Wi-Fi"
                WifiManager.STATUS_NETWORK_SUGGESTIONS_ERROR_ADD_DUPLICATE -> "\"$ssid\" is already saved in Android"
                else -> "Android returned status $status for network suggestion"
            }
        }
    }

    /**
     * Triggers a real Wi-Fi scan and awaits SCAN_RESULTS_AVAILABLE_ACTION (up to 6.5s).
     * Decodes 802.11 Information Elements (API 30+), Wi-Fi standard, and local OUI vendor.
     */
    @SuppressLint("MissingPermission")
    suspend fun scanNearbyNetworks(currentBssid: String?): Pair<List<NearbyNetwork>, String?> {
        val wm = wifiManager ?: return emptyList<NearbyNetwork>() to "Wi-Fi hardware unavailable on this device"
        val readiness = checkReadiness()
        if (!readiness.hasFineLocation) {
            return emptyList<NearbyNetwork>() to "Grant Precise Location permission to scan nearby Wi-Fi networks."
        }
        if (!readiness.isLocationEnabled) {
            return emptyList<NearbyNetwork>() to "Turn ON device Location services — Android requires it for Wi-Fi scans."
        }
        if (!readiness.isWifiEnabled) {
            return emptyList<NearbyNetwork>() to "Turn ON Wi-Fi to scan nearby access points."
        }

        val freshAccepted = awaitFreshScan(wm)
        if (freshAccepted) {
            synchronized(scanTimestamps) { scanTimestamps.addLast(System.currentTimeMillis()) }
        }
        val throttle = getScanThrottleStatus()
        val raw = runCatching { wm.scanResults }.getOrNull().orEmpty()
        val mapped = raw.map { sr ->
            val apSsid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                sr.wifiSsid?.toString()?.removePrefix("\"")?.removeSuffix("\"")
            } else {
                @Suppress("DEPRECATION") sr.SSID
            }
            val bssid = sr.BSSID ?: ""
            val ieInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching {
                    val pairs = sr.informationElements.map { ie ->
                        val bb = ie.bytes
                        val copy = ByteArray(bb.remaining())
                        bb.duplicate().get(copy)
                        ie.id to copy
                    }
                    IeDecoder.decode(pairs)
                }.getOrDefault(DecodedIeInfo())
            } else DecodedIeInfo()
            val standard = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                when (sr.wifiStandard) {
                    ScanResult.WIFI_STANDARD_11BE -> "Wi-Fi 7"
                    ScanResult.WIFI_STANDARD_11AX -> "Wi-Fi 6"
                    ScanResult.WIFI_STANDARD_11AC -> "Wi-Fi 5"
                    ScanResult.WIFI_STANDARD_11N -> "Wi-Fi 4"
                    ScanResult.WIFI_STANDARD_LEGACY -> "Legacy"
                    else -> "Unknown"
                }
            } else "Legacy"
            NearbyNetwork(
                ssid = apSsid?.takeIf { it.isNotBlank() } ?: "Hidden Network",
                bssid = bssid,
                rssiDbm = sr.level,
                frequencyMhz = sr.frequency,
                channel = ChannelAnalyzer.frequencyToChannel(sr.frequency),
                band = ChannelAnalyzer.frequencyToBand(sr.frequency),
                channelWidthMhz = mapChannelWidth(sr.channelWidth),
                security = parseSecurity(sr.capabilities.orEmpty()),
                wifiStandard = standard,
                vendor = if (bssid.isNotBlank()) OuiVendorLookup.lookup(bssid) else "",
                ieInfo = ieInfo,
                isCurrent = !currentBssid.isNullOrBlank() && bssid.equals(currentBssid, ignoreCase = true),
                isLive = true
            )
        }.sortedByDescending { it.rssiDbm }

        val notice = when {
            mapped.isEmpty() -> "No nearby Wi-Fi APs returned by Android yet. Try again in a moment."
            !freshAccepted && throttle.isLikelyThrottled ->
                "Showing cached scan — Android throttled active scans (${throttle.scansInWindow}/4 used, next slot in ${throttle.nextSlotInSeconds}s). Toggle Developer Options → Wi-Fi scan throttling to override."
            !freshAccepted -> "Showing latest cached OS scan (Android throttles active scans to 4 per 2 min)."
            else -> null
        }
        return mapped to notice
    }

    private suspend fun awaitFreshScan(wm: WifiManager): Boolean =
        withTimeoutOrNull(6500L) {
            suspendCancellableCoroutine { cont ->
                val receiver = object : BroadcastReceiver() {
                    override fun onReceive(c: Context?, intent: Intent?) {
                        val updated = intent?.getBooleanExtra(WifiManager.EXTRA_RESULTS_UPDATED, false) ?: false
                        runCatching { appContext.unregisterReceiver(this) }
                        if (cont.isActive) cont.resume(updated)
                    }
                }
                val filter = IntentFilter(WifiManager.SCAN_RESULTS_AVAILABLE_ACTION)
                ContextCompat.registerReceiver(appContext, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
                cont.invokeOnCancellation {
                    runCatching { appContext.unregisterReceiver(receiver) }
                }
                val started = runCatching { @Suppress("DEPRECATION") wm.startScan() }.getOrDefault(false)
                if (!started) {
                    runCatching { appContext.unregisterReceiver(receiver) }
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false

    private fun isUsableSsid(raw: String?): Boolean {
        val clean = raw?.removePrefix("\"")?.removeSuffix("\"")
        return !clean.isNullOrBlank() && clean != "<unknown ssid>"
    }

    private fun mapChannelWidth(width: Int): Int = when (width) {
        ScanResult.CHANNEL_WIDTH_40MHZ -> 40
        ScanResult.CHANNEL_WIDTH_80MHZ -> 80
        ScanResult.CHANNEL_WIDTH_160MHZ -> 160
        ScanResult.CHANNEL_WIDTH_80MHZ_PLUS_MHZ -> 160
        ScanResult.CHANNEL_WIDTH_320MHZ -> 320
        else -> 20
    }

    private fun parseSecurity(caps: String): String = when {
        caps.contains("SAE", true) -> "WPA3-SAE"
        caps.contains("WPA2", true) -> "WPA2-PSK"
        caps.contains("WPA", true) -> "WPA"
        caps.contains("OWE", true) -> "OWE"
        caps.contains("WEP", true) -> "WEP"
        else -> "Open"
    }

    private fun prefixLengthToMask(prefix: Int): String? {
        if (prefix !in 0..32) return null
        val mask = if (prefix == 0) 0L else (-1L shl (32 - prefix)) and 0xFFFFFFFFL
        return "${(mask shr 24) and 0xFF}.${(mask shr 16) and 0xFF}.${(mask shr 8) and 0xFF}.${mask and 0xFF}"
    }
}
