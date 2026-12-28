package app.wavepulse.wifi.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.DnsRecordResult
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.PortScanResult
import app.wavepulse.wifi.model.SpeedTestLiveState
import app.wavepulse.wifi.model.SpeedTestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max

/**
 * 100% real local network discovery & diagnostics (zero simulated/demo fallbacks):
 * - Android NsdManager (mDNS / DNS-SD) for Chromecasts, AirPlay, printers, Apple/IoT devices
 * - UPnP / SSDP multicast (239.255.255.250:1900) with SSRF-guarded XML descriptor parsing
 * - Concurrent IPv4 subnet ICMP + TCP reachability sweep + reverse DNS
 * - Read-only router gateway HTTP title/Server banner probe
 * - Wake-on-LAN, 20-port TCP scanner, real ping/loss monitor, DNS lookup
 * - Real Cloudflare HTTPS Download & Upload speed test
 */
class LanScanner {

    private val commonPorts = listOf(
        21 to "FTP",
        22 to "SSH",
        23 to "Telnet",
        53 to "DNS",
        80 to "HTTP",
        139 to "NetBIOS",
        443 to "HTTPS",
        445 to "SMB",
        554 to "RTSP",
        631 to "IPP Print",
        1883 to "MQTT",
        3000 to "Web App",
        3389 to "RDP",
        5000 to "UPnP/API",
        5353 to "mDNS",
        8080 to "HTTP Alt",
        8123 to "Home Assistant",
        8443 to "HTTPS Alt",
        9100 to "JetDirect",
        62078 to "Apple Sync"
    )

    private val mdnsServices = listOf(
        "_googlecast._tcp." to DeviceCategory.TV_MEDIA,
        "_airplay._tcp." to DeviceCategory.TV_MEDIA,
        "_raop._tcp." to DeviceCategory.TV_MEDIA,
        "_spotify-connect._tcp." to DeviceCategory.TV_MEDIA,
        "_ipp._tcp." to DeviceCategory.IOT,
        "_hap._tcp." to DeviceCategory.IOT,
        "_http._tcp." to DeviceCategory.SERVER,
        "_smb._tcp." to DeviceCategory.LAPTOP,
        "_ssh._tcp." to DeviceCategory.SERVER
    )

    suspend fun probeGatewayBanner(gatewayIp: String): String? = withContext(Dispatchers.IO) {
        if (!NetworkFormatters.isValidIpv4(gatewayIp) || !NetworkFormatters.isPrivateLanHost(gatewayIp)) {
            return@withContext null
        }
        for (scheme in listOf("http", "https")) {
            var conn: HttpURLConnection? = null
            val banner = runCatching {
                conn = (URL("$scheme://$gatewayIp/").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 1200
                    readTimeout = 1500
                    instanceFollowRedirects = false
                }
                val server = conn!!.getHeaderField("Server")?.trim()?.takeIf { it.isNotBlank() }
                val stream = runCatching { conn!!.inputStream }.getOrNull()
                val html = stream?.let { readLimited(it, 16 * 1024) }.orEmpty()
                val title = Regex("<title[^>]*>([^<]{1,80})</title>", RegexOption.IGNORE_CASE)
                    .find(html)?.groupValues?.getOrNull(1)?.trim()
                listOfNotNull(title?.takeIf { it.isNotBlank() }, server).firstOrNull()
            }.getOrNull()
            conn?.disconnect()
            if (!banner.isNullOrBlank()) return@withContext banner
        }
        null
    }

