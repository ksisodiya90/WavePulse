package app.wavepulse.wifi.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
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

private enum class SpeedMode(val label: String) {
    INTERNET("Internet"),
    LOCAL("Local Wi-Fi")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpeedTestScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onRunSpeedTest: () -> Unit,
    onRunLocalThroughput: (host: String, port: Int, useGatewayHttp: Boolean) -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    val motion = MaterialTheme.motionScheme
    val speed = state.speedTest
    val local = state.localThroughput
    val gateway = state.wifiInfo?.gatewayIp?.takeIf { NetworkFormatters.isValidIpv4(it) } ?: "192.168.1.1"
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    var mode by remember { mutableStateOf(SpeedMode.INTERNET) }
    var lanHost by remember(local.targetHost) { mutableStateOf(local.targetHost.ifBlank { gateway }) }
    var lanPort by remember { mutableStateOf("5201") }
    var useGatewayHttp by remember { mutableStateOf(true) }

    val animProgress by animateFloatAsState(
        targetValue = speed.progress,
        animationSpec = motion.defaultSpatialSpec(),
        label = "primeSpeedProgress"
    )
    val inf = rememberInfiniteTransition(label = "speedBackdrop")
    val spinAngle by inf.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "cookieSpin"
    )
    val pulseScale by inf.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "cookiePulse"
    )

    val latestHistory = state.preferences.speedHistory.firstOrNull()
    val displayDown = if (speed.downloadMbps > 0f) speed.downloadMbps else latestHistory?.downloadMbps ?: 0f
    val displayUp = if (speed.uploadMbps > 0f) speed.uploadMbps else latestHistory?.uploadMbps ?: 0f
    val displayPing = if (speed.pingMs > 0f) speed.pingMs else latestHistory?.pingMs ?: 0f
    val displayJitter = if (speed.jitterMs > 0f) speed.jitterMs else latestHistory?.jitterMs ?: 0f
    val displayLoaded = speed.loadedPingMs ?: latestHistory?.loadedPingMs
    val displayGrade = speed.bufferbloatGrade ?: latestHistory?.bufferbloatGrade

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "Speed Test",
                subtitle = state.wifiInfo?.let {
                    "Testing on ${it.ssid} · ${it.band.label} · ${it.linkSpeedMbps} Mbps link"
                } ?: "Test internet speed, bufferbloat, or local Wi-Fi speed"
            )
        }

        // Expressive segmented mode switcher
        item {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpeedMode.entries.forEach { entry ->
                        val selected = mode == entry
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val scale by animateFloatAsState(
                            targetValue = if (pressed) 0.94f else 1f,
                            animationSpec = motion.fastSpatialSpec(),
                            label = "modeScale"
                        )
                        val bg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            animationSpec = motion.fastEffectsSpec(),
                            label = "modeBg"
                        )
                        val fg by animateColorAsState(
                            targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = motion.fastEffectsSpec(),
                            label = "modeFg"
                        )
                        val corner by animateDpAsState(
                            targetValue = if (pressed) 14.dp else 28.dp,
                            animationSpec = motion.fastSpatialSpec(),
                            label = "modeCorner"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .scale(scale)
                                .clip(RoundedCornerShape(corner))
                                .background(bg)
                                .clickable(interactionSource = interaction, indication = null) {
                                    if (!selected) {
                                        haptics.navSelect()
                                        mode = entry
                                    } else {
                                        haptics.tap()
                                    }
                                }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = if (entry == SpeedMode.INTERNET) Icons.Rounded.Public else Icons.Rounded.Lan,
                                    contentDescription = null,
                                    tint = fg,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = entry.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = fg
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            AnimatedContent(
                targetState = mode,
                transitionSpec = {
                    val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                    (slideInHorizontally(motion.defaultSpatialSpec()) { dir * it / 4 } + fadeIn(motion.fastEffectsSpec())) togetherWith
                        (slideOutHorizontally(motion.defaultSpatialSpec()) { -dir * it / 4 } + fadeOut(motion.fastEffectsSpec()))
                },
                label = "speedModeTransition"
            ) { currentMode ->
                if (currentMode == SpeedMode.INTERNET) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        ExpressiveCard(cornerRadius = 32.dp) {
                            if (!speed.error.isNullOrBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = waveColors.badContainer,
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Text(
                                        speed.error,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = waveColors.bad,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(modifier = Modifier.size(214.dp), contentAlignment = Alignment.Center) {
                                    Box(
                                        modifier = Modifier
                                            .size(156.dp)
                                            .scale(if (speed.running) pulseScale else 1f)
                                            .rotate(if (speed.running) spinAngle else 0f)
                                            .clip(MaterialShapes.Cookie9Sided.toShape())
                                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                                    )
                                    CircularWavyProgressIndicator(
                                        progress = { if (speed.running || speed.progress > 0f) animProgress else 0f },
                                        modifier = Modifier.size(204.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        stroke = Stroke(width = 16f, cap = StrokeCap.Round),
                                        trackStroke = Stroke(width = 12f, cap = StrokeCap.Round)
                                    )
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "%.0f".format(
                                                when {
                                                    speed.running -> speed.currentMbps
                                                    speed.downloadMbps > 0f -> speed.downloadMbps
                                                    else -> latestHistory?.downloadMbps ?: 0f
                                                }
                                            ),
                                            style = MaterialTheme.typography.displayLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "Mbps",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = speed.phase,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                if (speed.samples.size >= 2) {
                                    Spacer(Modifier.height(10.dp))
                                    SparklineChart(
                                        values = speed.samples,
                                        lineColor = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.fillMaxWidth().height(54.dp)
                                    )
                                }

                                Spacer(Modifier.height(16.dp))
                                val ctaInteraction = remember { MutableInteractionSource() }
                                val ctaPressed by ctaInteraction.collectIsPressedAsState()
                                val ctaScale by animateFloatAsState(
                                    targetValue = if (ctaPressed) 0.94f else 1f,
                                    animationSpec = motion.fastSpatialSpec(),
                                    label = "ctaScale"
                                )
                                val ctaCorner by animateDpAsState(
                                    targetValue = if (ctaPressed || speed.running) 18.dp else 32.dp,
                                    animationSpec = motion.fastSpatialSpec(),
                                    label = "ctaCorner"
                                )
                                Button(
                                    onClick = { haptics.pulseWave(); onRunSpeedTest() },
                                    interactionSource = ctaInteraction,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (speed.running) waveColors.bad else MaterialTheme.colorScheme.primary
                                    ),
                                    shape = RoundedCornerShape(ctaCorner),
                                    modifier = Modifier.fillMaxWidth().height(56.dp).scale(ctaScale)
                                ) {
                                    Icon(
                                        imageVector = if (speed.running) Icons.Rounded.Stop else Icons.Rounded.Speed,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = if (speed.running) "Stop Speed Test" else "Start Speed Test",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "Opt-in HTTPS test via Cloudflare Edge · measures loaded latency",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        // 2x2 Clear Speed Metrics
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SpeedMetricCard("Download", NetworkFormatters.formatMbps(displayDown), Icons.Rounded.ArrowDownward, waveColors.chartDownload, Modifier.weight(1f))
                            SpeedMetricCard("Upload", NetworkFormatters.formatMbps(displayUp), Icons.Rounded.ArrowUpward, waveColors.chartUpload, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SpeedMetricCard("Ping", "${"%.1f".format(displayPing)} ms", Icons.Rounded.Timer, waveColors.chartLatency, Modifier.weight(1f))
                            SpeedMetricCard("Jitter", "${"%.1f".format(displayJitter)} ms", Icons.Rounded.GraphicEq, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                        }

                        // Bufferbloat Result Card
                        if (displayLoaded != null && displayGrade != null) {
                            val gradeColor = when (displayGrade) {
                                "A+", "A" -> waveColors.good
                                "B" -> MaterialTheme.colorScheme.primary
                                "C" -> waveColors.warn
                                else -> waveColors.bad
                            }
                            val gradeNote = when (displayGrade) {
                                "A+" -> "Ultra-responsive — ideal for gaming & video calls"
                                "A" -> "Smooth under load — great for calls & streaming"
                                "B" -> "Slight delay under heavy downloads"
                                "C" -> "Noticeable lag spike during downloads"
                                else -> "High bufferbloat — consider enabling router SQM/QoS"
                            }
                            ExpressiveCard(containerColor = gradeColor.copy(alpha = 0.12f), borderColor = gradeColor.copy(alpha = 0.35f), cornerRadius = 24.dp) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.size(52.dp).clip(MaterialShapes.Sunny.toShape()).background(gradeColor.copy(alpha = 0.22f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(displayGrade, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = gradeColor)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Bufferbloat Grade $displayGrade", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = gradeColor)
                                        Text("Loaded ping: ${"%.0f".format(displayLoaded)} ms · $gradeNote", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                }
                            }
                        }

                        if (state.preferences.speedHistory.isNotEmpty()) {
                            SectionHeader("Recent Speed Tests")
                            ExpressiveCard(cornerRadius = 24.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    state.preferences.speedHistory.take(5).forEach { r ->
                                        val bloatNote = r.bufferbloatGrade?.let { " · $it" }.orEmpty()
                                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                "↓ ${NetworkFormatters.formatMbps(r.downloadMbps)}  ↑ ${NetworkFormatters.formatMbps(r.uploadMbps)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "${dateFmt.format(Date(r.timestampMs))} · ${"%.0f".format(r.pingMs)} ms$bloatNote",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // LOCAL WI-FI SPEED MODE (zero external servers!)
                    ExpressiveCard(cornerRadius = 28.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Zero-Internet LAN Test", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Measure speed straight to your router or a local iPerf/TCP sink without leaving your home Wi-Fi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                            if (local.mbps > 0f || local.status != "Idle") {
                                Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(NetworkFormatters.formatMbps(local.mbps), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                        Text("${local.status} · ${local.bytesTransferred / 1024} KB transferred", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                                    }
                                }
                            }
                            local.error?.let { err ->
                                Text(err, style = MaterialTheme.typography.bodySmall, color = waveColors.warn)
                            }
                            Button(
                                onClick = {
                                    haptics.pulseWave()
                                    onRunLocalThroughput(lanHost, lanPort.toIntOrNull() ?: 5201, useGatewayHttp)
                                },
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth().height(54.dp)
                            ) {
                                Icon(if (local.running) Icons.Rounded.Stop else Icons.Rounded.Lan, null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (local.running) "Stop Local Test" else "Start Local Test", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpeedMetricCard(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    ExpressiveCard(modifier = modifier, cornerRadius = 22.dp) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(30.dp).clip(CircleShape).background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            }
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(8.dp))
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}
