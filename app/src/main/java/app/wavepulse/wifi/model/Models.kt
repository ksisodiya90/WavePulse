package app.wavepulse.wifi.model

import kotlinx.serialization.Serializable

enum class AppTab(val label: String) {
    PULSE("Home"),
    ROUTER("Router"),
    DEVICES("Devices"),
    SPEED("Speed"),
    ANALYZE("Channels"),
    TOOLS("Tools"),
    CONFIG("Settings")
}

enum class RouterHubSection(val label: String) {
    LOGIN("Login"),
    DEVICES("Devices"),
    WIFI("Wi-Fi"),
    GUEST("Guest")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("Pure Black")
}

@Serializable
enum class HapticIntensity(val label: String) {
    OFF("Off"),
    SUBTLE("Light"),
    EXPRESSIVE("Strong")
}

@Serializable
enum class ThemePreset(val label: String, val tagline: String, val swatchHex: Long, val accentHex: Long, val bgHex: Long) {
    DEFAULT("Expressive", "Material You teal & indigo", 0xFF006879, 0xFF4F54A6, 0xFF0D1417),
    NEON_PINK("Neon Pink", "Synthwave magenta & cyan", 0xFFFF2E9F, 0xFF00FFF0, 0xFF0D0221),
    DEDSEC("Watchdog", "ctOS cyan & breach coral", 0xFF00E5FF, 0xFFFF3B6B, 0xFF070B10),
    MATRIX("Terminal Green", "Phosphor green on obsidian", 0xFF00FF41, 0xFFA9FF00, 0xFF040B06),
    AMBER_CRT("Amber CRT", "Classic IBM monochrome glow", 0xFFFFB000, 0xFFFFD060, 0xFF0C0702),
    CRIMSON("Red Alert", "Tactical crimson & acid gold", 0xFFFF2A4B, 0xFFFFE600, 0xFF0D0507),
    ICE_GHOST("Ghost Blue", "Arctic netrunner stealth", 0xFF40C4FF, 0xFF7C4DFF, 0xFF050A14)
}

@Serializable
enum class UiStyle(val label: String, val desc: String) {
    EXPRESSIVE("Rounded", "Smooth M3 pills & soft curves"),
    TACTICAL("HUD", "Sharp cyber frames & mono stats"),
    TERMINAL("Console", "Full CLI monospace & compact feed")
}

@Serializable
enum class RouterAdapterMode(val label: String, val badge: String) {
    NONE("Not Connected", "LOCAL"),
    JIOFIBER("JioFiber", "JIO"),
    OPENWRT("OpenWrt", "OPENWRT"),
    CUSTOM_REST("Custom API", "API")
}

enum class DataSourceBadge(val label: String) {
    LIVE("Live"),
    ROUTER("Router"),
    LIMITED("Limited"),
    OFFLINE("Offline")
}

@Serializable
enum class WifiBand(val label: String) {
    BAND_2_4("2.4 GHz"),
    BAND_5("5 GHz"),
    BAND_6("6 GHz")
}

@Serializable
enum class DeviceCategory(val label: String) {
    PHONE("Phone"),
    LAPTOP("Laptop"),
    TV_MEDIA("TV & Media"),
    GAMING("Gaming"),
    IOT("Smart Home"),
    SERVER("Server"),
    GUEST("Guest"),
    UNKNOWN("Other")
}

enum class HealthGrade(val label: String) {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    POOR("Poor")
}

enum class SecuritySeverity(val label: String) {
    HIGH("High Risk"),
    MEDIUM("Warning"),
    LOW("Tip")
}

data class WifiReadiness(
    val hasFineLocation: Boolean = false,
    val hasNearbyWifi: Boolean = false,
    val isLocationEnabled: Boolean = false,
    val isWifiEnabled: Boolean = false,
    val isWifiConnected: Boolean = false
) {
    val canReadSsidAndScan: Boolean
        get() = hasFineLocation && isLocationEnabled
}

data class ScanThrottleStatus(
    val scansInWindow: Int = 0,
    val maxActiveScans: Int = 4,
    val windowSeconds: Int = 120,
    val nextSlotInSeconds: Int = 0
) {
    val isLikelyThrottled: Boolean
        get() = scansInWindow >= maxActiveScans && nextSlotInSeconds > 0
}

/**
 * Decoded 802.11 Information Elements (IEs) extracted from ScanResult.informationElements (API 30+).
 */
