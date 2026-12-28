package app.wavepulse.wifi.model

import kotlinx.serialization.Serializable

enum class AppTab(val label: String) {
    PULSE("Pulse"),
    DEVICES("Devices"),
    ANALYZE("Analyze"),
    TOOLS("Tools"),
    CONFIG("Config")
}

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
    AMOLED("AMOLED")
}

@Serializable
enum class HapticIntensity(val label: String) {
    OFF("Off"),
    SUBTLE("Subtle"),
    EXPRESSIVE("Expressive")
}

@Serializable
enum class RouterAdapterMode(val label: String, val badge: String) {
    DEMO("Demo Simulator", "DEMO"),
    OPENWRT("OpenWrt (ubus)", "OPENWRT"),
    CUSTOM_REST("Custom REST API", "API")
}

enum class DataSourceBadge(val label: String) {
    LIVE("LIVE"),
    HYBRID("HYBRID"),
    DEMO("DEMO")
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
    TV_MEDIA("Media"),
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

data class ConnectedWifiInfo(
    val ssid: String,
    val bssid: String,
    val rssiDbm: Int,
    val linkSpeedMbps: Int,
    val txSpeedMbps: Int,
    val rxSpeedMbps: Int,
    val frequencyMhz: Int,
    val channel: Int,
    val band: WifiBand,
    val wifiStandard: String,
    val security: String,
    val localIp: String,
    val subnetMask: String,
    val gatewayIp: String,
    val dnsServers: List<String>,
    val isMetered: Boolean,
    val isLiveFromOs: Boolean,
    val channelWidthMhz: Int = 80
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
    val isCurrent: Boolean = false,
    val isLive: Boolean = false
)

data class ChannelScore(
    val channel: Int,
    val band: WifiBand,
    val congestionPercent: Int, // 0 clean .. 100 saturated
    val ratingStars: Int, // 1..5
    val overlappingNetworks: Int,
    val isRecommended: Boolean = false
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
    val vendor: String,
    val category: DeviceCategory,
    val isOnline: Boolean = true,
    val isBlocked: Boolean = false,
    val isGuest: Boolean = false,
    val isCurrentDevice: Boolean = false,
    val isDiscoveredLive: Boolean = false,
    val signalDbm: Int = -55,
    val band: WifiBand = WifiBand.BAND_5,
    val downloadMbpsNow: Float = 0f,
    val uploadMbpsNow: Float = 0f,
    val downloadLimitMbps: Int? = null, // null = unlimited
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
    val ssid: String = "WavePulse-Home",
    val password: String = "PulseMesh2026!",
    val security: String = "WPA3-SAE / WPA2",
    val bandSteering: Boolean = true,
    val channel24: Int = 11,
    val channel5: Int = 36,
    val channelWidth5Mhz: Int = 80,
    val hiddenSsid: Boolean = false,
    val dnsPrimary: String = "1.1.1.1",
    val dnsSecondary: String = "8.8.8.8",
    val txPowerPercent: Int = 100,
    val guestEnabled: Boolean = false,
    val guestSsid: String = "WavePulse-Guest",
    val guestPassword: String = "WelcomeGuest26",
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
    val daysOfWeek: Set<Int> = setOf(1, 2, 3, 4, 5, 6, 7), // 1=Mon..7=Sun
    val enabled: Boolean = true
)

@Serializable
data class RouterProfile(
    val mode: RouterAdapterMode = RouterAdapterMode.DEMO,
    val host: String = "192.168.1.1",
    val username: String = "root",
    val apiToken: String = "",
    val customBaseUrl: String = "http://192.168.1.1:8080/api"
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
    val isSimulated: Boolean
)

data class SpeedTestLiveState(
    val running: Boolean = false,
    val phase: String = "Idle",
    val progress: Float = 0f,
    val currentMbps: Float = 0f,
    val downloadMbps: Float = 0f,
    val uploadMbps: Float = 0f,
    val pingMs: Float = 0f,
    val jitterMs: Float = 0f,
    val samples: List<Float> = emptyList()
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
    val rttMs: Float?, // null = timeout/loss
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

@Serializable
data class SavedWifiProfile(
    val id: String,
    val ssid: String,
    val password: String,
    val security: String = "WPA3",
    val hidden: Boolean = false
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
    val savedWifiProfiles: List<SavedWifiProfile> = emptyList()
)

data class WavePulseUiState(
    val activeTab: AppTab = AppTab.PULSE,
    val preferences: AppPreferences = AppPreferences(),
    val hasWifiPermissions: Boolean = false,
    val dataSourceBadge: DataSourceBadge = DataSourceBadge.DEMO,
    val wifiInfo: ConnectedWifiInfo? = null,
    val healthReport: HealthReport? = null,
    val healthHistory: List<Int> = emptyList(),
    val rssiHistory: List<Int> = emptyList(),
    val nearbyNetworks: List<NearbyNetwork> = emptyList(),
    val channelScores24: List<ChannelScore> = emptyList(),
    val channelScores5: List<ChannelScore> = emptyList(),
    val devices: List<NetworkDevice> = emptyList(),
    val routerConfig: RouterWifiConfig = RouterWifiConfig(),
    val routerStatusMessage: String? = null,
    val routerConnected: Boolean = true,
    val isScanning: Boolean = false,
    val scanProgressLabel: String = "",
    val speedTest: SpeedTestLiveState = SpeedTestLiveState(),
    val pingTarget: String = "1.1.1.1",
    val pingRunning: Boolean = false,
    val pingSamples: List<PingSample> = emptyList(),
    val portScanTarget: String = "192.168.1.1",
    val portScanRunning: Boolean = false,
    val portScanResults: List<PortScanResult> = emptyList(),
    val dnsQuery: String = "one.one.one.one",
    val dnsLoading: Boolean = false,
    val dnsResult: DnsRecordResult? = null,
    val toastMessage: String? = null
)
