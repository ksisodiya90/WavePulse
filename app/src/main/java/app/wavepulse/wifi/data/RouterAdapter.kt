package app.wavepulse.wifi.data

import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.WifiBand
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

sealed class AdapterResult<out T> {
    data class Success<T>(val data: T, val note: String? = null) : AdapterResult<T>()
    data class Failure(val reason: String) : AdapterResult<Nothing>()
}

interface RouterAdapter {
    val displayName: String
    val isSimulated: Boolean

    suspend fun testConnection(): AdapterResult<String>
    suspend fun fetchClients(): AdapterResult<List<NetworkDevice>>
    suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit>
    suspend fun addAllowedDevice(name: String, mac: String, category: DeviceCategory, isGuest: Boolean): AdapterResult<NetworkDevice>
    suspend fun removeDevice(mac: String): AdapterResult<Unit>
    suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit>
    suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit>
    suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig>
    suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig>
    suspend fun rebootRouter(): AdapterResult<Unit>
}

/**
 * Interactive local stateful simulator that behaves like a full Wi-Fi 6/7 router
 * with live fluctuating client traffic, MAC allow/block controls, QoS speed limits,
 * pause timers, and guest Wi-Fi configuration.
 */
class DemoRouterAdapter : RouterAdapter {
    override val displayName = "WavePulse Demo Router"
    override val isSimulated = true

    private val mutex = Mutex()
    private val random = Random(System.currentTimeMillis())
    private var config = RouterWifiConfig()
    private val clients = mutableListOf(
        NetworkDevice(
            id = "dev-phone",
            mac = "A4:83:E7:42:10:9F",
            ip = "192.168.1.102",
            name = "This Android Phone",
            vendor = "Google",
            category = DeviceCategory.PHONE,
            isCurrentDevice = true,
            signalDbm = -44,
            band = WifiBand.BAND_5,
            downloadMbpsNow = 24.6f,
            uploadMbpsNow = 6.2f,
            totalTodayMb = 2840
        ),
        NetworkDevice(
            id = "dev-mac",
            mac = "3C:22:FB:91:3C:14",
            ip = "192.168.1.105",
            name = "MacBook Pro M4",
            vendor = "Apple",
            category = DeviceCategory.LAPTOP,
            signalDbm = -49,
            band = WifiBand.BAND_5,
            downloadMbpsNow = 42.3f,
            uploadMbpsNow = 14.8f,
            totalTodayMb = 8420
        ),
        NetworkDevice(
            id = "dev-tv",
            mac = "58:FD:B1:88:12:4C",
            ip = "192.168.1.111",
            name = "Living Room LG OLED",
            vendor = "LG Electronics",
            category = DeviceCategory.TV_MEDIA,
            signalDbm = -53,
            band = WifiBand.BAND_5,
            downloadMbpsNow = 19.8f,
            uploadMbpsNow = 0.8f,
            downloadLimitMbps = 50,
            totalTodayMb = 14350
        ),
        NetworkDevice(
            id = "dev-ps5",
            mac = "70:9E:29:AA:41:08",
            ip = "192.168.1.118",
            name = "PlayStation 5",
            vendor = "Sony",
            category = DeviceCategory.GAMING,
            signalDbm = -58,
            band = WifiBand.BAND_5,
            downloadMbpsNow = 11.4f,
            uploadMbpsNow = 3.1f,
            totalTodayMb = 6210
        ),
        NetworkDevice(
            id = "dev-switch",
            mac = "B8:8A:EC:19:44:2C",
            ip = "192.168.1.124",
            name = "Nintendo Switch OLED",
            vendor = "Nintendo",
            category = DeviceCategory.GAMING,
            signalDbm = -64,
            band = WifiBand.BAND_2_4,
            downloadMbpsNow = 0.4f,
            uploadMbpsNow = 0.1f,
            downloadLimitMbps = 20,
            uploadLimitMbps = 5,
            totalTodayMb = 540
        ),
        NetworkDevice(
            id = "dev-pi",
            mac = "E4:5F:01:63:77:0A",
            ip = "192.168.1.130",
            name = "Raspberry Pi 5 Lab",
            vendor = "Raspberry Pi",
            category = DeviceCategory.SERVER,
            signalDbm = -47,
            band = WifiBand.BAND_5,
            downloadMbpsNow = 4.2f,
            uploadMbpsNow = 9.5f,
            totalTodayMb = 3980
        ),
        NetworkDevice(
            id = "dev-speaker",
            mac = "78:28:CA:20:8E:51",
            ip = "192.168.1.142",
            name = "Sonos Era 300",
            vendor = "Sonos",
            category = DeviceCategory.TV_MEDIA,
            signalDbm = -56,
            band = WifiBand.BAND_5,
            downloadMbpsNow = 1.9f,
            uploadMbpsNow = 0.1f,
            totalTodayMb = 890
        ),
        NetworkDevice(
            id = "dev-vac",
            mac = "B0:4A:39:D2:55:19",
            ip = "192.168.1.158",
            name = "Roborock S8 MaxV",
            vendor = "Roborock",
            category = DeviceCategory.IOT,
            signalDbm = -68,
            band = WifiBand.BAND_2_4,
            downloadMbpsNow = 0.1f,
            uploadMbpsNow = 0.2f,
            totalTodayMb = 42
        ),
        NetworkDevice(
            id = "dev-esp",
            mac = "24:0A:C4:71:09:B4",
            ip = "192.168.1.164",
            name = "Balcony Smart Plug",
            vendor = "Espressif",
            category = DeviceCategory.IOT,
            signalDbm = -72,
            band = WifiBand.BAND_2_4,
            downloadMbpsNow = 0.02f,
            uploadMbpsNow = 0.03f,
            totalTodayMb = 12
        ),
        NetworkDevice(
            id = "dev-guest",
            mac = "F0:18:98:CC:02:8E",
            ip = "192.168.1.201",
            name = "Guest iPhone",
            vendor = "Apple",
            category = DeviceCategory.GUEST,
            isGuest = true,
            isBlocked = false,
            signalDbm = -61,
            band = WifiBand.BAND_2_4,
            downloadMbpsNow = 6.5f,
            uploadMbpsNow = 1.4f,
            downloadLimitMbps = 25,
            uploadLimitMbps = 10,
            totalTodayMb = 640
        )
    )