@Serializable
data class DecodedIeInfo(
    val ieIds: List<Int> = emptyList(),
    val cipherSuites: List<String> = emptyList(),
    val akmSuites: List<String> = emptyList(),
    val hasTkip: Boolean = false,
    val hasWps: Boolean = false,
    val pmfCapable: Boolean = false,
    val pmfRequired: Boolean = false,
    val supports80211k: Boolean = false, // RM Enabled Capabilities (IE 70)
    val supports80211v: Boolean = false, // Extended Capabilities BSS Transition (IE 127)
    val supports80211r: Boolean = false, // Mobility Domain (IE 54)
    val stationCount: Int? = null,       // BSS Load (IE 11)
    val channelUtilizationPct: Int? = null // BSS Load (IE 11, 0..100%)
)

data class MloLinkInfo(
    val bandLabel: String,
    val channel: Int,
    val rssiDbm: Int,
    val stateLabel: String
)

data class ConnectedWifiInfo(
    val ssid: String,
    val bssid: String,
    val ssidRedacted: Boolean = false,
    val rssiDbm: Int,
    val signalBars: Int = 0,
    val linkSpeedMbps: Int,
    val txSpeedMbps: Int,
    val rxSpeedMbps: Int,
    val maxTxSpeedMbps: Int? = null,
    val maxRxSpeedMbps: Int? = null,
    val frequencyMhz: Int,
    val channel: Int,
    val band: WifiBand,
    val wifiStandard: String,
    val security: String,
    val localIp: String,
    val ipv6Addresses: List<String> = emptyList(),
    val subnetMask: String,
    val prefixLength: Int = 24,
    val gatewayIp: String,
    val dhcpServerIp: String? = null,
    val leaseDurationSec: Int? = null,
    val dnsServers: List<String>,
    val isMetered: Boolean,
    val internetValidated: Boolean = false,
    val isCaptivePortal: Boolean = false,
    val gatewayBanner: String? = null,
    val isLiveFromOs: Boolean = true,
    val channelWidthMhz: Int = 20,
    val isPrivateDnsActive: Boolean = false,
    val privateDnsServer: String? = null,
    val mtu: Int? = null,
    val isVpnActive: Boolean = false,
    val httpProxyHost: String? = null,
    val mloLinks: List<MloLinkInfo> = emptyList()
)

data class NearbyNetwork(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: WifiBand,
    val channelWidthMhz: Int,
    val security: String,
    val wifiStandard: String = "Unknown",
    val vendor: String = "",
    val ieInfo: DecodedIeInfo = DecodedIeInfo(),
    val isCurrent: Boolean = false,
    val isLive: Boolean = true
)

data class ChannelScore(
    val channel: Int,
    val band: WifiBand,
    val congestionPercent: Int,
    val ratingStars: Int,
    val overlappingNetworks: Int,
    val coChannelCount: Int = 0,
    val adjacentChannelCount: Int = 0,
    val reportedUtilizationPct: Int? = null,
    val isRecommended: Boolean = false
)

data class SecurityFinding(
    val id: String,
    val title: String,
    val detail: String,
    val severity: SecuritySeverity,
    val target: String
)

@Serializable
data class RoamingEvent(
    val id: Long = 0,
    val timestampMs: Long,
    val ssid: String,
    val fromBssid: String,
    val toBssid: String,
    val fromRssi: Int,
    val toRssi: Int,
    val fromChannel: Int,
    val toChannel: Int
)

@Serializable
data class WifiSnapshotRow(
    val id: Long = 0,
    val timestampMs: Long,
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val channel: Int,
    val band: String,
    val widthMhz: Int,
    val standard: String,
    val security: String,
    val linkSpeedMbps: Int
)

@Serializable
data class HeatmapPoint(
    val id: Long = 0,
    val floorPlanName: String,
    val xFrac: Float, // 0..1
    val yFrac: Float, // 0..1
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val channel: Int,
    val band: String,
    val timestampMs: Long
)

@Serializable
data class ConfigAuditEntry(
    val id: Long = 0,
    val timestampMs: Long,
    val adapterName: String,
    val summary: String,
    val diffText: String,
    val previousConfigJson: String
)

data class ConfigDiffItem(
    val field: String,
    val before: String,
    val after: String
)

data class HealthFactor(
    val title: String,
    val score: Int,
    val detail: String,
    val status: HealthGrade
)

data class HealthReport(
    val overallScore: Int,
    val grade: HealthGrade,
    val factors: List<HealthFactor>,
    val recommendations: List<String>,
    val timestampMs: Long = System.currentTimeMillis()
)

