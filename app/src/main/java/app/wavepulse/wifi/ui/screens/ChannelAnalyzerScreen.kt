package app.wavepulse.wifi.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.model.ChannelScore
import app.wavepulse.wifi.model.HeatmapPoint
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.SecuritySeverity
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.model.WifiBand
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.ScreenTitleHeader
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChannelAnalyzerScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onApplyRecommendedChannel: (WifiBand, Int) -> Unit,
    onOpenSignalFinder: () -> Unit,
    onRecordHeatmapPoint: (Float, Float) -> Unit,
    onChangeFloorPlan: (String) -> Unit,
    onClearHeatmap: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    var selectedBand by remember { mutableStateOf(state.wifiInfo?.band ?: WifiBand.BAND_5) }
    var inspectedAp by remember { mutableStateOf<NearbyNetwork?>(null) }
    var floorName by remember(state.preferences.activeFloorPlan) { mutableStateOf(state.preferences.activeFloorPlan) }
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val bandNetworks = remember(state.nearbyNetworks, selectedBand) {
        state.nearbyNetworks.filter { it.band == selectedBand }
    }
    val channelScores = when (selectedBand) {
        WifiBand.BAND_2_4 -> state.channelScores24
        WifiBand.BAND_5 -> state.channelScores5
        WifiBand.BAND_6 -> state.channelScores6
    }
    val recommended = channelScores.firstOrNull { it.isRecommended }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "Channels",
                subtitle = "Nearby Wi-Fi networks, interference, and best channel"
            )
        }

        // Spacious 3-button Band Selector (clearly shows active band + network count)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WifiBand.entries.forEach { band ->
                    val selected = selectedBand == band
                    val count = state.nearbyNetworks.count { it.band == band }
                    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow
                    val fg = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                    val border = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bg,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(1.5.dp, border, RoundedCornerShape(18.dp))
                            .clickable { haptics.navSelect(); selectedBand = band }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(band.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
                            Text(
                                if (count == 1) "1 network" else "$count networks",
                                style = MaterialTheme.typography.labelSmall,
                                color = fg.copy(alpha = 0.8f),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Clear Scan Limit Status + Walk-Around Signal Finder button
        item {
            ExpressiveCard(
                containerColor = if (state.scanThrottle.isLikelyThrottled) waveColors.warnContainer else MaterialTheme.colorScheme.surfaceContainerLow,
                cornerRadius = 22.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Scans used: ${state.scanThrottle.scansInWindow} of ${state.scanThrottle.maxActiveScans} (last 2 min)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            state.scanNotice
                                ?: if (state.scanThrottle.isLikelyThrottled) "Next scan ready in ${state.scanThrottle.nextSlotInSeconds}s"
                                else "Ready to scan · tap Scan Networks below",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = {
                        haptics.tap()
                        runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                    }) {
                        Text("Dev Options")
                    }
                }
                Spacer(Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = { haptics.tap(); onOpenSignalFinder() },
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.TrackChanges, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Walk-Around Signal Finder")
                }
            }
        }

        // Best Channel Recommendation
        if (recommended != null) {
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    cornerRadius = 26.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(18.dp))
                                Text("Best ${selectedBand.label} Channel", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                            Text(
                                "Channel ${recommended.channel}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                "${100 - recommended.congestionPercent}% clear · ${recommended.coChannelCount} sharing · ${recommended.adjacentChannelCount} nearby",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.88f)
                            )
                        }
                        Button(
                            onClick = { haptics.success(); onApplyRecommendedChannel(selectedBand, recommended.channel) },
                            shape = CircleShape
                        ) { Text("Use Channel") }
                    }
                }
            }
        }

        // Security & Roaming Warnings
        if (state.securityFindings.isNotEmpty()) {
            item { SectionHeader("Security Warnings", "Weak encryption, WPS, rogue Wi-Fi, and roaming checks") }
            item {
                ExpressiveCard(cornerRadius = 24.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.securityFindings.take(6).forEach { f ->
                            val sevColor = when (f.severity) {
                                SecuritySeverity.HIGH -> waveColors.bad
                                SecuritySeverity.MEDIUM -> waveColors.warn
                                SecuritySeverity.LOW -> MaterialTheme.colorScheme.primary
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                                Icon(Icons.Rounded.Security, null, tint = sevColor, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(f.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                        Surface(shape = CircleShape, color = sevColor.copy(alpha = 0.16f)) {
                                            Text(f.severity.label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = sevColor, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                                        }
                                    }
                                    Text(f.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (bandNetworks.isEmpty()) {
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No ${selectedBand.label} networks found yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Make sure Location permission and system Location are turned on, then tap Scan Networks below. (6 GHz needs Wi-Fi 6E/7 hardware.)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            // Overlapping Spectrum Graph
            item {
                SectionHeader("Channel Overlap", "Higher curves mean stronger signals")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    SpectrumGraph(
                        networks = bandNetworks,
                        band = selectedBand,
                        primaryColor = MaterialTheme.colorScheme.primary,
                        gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        val labels = when (selectedBand) {
                            WifiBand.BAND_2_4 -> listOf("1", "3", "6", "9", "11", "13")
                            WifiBand.BAND_5 -> listOf("36", "44", "52", "100", "149", "161")
                            WifiBand.BAND_6 -> listOf("5", "37", "69", "101", "149", "213")
                        }
                        labels.forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }

            // Channel Ratings (plain English)
            item {
                SectionHeader("Channel Ratings", "More stars mean less crowding")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        channelScores.forEach { ChannelScoreRow(it) }
                    }
                }
            }

            // Nearby Networks List
            item { SectionHeader("Nearby Networks (${bandNetworks.size})", "Tap any network for security and technical details") }
            items(bandNetworks, key = { it.bssid + it.channel + it.ssid }) { ap ->
                NearbyNetworkCard(ap, onClick = { haptics.tap(); inspectedAp = ap })
            }
        }

        // Signal Over Time
        if (state.apRssiSeries.values.any { it.size >= 2 }) {
            item {
                SectionHeader("Signal Over Time", "Strength trends for top scanned networks")
                Spacer(Modifier.height(4.dp))
                ExpressiveCard(cornerRadius = 26.dp) {
                    MultiApRssiChart(
                        series = state.apRssiSeries,
                        gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    Spacer(Modifier.height(8.dp))
                    val palette = seriesColors()
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        state.apRssiSeries.entries.take(5).forEachIndexed { idx, (name, pts) ->
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(Modifier.size(9.dp).clip(CircleShape).background(palette[idx % palette.size]))
                                Text("${name.take(16)} (${pts.lastOrNull() ?: 0} dBm)", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Floor-Plan Signal Map
        item {
            SectionHeader("Floor-Plan Signal Map", "Tap anywhere on the grid to mark signal strength")
            Spacer(Modifier.height(4.dp))
            ExpressiveCard(cornerRadius = 26.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = floorName,
                        onValueChange = { floorName = it },
                        label = { Text("Room or Floor") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { haptics.tap(); onChangeFloorPlan(floorName) }) { Text("Load") }
                    IconButton(onClick = { haptics.blockOrAlert(); onClearHeatmap() }) {
                        Icon(Icons.Rounded.DeleteOutline, "Clear map", tint = waveColors.bad)
                    }
                }
                Spacer(Modifier.height(10.dp))
                HeatmapCanvas(
                    points = state.heatmapPoints,
                    gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    onTapPin = { x, y ->
                        haptics.success()
                        onRecordHeatmapPoint(x, y)
                    }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "${state.heatmapPoints.size} spot(s) saved · Green: Strong · Orange: Fair · Red: Weak",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Network Switching Log
        if (state.roamingEvents.isNotEmpty()) {
            item { SectionHeader("Network Switching Log", "When your phone moved to another router point") }
            item {
                ExpressiveCard(cornerRadius = 24.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.roamingEvents.take(6).forEach { ev ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${ev.ssid} · Channel ${ev.fromChannel} → ${ev.toChannel}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${ev.fromRssi} dBm → ${ev.toRssi} dBm",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(timeFmt.format(Date(ev.timestampMs)), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }

    inspectedAp?.let { ap ->
        IeInspectorSheet(ap = ap, onDismiss = { inspectedAp = null })
    }
}

private fun seriesColors() = listOf(
    Color(0xFF00A8C6),
    Color(0xFF7B68EE),
    Color(0xFF00B894),
    Color(0xFFFF9F43),
    Color(0xFFFF6B81)
)

@Composable
private fun MultiApRssiChart(series: Map<String, List<Int>>, gridColor: Color) {
    val palette = seriesColors()
    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
        for (i in 0..2) {
            val y = size.height * (i / 2f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        series.values.take(5).forEachIndexed { idx, pts ->
            if (pts.size < 2) return@forEachIndexed
            val path = Path()
            val stepX = size.width / (pts.size - 1).coerceAtLeast(1)
            pts.forEachIndexed { i, rssi ->
                val x = i * stepX
                val frac = ((rssi + 95) / 65f).coerceIn(0.05f, 0.95f)
                val y = size.height - frac * size.height
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path, color = palette[idx % palette.size], style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
private fun HeatmapCanvas(
    points: List<HeatmapPoint>,
    gridColor: Color,
    onTapPin: (Float, Float) -> Unit
) {
    val bg = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(190.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val x = (offset.x / size.width).coerceIn(0f, 1f)
                    val y = (offset.y / size.height).coerceIn(0f, 1f)
                    onTapPin(x, y)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 4
            for (i in 1 until step) {
                val gx = size.width * (i.toFloat() / step)
                val gy = size.height * (i.toFloat() / step)
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1.dp.toPx())
                drawLine(gridColor, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx())
            }
            points.forEach { pt ->
                val center = Offset(pt.xFrac * size.width, pt.yFrac * size.height)
                val color = when {
                    pt.rssiDbm >= -58 -> Color(0xFF00C896)
                    pt.rssiDbm >= -70 -> Color(0xFFFFB74D)
                    else -> Color(0xFFEF5350)
                }
                val radius = 58.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0f)),
                        center = center,
                        radius = radius
                    ),
                    radius = radius,
                    center = center
                )
                drawCircle(color = color, radius = 5.5.dp.toPx(), center = center)
                drawCircle(color = Color.White, radius = 2.dp.toPx(), center = center)
            }
        }
        if (points.isEmpty()) {
            Text(
                "Tap here to mark your current Wi-Fi signal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IeInspectorSheet(ap: NearbyNetwork, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val ie = ap.ieInfo
    val waveColors = LocalWaveColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(ap.ssid, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "${ap.bssid} · ${ap.vendor.ifBlank { "Unknown Brand" }}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IeRow("Band & Channel", "${ap.band.label} · Channel ${ap.channel} (${ap.channelWidthMhz} MHz)")
            IeRow("Wi-Fi Type & Signal", "${ap.wifiStandard} · ${ap.rssiDbm} dBm")
            IeRow("Security", ap.security)
            IeRow("Encryption Ciphers", ie.cipherSuites.ifEmpty { listOf("Not shared") }.joinToString(", "))
            IeRow("Auth Methods", ie.akmSuites.ifEmpty { listOf("Not shared") }.joinToString(", "))
            IeRow(
                "Fast Roaming",
                listOfNotNull(
                    "802.11k".takeIf { ie.supports80211k },
                    "802.11v".takeIf { ie.supports80211v },
                    "802.11r".takeIf { ie.supports80211r }
                ).ifEmpty { listOf("Not detected") }.joinToString(" · ")
            )
            IeRow("Protected Frames (PMF)", when {
                ie.pmfRequired -> "Required"
                ie.pmfCapable -> "Supported"
                else -> "Off / Unknown"
            })
            IeRow("WPS Quick Setup", if (ie.hasWps) "Turned On (Risk)" else "Not active", if (ie.hasWps) waveColors.warn else MaterialTheme.colorScheme.onSurface)
            if (ie.stationCount != null || ie.channelUtilizationPct != null) {
                IeRow("Channel Load", "${ie.stationCount ?: "—"} devices · ${ie.channelUtilizationPct ?: "—"}% busy")
            }
            if (ie.ieIds.isNotEmpty()) {
                IeRow("Technical IDs", ie.ieIds.joinToString(", "))
            }
        }
    }
}

@Composable
private fun IeRow(label: String, value: String, valueColor: Color = MaterialTheme.colorScheme.onSurface) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = valueColor, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun SpectrumGraph(
    networks: List<NearbyNetwork>,
    band: WifiBand,
    primaryColor: Color,
    gridColor: Color
) {
    val palette = seriesColors()
    Canvas(modifier = Modifier.fillMaxWidth().height(160.dp)) {
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        }
        val minCh = when (band) {
            WifiBand.BAND_2_4 -> 0f
            WifiBand.BAND_5 -> 28f
            WifiBand.BAND_6 -> 1f
        }
        val maxCh = when (band) {
            WifiBand.BAND_2_4 -> 14f
            WifiBand.BAND_5 -> 172f
            WifiBand.BAND_6 -> 233f
        }
        networks.forEachIndexed { idx, ap ->
            val color = if (ap.isCurrent) primaryColor else palette[(idx + 1) % palette.size]
            val centerX = ((ap.channel - minCh) / (maxCh - minCh)).coerceIn(0.05f, 0.95f) * size.width
            val spreadCh = when (band) {
                WifiBand.BAND_2_4 -> if (ap.channelWidthMhz >= 40) 3.4f else 2.0f
                else -> when {
                    ap.channelWidthMhz >= 320 -> 36f
                    ap.channelWidthMhz >= 160 -> 24f
                    ap.channelWidthMhz >= 80 -> 14f
                    else -> 8f
                }
            }
            val halfSpread = (spreadCh / (maxCh - minCh)) * size.width
            val heightFrac = ((ap.rssiDbm + 100) / 65f).coerceIn(0.14f, 0.95f)
            val peakY = size.height - heightFrac * (size.height - 10.dp.toPx())

            val path = Path().apply {
                moveTo(centerX - halfSpread, size.height)
                cubicTo(centerX - halfSpread * 0.45f, size.height, centerX - halfSpread * 0.35f, peakY, centerX, peakY)
                cubicTo(centerX + halfSpread * 0.35f, peakY, centerX + halfSpread * 0.45f, size.height, centerX + halfSpread, size.height)
            }
            val fillPath = Path().apply { addPath(path); close() }
            drawPath(fillPath, Brush.verticalGradient(listOf(color.copy(alpha = if (ap.isCurrent) 0.38f else 0.18f), color.copy(alpha = 0.02f))))
            drawPath(path, color = color, style = Stroke(width = if (ap.isCurrent) 3.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ChannelScoreRow(score: ChannelScore) {
    val waveColors = LocalWaveColors.current
    val freePct = (100 - score.congestionPercent).coerceIn(0, 100)
    val tint = when {
        score.isRecommended -> waveColors.good
        score.congestionPercent <= 35 -> MaterialTheme.colorScheme.primary
        score.congestionPercent <= 60 -> waveColors.warn
        else -> waveColors.bad
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ch ${score.channel}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(62.dp))
            LinearWavyProgressIndicator(
                progress = { freePct / 100f },
                modifier = Modifier.weight(1f).height(8.dp),
                color = tint,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )
            Row { repeat(score.ratingStars) { Icon(Icons.Rounded.Star, null, tint = tint, modifier = Modifier.size(13.dp)) } }
            if (score.isRecommended) {
                Surface(shape = CircleShape, color = waveColors.goodContainer) {
                    Text("Best", style = MaterialTheme.typography.labelSmall, color = waveColors.onGoodContainer, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp))
                }
            }
        }
        val bssText = score.reportedUtilizationPct?.let { " · $it% busy" }.orEmpty()
        Text(
            "${score.coChannelCount} same channel · ${score.adjacentChannelCount} overlapping$bssText",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 70.dp)
        )
    }
}

@Composable
private fun NearbyNetworkCard(ap: NearbyNetwork, onClick: () -> Unit) {
    val waveColors = LocalWaveColors.current
    val quality = ((ap.rssiDbm + 100) / 65f).coerceIn(0.08f, 1f)
    val tint = when {
        ap.rssiDbm >= -58 -> waveColors.good
        ap.rssiDbm >= -72 -> MaterialTheme.colorScheme.primary
        else -> waveColors.warn
    }
    val open = ap.security.contains("Open", true)

    ExpressiveCard(
        containerColor = if (ap.isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceContainerLow,
        cornerRadius = 22.dp,
        onClick = onClick
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier.size(46.dp).clip(CircleShape).background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text("${ap.rssiDbm}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tint)
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(ap.ssid, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (ap.isCurrent) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Text("Connected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp))
                        }
                    }
                    if (ap.ieInfo.hasWps) {
                        Surface(shape = CircleShape, color = waveColors.warnContainer) {
                            Text("WPS On", style = MaterialTheme.typography.labelSmall, color = waveColors.warn, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                        }
                    }
                }
                Text(
                    "${ap.wifiStandard} · Channel ${ap.channel} (${ap.channelWidthMhz} MHz) · ${ap.vendor.ifBlank { ap.bssid }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Box(modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                    Box(modifier = Modifier.fillMaxWidth(quality).height(6.dp).clip(CircleShape).background(tint))
                }
            }
            Icon(
                if (open) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                contentDescription = ap.security,
                tint = if (open) waveColors.bad else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
