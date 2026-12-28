package app.wavepulse.wifi.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.model.ConnectedWifiInfo
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import kotlinx.coroutines.delay

/**
 * Walk-Around Signal Finder inspired by WiFiman & NetSpot.
 * Shows live dBm meter, session min/avg/best tracking, and optional haptic pulse feedback
 * (faster pulses as you walk closer to the router).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SignalFinderSheet(
    wifi: ConnectedWifiInfo?,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    var pulseEnabled by remember { mutableStateOf(false) }
    val sessionSamples = remember { mutableStateListOf<Int>() }

    val rssi = wifi?.rssiDbm ?: -100
    LaunchedEffect(rssi) {
        if (wifi != null) {
            if (sessionSamples.size >= 40) sessionSamples.removeAt(0)
            sessionSamples.add(rssi)
        }
    }

    // Optional tactile Geiger pulse — faster interval when signal is stronger
    LaunchedEffect(pulseEnabled, rssi, wifi != null) {
        while (pulseEnabled && wifi != null) {
            when {
                rssi >= -55 -> { haptics.success(); delay(420) }
                rssi >= -68 -> { haptics.tap(); delay(720) }
                rssi >= -78 -> { haptics.tap(); delay(1050) }
                else -> { haptics.tap(); delay(1450) }
            }
        }
    }

    val quality = ((rssi + 95) / 60f).coerceIn(0.02f, 1f)
    val animatedQuality by animateFloatAsState(
        targetValue = quality,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "signalFinderQuality"
    )
    val accent = when {
        rssi >= -55 -> waveColors.good
        rssi >= -68 -> MaterialTheme.colorScheme.primary
        rssi >= -78 -> waveColors.warn
        else -> waveColors.bad
    }
    val zoneText = when {
        wifi == null -> "Not connected to Wi-Fi"
        rssi >= -55 -> "Excellent — great spot near your router"
        rssi >= -68 -> "Good — smooth streaming and video calls"
        rssi >= -78 -> "Fair — may slow down through walls"
        else -> "Weak — move closer or add a mesh node"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.Radar, null, tint = MaterialTheme.colorScheme.primary)
                Text("Signal Finder", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Text(
                wifi?.let { "${it.ssid} · ${it.band.label} · Channel ${it.channel}" } ?: "Connect to Wi-Fi to measure signal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Box(modifier = Modifier.size(196.dp), contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(144.dp)
                        .clip(MaterialShapes.Sunny.toShape())
                        .background(accent.copy(alpha = 0.14f))
                )
                CircularWavyProgressIndicator(
                    progress = { animatedQuality },
                    modifier = Modifier.size(188.dp),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    stroke = Stroke(width = 16f, cap = StrokeCap.Round),
                    trackStroke = Stroke(width = 12f, cap = StrokeCap.Round)
                )
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (wifi != null) "$rssi" else "—",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "dBm · ${(quality * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.14f)
            ) {
                Text(
                    text = zoneText,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            if (sessionSamples.size >= 2) {
                SparklineChart(
                    values = sessionSamples.map { it.toFloat() },
                    lineColor = accent,
                    minValue = -95f,
                    maxValue = -25f,
                    modifier = Modifier.fillMaxWidth().height(56.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FinderStat("Lowest", "${sessionSamples.minOrNull()} dBm", waveColors.warn)
                    FinderStat("Average", "${sessionSamples.average().toInt()} dBm", MaterialTheme.colorScheme.primary)
                    FinderStat("Best", "${sessionSamples.maxOrNull()} dBm", waveColors.good)
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Vibration, null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text("Pulse Vibration", style = MaterialTheme.typography.titleSmall)
                            Text("Ticks faster as signal gets stronger", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Switch(checked = pulseEnabled, onCheckedChange = { pulseEnabled = it })
                }
            }

            Spacer(Modifier.height(2.dp))
        }
    }
}

@Composable
private fun FinderStat(label: String, value: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