    suspend fun discoverLanHosts(
        context: Context,
        localIp: String,
        gatewayIp: String,
        onStatus: (String) -> Unit = {}
    ): List<NetworkDevice> = withContext(Dispatchers.IO) {
        val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val multicastLock = runCatching {
            wm?.createMulticastLock("wavepulse_lan_scan")?.apply { setReferenceCounted(false); acquire() }
        }.getOrNull()

        val found = linkedMapOf<String, NetworkDevice>()
        val mutex = Mutex()

        suspend fun merge(device: NetworkDevice) {
            mutex.withLock {
                val existing = found[device.ip]
                if (existing == null) {
                    found[device.ip] = device
                } else {
                    val betterName = if (existing.name.startsWith("LAN Host") || existing.name.startsWith("Host ")) {
                        device.name
                    } else existing.name
                    val betterMac = existing.mac.ifBlank { device.mac }
                    val betterVendor = if (existing.vendor == "Unknown Vendor" && device.vendor != "Unknown Vendor") {
                        device.vendor
                    } else existing.vendor
                    val betterCat = if (existing.category == DeviceCategory.UNKNOWN) device.category else existing.category
                    val via = (existing.discoveredVia.split(" · ") + device.discoveredVia.split(" · "))
                        .filter { it.isNotBlank() }.distinct().joinToString(" · ")
                    found[device.ip] = existing.copy(
                        name = betterName,
                        mac = betterMac,
                        vendor = betterVendor,
                        category = betterCat,
                        discoveredVia = via
                    )
                }
            }
        }

        try {
            // Always include this phone itself with real IP
            if (NetworkFormatters.isValidIpv4(localIp)) {
                merge(
                    NetworkDevice(
                        id = "self-$localIp",
                        mac = "",
                        ip = localIp,
                        name = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
                        vendor = Build.MANUFACTURER,
                        category = DeviceCategory.PHONE,
                        isCurrentDevice = true,
                        isDiscoveredLive = true,
                        discoveredVia = "This Phone"
                    )
                )
            }

            onStatus("Discovering mDNS, UPnP & LAN devices…")
            coroutineScope {
                val mdnsJob = async { discoverMdns(context.applicationContext, ::merge) }
                val ssdpJob = async { discoverSsdp(gatewayIp, ::merge) }
                val subnetJob = async { discoverSubnet(localIp, gatewayIp, ::merge) }
                mdnsJob.await()
                ssdpJob.await()
                subnetJob.await()
            }
        } finally {
            runCatching { if (multicastLock?.isHeld == true) multicastLock.release() }
        }

        found.values.sortedWith(
            compareByDescending<NetworkDevice> { it.isCurrentDevice }
                .thenByDescending { it.ip == gatewayIp }
                .thenBy { ipSortKey(it.ip) }
        )
    }

    private suspend fun discoverSubnet(
        localIp: String,
        gatewayIp: String,
        onFound: suspend (NetworkDevice) -> Unit
    ) = coroutineScope {
        val prefix = NetworkFormatters.subnetPrefix(localIp) ?: return@coroutineScope
        val arpMap = readArpTable()
        val semaphore = Semaphore(28)
        (1..254).map { host ->
            val ip = "$prefix$host"
            async {
                semaphore.withPermit {
                    if (ip == localIp) return@withPermit
                    val openPorts = probePortsQuick(ip, if (ip == gatewayIp) 400 else 110)
                    val icmpAlive = if (openPorts.isEmpty()) {
                        runCatching { InetAddress.getByName(ip).isReachable(if (ip == gatewayIp) 450 else 140) }
                            .getOrDefault(false)
                    } else true
                    if (!icmpAlive && !arpMap.containsKey(ip) && ip != gatewayIp) return@withPermit
                    val mac = arpMap[ip].orEmpty()
                    val hostname = runCatching {
                        InetAddress.getByName(ip).canonicalHostName
                    }.getOrNull()?.takeIf { it != ip }
                    val friendly = when {
                        ip == gatewayIp -> {
                            val banner = probeGatewayBanner(gatewayIp)
                            banner ?: hostname ?: "Wi-Fi Router"
                        }
                        !hostname.isNullOrBlank() -> hostname
                        62078 in openPorts -> "Apple Device (.$host)"
                        631 in openPorts || 9100 in openPorts -> "Network Printer (.$host)"
                        8123 in openPorts -> "Home Assistant (.$host)"
                        554 in openPorts -> "IP Camera (.$host)"
                        445 in openPorts -> "PC / NAS (.$host)"
                        22 in openPorts -> "Linux / SSH Host (.$host)"
                        else -> "LAN Host .$host"
                    }
                    val category = when {
                        ip == gatewayIp -> DeviceCategory.SERVER
                        62078 in openPorts -> DeviceCategory.PHONE
                        631 in openPorts || 9100 in openPorts || 554 in openPorts || 8123 in openPorts -> DeviceCategory.IOT
                        445 in openPorts -> DeviceCategory.LAPTOP
                        22 in openPorts -> DeviceCategory.SERVER
                        else -> DeviceCategory.UNKNOWN
                    }
                    onFound(
                        NetworkDevice(
                            id = "lan-$ip",
                            mac = mac,
                            ip = ip,
                            name = friendly,
                            vendor = if (mac.isNotBlank()) OuiVendorLookup.lookup(mac) else "MAC hidden by Android",
                            category = category,
                            isDiscoveredLive = true,
                            discoveredVia = if (ip == gatewayIp) "Gateway" else "Subnet"
                        )
                    )
                }
            }
        }.awaitAll()
    }

