package app.wavepulse.wifi.ui

import android.app.Application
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
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.SavedWifiProfile
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.WavePulseUiState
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
        startLiveTelemetryLoop()
        refreshAll(userInitiated = false)
    }

    private fun startLiveTelemetryLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            while (isActive) {
                pollSnapshot()
                delay(2800)
            }
        }
    }

    private suspend fun pollSnapshot() {
        val currentState = _uiState.value
        val hasPerm = repo.wifiMonitor.hasScanPermissions()
        val adapter = repo.adapterFor(currentState.preferences.routerProfile)

        val wifiInfo = withContext(Dispatchers.IO) {
            repo.wifiMonitor.readConnectedWifi(fallbackSsid = currentState.routerConfig.ssid)
        }
        val clientsResult = adapter.fetchClients()
        val mergedDevices = when (clientsResult) {
            is AdapterResult.Success -> mergeDevices(
                clientsResult.data,
                lastDiscoveredLan,
                currentState.preferences.customNicknames
            )
            is AdapterResult.Failure -> mergeDevices(
                currentState.devices,
                lastDiscoveredLan,
                currentState.preferences.customNicknames
            )
        }

        val badge = when {
            wifiInfo.isLiveFromOs && !adapter.isSimulated -> DataSourceBadge.LIVE
            wifiInfo.isLiveFromOs || lastDiscoveredLan.isNotEmpty() -> DataSourceBadge.HYBRID
            else -> DataSourceBadge.DEMO
        }

        val ch24 = if (currentState.channelScores24.isEmpty()) {
            val nets = withContext(Dispatchers.IO) { repo.wifiMonitor.scanNearbyNetworks(wifiInfo) }
            ChannelAnalyzer.analyze24Ghz(nets)
        } else currentState.channelScores24

        val ch5 = if (currentState.channelScores5.isEmpty()) {
            val nets = withContext(Dispatchers.IO) { repo.wifiMonitor.scanNearbyNetworks(wifiInfo) }
            ChannelAnalyzer.analyze5Ghz(nets)
        } else currentState.channelScores5

        val pingStats = computePingStats(currentState.pingSamples)
        val health = HealthScoreCalculator.evaluate(
            wifiInfo = wifiInfo,
            latencyMs = pingStats.first ?: currentState.preferences.speedHistory.firstOrNull()?.pingMs,
            jitterMs = pingStats.second ?: currentState.preferences.speedHistory.firstOrNull()?.jitterMs,
            packetLossPercent = pingStats.third,
            channelScores = ch24 + ch5
        )

        _uiState.update { state ->
            val newHealthHist = (state.healthHistory + health.overallScore).takeLast(18)
            val newRssiHist = (state.rssiHistory + wifiInfo.rssiDbm).takeLast(24)
            state.copy(
                hasWifiPermissions = hasPerm,
                dataSourceBadge = badge,
                wifiInfo = wifiInfo,
                healthReport = health,
                healthHistory = newHealthHist,
                rssiHistory = newRssiHist,
                devices = mergedDevices,
                channelScores24 = ch24,
                channelScores5 = ch5,
                routerConnected = clientsResult is AdapterResult.Success
            )
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun onPermissionsChanged() {
        refreshAll(userInitiated = true)
    }

    fun refreshAll(userInitiated: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanProgressLabel = "Refreshing Wi-Fi & airwaves…") }
            val profile = _uiState.value.preferences.routerProfile
            val adapter = repo.adapterFor(profile)
            val wifiInfo = withContext(Dispatchers.IO) {
                repo.wifiMonitor.readConnectedWifi(fallbackSsid = _uiState.value.routerConfig.ssid)
            }
            val nearby = withContext(Dispatchers.IO) { repo.wifiMonitor.scanNearbyNetworks(wifiInfo) }
            val ch24 = ChannelAnalyzer.analyze24Ghz(nearby)
            val ch5 = ChannelAnalyzer.analyze5Ghz(nearby)
            val cfgResult = adapter.fetchWifiConfig()
            val cfg = (cfgResult as? AdapterResult.Success)?.data ?: _uiState.value.routerConfig

            val clientsRes = adapter.fetchClients()
            val statusMsg = when (clientsRes) {
                is AdapterResult.Success -> adapter.displayName + " connected"
                is AdapterResult.Failure -> clientsRes.reason
            }
            val clients = (clientsRes as? AdapterResult.Success)?.data ?: _uiState.value.devices

            val health = HealthScoreCalculator.evaluate(
                wifiInfo = wifiInfo,
                latencyMs = computePingStats(_uiState.value.pingSamples).first
                    ?: _uiState.value.preferences.speedHistory.firstOrNull()?.pingMs,
                jitterMs = computePingStats(_uiState.value.pingSamples).second
                    ?: _uiState.value.preferences.speedHistory.firstOrNull()?.jitterMs,
                packetLossPercent = computePingStats(_uiState.value.pingSamples).third,
                channelScores = ch24 + ch5
            )

            _uiState.update { state ->
                state.copy(
                    hasWifiPermissions = repo.wifiMonitor.hasScanPermissions(),
                    wifiInfo = wifiInfo,
                    nearbyNetworks = nearby,
                    channelScores24 = ch24,
                    channelScores5 = ch5,
                    healthReport = health,
                    healthHistory = (state.healthHistory + health.overallScore).takeLast(18),
                    rssiHistory = (state.rssiHistory + wifiInfo.rssiDbm).takeLast(24),
                    devices = mergeDevices(clients, lastDiscoveredLan, state.preferences.customNicknames),
                    routerConfig = cfg,
                    routerConnected = clientsRes is AdapterResult.Success,
                    routerStatusMessage = statusMsg,
                    portScanTarget = wifiInfo.gatewayIp,
                    isScanning = false,
                    scanProgressLabel = "",
                    toastMessage = if (userInitiated) "Refreshed · ${nearby.size} APs found" else state.toastMessage
                )
            }
        }
    }

    fun runLanDiscovery() {
        val info = _uiState.value.wifiInfo ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanProgressLabel = "Scanning local subnet…") }
            val found = repo.lanScanner.discoverLanHosts(info.localIp, info.gatewayIp)
            lastDiscoveredLan = found
            val adapter = repo.currentAdapter()
            val adapterClients = (adapter.fetchClients() as? AdapterResult.Success)?.data ?: _uiState.value.devices
            _uiState.update { state ->
                state.copy(
                    isScanning = false,
                    scanProgressLabel = "",
                    devices = mergeDevices(adapterClients, found, state.preferences.customNicknames),
                    dataSourceBadge = if (found.isNotEmpty()) DataSourceBadge.HYBRID else state.dataSourceBadge,
                    toastMessage = if (found.isNotEmpty()) {
                        "Discovered ${found.size} live host(s) on LAN"
                    } else {
                        "Subnet scan finished — no extra live hosts responded"
                    }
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
                    val refreshed = (adapter.fetchClients() as? AdapterResult.Success)?.data
                    _uiState.update { state ->
                        val list = refreshed?.let { mergeDevices(it, lastDiscoveredLan, state.preferences.customNicknames) }
                            ?: state.devices.map { if (it.mac == device.mac) it.copy(isBlocked = targetBlocked) else it }
                        state.copy(
                            devices = list,
                            toastMessage = if (targetBlocked) "Blocked ${device.displayName}" else "Allowed ${device.displayName}"
                        )
                    }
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
                    val clients = (adapter.fetchClients() as? AdapterResult.Success)?.data ?: (_uiState.value.devices + res.data)
                    _uiState.update { state ->
                        state.copy(
                            devices = mergeDevices(clients, lastDiscoveredLan, state.preferences.customNicknames),
                            toastMessage = res.note ?: "Added ${res.data.name}"
                        )
                    }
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
                    val clients = (adapter.fetchClients() as? AdapterResult.Success)?.data
                    _uiState.update { state ->
                        state.copy(
                            devices = clients?.let { mergeDevices(it, lastDiscoveredLan, state.preferences.customNicknames) }
                                ?: state.devices.filterNot { it.mac.equals(device.mac, true) },
                            toastMessage = "Removed ${device.displayName}"
                        )
                    }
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
                    val clients = (adapter.fetchClients() as? AdapterResult.Success)?.data
                    _uiState.update { state ->
                        val updated = clients?.let { mergeDevices(it, lastDiscoveredLan, state.preferences.customNicknames) }
                            ?: state.devices.map {
                                if (it.mac == device.mac) it.copy(downloadLimitMbps = downMbps, uploadLimitMbps = upMbps) else it
                            }
                        state.copy(
                            devices = updated,
                            toastMessage = "${device.displayName}: ↓ ${NetworkFormatters.formatSpeedLimit(downMbps)} · ↑ ${NetworkFormatters.formatSpeedLimit(upMbps)}"
                        )
                    }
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
                    val clients = (adapter.fetchClients() as? AdapterResult.Success)?.data
                    _uiState.update { state ->
                        state.copy(
                            devices = clients?.let { mergeDevices(it, lastDiscoveredLan, state.preferences.customNicknames) }
                                ?: state.devices,
                            toastMessage = if (minutes == null) "Resumed ${device.displayName}" else "Paused ${device.displayName} for ${minutes}m"
                        )
                    }
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun renameDevice(device: NetworkDevice, nickname: String) {
        viewModelScope.launch {
            repo.prefs.update { prefs ->
                val map = prefs.customNicknames.toMutableMap()
                if (nickname.isBlank()) map.remove(device.mac) else map[device.mac] = nickname.trim()
                prefs.copy(customNicknames = map)
            }
            showToast("Updated name for ${device.mac}")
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
                    showToast("Speed test done: ↓ ${NetworkFormatters.formatMbps(completed.downloadMbps)}")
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
                val rtt = repo.lanScanner.pingOnce(target, isDemoFallbackAllowed = true)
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
                        note = "Auto-detected ping timeout burst"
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
                    // Also keep primary saved Wi-Fi profile in sync for QR sharing
                    repo.prefs.update { prefs ->
                        val updatedProfiles = prefs.savedWifiProfiles.toMutableList()
                        val homeIdx = updatedProfiles.indexOfFirst { it.id == "prof-home" }
                        val homeProf = SavedWifiProfile(
                            id = "prof-home",
                            ssid = config.ssid,
                            password = config.password,
                            security = config.security,
                            hidden = config.hiddenSsid
                        )
                        if (homeIdx >= 0) updatedProfiles[homeIdx] = homeProf else updatedProfiles.add(0, homeProf)
                        prefs.copy(savedWifiProfiles = updatedProfiles)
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

    fun applyRecommendedChannel(band: app.wavepulse.wifi.model.WifiBand, channel: Int) {
        val current = _uiState.value.routerConfig
        val next = if (band == app.wavepulse.wifi.model.WifiBand.BAND_2_4) {
            current.copy(channel24 = channel)
        } else {
            current.copy(channel5 = channel)
        }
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
            repo.prefs.update { prefs ->
                prefs.copy(schedules = listOf(schedule) + prefs.schedules)
            }
            showToast("Saved schedule: ${schedule.label}")
        }
    }

    fun deleteSchedule(id: String) {
        viewModelScope.launch {
            repo.prefs.update { prefs ->
                prefs.copy(schedules = prefs.schedules.filterNot { it.id == id })
            }
            showToast("Deleted schedule")
        }
    }

    fun updateThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repo.prefs.update { it.copy(themeMode = mode) }
        }
    }

    fun updateDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            repo.prefs.update { it.copy(dynamicColor = enabled) }
        }
    }

    fun updateHapticIntensity(intensity: HapticIntensity) {
        viewModelScope.launch {
            repo.prefs.update { it.copy(hapticIntensity = intensity) }
        }
    }

    fun saveRouterProfile(profile: RouterProfile) {
        viewModelScope.launch {
            repo.prefs.update { it.copy(routerProfile = profile) }
            val adapter = repo.adapterFor(profile)
            val testRes = adapter.testConnection()
            _uiState.update {
                it.copy(
                    routerConnected = testRes is AdapterResult.Success,
                    routerStatusMessage = when (testRes) {
                        is AdapterResult.Success -> testRes.data
                        is AdapterResult.Failure -> testRes.reason
                    },
                    toastMessage = when (testRes) {
                        is AdapterResult.Success -> testRes.data
                        is AdapterResult.Failure -> testRes.reason
                    }
                )
            }
            refreshAll(userInitiated = false)
        }
    }

    fun switchAdapterModeQuick(mode: RouterAdapterMode) {
        saveRouterProfile(_uiState.value.preferences.routerProfile.copy(mode = mode))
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
        val byKey = linkedMapOf<String, NetworkDevice>()
        adapterDevices.forEach { d ->
            byKey[d.ip.ifBlank { d.mac }] = d.copy(customNickname = nicknames[d.mac])
        }
        lanDevices.forEach { lan ->
            if (!byKey.containsKey(lan.ip)) {
                byKey[lan.ip] = lan.copy(customNickname = nicknames[lan.mac])
            }
        }
        return byKey.values.toList()
    }

    private fun applyNicknames(devices: List<NetworkDevice>, nicknames: Map<String, String>): List<NetworkDevice> =
        devices.map { it.copy(customNickname = nicknames[it.mac]) }

    private fun computePingStats(samples: List<PingSample>): Triple<Float?, Float?, Float?> {
        if (samples.isEmpty()) return Triple(null, null, null)
        val valid = samples.mapNotNull { it.rttMs }
        val lossPct = ((samples.size - valid.size).toFloat() / samples.size) * 100f
        val avg = if (valid.isNotEmpty()) valid.average().toFloat() else null
        val jitter = if (valid.size > 1) valid.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else null
        return Triple(avg, jitter, lossPct)
    }
}
