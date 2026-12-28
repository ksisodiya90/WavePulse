package app.wavepulse.wifi.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.ScreenTitleHeader
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import kotlin.math.roundToInt

private enum class DeviceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    TRUSTED("Trusted"),
    UNKNOWN("Unknown"),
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
    onUpdateMeta: (NetworkDevice, String, String, Boolean, DeviceCategory, String, String, String) -> Unit,
    onWakeDevice: (NetworkDevice) -> Unit,
    onPortScanDevice: (String) -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeviceFilter.ALL) }
    var sortByName by remember { mutableStateOf(false) }
    var selectedDevice by remember { mutableStateOf<NetworkDevice?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.devices, search, filter, sortByName) {
        state.devices
            .filter { d ->
                val matchesSearch = search.isBlank() ||
                    d.displayName.contains(search, true) ||
                    d.ip.contains(search, true) ||
                    d.mac.contains(search, true) ||
                    d.vendor.contains(search, true) ||
                    d.osFingerprint.contains(search, true) ||
                    d.notes.contains(search, true)
                val matchesFilter = when (filter) {
                    DeviceFilter.ALL -> true
                    DeviceFilter.ONLINE -> d.isOnline && !d.isBlocked
                    DeviceFilter.TRUSTED -> d.isTrusted
                    DeviceFilter.UNKNOWN -> !d.isTrusted && !d.isCurrentDevice
                    DeviceFilter.BLOCKED -> d.isBlocked
                    DeviceFilter.GUEST -> d.isGuest
                }
                matchesSearch && matchesFilter
            }
            .let { list ->
                if (sortByName) {
                    list.sortedWith(compareByDescending<NetworkDevice> { it.isCurrentDevice }.thenBy { it.displayName.lowercase() })
                } else {
                    list.sortedWith(compareByDescending<NetworkDevice> { it.isCurrentDevice }.thenByDescending { it.isOnline }.thenBy { it.ip })
                }
            }
    }

    val liveSelected = selectedDevice?.let { sel ->
        state.devices.firstOrNull { it.ip == sel.ip && it.ip.isNotBlank() }
            ?: state.devices.firstOrNull { it.mac == sel.mac && it.mac.isNotBlank() }
            ?: sel
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenTitleHeader(
                title = "Devices",
                subtitle = "Everything connected to your Wi-Fi network"
            )
        }

        // Clean inline Add + Sort row (primary Scan Devices FAB stays pinned above the bottom bar)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalButton(
                    onClick = { haptics.tap(); showAddDialog = true },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Device")
                }
                OutlinedButton(
                    onClick = { haptics.toggle(!sortByName); sortByName = !sortByName },
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.SortByAlpha, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (sortByName) "Sort: Name" else "Sort: IP")
                }
            }
        }

        if (state.isScanning && state.scanProgressLabel.isNotBlank()) {
            item {
                ExpressiveCard(containerColor = MaterialTheme.colorScheme.secondaryContainer, cornerRadius = 22.dp) {
                    Text(state.scanProgressLabel, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(Modifier.height(8.dp))
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryBadge("Total", "${state.devices.size}", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                SummaryBadge("Online", "${state.devices.count { it.isOnline }}", waveColors.goodContainer, Modifier.weight(1f))
                SummaryBadge("Trusted", "${state.devices.count { it.isTrusted }}", MaterialTheme.colorScheme.secondaryContainer, Modifier.weight(1f))
                SummaryBadge("Unknown", "${state.devices.count { !it.isTrusted && !it.isCurrentDevice }}", waveColors.warnContainer, Modifier.weight(1f))
            }
        }

        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search name, IP, brand, or notes…") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeviceFilter.entries.forEach { f ->
                    FilterChip(selected = filter == f, onClick = { haptics.navSelect(); filter = f }, label = { Text(f.label) }, shape = CircleShape)
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                ExpressiveCard(cornerRadius = 26.dp) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.DevicesOther, null, modifier = Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("No devices found", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap the Scan Devices button below to search your Wi-Fi network.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(onClick = { haptics.pulseWave(); onScanLan() }, shape = CircleShape) {
                            Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Scan Devices")
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { it.id + it.ip + it.mac }) { device ->
                DeviceRowCard(
                    device = device,
                    routerLinked = state.routerConnected,
                    onClick = { selectedDevice = device },
                    onToggleBlock = { haptics.blockOrAlert(); onToggleBlocked(device) }
                )
            }
        }
    }

    if (liveSelected != null) {
        DeviceControlSheet(
            device = liveSelected,
            routerLinked = state.routerConnected,
            onDismiss = { selectedDevice = null },
            onToggleBlocked = { haptics.blockOrAlert(); onToggleBlocked(liveSelected) },
            onRemove = { haptics.blockOrAlert(); onRemoveDevice(liveSelected); selectedDevice = null },
            onSaveLimits = { down, up -> haptics.success(); onSetBandwidthLimit(liveSelected, down, up) },
            onPause = { mins -> haptics.toggle(mins != null); onPauseDevice(liveSelected, mins) },
            onSaveMeta = { nick, notes, trusted, cat, staticIp, vlan, mac ->
                haptics.success()
                onUpdateMeta(liveSelected, nick, notes, trusted, cat, staticIp, vlan, mac)
            },
            onWake = { haptics.pulseWave(); onWakeDevice(liveSelected) },
            onPortScan = { haptics.tap(); selectedDevice = null; onPortScanDevice(liveSelected.ip) }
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
        Column(modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(count, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeviceRowCard(
    device: NetworkDevice,
    routerLinked: Boolean,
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
    val avatarBg = when {
        device.isBlocked -> waveColors.badContainer
        device.isCurrentDevice -> MaterialTheme.colorScheme.primaryContainer
        !device.isTrusted -> waveColors.warnContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val avatarTint = when {
        device.isBlocked -> waveColors.bad
        device.isCurrentDevice -> MaterialTheme.colorScheme.onPrimaryContainer
        !device.isTrusted -> waveColors.warn
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    ExpressiveCard(
        containerColor = if (device.isBlocked) waveColors.badContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surfaceContainerLow,
        cornerRadius = 24.dp,
        onClick = onClick
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(48.dp).clip(avatarShape).background(avatarBg), contentAlignment = Alignment.Center) {
                Icon(categoryIcon(device.category), null, tint = avatarTint, modifier = Modifier.size(23.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        device.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (device.isTrusted) {
                        Icon(Icons.Rounded.VerifiedUser, "Trusted", tint = waveColors.good, modifier = Modifier.size(16.dp))
                    }
                    if (device.isCurrentDevice) {
                        StatusChip("This Phone", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Text(
                    buildString {
                        append(device.ip.ifBlank { device.mac })
                        if (device.osFingerprint.isNotBlank()) append(" · ${device.osFingerprint}")
                        else if (device.vendor.isNotBlank()) append(" · ${device.vendor}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    if (device.discoveredVia.isNotBlank()) {
                        StatusChip(device.discoveredVia, MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (device.openPorts.isNotEmpty()) {
                        val label = if (device.openPorts.size == 1) "1 Open Port" else "${device.openPorts.size} Open Ports"
                        StatusChip(label, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                    if (device.vlanNote.isNotBlank()) {
                        StatusChip("VLAN ${device.vlanNote}", MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer)
                    }
                    if (device.isBlocked) StatusChip("Blocked", waveColors.badContainer, waveColors.bad)
                    if (!device.isOnline) StatusChip("Offline", MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.outline)
                }
            }
            if (!device.isCurrentDevice && routerLinked) {
                Switch(checked = !device.isBlocked, onCheckedChange = { onToggleBlock() })
            }
        }
    }
}

@Composable
private fun StatusChip(text: String, bg: Color, fg: Color) {
    Surface(shape = CircleShape, color = bg) {
        Text(text, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = fg, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceControlSheet(
    device: NetworkDevice,
    routerLinked: Boolean,
    onDismiss: () -> Unit,
    onToggleBlocked: () -> Unit,
    onRemove: () -> Unit,
    onSaveLimits: (Int?, Int?) -> Unit,
    onPause: (Int?) -> Unit,
    onSaveMeta: (String, String, Boolean, DeviceCategory, String, String, String) -> Unit,
    onWake: () -> Unit,
    onPortScan: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current

    var nickname by remember(device.id) { mutableStateOf(device.customNickname ?: device.name) }
    var notes by remember(device.id) { mutableStateOf(device.notes) }
    var manualMac by remember(device.id) { mutableStateOf(device.mac) }
    var staticIp by remember(device.id) { mutableStateOf(device.staticIpNote) }
    var vlan by remember(device.id) { mutableStateOf(device.vlanNote) }
    var trusted by remember(device.id) { mutableStateOf(device.isTrusted) }
    var category by remember(device.id) { mutableStateOf(device.category) }

    var downSlider by remember(device.id) { mutableFloatStateOf((device.downloadLimitMbps ?: 100).toFloat()) }
    var upSlider by remember(device.id) { mutableFloatStateOf((device.uploadLimitMbps ?: 50).toFloat()) }
    var downUnlimited by remember(device.id) { mutableStateOf(device.downloadLimitMbps == null) }
    var upUnlimited by remember(device.id) { mutableStateOf(device.uploadLimitMbps == null) }
    var lastDetent by remember { mutableIntStateOf(-1) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                    Icon(categoryIcon(category), null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(device.displayName, style = MaterialTheme.typography.titleLarge)
                    Text("${device.ip.ifBlank { "No IP address" }} · ${device.mac.ifBlank { "MAC hidden by Android" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (device.osFingerprint.isNotBlank()) {
                        Text(device.osFingerprint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (device.openPorts.isNotEmpty()) {
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    device.openPorts.forEach { port ->
                        StatusChip("Port $port", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                    }
                }
            }

            // Direct Actions
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (NetworkFormatters.isValidIpv4(device.ip)) {
                    FilledTonalButton(
                        onClick = { haptics.tap(); runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://${device.ip}"))) } },
                        shape = CircleShape
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("Open Web Page")
                    }
                    OutlinedButton(onClick = onPortScan, shape = CircleShape) {
                        Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("Check Ports")
                    }
                    OutlinedButton(
                        onClick = { haptics.tap(); runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("ssh://${device.ip}"))) } },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Terminal, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("SSH")
                    }
                    OutlinedButton(
                        onClick = { haptics.tap(); runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("rtsp://${device.ip}:554"))) } },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Videocam, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("Camera")
                    }
                }
                OutlinedButton(onClick = onWake, shape = CircleShape) {
                    Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp)); Text("Wake Up")
                }
            }

            // Device Details
            ExpressiveCard(containerColor = MaterialTheme.colorScheme.surfaceContainer, cornerRadius = 22.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Device Details", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = nickname, onValueChange = { nickname = it }, label = { Text("Device Name") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = manualMac,
                        onValueChange = { manualMac = it },
                        label = { Text("MAC Address") },
                        placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                        supportingText = { Text("Needed for Wake Up and router controls") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = staticIp, onValueChange = { staticIp = it }, label = { Text("Fixed IP Note") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = vlan, onValueChange = { vlan = it }, label = { Text("VLAN") }, singleLine = true, shape = RoundedCornerShape(14.dp), modifier = Modifier.width(96.dp))
                    }
                    Text("Device Type", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DeviceCategory.entries.forEach { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.label) }, shape = CircleShape)
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Trusted Device", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = trusted, onCheckedChange = { trusted = it })
                    }
                    Button(
                        onClick = { onSaveMeta(nickname, notes, trusted, category, staticIp, vlan, manualMac) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Save Changes") }
                }
            }

            // Internet & Speed Limits
            ExpressiveCard(containerColor = MaterialTheme.colorScheme.surfaceContainer, cornerRadius = 22.dp) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Speed, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Text("Internet & Speed Limits", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
                if (!routerLinked) {
                    Text(
                        "Connect your router in Settings to pause internet, block devices, or set speed limits. Android alone cannot control other devices on Wi-Fi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Download Limit", style = MaterialTheme.typography.bodySmall)
                        Text(if (downUnlimited) "No limit" else "${downSlider.roundToInt()} Mbps", color = waveColors.chartDownload, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(value = downSlider, onValueChange = {
                        downUnlimited = false; downSlider = it
                        val b = (it / 10f).roundToInt(); if (b != lastDetent) { lastDetent = b; haptics.sliderDetent() }
                    }, valueRange = 1f..200f)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Upload Limit", style = MaterialTheme.typography.bodySmall)
                        Text(if (upUnlimited) "No limit" else "${upSlider.roundToInt()} Mbps", color = waveColors.chartUpload, fontWeight = FontWeight.SemiBold)
                    }
                    Slider(value = upSlider, onValueChange = { upUnlimited = false; upSlider = it }, valueRange = 1f..100f)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        Icon(Icons.Rounded.PauseCircle, null, tint = waveColors.warn, modifier = Modifier.size(18.dp).align(Alignment.CenterVertically))
                        listOf(15 to "15 min", 30 to "30 min", 60 to "1 hour").forEach { (m, l) ->
                            FilledTonalButton(onClick = { onPause(m) }, shape = CircleShape) { Text("Pause $l") }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { onSaveLimits(if (downUnlimited) null else downSlider.roundToInt(), if (upUnlimited) null else upSlider.roundToInt()) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp)
                    ) { Text("Save Speed Limits") }
                }
            }

            if (!device.isCurrentDevice) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (routerLinked) {
                        Button(
                            onClick = onToggleBlocked,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = if (device.isBlocked) waveColors.good else waveColors.bad),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Block, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (device.isBlocked) "Unblock" else "Block Device")
                        }
                    }
                    OutlinedButton(onClick = onRemove, shape = RoundedCornerShape(18.dp), modifier = Modifier.weight(1f)) {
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
private fun AddDeviceDialog(onDismiss: () -> Unit, onConfirm: (String, String, DeviceCategory, Boolean) -> Unit) {
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(DeviceCategory.PHONE) }
    var isGuest by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = mac, onValueChange = { mac = it }, label = { Text("MAC Address") }, placeholder = { Text("AA:BB:CC:DD:EE:FF") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DeviceCategory.entries.forEach { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.label) }, shape = CircleShape)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Guest Device", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = isGuest, onCheckedChange = { isGuest = it })
                }
            }
        },
        confirmButton = { Button(onClick = { onConfirm(name, mac, category, isGuest) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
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
