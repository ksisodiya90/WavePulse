package app.wavepulse.wifi.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.model.ChannelScore
import app.wavepulse.wifi.model.NearbyNetwork
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.model.WifiBand
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ChannelAnalyzerScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onApplyRecommendedChannel: (WifiBand, Int) -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    var selectedBand by remember { mutableStateOf(WifiBand.BAND_5) }

    val bandNetworks = remember(state.nearbyNetworks, selectedBand) {
        state.nearbyNetworks.filter { it.band == selectedBand }
    }
    val channelScores = if (selectedBand == WifiBand.BAND_2_4) state.channelScores24 else state.channelScores5
    val recommended = channelScores.firstOrNull { it.isRecommended }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Band toggle strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilterChip(
                    selected = selectedBand == WifiBand.BAND_2_4,
                    onClick = {
                        haptics.navSelect()
                        selectedBand = WifiBand.BAND_2_4
                    },
                    label = { Text("2.4 GHz (${state.nearbyNetworks.count { it.band == WifiBand.BAND_2_4 }})") },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                )
                FilterChip(
                    selected = selectedBand == WifiBand.BAND_5,
                    onClick = {
                        haptics.navSelect()
                        selectedBand = WifiBand.BAND_5
                    },
                    label = { Text("5 GHz (${state.nearbyNetworks.count { it.band == WifiBand.BAND_5 }})") },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                )
            }
        }

        // Live scan notice (throttling / permission / location toggle)
        state.scanNotice?.let { notice ->
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    cornerRadius = 22.dp
                ) {
                    Text(
                        text = notice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Best Channel recommendation hero
        if (recommended != null) {
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    cornerRadius = 28.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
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
                                "${100 - recommended.congestionPercent}% free airwave · ${recommended.overlappingNetworks} overlapping AP(s)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Button(
                            onClick = {
                                haptics.success()
                                onApplyRecommendedChannel(selectedBand, recommended.channel)
                            },
                            shape = CircleShape
                        ) {
                            Text("Apply")
                        }
                    }
                }
            }
        }

        if (bandNetworks.isEmpty()) {
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Text("No ${selectedBand.label} networks scanned yet", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Make sure Precise Location permission and device Location toggle are ON, then tap the Refresh button in the top bar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            // Overlapping RF Spectrum Bell-Curve Graph
            item {
                SectionHeader("Spectrum Overlap", "Bell-curve signal footprint by channel")
                Spacer(Modifier.height(6.dp))
                ExpressiveCard(cornerRadius = 28.dp) {
                    SpectrumGraph(
                        networks = bandNetworks,
                        band = selectedBand,
                        primaryColor = MaterialTheme.colorScheme.primary,
                        gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (selectedBand == WifiBand.BAND_2_4) {
                            listOf("Ch 1", "Ch 3", "Ch 6", "Ch 9", "Ch 11", "Ch 13").forEach {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            listOf("36", "44", "52", "100", "149", "161").forEach {
                                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            // Channel Congestion Rating Matrix
            item {
                SectionHeader("Channel Ratings", "Higher stars mean cleaner airwaves")
                Spacer(Modifier.height(6.dp))
                ExpressiveCard(cornerRadius = 28.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        channelScores.forEach { score ->
                            ChannelScoreRow(score)
                        }
                    }
                }
            }

            // Nearby Access Points
            item {
                SectionHeader("Nearby Networks (${bandNetworks.size})", "Sorted strongest to weakest")
            }
            items(bandNetworks, key = { it.bssid + it.channel + it.ssid }) { ap ->
                NearbyNetworkCard(ap)
            }
        }
    }
}

@Composable
private fun SpectrumGraph(
    networks: List<NearbyNetwork>,
    band: WifiBand,
    primaryColor: Color,
    gridColor: Color
) {
    val palette = listOf(
        primaryColor,
        Color(0xFF7B68EE),
        Color(0xFF00B894),
        Color(0xFFFF9F43),
        Color(0xFFFF6B81),
        Color(0xFF00CEC9)
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
    ) {
        // Horizontal dBm reference lines (-40, -60, -80)
        for (i in 0..3) {
            val y = size.height * (i / 3f)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        val minCh = if (band == WifiBand.BAND_2_4) 0f else 28f
        val maxCh = if (band == WifiBand.BAND_2_4) 14f else 172f

        networks.forEachIndexed { idx, ap ->
            val color = if (ap.isCurrent) primaryColor else palette[(idx + 1) % palette.size]
            val centerX = ((ap.channel - minCh) / (maxCh - minCh)).coerceIn(0.05f, 0.95f) * size.width
            val halfSpread = if (band == WifiBand.BAND_2_4) {
                val chWidth = if (ap.channelWidthMhz >= 40) 3.4f else 2.0f
                (chWidth / (maxCh - minCh)) * size.width
            } else {
                val chWidth = when {
                    ap.channelWidthMhz >= 160 -> 24f
                    ap.channelWidthMhz >= 80 -> 14f
                    else -> 8f
                }
                (chWidth / (maxCh - minCh)) * size.width
            }
            val heightFrac = ((ap.rssiDbm + 100) / 65f).coerceIn(0.14f, 0.95f)
            val peakY = size.height - heightFrac * (size.height - 10.dp.toPx())

            val path = Path().apply {
                moveTo(centerX - halfSpread, size.height)
                cubicTo(
                    centerX - halfSpread * 0.45f, size.height,
                    centerX - halfSpread * 0.35f, peakY,
                    centerX, peakY
                )
                cubicTo(
                    centerX + halfSpread * 0.35f, peakY,
                    centerX + halfSpread * 0.45f, size.height,
                    centerX + halfSpread, size.height
                )
            }
            val fillPath = Path().apply {
                addPath(path)
                close()
            }

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    listOf(
                        color.copy(alpha = if (ap.isCurrent) 0.38f else 0.18f),
                        color.copy(alpha = 0.02f)
                    )
                )
            )
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = if (ap.isCurrent) 3.dp.toPx() else 1.8.dp.toPx(), cap = StrokeCap.Round)
            )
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

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Ch ${score.channel}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(48.dp)
        )
        LinearWavyProgressIndicator(
            progress = { freePct / 100f },
            modifier = Modifier.weight(1f).height(7.dp),
            color = tint,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            repeat(score.ratingStars) {
                Icon(Icons.Rounded.Star, null, tint = tint, modifier = Modifier.size(12.dp))
            }
        }
        if (score.isRecommended) {
            Surface(shape = CircleShape, color = waveColors.goodContainer) {
                Text(
                    "BEST",
                    style = MaterialTheme.typography.labelSmall,
                    color = waveColors.onGoodContainer,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun NearbyNetworkCard(ap: NearbyNetwork) {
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
        cornerRadius = 22.dp
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Text("${ap.rssiDbm}", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = tint)
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(ap.ssid, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    if (ap.isCurrent) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                            Text(
                                "CONNECTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    "Ch ${ap.channel} (${ap.channelWidthMhz} MHz) · ${ap.frequencyMhz} MHz · ${ap.bssid}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(5.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(quality)
                            .height(5.dp)
                            .clip(CircleShape)
                            .background(tint)
                    )
                }
            }
            Icon(
                if (open) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                contentDescription = ap.security,
                tint = if (open) waveColors.bad else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