    private suspend fun discoverMdns(context: Context, onFound: suspend (NetworkDevice) -> Unit) =
        withContext(Dispatchers.IO) {
            val nsd = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return@withContext
            val listeners = mutableListOf<NsdManager.DiscoveryListener>()
            val resolveMutex = Mutex()
            val pendingIps = mutableListOf<Triple<String, String, DeviceCategory>>()

            for ((serviceType, category) in mdnsServices) {
                val listener = object : NsdManager.DiscoveryListener {
                    override fun onDiscoveryStarted(regType: String?) {}
                    override fun onStartDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                    override fun onStopDiscoveryFailed(serviceType: String?, errorCode: Int) {}
                    override fun onDiscoveryStopped(serviceType: String?) {}
                    override fun onServiceLost(service: NsdServiceInfo?) {}
                    override fun onServiceFound(service: NsdServiceInfo?) {
                        service ?: return
                        runCatching {
                            @Suppress("DEPRECATION")
                            nsd.resolveService(service, object : NsdManager.ResolveListener {
                                override fun onResolveFailed(serviceInfo: NsdServiceInfo?, errorCode: Int) {}
                                override fun onServiceResolved(info: NsdServiceInfo?) {
                                    @Suppress("DEPRECATION")
                                    val ip = info?.host?.hostAddress ?: return
                                    val name = info.serviceName?.takeIf { it.isNotBlank() } ?: return
                                    if (NetworkFormatters.isValidIpv4(ip)) {
                                        synchronized(pendingIps) {
                                            pendingIps.add(Triple(ip, name, category))
                                        }
                                    }
                                }
                            })
                        }
                    }
                }
                runCatching {
                    nsd.discoverServices(serviceType, NsdManager.PROTOCOL_DNS_SD, listener)
                    listeners.add(listener)
                }
            }

            delay(2800L)
            listeners.forEach { l -> runCatching { nsd.stopServiceDiscovery(l) } }

            val snapshot = synchronized(pendingIps) { pendingIps.toList() }
            resolveMutex.withLock {
                snapshot.forEach { (ip, name, cat) ->
                    onFound(
                        NetworkDevice(
                            id = "mdns-$ip",
                            mac = "",
                            ip = ip,
                            name = name,
                            vendor = "mDNS Service",
                            category = cat,
                            isDiscoveredLive = true,
                            discoveredVia = "mDNS"
                        )
                    )
                }
            }
        }

