package app.wavepulse.wifi.data

import android.net.Network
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
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.EOFException
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.NoRouteToHostException
import java.net.ProtocolException
import java.net.Socket
import java.net.SocketException
import java.net.SocketTimeoutException
import java.net.URL
import java.net.URLEncoder
import java.net.UnknownServiceException
import javax.net.ssl.SSLException

internal data class JioApSlot(
    val apIndex: String,
    val radioType: String,
    val baseMac: String,
    val ssid: String,
    val password: String,
    val enabled: Boolean,
    val bssType: String
)

internal data class JioTopologyMeta(
    val deviceMac: String,
    val modelNumber: String,
    val firmwareVersion: String,
    val deviceName: String,
    val wifiEnabled: Boolean,
    val meshEnabled: Boolean,
    val clientCount: Int,
    val radioIndexByBaseMac: Map<String, String>
)

internal data class JioPlatformSession(
    val cookieHeader: String,
    val csrfToken: String?
)

/**
 * Pure JVM parser helpers for JioFiber local JSON (`GET_CGI` / `SET_CGI`)
 * and TeamF1 `platform.cgi` HTML pages.
 */
internal object JioFiberParser {
    private val json = Json { ignoreUnknownKeys = true }
    private val tokenRegex = Regex("""type=["']hidden["'][^>]*name=["']token["'][^>]*value=["']([A-Za-z0-9_-]+)["']""", RegexOption.IGNORE_CASE)
    private val tokenAltRegex = Regex("""name=["']token["'][^>]*value=["']([A-Za-z0-9_-]+)["']""", RegexOption.IGNORE_CASE)
    private val rowRegex = Regex("""<tr[^>]*class=["'][^"']*gradeA[^"']*["'][^>]*>(.*?)</tr>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val cellRegex = Regex("""<td[^>]*>(.*?)</td>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val tagRegex = Regex("""<[^>]+>""")
    private val titleRegex = Regex("""<title[^>]*>([^<]{1,80})</title>""", RegexOption.IGNORE_CASE)

    /** Strips accidental http(s):// prefix, paths, and whitespace from pasted router URLs. */
    fun normalizeHost(raw: String): String {
        val trimmed = raw.trim()
        val noScheme = trimmed
            .removePrefix("http://").removePrefix("HTTP://")
            .removePrefix("https://").removePrefix("HTTPS://")
        return noScheme.substringBefore("/").substringBefore("?").substringBefore("#").trim()
    }

    fun isSameSubnet24(ipA: String?, ipB: String?): Boolean {
        val a = NetworkFormatters.subnetPrefix(ipA.orEmpty()) ?: return true
        val b = NetworkFormatters.subnetPrefix(ipB.orEmpty()) ?: return true
        return a == b
    }

    fun isStreamDropError(err: Throwable): Boolean =
        err is EOFException || err is ProtocolException || err is SocketException

    fun describeNetworkError(host: String, err: Throwable): String = when (err) {
        is UnknownServiceException -> "HTTP blocked by Android security policy for $host"
        is SocketTimeoutException -> "Timed out reaching $host:80 — check Router IP or turn off VPN/mobile data"
        is NoRouteToHostException -> "No route to $host — phone is on a different subnet or VPN"
        is ConnectException -> "Connection refused at $host:80 — router may use a different IP or HTTPS"
        is SSLException -> "TLS/certificate error connecting to $host"
        is EOFException -> "Router at $host closed the HTTP reply unexpectedly"
        is SocketException -> "Connection reset by $host (${err.javaClass.simpleName})"
        else -> "Cannot reach $host (${err.javaClass.simpleName})"
    }

    fun extractHtmlTitle(html: String): String? =
        titleRegex.find(html)?.groupValues?.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }

