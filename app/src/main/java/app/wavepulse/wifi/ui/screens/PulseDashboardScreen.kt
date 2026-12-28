package app.wavepulse.wifi.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SignalWifi4Bar
import androidx.compose.material.icons.rounded.SignalWifiOff
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.HealthGrade
import app.wavepulse.wifi.model.UiStyle
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.HealthGaugeHero
import app.wavepulse.wifi.ui.components.MetricTile
import app.wavepulse.wifi.ui.components.ScreenTitleHeader
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.components.SparklineChart
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import app.wavepulse.wifi.ui.theme.LocalWaveStyle

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PulseDashboardScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRequestPermissions: () -> Unit,
    onRunSpeedTestAndOpen: () -> Unit,
    onOpenQr: () -> Unit,
    onOpenSignalFinder: () -> Unit,
    onShareReport: () -> Unit,
    onNavigateTab: (AppTab) -> Unit,
    onScanLan: () -> Unit,
    onRefreshWifi: () -> Unit
) {
    val context = LocalContext.current
    val waveColors = LocalWaveColors.current
    val style = LocalWaveStyle.current
    val haptics = LocalWaveHaptics.current
    val wifi = state.wifiInfo
    val health = state.healthReport
    val ready = state.readiness
    var showTechnical by remember { mutableStateOf(false) }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "Home",
                subtitle = if (style.showHudDecor) "Live RF telemetry & local diagnostics" else "Your live Wi-Fi health and quick actions"
            )
        }

        if (state.preferences.showLiveConsole && state.consoleLog.isNotEmpty()) {
            item {
                WatchdogLiveConsoleCard(logs = state.consoleLog.takeLast(8))
            }
        }

        // Plain-language readiness prompts when Android hides Wi-Fi details
        if (!ready.hasFineLocation) {
            item {
                ReadinessCard(
                    title = "Allow Location Permission",
                    body = "Android requires Precise Location to show your Wi-Fi name and scan nearby networks.",
                    cta = "Allow",
                    onClick = onRequestPermissions
                )
            }
        } else if (!ready.isLocationEnabled) {
            item {
                ReadinessCard(
                    title = "Turn On Location",
                    body = "System Location is off. Turn it on so Android can read your Wi-Fi name and scan channels.",
                    cta = "Turn On",
                    onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) } }
                )
            }
        }

        if (wifi == null) {
            item {
                ExpressiveCard(cornerRadius = 28.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.SignalWifiOff,
                            null,
                            tint = waveColors.warn,
                            modifier = Modifier.size(48.dp)
                        )
                        Text("Not Connected to Wi-Fi", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            if (!ready.isWifiEnabled) "Wi-Fi is turned off. Turn it on to check signal, speed, and devices."
                            else "Connect to a Wi-Fi network to view signal strength, channels, and connected devices.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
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

        // Hero Wi-Fi Health Card
        item {
            ExpressiveCard(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                cornerRadius = 30.dp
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
                            subtitle = "${wifi.signalBars} of 4 bars"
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
                            text = if (wifi.internetValidated) "Online" else if (wifi.isCaptivePortal) "Sign-In Needed" else "Connected (No Internet)",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (wifi.internetValidated) waveColors.good else waveColors.warn
                        )
                        Text(
                            text = wifi.ssid,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${wifi.band.label} · Channel ${if (wifi.channel > 0) wifi.channel else "—"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${wifi.wifiStandard} · ${wifi.channelWidthMhz} MHz",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (wifi.isPrivateDnsActive || wifi.isVpnActive || wifi.mloLinks.isNotEmpty()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (wifi.isPrivateDnsActive) {
                                    TinyBadge("Private DNS", waveColors.goodContainer, waveColors.onGoodContainer)
                                }
                                if (wifi.isVpnActive) {
                                    TinyBadge("VPN", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                                if (wifi.mloLinks.isNotEmpty()) {
                                    TinyBadge("MLO ×${wifi.mloLinks.size}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                                }
                            }
                        }
                    }
                }

                if (state.rssiHistory.size >= 2) {
                    Spacer(Modifier.height(14.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Recent Signal Strength", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${wifi.rssiDbm} dBm", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    SparklineChart(
                        values = state.rssiHistory.map { it.toFloat() },
                        lineColor = MaterialTheme.colorScheme.primary,
                        minValue = -95f,
                        maxValue = -25f,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }

                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { haptics.pulseWave(); onRefreshWifi() },
                        enabled = !state.isScanning,
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(if (state.isScanning) "Scanning…" else "Scan Wi-Fi")
                    }
                    if (state.routerConfig.ssid.isNotBlank()) {
                        FilledTonalButton(
                            onClick = { haptics.tap(); onOpenQr() },
                            shape = CircleShape
                        ) {
                            Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Share QR")
                        }
                    }
                }
            }
        }

        // Clean, calm 2x2 Quick Actions Grid
        item {
            SectionHeader("Quick Actions")
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        icon = Icons.Rounded.Router,
                        label = "Manage Router",
                        subtitle = if (state.routerConnected) "Logged in · ${state.devices.size} devices" else "Login, devices & Wi-Fi",
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.weight(1f),
                        onClick = { haptics.pulseWave(); onNavigateTab(AppTab.ROUTER) }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.TrackChanges,
                        label = "Signal Finder",
                        subtitle = "Walk & check weak spots",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        onClick = { haptics.tap(); onOpenSignalFinder() }
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    QuickActionTile(
                        icon = Icons.Rounded.Speed,
                        label = "Speed Test",
                        subtitle = "Speed & bufferbloat",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.weight(1f),
                        onClick = { haptics.pulseWave(); onRunSpeedTestAndOpen() }
                    )
                    QuickActionTile(
                        icon = Icons.Rounded.BarChart,
                        label = "View Channels",
                        subtitle = "Pick least crowded Wi-Fi",
                        tint = waveColors.good,
                        modifier = Modifier.weight(1f),
                        onClick = { haptics.tap(); onNavigateTab(AppTab.ANALYZE) }
                    )
                }
            }
        }

        // 2x2 Key Metrics
        item {
            SectionHeader("At a Glance")
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MetricTile(
                    label = "Signal Strength",
                    value = "${wifi.rssiDbm} dBm",
                    sublabel = "${wifi.signalBars} of 4 bars · ${if (wifi.rssiDbm >= -60) "Strong" else if (wifi.rssiDbm >= -72) "Good" else "Weak"}",
                    icon = Icons.Rounded.SignalWifi4Bar,
                    tint = if (wifi.rssiDbm >= -60) waveColors.good else if (wifi.rssiDbm >= -72) MaterialTheme.colorScheme.primary else waveColors.warn,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f)
                )
                MetricTile(
                    label = "Link Speed",
                    value = "${wifi.linkSpeedMbps} Mbps",
                    sublabel = "Down ${wifi.rxSpeedMbps} · Up ${wifi.txSpeedMbps} Mbps",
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
                    sublabel = if (state.routerConnected) "Synced with router" else "Tap to view or scan",
                    icon = Icons.Rounded.Devices,
                    tint = MaterialTheme.colorScheme.secondary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.DEVICES) }
                )
                MetricTile(
                    label = "Security",
                    value = wifi.security.substringBefore(" "),
                    sublabel = if (wifi.isMetered) "Metered network" else "Unlimited data",
                    icon = Icons.Rounded.Security,
                    tint = if (wifi.security.contains("WPA3", true)) waveColors.good else MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateTab(AppTab.CONFIG) }
                )
            }
        }

        // Plain-language Tips
        if (health != null && health.recommendations.isNotEmpty()) {
            item { SectionHeader("Tips to Improve Your Wi-Fi", "Based on your current signal and nearby networks") }
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    cornerRadius = 24.dp
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        health.recommendations.forEach { tip ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                                Text(tip, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }
                    }
                }
            }
        }

        // Health Score Breakdown
        if (health != null) {
            item { SectionHeader("Health Score Details", "How your score is calculated") }
            item {
                ExpressiveCard(cornerRadius = 24.dp) {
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

        // Simplified Connection Details (with expandable technical & privacy details)
        item { SectionHeader("Connection Details", "From your phone and Wi-Fi router") }
        item {
            ExpressiveCard(cornerRadius = 24.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DetailRow("Wi-Fi Name", wifi.ssid)
                    DetailRow("Frequency Band", wifi.band.label)
                    DetailRow("Channel & Width", "Channel ${wifi.channel} (${wifi.channelWidthMhz} MHz)")
                    DetailRow("Security Type", wifi.security)
                    DetailRow("Private DNS", if (wifi.isPrivateDnsActive) wifi.privateDnsServer ?: "On (Automatic)" else "Off")
                    DetailRow("Phone IP Address", wifi.localIp)
                    DetailRow("Router IP Address", wifi.gatewayIp)
                    DetailRow("DNS Servers", wifi.dnsServers.ifEmpty { listOf("—") }.joinToString(", "))

                    TextButton(
                        onClick = { haptics.tap(); showTechnical = !showTechnical },
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(if (showTechnical) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (showTechnical) "Hide Technical Details" else "Show Technical Details")
                    }

                    AnimatedVisibility(visible = showTechnical) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            DetailRow("Router MAC (BSSID)", wifi.bssid)
                            DetailRow("Wi-Fi Standard", wifi.wifiStandard)
                            DetailRow("Max Link Speed", "Up ${wifi.maxTxSpeedMbps ?: wifi.txSpeedMbps} / Down ${wifi.maxRxSpeedMbps ?: wifi.rxSpeedMbps} Mbps")
                            DetailRow("Subnet Mask", "${wifi.subnetMask} (/${wifi.prefixLength})")
                            DetailRow("VPN Active", if (wifi.isVpnActive) "Yes" else "No")
                            wifi.mtu?.let { DetailRow("Link MTU", "$it bytes") }
                            wifi.httpProxyHost?.let { DetailRow("HTTP Proxy", it) }
                            if (wifi.mloLinks.isNotEmpty()) {
                                DetailRow(
                                    "Wi-Fi 7 MLO",
                                    wifi.mloLinks.joinToString("\n") { "${it.bandLabel} · Ch ${it.channel} · ${it.rssiDbm} dBm (${it.stateLabel})" }
                                )
                            }
                            if (wifi.ipv6Addresses.isNotEmpty()) {
                                DetailRow("IPv6 Address", wifi.ipv6Addresses.first())
                            }
                            if (!wifi.gatewayBanner.isNullOrBlank()) {
                                DetailRow("Router Detected", wifi.gatewayBanner)
                            }
                            if (!wifi.dhcpServerIp.isNullOrBlank()) {
                                DetailRow("DHCP Server", wifi.dhcpServerIp)
                            }
                            if (wifi.leaseDurationSec != null) {
                                DetailRow("IP Lease Time", "${wifi.leaseDurationSec / 60} min")
                            }
                            DetailRow("Router Control", state.preferences.routerProfile.mode.label)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text("Router")
                        }
                    }
                    FilledTonalButton(
                        onClick = { haptics.tap(); onShareReport() },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Report")
                    }
                }
            }
        }
    }
}