    private suspend fun discoverSsdp(gatewayIp: String, onFound: suspend (NetworkDevice) -> Unit) =
        withContext(Dispatchers.IO) {
            val locations = linkedMapOf<String, String>()
            runCatching {
                val socket = DatagramSocket().apply { soTimeout = 1600 }
                try {
                    val mSearch = (
                        "M-SEARCH * HTTP/1.1\r\n" +
                            "HOST: 239.255.255.250:1900\r\n" +
                            "MAN: \"ssdp:discover\"\r\n" +
                            "MX: 1\r\n" +
                            "ST: ssdp:all\r\n\r\n"
                        ).toByteArray(Charsets.UTF_8)
                    val addr = InetAddress.getByName("239.255.255.250")
                    socket.send(DatagramPacket(mSearch, mSearch.size, addr, 1900))
                    val buf = ByteArray(2048)
                    val deadline = System.currentTimeMillis() + 2000L
                    while (System.currentTimeMillis() < deadline) {
                        val packet = DatagramPacket(buf, buf.size)
                        runCatching { socket.receive(packet) }.getOrNull() ?: break
                        val ip = packet.address?.hostAddress ?: continue
                        val msg = String(packet.data, 0, packet.length, Charsets.UTF_8)
                        val loc = Regex("^LOCATION:\\s*(.+)$", setOf(RegexOption.MULTILINE, RegexOption.IGNORE_CASE))
                            .find(msg)?.groupValues?.getOrNull(1)?.trim()
                        if (loc != null && !locations.containsKey(ip)) {
                            locations[ip] = loc
                        }
                    }
                } finally {
                    socket.close()
                }
            }

            locations.forEach { (ip, locationUrl) ->
                if (!NetworkFormatters.isSafeHttpUrl(locationUrl) || !NetworkFormatters.isPrivateLanHost(locationUrl)) {
                    return@forEach
                }
                var conn: HttpURLConnection? = null
                val parsed = runCatching {
                    conn = (URL(locationUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 900
                        readTimeout = 1200
                        instanceFollowRedirects = false
                    }
                    val xml = readLimited(conn!!.inputStream, 32 * 1024)
                    val friendly = xmlTag(xml, "friendlyName")
                    val manufacturer = xmlTag(xml, "manufacturer")
                    friendly to manufacturer
                }.getOrNull()
                conn?.disconnect()

                val name = parsed?.first?.takeIf { it.isNotBlank() }
                    ?: if (ip == gatewayIp) "UPnP Router" else "UPnP Device ($ip)"
                val vendor = parsed?.second?.takeIf { it.isNotBlank() } ?: "UPnP Device"
                val category = when {
                    ip == gatewayIp -> DeviceCategory.SERVER
                    name.contains("TV", true) || name.contains("Cast", true) || name.contains("Sonos", true) -> DeviceCategory.TV_MEDIA
                    name.contains("PlayStation", true) || name.contains("Xbox", true) -> DeviceCategory.GAMING
                    else -> DeviceCategory.IOT
                }
                onFound(
                    NetworkDevice(
                        id = "ssdp-$ip",
                        mac = "",
                        ip = ip,
                        name = name,
                        vendor = vendor,
                        category = category,
                        isDiscoveredLive = true,
                        discoveredVia = "UPnP"
                    )
                )
            }
        }

    private fun xmlTag(xml: String, tag: String): String? =
        Regex("<$tag>([^<]{1,80})</$tag>", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.getOrNull(1)?.trim()

    private fun probePortsQuick(ip: String, timeoutMs: Int): Set<Int> {
        val open = mutableSetOf<Int>()
        for (port in listOf(80, 443, 53, 22, 445, 554, 631, 8123, 9100, 62078)) {
            val hit = runCatching {
                Socket().use { s ->
                    s.connect(InetSocketAddress(ip, port), timeoutMs)
                    true
                }
            }.getOrDefault(false)
            if (hit) open.add(port)
        }
        return open
    }

    private fun readArpTable(): Map<String, String> = runCatching {
        val file = File("/proc/net/arp")
        if (!file.canRead()) return emptyMap()
        val map = mutableMapOf<String, String>()
        file.readLines().drop(1).forEach { line ->
            val parts = line.trim().split(Regex("\\s+"))
            if (parts.size >= 4) {
                val ip = parts[0]
                val mac = parts[3]
                if (mac != "00:00:00:00:00:00" && NetworkFormatters.isValidMac(mac)) {
                    map[ip] = mac.uppercase()
                }
            }
        }
        map
    }.getOrDefault(emptyMap())

    suspend fun sendWakeOnLan(mac: String, broadcastIp: String = "255.255.255.255"): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val clean = mac.trim().uppercase().replace("-", ":")
                if (!NetworkFormatters.isValidMac(clean)) {
                    error("Valid MAC address required for Wake-on-LAN (connect router API or enter MAC)")
                }
                val macBytes = clean.split(":").map { it.toInt(16).toByte() }.toByteArray()
                val packet = ByteArray(6 + 16 * 6)
                for (i in 0..5) packet[i] = 0xFF.toByte()
                for (i in 0..15) {
                    System.arraycopy(macBytes, 0, packet, 6 + i * 6, 6)
                }
                DatagramSocket().use { socket ->
                    socket.broadcast = true
                    val addr = InetAddress.getByName(broadcastIp)
                    socket.send(DatagramPacket(packet, packet.size, addr, 9))
                    socket.send(DatagramPacket(packet, packet.size, addr, 7))
                }
                "Magic packet sent to $clean"
            }
        }

    suspend fun scanPorts(host: String): List<PortScanResult> = withContext(Dispatchers.IO) {
        val target = host.trim()
        val semaphore = Semaphore(10)
        coroutineScope {
            commonPorts.map { (port, service) ->
                async {
                    semaphore.withPermit {
                        val start = System.nanoTime()
                        val open = runCatching {
                            Socket().use { s ->
                                s.connect(InetSocketAddress(target, port), 350)
                                true
                            }
                        }.getOrDefault(false)
                        val elapsed = ((System.nanoTime() - start) / 1_000_000L).toInt()
                        PortScanResult(
                            port = port,
                            service = service,
                            isOpen = open,
                            latencyMs = if (open) max(1, elapsed) else null
                        )
                    }
                }
            }.awaitAll()
        }.sortedWith(compareByDescending<PortScanResult> { it.isOpen }.thenBy { it.port })
    }