    override suspend fun testConnection(): AdapterResult<String> =
        AdapterResult.Success("Demo Simulator ready · 10 virtual clients active")

    override suspend fun fetchClients(): AdapterResult<List<NetworkDevice>> = mutex.withLock {
        val now = System.currentTimeMillis()
        for (i in clients.indices) {
            val d = clients[i]
            val expiredPause = d.pausedUntilEpochMs != null && d.pausedUntilEpochMs <= now
            val activePause = d.pausedUntilEpochMs != null && d.pausedUntilEpochMs > now
            val newDown = if (d.isBlocked || activePause || !d.isOnline) {
                0f
            } else {
                val cap = d.downloadLimitMbps?.toFloat() ?: 95f
                val drift = (random.nextFloat() - 0.48f) * max(1.2f, d.downloadMbpsNow * 0.35f)
                (d.downloadMbpsNow + drift).coerceIn(0.05f, cap * 0.92f)
            }
            val newUp = if (d.isBlocked || activePause || !d.isOnline) {
                0f
            } else {
                val cap = d.uploadLimitMbps?.toFloat() ?: 40f
                val drift = (random.nextFloat() - 0.48f) * max(0.4f, d.uploadMbpsNow * 0.35f)
                (d.uploadMbpsNow + drift).coerceIn(0.02f, cap * 0.85f)
            }
            val signalShift = random.nextInt(-1, 2)
            clients[i] = d.copy(
                pausedUntilEpochMs = if (expiredPause) null else d.pausedUntilEpochMs,
                downloadMbpsNow = newDown,
                uploadMbpsNow = newUp,
                signalDbm = (d.signalDbm + signalShift).coerceIn(-86, -34)
            )
        }
        AdapterResult.Success(clients.toList())
    }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit> = mutex.withLock {
        val idx = clients.indexOfFirst { it.mac.equals(mac, ignoreCase = true) }
        if (idx == -1) return@withLock AdapterResult.Failure("Device $mac not found")
        clients[idx] = clients[idx].copy(
            isBlocked = blocked,
            downloadMbpsNow = if (blocked) 0f else clients[idx].downloadMbpsNow,
            uploadMbpsNow = if (blocked) 0f else clients[idx].uploadMbpsNow
        )
        AdapterResult.Success(Unit)
    }