@Serializable
data class NetworkDevice(
    val id: String,
    val mac: String,
    val ip: String,
    val name: String,
    val customNickname: String? = null,
    val notes: String = "",
    val osFingerprint: String = "",
    val openPorts: List<Int> = emptyList(),
    val vendor: String,
    val category: DeviceCategory,
    val isOnline: Boolean = true,
    val isBlocked: Boolean = false,
    val isGuest: Boolean = false,
    val isTrusted: Boolean = false,
    val isCurrentDevice: Boolean = false,
    val isDiscoveredLive: Boolean = true,
    val discoveredVia: String = "LAN",
    val staticIpNote: String = "",
    val vlanNote: String = "",
    val firstSeenMs: Long = 0L,
    val lastSeenMs: Long = 0L,
    val signalDbm: Int? = null,
    val band: WifiBand? = null,
    val downloadMbpsNow: Float = 0f,
    val uploadMbpsNow: Float = 0f,
    val downloadLimitMbps: Int? = null,
    val uploadLimitMbps: Int? = null,
    val pausedUntilEpochMs: Long? = null,
    val totalTodayMb: Int = 0
) {
    val displayName: String
        get() = customNickname?.takeIf { it.isNotBlank() } ?: name

    val isPaused: Boolean
        get() = pausedUntilEpochMs != null && pausedUntilEpochMs > System.currentTimeMillis()

    val hasSpeedLimit: Boolean
        get() = downloadLimitMbps != null || uploadLimitMbps != null
}

@Serializable
data class RouterWifiConfig(
    val ssid: String = "",
    val password: String = "",
    val security: String = "WPA3-SAE / WPA2",
    val bandSteering: Boolean = false,
    val channel24: Int = 11,
    val channel5: Int = 36,
    val channel6: Int = 37,
    val channelWidth5Mhz: Int = 80,
    val hiddenSsid: Boolean = false,
    val dnsPrimary: String = "1.1.1.1",
    val dnsSecondary: String = "8.8.8.8",
    val txPowerPercent: Int = 100,
    val guestEnabled: Boolean = false,
    val guestSsid: String = "",
    val guestPassword: String = "",
    val guestIsolated: Boolean = true,
    val guestLimitMbps: Int = 25,
    val wmmEnabled: Boolean = true,
    val upnpEnabled: Boolean = false
)

@Serializable
data class ParentalSchedule(
    val id: String,
    val label: String,
    val deviceMacs: List<String>,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7),
    val enabled: Boolean = true
)

@Serializable
data class RouterProfile(
    val mode: RouterAdapterMode = RouterAdapterMode.NONE,
    val host: String = "",
    val username: String = "root",
    val apiToken: String = "",
    val customBaseUrl: String = ""
)

@Serializable
data class SpeedTestResult(
    val id: String,
    val timestampMs: Long,
    val downloadMbps: Float,
    val uploadMbps: Float,
    val pingMs: Float,
    val jitterMs: Float,
    val packetLossPercent: Float,
    val serverLabel: String,
    val loadedPingMs: Float? = null,
    val bufferbloatGrade: String? = null
)

data class SpeedTestLiveState(
    val running: Boolean = false,
    val phase: String = "Ready",
    val progress: Float = 0f,
    val currentMbps: Float = 0f,
    val downloadMbps: Float = 0f,
    val uploadMbps: Float = 0f,
    val pingMs: Float = 0f,
    val jitterMs: Float = 0f,
    val loadedPingMs: Float? = null,
    val bufferbloatGrade: String? = null,
    val error: String? = null,
    val samples: List<Float> = emptyList()
)

data class LocalThroughputState(
    val running: Boolean = false,
    val targetHost: String = "",
    val targetPort: Int = 5201,
    val mode: String = "TCP Sink", // "TCP Sink" or "Gateway HTTP"
    val mbps: Float = 0f,
    val bytesTransferred: Long = 0L,
    val status: String = "Idle",
    val error: String? = null
)

data class TracerouteHop(
    val hop: Int,
    val ip: String,
    val rttMs: Float?,
    val timedOut: Boolean = false
)

@Serializable
data class OutageEvent(
    val id: String,
    val timestampMs: Long,
    val durationSec: Int,
    val target: String,
    val note: String
)

data class PingSample(
    val timestampMs: Long,
    val rttMs: Float?,
    val target: String
)

data class PortScanResult(
    val port: Int,
    val service: String,
    val isOpen: Boolean,
    val latencyMs: Int?
)

data class DnsRecordResult(
    val hostname: String,
    val resolver: String,
    val addresses: List<String>,
    val latencyMs: Long,
    val error: String? = null
)