    /** Real TCP/ICMP RTT probe. Returns null on timeout (true packet loss). */
    suspend fun pingOnce(target: String): Float? = withContext(Dispatchers.IO) {
        val host = target.trim().ifBlank { "1.1.1.1" }
        for (port in listOf(443, 80, 53)) {
            val start = System.nanoTime()
            val tcp = runCatching {
                Socket().use { s ->
                    s.connect(InetSocketAddress(host, port), 900)
                    ((System.nanoTime() - start) / 1_000_000f)
                }
            }.getOrNull()
            if (tcp != null) return@withContext tcp
        }
        val icmpStart = System.nanoTime()
        val reachable = runCatching {
            InetAddress.getByName(host).isReachable(900)
        }.getOrDefault(false)
        if (reachable) ((System.nanoTime() - icmpStart) / 1_000_000f) else null
    }

    suspend fun dnsLookup(hostname: String): DnsRecordResult = withContext(Dispatchers.IO) {
        val clean = hostname.trim().ifBlank { "one.one.one.one" }
        val start = System.nanoTime()
        runCatching {
            val addrs = InetAddress.getAllByName(clean).mapNotNull { it.hostAddress }.distinct()
            val ms = ((System.nanoTime() - start) / 1_000_000L).coerceAtLeast(1L)
            DnsRecordResult(
                hostname = clean,
                resolver = "System DNS",
                addresses = addrs,
                latencyMs = ms
            )
        }.getOrElse { ex ->
            DnsRecordResult(
                hostname = clean,
                resolver = "System DNS",
                addresses = emptyList(),
                latencyMs = ((System.nanoTime() - start) / 1_000_000L),
                error = ex.message ?: "Lookup failed"
            )
        }
    }

