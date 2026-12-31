package app.wavepulse.wifi.data

import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import kotlinx.coroutines.Dispatchers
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
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

sealed class AdapterResult<out T> {
    data class Success<T>(val data: T, val note: String? = null) : AdapterResult<T>()
    data class Failure(val reason: String) : AdapterResult<Nothing>()
}

interface RouterAdapter {
    val displayName: String
    val isConfigured: Boolean

    suspend fun testConnection(): AdapterResult<String>
    suspend fun fetchClients(): AdapterResult<List<NetworkDevice>>
    suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit>
    suspend fun addAllowedDevice(name: String, mac: String, category: DeviceCategory, isGuest: Boolean): AdapterResult<NetworkDevice>
    suspend fun removeDevice(mac: String): AdapterResult<Unit>
    suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit>
    suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit>
    suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig>
    suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig>
    suspend fun setGuestWifiEnabled(enabled: Boolean): AdapterResult<Unit>
    suspend fun rebootRouter(): AdapterResult<Unit>
    suspend fun renameDevice(mac: String, nickname: String): AdapterResult<Unit> =
        AdapterResult.Failure("Device renaming on the router is not supported by this adapter")
    suspend fun setMeshEnabled(enabled: Boolean): AdapterResult<Unit> =
        AdapterResult.Failure("Mesh toggle is not supported by this adapter")
    suspend fun diagnoseConnection(): String = "Diagnostics not supported for this adapter"
}

/**
 * Honest unlinked state when no router admin API is configured.
 * Stock Android cannot block/throttle other LAN devices or edit router Wi-Fi settings
 * directly without connecting to the router's admin API (or opening its web UI).
 */
class UnlinkedRouterAdapter : RouterAdapter {
    override val displayName = "No Router API Linked"
    override val isConfigured = false

    private val msg = "Log in with OpenWrt/REST API (or tap Open Admin Portal) in the Router tab"

    override suspend fun testConnection(): AdapterResult<String> = AdapterResult.Failure(msg)
    override suspend fun fetchClients(): AdapterResult<List<NetworkDevice>> = AdapterResult.Success(emptyList())
    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit> = AdapterResult.Failure(msg)
    override suspend fun addAllowedDevice(
        name: String,
        mac: String,
        category: DeviceCategory,
        isGuest: Boolean
    ): AdapterResult<NetworkDevice> = AdapterResult.Failure(msg)
    override suspend fun removeDevice(mac: String): AdapterResult<Unit> = AdapterResult.Failure(msg)
    override suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit> = AdapterResult.Failure(msg)
    override suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit> = AdapterResult.Failure(msg)
    override suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig> = AdapterResult.Failure(msg)
    override suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig> = AdapterResult.Failure(msg)
    override suspend fun setGuestWifiEnabled(enabled: Boolean): AdapterResult<Unit> = AdapterResult.Failure(msg)
    override suspend fun rebootRouter(): AdapterResult<Unit> = AdapterResult.Failure(msg)
}

/**
 * Real OpenWrt JSON-RPC (ubus) adapter.
 * Connects to http(s)://<host>/ubus using standard LuCI ubus endpoints.
 */
