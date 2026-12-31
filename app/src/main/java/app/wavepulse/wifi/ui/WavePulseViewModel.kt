package app.wavepulse.wifi.ui

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.wavepulse.wifi.WavePulseApp
import app.wavepulse.wifi.data.AdapterResult
import app.wavepulse.wifi.data.EncryptedBackupManager
import app.wavepulse.wifi.domain.ChannelAnalyzer
import app.wavepulse.wifi.domain.ConfigDiffEngine
import app.wavepulse.wifi.domain.DeviceFingerprinter
import app.wavepulse.wifi.domain.HealthScoreCalculator
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.domain.SecurityAuditor
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.ConfigAuditEntry
import app.wavepulse.wifi.model.DataSourceBadge
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.EncryptedExportPayload
import app.wavepulse.wifi.model.HapticIntensity
import app.wavepulse.wifi.model.HeatmapPoint
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.OutageEvent
import app.wavepulse.wifi.model.ParentalSchedule
import app.wavepulse.wifi.model.PingSample
import app.wavepulse.wifi.model.RoamingEvent
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterHubSection
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.ThemePreset
import app.wavepulse.wifi.model.UiStyle
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.model.WifiBand
import app.wavepulse.wifi.model.WifiSnapshotRow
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
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

class WavePulseViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = (application as WavePulseApp).repository
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val logTimeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    private val _uiState = MutableStateFlow(WavePulseUiState())
    val uiState: StateFlow<WavePulseUiState> = _uiState.asStateFlow()

    private fun appendConsoleLog(tag: String, msg: String) {
        val ts = synchronized(logTimeFmt) { logTimeFmt.format(Date()) }
        val line = "[$ts] $tag: $msg"
        _uiState.update { st -> st.copy(consoleLog = (st.consoleLog + line).takeLast(40)) }
    }

    private var telemetryJob: Job? = null
    private var pingJob: Job? = null
    private var speedTestJob: Job? = null
    private var localThroughputJob: Job? = null
    private var activeOutageStartMs: Long? = null
    private var lastDiscoveredLan: List<NetworkDevice> = emptyList()
    private var cachedGatewayIp: String? = null
    private var cachedGatewayBanner: String? = null
    private var lastSnapshotSavedMs: Long = 0L
    private var lastObservedSsid: String? = null
    private var lastObservedBssid: String? = null
    private var lastObservedRssi: Int = 0
    private var lastObservedChannel: Int = 0

    init {
        appendConsoleLog("SYS", "WavePulse telemetry online (local-first mode)")
        viewModelScope.launch {
            repo.prefs.preferencesFlow.collect { prefs ->
                _uiState.update { state ->
                    state.copy(
                        preferences = prefs,
                        preferencesLoaded = true,
                        devices = applyNicknames(state.devices, prefs.customNicknames)
                    )
                }
                repo.adapterFor(prefs.routerProfile)
            }
        }
        viewModelScope.launch {
            loadLocalDatabaseState()
        }
        viewModelScope.launch {
            repo.wifiMonitor.observeConnectedWifi().collect {
                pollSnapshot()
            }
        }
        startLiveTelemetryLoop()
        refreshAll(userInitiated = false)
    }

    private suspend fun loadLocalDatabaseState() {
        val snaps = repo.db.getRecentSnapshots(80)
        val roams = repo.db.getRoamingEvents(40)
        val heat = repo.db.getHeatmapPoints(_uiState.value.preferences.activeFloorPlan)
        val inv = repo.db.getAllInventory()
        val audit = repo.db.getConfigAudit()
        _uiState.update { st ->
            st.copy(
                snapshots = snaps,
                roamingEvents = roams,
                heatmapPoints = heat,
                configAudit = audit,
                rssiHistory = if (st.rssiHistory.isEmpty()) snaps.take(24).reversed().map { it.rssiDbm } else st.rssiHistory,
                devices = if (st.devices.isEmpty()) inv else mergeInventoryMeta(st.devices, inv)
            )
        }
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
        val readiness = repo.wifiMonitor.checkReadiness()
        val throttle = repo.wifiMonitor.getScanThrottleStatus()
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
                    _uiState.update { st -> st.copy(wifiInfo = st.wifiInfo?.copy(gatewayBanner = banner)) }
                }
            }
        }

        // Persist periodic snapshots + detect real roaming handoffs (same SSID, changed BSSID)
        if (wifiInfo != null) {
            val now = System.currentTimeMillis()
            val prevSsid = lastObservedSsid
            val prevBssid = lastObservedBssid
            if (!wifiInfo.ssidRedacted &&
                prevSsid == wifiInfo.ssid &&
                prevBssid != null &&
                prevBssid != wifiInfo.bssid &&
                wifiInfo.bssid != "Hidden by Android" &&
                prevBssid != "Hidden by Android"
            ) {
                val roam = RoamingEvent(
                    timestampMs = now,
                    ssid = wifiInfo.ssid,
                    fromBssid = prevBssid,
                    toBssid = wifiInfo.bssid,
                    fromRssi = lastObservedRssi,
                    toRssi = wifiInfo.rssiDbm,
                    fromChannel = lastObservedChannel,
                    toChannel = wifiInfo.channel
                )
                repo.db.insertRoamingEvent(roam)
                _uiState.update { st -> st.copy(roamingEvents = (listOf(roam) + st.roamingEvents).take(40)) }
            }
            lastObservedSsid = wifiInfo.ssid
            lastObservedBssid = wifiInfo.bssid
            lastObservedRssi = wifiInfo.rssiDbm
            lastObservedChannel = wifiInfo.channel

            if (now - lastSnapshotSavedMs >= 10_000L) {
                lastSnapshotSavedMs = now
                val snap = WifiSnapshotRow(
                    timestampMs = now,
                    ssid = wifiInfo.ssid,
                    bssid = wifiInfo.bssid,
                    rssiDbm = wifiInfo.rssiDbm,
                    channel = wifiInfo.channel,
                    band = wifiInfo.band.label,
                    widthMhz = wifiInfo.channelWidthMhz,
                    standard = wifiInfo.wifiStandard,
                    security = wifiInfo.security,
                    linkSpeedMbps = wifiInfo.linkSpeedMbps
                )
                repo.db.insertSnapshot(snap)
                _uiState.update { st -> st.copy(snapshots = (listOf(snap) + st.snapshots).take(80)) }
            }
        }

        val inventory = repo.db.getAllInventory()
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
                    osFingerprint = "Android ${Build.VERSION.RELEASE}",
                    category = DeviceCategory.PHONE,
                    isCurrentDevice = true,
                    isTrusted = true,
                    isDiscoveredLive = true,
                    discoveredVia = "This Phone",
                    signalDbm = wifiInfo.rssiDbm,
                    band = wifiInfo.band
                )
            )
        } else lastDiscoveredLan

        val routerClientsResult = if (adapter.isConfigured) adapter.fetchClients() else null
        val routerClients = (routerClientsResult as? AdapterResult.Success)?.data.orEmpty()
        val routerOnline = adapter.isConfigured && routerClientsResult is AdapterResult.Success

        val mergedDevices = mergeInventoryMeta(
            mergeDevices(routerClients, baseLan, currentState.preferences.customNicknames),
            inventory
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
                channelScores = currentState.channelScores24 + currentState.channelScores5 + currentState.channelScores6
            )
        }
        val findings = SecurityAuditor.audit(wifiInfo, currentState.nearbyNetworks)

        _uiState.update { state ->
            val newHealthHist = if (health != null) (state.healthHistory + health.overallScore).takeLast(18) else state.healthHistory
            val newRssiHist = if (wifiInfo != null) (state.rssiHistory + wifiInfo.rssiDbm).takeLast(24) else state.rssiHistory
            val defaultGw = wifiInfo?.gatewayIp?.takeIf { NetworkFormatters.isValidIpv4(it) }.orEmpty()

            state.copy(
                readiness = readiness,
                scanThrottle = throttle,
                dataSourceBadge = badge,
                wifiInfo = wifiInfo,
                healthReport = health,
                healthHistory = newHealthHist,
                rssiHistory = newRssiHist,
                securityFindings = findings,
                devices = mergedDevices,
                portScanTarget = state.portScanTarget.ifBlank { defaultGw },
                pingTarget = state.pingTarget.ifBlank { defaultGw },
                tracerouteTarget = state.tracerouteTarget.ifBlank { defaultGw },
                localThroughput = if (state.localThroughput.targetHost.isBlank()) {
                    state.localThroughput.copy(targetHost = defaultGw)
                } else state.localThroughput,
                routerConnected = routerOnline
            )
        }
    }

    fun selectTab(tab: AppTab) {
        if (tab == AppTab.DEVICES) {
            _uiState.update { it.copy(activeTab = AppTab.ROUTER, activeRouterSection = RouterHubSection.DEVICES) }
        } else {
            _uiState.update { it.copy(activeTab = tab) }
        }
    }

    fun selectRouterSection(section: RouterHubSection) {
        _uiState.update { it.copy(activeRouterSection = section) }
    }

    fun onPermissionsChanged() {
        cachedGatewayIp = null
        refreshAll(userInitiated = true)
    }

    fun refreshAll(userInitiated: Boolean = true) {
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanProgressLabel = "Scanning 2.4 / 5 / 6 GHz & decoding IEs…") }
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
            val ch6 = if (nearby.isNotEmpty()) ChannelAnalyzer.analyze6Ghz(nearby) else emptyList()
            val findings = SecurityAuditor.audit(wifiInfo, nearby)

            // Record per-AP RSSI time series (top 5 strongest APs)
            val prevSeries = _uiState.value.apRssiSeries.toMutableMap()
            nearby.take(6).forEach { ap ->
                val key = ap.ssid.ifBlank { ap.bssid }
                val updated = ((prevSeries[key].orEmpty()) + ap.rssiDbm).takeLast(18)
                prevSeries[key] = updated
            }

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
                routerConfig = (adapter.fetchWifiConfig() as? AdapterResult.Success)?.data
                    ?: RouterWifiConfig(
                        ssid = wifiInfo?.ssid?.takeUnless { wifiInfo.ssidRedacted }.orEmpty(),
                        security = wifiInfo?.security.orEmpty()
                    )
            } else {
                routerOk = false
                routerStatusMsg = "Local-first mode — log in to JioFiber, OpenWrt, or REST API"
                routerConfig = _uiState.value.routerConfig.copy(
                    ssid = wifiInfo?.ssid?.takeUnless { wifiInfo.ssidRedacted }.orEmpty(),
                    security = wifiInfo?.security.orEmpty()
                )
            }

            _uiState.update { state ->
                state.copy(
                    readiness = repo.wifiMonitor.checkReadiness(),
                    scanThrottle = repo.wifiMonitor.getScanThrottleStatus(),
                    wifiInfo = wifiInfo,
                    nearbyNetworks = nearby,
                    apRssiSeries = prevSeries,
                    securityFindings = findings,
                    scanNotice = scanNotice,
                    channelScores24 = ch24,
                    channelScores5 = ch5,
                    channelScores6 = ch6,
                    routerConfig = routerConfig,
                    routerConnected = routerOk,
                    routerStatusMessage = routerStatusMsg,
                    isScanning = false,
                    scanProgressLabel = "",
                    toastMessage = when {
                        !userInitiated -> state.toastMessage
                        wifiInfo == null -> "Not connected to Wi-Fi"
                        nearby.isNotEmpty() -> "Scanned ${nearby.size} APs · ${findings.size} finding(s)"
                        scanNotice != null -> scanNotice
                        else -> "Live Wi-Fi updated"
                    }
                )
            }
            if (wifiInfo == null) {
                appendConsoleLog("WIFI", "Interface disconnected")
            } else {
                appendConsoleLog(
                    "SCAN",
                    "${wifiInfo.ssid} ${wifiInfo.rssiDbm}dBm Ch${wifiInfo.channel} | ${nearby.size} APs, ${findings.size} alert(s)"
                )
            }
            pollSnapshot()
        }
    }

    fun recordHeatmapPoint(xFrac: Float, yFrac: Float) {
        val info = _uiState.value.wifiInfo ?: run {
            showToast("Connect to Wi-Fi before recording heatmap points")
            return
        }
        val floor = _uiState.value.preferences.activeFloorPlan.ifBlank { "Home Floor 1" }
        viewModelScope.launch {
            val pt = HeatmapPoint(
                floorPlanName = floor,
                xFrac = xFrac.coerceIn(0.05f, 0.95f),
                yFrac = yFrac.coerceIn(0.05f, 0.95f),
                ssid = info.ssid,
                bssid = info.bssid,
                rssiDbm = info.rssiDbm,
                channel = info.channel,
                band = info.band.label,
                timestampMs = System.currentTimeMillis()
            )
            repo.db.insertHeatmapPoint(pt)
            val all = repo.db.getHeatmapPoints(floor)
            _uiState.update { it.copy(heatmapPoints = all, toastMessage = "Pinned ${info.rssiDbm} dBm on $floor") }
        }
    }

    fun setActiveFloorPlan(name: String) {
        val clean = name.trim().ifBlank { "Home Floor 1" }
        viewModelScope.launch {
            repo.prefs.update { it.copy(activeFloorPlan = clean) }
            val pts = repo.db.getHeatmapPoints(clean)
            _uiState.update { it.copy(heatmapPoints = pts) }
        }
    }

    fun clearActiveHeatmap() {
        val floor = _uiState.value.preferences.activeFloorPlan
        viewModelScope.launch {
            repo.db.clearHeatmap(floor)
            _uiState.update { it.copy(heatmapPoints = emptyList(), toastMessage = "Cleared $floor heatmap") }
        }
    }

    fun runLanDiscovery() {
        val info = _uiState.value.wifiInfo
        if (info == null || !NetworkFormatters.isValidIpv4(info.localIp)) {
            showToast("Connect to Wi-Fi first to scan your LAN")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isScanning = true, scanProgressLabel = "Scanning mDNS, UPnP & subnet…") }
            val found = repo.lanScanner.discoverLanHosts(
                context = repo.appContext,
                localIp = info.localIp,
                gatewayIp = info.gatewayIp
            ) { msg -> _uiState.update { it.copy(scanProgressLabel = msg) } }
            found.forEach { repo.db.upsertDevice(it) }
            lastDiscoveredLan = found
            val inv = repo.db.getAllInventory()
            val adapter = repo.currentAdapter()
            val routerClients = if (adapter.isConfigured) {
                (adapter.fetchClients() as? AdapterResult.Success)?.data.orEmpty()
            } else emptyList()
            _uiState.update { state ->
                state.copy(
                    isScanning = false,
                    scanProgressLabel = "",
                    devices = mergeInventoryMeta(mergeDevices(routerClients, found, state.preferences.customNicknames), inv),
                    toastMessage = "Found ${found.size} live device(s) on ${info.ssid}"
                )
            }
            appendConsoleLog("LAN", "Discovered ${found.size} host(s) on ${info.ssid} (${info.localIp})")
        }
    }

    fun updateDeviceMeta(
        device: NetworkDevice,
        nickname: String,
        notes: String,
        trusted: Boolean,
        category: DeviceCategory,
        staticIpNote: String,
        vlanNote: String,
        manualMac: String
    ) {
        viewModelScope.launch {
            val cleanMac = manualMac.trim().uppercase().replace("-", ":").takeIf { NetworkFormatters.isValidMac(it) }
                ?: device.mac
            val updated = device.copy(
                mac = cleanMac,
                customNickname = nickname.trim().ifBlank { null },
                notes = notes.trim(),
                isTrusted = trusted,
                category = category,
                staticIpNote = staticIpNote.trim(),
                vlanNote = vlanNote.trim()
            )
            repo.db.upsertDevice(updated)
            val inv = repo.db.getAllInventory()
            _uiState.update { st ->
                st.copy(
                    devices = mergeInventoryMeta(
                        st.devices.map { if (it.ip == device.ip) updated else it },
                        inv
                    ),
                    toastMessage = "Saved ${updated.displayName} locally"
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
        if (name.isBlank() || !NetworkFormatters.isValidMac(mac)) {
            showToast("Enter a device name and valid MAC (AA:BB:CC:DD:EE:FF)")
            return
        }
        viewModelScope.launch {
            val cleanMac = mac.trim().uppercase().replace("-", ":")
            val adapter = repo.currentAdapter()
            if (adapter.isConfigured) {
                when (val res = adapter.addAllowedDevice(name, cleanMac, category, isGuest)) {
                    is AdapterResult.Success -> {
                        repo.db.upsertDevice(res.data)
                        pollSnapshot()
                        showToast(res.note ?: "Added ${res.data.name}")
                    }
                    is AdapterResult.Failure -> showToast(res.reason)
                }
            } else {
                // Save locally to SQLite inventory so user can track & Wake-on-LAN even without router API
                val localDev = NetworkDevice(
                    id = "inv-$cleanMac",
                    mac = cleanMac,
                    ip = "",
                    name = name.trim(),
                    vendor = app.wavepulse.wifi.data.OuiVendorLookup.lookup(cleanMac),
                    category = category,
                    isGuest = isGuest,
                    isTrusted = true,
                    isDiscoveredLive = false,
                    discoveredVia = "Saved"
                )
                repo.db.upsertDevice(localDev)
                pollSnapshot()
                showToast("Saved ${localDev.name} to local inventory (connect router API to enforce allowlist)")
            }
        }
    }

    fun removeDevice(device: NetworkDevice) {
        viewModelScope.launch {
            val adapter = repo.currentAdapter()
            if (adapter.isConfigured && device.mac.isNotBlank()) {
                when (val res = adapter.removeDevice(device.mac)) {
                    is AdapterResult.Failure -> {
                        showToast(res.reason)
                        return@launch
                    }
                    is AdapterResult.Success -> Unit
                }
            }
            repo.db.deleteDeviceRecord(device.mac.ifBlank { device.ip })
            lastDiscoveredLan = lastDiscoveredLan.filterNot { it.ip == device.ip }
            pollSnapshot()
            showToast("Removed ${device.displayName}")
        }
    }

    fun setBandwidthLimit(device: NetworkDevice, downMbps: Int?, upMbps: Int?) {
        viewModelScope.launch {
            when (val res = repo.currentAdapter().setBandwidthLimit(device.mac, downMbps, upMbps)) {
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
            when (val res = repo.currentAdapter().pauseDevice(device.mac, minutes)) {
                is AdapterResult.Success -> {
                    pollSnapshot()
                    showToast(if (minutes == null) "Resumed ${device.displayName}" else "Paused ${device.displayName} for ${minutes}m")
                }
                is AdapterResult.Failure -> showToast(res.reason)
            }
        }
    }

    fun renameDevice(device: NetworkDevice, nickname: String) {
        updateDeviceMeta(
            device, nickname, device.notes, device.isTrusted,
            device.category, device.staticIpNote, device.vlanNote, device.mac
        )
    }

    fun wakeDevice(device: NetworkDevice) {
        viewModelScope.launch {
            val result = repo.lanScanner.sendWakeOnLan(device.mac)
            appendConsoleLog("NET", "WOL ${device.mac.ifBlank { device.ip }} -> ${if (result.isSuccess) "magic packet sent" else "failed"}")
            showToast(result.getOrElse { it.message ?: "Wake-on-LAN failed" })
        }
    }

    fun runLocalThroughput(host: String, port: Int, useGatewayHttp: Boolean) {
        if (_uiState.value.localThroughput.running) {
            localThroughputJob?.cancel()
            _uiState.update { it.copy(localThroughput = it.localThroughput.copy(running = false, status = "Cancelled")) }
            return
        }
        localThroughputJob = viewModelScope.launch {
            repo.lanScanner.runLocalThroughputTest(host, port, useGatewayHttp).collect { st ->
                _uiState.update { it.copy(localThroughput = st) }
            }
        }
    }

    fun runTraceroute(target: String) {
        if (_uiState.value.tracerouteRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(tracerouteTarget = target, tracerouteRunning = true, tracerouteHops = emptyList(), tracerouteNote = null) }
            val (hops, note) = repo.lanScanner.runTraceroute(target)
            _uiState.update { it.copy(tracerouteRunning = false, tracerouteHops = hops, tracerouteNote = note) }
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
                    appendConsoleLog(
                        "SPD",
                        "Down ${NetworkFormatters.formatMbps(completed.downloadMbps)} / Up ${NetworkFormatters.formatMbps(completed.uploadMbps)} (${completed.pingMs.toInt()}ms)"
                    )
                    showToast("External test: ↓ ${NetworkFormatters.formatMbps(completed.downloadMbps)} · ↑ ${NetworkFormatters.formatMbps(completed.uploadMbps)}")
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
                val target = _uiState.value.pingTarget.trim().ifBlank {
                    _uiState.value.wifiInfo?.gatewayIp ?: "192.168.1.1"
                }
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
                    repo.prefs.update { prefs -> prefs.copy(outageLog = (listOf(ev) + prefs.outageLog).take(30)) }
                }
                _uiState.update { st -> st.copy(pingSamples = (st.pingSamples + sample).takeLast(30)) }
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
            val openPorts = results.filter { it.isOpen }.map { it.port }
            // Update device OS fingerprint & open ports in SQLite if this IP is known
            _uiState.value.devices.firstOrNull { it.ip == target }?.let { dev ->
                val (osFp, cat) = DeviceFingerprinter.fingerprint(openPorts, dev.name, dev.vendor, target == _uiState.value.wifiInfo?.gatewayIp)
                val updated = dev.copy(
                    openPorts = openPorts,
                    osFingerprint = osFp.ifBlank { dev.osFingerprint },
                    category = if (cat != DeviceCategory.UNKNOWN) cat else dev.category
                )
                repo.db.upsertDevice(updated)
            }
            appendConsoleLog("PORT", "$target -> ${openPorts.size} open port(s)")
            _uiState.update {
                it.copy(
                    portScanRunning = false,
                    portScanResults = results,
                    toastMessage = "${openPorts.size} open port(s) on $target"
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

    fun runDnsBenchmark() {
        val query = _uiState.value.dnsQuery.trim().ifBlank { "one.one.one.one" }
        val systemDns = _uiState.value.wifiInfo?.dnsServers?.firstOrNull()
        viewModelScope.launch {
            _uiState.update { it.copy(dnsBenchmarkRunning = true) }
            val results = repo.lanScanner.benchmarkDnsResolvers(query, systemDns)
            val fastest = results.firstOrNull { it.latencyMs != null }
            appendConsoleLog("DNS", fastest?.let { "Fastest ${it.label} (${it.latencyMs}ms)" } ?: "Benchmark finished (no replies)")
            _uiState.update {
                it.copy(
                    dnsBenchmarkRunning = false,
                    dnsBenchmarks = results,
                    toastMessage = fastest?.let { f -> "Fastest DNS: ${f.label} (${f.latencyMs} ms)" }
                )
            }
        }
    }

    fun suggestWifiProfile(ssid: String, password: String, security: String, hidden: Boolean) {
        val res = repo.wifiMonitor.suggestWifiProfile(ssid, password, security, hidden)
        showToast(res.getOrElse { it.message ?: "Failed to suggest Wi-Fi profile" })
    }

    fun applyRouterConfig(config: RouterWifiConfig) {
        viewModelScope.launch {
            val prev = _uiState.value.routerConfig
            val diffItems = ConfigDiffEngine.diff(prev, config)
            val adapter = repo.currentAdapter()
            val auditEntry = ConfigAuditEntry(
                timestampMs = System.currentTimeMillis(),
                adapterName = adapter.displayName,
                summary = if (diffItems.isEmpty()) "Config saved" else "${diffItems.size} field(s) updated",
                diffText = diffItems.joinToString("\n") { "${it.field}: ${it.before} → ${it.after}" },
                previousConfigJson = json.encodeToString(ConfigDiffEngine.redactSecrets(prev))
            )
            when (val res = adapter.updateWifiConfig(config)) {
                is AdapterResult.Success -> {
                    repo.db.insertConfigAudit(auditEntry)
                    val auditList = repo.db.getConfigAudit()
                    appendConsoleLog("RTR", "Config applied (${diffItems.size} field change(s))")
                    _uiState.update {
                        it.copy(
                            routerConfig = res.data,
                            configAudit = auditList,
                            toastMessage = res.note ?: "Wi-Fi settings updated"
                        )
                    }
                }
                is AdapterResult.Failure -> {
                    // Record draft audit entry so user still has dry-run rollback/template trail
                    repo.db.insertConfigAudit(auditEntry.copy(summary = "Draft / Guided Template (${res.reason.take(40)})"))
                    val auditList = repo.db.getConfigAudit()
                    appendConsoleLog("RTR", "Dry-run template saved (no live router API)")
                    _uiState.update { it.copy(configAudit = auditList, toastMessage = res.reason) }
                }
            }
        }
    }

    fun rollbackConfig(entry: ConfigAuditEntry) {
        val prevCfg = runCatching { json.decodeFromString<RouterWifiConfig>(entry.previousConfigJson) }.getOrNull()
        if (prevCfg == null) {
            showToast("Could not decode snapshot for rollback")
            return
        }
        val current = _uiState.value.routerConfig
        val restored = prevCfg.copy(
            password = prevCfg.password.ifEmpty { current.password },
            guestPassword = prevCfg.guestPassword.ifEmpty { current.guestPassword }
        )
        applyRouterConfig(restored)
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
        val next = when (band) {
            WifiBand.BAND_2_4 -> current.copy(channel24 = channel)
            WifiBand.BAND_5 -> current.copy(channel5 = channel)
            WifiBand.BAND_6 -> current.copy(channel6 = channel)
        }
        applyRouterConfig(next)
    }

    suspend fun buildEncryptedBackupString(passphrase: String): Result<String> {
        val payload = EncryptedExportPayload(
            exportedAtMs = System.currentTimeMillis(),
            snapshots = repo.db.getRecentSnapshots(500),
            roamingEvents = repo.db.getRoamingEvents(100),
            heatmapPoints = repo.db.getHeatmapPoints(null),
            devices = repo.db.getAllInventory(),
            configAudit = repo.db.getConfigAudit()
        )
        return withContext(Dispatchers.Default) {
            EncryptedBackupManager.encryptBundle(payload, passphrase)
        }
    }

    fun restoreEncryptedBackup(encoded: String, passphrase: String) {
        viewModelScope.launch {
            val res = withContext(Dispatchers.Default) {
                EncryptedBackupManager.decryptBundle(encoded, passphrase)
            }
            res.onSuccess { payload ->
                payload.snapshots.forEach { repo.db.insertSnapshot(it) }
                payload.roamingEvents.forEach { repo.db.insertRoamingEvent(it) }
                payload.heatmapPoints.forEach { repo.db.insertHeatmapPoint(it) }
                payload.devices.forEach { repo.db.upsertDevice(it) }
                payload.configAudit.forEach { repo.db.insertConfigAudit(it) }
                loadLocalDatabaseState()
                showToast("Restored ${payload.snapshots.size} snapshots, ${payload.devices.size} devices, ${payload.heatmapPoints.size} heatmap pins")
            }.onFailure { ex ->
                showToast("Restore failed: ${ex.message ?: "wrong passphrase or corrupt file"}")
            }
        }
    }

    fun clearLocalHistory() {
        viewModelScope.launch {
            repo.db.clearHistory()
            _uiState.update { it.copy(snapshots = emptyList(), roamingEvents = emptyList(), toastMessage = "Local history cleared") }
        }
    }

    fun toggleSchedule(schedule: ParentalSchedule) {
        viewModelScope.launch {
            repo.prefs.update { prefs ->
                prefs.copy(schedules = prefs.schedules.map { if (it.id == schedule.id) it.copy(enabled = !it.enabled) else it })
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

    fun updateThemePreset(preset: ThemePreset) {
        viewModelScope.launch {
            repo.prefs.update {
                val nextGlow = when {
                    preset == ThemePreset.DEFAULT -> false
                    it.themePreset == ThemePreset.DEFAULT -> true
                    else -> it.neonBorderGlow
                }
                it.copy(
                    themePreset = preset,
                    neonBorderGlow = nextGlow
                )
            }
            appendConsoleLog("UI", "Theme switched to ${preset.label}")
        }
    }

    fun updateUiStyle(style: UiStyle) {
        viewModelScope.launch {
            repo.prefs.update {
                it.copy(
                    uiStyle = style,
                    showLiveConsole = style != UiStyle.EXPRESSIVE
                )
            }
            appendConsoleLog("UI", "Interface style switched to ${style.label}")
        }
    }

    fun updateScanlines(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.update { it.copy(scanlinesEnabled = enabled) } }
    }

    fun updateNeonBorderGlow(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.update { it.copy(neonBorderGlow = enabled) } }
    }

    fun updateShowLiveConsole(enabled: Boolean) {
        viewModelScope.launch { repo.prefs.update { it.copy(showLiveConsole = enabled) } }
    }

    fun setGuestWifiEnabled(enabled: Boolean) {
        viewModelScope.launch {
            when (val res = repo.currentAdapter().setGuestWifiEnabled(enabled)) {
                is AdapterResult.Success -> {
                    _uiState.update { st ->
                        st.copy(
                            routerConfig = st.routerConfig.copy(guestEnabled = enabled),
                            toastMessage = res.note ?: if (enabled) "Guest Wi-Fi turned on" else "Guest Wi-Fi blocked"
                        )
                    }
                    appendConsoleLog("RTR", if (enabled) "Guest Wi-Fi enabled" else "Guest Wi-Fi blocked")
                }
                is AdapterResult.Failure -> {
                    showToast(res.reason)
                    appendConsoleLog("RTR", "Guest toggle needs router API login or Admin Portal")
                }
            }
        }
    }

    fun disconnectRouter() {
        viewModelScope.launch {
            repo.prefs.update { it.copy(routerProfile = RouterProfile()) }
            repo.adapterFor(RouterProfile())
            _uiState.update {
                it.copy(
                    routerConnected = false,
                    routerStatusMessage = "Logged out — using local mode",
                    activeRouterSection = RouterHubSection.LOGIN,
                    toastMessage = "Logged out of router API"
                )
            }
            appendConsoleLog("RTR", "Disconnected from router API")
        }
    }

    fun saveRouterProfile(profile: RouterProfile) {
        viewModelScope.launch {
            val previousProfile = _uiState.value.preferences.routerProfile
            if (profile.mode == RouterAdapterMode.NONE) {
                repo.prefs.update { it.copy(routerProfile = RouterProfile()) }
                repo.adapterFor(RouterProfile())
                _uiState.update { it.copy(routerConnected = false, routerLoginInProgress = false, toastMessage = "Local-first mode — no router API linked") }
                return@launch
            }
            _uiState.update {
                it.copy(
                    routerLoginInProgress = true,
                    routerDiagnostic = null,
                    routerStatusMessage = "Logging in to ${profile.mode.label}…"
                )
            }
            val candidate = repo.adapterFor(profile)
            if (!candidate.isConfigured) {
                repo.adapterFor(previousProfile)
                _uiState.update {
                    it.copy(
                        routerLoginInProgress = false,
                        routerStatusMessage = "Enter router IP and password to log in",
                        toastMessage = "Enter router IP and password to log in"
                    )
                }
                return@launch
            }
            when (val res = candidate.testConnection()) {
                is AdapterResult.Success -> {
                    repo.prefs.update { it.copy(routerProfile = profile) }
                    appendConsoleLog("RTR", res.data)
                    _uiState.update {
                        it.copy(
                            routerConnected = true,
                            routerLoginInProgress = false,
                            routerDiagnostic = null,
                            routerStatusMessage = res.data,
                            activeRouterSection = RouterHubSection.DEVICES,
                            toastMessage = res.data
                        )
                    }
                    refreshAll(userInitiated = false)
                }
                is AdapterResult.Failure -> {
                    val diag = if (profile.mode == RouterAdapterMode.JIOFIBER &&
                        !res.reason.contains("Wrong JioFiber", ignoreCase = true)
                    ) {
                        runCatching { candidate.diagnoseConnection() }.getOrNull()
                    } else null
                    // Revert active adapter so polling doesn't hammer the router with rejected credentials.
                    repo.adapterFor(previousProfile)
                    appendConsoleLog("RTR", "Login failed: ${res.reason.take(60)}")
                    _uiState.update {
                        it.copy(
                            routerConnected = false,
                            routerLoginInProgress = false,
                            routerDiagnostic = diag,
                            routerStatusMessage = res.reason,
                            toastMessage = res.reason
                        )
                    }
                }
            }
        }
    }

    fun diagnoseRouter(host: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(routerDiagnosticLoading = true, routerDiagnostic = null) }
            val probeAdapter = app.wavepulse.wifi.data.JioFiberRouterAdapter(
                profile = RouterProfile(mode = RouterAdapterMode.JIOFIBER, host = host),
                wifiNetworkProvider = { repo.wifiMonitor.getWifiNetwork() }
            )
            val report = probeAdapter.diagnoseConnection()
            val wifi = _uiState.value.wifiInfo
            val fullReport = buildString {
                if (wifi != null) {
                    append("Phone IP: ${wifi.localIp} · Gateway: ${wifi.gatewayIp}\n")
                }
                append(report)
            }
            appendConsoleLog("RTR", "Diagnostic finished for $host")
            _uiState.update { it.copy(routerDiagnosticLoading = false, routerDiagnostic = fullReport) }
        }
    }

    fun showExternalMessage(message: String) = showToast(message)
    fun clearToast() = _uiState.update { it.copy(toastMessage = null) }
    private fun showToast(message: String) = _uiState.update { it.copy(toastMessage = message) }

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
                    osFingerprint = existing.osFingerprint.ifBlank { lan.osFingerprint },
                    openPorts = (existing.openPorts + lan.openPorts).distinct().sorted(),
                    discoveredVia = (existing.discoveredVia.split(" · ") + lan.discoveredVia.split(" · "))
                        .filter { it.isNotBlank() }.distinct().joinToString(" · ")
                )
            }
        }
        return byIp.values.toList()
    }

    private fun mergeInventoryMeta(
        live: List<NetworkDevice>,
        inventory: List<NetworkDevice>
    ): List<NetworkDevice> {
        val byKey = inventory.associateBy { it.mac.ifBlank { it.ip } }
        val merged = live.map { dev ->
            val saved = byKey[dev.mac.ifBlank { dev.ip }] ?: byKey[dev.ip]
            if (saved == null) dev else dev.copy(
                mac = dev.mac.ifBlank { saved.mac },
                customNickname = saved.customNickname ?: dev.customNickname,
                notes = saved.notes,
                isTrusted = saved.isTrusted,
                staticIpNote = saved.staticIpNote,
                vlanNote = saved.vlanNote,
                osFingerprint = dev.osFingerprint.ifBlank { saved.osFingerprint },
                openPorts = (dev.openPorts + saved.openPorts).distinct().sorted(),
                category = if (saved.category != DeviceCategory.UNKNOWN) saved.category else dev.category,
                firstSeenMs = saved.firstSeenMs,
                lastSeenMs = if (dev.isOnline) System.currentTimeMillis() else saved.lastSeenMs
            )
        }
        return merged
    }

    private fun applyNicknames(devices: List<NetworkDevice>, nicknames: Map<String, String>): List<NetworkDevice> =
        devices.map { it.copy(customNickname = nicknames[it.mac.ifBlank { it.ip }] ?: it.customNickname) }

    private fun computePingStats(samples: List<PingSample>): Triple<Float?, Float?, Float?> {
        if (samples.isEmpty()) return Triple(null, null, null)
        val valid = samples.mapNotNull { it.rttMs }
        val lossPct = ((samples.size - valid.size).toFloat() / samples.size) * 100f
        val avg = if (valid.isNotEmpty()) valid.average().toFloat() else null
        val jitter = if (valid.size > 1) valid.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else null
        return Triple(avg, jitter, lossPct)
    }
}
