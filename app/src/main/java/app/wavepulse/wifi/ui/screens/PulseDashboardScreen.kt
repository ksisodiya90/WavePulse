package app.wavepulse.wifi.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    val wifi = state.wifiInfo
    val health = state.healthReport
    val onlineCount = state.devices.count { it.isOnline && !it.isBlocked }
    val totalDown = state.devices.sumOf { it.downloadMbpsNow.toDouble() }.toFloat()
    val totalUp = state.devices.sumOf { it.uploadMbpsNow.toDouble() }.toFloat()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!state.hasWifiPermissions) {
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    cornerRadius = 24.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Unlock live Wi-Fi & AP scan",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                "Grant Nearby Wi-Fi / Location to read your real SSID and nearby channels.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                haptics.tap()
                                onRequestPermissions()
                            },
                            shape = CircleShape
                        ) {
                            Text("Allow")
                        }
                    }
                }
            }
        }

        // Hero Health Score Card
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
                            subtitle = if (wifi?.isLiveFromOs == true) "Live OS" else "Simulated"
                        )
                    } else {
                        Box(modifier = Modifier.size(164.dp), contentAlignment = Alignment.Center) {
                            LoadingIndicator(modifier = Modifier.size(64.dp))
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Wi-Fi Health",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = wifi?.ssid ?: "Detecting…",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${wifi?.band?.label ?: "—"} · Ch ${wifi?.channel ?: "—"} · ${wifi?.wifiStandard ?: ""}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrafficPill("↓ ${NetworkFormatters.formatMbps(totalDown)}", waveColors.chartDownload)
                            TrafficPill("↑ ${NetworkFormatters.formatMbps(totalUp)}", waveColors.chartUpload)
                        }
                    }
                }

                if (state.rssiHistory.size >= 2) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Signal Pulse (dBm)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${wifi?.rssiDbm ?: 0} dBm", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    SparklineChart(
                        values = state.rssiHistory.map { it.toFloat() },
                        lineColor = MaterialTheme.colorScheme.primary,
                        minValue = -95f,
                        maxValue = -28f,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }
        }

        // Expressive Quick Action Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionPill(
                    icon = Icons.Rounded.Speed,
                    label = "Speed Test",
                    container = MaterialTheme.colorScheme.primaryContainer,
                    content = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.pulseWave()
                        onRunSpeedTestAndOpen()
                    }
                )
                QuickActionPill(
                    icon = Icons.Rounded.QrCode2,
                    label = "Share QR",
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        onOpenQr()
                    }
                )
                QuickActionPill(
                    icon = Icons.Rounded.Devices,
                    label = "LAN Scan",
                    container = MaterialTheme.colorScheme.tertiaryContainer,
                    content = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.pulseWave()
                        onScanLan()
                        onNavigateTab(AppTab.DEVICES)
                    }
                )
                QuickActionPill(
                    icon = Icons.Rounded.Radar,
                    label = "Channels",
                    container = MaterialTheme.colorScheme.surfaceContainerHigh,
                    content = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        haptics.tap()
                        onNavigateTab(AppTab.ANALYZE)
                    }
                )
            }
        }

        // 2x2 Key Telemetry Grid
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    label = "Signal",
                    value = "${wifi?.rssiDbm ?: 0} dBm",
                    sublabel = if ((wifi?.rssiDbm ?: -90) >= -60) "Strong lock" else "Moderate",
                    icon = Icons.Rounded.SignalWifi4Bar,
                    tint = waveColors.good,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Link Speed",
                    value = "${wifi?.linkSpeedMbps ?: 0} Mbps",
                    sublabel = "Tx ${wifi?.txSpeedMbps ?: 0} · Rx ${wifi?.rxSpeedMbps ?: 0}",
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
                    label = "Connected",
                    value = "$onlineCount Active",
                    sublabel = "${state.devices.count { it.isBlocked }} blocked · ${state.devices.count { it.hasSpeedLimit }} limited",
                    icon = Icons.Rounded.Devices,
                    tint = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.DEVICES) }
                )
                MetricTile(
                    label = "Security",
                    value = wifi?.security?.substringBefore(" ") ?: "WPA3",
                    sublabel = if (wifi?.isMetered == true) "Metered" else "Unmetered",
                    icon = Icons.Rounded.Security,
                    tint = waveColors.good,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.CONFIG) }
                )
            }
        }

        // Health Recommendations
        if (health != null && health.recommendations.isNotEmpty()) {
            item {
                SectionHeader("Smart Recommendations", "Computed from signal, channel overlap & RTT")
            }
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    cornerRadius = 26.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        health.recommendations.forEach { tip ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp).padding(top = 2.dp)
                                )
                                Text(
                                    text = tip,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6-Factor Breakdown with Expressive Wavy Bars
        if (health != null) {
            item {
                SectionHeader("Health Breakdown", "Real-time weighted diagnostics")
            }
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
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(factor.title, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${factor.score}/100",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = tint
                                    )
                                }
                                LinearWavyProgressIndicator(
                                    progress = { factor.score / 100f },
                                    modifier = Modifier.fillMaxWidth().height(8.dp),
                                    color = tint,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                Text(
                                    factor.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Connection Details Card
        if (wifi != null) {
            item {
                SectionHeader("Active Link Details")
            }
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        DetailRow("Local IP", wifi.localIp)
                        DetailRow("Gateway", wifi.gatewayIp)
                        DetailRow("Subnet Mask", wifi.subnetMask)
                        DetailRow("DNS Servers", wifi.dnsServers.joinToString(", "))
                        DetailRow("BSSID", wifi.bssid)
                        DetailRow("Frequency", "${wifi.frequencyMhz} MHz (Ch ${wifi.channel}, ${wifi.channelWidthMhz} MHz)")
                        DetailRow("Router Control", state.preferences.routerProfile.mode.label)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            haptics.tap()
                            onNavigateTab(AppTab.CONFIG)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.Router, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Configure Connected Wi-Fi")
                    }
                }
            }
        }
    }
}

@Composable
private fun TrafficPill(text: String, color: Color) {
    Surface(
        shape = CircleShape,
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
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
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = container
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, null, tint = content, modifier = Modifier.size(22.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = content,
                maxLines = 1
            )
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
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}
