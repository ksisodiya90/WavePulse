package app.wavepulse.wifi.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.HealthGrade
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.HealthGaugeHero
import app.wavepulse.wifi.ui.components.MetricTile
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.components.SparklineChart
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulseDashboardScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRequestPermissions: () -> Unit,
    onRunSpeedTestAndOpen: () -> Unit,
    onOpenQr: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onScanLan: () -> Unit
) {
    val context = LocalContext.current
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    val wifi = state.wifiInfo
    val health = state.healthReport
    val ready = state.readiness

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Explicit readiness banners when Android hides real SSID/scan results
        if (!ready.hasFineLocation) {
            item {
                ReadinessCard(
                    title = "Precise Location permission required",
                    body = "Android 10–16 hides your real Wi-Fi SSID, BSSID, and nearby channels unless Precise Location is granted.",
                    cta = "Grant",
                    onClick = onRequestPermissions
                )
            }
        } else if (!ready.isLocationEnabled) {
            item {
                ReadinessCard(
                    title = "Turn ON device Location toggle",
                    body = "Even with permission granted, Android blocks Wi-Fi SSID and AP scans when system Location Services are off.",
                    cta = "Open",
                    onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }
                )
            }
        }

        if (wifi == null) {
            item {
                ExpressiveCard(cornerRadius = 30.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SignalWifiOff,
                            null,
                            tint = waveColors.warn,
                            modifier = Modifier.size(44.dp)
                        )
                        Text("Not connected to Wi-Fi", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (!ready.isWifiEnabled) "Wi-Fi is turned off. Enable Wi-Fi to inspect your live network."
                            else "Connect to a Wi-Fi network to view live signal, speed, channel, and LAN devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = {
                                haptics.tap()
                                runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                            },
                            shape = CircleShape
                        ) {
                            Text("Open Wi-Fi Settings")
                        }
                    }
                }
            }
            return@LazyColumn
        }

        // Hero Real Wi-Fi Health Card
        item {
            ExpressiveCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                cornerRadius = 32.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (health != null) {
                        HealthGaugeHero(
                            score = health.overallScore,
                            grade = health.grade,
                            subtitle = "${wifi.signalBars}/4 bars"
                        )
                    } else {
                        Box(modifier = Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                            Text("${wifi.rssiDbm} dBm", style = MaterialTheme.typography.headlineSmall)
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (wifi.internetValidated) "Connected · Online" else if (wifi.isCaptivePortal) "Sign-in Required" else "Local Wi-Fi",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (wifi.internetValidated) waveColors.good else waveColors.warn
                        )
                        Text(
                            text = wifi.ssid,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${wifi.band.label} · Ch ${if (wifi.channel > 0) wifi.channel else "—"} · ${wifi.channelWidthMhz} MHz",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = wifi.wifiStandard,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (!wifi.gatewayBanner.isNullOrBlank()) {
                            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                                Text(
                                    wifi.gatewayBanner.take(26),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                if (state.rssiHistory.size >= 2) {
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Live Signal Pulse (dBm)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${wifi.rssiDbm} dBm", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    SparklineChart(
                        values = state.rssiHistory.map { it.toFloat() },
                        lineColor = MaterialTheme.colorScheme.primary,
                        minValue = -95f,
                        maxValue = -25f,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Quick Action Pills
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickActionPill(
                    icon = Icons.Rounded.Speed,
                    label = "Speed Test",
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { haptics.pulseWave(); onRunSpeedTestAndOpen() }
                )
                QuickActionPill(
                    icon = Icons.Rounded.Devices,
                    label = "Scan LAN",
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { haptics.pulseWave(); onScanLan(); onNavigateTab(AppTab.DEVICES) }
                )
                QuickActionPill(
                    icon = Icons.Rounded.Radar,
                    label = "Channels",
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = { haptics.tap(); onNavigateTab(AppTab.ANALYZE) }
                )
                QuickActionPill(
                    icon = Icons.Rounded.Router,
                    label = "Router UI",
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        if (NetworkFormatters.isValidIpv4(wifi.gatewayIp)) {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://${wifi.gatewayIp}"))) }
                        } else {
                            onNavigateTab(AppTab.CONFIG)
                        }
                    }
                )
            }
        }

        // 2x2 Real Telemetry Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    label = "Signal",
                    value = "${wifi.rssiDbm} dBm",
                    sublabel = "${wifi.signalBars}/4 bars · ${if (wifi.rssiDbm >= -60) "Strong" else if (wifi.rssiDbm >= -72) "Fair" else "Weak"}",
                    icon = Icons.Rounded.SignalWifi4Bar,
                    tint = waveColors.good,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Link Speed",
                    value = "${wifi.linkSpeedMbps} Mbps",
                    sublabel = "Tx ${wifi.txSpeedMbps} · Rx ${wifi.rxSpeedMbps}" +
                        if (wifi.maxRxSpeedMbps != null) " (max ${wifi.maxRxSpeedMbps})" else "",
                    icon = Icons.Rounded.SwapVert,
                    tint = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    label = "Devices Found",
                    value = "${state.devices.size}",
                    sublabel = if (state.routerConnected) "Synced with router" else "Tap Scan LAN for more",
                    icon = Icons.Rounded.Devices,
                    tint = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.DEVICES) }
                )
                MetricTile(
                    label = "Security",
                    value = wifi.security.substringBefore(" "),
                    sublabel = if (wifi.isMetered) "Metered" else "Unmetered",
                    icon = Icons.Rounded.Security,
                    tint = if (wifi.security.contains("WPA3", true)) waveColors.good else MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.CONFIG) }
                )
            }
        }

        // Actionable Recommendations
        if (health != null && health.recommendations.isNotEmpty()) {
            item { SectionHeader("Smart Recommendations", "Computed from your live signal & scan") }
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    cornerRadius = 26.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        health.recommendations.forEach { tip ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp).padding(top = 2.dp))
                                Text(tip, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }

        // 6-Factor Wavy Health Breakdown
        if (health != null) {
            item { SectionHeader("Health Breakdown", "Real-time weighted diagnostics") }
            item {
                ExpressiveCard(cornerRadius = 28.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        health.factors.forEach { factor ->
                            val tint = when (factor.status) {
                                HealthGrade.EXCELLENT -> waveColors.good
                                HealthGrade.GOOD -> MaterialTheme.colorScheme.primary
                                HealthGrade.FAIR -> waveColors.warn
                                HealthGrade.POOR -> waveColors.bad
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(factor.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${factor.score}/100", style = MaterialTheme.typography.labelLarge, color = tint)
                                }
                                LinearWavyProgressIndicator(
                                    progress = { factor.score / 100f },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = tint,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                Text(factor.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }

        // Full Real Connection Details
        item { SectionHeader("Connected Wi-Fi Details", "Direct from Android OS & DHCP") }
        item {
            ExpressiveCard(cornerRadius = 26.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    DetailRow("SSID", wifi.ssid)
                    DetailRow("BSSID", wifi.bssid)
                    DetailRow("Local IPv4", "${wifi.localIp} /${wifi.prefixLength}")
                    if (wifi.ipv6Addresses.isNotEmpty()) {
                        DetailRow("IPv6", wifi.ipv6Addresses.first())
                    }
                    DetailRow("Subnet Mask", wifi.subnetMask)
                    DetailRow("Gateway / Router", wifi.gatewayIp)
                    if (!wifi.gatewayBanner.isNullOrBlank()) {
                        DetailRow("Router Detected", wifi.gatewayBanner)
                    }
                    if (!wifi.dhcpServerIp.isNullOrBlank()) {
                        DetailRow("DHCP Server", wifi.dhcpServerIp)
                    }
                    if (wifi.leaseDurationSec != null) {
                        DetailRow("Lease Duration", "${wifi.leaseDurationSec / 60} min")
                    }
                    DetailRow("DNS Servers", wifi.dnsServers.ifEmpty { listOf("—") }.joinToString(", "))
                    DetailRow("Frequency", "${wifi.frequencyMhz} MHz (Ch ${wifi.channel}, ${wifi.channelWidthMhz} MHz)")
                    DetailRow("Max Link Speed", "Tx ${wifi.maxTxSpeedMbps ?: wifi.txSpeedMbps} / Rx ${wifi.maxRxSpeedMbps ?: wifi.rxSpeedMbps} Mbps")
                    DetailRow("Standard", wifi.wifiStandard)
                    DetailRow("Security", wifi.security)
                    DetailRow("Router Control", state.preferences.routerProfile.mode.label)
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (NetworkFormatters.isValidIpv4(wifi.gatewayIp)) {
                        Button(
                            onClick = {
                                haptics.tap()
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://${wifi.gatewayIp}"))) }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Router Admin")
                        }
                    }
                    OutlinedButton(
                        onClick = { haptics.tap(); onNavigateTab(AppTab.CONFIG) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Text("Config")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReadinessCard(title: String, body: String, cta: String, onClick: () -> Unit) {
    val haptics = LocalWaveHaptics.current
    ExpressiveCard(containerColor = MaterialTheme.colorScheme.secondaryContainer, cornerRadius = 24.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f))
            }
            FilledTonalButton(onClick = { haptics.tap(); onClick() }, shape = CircleShape) { Text(cta) }
        }
    }
}

@Composable
private fun QuickActionPill(
    icon: ImageVector,
    label: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(onClick = onClick, modifier = modifier, shape = RoundedCornerShape(22.dp), color = container) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = content, modifier = Modifier.size(22.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = content, maxLines = 1)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}