    override suspend fun addAllowedDevice(
        name: String,
        mac: String,
        category: DeviceCategory,
        isGuest: Boolean
    ): AdapterResult<NetworkDevice> = mutex.withLock {
        val normalizedMac = mac.trim().uppercase().replace("-", ":")
        val existing = clients.indexOfFirst { it.mac.equals(normalizedMac, ignoreCase = true) }
        if (existing != -1) {
            clients[existing] = clients[existing].copy(
                name = name.trim(),
                isBlocked = false,
                isGuest = isGuest,
                category = category
            )
            return@withLock AdapterResult.Success(clients[existing])
        }
        val nextHost = 210 + (clients.size % 40)
        val newDev = NetworkDevice(
            id = "dev-${UUID.randomUUID().toString().take(8)}",
            mac = normalizedMac,
            ip = "192.168.1.$nextHost",
            name = name.trim(),
            vendor = OuiVendorLookup.lookup(normalizedMac),
            category = category,
            isGuest = isGuest,
            signalDbm = -57,
            band = if (isGuest) WifiBand.BAND_2_4 else WifiBand.BAND_5,
            downloadMbpsNow = 1.2f,
            uploadMbpsNow = 0.3f,
            downloadLimitMbps = if (isGuest) config.guestLimitMbps else null
        )
        clients.add(0, newDev)
        AdapterResult.Success(newDev)
    }

    override suspend fun removeDevice(mac: String): AdapterResult<Unit> = mutex.withLock {
        val removed = clients.removeAll { it.mac.equals(mac, ignoreCase = true) && !it.isCurrentDevice }
        if (removed) AdapterResult.Success(Unit) else AdapterResult.Failure("Cannot remove active host phone or missing device")
    }

    override suspend fun setBandwidthLimit(
        mac: String,
        downMbps: Int?,
        upMbps: Int?
    ): AdapterResult<Unit> = mutex.withLock {
        val idx = clients.indexOfFirst { it.mac.equals(mac, ignoreCase = true) }
        if (idx == -1) return@withLock AdapterResult.Failure("Device $mac not found")
        val d = clients[idx]
        clients[idx] = d.copy(
            downloadLimitMbps = downMbps,
            uploadLimitMbps = upMbps,
            downloadMbpsNow = downMbps?.let { minOf(d.downloadMbpsNow, it.toFloat()) } ?: d.downloadMbpsNow,
            uploadMbpsNow = upMbps?.let { minOf(d.uploadMbpsNow, it.toFloat()) } ?: d.uploadMbpsNow
        )
        AdapterResult.Success(Unit)
    }

    override suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit> = mutex.withLock {
        val idx = clients.indexOfFirst { it.mac.equals(mac, ignoreCase = true) }
        if (idx == -1) return@withLock AdapterResult.Failure("Device $mac not found")
        val until = durationMinutes?.let { System.currentTimeMillis() + it * 60_000L }
        clients[idx] = clients[idx].copy(
            pausedUntilEpochMs = until,
            downloadMbpsNow = if (until != null) 0f else clients[idx].downloadMbpsNow,
            uploadMbpsNow = if (until != null) 0f else clients[idx].uploadMbpsNow
        )
        AdapterResult.Success(Unit)
    }

    override suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig> = mutex.withLock {
        AdapterResult.Success(config)
    }

    override suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig> = mutex.withLock {
        this.config = config
        AdapterResult.Success(config, "Applied to Demo Router")
    }

    override suspend fun rebootRouter(): AdapterResult<Unit> =
        AdapterResult.Success(Unit, "Demo Router restarted cleanly")
}

/**
 * Real OpenWrt JSON-RPC (ubus) adapter.
 * Connects to http://<host>/ubus using standard LuCI ubus endpoints.
 */
class OpenWrtRouterAdapter(private val profile: RouterProfile) : RouterAdapter {
    override val displayName = "OpenWrt (${profile.host})"
    override val isSimulated = false

    private val json = Json { ignoreUnknownKeys = true }
    private var sessionToken: String? = null
    private var cachedConfig = RouterWifiConfig()