    fun parseJsonObject(raw: String): JsonObject? {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("{")) return null
        return runCatching { json.parseToJsonElement(trimmed).jsonObject }.getOrNull()
    }

    fun isOkResponse(obj: JsonObject): Boolean {
        val code = obj["Response_Code"]?.jsonPrimitive?.content
        val result = obj["Result"]?.jsonPrimitive?.content
        return code == "200" || result.equals("OK", ignoreCase = true)
    }

    fun isConflictResponse(obj: JsonObject): Boolean {
        val code = obj["Response_Code"]?.jsonPrimitive?.content
        val result = obj["Result"]?.jsonPrimitive?.content.orEmpty()
        val msg = obj["Error_Message"]?.jsonPrimitive?.content.orEmpty()
        return code == "409" ||
            result.contains("conflict", ignoreCase = true) ||
            msg.contains("active session", ignoreCase = true)
    }

    fun isAuthError(httpCode: Int, obj: JsonObject?): Boolean {
        if (httpCode == 401) return true
        val code = obj?.get("Response_Code")?.jsonPrimitive?.content
        val result = obj?.get("Result")?.jsonPrimitive?.content.orEmpty()
        val msg = obj?.get("Error_Message")?.jsonPrimitive?.content.orEmpty()
        return code == "401" ||
            result.contains("Error-Auth", ignoreCase = true) ||
            msg.contains("Unauthorized", ignoreCase = true) ||
            msg.contains("Error-Auth", ignoreCase = true)
    }

    fun extractCookieValue(setCookieHeaders: List<String>, name: String): String? {
        for (header in setCookieHeaders) {
            val firstPart = header.substringBefore(";").trim()
            if (firstPart.startsWith("$name=", ignoreCase = true)) {
                return firstPart.substringAfter("=").trim().takeIf { it.isNotEmpty() }
            }
        }
        return null
    }

    fun extractTeamF1Token(html: String): String? =
        tokenRegex.find(html)?.groupValues?.getOrNull(1)
            ?: tokenAltRegex.find(html)?.groupValues?.getOrNull(1)

    fun parsePlatformLoginError(html: String): String? {
        val lower = html.lowercase()
        return when {
            "active session already exists" in lower ->
                "Another browser or JioHome session is already logged in. Log out there (or wait ~3 min) and retry."
            "login_invalid_credentials" in lower || "invalid username" in lower || "invalid password" in lower ->
                "Wrong JioFiber username or password."
            "unauthorised" in lower || "unauthorized" in lower ->
                "Router rejected the login. Verify username/password and close other admin tabs."
            else -> null
        }
    }

    fun parseTopologyMeta(root: JsonObject): JioTopologyMeta? {
        val nodes = root["Topology"] as? JsonArray ?: return null
        val cap = nodes.firstOrNull { el ->
            runCatching { el.jsonObject["Device_Type"]?.jsonPrimitive?.content.equals("CAP", true) }.getOrDefault(false)
        }?.let { runCatching { it.jsonObject }.getOrNull() }
            ?: runCatching { nodes.firstOrNull()?.jsonObject }.getOrNull()
            ?: return null

        val devObj = runCatching { cap["Device"]?.jsonObject }.getOrNull()
        val radioIndexByMac = linkedMapOf<String, String>()
        val radios = runCatching { cap["Common"]?.jsonObject?.get("radios")?.jsonArray }.getOrNull()
        radios?.forEach { rEl ->
            val r = runCatching { rEl.jsonObject }.getOrNull() ?: return@forEach
            val baseMac = r["base_mac"]?.jsonPrimitive?.content?.trim()?.uppercase().orEmpty()
            val apName = r["AP_Name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (baseMac.isNotEmpty() && apName.isNotEmpty()) {
                radioIndexByMac[baseMac] = apName
            }
        }

        val totalClients = nodes.sumOf { nEl ->
            runCatching { nEl.jsonObject["Clients"]?.jsonArray?.size ?: 0 }.getOrDefault(0)
        }

        return JioTopologyMeta(
            deviceMac = cap["Device_MAC"]?.jsonPrimitive?.content.orEmpty(),
            modelNumber = cap["Device_ModelNumber"]?.jsonPrimitive?.content.orEmpty().ifBlank { "JioFiber" },
            firmwareVersion = devObj?.get("Device_FWVersion")?.jsonPrimitive?.content.orEmpty(),
            deviceName = cap["Device_Name"]?.jsonPrimitive?.content.orEmpty().ifBlank { "JioFiber" },
            wifiEnabled = cap["WiFi_Enable"]?.jsonPrimitive?.content != "0",
            meshEnabled = cap["Mesh_Enable"]?.jsonPrimitive?.content == "1",
            clientCount = totalClients,
            radioIndexByBaseMac = radioIndexByMac
        )
    }

    fun parseTopologyClients(root: JsonObject): List<NetworkDevice> {
        val nodes = root["Topology"] as? JsonArray ?: return emptyList()
        val byKey = linkedMapOf<String, NetworkDevice>()
        for (nodeEl in nodes) {
            val node = runCatching { nodeEl.jsonObject }.getOrNull() ?: continue
            val clients = node["Clients"] as? JsonArray ?: continue
            for (cEl in clients) {
                val c = runCatching { cEl.jsonObject }.getOrNull() ?: continue
                val mac = c["MAC"]?.jsonPrimitive?.content?.trim()?.uppercase()?.replace("-", ":").orEmpty()
                val ip = c["IPv4Address"]?.jsonPrimitive?.content?.trim().orEmpty()
                if (mac.isEmpty() && ip.isEmpty()) continue
                val rawName = c["Device_NickName"]?.jsonPrimitive?.content?.trim().orEmpty()
                val connType = c["Connection Type"]?.jsonPrimitive?.content?.trim()?.lowercase().orEmpty()
                val rssi = c["SignalStrength"]?.jsonPrimitive?.content?.toIntOrNull()?.takeIf { it < 0 }
                val radioType = runCatching {
                    c["Common"]?.jsonObject?.get("radios")?.jsonArray?.firstOrNull()
                        ?.jsonObject?.get("radio_type")?.jsonPrimitive?.content.orEmpty()
                }.getOrDefault("")
                val band = when {
                    radioType.contains("5") -> WifiBand.BAND_5
                    radioType.contains("24") || radioType.contains("2.4") -> WifiBand.BAND_2_4
                    else -> null
                }
                val vendor = if (NetworkFormatters.isValidMac(mac)) OuiVendorLookup.lookup(mac) else ""
                val displayName = rawName.ifBlank {
                    vendor.takeIf { it.isNotBlank() && it != "Unknown" } ?: ip.ifBlank { mac }
                }
                val via = if (connType == "wired") "JioFiber LAN" else "JioFiber Wi-Fi"
                val key = mac.ifBlank { ip }
                byKey[key] = NetworkDevice(
                    id = "jio-${mac.ifBlank { ip }}",
                    mac = mac,
                    ip = ip,
                    name = displayName,
                    vendor = vendor,
                    category = DeviceCategory.UNKNOWN,
                    isOnline = true,
                    isBlocked = false,
                    isDiscoveredLive = true,
                    discoveredVia = via,
                    signalDbm = rssi,
                    band = band,
                    lastSeenMs = System.currentTimeMillis()
                )
            }
        }
        return byKey.values.toList()
    }

    fun parseSsidSlots(
        root: JsonObject,
        radioIndexByBaseMac: Map<String, String> = emptyMap()
    ): Pair<String, List<JioApSlot>> {
        val deviceMac = root["Device_MAC"]?.jsonPrimitive?.content.orEmpty()
        val arr = root["WIFISON_SSID"] as? JsonArray ?: return deviceMac to emptyList()
        val perRadioCounter = mutableMapOf<String, Int>()
        val slots = arr.mapNotNull { el ->
            val obj = runCatching { el.jsonObject }.getOrNull() ?: return@mapNotNull null
            val radio = runCatching {
                obj["Common"]?.jsonObject?.get("radios")?.jsonArray?.firstOrNull()?.jsonObject
            }.getOrNull()
            val radioType = radio?.get("radio_type")?.jsonPrimitive?.content?.trim().orEmpty().ifBlank { "radio_24" }
            val baseMac = radio?.get("base_mac")?.jsonPrimitive?.content?.trim()?.uppercase().orEmpty()
            val fallbackIdx = perRadioCounter.getOrDefault(radioType, 0).also {
                perRadioCounter[radioType] = it + 1
            }.toString()
            val apIndex = radioIndexByBaseMac[baseMac] ?: fallbackIdx
            JioApSlot(
                apIndex = apIndex,
                radioType = radioType,
                baseMac = baseMac,
                ssid = obj["WiFi_AP_SSID"]?.jsonPrimitive?.content.orEmpty(),
                password = obj["WiFi_AP_Password"]?.jsonPrimitive?.content.orEmpty(),
                enabled = obj["WiFi_AP_Enable"]?.jsonPrimitive?.content.equals("true", ignoreCase = true) ||
                    obj["WiFi_AP_Enable"]?.jsonPrimitive?.content == "1",
                bssType = obj["WiFi_BSS_Type"]?.jsonPrimitive?.content.orEmpty()
            )
        }
        return deviceMac to slots
    }

    fun parseTableRows(html: String): List<List<String>> =
        rowRegex.findAll(html).map { rowMatch ->
            cellRegex.findAll(rowMatch.groupValues[1]).map { cellMatch ->
                cellMatch.groupValues[1]
                    .replace(tagRegex, "")
                    .replace("&nbsp;", " ")
                    .replace("&amp;", "&")
                    .replace("&lt;", "<")
                    .replace("&gt;", ">")
                    .replace("&quot;", "\"")
                    .trim()
            }.toList()
        }.filter { it.isNotEmpty() }.toList()

    fun parsePlatformClients(
        dhcpHtml: String,
        wirelessHtml: String,
        apHtml: String
    ): List<NetworkDevice> {
        val apNames = mutableMapOf<String, String>()
        parseTableRows(apHtml).forEach { cols ->
            if (cols.size >= 3) {
                apNames[cols[1].trim()] = cols[2].trim()
            }
        }
        val byMac = linkedMapOf<String, NetworkDevice>()
        parseTableRows(wirelessHtml).forEach { cols ->
            if (cols.size >= 2) {
                val apCode = cols[0]
                val mac = cols[1].trim().uppercase().replace("-", ":")
                if (!NetworkFormatters.isValidMac(mac)) return@forEach
                val vendor = OuiVendorLookup.lookup(mac)
                val apName = apNames[apCode].orEmpty()
                val band = if (apName.contains("5G", true) || apCode.contains("5", true)) WifiBand.BAND_5 else null
                byMac[mac] = NetworkDevice(
                    id = "jio-$mac",
                    mac = mac,
                    ip = "",
                    name = vendor.takeIf { it.isNotBlank() && it != "Unknown" } ?: mac,
                    vendor = vendor,
                    category = DeviceCategory.UNKNOWN,
                    isOnline = true,
                    isDiscoveredLive = true,
                    discoveredVia = "JioFiber Wi-Fi",
                    band = band,
                    lastSeenMs = System.currentTimeMillis()
                )
            }
        }
        parseTableRows(dhcpHtml).forEach { cols ->
            if (cols.size >= 3) {
                val ip = cols[0].trim()
                val hostname = cols.getOrNull(1)?.trim().orEmpty()
                val mac = cols.firstOrNull { NetworkFormatters.isValidMac(it) }
                    ?.trim()?.uppercase()?.replace("-", ":")
                if (mac != null) {
                    val existing = byMac[mac]
                    val vendor = existing?.vendor?.ifBlank { OuiVendorLookup.lookup(mac) } ?: OuiVendorLookup.lookup(mac)
                    val cleanHost = hostname.takeIf { it.isNotBlank() && !NetworkFormatters.isValidMac(it) && it != ip && !it.equals("unknown", true) }
                    byMac[mac] = (existing ?: NetworkDevice(
                        id = "jio-$mac",
                        mac = mac,
                        ip = ip,
                        name = cleanHost ?: vendor.takeIf { it.isNotBlank() && it != "Unknown" } ?: ip.ifBlank { mac },
                        vendor = vendor,
                        category = DeviceCategory.UNKNOWN,
                        isOnline = true,
                        isDiscoveredLive = true,
                        discoveredVia = "JioFiber DHCP",
                        lastSeenMs = System.currentTimeMillis()
                    )).copy(
                        ip = ip.takeIf { NetworkFormatters.isValidIpv4(it) } ?: existing?.ip.orEmpty(),
                        name = cleanHost ?: existing?.name ?: vendor.takeIf { it.isNotBlank() && it != "Unknown" } ?: ip.ifBlank { mac }
                    )
                }
            }
        }
        return byMac.values.toList()
    }
}

