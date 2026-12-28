package app.wavepulse.wifi.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.PingSample
import app.wavepulse.wifi.model.SavedWifiProfile
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.ScreenTitleHeader
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.components.SparklineChart
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private enum class ToolsFilter(val label: String) {
    ALL("All"),
    SPEED("Speed"),
    STABILITY("Stability"),
    SCANNER("Scanner")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ToolsScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRunLocalThroughput: (host: String, port: Int, useGatewayHttp: Boolean) -> Unit,
    onRunTraceroute: (String) -> Unit,
    onRunSpeedTest: () -> Unit,
    onPingTargetChange: (String) -> Unit,
    onTogglePing: () -> Unit,
    onClearOutages: () -> Unit,
    onPortScanTargetChange: (String) -> Unit,
    onRunPortScan: () -> Unit,
    onDnsQueryChange: (String) -> Unit,
    onRunDnsLookup: () -> Unit,
    onRunDnsBenchmark: () -> Unit,
    onShareProfileQr: (SavedWifiProfile) -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    val speed = state.speedTest
    val local = state.localThroughput
    val gateway = state.wifiInfo?.gatewayIp?.takeIf { NetworkFormatters.isValidIpv4(it) } ?: "192.168.1.1"
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    var activeFilter by remember { mutableStateOf(ToolsFilter.ALL) }
    var lanHost by remember(local.targetHost) { mutableStateOf(local.targetHost.ifBlank { gateway }) }
    var lanPort by remember { mutableStateOf("5201") }
    var useGatewayHttp by remember { mutableStateOf(true) }
    var traceHost by remember(state.tracerouteTarget) { mutableStateOf(state.tracerouteTarget.ifBlank { gateway }) }

    val animProgress by animateFloatAsState(
        targetValue = speed.progress,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "speedProgress"
    )

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "Tools",
                subtitle = "Test speed, stability, open ports, and website lookups"
            )
        }

        // Category filter chips to keep Tools uncluttered
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ToolsFilter.entries.forEach { cat ->
                    FilterChip(
                        selected = activeFilter == cat,
                        onClick = { haptics.navSelect(); activeFilter = cat },
                        label = { Text(cat.label) },
                        shape = CircleShape
                    )
                }
            }
        }

        // SPEED SECTION
        if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.SPEED) {
            item {
                SectionHeader("Local Network Speed", "Tests straight to your router — no internet needed")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = useGatewayHttp,
                            onClick = { haptics.tap(); useGatewayHttp = true },
                            label = { Text("Router Test") },
                            shape = CircleShape
                        )
                        FilterChip(
                            selected = !useGatewayHttp,
                            onClick = { haptics.tap(); useGatewayHttp = false },
                            label = { Text("iPerf Server") },
                            shape = CircleShape
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = lanHost,
                            onValueChange = { lanHost = it },
                            label = { Text("Router or Server IP") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        if (!useGatewayHttp) {
                            OutlinedTextField(
                                value = lanPort,
                                onValueChange = { lanPort = it.filter { c -> c.isDigit() }.take(5) },
                                label = { Text("Port") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.width(88.dp)
                            )
                        }
                    }
                    if (local.running) {
                        Spacer(Modifier.height(10.dp))
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (local.mbps > 0f || local.status != "Idle") {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "${NetworkFormatters.formatMbps(local.mbps)} · ${local.status} (${local.bytesTransferred / 1024} KB)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    local.error?.let { err ->
                        Spacer(Modifier.height(4.dp))
                        Text(err, style = MaterialTheme.typography.bodySmall, color = waveColors.warn)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            haptics.pulseWave()
                            onRunLocalThroughput(lanHost, lanPort.toIntOrNull() ?: 5201, useGatewayHttp)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape
                    ) {
                        Icon(if (local.running) Icons.Rounded.Stop else Icons.Rounded.Lan, null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (local.running) "Stop Local Test" else "Start Local Test")
                    }
                }
            }

            item {
                SectionHeader("Internet Speed Test", "Optional · uses Cloudflare only when you tap Start")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 28.dp) {
                    if (!speed.error.isNullOrBlank()) {
                        Surface(shape = RoundedCornerShape(14.dp), color = waveColors.badContainer, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
                            Text(speed.error, style = MaterialTheme.typography.bodySmall, color = waveColors.bad, modifier = Modifier.padding(10.dp))
                        }
                    }
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(modifier = Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(118.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)))
                            CircularWavyProgressIndicator(
                                progress = { if (speed.running || speed.progress > 0f) animProgress else 0f },
                                modifier = Modifier.size(158.dp),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                stroke = Stroke(width = 13f, cap = StrokeCap.Round),
                                trackStroke = Stroke(width = 11f, cap = StrokeCap.Round)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "%.0f".format(when {
                                        speed.running -> speed.currentMbps
                                        speed.downloadMbps > 0f -> speed.downloadMbps
                                        else -> state.preferences.speedHistory.firstOrNull()?.downloadMbps ?: 0f
                                    }),
                                    style = MaterialTheme.typography.displayMedium
                                )
                                Text("Mbps", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(speed.phase, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            SpeedStat("Download", NetworkFormatters.formatMbps(if (speed.downloadMbps > 0f) speed.downloadMbps else state.preferences.speedHistory.firstOrNull()?.downloadMbps ?: 0f), waveColors.chartDownload)
                            SpeedStat("Upload", NetworkFormatters.formatMbps(if (speed.uploadMbps > 0f) speed.uploadMbps else state.preferences.speedHistory.firstOrNull()?.uploadMbps ?: 0f), waveColors.chartUpload)
                            SpeedStat("Ping", "${"%.1f".format(if (speed.pingMs > 0f) speed.pingMs else state.preferences.speedHistory.firstOrNull()?.pingMs ?: 0f)} ms", waveColors.chartLatency)
                        }
                        val shownLoaded = speed.loadedPingMs ?: state.preferences.speedHistory.firstOrNull()?.loadedPingMs
                        val shownGrade = speed.bufferbloatGrade ?: state.preferences.speedHistory.firstOrNull()?.bufferbloatGrade
                        if (shownLoaded != null && shownGrade != null) {
                            val gradeColor = when (shownGrade) {
                                "A+", "A" -> waveColors.good
                                "B" -> MaterialTheme.colorScheme.primary
                                "C" -> waveColors.warn
                                else -> waveColors.bad
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(shape = CircleShape, color = gradeColor.copy(alpha = 0.14f)) {
                                Text(
                                    text = "Bufferbloat: Grade $shownGrade · Loaded Ping ${"%.0f".format(shownLoaded)} ms",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = gradeColor,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                        if (speed.samples.size >= 2) {
                            Spacer(Modifier.height(8.dp))
                            SparklineChart(values = speed.samples, lineColor = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(onClick = { haptics.pulseWave(); onRunSpeedTest() }, modifier = Modifier.fillMaxWidth(), shape = CircleShape) {
                            Icon(if (speed.running) Icons.Rounded.Stop else Icons.Rounded.Speed, null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (speed.running) "Stop Speed Test" else "Start Internet Speed Test")
                        }
                    }
                }
            }

            if (state.preferences.speedHistory.isNotEmpty()) {
                item {
                    ExpressiveCard(cornerRadius = 22.dp) {
                        Text("Recent Speed Tests", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        state.preferences.speedHistory.take(4).forEach { r ->
                            val bloatNote = r.bufferbloatGrade?.let { " · $it" }.orEmpty()
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Down ${NetworkFormatters.formatMbps(r.downloadMbps)} · Up ${NetworkFormatters.formatMbps(r.uploadMbps)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("${dateFmt.format(Date(r.timestampMs))} · ${"%.0f".format(r.pingMs)} ms$bloatNote", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // STABILITY SECTION
        if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.STABILITY) {
            item {
                SectionHeader("Connection Stability (Ping)", "Checks response delay and dropped packets")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(gateway to "Router", "1.1.1.1" to "1.1.1.1", "8.8.8.8" to "8.8.8.8").forEach { (host, lbl) ->
                            FilterChip(
                                selected = state.pingTarget == host,
                                onClick = { haptics.tap(); onPingTargetChange(host) },
                                label = { Text(lbl) },
                                shape = CircleShape
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.pingTarget,
                            onValueChange = onPingTargetChange,
                            label = { Text("IP or Website") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { haptics.toggle(!state.pingRunning); onTogglePing() },
                            shape = CircleShape
                        ) {
                            Icon(if (state.pingRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (state.pingRunning) "Stop" else "Start")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    PingBarsChart(samples = state.pingSamples)
                    val valid = state.pingSamples.mapNotNull { it.rttMs }
                    val avg = if (valid.isNotEmpty()) valid.average().toFloat() else 0f
                    val jitter = if (valid.size > 1) valid.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else 0f
                    val loss = if (state.pingSamples.isNotEmpty()) ((state.pingSamples.size - valid.size).toFloat() / state.pingSamples.size) * 100f else 0f
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        SpeedStat("Average", "${"%.1f".format(avg)} ms", MaterialTheme.colorScheme.primary)
                        SpeedStat("Variation", "${"%.1f".format(jitter)} ms", waveColors.chartLatency)
                        SpeedStat("Dropped", "${"%.1f".format(loss)}%", if (loss > 0f) waveColors.bad else waveColors.good)
                    }
                    if (state.preferences.outageLog.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Connection Drops", style = MaterialTheme.typography.labelLarge)
                            IconButton(onClick = { haptics.tap(); onClearOutages() }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.DeleteOutline, "Clear log", modifier = Modifier.size(20.dp))
                            }
                        }
                        state.preferences.outageLog.take(3).forEach { ev ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.WarningAmber, null, tint = waveColors.warn, modifier = Modifier.size(16.dp))
                                Text("${ev.target} · ${ev.durationSec}s drop · ${ev.note}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("Route Trace", "Shows the network hops to a router or website")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = traceHost,
                            onValueChange = { traceHost = it },
                            label = { Text("IP or Website") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = { haptics.pulseWave(); onRunTraceroute(traceHost) },
                            enabled = !state.tracerouteRunning,
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.Route, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Trace")
                        }
                    }
                    if (state.tracerouteRunning) {
                        Spacer(Modifier.height(8.dp))
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    state.tracerouteNote?.let { note ->
                        Spacer(Modifier.height(6.dp))
                        Text(note, style = MaterialTheme.typography.bodySmall, color = waveColors.warn)
                    }
                    if (state.tracerouteHops.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.tracerouteHops.forEach { hop ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Hop ${hop.hop} · ${hop.ip}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        if (hop.timedOut) "No reply" else "${"%.1f".format(hop.rttMs ?: 0f)} ms",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (hop.timedOut) waveColors.warn else waveColors.good
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // SCANNER SECTION
        if (activeFilter == ToolsFilter.ALL || activeFilter == ToolsFilter.SCANNER) {
            item {
                SectionHeader("Port Scanner", "Checks 20 common services on a device")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.portScanTarget,
                            onValueChange = onPortScanTargetChange,
                            label = { Text("Device IP") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { haptics.pulseWave(); onRunPortScan() }, shape = CircleShape, enabled = !state.portScanRunning) {
                            Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Check")
                        }
                    }
                    if (state.portScanRunning) {
                        Spacer(Modifier.height(10.dp))
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    if (state.portScanResults.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        val openPorts = state.portScanResults.filter { it.isOpen }
                        Text("${openPorts.size} open out of ${state.portScanResults.size} checked", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            state.portScanResults.take(10).forEach { pr ->
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Port ${pr.port} · ${pr.service}", style = MaterialTheme.typography.bodySmall)
                                    Surface(shape = CircleShape, color = if (pr.isOpen) waveColors.goodContainer else MaterialTheme.colorScheme.surfaceContainerHighest) {
                                        Text(
                                            if (pr.isOpen) "Open (${pr.latencyMs ?: 1} ms)" else "Closed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (pr.isOpen) waveColors.onGoodContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader("DNS Lookup & Speed Compare", "Check website IP and find the fastest DNS server")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 24.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = state.dnsQuery,
                            onValueChange = onDnsQueryChange,
                            label = { Text("Website Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(onClick = { haptics.tap(); onRunDnsLookup() }, shape = CircleShape) {
                            Icon(Icons.Rounded.Dns, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Look Up")
                        }
                    }
                    if (state.dnsLoading || state.dnsBenchmarkRunning) {
                        Spacer(Modifier.height(8.dp))
                        LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    state.dnsResult?.let { dns ->
                        Spacer(Modifier.height(10.dp))
                        if (dns.error != null) Text(dns.error, style = MaterialTheme.typography.bodySmall, color = waveColors.bad)
                        else {
                            Text("${dns.hostname} found in ${dns.latencyMs} ms", style = MaterialTheme.typography.labelLarge, color = waveColors.good)
                            dns.addresses.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { haptics.pulseWave(); onRunDnsBenchmark() },
                        enabled = !state.dnsBenchmarkRunning,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (state.dnsBenchmarkRunning) "Comparing DNS Servers…" else "Compare DNS Speeds")
                    }
                    if (state.dnsBenchmarks.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        val fastestMs = state.dnsBenchmarks.firstOrNull { it.latencyMs != null }?.latencyMs
                        val maxMs = (state.dnsBenchmarks.mapNotNull { it.latencyMs }.maxOrNull() ?: 100L).coerceAtLeast(10L)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.dnsBenchmarks.forEachIndexed { idx, entry ->
                                val isFastest = idx == 0 && entry.latencyMs != null
                                val tint = when {
                                    entry.latencyMs == null -> waveColors.bad
                                    isFastest -> waveColors.good
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${entry.label} (${entry.serverIp})", style = MaterialTheme.typography.labelLarge)
                                            if (isFastest && fastestMs != null) {
                                                Surface(shape = CircleShape, color = waveColors.goodContainer) {
                                                    Text("Fastest", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = waveColors.onGoodContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                                }
                                            }
                                        }
                                        Text(
                                            entry.latencyMs?.let { "$it ms" } ?: (entry.error ?: "Timeout"),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = tint
                                        )
                                    }
                                    if (entry.latencyMs != null) {
                                        val frac = (entry.latencyMs.toFloat() / maxMs.toFloat()).coerceIn(0.08f, 1f)
                                        Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                            Box(modifier = Modifier.fillMaxWidth(frac).height(6.dp).clip(CircleShape).background(tint))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved QR Profiles
        if (activeFilter == ToolsFilter.ALL && state.preferences.savedWifiProfiles.isNotEmpty()) {
            item { SectionHeader("Saved Wi-Fi QR Codes") }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.preferences.savedWifiProfiles.forEach { profile ->
                        ExpressiveCard(cornerRadius = 22.dp, onClick = { onShareProfileQr(profile) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Icon(Icons.Rounded.QrCode2, null, tint = MaterialTheme.colorScheme.primary)
                                    Column {
                                        Text(profile.ssid, style = MaterialTheme.typography.titleSmall)
                                        Text(profile.security, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Text("Show QR", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PingBarsChart(samples: List<PingSample>) {
    val waveColors = LocalWaveColors.current
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier = Modifier.fillMaxWidth().height(72.dp)) {
        if (samples.isEmpty()) return@Canvas
        val count = 30
        val gap = 3.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(2f)
        val startOffset = count - samples.size
        samples.forEachIndexed { i, sample ->
            val x = (startOffset + i) * (barWidth + gap)
            val rtt = sample.rttMs
            if (rtt == null) {
                drawRoundRect(waveColors.bad, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(4f, 4f))
            } else {
                val frac = (rtt / 90f).coerceIn(0.10f, 1f)
                val barH = frac * size.height
                val barColor = when {
                    rtt <= 25f -> waveColors.good
                    rtt <= 55f -> waveColors.warn
                    else -> waveColors.bad
                }
                drawRoundRect(track, Offset(x, 0f), Size(barWidth, size.height), CornerRadius(4f, 4f))
                drawRoundRect(barColor, Offset(x, size.height - barH), Size(barWidth, barH), CornerRadius(4f, 4f))
            }
        }
    }
}