    private suspend fun ubusCall(
        objectName: String,
        method: String,
        params: JsonObject,
        token: String = sessionToken ?: "00000000000000000000000000000000"
    ): AdapterResult<JsonArray> = withContext(Dispatchers.IO) {
        val host = profile.host.trim()
        if (!NetworkFormatters.isSafeRouterHost(host)) {
            return@withContext AdapterResult.Failure("Invalid router host format")
        }
        var conn: HttpURLConnection? = null
        runCatching {
            val scheme = if (NetworkFormatters.isPrivateLanHost(host)) "http" else "https"
            val endpoint = URL("$scheme://$host/ubus")
            conn = (endpoint.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 3500
                readTimeout = 4500
                instanceFollowRedirects = false
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val payload = buildJsonObject {
                put("jsonrpc", "2.0")
                put("id", 1)
                put("method", "call")
                put("params", buildJsonArray {
                    add(token)
                    add(objectName)
                    add(method)
                    add(params)
                })
            }.toString()
            OutputStreamWriter(conn!!.outputStream, Charsets.UTF_8).use { it.write(payload) }
            val body = readBounded(conn!!.inputStream)
            val root = json.parseToJsonElement(body).jsonObject
            val result = root["result"]?.jsonArray
                ?: return@runCatching AdapterResult.Failure("Unexpected ubus response")
            val code = result.firstOrNull()?.jsonPrimitive?.intOrNull ?: -1
            if (code != 0) {
                AdapterResult.Failure("ubus returned status $code for $objectName.$method")
            } else {
                AdapterResult.Success(result)
            }
        }.getOrElse { ex ->
            AdapterResult.Failure("OpenWrt unreachable: ${ex.message?.take(100) ?: "connection failed"}")
        }.also {
            conn?.disconnect()
        }
    }

    private suspend fun ensureSession(): AdapterResult<String> {
        sessionToken?.let { return AdapterResult.Success(it) }
        val loginParams = buildJsonObject {
            put("username", profile.username.ifBlank { "root" })
            put("password", profile.apiToken)
        }
        return when (val res = ubusCall("session", "login", loginParams, "00000000000000000000000000000000")) {
            is AdapterResult.Failure -> res
            is AdapterResult.Success -> {
                val sid = res.data.getOrNull(1)?.jsonObject?.get("ubus_rpc_session")?.jsonPrimitive?.content
                if (sid.isNullOrBlank()) {
                    AdapterResult.Failure("OpenWrt login returned no session token")
                } else {
                    sessionToken = sid
                    AdapterResult.Success(sid)
                }
            }
        }
    }

    override suspend fun testConnection(): AdapterResult<String> {
        sessionToken = null
        return when (val s = ensureSession()) {
            is AdapterResult.Failure -> s
            is AdapterResult.Success -> AdapterResult.Success("Authenticated to OpenWrt at ${profile.host}")
        }
    }

    override suspend fun fetchClients(): AdapterResult<List<NetworkDevice>> {
        if (ensureSession() is AdapterResult.Failure) {
            return AdapterResult.Failure("Not authenticated to OpenWrt (${profile.host})")
        }
        val hints = ubusCall("luci-rpc", "getHostHints", buildJsonObject {})
        if (hints is AdapterResult.Failure) return hints
        val obj = (hints as AdapterResult.Success).data.getOrNull(1)?.jsonObject
            ?: return AdapterResult.Success(emptyList())
        val parsed = obj.entries.mapNotNull { (mac, element) ->
            val info = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
            val ip = info["ipaddrs"]?.jsonArray?.firstOrNull()?.jsonPrimitive?.content ?: return@mapNotNull null
            val name = info["name"]?.jsonPrimitive?.content ?: "Host $ip"
            NetworkDevice(
                id = "owrt-$mac",
                mac = mac.uppercase(),
                ip = ip,
                name = name,
                vendor = OuiVendorLookup.lookup(mac),
                category = DeviceCategory.UNKNOWN,
                isDiscoveredLive = true
            )
        }
        return AdapterResult.Success(parsed)
    }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) {
            return AdapterResult.Failure("Invalid MAC address")
        }
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        val ruleName = "wavepulse_block_${cleanMac.replace(":", "").lowercase()}"
        val params = if (blocked) {
            buildJsonObject {
                put("config", "firewall")
                put("type", "rule")
                put("name", ruleName)
                put("values", buildJsonObject {
                    put("name", ruleName)
                    put("src", "lan")
                    put("dest", "wan")
                    put("src_mac", cleanMac)
                    put("target", "REJECT")
                })
            }
        } else {
            buildJsonObject {
                put("config", "firewall")
                put("section", ruleName)
            }
        }
        val method = if (blocked) "add" else "delete"
        val res = ubusCall("uci", method, params)
        if (res is AdapterResult.Failure) return res
        ubusCall("uci", "commit", buildJsonObject { put("config", "firewall") })
        return AdapterResult.Success(Unit, if (blocked) "MAC block rule committed" else "MAC block rule removed")
    }

    override suspend fun addAllowedDevice(
        name: String,
        mac: String,
        category: DeviceCategory,
        isGuest: Boolean
    ): AdapterResult<NetworkDevice> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) {
            return AdapterResult.Failure("Invalid MAC address")
        }
        return AdapterResult.Success(
            NetworkDevice(
                id = "owrt-$cleanMac",
                mac = cleanMac,
                ip = "DHCP pending",
                name = name.trim(),
                vendor = OuiVendorLookup.lookup(cleanMac),
                category = category,
                isGuest = isGuest
            ),
            "Added to local allowlist (configure static lease in LuCI if desired)"
        )
    }

    override suspend fun removeDevice(mac: String): AdapterResult<Unit> = setDeviceBlocked(mac, true)

    override suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit> {
        return AdapterResult.Failure("Per-MAC QoS requires OpenWrt SQM/nft-qos script installed on router")
    }

    override suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit> =
        setDeviceBlocked(mac, durationMinutes != null)

    override suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig> {
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Success(cachedConfig)
        val res = ubusCall("uci", "get", buildJsonObject { put("config", "wireless") })
        if (res is AdapterResult.Success) {
            val values = res.data.getOrNull(1)?.jsonObject?.get("values")?.jsonObject
            val iface = values?.values?.firstOrNull {
                runCatching { it.jsonObject[".type"]?.jsonPrimitive?.content == "wifi-iface" }.getOrDefault(false)
            }?.jsonObject
            if (iface != null) {
                cachedConfig = cachedConfig.copy(
                    ssid = iface["ssid"]?.jsonPrimitive?.content ?: cachedConfig.ssid,
                    password = iface["key"]?.jsonPrimitive?.content ?: cachedConfig.password
                )
            }
        }
        return AdapterResult.Success(cachedConfig)
    }

    override suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig> {
        cachedConfig = config
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        return AdapterResult.Failure("Wireless commit requires selecting your router radio section (radio0/radio1) in LuCI")
    }

    override suspend fun rebootRouter(): AdapterResult<Unit> {
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        return when (val r = ubusCall("system", "reboot", buildJsonObject {})) {
            is AdapterResult.Failure -> r
            is AdapterResult.Success -> AdapterResult.Success(Unit, "OpenWrt reboot signal sent")
        }
    }
}