/**
 * Native JioFiber router adapter speaking:
 * 1) JioHome local JSON API (`http://<gateway>/GET_CGI` & `/SET_CGI`) — Login/ForcedLogin, Topology,
 *    SSIDGet, SSIDPSKSet, Rename, MeshOnOff.
 * 2) Standard TeamF1 web form endpoint (`http://<gateway>/platform.cgi`) for reboot and as a
 *    read-only fallback for connected client tables on firmware builds without GET_CGI.
 *
 * Strictly LAN-only: never contacts Jio cloud endpoints (`api.jio.com`), never logs credentials
 * or session tokens, and never follows redirects.
 */
class JioFiberRouterAdapter(
    private val profile: RouterProfile,
    private val wifiNetworkProvider: () -> Network? = { null }
) : RouterAdapter {
    private val normalizedHost = JioFiberParser.normalizeHost(profile.host)
    override val displayName = "JioFiber (${normalizedHost.ifBlank { "192.168.29.1" }})"
    override val isConfigured = normalizedHost.isNotBlank() && profile.apiToken.isNotBlank()

    private val sessionMutex = Mutex()
    private var uidCookie: String? = null
    private var jsonApiSupported: Boolean? = null
    private var cachedMeta: JioTopologyMeta? = null
    private var cachedSlots: List<JioApSlot> = emptyList()
    private var cachedConfig: RouterWifiConfig = RouterWifiConfig()
    private var cachedDeviceMac: String = ""

    private fun validateLanHost(requirePassword: Boolean = true): AdapterResult.Failure? {
        if (!NetworkFormatters.isSafeRouterHost(normalizedHost)) {
            return AdapterResult.Failure("Enter a valid JioFiber IP (e.g. 192.168.29.1)")
        }
        if (!NetworkFormatters.isPrivateLanHost(normalizedHost)) {
            return AdapterResult.Failure("JioFiber direct login only allows private local network IPs")
        }
        if (requirePassword && profile.apiToken.isBlank()) {
            return AdapterResult.Failure("Enter your JioFiber admin password")
        }
        return null
    }

    private fun effectiveUsername(): String = profile.username.trim().ifBlank { "admin" }

    private fun baseHttpUrl(): String = "http://$normalizedHost"

    private fun openLanConnection(url: URL): HttpURLConnection {
        val net = wifiNetworkProvider()
        val raw = if (net != null) {
            runCatching { net.openConnection(url) }.getOrElse { url.openConnection() }
        } else {
            url.openConnection()
        }
        return raw as HttpURLConnection
    }

    private data class HttpReply(
        val code: Int,
        val body: String,
        val setCookies: List<String>,
        val location: String? = null
    )

    private fun postCgiJson(
        endpoint: String,
        requestMethod: String,
        payload: JsonObject,
        uid: String? = null
    ): Result<HttpReply> = runCatching {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("${baseHttpUrl()}/$endpoint")
            val bodyBytes = payload.toString().toByteArray(Charsets.UTF_8)
            conn = openLanConnection(url).apply {
                this.requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 6000
                instanceFollowRedirects = false
                doOutput = true
                setFixedLengthStreamingMode(bodyBytes.size)
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json, */*")
                setRequestProperty("Connection", "close")
                setRequestProperty("RequestMethod", requestMethod)
                if (!uid.isNullOrBlank()) {
                    setRequestProperty("Cookie", "uid=$uid")
                }
            }
            conn.outputStream.use { it.write(bodyBytes) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { readBounded(it) }.orEmpty()
            val setCookies = conn.headerFields
                .filterKeys { it != null && it.equals("Set-Cookie", ignoreCase = true) }
                .values
                .flatten()
            val location = conn.getHeaderField("Location")
            HttpReply(code, body, setCookies, location)
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun loginJsonApiLocked(): AdapterResult<String> {
        val creds = buildJsonObject {
            put("Admin_Name", effectiveUsername())
            put("Admin_Password", profile.apiToken)
        }
        var reply = postCgiJson("SET_CGI", "Login", creds)
            .getOrElse { err ->
                // Embedded servers that abruptly close /SET_CGI may still serve /platform.cgi.
                if (JioFiberParser.isStreamDropError(err)) {
                    jsonApiSupported = false
                    return AdapterResult.Failure("JSON_API_UNAVAILABLE")
                }
                return AdapterResult.Failure(JioFiberParser.describeNetworkError(normalizedHost, err))
            }

        if (reply.code in listOf(301, 302, 303, 307, 308)) {
            val target = reply.location.orEmpty()
            return if (target.startsWith("https://", ignoreCase = true)) {
                AdapterResult.Failure("Router redirected to HTTPS ($target) — check self-signed TLS or open Router Page")
            } else {
                jsonApiSupported = false
                AdapterResult.Failure("JSON_API_UNAVAILABLE")
            }
        }

        if (reply.code in listOf(400, 403, 404, 405, 500, 501)) {
            jsonApiSupported = false
            return AdapterResult.Failure("JSON_API_UNAVAILABLE")
        }

        var obj = JioFiberParser.parseJsonObject(reply.body)
        if (obj == null) {
            jsonApiSupported = false
            return AdapterResult.Failure("JSON_API_UNAVAILABLE")
        }

        // If a previous browser or JioHome session is still active, reclaim it with ForcedLogin.
        if (JioFiberParser.isConflictResponse(obj)) {
            reply = postCgiJson("SET_CGI", "ForcedLogin", creds)
                .getOrElse { err -> return AdapterResult.Failure(JioFiberParser.describeNetworkError(normalizedHost, err)) }
            obj = JioFiberParser.parseJsonObject(reply.body)
                ?: return AdapterResult.Failure("Unexpected reply during JioFiber login")
        }

        if (JioFiberParser.isAuthError(reply.code, obj)) {
            return AdapterResult.Failure("Wrong JioFiber username or password (check router sticker or MyJio app)")
        }

        if (!JioFiberParser.isOkResponse(obj)) {
            val err = obj["Error_Message"]?.jsonPrimitive?.content?.take(80)
            return AdapterResult.Failure(err?.ifBlank { null } ?: "JioFiber login failed (HTTP ${reply.code})")
        }

        val uid = obj["uid"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: JioFiberParser.extractCookieValue(reply.setCookies, "uid")
            ?: return AdapterResult.Failure("JioFiber accepted login but returned no session token")

        uidCookie = uid
        jsonApiSupported = true
        return AdapterResult.Success(uid)
    }

    private suspend fun callJsonAuthed(
        endpoint: String,
        requestMethod: String,
        payload: JsonObject
    ): AdapterResult<JsonObject> = withContext(Dispatchers.IO) {
        validateLanHost()?.let { return@withContext it }
        sessionMutex.withLock {
            if (jsonApiSupported == false) return@withLock AdapterResult.Failure("JSON_API_UNAVAILABLE")
            val activeUid = uidCookie ?: when (val login = loginJsonApiLocked()) {
                is AdapterResult.Failure -> return@withLock login
                is AdapterResult.Success -> login.data
            }
            var reply = postCgiJson(endpoint, requestMethod, payload, activeUid)
                .getOrElse { err -> return@withLock AdapterResult.Failure(JioFiberParser.describeNetworkError(normalizedHost, err)) }
            var obj = JioFiberParser.parseJsonObject(reply.body)
            if (JioFiberParser.isAuthError(reply.code, obj)) {
                uidCookie = null
                val relogin = loginJsonApiLocked()
                if (relogin is AdapterResult.Failure) return@withLock relogin
                val freshUid = (relogin as AdapterResult.Success).data
                reply = postCgiJson(endpoint, requestMethod, payload, freshUid)
                    .getOrElse { err -> return@withLock AdapterResult.Failure(JioFiberParser.describeNetworkError(normalizedHost, err)) }
                obj = JioFiberParser.parseJsonObject(reply.body)
            }
            if (obj == null) {
                return@withLock AdapterResult.Failure("Unexpected non-JSON reply from JioFiber ($requestMethod, HTTP ${reply.code})")
            }
            if (JioFiberParser.isAuthError(reply.code, obj)) {
                return@withLock AdapterResult.Failure("JioFiber session expired — log in again")
            }
            if (!JioFiberParser.isOkResponse(obj)) {
                val err = obj["Error_Message"]?.jsonPrimitive?.content?.take(100)
                return@withLock AdapterResult.Failure(err?.ifBlank { null } ?: "JioFiber rejected $requestMethod")
            }
            AdapterResult.Success(obj)
        }
    }

    private fun postPlatformForm(
        form: Map<String, String>,
        cookieHeader: String,
        refererPage: String = ""
    ): Result<HttpReply> = runCatching {
        var conn: HttpURLConnection? = null
        try {
            val base = "${baseHttpUrl()}/platform.cgi"
            val encoded = form.entries.joinToString("&") { (k, v) ->
                "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
            }.toByteArray(Charsets.UTF_8)
            conn = openLanConnection(URL(base)).apply {
                requestMethod = "POST"
                connectTimeout = 4000
                readTimeout = 6000
                instanceFollowRedirects = false
                doOutput = true
                setFixedLengthStreamingMode(encoded.size)
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*")
                setRequestProperty("Connection", "close")
                setRequestProperty("Origin", baseHttpUrl())
                setRequestProperty("Referer", if (refererPage.isBlank()) base else "$base?page=$refererPage")
                if (cookieHeader.isNotBlank()) {
                    setRequestProperty("Cookie", cookieHeader)
                }
            }
            conn.outputStream.use { it.write(encoded) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { readBounded(it, 768 * 1024) }.orEmpty()
            val setCookies = conn.headerFields
                .filterKeys { it != null && it.equals("Set-Cookie", ignoreCase = true) }
                .values
                .flatten()
            HttpReply(code, body, setCookies, conn.getHeaderField("Location"))
        } finally {
            conn?.disconnect()
        }
    }

    private fun getPlatformPage(page: String, cookieHeader: String): Result<String> = runCatching {
        var conn: HttpURLConnection? = null
        try {
            val url = URL("${baseHttpUrl()}/platform.cgi?page=${URLEncoder.encode(page, "UTF-8")}")
            conn = openLanConnection(url).apply {
                requestMethod = "GET"
                connectTimeout = 4000
                readTimeout = 6000
                instanceFollowRedirects = false
                setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*")
                setRequestProperty("Connection", "close")
                setRequestProperty("Referer", "${baseHttpUrl()}/platform.cgi")
                setRequestProperty("Cookie", cookieHeader)
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            stream?.let { readBounded(it, 768 * 1024) }.orEmpty()
        } finally {
            conn?.disconnect()
        }
    }

    private suspend fun <T> withPlatformSession(
        block: (JioPlatformSession) -> AdapterResult<T>
    ): AdapterResult<T> = withContext(Dispatchers.IO) {
        validateLanHost()?.let { return@withContext it }
        sessionMutex.withLock {
            val loginReply = postPlatformForm(
                form = mapOf(
                    "thispage" to "index.html",
                    "users.username" to effectiveUsername(),
                    "users.password" to profile.apiToken,
                    "button.login.users.dashboard" to "Login"
                ),
                cookieHeader = "recordModified=1"
            ).getOrElse { err ->
                return@withLock AdapterResult.Failure(JioFiberParser.describeNetworkError(normalizedHost, err))
            }

            if (loginReply.code in listOf(301, 302, 303, 307, 308)) {
                val loc = loginReply.location.orEmpty()
                return@withLock AdapterResult.Failure("Router redirected /platform.cgi to $loc")
            }
            if (loginReply.code == 404) {
                return@withLock AdapterResult.Failure("This router doesn't expose /platform.cgi or /SET_CGI at $normalizedHost")
            }
            val loginCookie = JioFiberParser.extractCookieValue(loginReply.setCookies, "TeamF1Login")
            val err = JioFiberParser.parsePlatformLoginError(loginReply.body)
            val token = JioFiberParser.extractTeamF1Token(loginReply.body)
            if (loginCookie == null || (err != null && token == null)) {
                val title = JioFiberParser.extractHtmlTitle(loginReply.body)?.let { " (page: $it)" }.orEmpty()
                return@withLock AdapterResult.Failure(err ?: "JioFiber login rejected (HTTP ${loginReply.code}$title) — verify username/password")
            }

            val cookieHeader = "TeamF1Login=$loginCookie"
            try {
                block(JioPlatformSession(cookieHeader, token))
            } finally {
                // Close session cleanly so JioFiber doesn't keep the 3-minute single-session lock.
                runCatching { getPlatformPage("index.html", cookieHeader) }
            }
        }
    }

    /**
     * Unauthenticated LAN probe used when troubleshooting connectivity.
     * Never sends username, password, cookies, or tokens.
     */
    override suspend fun diagnoseConnection(): String = withContext(Dispatchers.IO) {
        validateLanHost(requirePassword = false)?.let { return@withContext it.reason }
        val wifiBound = wifiNetworkProvider() != null
        val port80 = probeTcp(normalizedHost, 80)
        val port443 = probeTcp(normalizedHost, 443)
        val rootInfo = if (port80 == "Open") probeHttpPath("/") else "skipped"
        val cgiInfo = if (port80 == "Open") probeHttpPath("/platform.cgi") else "skipped"
        val jsonInfo = if (port80 == "Open") probeHttpPath("/SET_CGI") else "skipped"
        buildString {
            append("Host: $normalizedHost · Wi-Fi bound: ${if (wifiBound) "Yes" else "No"}\n")
            append("TCP 80 (HTTP): $port80 · TCP 443 (HTTPS): $port443\n")
            append("GET /: $rootInfo\n")
            append("GET /platform.cgi: $cgiInfo\n")
            append("GET /SET_CGI: $jsonInfo")
        }
    }

    private fun probeTcp(host: String, port: Int): String = runCatching {
        val factory = wifiNetworkProvider()?.socketFactory
        val socket = (factory?.createSocket() ?: Socket())
        socket.use { s ->
            s.connect(InetSocketAddress(host, port), 1500)
        }
        "Open"
    }.getOrElse { err ->
        when (err) {
            is SocketTimeoutException -> "Timed out"
            is ConnectException -> "Refused"
            is NoRouteToHostException -> "No route"
            else -> err.javaClass.simpleName
        }
    }

    private fun probeHttpPath(path: String): String = runCatching {
        var conn: HttpURLConnection? = null
        try {
            conn = openLanConnection(URL("${baseHttpUrl()}$path")).apply {
                requestMethod = "GET"
                connectTimeout = 1800
                readTimeout = 2000
                instanceFollowRedirects = false
                setRequestProperty("Connection", "close")
            }
            val code = conn.responseCode
            val loc = conn.getHeaderField("Location")?.take(60)
            val srv = conn.getHeaderField("Server")?.take(32)
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val snippet = stream?.let { readBounded(it, 8 * 1024) }.orEmpty()
            val title = JioFiberParser.extractHtmlTitle(snippet)?.take(40)
            buildList {
                add("HTTP $code")
                if (!title.isNullOrBlank()) add("'$title'")
                if (!srv.isNullOrBlank()) add(srv)
                if (!loc.isNullOrBlank()) add("-> $loc")
            }.joinToString(" · ")
        } finally {
            conn?.disconnect()
        }
    }.getOrElse { err -> err.javaClass.simpleName }

    override suspend fun testConnection(): AdapterResult<String> {
        validateLanHost()?.let { return it }
        val topo = callJsonAuthed("GET_CGI", "Topology", buildJsonObject { put("Topology", buildJsonObject {}) })
        if (topo is AdapterResult.Success) {
            val meta = JioFiberParser.parseTopologyMeta(topo.data)
            cachedMeta = meta
            if (meta != null && meta.deviceMac.isNotBlank()) cachedDeviceMac = meta.deviceMac
            val model = meta?.modelNumber ?: "JioFiber"
            val fw = meta?.firmwareVersion?.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            val count = meta?.clientCount ?: JioFiberParser.parseTopologyClients(topo.data).size
            return AdapterResult.Success("Connected to $model$fw · $count device(s) live")
        }
        if (topo is AdapterResult.Failure && topo.reason != "JSON_API_UNAVAILABLE") {
            return topo
        }
        // Fallback for older/different JioFiber builds without GET_CGI/SET_CGI
        return withPlatformSession { session ->
            val dhcp = getPlatformPage("lanDhcpLeasedClients.html", session.cookieHeader).getOrDefault("")
            val wl = getPlatformPage("wirelessClients.html", session.cookieHeader).getOrDefault("")
            val aps = getPlatformPage("accessPoints.html", session.cookieHeader).getOrDefault("")
            val count = JioFiberParser.parsePlatformClients(dhcp, wl, aps).size
            AdapterResult.Success("Connected to JioFiber web mode · $count device(s) · reboot & device list ready")
        }
    }

    override suspend fun fetchClients(): AdapterResult<List<NetworkDevice>> {
        validateLanHost()?.let { return it }
        val topo = callJsonAuthed("GET_CGI", "Topology", buildJsonObject { put("Topology", buildJsonObject {}) })
        if (topo is AdapterResult.Success) {
            cachedMeta = JioFiberParser.parseTopologyMeta(topo.data)
            cachedMeta?.deviceMac?.takeIf { it.isNotBlank() }?.let { cachedDeviceMac = it }
            return AdapterResult.Success(JioFiberParser.parseTopologyClients(topo.data))
        }
        if (topo is AdapterResult.Failure && topo.reason != "JSON_API_UNAVAILABLE") {
            return topo
        }
        return withPlatformSession { session ->
            val dhcp = getPlatformPage("lanDhcpLeasedClients.html", session.cookieHeader).getOrDefault("")
            val wl = getPlatformPage("wirelessClients.html", session.cookieHeader).getOrDefault("")
            val aps = getPlatformPage("accessPoints.html", session.cookieHeader).getOrDefault("")
            AdapterResult.Success(JioFiberParser.parsePlatformClients(dhcp, wl, aps))
        }
    }

    override suspend fun fetchWifiConfig(): AdapterResult<RouterWifiConfig> {
        validateLanHost()?.let { return it }
        val res = callJsonAuthed("GET_CGI", "SSIDGet", buildJsonObject { put("WiFi_AP", buildJsonObject {}) })
        if (res is AdapterResult.Failure) {
            return if (res.reason == "JSON_API_UNAVAILABLE") {
                AdapterResult.Failure("This JioFiber firmware doesn't expose SSIDGet — open Wi-Fi Page in Admin Portal")
            } else res
        }
        val root = (res as AdapterResult.Success).data
        val (devMac, slots) = JioFiberParser.parseSsidSlots(root, cachedMeta?.radioIndexByBaseMac.orEmpty())
        if (devMac.isNotBlank()) cachedDeviceMac = devMac
        cachedSlots = slots

        val primary = slots.firstOrNull { it.enabled } ?: slots.firstOrNull()
        val guest = slots.firstOrNull {
            it != primary && it.ssid.contains("guest", ignoreCase = true)
        } ?: slots.firstOrNull { it != primary && it.ssid.isNotBlank() && it.ssid != primary?.ssid }

        cachedConfig = cachedConfig.copy(
            ssid = primary?.ssid ?: cachedConfig.ssid,
            password = primary?.password ?: cachedConfig.password,
            guestEnabled = guest?.enabled ?: false,
            guestSsid = guest?.ssid.orEmpty(),
            guestPassword = guest?.password.orEmpty()
        )
        return AdapterResult.Success(cachedConfig)
    }

    override suspend fun updateWifiConfig(config: RouterWifiConfig): AdapterResult<RouterWifiConfig> {
        validateLanHost()?.let { return it }
        if (config.ssid.isBlank()) {
            return AdapterResult.Failure("Wi-Fi name (SSID) cannot be empty")
        }
        if (config.password.isNotEmpty() && config.password.length !in 8..63) {
            return AdapterResult.Failure("Wi-Fi password must be 8–63 characters")
        }
        // Ensure we have current AP indices and Device_MAC before issuing SSIDPSKSet.
        if (cachedSlots.isEmpty() || cachedDeviceMac.isBlank()) {
            val loaded = fetchWifiConfig()
            if (loaded is AdapterResult.Failure) return loaded
        }
        val devMac = cachedDeviceMac.ifBlank { cachedMeta?.deviceMac.orEmpty() }
        if (devMac.isBlank() || cachedSlots.isEmpty()) {
            return AdapterResult.Failure("Couldn't read JioFiber Wi-Fi AP slots — try refreshing or use Open Admin Page")
        }

        // Update primary enabled AP(s) sharing the current main SSID (covers 2.4 GHz + 5 GHz combined SSID).
        val oldPrimarySsid = cachedConfig.ssid
        val targets = cachedSlots.filter { slot ->
            slot.enabled && (oldPrimarySsid.isBlank() || slot.ssid == oldPrimarySsid)
        }.ifEmpty { listOfNotNull(cachedSlots.firstOrNull { it.enabled } ?: cachedSlots.firstOrNull()) }

        var appliedCount = 0
        for (slot in targets) {
            val body = buildJsonObject {
                put("WiFi_AP", slot.apIndex)
                put("WiFi_AP_SSID", config.ssid.trim())
                put("WiFi_AP_Password", config.password)
                put("Device_MAC", devMac)
                put("Common", buildJsonObject {
                    put("radios", buildJsonArray {
                        add(buildJsonObject { put("radio_type", slot.radioType) })
                    })
                })
            }
            when (val r = callJsonAuthed("SET_CGI", "SSIDPSKSet", body)) {
                is AdapterResult.Failure -> {
                    return if (appliedCount > 0) {
                        AdapterResult.Failure("Updated $appliedCount AP(s), failed on ${slot.radioType}: ${r.reason}")
                    } else r
                }
                is AdapterResult.Success -> appliedCount++
            }
        }

        cachedConfig = cachedConfig.copy(ssid = config.ssid.trim(), password = config.password)
        val extraNote = if (config.channel24 != cachedConfig.channel24 || config.channel5 != cachedConfig.channel5) {
            " · channel/width needs Admin Page"
        } else ""
        return AdapterResult.Success(
            cachedConfig,
            "Applied Wi-Fi name/password to $appliedCount JioFiber radio(s)$extraNote"
        )
    }

    override suspend fun renameDevice(mac: String, nickname: String): AdapterResult<Unit> {
        validateLanHost()?.let { return it }
        val cleanMac = mac.trim().uppercase().replace("-", ":")
        if (!NetworkFormatters.isValidMac(cleanMac)) {
            return AdapterResult.Failure("Valid MAC address required to rename on JioFiber")
        }
        if (nickname.isBlank()) {
            return AdapterResult.Failure("Device name cannot be empty")
        }
        val body = buildJsonObject {
            put("Device_NickName", nickname.trim().take(32))
            put("Device_Type", "LAN")
            put("Device_MAC", cleanMac)
        }
        return when (val r = callJsonAuthed("SET_CGI", "Rename", body)) {
            is AdapterResult.Failure -> r
            is AdapterResult.Success -> AdapterResult.Success(Unit, "Renamed on JioFiber router")
        }
    }

    override suspend fun setMeshEnabled(enabled: Boolean): AdapterResult<Unit> {
        validateLanHost()?.let { return it }
        val body = buildJsonObject { put("Mesh_Enable", if (enabled) "1" else "0") }
        return when (val r = callJsonAuthed("SET_CGI", "MeshOnOff", body)) {
            is AdapterResult.Failure -> r
            is AdapterResult.Success -> AdapterResult.Success(
                Unit,
                if (enabled) "JioFiber EasyMesh turned on" else "JioFiber EasyMesh turned off"
            )
        }
    }

    override suspend fun setDeviceBlocked(mac: String, blocked: Boolean): AdapterResult<Unit> =
        AdapterResult.Failure("JioFiber's local API doesn't expose device blocking — tap MAC Filter / Admin Page or use MyJio")

    override suspend fun addAllowedDevice(
        name: String,
        mac: String,
        category: DeviceCategory,
        isGuest: Boolean
    ): AdapterResult<NetworkDevice> =
        AdapterResult.Failure("JioFiber's local API doesn't expose MAC allowlists — use Admin Page → Access Points")

    override suspend fun removeDevice(mac: String): AdapterResult<Unit> =
        AdapterResult.Failure("JioFiber's local API doesn't expose removing clients — use Admin Page → MAC Filter")

    override suspend fun setBandwidthLimit(mac: String, downMbps: Int?, upMbps: Int?): AdapterResult<Unit> =
        AdapterResult.Failure("JioFiber's local API doesn't expose per-device speed caps — open Admin Page → Speed Profiles")

    override suspend fun pauseDevice(mac: String, durationMinutes: Int?): AdapterResult<Unit> =
        AdapterResult.Failure("JioFiber's local API doesn't expose pausing devices — use MyJio or Admin Page → MAC Filter")

    override suspend fun setGuestWifiEnabled(enabled: Boolean): AdapterResult<Unit> =
        AdapterResult.Failure("JioFiber's local JSON API doesn't expose a guest on/off toggle — open Admin Page → Access Points")

    override suspend fun rebootRouter(): AdapterResult<Unit> = withPlatformSession { session ->
        val token = session.csrfToken
            ?: return@withPlatformSession AdapterResult.Failure("Could not read CSRF token from JioFiber — reboot from Admin Page")
        val reply = postPlatformForm(
            form = mapOf(
                "thispage" to "factoryDefault.html",
                "token" to token,
                "button.reboot.statusPage" to "Reboot"
            ),
            cookieHeader = session.cookieHeader,
            refererPage = "factoryDefault.html"
        ).getOrElse {
            return@withPlatformSession AdapterResult.Failure("Failed sending reboot signal to JioFiber")
        }
        if (reply.code in 200..299) {
            AdapterResult.Success(Unit, "JioFiber reboot initiated (takes ~90 seconds)")
        } else {
            AdapterResult.Failure("JioFiber rejected reboot (HTTP ${reply.code})")
        }
    }
}
