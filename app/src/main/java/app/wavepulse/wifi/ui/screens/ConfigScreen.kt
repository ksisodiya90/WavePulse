package app.wavepulse.wifi.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.HapticIntensity
import app.wavepulse.wifi.model.ParentalSchedule
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import java.util.UUID
import kotlin.math.roundToInt

@Composable
fun ConfigScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onApplyWifiConfig: (RouterWifiConfig) -> Unit,
    onRebootRouter: () -> Unit,
    onSaveRouterProfile: (RouterProfile) -> Unit,
    onShareGuestQr: (ssid: String, password: String) -> Unit,
    onToggleSchedule: (ParentalSchedule) -> Unit,
    onAddSchedule: (ParentalSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHapticIntensityChange: (HapticIntensity) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current

    var draftConfig by remember { mutableStateOf(state.routerConfig) }
    var draftProfile by remember { mutableStateOf(state.preferences.routerProfile) }
    var showPassword by remember { mutableStateOf(false) }
    var showGuestPassword by remember { mutableStateOf(false) }
    var showRebootDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var txPowerDetent by remember { mutableIntStateOf(draftConfig.txPowerPercent / 10) }
    var guestLimitDetent by remember { mutableIntStateOf(draftConfig.guestLimitMbps / 5) }

    LaunchedEffect(state.routerConfig) { draftConfig = state.routerConfig }
    LaunchedEffect(state.preferences.routerProfile) { draftProfile = state.preferences.routerProfile }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Router Backend Adapter
        item {
            SectionHeader("Router Control Bridge", "Choose Demo Simulator or real router API")
            Spacer(Modifier.height(6.dp))
            ExpressiveCard(cornerRadius = 28.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RouterAdapterMode.entries.forEach { mode ->
                        FilterChip(
                            selected = draftProfile.mode == mode,
                            onClick = {
                                haptics.navSelect()
                                draftProfile = draftProfile.copy(mode = mode)
                            },
                            label = { Text(mode.label) },
                            shape = CircleShape
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (draftProfile.mode) {
                    RouterAdapterMode.NONE -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Reading live Wi-Fi telemetry directly from Android. Stock Android restricts blocking/throttling other devices or changing router settings unless you connect OpenWrt, a Custom REST API, or open your router's admin web page.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val gw = state.wifiInfo?.gatewayIp
                            if (!gw.isNullOrBlank() && app.wavepulse.wifi.domain.NetworkFormatters.isValidIpv4(gw)) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("http://$gw")))
                                        }
                                    },
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Open Router Admin ($gw)")
                                }
                            }
                        }
                    }
                    RouterAdapterMode.OPENWRT -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draftProfile.host,
                                onValueChange = { draftProfile = draftProfile.copy(host = it) },
                                label = { Text("Router IP / Host") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftProfile.username,
                                onValueChange = { draftProfile = draftProfile.copy(username = it) },
                                label = { Text("Username") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftProfile.apiToken,
                                onValueChange = { draftProfile = draftProfile.copy(apiToken = it) },
                                label = { Text("LuCI / ubus password") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    RouterAdapterMode.CUSTOM_REST -> {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = draftProfile.customBaseUrl,
                                onValueChange = { draftProfile = draftProfile.copy(customBaseUrl = it) },
                                label = { Text("REST Base URL") },
                                placeholder = { Text("http://192.168.1.1:8080/api") },
                                supportingText = {
                                    val url = draftProfile.customBaseUrl.trim()
                                    if (url.startsWith("http://", true) && !NetworkFormatters.isPrivateLanHost(url)) {
                                        Text("Use https:// outside private LAN — cleartext HTTP is blocked", color = waveColors.bad)
                                    }
                                },
                                isError = draftProfile.customBaseUrl.trim().let {
                                    it.isNotEmpty() && (!NetworkFormatters.isSafeHttpUrl(it) ||
                                        (it.startsWith("http://", true) && !NetworkFormatters.isPrivateLanHost(it)))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftProfile.apiToken,
                                onValueChange = { draftProfile = draftProfile.copy(apiToken = it) },
                                label = { Text("Bearer Token (optional)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.routerStatusMessage ?: if (state.routerConnected) "Connected" else "Offline",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.routerConnected) waveColors.good else waveColors.warn,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            haptics.success()
                            onSaveRouterProfile(draftProfile)
                        },
                        shape = CircleShape
                    ) {
                        Icon(Icons.Rounded.Router, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Apply")
                    }
                }
            }
        }

        // 2. Connected Wi-Fi Settings
        item {
            SectionHeader("Connected Wi-Fi Settings", "SSID, radio channels, width, power & DNS")
            Spacer(Modifier.height(6.dp))
            ExpressiveCard(cornerRadius = 28.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftConfig.ssid,
                        onValueChange = { draftConfig = draftConfig.copy(ssid = it) },
                        label = { Text("Network Name (SSID)") },
                        leadingIcon = { Icon(Icons.Rounded.Wifi, null) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftConfig.password,
                        onValueChange = { draftConfig = draftConfig.copy(password = it) },
                        label = { Text("Wi-Fi Password") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { haptics.tap(); showPassword = !showPassword }) {
                                Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Security Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("WPA3-SAE / WPA2", "WPA3-SAE", "WPA2-PSK", "Open").forEach { sec ->
                            FilterChip(
                                selected = draftConfig.security == sec,
                                onClick = { haptics.tap(); draftConfig = draftConfig.copy(security = sec) },
                                label = { Text(sec) },
                                shape = CircleShape
                            )
                        }
                    }

                    Text("5 GHz Channel & Width", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(36, 40, 44, 48, 149, 157).forEach { ch ->
                            FilterChip(
                                selected = draftConfig.channel5 == ch,
                                onClick = { haptics.sliderDetent(); draftConfig = draftConfig.copy(channel5 = ch) },
                                label = { Text("Ch $ch") },
                                shape = CircleShape
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(20, 40, 80, 160).forEach { w ->
                            FilterChip(
                                selected = draftConfig.channelWidth5Mhz == w,
                                onClick = { haptics.sliderDetent(); draftConfig = draftConfig.copy(channelWidth5Mhz = w) },
                                label = { Text("${w} MHz") },
                                shape = CircleShape
                            )
                        }
                    }

                    Text("2.4 GHz Channel", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 6, 11).forEach { ch ->
                            FilterChip(
                                selected = draftConfig.channel24 == ch,
                                onClick = { haptics.sliderDetent(); draftConfig = draftConfig.copy(channel24 = ch) },
                                label = { Text("Channel $ch") },
                                shape = CircleShape
                            )
                        }
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Transmit Power", style = MaterialTheme.typography.labelLarge)
                        Text("${draftConfig.txPowerPercent}%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = draftConfig.txPowerPercent.toFloat(),
                        onValueChange = {
                            val pct = it.roundToInt()
                            draftConfig = draftConfig.copy(txPowerPercent = pct)
                            if (pct / 10 != txPowerDetent) {
                                txPowerDetent = pct / 10
                                haptics.sliderDetent()
                            }
                        },
                        valueRange = 25f..100f
                    )

                    Text("DNS Presets", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        listOf(
                            Triple("Cloudflare", "1.1.1.1", "1.0.0.1"),
                            Triple("Google", "8.8.8.8", "8.8.4.4"),
                            Triple("Quad9", "9.9.9.9", "149.112.112.112")
                        ).forEach { (name, p, s) ->
                            FilterChip(
                                selected = draftConfig.dnsPrimary == p,
                                onClick = {
                                    haptics.tap()
                                    draftConfig = draftConfig.copy(dnsPrimary = p, dnsSecondary = s)
                                },
                                label = { Text("$name ($p)") },
                                shape = CircleShape
                            )
                        }
                    }

                    SwitchRow("Band Steering (Smart 2.4/5 GHz)", draftConfig.bandSteering) {
                        haptics.toggle(it)
                        draftConfig = draftConfig.copy(bandSteering = it)
                    }
                    SwitchRow("Hide SSID Broadcast", draftConfig.hiddenSsid) {
                        haptics.toggle(it)
                        draftConfig = draftConfig.copy(hiddenSsid = it)
                    }
                    SwitchRow("WMM QoS Prioritization", draftConfig.wmmEnabled) {
                        haptics.toggle(it)
                        draftConfig = draftConfig.copy(wmmEnabled = it)
                    }
                    SwitchRow("UPnP Port Forwarding", draftConfig.upnpEnabled) {
                        haptics.toggle(it)
                        draftConfig = draftConfig.copy(upnpEnabled = it)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                haptics.success()
                                onApplyWifiConfig(draftConfig)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text("Save Wi-Fi Config")
                        }
                        OutlinedButton(
                            onClick = { haptics.blockOrAlert(); showRebootDialog = true },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.RestartAlt, null, tint = waveColors.bad, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        // 3. Guest Wi-Fi Card
        item {
            SectionHeader("Guest Network", "Isolated bandwidth-capped Wi-Fi for visitors")
            Spacer(Modifier.height(6.dp))
            ExpressiveCard(cornerRadius = 28.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SwitchRow("Enable Guest Wi-Fi", draftConfig.guestEnabled) {
                        haptics.toggle(it)
                        draftConfig = draftConfig.copy(guestEnabled = it)
                        onApplyWifiConfig(draftConfig)
                    }
                    OutlinedTextField(
                        value = draftConfig.guestSsid,
                        onValueChange = { draftConfig = draftConfig.copy(guestSsid = it) },
                        label = { Text("Guest SSID") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = draftConfig.guestPassword,
                        onValueChange = { draftConfig = draftConfig.copy(guestPassword = it) },
                        label = { Text("Guest Password") },
                        singleLine = true,
                        visualTransformation = if (showGuestPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { haptics.tap(); showGuestPassword = !showGuestPassword }) {
                                Icon(if (showGuestPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SwitchRow("Isolate from main LAN devices", draftConfig.guestIsolated) {
                        haptics.toggle(it)
                        draftConfig = draftConfig.copy(guestIsolated = it)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Guest Speed Limit", style = MaterialTheme.typography.bodySmall)
                        Text("${draftConfig.guestLimitMbps} Mbps", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Slider(
                        value = draftConfig.guestLimitMbps.toFloat(),
                        onValueChange = {
                            val mbps = it.roundToInt()
                            draftConfig = draftConfig.copy(guestLimitMbps = mbps)
                            if (mbps / 5 != guestLimitDetent) {
                                guestLimitDetent = mbps / 5
                                haptics.sliderDetent()
                            }
                        },
                        valueRange = 5f..100f
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        FilledTonalButton(
                            onClick = { haptics.success(); onApplyWifiConfig(draftConfig) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) { Text("Save Guest") }
                        OutlinedButton(
                            onClick = {
                                haptics.tap()
                                onShareGuestQr(draftConfig.guestSsid, draftConfig.guestPassword)
                            },
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("QR")
                        }
                    }
                }
            }
        }

        // 4. Parental Pause Schedules
        item {
            SectionHeader(
                title = "Parental Schedules",
                subtitle = "Automated nightly pause windows",
                trailing = {
                    FilledTonalButton(
                        onClick = { haptics.tap(); showScheduleDialog = true },
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add")
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.preferences.schedules.forEach { sched ->
                    ExpressiveCard(cornerRadius = 22.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text(sched.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${NetworkFormatters.formatScheduleTime(sched.startHour, sched.startMinute)} – ${NetworkFormatters.formatScheduleTime(sched.endHour, sched.endMinute)} · ${sched.deviceMacs.size} device(s)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = sched.enabled,
                                onCheckedChange = {
                                    haptics.toggle(it)
                                    onToggleSchedule(sched)
                                }
                            )
                            IconButton(onClick = { haptics.blockOrAlert(); onDeleteSchedule(sched.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, "Delete schedule", tint = waveColors.bad)
                            }
                        }
                    }
                }
            }
        }

        // 5. Android System Shortcuts
        item {
            SectionHeader("System Shortcuts", "Jump straight to Android Wi-Fi settings")
            Spacer(Modifier.height(6.dp))
            ExpressiveCard(cornerRadius = 24.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            haptics.tap()
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
                        },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wi-Fi")
                    }
                    OutlinedButton(
                        onClick = {
                            haptics.tap()
                            runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                        },
                        modifier = Modifier.weight(1f),
                        shape = CircleShape
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Network")
                    }
                }
            }
        }

        // 6. Theme & Haptic Experience
        item {
            SectionHeader("Appearance & Haptics", "Material 3 Expressive look and feel")
            Spacer(Modifier.height(6.dp))
            ExpressiveCard(cornerRadius = 28.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = state.preferences.themeMode == mode,
                                onClick = { haptics.navSelect(); onThemeModeChange(mode) },
                                label = { Text(mode.label) },
                                shape = CircleShape
                            )
                        }
                    }
                    SwitchRow("Dynamic Color (Material You)", state.preferences.dynamicColor) {
                        haptics.toggle(it)
                        onDynamicColorChange(it)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Vibration, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Haptic Intensity", style = MaterialTheme.typography.titleSmall)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HapticIntensity.entries.forEach { level ->
                            FilterChip(
                                selected = state.preferences.hapticIntensity == level,
                                onClick = {
                                    onHapticIntensityChange(level)
                                    if (level != HapticIntensity.OFF) haptics.success()
                                },
                                label = { Text(level.label) },
                                shape = CircleShape
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { haptics.pulseWave() },
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Test Expressive Haptic Pulse")
                    }
                }
            }
        }
    }

    if (showRebootDialog) {
        AlertDialog(
            onDismissRequest = { showRebootDialog = false },
            title = { Text("Reboot Router?") },
            text = { Text("Connected devices will temporarily lose Wi-Fi while the router restarts.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = waveColors.bad),
                    onClick = {
                        showRebootDialog = false
                        haptics.blockOrAlert()
                        onRebootRouter()
                    }
                ) { Text("Reboot") }
            },
            dismissButton = {
                TextButton(onClick = { showRebootDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showScheduleDialog) {
        AddScheduleDialog(
            onDismiss = { showScheduleDialog = false },
            onSave = { sched ->
                haptics.success()
                onAddSchedule(sched)
                showScheduleDialog = false
            }
        )
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AddScheduleDialog(
    onDismiss: () -> Unit,
    onSave: (ParentalSchedule) -> Unit
) {
    var label by remember { mutableStateOf("Study Hours") }
    var startHour by remember { mutableFloatStateOf(16f) }
    var endHour by remember { mutableFloatStateOf(19f) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Pause Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Text("Start Hour: ${NetworkFormatters.formatScheduleTime(startHour.roundToInt(), 0)}")
                Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f)
                Text("End Hour: ${NetworkFormatters.formatScheduleTime(endHour.roundToInt(), 0)}")
                Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    ParentalSchedule(
                        id = "sched-${UUID.randomUUID().toString().take(8)}",
                        label = label.ifBlank { "Pause Window" },
                        deviceMacs = listOf("70:9E:29:AA:41:08"),
                        startHour = startHour.roundToInt(),
                        startMinute = 0,
                        endHour = endHour.roundToInt(),
                        endMinute = 0,
                        enabled = true
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