private fun readBounded(stream: java.io.InputStream, maxBytes: Int = 512 * 1024): String {
    val buffer = ByteArray(4096)
    val out = java.io.ByteArrayOutputStream()
    stream.use { input ->
        while (out.size() < maxBytes) {
            val read = input.read(buffer, 0, minOf(buffer.size, maxBytes - out.size()))
            if (read <= 0) break
            out.write(buffer, 0, read)
        }
    }
    return out.toString(Charsets.UTF_8.name())
}

/**
 * Pluggable generic REST API adapter for custom bridges (UniFi proxy, ASUS Merlin, Home Assistant, Python/Node LAN agent).
 */
class GenericRestRouterAdapter(private val profile: RouterProfile) : RouterAdapter {
    override val displayName = "REST Bridge"
    override val isSimulated = false
    private val json = Json { ignoreUnknownKeys = true }
    private var cachedConfig = RouterWifiConfig()

    private suspend fun request(method: String, path: String, body: String? = null): AdapterResult<String> =
        withContext(Dispatchers.IO) {
            val base = profile.customBaseUrl.trim().trimEnd('/')
            if (!NetworkFormatters.isSafeHttpUrl(base)) {
                return@withContext AdapterResult.Failure("Invalid REST base URL (use http:// or https:// without credentials)")
            }
            if (base.startsWith("http://", true) && !NetworkFormatters.isPrivateLanHost(base)) {
                return@withContext AdapterResult.Failure("Refusing unencrypted HTTP outside private LAN — use https://")
            }
            var conn: HttpURLConnection? = null
            runCatching {
                conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 3500
                    readTimeout = 4500
                    instanceFollowRedirects = false
                    setRequestProperty("Accept", "application/json")
                    if (profile.apiToken.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer ${profile.apiToken}")
                    }
                    if (body != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json")
                    }
                }
                if (body != null) {
                    OutputStreamWriter(conn!!.outputStream, Charsets.UTF_8).use { it.write(body) }
                }
                val code = conn!!.responseCode
                val stream = if (code in 200..299) conn!!.inputStream else conn!!.errorStream
                val text = stream?.let { readBounded(it) }.orEmpty()
                if (code in 200..299) {
                    AdapterResult.Success(text)
                } else {
                    AdapterResult.Failure("HTTP $code: ${text.take(120)}")
                }
            }.getOrElse { ex ->
                AdapterResult.Failure("REST bridge unreachable: ${ex.message?.take(100) ?: "network error"}")
            }.also {
                conn?.disconnect()
            }
        }

    override suspend fun testConnection(): AdapterResult<String> =
        when (val res = request("GET", "/health")) {
            is AdapterResult.Success -> AdapterResult.Success("Connected to custom REST bridge")
            is AdapterResult.Failure -> res
        }

    override suspend fun fetchClients(): AdapterResult<List<NetworkDevice>> =
        when (val res = request("GET", "/clients")) {
            is AdapterResult.Failure -> res
            is AdapterResult.Success -> runCatching {
                val parsed = json.decodeFromString<List<NetworkDevice>>(res.data)
                AdapterResult.Success(parsed)
            }.getOrElse {
                AdapterResult.Failure("Invalid /clients JSON schema")
            }
        }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
        val payload = buildJsonObject { put("blocked", blocked) }.toString()
        return when (val res = request("POST", "/clients/$cleanMac/block", payload)) {
            is AdapterResult.Success -> AdapterResult.Success(Unit)
            is AdapterResult.Failure -> res
        }
    }

    override suspend fun addAllowedDevice(
        name: String,
        mac: String,
        category: DeviceCategory,
        isGuest: Boolean
    ): AdapterResult<NetworkDevice> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
        val body = buildJsonObject {
            put("name", name.trim())
            put("mac", cleanMac)
            put("category", category.name)
            put("isGuest", isGuest)
        }.toString()
        return when (val res = request("POST", "/clients", body)) {
            is AdapterResult.Failure -> res
            is AdapterResult.Success -> AdapterResult.Success(
                NetworkDevice(
                    id = "rest-$cleanMac",
                    mac = cleanMac,
                    ip = "pending",
                    name = name.trim(),
                    vendor = OuiVendorLookup.lookup(cleanMac),
                    category = category,
                    isGuest = isGuest
                )
            )
        }
    }

    override suspend fun removeDevice(mac: String): AdapterResult<Unit> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
        return when (val res = request("DELETE", "/clients/$cleanMac")) {
            is AdapterResult.Success -> AdapterResult.Success(Unit)
            is AdapterResult.Failure -> res
        }
    }

    override suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
        val payload = buildJsonObject {
            if (downMbps != null) put("downloadMbps", downMbps)
            if (upMbps != null) put("uploadMbps", upMbps)
        }.toString()
        return when (val res = request("POST", "/clients/$cleanMac/limit", payload)) {
            is AdapterResult.Success -> AdapterResult.Success(Unit)
            is AdapterResult.Failure -> res
        }
    }

    override suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
        val payload = buildJsonObject { put("minutes", durationMinutes ?: 0) }.toString()
        return when (val res = request("POST", "/clients/$cleanMac/pause", payload)) {
            is AdapterResult.Success -> AdapterResult.Success(Unit)
            is AdapterResult.Failure -> res
        }
    }

    override suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig> =
        when (val res = request("GET", "/wifi/config")) {
            is AdapterResult.Failure -> AdapterResult.Success(cachedConfig)
            is AdapterResult.Success -> runCatching {
                cachedConfig = json.decodeFromString<RouterWifiConfig>(res.data)
                AdapterResult.Success(cachedConfig)
            }.getOrElse { AdapterResult.Success(cachedConfig) }
        }

    override suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig> {
        val body = Json.encodeToString(RouterWifiConfig.serializer(), config)
        return when (val res = request("PUT", "/wifi/config", body)) {
            is AdapterResult.Failure -> res
            is AdapterResult.Success -> {
                cachedConfig = config
                AdapterResult.Success(config, "Synced to REST bridge")
            }
        }
    }

    override suspend fun rebootRouter(): AdapterResult<Unit> =
        when (val res = request("POST", "/router/reboot", "{}")) {
            is AdapterResult.Success -> AdapterResult.Success(Unit)
            is AdapterResult.Failure -> res
        }
}