data class DnsBenchmarkEntry(
    val label: String,
    val serverIp: String,
    val latencyMs: Long?,
    val resolvedIp: String? = null,
    val error: String? = null
)

@Serializable
data class SavedWifiProfile(
    val id: String,
    val ssid: String,
    val password: String,
    val security: String = "WPA3",
    val hidden: Boolean = false
)

@Serializable
data class EncryptedExportPayload(
    val exportedAtMs: Long,
    val schemaVersion: Int = 1,
    val snapshots: List<WifiSnapshotRow> = emptyList(),
    val roamingEvents: List<RoamingEvent> = emptyList(),
    val heatmapPoints: List<HeatmapPoint> = emptyList(),
    val devices: List<NetworkDevice> = emptyList(),
    val configAudit: List<ConfigAuditEntry> = emptyList()
)

@Serializable
data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val hapticIntensity: HapticIntensity = HapticIntensity.EXPRESSIVE,
    val routerProfile: RouterProfile = RouterProfile(),
    val customNicknames: Map<String, String> = emptyMap(),
    val speedHistory: List<SpeedTestResult> = emptyList(),
    val outageLog: List<OutageEvent> = emptyList(),
    val schedules: List<ParentalSchedule> = emptyList(),
    val savedWifiProfiles: List<SavedWifiProfile> = emptyList(),
    val activeFloorPlan: String = "Home Floor 1",
    val cloudSpeedTestOptIn: Boolean = false,
    val themePreset: ThemePreset = ThemePreset.DEFAULT,
    val uiStyle: UiStyle = UiStyle.EXPRESSIVE,
    val scanlinesEnabled: Boolean = false,
    val neonBorderGlow: Boolean = false,
    val showLiveConsole: Boolean = false
)

data class WavePulseUiState(
    val activeTab: AppTab = AppTab.PULSE,
    val activeRouterSection: RouterHubSection = RouterHubSection.LOGIN,
    val preferences: AppPreferences = AppPreferences(),
    val preferencesLoaded: Boolean = false,
    val readiness: WifiReadiness = WifiReadiness(),
    val scanThrottle: ScanThrottleStatus = ScanThrottleStatus(),
    val dataSourceBadge: DataSourceBadge = DataSourceBadge.OFFLINE,
    val wifiInfo: ConnectedWifiInfo? = null,
    val healthReport: HealthReport? = null,
    val healthHistory: List<Int> = emptyList(),
    val rssiHistory: List<Int> = emptyList(),
    val apRssiSeries: Map<String, List<Int>> = emptyMap(),
    val nearbyNetworks: List<NearbyNetwork> = emptyList(),
    val securityFindings: List<SecurityFinding> = emptyList(),
    val roamingEvents: List<RoamingEvent> = emptyList(),
    val snapshots: List<WifiSnapshotRow> = emptyList(),
    val heatmapPoints: List<HeatmapPoint> = emptyList(),
    val configAudit: List<ConfigAuditEntry> = emptyList(),
    val scanNotice: String? = null,
    val channelScores24: List<ChannelScore> = emptyList(),
    val channelScores5: List<ChannelScore> = emptyList(),
    val channelScores6: List<ChannelScore> = emptyList(),
    val devices: List<NetworkDevice> = emptyList(),
    val routerConfig: RouterWifiConfig = RouterWifiConfig(),
    val routerStatusMessage: String? = null,
    val routerConnected: Boolean = false,
    val routerLoginInProgress: Boolean = false,
    val routerDiagnostic: String? = null,
    val routerDiagnosticLoading: Boolean = false,
    val isScanning: Boolean = false,
    val scanProgressLabel: String = "",
    val localThroughput: LocalThroughputState = LocalThroughputState(),
    val speedTest: SpeedTestLiveState = SpeedTestLiveState(),
    val pingTarget: String = "",
    val pingRunning: Boolean = false,
    val pingSamples: List<PingSample> = emptyList(),
    val tracerouteTarget: String = "",
    val tracerouteRunning: Boolean = false,
    val tracerouteHops: List<TracerouteHop> = emptyList(),
    val tracerouteNote: String? = null,
    val portScanTarget: String = "",
    val portScanRunning: Boolean = false,
    val portScanResults: List<PortScanResult> = emptyList(),
    val dnsQuery: String = "one.one.one.one",
    val dnsLoading: Boolean = false,
    val dnsResult: DnsRecordResult? = null,
    val dnsBenchmarkRunning: Boolean = false,
    val dnsBenchmarks: List<DnsBenchmarkEntry> = emptyList(),
    val consoleLog: List<String> = emptyList(),
    val toastMessage: String? = null
)