    /**
     * Real HTTPS speed test against Cloudflare Edge (ping + 10 MB download + 3 MB upload).
     * Never emits simulated numbers — reports real network errors if offline/unreachable.
     */
    fun runSpeedTestStream(): Flow<Pair<SpeedTestLiveState, SpeedTestResult?>> = flow {
        val samples = mutableListOf<Float>()

        // 1. Real Latency & Jitter
        emit(SpeedTestLiveState(running = true, phase = "Measuring latency…", progress = 0.05f) to null)
        val rtts = mutableListOf<Float>()
        repeat(5) { idx ->
            val rtt = pingOnce("1.1.1.1")
            if (rtt != null) rtts += rtt
            val avg = if (rtts.isNotEmpty()) rtts.average().toFloat() else 0f
            val jitter = if (rtts.size > 1) rtts.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else 0f
            emit(
                SpeedTestLiveState(
                    running = true,
                    phase = "Measuring latency (${idx + 1}/5)…",
                    progress = 0.05f + idx * 0.03f,
                    pingMs = avg,
                    jitterMs = jitter
                ) to null
            )
        }
        if (rtts.isEmpty()) {
            emit(
                SpeedTestLiveState(
                    running = false,
                    phase = "Offline / unreachable",
                    error = "Could not reach 1.1.1.1. Check your Wi-Fi internet connection."
                ) to null
            )
            return@flow
        }
        val finalPing = rtts.average().toFloat()
        val finalJitter = if (rtts.size > 1) rtts.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else 0f
        val lossPct = ((5 - rtts.size) / 5f) * 100f

        // 2. Real HTTPS Download (10 MB)
        var downConn: HttpURLConnection? = null
        val downBytesTotal = 10_000_000L
        val downResult = runCatching {
            val url = URL("https://speed.cloudflare.com/__down?bytes=$downBytesTotal")
            downConn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 15000
                instanceFollowRedirects = true
            }
            val startNs = System.nanoTime()
            var received = 0L
            var lastEmit = startNs
            val buf = ByteArray(32 * 1024)
            downConn!!.inputStream.use { input ->
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    received += n
                    val nowNs = System.nanoTime()
                    if (nowNs - lastEmit >= 120_000_000L) {
                        val secs = ((nowNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                        val mbps = ((received * 8.0) / 1_000_000.0 / secs).toFloat()
                        samples += mbps
                        val frac = (received.toFloat() / downBytesTotal).coerceIn(0f, 1f)
                        emit(
                            SpeedTestLiveState(
                                running = true,
                                phase = "Testing download…",
                                progress = 0.20f + frac * 0.45f,
                                currentMbps = mbps,
                                downloadMbps = mbps,
                                pingMs = finalPing,
                                jitterMs = finalJitter,
                                samples = samples.toList()
                            ) to null
                        )
                        lastEmit = nowNs
                    }
                }
            }
            val totalSecs = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            ((received * 8.0) / 1_000_000.0 / totalSecs).toFloat()
        }
        downConn?.disconnect()

        val finalDown = downResult.getOrElse { ex ->
            emit(
                SpeedTestLiveState(
                    running = false,
                    phase = "Download failed",
                    pingMs = finalPing,
                    jitterMs = finalJitter,
                    error = "Download test failed: ${ex.message?.take(80) ?: "network error"}"
                ) to null
            )
            return@flow
        }

        // 3. Real HTTPS Upload (3 MB)
        var upConn: HttpURLConnection? = null
        val uploadSize = 3_000_000
        val upSamples = mutableListOf<Float>()
        val upResult = runCatching {
            val url = URL("https://speed.cloudflare.com/__up")
            upConn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 5000
                readTimeout = 15000
                doOutput = true
                setFixedLengthStreamingMode(uploadSize)
                setRequestProperty("Content-Type", "application/octet-stream")
            }
            val chunk = ByteArray(32 * 1024)
            var sent = 0
            val startNs = System.nanoTime()
            var lastEmit = startNs
            upConn!!.outputStream.use { out ->
                while (sent < uploadSize) {
                    val toWrite = minOf(chunk.size, uploadSize - sent)
                    out.write(chunk, 0, toWrite)
                    sent += toWrite
                    val nowNs = System.nanoTime()
                    if (nowNs - lastEmit >= 120_000_000L) {
                        val secs = ((nowNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                        val mbps = ((sent * 8.0) / 1_000_000.0 / secs).toFloat()
                        upSamples += mbps
                        val frac = (sent.toFloat() / uploadSize).coerceIn(0f, 1f)
                        emit(
                            SpeedTestLiveState(
                                running = true,
                                phase = "Testing upload…",
                                progress = 0.65f + frac * 0.33f,
                                currentMbps = mbps,
                                downloadMbps = finalDown,
                                uploadMbps = mbps,
                                pingMs = finalPing,
                                jitterMs = finalJitter,
                                samples = (samples + upSamples).toList()
                            ) to null
                        )
                        lastEmit = nowNs
                    }
                }
            }
            // Consume response so server completes upload measurement
            runCatching { upConn!!.responseCode }
            val totalSecs = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            ((sent * 8.0) / 1_000_000.0 / totalSecs).toFloat()
        }
        upConn?.disconnect()

        val finalUp = upResult.getOrDefault(0f)
        val result = SpeedTestResult(
            id = "spd-${UUID.randomUUID().toString().take(8)}",
            timestampMs = System.currentTimeMillis(),
            downloadMbps = finalDown,
            uploadMbps = finalUp,
            pingMs = finalPing,
            jitterMs = finalJitter,
            packetLossPercent = lossPct,
            serverLabel = "Cloudflare Edge (HTTPS)"
        )
        emit(
            SpeedTestLiveState(
                running = false,
                phase = if (upResult.isSuccess) "Complete" else "Done (upload blocked)",
                progress = 1f,
                currentMbps = finalDown,
                downloadMbps = finalDown,
                uploadMbps = finalUp,
                pingMs = finalPing,
                jitterMs = finalJitter,
                samples = (samples + upSamples).toList()
            ) to result
        )
    }.flowOn(Dispatchers.IO)

    private fun readLimited(stream: java.io.InputStream, maxBytes: Int): String {
        val buf = ByteArray(2048)
        val out = ByteArrayOutputStream()
        stream.use { input ->
            while (out.size() < maxBytes) {
                val n = input.read(buf, 0, minOf(buf.size, maxBytes - out.size()))
                if (n <= 0) break
                out.write(buf, 0, n)
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun ipSortKey(ip: String): Int =
        ip.substringAfterLast(".").toIntOrNull() ?: 999
}
