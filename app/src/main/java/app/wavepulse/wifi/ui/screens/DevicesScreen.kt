package app.wavepulse.wifi.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import kotlin.math.roundToInt

private enum class DeviceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    LIMITED("Limited"),
    PAUSED("Paused"),
    BLOCKED("Blocked"),
    GUEST("Guest")
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DevicesScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onScanLan: () -> Unit,
    onAddDevice: (name: String, mac: String, category: DeviceCategory, isGuest: Boolean) -> Unit,
    onRemoveDevice: (NetworkDevice) -> Unit,
    onToggleBlocked: (NetworkDevice) -> Unit,
    onSetBandwidthLimit: (NetworkDevice, Int?, Int?) -> Unit,
    onPauseDevice: (NetworkDevice, Int?) -> Unit,
    onRenameDevice: (NetworkDevice, String) -> Unit,
    onWakeDevice: (NetworkDevice) -> Unit,
    onPortScanDevice: (String) -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeviceFilter.ALL) }
    var sortByTraffic by remember { mutableStateOf(true) }
    var selectedDevice by remember { mutableStateOf<NetworkDevice?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.devices, search, filter, sortByTraffic) {
        state.devices
            .filter { d ->
                val matchesSearch = search.isBlank() ||
                    d.displayName.contains(search, true) ||
                    d.ip.contains(search, true) ||
                    d.mac.contains(search, true) ||
                    d.vendor.contains(search, true)
                val matchesFilter = when (filter) {
                    DeviceFilter.ALL -> true
                    DeviceFilter.ONLINE -> d.isOnline && !d.isBlocked && !d.isPaused
                    DeviceFilter.LIMITED -> d.hasSpeedLimit
                    DeviceFilter.PAUSED -> d.isPaused
                    DeviceFilter.BLOCKED -> d.isBlocked
                    DeviceFilter.GUEST -> d.isGuest
                }
                matchesSearch && matchesFilter
            }
            .let { list ->
                if (sortByTraffic) {
                    list.sortedWith(compareByDescending<NetworkDevice> { it.isCurrentDevice }.thenByDescending { it.downloadMbpsNow + it.uploadMbpsNow })
                } else {
                    list.sortedWith(compareByDescending<NetworkDevice> { it.isCurrentDevice }.thenBy { it.displayName.lowercase() })
                }
            }
    }

    val liveSelected = selectedDevice?.let { sel ->
        state.devices.firstOrNull { it.mac.equals(sel.mac, true) } ?: sel
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Expressive HorizontalFloatingToolbar action strip
        item {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                HorizontalFloatingToolbar(
                    expanded = true,
                    colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
                    shape = CircleShape
                ) {
                    FilledTonalButton(
                        onClick = {
                            haptics.pulseWave()
                            onScanLan()
                        },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("LAN Scan")
                    }
                    Spacer(Modifier.width(6.dp))
                    Button(
                        onClick = {
                            haptics.tap()
                            showAddDialog = true
                        },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add")
                    }
                    Spacer(Modifier.width(6.dp))
                    TextButton(
                        onClick = {
                            haptics.toggle(!sortByTraffic)
                            sortByTraffic = !sortByTraffic
                        },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.FilterList, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (sortByTraffic) "Traffic" else "A–Z")
                    }
                }
            }
        }

        if (state.isScanning && state.scanProgressLabel.isNotBlank()) {
            item {
                ExpressiveCard(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    cornerRadius = 22.dp
                ) {
                    Text(state.scanProgressLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.height(8.dp))
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Summary counters
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SummaryBadge("Total", "${state.devices.size}", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                SummaryBadge("Limited", "${state.devices.count { it.hasSpeedLimit }}", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                SummaryBadge("Paused", "${state.devices.count { it.isPaused }}", waveColors.warnContainer, Modifier.weight(1f))
                SummaryBadge("Blocked", "${state.devices.count { it.isBlocked }}", waveColors.badContainer, Modifier.weight(1f))
            }
        }

        // Search input
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name, IP, MAC, vendor…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DeviceFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = {
                            haptics.navSelect()
                            filter = f
                        },
                        label = { Text(f.label) },
                        shape = CircleShape
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.DevicesOther, null, modifier = Modifier.size(36.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        Text("No matching devices", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Tap LAN Scan to probe your local subnet or Add to whitelist a MAC address.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.id + it.mac }) { device ->
                DeviceRowCard(
                    device = device,
                    onClick = { selectedDevice = device },
                    onToggleBlock = {
                        haptics.blockOrAlert()
                        onToggleBlocked(device)
                    }
                )
            }
        }
    }

    if (liveSelected != null) {
        DeviceControlSheet(
            device = liveSelected,
            onDismiss = { selectedDevice = null },
            onToggleBlocked = {
                haptics.blockOrAlert()
                onToggleBlocked(liveSelected)
            },
            onRemove = {
                haptics.blockOrAlert()
                onRemoveDevice(liveSelected)
                selectedDevice = null
            },
            onSaveLimits = { down, up ->
                haptics.success()
                onSetBandwidthLimit(liveSelected, down, up)
            },
            onPause = { mins ->
                haptics.toggle(mins != null)
                onPauseDevice(liveSelected, mins)
            },
            onRename = { nick ->
                haptics.success()
                onRenameDevice(liveSelected, nick)
            },
            onWake = {
                haptics.pulseWave()
                onWakeDevice(liveSelected)
            },
            onPortScan = {
                haptics.tap()
                selectedDevice = null
                onPortScanDevice(liveSelected.ip)
            }
        )
    }

    if (showAddDialog) {
        AddDeviceDialog(
            onDismiss = { showAddDialog = false },
            onConfirm = { name, mac, category, guest ->
                haptics.success()
                onAddDevice(name, mac, category, guest)
                showAddDialog = false
            }
        )
    }
}

