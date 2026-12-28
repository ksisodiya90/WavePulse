package app.wavepulse.wifi.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import app.wavepulse.wifi.domain.DeviceFingerprinter
import app.wavepulse.wifi.domain.DiagnosticReportBuilder
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.DnsBenchmarkEntry
import app.wavepulse.wifi.model.DnsRecordResult
import app.wavepulse.wifi.model.LocalThroughputState
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.PortScanResult
import app.wavepulse.wifi.model.SpeedTestLiveState
import app.wavepulse.wifi.model.SpeedTestResult
import app.wavepulse.wifi.model.TracerouteHop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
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
                    val vendor = if (mac.isNotBlank()) OuiVendorLookup.lookup(mac) else "MAC hidden by Android"
                    val (osFp, fpCat) = DeviceFingerprinter.fingerprint(
                        openPorts = openPorts,
                        banner = friendly,
                        vendor = vendor,
                        isGateway = ip == gatewayIp
                    )
                    val category = if (fpCat != DeviceCategory.UNKNOWN) fpCat else DeviceCategory.UNKNOWN
                    onFound(
                        NetworkDevice(
                            id = "lan-$ip",
                            mac = mac,
                            ip = ip,
                            name = friendly,
                            osFingerprint = osFp,
                            openPorts = openPorts.sorted(),
                            vendor = vendor,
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
     * Benchmarks real DNS resolver latency (UDP port 53, RFC 1035 A-record query)
     * across System/Router DNS, Cloudflare (1.1.1.1), Google (8.8.8.8), and Quad9 (9.9.9.9).
     */
    suspend fun benchmarkDnsResolvers(
        hostname: String,
        systemDnsIp: String? = null
    ): List<DnsBenchmarkEntry> = withContext(Dispatchers.IO) {
        val clean = hostname.trim().ifBlank { "one.one.one.one" }
            .removePrefix("https://").removePrefix("http://").substringBefore("/")
        val targets = buildList {
            if (!systemDnsIp.isNullOrBlank() && NetworkFormatters.isValidIpv4(systemDnsIp)) {
                add("Current DNS" to systemDnsIp)
            }
            add("Cloudflare" to "1.1.1.1")
            add("Google" to "8.8.8.8")
            add("Quad9" to "9.9.9.9")
        }.distinctBy { it.second }

        coroutineScope {
            targets.map { (label, serverIp) ->
                async(Dispatchers.IO) {
                    queryDnsUdp(label = label, serverIp = serverIp, hostname = clean)
                }
            }.awaitAll()
        }.sortedWith(compareBy<DnsBenchmarkEntry> { it.latencyMs == null }.thenBy { it.latencyMs ?: Long.MAX_VALUE })
    }

    private fun queryDnsUdp(label: String, serverIp: String, hostname: String): DnsBenchmarkEntry {
        val labels = hostname.split(".").filter { it.isNotEmpty() }
        if (labels.isEmpty() || labels.any { it.length > 63 || it.any { c -> c.code > 127 } }) {
            return DnsBenchmarkEntry(label, serverIp, null, error = "Invalid domain")
        }
        return runCatching {
            val packetOut = ByteArrayOutputStream().apply {
                // Header: txId=0x2A51, RD=1 (0x0100), QDCOUNT=1, AN/NS/AR=0
                write(byteArrayOf(0x2A, 0x51, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00))
                labels.forEach { part ->
                    val b = part.toByteArray(Charsets.US_ASCII)
                    write(b.size)
                    write(b)
                }
                write(0x00) // Root terminator
                write(byteArrayOf(0x00, 0x01, 0x00, 0x01)) // QTYPE=A, QCLASS=IN
            }.toByteArray()

            val respBuf = ByteArray(512)
            val startNs = System.nanoTime()
            val len = DatagramSocket().use { socket ->
                socket.soTimeout = 1500
                socket.send(DatagramPacket(packetOut, packetOut.size, InetAddress.getByName(serverIp), 53))
                val respPacket = DatagramPacket(respBuf, respBuf.size)
                socket.receive(respPacket)
                respPacket.length
            }
            val ms = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val resolvedIp = parseFirstARecord(respBuf, len)
            if (resolvedIp != null) {
                DnsBenchmarkEntry(label, serverIp, ms, resolvedIp = resolvedIp)
            } else {
                DnsBenchmarkEntry(label, serverIp, ms, error = "No IPv4 answer")
            }
        }.getOrElse { ex ->
            DnsBenchmarkEntry(label, serverIp, null, error = ex.message?.take(40) ?: "Timeout")
        }
    }

    private fun parseFirstARecord(buf: ByteArray, len: Int): String? {
        if (len < 12) return null
        val qdCount = ((buf[4].toInt() and 0xFF) shl 8) or (buf[5].toInt() and 0xFF)
        val anCount = ((buf[6].toInt() and 0xFF) shl 8) or (buf[7].toInt() and 0xFF)
        if (anCount <= 0) return null
        var idx = 12
        // Skip question section
        repeat(qdCount) {
            while (idx < len) {
                val l = buf[idx].toInt() and 0xFF
                if (l == 0) { idx++; break }
                if ((l and 0xC0) == 0xC0) { idx += 2; break }
                idx += l + 1
            }
            idx += 4 // QTYPE + QCLASS
        }
        // Inspect answers for first IPv4 A record (type 1, class 1, rdlength 4)
        repeat(anCount) {
            if (idx >= len) return null
            while (idx < len) {
                val l = buf[idx].toInt() and 0xFF
                if (l == 0) { idx++; break }
                if ((l and 0xC0) == 0xC0) { idx += 2; break }
                idx += l + 1
            }
            if (idx + 10 > len) return null
            val type = ((buf[idx].toInt() and 0xFF) shl 8) or (buf[idx + 1].toInt() and 0xFF)
            val rdLen = ((buf[idx + 8].toInt() and 0xFF) shl 8) or (buf[idx + 9].toInt() and 0xFF)
            idx += 10
            if (idx + rdLen > len) return null
            if (type == 1 && rdLen == 4) {
                return "${buf[idx].toInt() and 0xFF}.${buf[idx + 1].toInt() and 0xFF}.${buf[idx + 2].toInt() and 0xFF}.${buf[idx + 3].toInt() and 0xFF}"
            }
            idx += rdLen
        }
        return null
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

        // 2. Real HTTPS Download (10 MB) with concurrent loaded-latency probes (Bufferbloat)
        val loadedRtts = java.util.Collections.synchronizedList(mutableListOf<Float>())
        var downConn: HttpURLConnection? = null
        val downBytesTotal = 10_000_000L
        val downResult = coroutineScope {
            val probeJob = launch(Dispatchers.IO) {
                repeat(4) {
                    delay(650)
                    val sample = pingOnce("1.1.1.1")
                    if (sample != null) loadedRtts += sample
                }
            }
            val dl = runCatching {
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
                            val curLoaded = loadedRtts.toList().takeIf { it.isNotEmpty() }?.average()?.toFloat()
                            emit(
                                SpeedTestLiveState(
                                    running = true,
                                    phase = "Testing download…",
                                    progress = 0.20f + frac * 0.45f,
                                    currentMbps = mbps,
                                    downloadMbps = mbps,
                                    pingMs = finalPing,
                                    jitterMs = finalJitter,
                                    loadedPingMs = curLoaded,
                                    bufferbloatGrade = curLoaded?.let { DiagnosticReportBuilder.gradeBufferbloat(finalPing, it) },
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
            probeJob.cancel()
            dl
        }
        downConn?.disconnect()
        val loadedPingAvg = loadedRtts.toList().takeIf { it.isNotEmpty() }?.average()?.toFloat()
        val bloatGrade = loadedPingAvg?.let { DiagnosticReportBuilder.gradeBufferbloat(finalPing, it) }

        val finalDown = downResult.getOrElse { ex ->
            emit(
                SpeedTestLiveState(
                    running = false,
                    phase = "Download failed",
                    pingMs = finalPing,
                    jitterMs = finalJitter,
                    loadedPingMs = loadedPingAvg,
                    bufferbloatGrade = bloatGrade,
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
                                loadedPingMs = loadedPingAvg,
                                bufferbloatGrade = bloatGrade,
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
            serverLabel = "Cloudflare Edge (HTTPS)",
            loadedPingMs = loadedPingAvg,
            bufferbloatGrade = bloatGrade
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
                loadedPingMs = loadedPingAvg,
                bufferbloatGrade = bloatGrade,
                samples = (samples + upSamples).toList()
            ) to result
        )
    }.flowOn(Dispatchers.IO)

    /**
     * Real local LAN throughput test (zero external server required).
     * Modes:
     * - "TCP Sink": pushes 16 MB stream to a local host:port (e.g. `nc -l -p 5201 > /dev/null` or iperf/echo server)
     * - "Gateway HTTP": repeatedly fetches gateway root page over LAN to measure HTTP response rate
     */
    fun runLocalThroughputTest(
        targetHost: String,
        port: Int,
        useGatewayHttp: Boolean
    ): Flow<LocalThroughputState> = flow {
        val host = targetHost.trim()
        if (!NetworkFormatters.isSafeRouterHost(host)) {
            emit(LocalThroughputState(targetHost = host, targetPort = port, error = "Enter a valid LAN IP or hostname"))
            return@flow
        }
        emit(
            LocalThroughputState(
                running = true,
                targetHost = host,
                targetPort = port,
                mode = if (useGatewayHttp) "Gateway HTTP" else "TCP Sink",
                status = if (useGatewayHttp) "Connecting to http://$host/…" else "Connecting to $host:$port…"
            )
        )
        if (useGatewayHttp) {
            if (!NetworkFormatters.isPrivateLanHost(host)) {
                emit(LocalThroughputState(targetHost = host, targetPort = port, mode = "Gateway HTTP", error = "Gateway HTTP test is restricted to private LAN hosts"))
                return@flow
            }
            var totalBytes = 0L
            val startNs = System.nanoTime()
            var loops = 0
            val deadline = System.currentTimeMillis() + 4000L
            var failMsg: String? = null
            while (System.currentTimeMillis() < deadline) {
                var conn: HttpURLConnection? = null
                val res = runCatching {
                    conn = (URL("http://$host/").openConnection() as HttpURLConnection).apply {
                        connectTimeout = 1500
                        readTimeout = 2000
                        instanceFollowRedirects = false
                    }
                    val data = conn!!.inputStream.use { readLimited(it, 256 * 1024) }
                    data.toByteArray(Charsets.UTF_8).size.toLong()
                }
                conn?.disconnect()
                if (res.isFailure) {
                    failMsg = res.exceptionOrNull()?.message?.take(80) ?: "Connection refused"
                    break
                }
                val got = res.getOrThrow()
                totalBytes += got
                loops++
                val secs = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                val mbps = ((totalBytes * 8.0) / 1_000_000.0 / secs).toFloat()
                emit(
                    LocalThroughputState(
                        running = true,
                        targetHost = host,
                        targetPort = 80,
                        mode = "Gateway HTTP",
                        mbps = mbps,
                        bytesTransferred = totalBytes,
                        status = "Fetched $loops× from $host"
                    )
                )
            }
            val secs = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            val finalMbps = ((totalBytes * 8.0) / 1_000_000.0 / secs).toFloat()
            emit(
                LocalThroughputState(
                    running = false,
                    targetHost = host,
                    targetPort = 80,
                    mode = "Gateway HTTP",
                    mbps = finalMbps,
                    bytesTransferred = totalBytes,
                    status = if (failMsg == null) "Complete ($loops HTTP requests)" else "Stopped",
                    error = if (totalBytes == 0L) failMsg else null
                )
            )
        } else {
            val safePort = port.coerceIn(1, 65535)
            var sent = 0L
            val startNs = System.nanoTime()
            val err = runCatching {
                Socket().use { socket ->
                    socket.connect(InetSocketAddress(host, safePort), 2500)
                    socket.soTimeout = 4000
                    val buf = ByteArray(32 * 1024)
                    val out = socket.getOutputStream()
                    val deadline = System.currentTimeMillis() + 4500L
                    var lastEmit = startNs
                    while (System.currentTimeMillis() < deadline) {
                        out.write(buf)
                        sent += buf.size
                        val nowNs = System.nanoTime()
                        if (nowNs - lastEmit >= 160_000_000L) {
                            val secs = ((nowNs - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
                            emit(
                                LocalThroughputState(
                                    running = true,
                                    targetHost = host,
                                    targetPort = safePort,
                                    mode = "TCP Sink",
                                    mbps = ((sent * 8.0) / 1_000_000.0 / secs).toFloat(),
                                    bytesTransferred = sent,
                                    status = "Streaming TCP to $host:$safePort…"
                                )
                            )
                            lastEmit = nowNs
                        }
                    }
                    out.flush()
                }
            }.exceptionOrNull()?.message?.take(90)
            val secs = ((System.nanoTime() - startNs) / 1_000_000_000.0).coerceAtLeast(0.05)
            emit(
                LocalThroughputState(
                    running = false,
                    targetHost = host,
                    targetPort = safePort,
                    mode = "TCP Sink",
                    mbps = if (sent > 0L) ((sent * 8.0) / 1_000_000.0 / secs).toFloat() else 0f,
                    bytesTransferred = sent,
                    status = if (sent > 0L) "Complete" else "Unreachable",
                    error = if (sent == 0L) {
                        "Run a LAN sink on $host:$safePort (e.g. `nc -l -p $safePort > /dev/null` or iperf3 -s) — ${err ?: "refused"}"
                    } else null
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    /**
     * Real hop-by-hop traceroute via /system/bin/ping with incrementing TTL (safe ProcessBuilder array args).
     */
    suspend fun runTraceroute(target: String, maxHops: Int = 12): Pair<List<TracerouteHop>, String?> =
        withContext(Dispatchers.IO) {
            val host = target.trim()
            if (!NetworkFormatters.isSafeRouterHost(host)) {
                return@withContext emptyList<TracerouteHop>() to "Enter a valid IP or hostname"
            }
            val cleanHost = host.substringBefore(":")
            val targetIp = runCatching { InetAddress.getByName(cleanHost).hostAddress }.getOrNull()
                ?: return@withContext emptyList<TracerouteHop>() to "Could not resolve $cleanHost"
            val hops = mutableListOf<TracerouteHop>()
            var hitError: String? = null

            for (ttl in 1..maxHops) {
                val startNs = System.nanoTime()
                val procRes = runCatching {
                    val proc = ProcessBuilder("/system/bin/ping", "-c", "1", "-W", "1", "-t", ttl.toString(), targetIp)
                        .redirectErrorStream(true)
                        .start()
                    val output = proc.inputStream.bufferedReader().use { it.readText() }
                    proc.waitFor()
                    output
                }
                if (procRes.isFailure) {
                    hitError = "ICMP ping binary unavailable on this Android build"
                    break
                }
                val output = procRes.getOrThrow()
                val elapsedMs = (System.nanoTime() - startNs) / 1_000_000f
                val fromIp = Regex("from\\s+([0-9.]+)", RegexOption.IGNORE_CASE).find(output)?.groupValues?.getOrNull(1)
                val rtt = Regex("time=([0-9.]+)\\s*ms", RegexOption.IGNORE_CASE).find(output)?.groupValues?.getOrNull(1)?.toFloatOrNull()
                if (fromIp != null) {
                    hops += TracerouteHop(hop = ttl, ip = fromIp, rttMs = rtt ?: elapsedMs)
                    if (fromIp == targetIp) break
                } else {
                    hops += TracerouteHop(hop = ttl, ip = "*", rttMs = null, timedOut = true)
                }
            }
            hops to hitError
        }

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