@Composable
private fun TinyBadge(text: String, bg: Color, fg: Color) {
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ReadinessCard(title: String, body: String, cta: String, onClick: () -> Unit) {
    val haptics = LocalWaveHaptics.current
    ExpressiveCard(containerColor = MaterialTheme.colorScheme.secondaryContainer, cornerRadius = 24.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Rounded.LocationOn, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f))
            }
            FilledTonalButton(onClick = { haptics.tap(); onClick() }, shape = CircleShape) { Text(cta) }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val style = LocalWaveStyle.current
    val interaction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "quickActionScale"
    )
    val baseCorner = style.cardRadius(22.dp)
    val pressedCorner = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> 14.dp
        UiStyle.TACTICAL -> 3.dp
        UiStyle.TERMINAL -> 0.dp
    }
    val corner by androidx.compose.animation.core.animateDpAsState(
        targetValue = if (pressed) pressedCorner else baseCorner,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "quickActionCorner"
    )
    val tileShape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    val iconShape = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> CircleShape
        UiStyle.TACTICAL -> RoundedCornerShape(6.dp)
        UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
    }
    Surface(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = tileShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            style.borderWidth,
            if (style.isCyber || style.neonBorderGlow) tint.copy(alpha = if (style.neonBorderGlow) 0.65f else 0.36f)
            else if (style.showHudDecor) MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.42f)
        ),
        tonalElevation = if (style.isCyber) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(iconShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (style.showHudDecor) label.uppercase() else label,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun WatchdogLiveConsoleCard(logs: List<String>) {
    val waveColors = LocalWaveColors.current
    val primary = MaterialTheme.colorScheme.primary
    ExpressiveCard(
        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        borderColor = primary.copy(alpha = 0.55f),
        cornerRadius = 18.dp
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(waveColors.good)
                    )
                    Text(
                        text = "[ LIVE TELEMETRY ]",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = primary
                    )
                }
                Text(
                    text = "REAL EVENTS · ${logs.size}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            logs.forEach { entry ->
                val lineTint = when {
                    entry.contains("RTR:") -> waveColors.warn
                    entry.contains("LAN:") || entry.contains("SPD:") -> MaterialTheme.colorScheme.secondary
                    entry.contains("SCAN:") || entry.contains("WIFI:") -> waveColors.good
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Text(
                    text = entry,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    lineHeight = 14.5.sp,
                    color = lineTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f)
        )
    }
}