@Composable
private fun SummaryBadge(label: String, count: String, container: Color, modifier: Modifier = Modifier) {
    Surface(modifier = modifier, shape = RoundedCornerShape(18.dp), color = container) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(count, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceRowCard(
    device: NetworkDevice,
    onClick: () -> Unit,
    onToggleBlock: () -> Unit
) {
    val waveColors = LocalWaveColors.current
    val avatarShape = when (device.category) {
        DeviceCategory.PHONE -> MaterialShapes.Cookie9Sided.toShape()
        DeviceCategory.LAPTOP -> MaterialShapes.Gem.toShape()
        DeviceCategory.TV_MEDIA -> MaterialShapes.Pill.toShape()
        DeviceCategory.GAMING -> MaterialShapes.ClamShell.toShape()
        DeviceCategory.SERVER -> MaterialShapes.Diamond.toShape()
        else -> MaterialShapes.Sunny.toShape()
    }
    val icon = categoryIcon(device.category)
    val avatarBg = when {
        device.isBlocked -> waveColors.badContainer
        device.isPaused -> waveColors.warnContainer
        device.isCurrentDevice -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val avatarTint = when {
        device.isBlocked -> waveColors.bad
        device.isPaused -> waveColors.warn
        device.isCurrentDevice -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ExpressiveCard(
        containerColor = if (device.isBlocked) waveColors.badContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerLow,
        cornerRadius = 24.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(avatarShape)
                    .background(avatarBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = avatarTint, modifier = Modifier.size(22.dp))
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = device.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (device.isCurrentDevice) {
                        StatusChip("THIS", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    } else if (device.isDiscoveredLive) {
                        StatusChip("LAN", waveColors.goodContainer, waveColors.onGoodContainer)
                    }
                    if (device.isGuest) {
                        StatusChip("GUEST", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                }
                Text(
                    text = buildString {
                        append(device.ip)
                        if (device.vendor.isNotBlank()) append(" · ${device.vendor}")
                        device.band?.let { append(" · ${it.label}") }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (device.discoveredVia.isNotBlank()) {
                        StatusChip(device.discoveredVia, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (device.downloadMbpsNow > 0f || device.uploadMbpsNow > 0f) {
                        Text(
                            text = "↓ ${NetworkFormatters.formatMbps(device.downloadMbpsNow)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = waveColors.chartDownload,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "↑ ${NetworkFormatters.formatMbps(device.uploadMbpsNow)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = waveColors.chartUpload,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    if (device.hasSpeedLimit) {
                        StatusChip(
                            "CAP ${device.downloadLimitMbps ?: "∞"}/${device.uploadLimitMbps ?: "∞"}",
                            MaterialTheme.colorScheme.secondaryContainer,
                            MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    if (device.isPaused) {
                        StatusChip(
                            NetworkFormatters.formatRemainingTime(device.pausedUntilEpochMs).ifEmpty { "PAUSED" },
                            waveColors.warnContainer,
                            waveColors.warn
                        )
                    }
                    if (device.isBlocked) {
                        StatusChip("BLOCKED", waveColors.badContainer, waveColors.bad)
                    }
                }
            }

            if (!device.isCurrentDevice) {
                Switch(
                    checked = !device.isBlocked,
                    onCheckedChange = { onToggleBlock() }
                )
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, bg: Color, fg: Color) {
    Surface(shape = CircleShape, color = bg) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceControlSheet(
    device: NetworkDevice,
    onDismiss: () -> Unit,
    onToggleBlocked: () -> Unit,
    onRemove: () -> Unit,
    onSaveLimits: (downMbps: Int?, upMbps: Int?) -> Unit,
    onPause: (minutes: Int?) -> Unit,
    onRename: (String) -> Unit,
    onWake: () -> Unit,
    onPortScan: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current

    var downSlider by remember(device.mac) { mutableFloatStateOf((device.downloadLimitMbps ?: 200).toFloat()) }
    var upSlider by remember(device.mac) { mutableFloatStateOf((device.uploadLimitMbps ?: 100).toFloat()) }
    var downUnlimited by remember(device.mac) { mutableStateOf(device.downloadLimitMbps == null) }
    var upUnlimited by remember(device.mac) { mutableStateOf(device.uploadLimitMbps == null) }
    var lastDownDetent by remember { mutableIntStateOf(-1) }
    var lastUpDetent by remember { mutableIntStateOf(-1) }
    var nickname by remember(device.mac) { mutableStateOf(device.customNickname ?: device.name) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(categoryIcon(device.category), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(device.displayName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${device.ip} · ${device.mac.ifBlank { "MAC hidden by Android" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                device.signalDbm?.let { rssi ->
                    StatusChip(
                        "$rssi dBm",
                        MaterialTheme.colorScheme.surfaceContainerHighest,
                        MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // Per-device speed limit controls
            ExpressiveCard(containerColor = MaterialTheme.colorScheme.surfaceContainer, cornerRadius = 24.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("Speed Limit (QoS)", style = MaterialTheme.typography.titleSmall)
                    }
                    Text(
                        "Today: ${NetworkFormatters.formatDataMb(device.totalTodayMb)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))

                // Download limit
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Download Cap", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (downUnlimited) "Unlimited" else "${downSlider.roundToInt()} Mbps",
                        style = MaterialTheme.typography.labelLarge,
                        color = waveColors.chartDownload
                    )
                }
                Slider(
                    value = downSlider,
                    onValueChange = {
                        downUnlimited = false
                        downSlider = it
                        val bucket = (it / 10f).roundToInt()
                        if (bucket != lastDownDetent) {
                            lastDownDetent = bucket
                            haptics.sliderDetent()
                        }
                    },
                    valueRange = 1f..200f
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    FilterChip(
                        selected = downUnlimited,
                        onClick = { haptics.tap(); downUnlimited = true },
                        label = { Text("Unlimited") },
                        shape = CircleShape
                    )
                    listOf(5, 15, 25, 50, 100).forEach { preset ->
                        FilterChip(
                            selected = !downUnlimited && downSlider.roundToInt() == preset,
                            onClick = {
                                haptics.sliderDetent()
                                downUnlimited = false
                                downSlider = preset.toFloat()
                            },
                            label = { Text("$preset") },
                            shape = CircleShape
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Upload limit
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Upload Cap", style = MaterialTheme.typography.bodySmall)
                    Text(
                        if (upUnlimited) "Unlimited" else "${upSlider.roundToInt()} Mbps",
                        style = MaterialTheme.typography.labelLarge,
                        color = waveColors.chartUpload
                    )
                }
                Slider(
                    value = upSlider,
                    onValueChange = {
                        upUnlimited = false
                        upSlider = it
                        val bucket = (it / 5f).roundToInt()
                        if (bucket != lastUpDetent) {
                            lastUpDetent = bucket
                            haptics.sliderDetent()
                        }
                    },
                    valueRange = 1f..100f
                )

                Button(
                    onClick = {
                        onSaveLimits(
                            if (downUnlimited) null else downSlider.roundToInt(),
                            if (upUnlimited) null else upSlider.roundToInt()
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Apply Speed Limits")
                }
            }

            // Focus / Parental pause chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.PauseCircle, null, tint = waveColors.warn, modifier = Modifier.size(18.dp))
                listOf(15 to "15m", 30 to "30m", 60 to "1h", 120 to "2h").forEach { (mins, lbl) ->
                    FilledTonalButton(
                        onClick = { onPause(mins) },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text("Pause $lbl") }
                }
                if (device.isPaused) {
                    OutlinedButton(onClick = { onPause(null) }, shape = CircleShape) { Text("Resume") }
                }
            }

            // Rename row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it },
                    label = { Text("Custom nickname") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = { onRename(nickname) },
                    shape = RoundedCornerShape(16.dp)
                ) { Text("Save") }
            }

            // Utility action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onWake,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Wake")
                }
                OutlinedButton(
                    onClick = onPortScan,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ports")
                }
            }

            if (!device.isCurrentDevice) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onToggleBlocked,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (device.isBlocked) waveColors.good else waveColors.bad
                        ),
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.Block, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (device.isBlocked) "Unblock" else "Block Access")
                    }
                    OutlinedButton(
                        onClick = onRemove,
                        shape = RoundedCornerShape(18.dp)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, null, tint = waveColors.bad)
                        Spacer(Modifier.width(4.dp))
                        Text("Remove", color = waveColors.bad)
                    }
                }
            }
        }
    }
}

@Composable
private fun AddDeviceDialog(
    onDismiss: () -> Unit,
    onConfirm: (name: String, mac: String, category: DeviceCategory, isGuest: Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DeviceCategory.PHONE) }
    var isGuest by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add / Allow Device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device name") },
                    placeholder = { Text("e.g. Office Tablet") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                OutlinedTextField(
                    value = mac,
                    onValueChange = { mac = it },
                    label = { Text("MAC address") },
                    placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DeviceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                            shape = CircleShape
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Assign to Guest tier", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isGuest, onCheckedChange = { isGuest = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(name, mac, category, isGuest) }) {
                Text("Add Device")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun categoryIcon(category: DeviceCategory): ImageVector = when (category) {
    DeviceCategory.PHONE -> Icons.Rounded.Smartphone
    DeviceCategory.LAPTOP -> Icons.Rounded.Laptop
    DeviceCategory.TV_MEDIA -> Icons.Rounded.Tv
    DeviceCategory.GAMING -> Icons.Rounded.SportsEsports
    DeviceCategory.IOT -> Icons.Rounded.Memory
    DeviceCategory.SERVER -> Icons.Rounded.Dns
    DeviceCategory.GUEST -> Icons.Rounded.PersonOutline
    DeviceCategory.UNKNOWN -> Icons.Rounded.DevicesOther
}
