package app.wavepulse.wifi.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DataSourceBadge
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.components.SparklineChart
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Full-page Speed Test experience launched via a circular reveal from the floating
 * circular Speed button at the end of the bottom dock. Collapses back into the same
 * circle when tapping Back or using the system Back gesture.
 *
 * Includes:
 * 1. Primary Internet Speed Test + Bufferbloat grade
 * 2. Other Speed Tests (Local Wi-Fi LAN, DNS Speed Compare, Quick Ping, Recent History)
 * 3. Full Connection Details & Share Report
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SpeedTestScreen(
    state: WavePulseUiState,
    onBack: () -> Unit,
    onRunSpeedTest: () -> Unit,
    onRunLocalThroughput: (host: String, port: Int, useGatewayHttp: Boolean) -> Unit,
    onRunDnsBenchmark: () -> Unit,
    onPingTargetChange: (String) -> Unit,
    onTogglePing: () -> Unit,
    onShareReport: () -> Unit,
    listState: LazyListState = rememberLazyListState()
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    val motion = MaterialTheme.motionScheme
    val speed = state.speedTest
    val local = state.localThroughput
    val wifi = state.wifiInfo
    val gateway = wifi?.gatewayIp?.takeIf { NetworkFormatters.isValidIpv4(it) } ?: "192.168.1.1"
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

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

    val badgeDot = when (state.dataSourceBadge) {
        DataSourceBadge.LIVE, DataSourceBadge.ROUTER -> waveColors.good
        DataSourceBadge.LIMITED -> waveColors.warn
        DataSourceBadge.OFFLINE -> waveColors.bad
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Full-page header with morphing circular Back button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val backInteraction = remember { MutableInteractionSource() }
            val backPressed by backInteraction.collectIsPressedAsState()
            val backScale by animateFloatAsState(
                targetValue = if (backPressed) 0.86f else 1f,
                animationSpec = motion.fastSpatialSpec(),
                label = "speedBackScale"
            )
            val backCorner by animateDpAsState(
                targetValue = if (backPressed) 13.dp else 22.dp,
                animationSpec = androidx.compose.animation.core.spring(
                    dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                    stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                ),
                label = "speedBackCorner"
            )
            val backShape = RoundedCornerShape(backCorner.coerceAtLeast(0.dp))
            Surface(
                modifier = Modifier
                    .size(44.dp)
                    .scale(backScale)
                    .clip(backShape)
                    .clickable(interactionSource = backInteraction, indication = null) {
                        haptics.navSelect()
                        onBack()
                    },
                shape = backShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Speed Test",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(badgeDot)
                    )
                    Text(
                        text = wifi?.let { "${it.ssid} · ${it.band.label}" } ?: "Not connected to Wi-Fi",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            FilledTonalButton(
                onClick = { haptics.tap(); onShareReport() },
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Rounded.Share, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Primary Internet Speed Test Hero Gauge
            item {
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
                        Box(modifier = Modifier.size(218.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(158.dp)
                                    .scale(if (speed.running) pulseScale else 1f)
                                    .rotate(if (speed.running) spinAngle else 0f)
                                    .clip(MaterialShapes.Cookie9Sided.toShape())
                                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.58f))
                            )
                            CircularWavyProgressIndicator(
                                progress = { if (speed.running || speed.progress > 0f) animProgress else 0f },
                                modifier = Modifier.size(208.dp),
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
                            animationSpec = androidx.compose.animation.core.spring(
                                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                                stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                            ),
                            label = "ctaCorner"
                        )
                        val ctaColor by animateColorAsState(
                            targetValue = if (speed.running) waveColors.bad else MaterialTheme.colorScheme.primary,
                            animationSpec = motion.fastEffectsSpec(),
                            label = "ctaColor"
                        )
                        Button(
                            onClick = { haptics.pulseWave(); onRunSpeedTest() },
                            interactionSource = ctaInteraction,
                            colors = ButtonDefaults.buttonColors(containerColor = ctaColor),
                            shape = RoundedCornerShape(ctaCorner.coerceAtLeast(0.dp)),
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
                            text = "Opt-in HTTPS test via Cloudflare Edge · includes loaded latency",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // 2x2 Speed Metrics
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SpeedMetricCard("Download", NetworkFormatters.formatMbps(displayDown), Icons.Rounded.ArrowDownward, waveColors.chartDownload, Modifier.weight(1f))
                    SpeedMetricCard("Upload", NetworkFormatters.formatMbps(displayUp), Icons.Rounded.ArrowUpward, waveColors.chartUpload, Modifier.weight(1f))
                }
            }
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SpeedMetricCard("Ping", "${"%.1f".format(displayPing)} ms", Icons.Rounded.Timer, waveColors.chartLatency, Modifier.weight(1f))
                    SpeedMetricCard("Jitter", "${"%.1f".format(displayJitter)} ms", Icons.Rounded.GraphicEq, MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
            }

            // Bufferbloat Card
            if (displayLoaded != null && displayGrade != null) {
                item {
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
                        else -> "High bufferbloat — consider router SQM/QoS"
                    }
                    ExpressiveCard(
                        containerColor = gradeColor.copy(alpha = 0.12f),
                        borderColor = gradeColor.copy(alpha = 0.35f),
                        cornerRadius = 24.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(52.dp)
                                    .clip(MaterialShapes.Sunny.toShape())
                                    .background(gradeColor.copy(alpha = 0.22f)),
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
            }

            // 2. Other Speed Tests
            item {
                SectionHeader("Other Speed Tests", "Local Wi-Fi, DNS speed race & quick ping")
            }

            // Local Wi-Fi LAN Test
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Lan, null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("Local Wi-Fi Speed Test", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Zero internet — tests straight to your router or iPerf server", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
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
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(NetworkFormatters.formatMbps(local.mbps), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text("${local.status} · ${local.bytesTransferred / 1024} KB", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f))
                                }
                            }
                        }
                        local.error?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = waveColors.warn)
                        }
                        FilledTonalButton(
                            onClick = {
                                haptics.pulseWave()
                                onRunLocalThroughput(lanHost, lanPort.toIntOrNull() ?: 5201, useGatewayHttp)
                            },
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(if (local.running) Icons.Rounded.Stop else Icons.Rounded.Lan, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (local.running) "Stop Local Test" else "Run Local Wi-Fi Test", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // DNS Speed Race
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Dns, null, tint = MaterialTheme.colorScheme.secondary)
                            Column {
                                Text("DNS Speed Test", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Compares Current DNS, Cloudflare, Google & Quad9", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        if (state.dnsBenchmarkRunning) {
                            LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        if (state.dnsBenchmarks.isNotEmpty()) {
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
                                                if (isFastest) {
                                                    Surface(shape = CircleShape, color = waveColors.goodContainer) {
                                                        Text("Fastest", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = waveColors.onGoodContainer, modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp))
                                                    }
                                                }
                                            }
                                            Text(entry.latencyMs?.let { "$it ms" } ?: (entry.error ?: "Timeout"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = tint)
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
                        OutlinedButton(
                            onClick = { haptics.pulseWave(); onRunDnsBenchmark() },
                            enabled = !state.dnsBenchmarkRunning,
                            shape = CircleShape,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.Speed, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (state.dnsBenchmarkRunning) "Comparing DNS…" else "Compare DNS Speeds")
                        }
                    }
                }
            }

            // Quick Ping Stability Check
            item {
                val valid = state.pingSamples.mapNotNull { it.rttMs }
                val avg = if (valid.isNotEmpty()) valid.average().toFloat() else 0f
                val jitter = if (valid.size > 1) valid.zipWithNext { a, b -> abs(a - b) }.average().toFloat() else 0f
                val loss = if (state.pingSamples.isNotEmpty()) ((state.pingSamples.size - valid.size).toFloat() / state.pingSamples.size) * 100f else 0f

                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.NetworkPing, null, tint = waveColors.chartLatency)
                                Column {
                                    Text("Quick Ping Test", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Live latency check to ${state.pingTarget.ifBlank { gateway }}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            FilledTonalButton(
                                onClick = { haptics.toggle(!state.pingRunning); onTogglePing() },
                                shape = CircleShape
                            ) {
                                Icon(if (state.pingRunning) Icons.Rounded.Stop else Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (state.pingRunning) "Stop" else "Start")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(gateway to "Router", "1.1.1.1" to "1.1.1.1", "8.8.8.8" to "8.8.8.8").forEach { (host, label) ->
                                FilterChip(
                                    selected = state.pingTarget == host,
                                    onClick = { haptics.tap(); onPingTargetChange(host) },
                                    label = { Text(label) },
                                    shape = CircleShape
                                )
                            }
                        }
                        if (state.pingSamples.isNotEmpty()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                MiniStat("Average", "${"%.1f".format(avg)} ms", MaterialTheme.colorScheme.primary)
                                MiniStat("Jitter", "${"%.1f".format(jitter)} ms", waveColors.chartLatency)
                                MiniStat("Dropped", "${"%.1f".format(loss)}%", if (loss > 0f) waveColors.bad else waveColors.good)
                            }
                        }
                    }
                }
            }

            // Recent Speed Tests
            if (state.preferences.speedHistory.isNotEmpty()) {
                item {
                    SectionHeader("Recent Speed Tests")
                }
                item {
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

            // 3. Connection Details
            item {
                SectionHeader("Connection Details", "Live link, IP, DNS, and privacy information")
            }
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    if (wifi == null) {
                        Text(
                            "Connect to a Wi-Fi network to view live signal, channel, link speed, and IP details.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        val signalWord = when {
                            wifi.rssiDbm >= -60 -> "Strong"
                            wifi.rssiDbm >= -72 -> "Good"
                            else -> "Weak"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ConnDetailRow("Wi-Fi Name", wifi.ssid)
                            ConnDetailRow("Signal Strength", "${wifi.rssiDbm} dBm (${wifi.signalBars}/4 bars · $signalWord)")
                            ConnDetailRow("Band & Channel", "${wifi.band.label} · Channel ${wifi.channel} (${wifi.channelWidthMhz} MHz)")
                            ConnDetailRow("Wi-Fi Standard", wifi.wifiStandard)
                            ConnDetailRow("Link Speed", "Down ${wifi.rxSpeedMbps} · Up ${wifi.txSpeedMbps} Mbps")
                            if (wifi.maxRxSpeedMbps != null || wifi.maxTxSpeedMbps != null) {
                                ConnDetailRow("Max Link Speed", "Down ${wifi.maxRxSpeedMbps ?: wifi.rxSpeedMbps} · Up ${wifi.maxTxSpeedMbps ?: wifi.txSpeedMbps} Mbps")
                            }
                            ConnDetailRow("Security", wifi.security)
                            ConnDetailRow("Private DNS", if (wifi.isPrivateDnsActive) wifi.privateDnsServer ?: "On (Automatic)" else "Off")
                            ConnDetailRow("VPN Active", if (wifi.isVpnActive) "Yes" else "No")
                            wifi.mtu?.let { ConnDetailRow("Link MTU", "$it bytes") }
                            ConnDetailRow("Phone IP", "${wifi.localIp}/${wifi.prefixLength}")
                            ConnDetailRow("Router IP", wifi.gatewayIp)
                            ConnDetailRow("DNS Servers", wifi.dnsServers.ifEmpty { listOf("—") }.joinToString(", "))
                            wifi.httpProxyHost?.let { ConnDetailRow("HTTP Proxy", it) }
                            if (wifi.mloLinks.isNotEmpty()) {
                                ConnDetailRow(
                                    "Wi-Fi 7 MLO",
                                    wifi.mloLinks.joinToString("\n") { "${it.bandLabel} · Ch ${it.channel} · ${it.rssiDbm} dBm (${it.stateLabel})" }
                                )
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

@Composable
private fun MiniStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ConnDetailRow(label: String, value: String) {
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