class OpenWrtRouterAdapter(private val profile: RouterProfile) : RouterAdapter {
    override val displayName = "OpenWrt (${profile.host.ifBlank { "not set" }})"
    override val isConfigured = profile.host.isNotBlank()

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
            return@withContext AdapterResult.Failure("Enter a valid router IP or hostname (e.g. 192.168.1.1)")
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
        if (profile.host.isBlank()) return AdapterResult.Failure("Set your OpenWrt router IP in Config")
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
                isDiscoveredLive = true,
                discoveredVia = "OpenWrt"
            )
        }
        return AdapterResult.Success(parsed)
    }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit> {
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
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
        if (!NetworkFormatters.isValidMac(cleanMac)) return AdapterResult.Failure("Invalid MAC address")
        return AdapterResult.Success(
            NetworkDevice(
                id = "owrt-$cleanMac",
                mac = cleanMac,
                ip = "DHCP pending",
                name = name.trim(),
                vendor = OuiVendorLookup.lookup(cleanMac),
                category = category,
                isGuest = isGuest,
                discoveredVia = "OpenWrt"
            ),
            "Added locally — configure a static lease in LuCI if needed"
        )
    }

    override suspend fun removeDevice(mac: String): AdapterResult<Unit> = setDeviceBlocked(mac, true)

    override suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit> =
        AdapterResult.Failure("Per-MAC QoS requires SQM/nft-qos installed on your OpenWrt router")

    override suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit> =
        setDeviceBlocked(mac, durationMinutes != null)

    override suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig> {
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        val res = ubusCall("uci", "get", buildJsonObject { put("config", "wireless") })
        if (res is AdapterResult.Success) {
            val values = res.data.getOrNull(1)?.jsonObject?.get("values")?.jsonObject
            if (values != null) {
                val ifaces = values.entries.mapNotNull { (name, el) ->
                    val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
                    if (obj[".type"]?.jsonPrimitive?.content == "wifi-iface") name to obj else null
                }
                val primary = ifaces.firstOrNull { (name, obj) ->
                    !name.contains("guest", true) && obj["network"]?.jsonPrimitive?.content?.contains("guest", true) != true
                }?.second ?: ifaces.firstOrNull()?.second
                val guest = ifaces.firstOrNull { (name, obj) ->
                    name.contains("guest", true) || obj["network"]?.jsonPrimitive?.content?.contains("guest", true) == true
                }?.second
                if (primary != null) {
                    cachedConfig = cachedConfig.copy(
                        ssid = primary["ssid"]?.jsonPrimitive?.content ?: cachedConfig.ssid,
                        password = primary["key"]?.jsonPrimitive?.content ?: cachedConfig.password,
                        hiddenSsid = primary["hidden"]?.jsonPrimitive?.content == "1",
                        guestEnabled = guest?.let { it["disabled"]?.jsonPrimitive?.content != "1" } ?: cachedConfig.guestEnabled,
                        guestSsid = guest?.get("ssid")?.jsonPrimitive?.content ?: cachedConfig.guestSsid,
                        guestPassword = guest?.get("key")?.jsonPrimitive?.content ?: cachedConfig.guestPassword,
                        guestIsolated = guest?.get("isolate")?.jsonPrimitive?.content == "1"
                    )
                }
            }
        }
        return AdapterResult.Success(cachedConfig)
    }

    override suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig> {
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        val getRes = ubusCall("uci", "get", buildJsonObject { put("config", "wireless") })
        if (getRes is AdapterResult.Failure) return getRes
        val values = (getRes as AdapterResult.Success).data.getOrNull(1)?.jsonObject?.get("values")?.jsonObject
            ?: return AdapterResult.Failure("No wireless config returned by OpenWrt")

        val ifaces = values.entries.mapNotNull { (name, el) ->
            val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
            if (obj[".type"]?.jsonPrimitive?.content == "wifi-iface") name to obj else null
        }
        val primaryEntry = ifaces.firstOrNull { (name, obj) ->
            !name.contains("guest", true) && obj["network"]?.jsonPrimitive?.content?.contains("guest", true) != true
        } ?: return AdapterResult.Failure("No primary wifi-iface found — configure in LuCI")

        val enc = when {
            config.security.contains("Open", true) -> "none"
            config.security.contains("WPA3", true) && config.security.contains("WPA2", true) -> "sae-mixed"
            config.security.contains("WPA3", true) -> "sae"
            else -> "psk2"
        }
        val ifaceVals = buildJsonObject {
            put("ssid", config.ssid)
            if (enc != "none" && config.password.isNotBlank()) put("key", config.password)
            put("encryption", enc)
            put("hidden", if (config.hiddenSsid) "1" else "0")
        }
        val setIface = ubusCall(
            "uci",
            "set",
            buildJsonObject {
                put("config", "wireless")
                put("section", primaryEntry.first)
                put("values", ifaceVals)
            }
        )
        if (setIface is AdapterResult.Failure) return setIface

        val radioName = primaryEntry.second["device"]?.jsonPrimitive?.content
        if (!radioName.isNullOrBlank()) {
            ubusCall(
                "uci",
                "set",
                buildJsonObject {
                    put("config", "wireless")
                    put("section", radioName)
                    put("values", buildJsonObject {
                        put("channel", if (radioName.contains("1")) config.channel5.toString() else config.channel24.toString())
                    })
                }
            )
        }

        val guestEntry = ifaces.firstOrNull { (name, obj) ->
            name.contains("guest", true) || obj["network"]?.jsonPrimitive?.content?.contains("guest", true) == true
        }
        if (guestEntry != null) {
            ubusCall(
                "uci",
                "set",
                buildJsonObject {
                    put("config", "wireless")
                    put("section", guestEntry.first)
                    put("values", buildJsonObject {
                        put("disabled", if (config.guestEnabled) "0" else "1")
                        if (config.guestSsid.isNotBlank()) put("ssid", config.guestSsid)
                        if (config.guestPassword.isNotBlank()) put("key", config.guestPassword)
                        put("isolate", if (config.guestIsolated) "1" else "0")
                    })
                }
            )
        }

        val commit = ubusCall("uci", "commit", buildJsonObject { put("config", "wireless") })
        if (commit is AdapterResult.Failure) return commit
        ubusCall("network", "reload", buildJsonObject {})
        cachedConfig = config
        return AdapterResult.Success(config, "Applied to OpenWrt (${primaryEntry.first}) & reloading Wi-Fi")
    }

    override suspend fun setGuestWifiEnabled(enabled: Boolean): AdapterResult<Unit> {
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        val getRes = ubusCall("uci", "get", buildJsonObject { put("config", "wireless") })
        if (getRes is AdapterResult.Failure) return getRes
        val values = (getRes as AdapterResult.Success).data.getOrNull(1)?.jsonObject?.get("values")?.jsonObject
            ?: return AdapterResult.Failure("No wireless config returned by OpenWrt")
        val guestName = values.entries.firstOrNull { (name, el) ->
            val obj = runCatching { el.jsonObject }.getOrNull()
            obj?.get(".type")?.jsonPrimitive?.content == "wifi-iface" &&
                (name.contains("guest", true) || obj["network"]?.jsonPrimitive?.content?.contains("guest", true) == true)
        }?.key ?: return AdapterResult.Failure("No guest Wi-Fi interface found on this OpenWrt router")

        val setRes = ubusCall(
            "uci",
            "set",
            buildJsonObject {
                put("config", "wireless")
                put("section", guestName)
                put("values", buildJsonObject { put("disabled", if (enabled) "0" else "1") })
            }
        )
        if (setRes is AdapterResult.Failure) return setRes
        val commit = ubusCall("uci", "commit", buildJsonObject { put("config", "wireless") })
        if (commit is AdapterResult.Failure) return commit
        ubusCall("network", "reload", buildJsonObject {})
        cachedConfig = cachedConfig.copy(guestEnabled = enabled)
        return AdapterResult.Success(Unit, if (enabled) "Guest Wi-Fi enabled ($guestName)" else "Guest Wi-Fi blocked ($guestName)")
    }

    override suspend fun rebootRouter(): AdapterResult<Unit> {
        if (ensureSession() is AdapterResult.Failure) return AdapterResult.Failure("OpenWrt login required")
        return when (val r = ubusCall("system", "reboot", buildJsonObject {})) {
            is AdapterResult.Failure -> r
            is AdapterResult.Success -> AdapterResult.Success(Unit, "OpenWrt reboot signal sent")
        }
    }
}

