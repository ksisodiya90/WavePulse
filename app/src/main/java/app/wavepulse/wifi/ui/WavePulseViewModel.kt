package app.wavepulse.wifi.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.wavepulse.wifi.WavePulseApp
import app.wavepulse.wifi.data.AdapterResult
import app.wavepulse.wifi.domain.ChannelAnalyzer
import app.wavepulse.wifi.domain.HealthScoreCalculator
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.DataSourceBadge
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.HapticIntensity
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.OutageEvent
import app.wavepulse.wifi.model.ParentalSchedule
import app.wavepulse.wifi.model.PingSample
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.model.WifiBand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

class WavePulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as WavePulseApp).repository

    private val _uiState = MutableStateFlow(WavePulseUiState())
    val uiState: StateFlow<WavePulseUiState> = _uiState.asStateFlow()

    private var telemetryJob: Job? = null
    private var pingJob: Job? = null
    private var speedTestJob: Job? = null
    private var activeOutageStartMs: Long? = null
    private var lastDiscoveredLan: List<NetworkDevice> = emptyList()
    private var cachedGatewayIp: String? = null
    private var cachedGatewayBanner: String? = null

    init {
        viewModelScope.launch {
            repo.prefs.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        devices = applyNicknames(state.devices, prefs.customNicknames)
                    )
                }
                repo.adapterFor(prefs.routerProfile)
            }
        }
        // Subscribe to real ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO)
        viewModelScope.launch {
            repo.wifiMonitor.observeConnectedWifi().collect {
                pollSnapshot()
            }
        }
        startLiveTelemetryLoop()
        refreshAll(userInitiated = false)
    }

    private fun startLiveTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            while (isActive) {
                pollSnapshot()
                delay(2500)
            }
        }
    }

    private suspend fun pollSnapshot() {
        val currentState = _uiState.value
        val readiness = repo.wifiMonitor.checkReadiness()
        val adapter = repo.adapterFor(currentState.preferences.routerProfile)

        val wifiInfo = withContext(Dispatchers.IO) {
            repo.wifiMonitor.readConnectedWifi(gatewayBanner = cachedGatewayBanner)
        }

        // Probe real router web banner once per gateway IP
        if (wifiInfo != null && wifiInfo.gatewayIp != cachedGatewayIp &&
            NetworkFormatters.isValidIpv4(wifiInfo.gatewayIp)
        ) {
            cachedGatewayIp = wifiInfo.gatewayIp
            viewModelScope.launch {
                val banner = repo.lanScanner.probeGatewayBanner(wifiInfo.gatewayIp)
                if (!banner.isNullOrBlank()) {
                    cachedGatewayBanner = banner
                    _uiState.update { st ->
                        st.copy(wifiInfo = st.wifiInfo?.copy(gatewayBanner = banner))
                    }
                }
            }
        }

        // Seed self phone device if we haven't scanned LAN yet so Devices always shows real local IP
        val baseLan = if (lastDiscoveredLan.isEmpty() && wifiInfo != null &&
            NetworkFormatters.isValidIpv4(wifiInfo.localIp)
        ) {
            listOf(
                NetworkDevice(
                    id = "self-${wifiInfo.localIp}",
                    mac = "",
                    ip = wifiInfo.localIp,
                    name = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
                    vendor = Build.MANUFACTURER,
                    category = DeviceCategory.PHONE,
                    isCurrentDevice = true,
                    isDiscoveredLive = true,
                    discoveredVia = "This Phone",
                    signalDbm = wifiInfo.rssiDbm,
                    band = wifiInfo.band
                )
            )
        } else lastDiscoveredLan

        val routerClients = if (adapter.isConfigured) {
            (adapter.fetchClients() as? AdapterResult.Success)?.data.orEmpty()
        } else emptyList()
        val routerOnline = adapter.isConfigured && routerClients.isNotEmpty()

        val mergedDevices = mergeDevices(
            routerClients,
            baseLan,
            currentState.preferences.customNicknames
        ).map { d ->
            if (d.isCurrentDevice && wifiInfo != null) {
                d.copy(signalDbm = wifiInfo.rssiDbm, band = wifiInfo.band, ip = wifiInfo.localIp)
            } else d
        }

        val badge = when {
            wifiInfo == null -> DataSourceBadge.OFFLINE
            routerOnline -> DataSourceBadge.ROUTER
            wifiInfo.ssidRedacted || !readiness.canReadSsidAndScan -> DataSourceBadge.LIMITED
            else -> DataSourceBadge.LIVE
        }

        val pingStats = computePingStats(currentState.pingSamples)
        val health = wifiInfo?.let { info ->
            HealthScoreCalculator.evaluate(
                wifiInfo = info,
                latencyMs = pingStats.first ?: currentState.preferences.speedHistory.firstOrNull()?.pingMs,
                jitterMs = pingStats.second ?: currentState.preferences.speedHistory.firstOrNull()?.jitterMs,
                packetLossPercent = pingStats.third,
                channelScores = currentState.channelScores24 + currentState.channelScores5
            )
        }

        _uiState.update { state ->
            val newHealthHist = if (health != null) {
                (state.healthHistory + health.overallScore).takeLast(18)
            } else state.healthHistory
            val newRssiHist = if (wifiInfo != null) {
                (state.rssiHistory + wifiInfo.rssiDbm).takeLast(24)
            } else state.rssiHistory

            state.copy(
                readiness = readiness,
                dataSourceBadge = badge,
                wifiInfo = wifiInfo,
                healthReport = health,
                healthHistory = newHealthHist,
                rssiHistory = newRssiHist,
                devices = mergedDevices,
                portScanTarget = state.portScanTarget.ifBlank {
                    wifiInfo?.gatewayIp?.takeIf { NetworkFormatters.isValidIpv4(it) }.orEmpty()
                },
                routerConnected = routerOnline
            )
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onPermissionsChanged() {
        cachedGatewayIp = null
        refreshAll(userInitiated = true)
    }

    fun refreshAll(userInitiated: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanProgressLabel = "Reading Wi-Fi & scanning channels…") }
            val profile = _uiState.value.preferences.routerProfile
            val adapter = repo.adapterFor(profile)

            val wifiInfo = withContext(Dispatchers.IO) {
                repo.wifiMonitor.readConnectedWifi(gatewayBanner = cachedGatewayBanner)
            }
            val (nearby, scanNotice) = withContext(Dispatchers.IO) {
                repo.wifiMonitor.scanNearbyNetworks(wifiInfo?.bssid)
            }
            val ch24 = if (nearby.isNotEmpty()) ChannelAnalyzer.analyze24Ghz(nearby) else emptyList()
            val ch5 = if (nearby.isNotEmpty()) ChannelAnalyzer.analyze5Ghz(nearby) else emptyList()

            val routerStatusMsg: String?
            val routerConfig: RouterWifiConfig
            val routerOk: Boolean
            if (adapter.isConfigured) {
                val test = adapter.testConnection()
                routerOk = test is AdapterResult.Success
                routerStatusMsg = when (test) {
                    is AdapterResult.Success -> test.data
                    is AdapterResult.Failure -> test.reason
                }
                val fetchedCfg = (adapter.fetchWifiConfig() as? AdapterResult.Success)?.data
                routerConfig = fetchedCfg ?: RouterWifiConfig(
                    ssid = wifiInfo?.ssid?.takeUnless { wifiInfo.ssidRedacted }.orEmpty(),
                    security = wifiInfo?.security.orEmpty()
                )
            } else {
                routerOk = false
                routerStatusMsg = "Not linked — diagnostics & LAN discovery active"
                routerConfig = _uiState.value.routerConfig.copy(
                    ssid = wifiInfo?.ssid?.takeUnless { wifiInfo.ssidRedacted }.orEmpty(),
                    security = wifiInfo?.security.orEmpty()
                )
            }

            _uiState.update { state ->
                state.copy(
                    readiness = repo.wifiMonitor.checkReadiness(),
                    wifiInfo = wifiInfo,
                    nearbyNetworks = nearby,
                    scanNotice = scanNotice,
                    channelScores24 = ch24,
                    channelScores5 = ch5,
                    routerConfig = routerConfig,
                    routerConnected = routerOk,
                    routerStatusMessage = routerStatusMsg,
                    isScanning = false,
                    scanProgressLabel = "",
                    toastMessage = when {
                        !userInitiated -> state.toastMessage
                        wifiInfo == null -> "Not connected to Wi-Fi"
                        nearby.isNotEmpty() -> "Refreshed · ${nearby.size} live APs found"
                        scanNotice != null -> scanNotice
                        else -> "Live Wi-Fi updated"
                    }
                )
            }
            pollSnapshot()
        }
    }

    fun runLanDiscovery() {
        val info = _uiState.value.wifiInfo
        if (info == null || !NetworkFormatters.isValidIpv4(info.localIp)) {
            showToast("Connect to a Wi-Fi network first to scan your LAN")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanProgressLabel = "Scanning mDNS, UPnP & subnet…") }
            val found = repo.lanScanner.discoverLanHosts(
                context = repo.appContext,
                localIp = info.localIp,
                gatewayIp = info.gatewayIp
            ) { msg ->
                _uiState.update { it.copy(scanProgressLabel = msg) }
            }
            lastDiscoveredLan = found
            val adapter = repo.currentAdapter()
            val routerClients = if (adapter.isConfigured) {
                (adapter.fetchClients() as? AdapterResult.Success)?.data.orEmpty()
            } else emptyList()
            _uiState.update { state ->
                state.copy(
                    isScanning = false,
                    scanProgressLabel = "",
                    devices = mergeDevices(routerClients, found, state.preferences.customNicknames),
                    toastMessage = "Found ${found.size} live device(s) on ${info.ssid}"
                )
            }
        }
    }

    fun toggleDeviceBlocked(device: NetworkDevice) {
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            val targetBlocked = !device.isBlocked
            when (val res = adapter.setDeviceBlocked(device.mac, targetBlocked)) {
                is AdapterResult.Success -> {
                    pollSnapshot()
                    showToast(if (targetBlocked) "Blocked ${device.displayName}" else "Allowed ${device.displayName}")
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun addDevice(name: String, mac: String, category: DeviceCategory, isGuest: Boolean) {
        if (name.isBlank()) {
            showToast("Enter a device name")
            return
        }
        if (!NetworkFormatters.isValidMac(mac)) {
            showToast("Use MAC format AA:BB:CC:DD:EE:FF")
            return
        }
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            when (val res = adapter.addAllowedDevice(name, mac, category, isGuest)) {
                is AdapterResult.Success -> {
                    pollSnapshot()
                    showToast(res.note ?: "Added ${res.data.name}")
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun removeDevice(device: NetworkDevice) {
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            when (val res = adapter.removeDevice(device.mac)) {
                is AdapterResult.Success -> {
                    pollSnapshot()
                    showToast("Removed ${device.displayName}")
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun setBandwidthLimit(device: NetworkDevice, downMbps: Int?, upMbps: Int?) {
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            when (val res = adapter.setBandwidthLimit(device.mac, downMbps, upMbps)) {
                is AdapterResult.Success -> {
                    pollSnapshot()
                    showToast("${device.displayName}: ↓ ${NetworkFormatters.formatSpeedLimit(downMbps)} · ↑ ${NetworkFormatters.formatSpeedLimit(upMbps)}")
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun pauseDevice(device: NetworkDevice, minutes: Int?) {
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            when (val res = adapter.pauseDevice(device.mac, minutes)) {
                is AdapterResult.Success -> {
                    pollSnapshot()
                    showToast(if (minutes == null) "Resumed ${device.displayName}" else "Paused ${device.displayName} for ${minutes}m")
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun renameDevice(device: NetworkDevice, nickname: String) {
        val key = device.mac.ifBlank { device.ip }
        viewModelScope.launch {
            repo.prefs.update { prefs ->
                val map = prefs.customNicknames.toMutableMap()
                if (nickname.isBlank()) map.remove(key) else map[key] = nickname.trim()
                prefs.copy(customNicknames = map)
            }
            showToast("Saved nickname for ${device.ip}")
        }
    }

    fun wakeDevice(device: NetworkDevice) {
        viewModelScope.launch {
            val result = repo.lanScanner.sendWakeOnLan(device.mac)
            showToast(result.getOrElse { it.message ?: "Wake-on-LAN failed" })
        }
    }

    fun runSpeedTest() {
        if (_uiState.value.speedTest.running) {
            speedTestJob?.cancel()
            _uiState.update { it.copy(speedTest = it.speedTest.copy(running = false, phase = "Cancelled")) }
            return
        }
        speedTestJob = viewModelScope.launch {
            repo.lanScanner.runSpeedTestStream().collect { (live, completed) ->
                _uiState.update { it.copy(speedTest = live) }
                if (completed != null) {
                    repo.prefs.update { prefs ->
                        prefs.copy(speedHistory = (listOf(completed) + prefs.speedHistory).take(20))
                    }
                    showToast("Speed test: ↓ ${NetworkFormatters.formatMbps(completed.downloadMbps)} · ↑ ${NetworkFormatters.formatMbps(completed.uploadMbps)}")
                } else if (live.error != null) {
                    showToast(live.error)
                }
            }
        }
    }

    fun setPingTarget(target: String) {
        _uiState.update { it.copy(pingTarget = target) }
    }

    fun togglePingMonitor() {
        if (_uiState.value.pingRunning) {
            pingJob?.cancel()
            _uiState.update { it.copy(pingRunning = false) }
            return
        }
        _uiState.update { it.copy(pingRunning = true) }
        pingJob = viewModelScope.launch {
            while (isActive) {
                val target = _uiState.value.pingTarget.trim().ifBlank { "1.1.1.1" }
                val rtt = repo.lanScanner.pingOnce(target)
                val now = System.currentTimeMillis()
                val sample = PingSample(now, rtt, target)
                if (rtt == null) {
                    if (activeOutageStartMs == null) activeOutageStartMs = now
                } else if (activeOutageStartMs != null) {
                    val durSec = ((now - activeOutageStartMs!!) / 1000L).toInt().coerceAtLeast(1)
                    activeOutageStartMs = null
                    val ev = OutageEvent(
                        id = "out-${UUID.randomUUID().toString().take(8)}",
                        timestampMs = now,
                        durationSec = durSec,
                        target = target,
                        note = "Ping timeout detected"
                    )
                    repo.prefs.update { prefs ->
                        prefs.copy(outageLog = (listOf(ev) + prefs.outageLog).take(30))
                    }
                }
                _uiState.update { state ->
                    state.copy(pingSamples = (state.pingSamples + sample).takeLast(30))
                }
                delay(1100)
            }
        }
    }

    fun clearOutageLog() {
        viewModelScope.launch {
            repo.prefs.update { it.copy(outageLog = emptyList()) }
            showToast("Cleared outage log")
        }
    }

    fun setPortScanTarget(target: String) {
        _uiState.update { it.copy(portScanTarget = target) }
    }

    fun runPortScan(targetOverride: String? = null) {
        val target = (targetOverride ?: _uiState.value.portScanTarget).trim()
        if (target.isBlank()) {
            showToast("Enter an IP or hostname")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(portScanTarget = target, portScanRunning = true, portScanResults = emptyList()) }
            val results = repo.lanScanner.scanPorts(target)
            _uiState.update {
                it.copy(
                    portScanRunning = false,
                    portScanResults = results,
                    toastMessage = "${results.count { r -> r.isOpen }} open port(s) on $target"
                )
            }
        }
    }

    fun setDnsQuery(query: String) {
        _uiState.update { it.copy(dnsQuery = query) }
    }

    fun runDnsLookup() {
        val query = _uiState.value.dnsQuery.trim()
        if (query.isBlank()) return
        viewModelScope.launch {
            _uiState.update { it.copy(dnsLoading = true) }
            val res = repo.lanScanner.dnsLookup(query)
            _uiState.update { it.copy(dnsLoading = false, dnsResult = res) }
        }
    }

    fun applyRouterConfig(config: RouterWifiConfig) {
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            when (val res = adapter.updateWifiConfig(config)) {
                is AdapterResult.Success -> {
                    _uiState.update {
                        it.copy(
                            routerConfig = res.data,
                            toastMessage = res.note ?: "Wi-Fi settings updated"
                        )
                    }
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun rebootRouter() {
        viewModelScope.launch {
            when (val res = repo.currentAdapter().rebootRouter()) {
                is AdapterResult.Success -> showToast(res.note ?: "Router reboot initiated")
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun applyRecommendedChannel(band: WifiBand, channel: Int) {
        val current = _uiState.value.routerConfig
        val next = if (band == WifiBand.BAND_2_4) current.copy(channel24 = channel) else current.copy(channel5 = channel)
        applyRouterConfig(next)
    }

    fun toggleSchedule(schedule: ParentalSchedule) {
        viewModelScope.launch {
            repo.prefs.update { prefs ->
                prefs.copy(schedules = prefs.schedules.map {
                    if (it.id == schedule.id) it.copy(enabled = !it.enabled) else it
                })
            }
        }
    }

    fun addSchedule(schedule: ParentalSchedule) {
        viewModelScope.launch {
            repo.prefs.update { prefs -> prefs.copy(schedules = listOf(schedule) + prefs.schedules) }
            showToast("Saved schedule: ${schedule.label}")
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            repo.prefs.update { prefs -> prefs.copy(schedules = prefs.schedules.filterNot { it.id == id }) }
            showToast("Deleted schedule")
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repo.prefs.update { it.copy(themeMode = mode) } }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.update { it.copy(dynamicColor = enabled) } }
    }

    fun updateHapticIntensity(intensity: HapticIntensity) {
        viewModelScope.launch { repo.prefs.update { it.copy(hapticIntensity = intensity) } }
    }

    fun saveRouterProfile(profile: RouterProfile) {
        viewModelScope.launch {
            repo.prefs.update { it.copy(routerProfile = profile) }
            val adapter = repo.adapterFor(profile)
            if (!adapter.isConfigured) {
                showToast("Local diagnostics mode — no router API linked")
            } else {
                val res = adapter.testConnection()
                showToast(
                    when (res) {
                        is AdapterResult.Success -> res.data
                        is AdapterResult.Failure -> res.reason
                    }
                )
            }
            refreshAll(userInitiated = false)
        }
    }

    fun showExternalMessage(message: String) {
        showToast(message)
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    private fun mergeDevices(
        adapterDevices: List<NetworkDevice>,
        lanDevices: List<NetworkDevice>,
        nicknames: Map<String, String>
    ): List<NetworkDevice> {
        val byIp = linkedMapOf<String, NetworkDevice>()
        adapterDevices.forEach { d ->
            val key = d.ip.ifBlank { d.mac }
            byIp[key] = d.copy(customNickname = nicknames[d.mac.ifBlank { d.ip }])
        }
        lanDevices.forEach { lan ->
            val key = lan.ip.ifBlank { lan.mac }
            val existing = byIp[key]
            if (existing == null) {
                byIp[key] = lan.copy(customNickname = nicknames[lan.mac.ifBlank { lan.ip }])
            } else {
                byIp[key] = existing.copy(
                    discoveredVia = (existing.discoveredVia.split(" · ") + lan.discoveredVia.split(" · "))
                        .filter { it.isNotBlank() }.distinct().joinToString(" · "),
                    customNickname = nicknames[existing.mac.ifBlank { existing.ip }]
                )
            }
        }
        return byIp.values.toList()
    }

    private fun applyNicknames(devices: List<NetworkDevice>, nicknames: Map<String, String>): List<NetworkDevice> =
        devices.map { it.copy(customNickname = nicknames[it.mac.ifBlank { it.ip }]) }

    private fun computePingStats(samples: List<PingSample>): Triple<Float?, Float?, Float?> {
        if (samples.isEmpty()) return Triple(null, null, null)
        val valid = samples.mapNotNull { it.rttMs }
        val lossPct = ((samples.size - valid.size).toFloat() / samples.size) * 100f
        val avg = if (valid.isNotEmpty()) valid.average().toFloat() else null
        val jitter = if (valid.size > 1) valid.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else null
        return Triple(avg, jitter, lossPct)
    }
}