internal fun readBounded(stream: InputStream, maxBytes: Int = 512 * 1024): String {
    val buffer = ByteArray(4096)
    val out = ByteArrayOutputStream()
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
 * Pluggable generic REST API adapter for real router bridges (UniFi proxy, ASUS Merlin, Home Assistant, LAN agent).
 */
class GenericRestRouterAdapter(private val profile: RouterProfile) : RouterAdapter {
    override val displayName = "REST Bridge"
    override val isConfigured = profile.customBaseUrl.isNotBlank()
    private val json = Json { ignoreUnknownKeys = true }
    private var cachedConfig = RouterWifiConfig()

    private suspend fun request(method: String, path: String, body: String? = null): AdapterResult<String> =
        withContext(Dispatchers.IO) {
            val base = profile.customBaseUrl.trim().trimEnd('/')
            if (!NetworkFormatters.isSafeHttpUrl(base)) {
                return@withContext AdapterResult.Failure("Enter a valid http:// or https:// REST base URL")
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
                    isGuest = isGuest,
                    discoveredVia = "REST API"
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
            is AdapterResult.Failure -> AdapterResult.Failure(res.reason)
            is AdapterResult.Success -> runCatching {
                cachedConfig = json.decodeFromString<RouterWifiConfig>(res.data)
                AdapterResult.Success(cachedConfig)
            }.getOrElse { AdapterResult.Failure("Invalid /wifi/config JSON schema") }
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

    override suspend fun setGuestWifiEnabled(enabled: Boolean): AdapterResult<Unit> {
        val body = buildJsonObject { put("enabled", enabled) }.toString()
        return when (val res = request("POST", "/wifi/guest", body)) {
            is AdapterResult.Failure -> res
            is AdapterResult.Success -> {
                cachedConfig = cachedConfig.copy(guestEnabled = enabled)
                AdapterResult.Success(Unit, if (enabled) "Guest Wi-Fi enabled" else "Guest Wi-Fi blocked")
            }
        }
    }

    override suspend fun rebootRouter(): AdapterResult<Unit> =
        when (val res = request("POST", "/router/reboot", "{}")) {
            is AdapterResult.Success -> AdapterResult.Success(Unit)
            is AdapterResult.Failure -> res
        }
}
