package app.wavepulse.wifi.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wavepulse.wifi.data.JioFiberParser
import app.wavepulse.wifi.domain.ConfigDiffEngine
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.domain.RouterLoginGuide
import app.wavepulse.wifi.model.ConfigAuditEntry
import app.wavepulse.wifi.model.DeviceCategory
import app.wavepulse.wifi.model.NetworkDevice
import app.wavepulse.wifi.model.ParentalSchedule
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterHubSection
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.UiStyle
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.RouterWebPortalDialog
import app.wavepulse.wifi.ui.components.ScreenTitleHeader
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import app.wavepulse.wifi.ui.theme.LocalWaveStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

private enum class RouterDeviceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    BLOCKED("Blocked"),
    GUEST("Guest"),
    UNKNOWN("Unknown")
}

/**
 * Unified Router Control Center combining:
 * - Login: Auto-detected brand, URL, sticker ID/password hints, step-by-step guide, built-in Admin WebView, Direct OpenWrt/REST Login
 * - Devices: Scan, Add, Disconnect/Block, Reconnect, Pause, Speed Limit, Wake-on-LAN, collapsible details
 * - Wi-Fi: SSID, Password, Security, Channel, Power, Hide, Band Steering, QR, Save to Phone, collapsible Advanced & Undo
 * - Guest: Guest Wi-Fi On/Off (Block Guest), Guest Name/Password/Isolation/Cap, Pause Schedules, Restart Router
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RouterHubScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onSelectSection: (RouterHubSection) -> Unit,
    onSaveRouterProfile: (RouterProfile) -> Unit,
    onDisconnectRouter: () -> Unit,
    onDiagnoseRouter: (String) -> Unit,
    onScanLan: () -> Unit,
    onAddDevice: (name: String, mac: String, category: DeviceCategory, isGuest: Boolean) -> Unit,
    onRemoveDevice: (NetworkDevice) -> Unit,
    onToggleBlocked: (NetworkDevice) -> Unit,
    onSetBandwidthLimit: (NetworkDevice, Int?, Int?) -> Unit,
    onPauseDevice: (NetworkDevice, Int?) -> Unit,
    onUpdateMeta: (NetworkDevice, String, String, Boolean, DeviceCategory, String, String, String) -> Unit,
    onWakeDevice: (NetworkDevice) -> Unit,
    onPortScanDevice: (String) -> Unit,
    onApplyWifiConfig: (RouterWifiConfig) -> Unit,
    onSetGuestWifiEnabled: (Boolean) -> Unit,
    onRollbackConfig: (ConfigAuditEntry) -> Unit,
    onSuggestWifiProfile: (ssid: String, password: String, security: String, hidden: Boolean) -> Unit,
    onRebootRouter: () -> Unit,
    onShareQr: (ssid: String, password: String, security: String, hidden: Boolean) -> Unit,
    onToggleSchedule: (ParentalSchedule) -> Unit,
    onAddSchedule: (ParentalSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    val style = LocalWaveStyle.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    val wifi = state.wifiInfo
    val loginHint = remember(wifi?.gatewayIp, wifi?.gatewayBanner, wifi?.bssid) {
        RouterLoginGuide.build(wifi?.gatewayIp, wifi?.gatewayBanner, wifi?.bssid)
    }

    val isJioDetected = remember(loginHint.brandName, wifi?.gatewayIp) {
        loginHint.brandName.contains("Jio", ignoreCase = true) || wifi?.gatewayIp == "192.168.29.1"
    }
    val isJioMode = state.preferences.routerProfile.mode == RouterAdapterMode.JIOFIBER || isJioDetected

    var portalUrl by remember { mutableStateOf<String?>(null) }
    var draftProfile by remember {
        mutableStateOf(
            state.preferences.routerProfile.let { saved ->
                if (saved.mode == RouterAdapterMode.NONE && isJioDetected) {
                    saved.copy(
                        mode = RouterAdapterMode.JIOFIBER,
                        host = saved.host.ifBlank { wifi?.gatewayIp ?: "192.168.29.1" },
                        username = "admin"
                    )
                } else saved
            }
        )
    }
    var draftConfig by remember { mutableStateOf(state.routerConfig) }
    var showApiPassword by remember { mutableStateOf(false) }
    var showSteps by remember { mutableStateOf(false) }
    var showJioShortcuts by remember { mutableStateOf(false) }
    var hostEditedManually by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var deviceFilter by remember { mutableStateOf(RouterDeviceFilter.ALL) }
    var selectedDevice by remember { mutableStateOf<NetworkDevice?>(null) }
    var showAddDeviceDialog by remember { mutableStateOf(false) }

    var showWifiPassword by remember { mutableStateOf(false) }
    var showGuestPassword by remember { mutableStateOf(false) }
    var showAdvancedWifi by remember { mutableStateOf(false) }
    var showDryRunDialog by remember { mutableStateOf(false) }
    var showRebootDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var txDetent by remember { mutableIntStateOf(draftConfig.txPowerPercent / 10) }

    LaunchedEffect(state.preferences.routerProfile) {
        val saved = state.preferences.routerProfile
        if (saved.mode != RouterAdapterMode.NONE) {
            draftProfile = saved
        }
    }
    LaunchedEffect(wifi?.gatewayIp, isJioDetected, state.routerConnected) {
        if (!state.routerConnected && !hostEditedManually) {
            val gw = wifi?.gatewayIp?.takeIf { NetworkFormatters.isValidIpv4(it) }
            if (isJioDetected) {
                draftProfile = draftProfile.copy(
                    mode = if (draftProfile.mode == RouterAdapterMode.NONE) RouterAdapterMode.JIOFIBER else draftProfile.mode,
                    host = gw ?: draftProfile.host.ifBlank { "192.168.29.1" },
                    username = draftProfile.username.takeUnless { it.isBlank() || it == "root" } ?: "admin"
                )
            } else if (gw != null) {
                draftProfile = draftProfile.copy(host = gw)
            }
        }
    }
    LaunchedEffect(state.routerConfig) { draftConfig = state.routerConfig }

    val filteredDevices = remember(state.devices, searchQuery, deviceFilter) {
        state.devices.filter { d ->
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                d.displayName.lowercase().contains(q) ||
                d.ip.lowercase().contains(q) ||
                d.mac.lowercase().contains(q) ||
                d.vendor.lowercase().contains(q)
            val matchesFilter = when (deviceFilter) {
                RouterDeviceFilter.ALL -> true
                RouterDeviceFilter.ONLINE -> d.isOnline && !d.isBlocked
                RouterDeviceFilter.BLOCKED -> d.isBlocked
                RouterDeviceFilter.GUEST -> d.isGuest
                RouterDeviceFilter.UNKNOWN -> !d.isTrusted && !d.isCurrentDevice
            }
            matchesSearch && matchesFilter
        }.sortedWith(compareByDescending<NetworkDevice> { it.isCurrentDevice }.thenByDescending { it.isOnline }.thenBy { it.displayName.lowercase() })
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header + compact status badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScreenTitleHeader(
                    title = "Router",
                    subtitle = if (wifi != null) "${wifi.ssid} · ${loginHint.brandName}" else "Connect to Wi-Fi to manage your router",
                    modifier = Modifier.weight(1f)
                )
                val badgeColor = when {
                    state.routerConnected -> waveColors.good
                    wifi != null -> MaterialTheme.colorScheme.primary
                    else -> waveColors.warn
                }
                val badgeText = when {
                    state.routerConnected -> "LOGGED IN"
                    wifi != null -> "PORTAL"
                    else -> "OFFLINE"
                }
                Surface(
                    shape = if (style.useMono) RoundedCornerShape(3.dp) else CircleShape,
                    color = badgeColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.48f))
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Clean 4-Section Segmented Bar
        item {
            val barShape = when (style.uiStyle) {
                UiStyle.EXPRESSIVE -> CircleShape
                UiStyle.TACTICAL -> RoundedCornerShape(8.dp)
                UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
            }
            Surface(
                shape = barShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    RouterHubSection.entries.forEach { sec ->
                        val active = state.activeRouterSection == sec
                        val label = if (sec == RouterHubSection.DEVICES && state.devices.isNotEmpty()) {
                            "Devices (${state.devices.size})"
                        } else sec.label
                        val pillShape = when (style.uiStyle) {
                            UiStyle.EXPRESSIVE -> CircleShape
                            UiStyle.TACTICAL -> RoundedCornerShape(6.dp)
                            UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .clip(pillShape)
                                .clickable { haptics.navSelect(); onSelectSection(sec) },
                            shape = pillShape,
                            color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (style.showHudDecor) label.uppercase() else label,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        when (state.activeRouterSection) {
            RouterHubSection.LOGIN -> {
                if (wifi == null) {
                    item {
                        ExpressiveCard(cornerRadius = 24.dp) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Rounded.Router, null, tint = waveColors.warn, modifier = Modifier.size(38.dp))
                                Text("Not Connected to Wi-Fi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Connect to your home or office Wi-Fi first so WavePulse can detect your router's login URL and controls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        haptics.tap()
                                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI)
                                        else Intent(Settings.ACTION_WIFI_SETTINGS)
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = CircleShape
                                ) { Text("Connect to Wi-Fi") }
                            }
                        }
                    }
                } else {
                    // Direct Native Router Login Card (JioFiber / OpenWrt / Custom API)
                    item {
                        ExpressiveCard(cornerRadius = 26.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(if (style.useMono) RoundedCornerShape(4.dp) else CircleShape)
                                            .background(
                                                if (state.routerConnected) waveColors.good.copy(alpha = 0.16f)
                                                else MaterialTheme.colorScheme.primaryContainer
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            if (state.routerConnected) Icons.Rounded.CheckCircle else Icons.Rounded.Router,
                                            null,
                                            tint = if (state.routerConnected) waveColors.good else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            if (state.routerConnected) "${state.preferences.routerProfile.mode.label} Connected"
                                            else loginHint.brandName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = when {
                                                state.routerConnected -> state.routerStatusMessage ?: "Controls synced directly inside WavePulse"
                                                state.routerLoginInProgress -> "Signing in to router…"
                                                else -> "Sign in here with your router username & password"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (state.routerConnected) waveColors.good else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (state.routerConnected) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        FilledTonalButton(
                                            onClick = { haptics.navSelect(); onSelectSection(RouterHubSection.DEVICES) },
                                            modifier = Modifier.weight(1f),
                                            shape = CircleShape
                                        ) { Text("Devices") }
                                        FilledTonalButton(
                                            onClick = { haptics.navSelect(); onSelectSection(RouterHubSection.WIFI) },
                                            modifier = Modifier.weight(1f),
                                            shape = CircleShape
                                        ) { Text("Wi-Fi") }
                                        FilledTonalButton(
                                            onClick = { haptics.navSelect(); onSelectSection(RouterHubSection.GUEST) },
                                            modifier = Modifier.weight(1f),
                                            shape = CircleShape
                                        ) { Text("Power") }
                                        OutlinedButton(
                                            onClick = { haptics.tap(); onDisconnectRouter() },
                                            shape = CircleShape,
                                            contentPadding = PaddingValues(horizontal = 12.dp)
                                        ) { Icon(Icons.AutoMirrored.Rounded.Logout, "Log out", modifier = Modifier.size(16.dp)) }
                                    }
                                    if (isJioMode) {
                                        Text(
                                            "Native: live devices, rename, Wi-Fi name/password & reboot. MAC Filter / speed caps open directly via shortcuts below.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                } else {
                                    // Router Brand Selector (Direct Native Login)
                                    Row(
                                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        listOf(RouterAdapterMode.JIOFIBER, RouterAdapterMode.OPENWRT, RouterAdapterMode.CUSTOM_REST).forEach { mode ->
                                            val selected = draftProfile.mode == mode ||
                                                (draftProfile.mode == RouterAdapterMode.NONE && mode == if (isJioDetected) RouterAdapterMode.JIOFIBER else RouterAdapterMode.OPENWRT)
                                            FilterChip(
                                                selected = selected,
                                                onClick = {
                                                    haptics.navSelect()
                                                    val nextUser = when (mode) {
                                                        RouterAdapterMode.JIOFIBER -> if (draftProfile.username.isBlank() || draftProfile.username == "root") "admin" else draftProfile.username
                                                        RouterAdapterMode.OPENWRT -> if (draftProfile.username.isBlank() || draftProfile.username == "admin") "root" else draftProfile.username
                                                        else -> draftProfile.username
                                                    }
                                                    val nextHost = draftProfile.host.ifBlank {
                                                        if (mode == RouterAdapterMode.JIOFIBER) wifi.gatewayIp.ifBlank { "192.168.29.1" }
                                                        else wifi.gatewayIp
                                                    }
                                                    draftProfile = draftProfile.copy(mode = mode, username = nextUser, host = nextHost)
                                                },
                                                label = { Text(mode.label) },
                                                shape = CircleShape
                                            )
                                        }
                                    }

                                    val effectiveMode = if (draftProfile.mode == RouterAdapterMode.NONE) {
                                        if (isJioDetected) RouterAdapterMode.JIOFIBER else RouterAdapterMode.OPENWRT
                                    } else draftProfile.mode

                                    if (effectiveMode == RouterAdapterMode.CUSTOM_REST) {
                                        OutlinedTextField(
                                            value = draftProfile.customBaseUrl,
                                            onValueChange = { draftProfile = draftProfile.copy(mode = effectiveMode, customBaseUrl = it) },
                                            label = { Text("Local API URL") },
                                            placeholder = { Text("http://${wifi.gatewayIp}:8080/api") },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = draftProfile.apiToken,
                                            onValueChange = { draftProfile = draftProfile.copy(mode = effectiveMode, apiToken = it) },
                                            label = { Text("Token (Optional)") },
                                            singleLine = true,
                                            visualTransformation = if (showApiPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showApiPassword = !showApiPassword }) {
                                                    Icon(if (showApiPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    } else {
                                        val liveGw = wifi.gatewayIp.takeIf { NetworkFormatters.isValidIpv4(it) }
                                        val normalizedDraftHost = JioFiberParser.normalizeHost(draftProfile.host)
                                        Text(
                                            text = "Phone: ${wifi.localIp} · Detected Router: ${liveGw ?: "Unknown"}",
                                            fontFamily = FontFamily.Monospace,
                                            fontSize = 11.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedTextField(
                                            value = draftProfile.host,
                                            onValueChange = {
                                                hostEditedManually = true
                                                draftProfile = draftProfile.copy(mode = effectiveMode, host = it)
                                            },
                                            label = { Text("Router IP") },
                                            placeholder = { Text(liveGw ?: if (effectiveMode == RouterAdapterMode.JIOFIBER) "192.168.29.1" else "192.168.1.1") },
                                            leadingIcon = { Icon(Icons.Rounded.Language, null, modifier = Modifier.size(18.dp)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        // 1-tap IP chips (live detected gateway + standard JioFiber / AirFiber / LAN IPs)
                                        val quickIps = remember(liveGw, effectiveMode) {
                                            buildList {
                                                if (liveGw != null) add(liveGw)
                                                if (effectiveMode == RouterAdapterMode.JIOFIBER) {
                                                    add("192.168.29.1")
                                                    add("192.168.31.1")
                                                }
                                                add("192.168.1.1")
                                            }.distinct()
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            quickIps.forEach { ip ->
                                                val chipLabel = if (ip == liveGw) "$ip (Detected)" else ip
                                                FilterChip(
                                                    selected = normalizedDraftHost == ip,
                                                    onClick = {
                                                        haptics.tap()
                                                        hostEditedManually = true
                                                        draftProfile = draftProfile.copy(mode = effectiveMode, host = ip)
                                                    },
                                                    label = { Text(chipLabel, fontSize = 11.5.sp) },
                                                    shape = CircleShape
                                                )
                                            }
                                        }
                                        if (liveGw != null && normalizedDraftHost.isNotBlank() && normalizedDraftHost != liveGw) {
                                            val sameSub = JioFiberParser.isSameSubnet24(wifi.localIp, normalizedDraftHost)
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = waveColors.warn.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, waveColors.warn.copy(alpha = 0.45f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Text(
                                                        text = if (!sameSub) "$normalizedDraftHost is on a different network than your phone (${wifi.localIp})."
                                                        else "Your Wi-Fi reports router $liveGw.",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = waveColors.warn,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    TextButton(
                                                        onClick = {
                                                            haptics.tap()
                                                            hostEditedManually = false
                                                            draftProfile = draftProfile.copy(mode = effectiveMode, host = liveGw)
                                                        },
                                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                                    ) {
                                                        Text("Use $liveGw", fontWeight = FontWeight.Bold, fontSize = 11.5.sp)
                                                    }
                                                }
                                            }
                                        }
                                        OutlinedTextField(
                                            value = draftProfile.username,
                                            onValueChange = { draftProfile = draftProfile.copy(mode = effectiveMode, username = it) },
                                            label = { Text("Username") },
                                            placeholder = { Text(if (effectiveMode == RouterAdapterMode.JIOFIBER) "admin" else "root") },
                                            leadingIcon = { Icon(Icons.Rounded.Key, null, modifier = Modifier.size(18.dp)) },
                                            singleLine = true,
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = draftProfile.apiToken,
                                            onValueChange = { draftProfile = draftProfile.copy(mode = effectiveMode, apiToken = it) },
                                            label = { Text("Password") },
                                            placeholder = {
                                                Text(
                                                    if (effectiveMode == RouterAdapterMode.JIOFIBER) "Router sticker password (or Jiocentrum)"
                                                    else "Router admin password"
                                                )
                                            },
                                            leadingIcon = { Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(18.dp)) },
                                            singleLine = true,
                                            visualTransformation = if (showApiPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showApiPassword = !showApiPassword }) {
                                                    Icon(if (showApiPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                                }
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }

                                    // Show exact error/feedback right under the inputs
                                    state.routerStatusMessage?.takeIf { !it.startsWith("Local-first") && !state.routerConnected }?.let { msg ->
                                        Text(
                                            text = msg,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (state.routerLoginInProgress) MaterialTheme.colorScheme.primary else waveColors.bad
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            haptics.pulseWave()
                                            val cleanHost = JioFiberParser.normalizeHost(draftProfile.host)
                                                .ifBlank { wifi.gatewayIp.takeIf { NetworkFormatters.isValidIpv4(it) } ?: "192.168.29.1" }
                                            val target = draftProfile.copy(
                                                mode = effectiveMode,
                                                host = cleanHost,
                                                username = draftProfile.username.trim().ifBlank {
                                                    if (effectiveMode == RouterAdapterMode.JIOFIBER) "admin" else "root"
                                                }
                                            )
                                            onSaveRouterProfile(target)
                                        },
                                        enabled = !state.routerLoginInProgress,
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = CircleShape
                                    ) {
                                        if (state.routerLoginInProgress) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text("Signing In…", fontWeight = FontWeight.Bold)
                                        } else {
                                            Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Log In & Sync Settings", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    if (effectiveMode == RouterAdapterMode.JIOFIBER) {
                                        OutlinedButton(
                                            onClick = {
                                                haptics.tap()
                                                val targetHost = JioFiberParser.normalizeHost(draftProfile.host)
                                                    .ifBlank { wifi.gatewayIp.takeIf { NetworkFormatters.isValidIpv4(it) } ?: "192.168.29.1" }
                                                onDiagnoseRouter(targetHost)
                                            },
                                            enabled = !state.routerDiagnosticLoading && !state.routerLoginInProgress,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = CircleShape
                                        ) {
                                            if (state.routerDiagnosticLoading) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                                Spacer(Modifier.width(8.dp))
                                                Text("Testing Router Connection…")
                                            } else {
                                                Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Test Connection (Diagnostic)")
                                            }
                                        }
                                        state.routerDiagnostic?.let { diag ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text("Router Diagnostic", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                        TextButton(
                                                            onClick = {
                                                                haptics.tap()
                                                                copyPlain(context, "WavePulse Router Diagnostic", diag)
                                                                onShowMessage("Copied diagnostic report")
                                                            },
                                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                                                        ) {
                                                            Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                                                            Spacer(Modifier.width(4.dp))
                                                            Text("Copy", fontSize = 11.5.sp)
                                                        }
                                                    }
                                                    Text(
                                                        text = diag,
                                                        fontFamily = FontFamily.Monospace,
                                                        fontSize = 11.sp,
                                                        lineHeight = 15.sp,
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Text(
                                        "Password stays encrypted on this phone (Android Keystore) and only talks to your local router.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Secondary: Built-In Router Web Page & Direct JioFiber Page Shortcuts
                    item {
                        ExpressiveCard(cornerRadius = 22.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FilledTonalButton(
                                        onClick = { haptics.tap(); portalUrl = loginHint.adminUrl },
                                        modifier = Modifier.weight(1f),
                                        shape = CircleShape
                                    ) {
                                        Icon(Icons.Rounded.Language, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open Router Page")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            haptics.tap()
                                            copyPlain(context, "Router URL", loginHint.adminUrl)
                                            onShowMessage("Copied ${loginHint.adminUrl}")
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp)
                                    ) { Icon(Icons.Rounded.ContentCopy, "Copy URL", modifier = Modifier.size(16.dp)) }
                                    OutlinedButton(
                                        onClick = {
                                            haptics.tap()
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(loginHint.adminUrl))) }
                                        },
                                        shape = CircleShape,
                                        contentPadding = PaddingValues(horizontal = 12.dp)
                                    ) { Icon(Icons.AutoMirrored.Rounded.OpenInNew, "Browser", modifier = Modifier.size(16.dp)) }
                                }

                                if (isJioMode) {
                                    val base = loginHint.adminUrl.trimEnd('/')
                                    TextButton(
                                        onClick = { haptics.tap(); showJioShortcuts = !showJioShortcuts },
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Icon(if (showJioShortcuts) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (showJioShortcuts) "Hide JioFiber Shortcuts" else "JioFiber Extra Pages (MAC Filter, Speed Caps, Channels)")
                                    }
                                    AnimatedVisibility(visible = showJioShortcuts) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(
                                                "MAC Filter / Block" to "accessPoints.html",
                                                "Speed Profiles" to "bandwidthProfiles.html",
                                                "2.4 GHz Radio" to "radioBasicConfig24GHz.html",
                                                "5 GHz Radio" to "radioBasicConfig5GHz.html",
                                                "LAN Clients" to "lanDhcpLeasedClients.html"
                                            ).forEach { (label, page) ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { haptics.tap(); portalUrl = "$base/platform.cgi?page=$page" },
                                                    label = { Text(label) },
                                                    shape = CircleShape
                                                )
                                            }
                                        }
                                    }
                                }

                                // Quick How-To Steps (collapsible)
                                TextButton(
                                    onClick = { haptics.tap(); showSteps = !showSteps },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(if (showSteps) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (showSteps) "Hide Login Help" else "Login Help (${loginHint.commonUsername})")
                                }
                                AnimatedVisibility(visible = showSteps) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            "URL: ${loginHint.adminUrl}  ·  User: ${loginHint.commonUsername}  ·  ${loginHint.commonPasswordHint}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                        loginHint.steps.forEachIndexed { idx, step ->
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                                    modifier = Modifier.size(20.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text("${idx + 1}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                                    }
                                                }
                                                Text(step, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Compact Phone Wi-Fi Switch
                    item {
                        ExpressiveCard(cornerRadius = 22.dp) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("This Phone's Wi-Fi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("Switch network or disconnect", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI)
                                        else Intent(Settings.ACTION_WIFI_SETTINGS)
                                        runCatching { context.startActivity(intent) }
                                    },
                                    shape = CircleShape
                                ) { Text("Manage") }
                            }
                        }
                    }
                }
            }

            RouterHubSection.DEVICES -> {
                item {
                    ExpressiveCard(cornerRadius = 22.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${state.devices.size} total · ${state.devices.count { it.isOnline && !it.isBlocked }} online · ${state.devices.count { it.isBlocked }} blocked",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (!state.routerConnected) {
                                    TextButton(onClick = { haptics.tap(); portalUrl = loginHint.adminUrl }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                        Text("Router Page", fontSize = 12.sp)
                                    }
                                } else if (isJioMode) {
                                    TextButton(
                                        onClick = { haptics.tap(); portalUrl = "${loginHint.adminUrl.trimEnd('/')}/platform.cgi?page=accessPoints.html" },
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text("MAC Filter", fontSize = 12.sp)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search name, IP, or brand…") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                shape = CircleShape,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                RouterDeviceFilter.entries.forEach { f ->
                                    FilterChip(
                                        selected = deviceFilter == f,
                                        onClick = { haptics.tap(); deviceFilter = f },
                                        label = { Text(f.label) },
                                        shape = CircleShape
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { haptics.pulseWave(); onScanLan() },
                                    enabled = !state.isScanning,
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.Rounded.Radar, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (state.isScanning) "Scanning…" else "Scan Devices")
                                }
                                FilledTonalButton(
                                    onClick = { haptics.tap(); showAddDeviceDialog = true },
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.Rounded.Add, null, modifier = Modifier.size(17.dp))
                                    Spacer(Modifier.width(4.dp)); Text("Add")
                                }
                            }
                        }
                    }
                }

                if (filteredDevices.isEmpty()) {
                    item {
                        ExpressiveCard(cornerRadius = 22.dp) {
                            Text(
                                "No devices match yet. Tap Scan Devices to discover everyone on this Wi-Fi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(filteredDevices, key = { it.id }) { dev ->
                        RouterDeviceRow(
                            device = dev,
                            onClick = { haptics.tap(); selectedDevice = dev }
                        )
                    }
                }
            }

            RouterHubSection.WIFI -> {
                item {
                    val best24 = state.channelScores24.firstOrNull { it.isRecommended }
                    val best5 = state.channelScores5.firstOrNull { it.isRecommended }
                    ExpressiveCard(cornerRadius = 26.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (!state.routerConnected) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Log in on the Login tab to apply live", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                        TextButton(onClick = { haptics.tap(); portalUrl = loginHint.adminUrl }, contentPadding = PaddingValues(horizontal = 8.dp)) {
                                            Text("Portal", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else if (isJioMode) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = waveColors.good.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Wi-Fi Name & Password apply directly to JioFiber", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = { haptics.tap(); portalUrl = "${loginHint.adminUrl.trimEnd('/')}/platform.cgi?page=radioBasicConfig5GHz.html" },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Text("Channels", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draftConfig.ssid,
                                onValueChange = { draftConfig = draftConfig.copy(ssid = it) },
                                label = { Text("Wi-Fi Name (SSID)") },
                                leadingIcon = { Icon(Icons.Rounded.Wifi, null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftConfig.password,
                                onValueChange = { draftConfig = draftConfig.copy(password = it) },
                                label = { Text("Wi-Fi Password") },
                                singleLine = true,
                                visualTransformation = if (showWifiPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                trailingIcon = {
                                    IconButton(onClick = { showWifiPassword = !showWifiPassword }) {
                                        Icon(if (showWifiPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Security", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                listOf("WPA3-SAE / WPA2", "WPA3-SAE", "WPA2-PSK", "Open").forEach { sec ->
                                    FilterChip(
                                        selected = draftConfig.security == sec,
                                        onClick = { draftConfig = draftConfig.copy(security = sec) },
                                        label = { Text(sec) },
                                        shape = CircleShape
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("Signal Power", style = MaterialTheme.typography.labelLarge)
                                Text("${draftConfig.txPowerPercent}%", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = draftConfig.txPowerPercent.toFloat(),
                                onValueChange = {
                                    val p = it.roundToInt(); draftConfig = draftConfig.copy(txPowerPercent = p)
                                    if (p / 10 != txDetent) { txDetent = p / 10; haptics.sliderDetent() }
                                },
                                valueRange = 25f..100f
                            )
                            SimpleSwitchRow("Hide Network Name", draftConfig.hiddenSsid) { draftConfig = draftConfig.copy(hiddenSsid = it) }
                            SimpleSwitchRow("Combine 2.4 & 5 GHz", draftConfig.bandSteering) { draftConfig = draftConfig.copy(bandSteering = it) }

                            if (best24 != null || best5 != null) {
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        draftConfig = draftConfig.copy(
                                            channel24 = best24?.channel ?: draftConfig.channel24,
                                            channel5 = best5?.channel ?: draftConfig.channel5
                                        )
                                        onShowMessage("Picked best channels (2.4 GHz: ${draftConfig.channel24}, 5 GHz: ${draftConfig.channel5})")
                                    },
                                    shape = CircleShape,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Pick Least-Crowded Channels Automatically")
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { haptics.tap(); showDryRunDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape
                                ) { Text("Preview & Apply") }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        onShareQr(draftConfig.ssid, draftConfig.password, draftConfig.security, draftConfig.hiddenSsid)
                                    },
                                    shape = CircleShape
                                ) {
                                    Icon(Icons.Rounded.QrCode2, null, modifier = Modifier.size(18.dp))
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    haptics.success()
                                    onSuggestWifiProfile(draftConfig.ssid, draftConfig.password, draftConfig.security, draftConfig.hiddenSsid)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = CircleShape
                            ) { Text("Save Wi-Fi Profile to This Phone") }

                            // Hide unnecessary technical clutter behind collapsible toggle
                            TextButton(
                                onClick = { haptics.tap(); showAdvancedWifi = !showAdvancedWifi },
                                modifier = Modifier.align(Alignment.Start)
                            ) {
                                Icon(if (showAdvancedWifi) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (showAdvancedWifi) "Hide Advanced Settings" else "Advanced Settings & History")
                            }
                            AnimatedVisibility(visible = showAdvancedWifi) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("2.4 GHz Channel", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf(1, 6, 11).forEach { ch ->
                                            FilterChip(selected = draftConfig.channel24 == ch, onClick = { draftConfig = draftConfig.copy(channel24 = ch) }, label = { Text("Ch $ch") }, shape = CircleShape)
                                        }
                                    }
                                    Text("5 GHz Channel & Width", style = MaterialTheme.typography.labelLarge)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                        listOf(36, 40, 44, 48, 149, 157).forEach { ch ->
                                            FilterChip(selected = draftConfig.channel5 == ch, onClick = { draftConfig = draftConfig.copy(channel5 = ch) }, label = { Text("Ch $ch") }, shape = CircleShape)
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        listOf(20, 40, 80, 160).forEach { w ->
                                            FilterChip(selected = draftConfig.channelWidth5Mhz == w, onClick = { draftConfig = draftConfig.copy(channelWidth5Mhz = w) }, label = { Text("$w MHz") }, shape = CircleShape)
                                        }
                                    }
                                    if (state.configAudit.isNotEmpty()) {
                                        Text("Recent Changes", style = MaterialTheme.typography.labelLarge)
                                        state.configAudit.take(3).forEach { entry ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(entry.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                                    Text(dateFmt.format(Date(entry.timestampMs)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                TextButton(onClick = { haptics.tap(); onRollbackConfig(entry) }) { Text("Undo") }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            RouterHubSection.GUEST -> {
                item {
                    ExpressiveCard(cornerRadius = 26.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Guest Wi-Fi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        if (draftConfig.guestEnabled) "Guests can connect" else "Guest Wi-Fi is blocked / off",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (draftConfig.guestEnabled) waveColors.good else waveColors.bad
                                    )
                                }
                                Switch(
                                    checked = draftConfig.guestEnabled,
                                    onCheckedChange = { enabled ->
                                        haptics.tap()
                                        draftConfig = draftConfig.copy(guestEnabled = enabled)
                                        onSetGuestWifiEnabled(enabled)
                                    }
                                )
                            }
                            if (isJioMode) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Guest On/Off uses JioFiber Access Points · Restart works directly below", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                                        TextButton(
                                            onClick = { haptics.tap(); portalUrl = "${loginHint.adminUrl.trimEnd('/')}/platform.cgi?page=accessPoints.html" },
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) { Text("Open") }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = draftConfig.guestSsid,
                                onValueChange = { draftConfig = draftConfig.copy(guestSsid = it) },
                                label = { Text("Guest Wi-Fi Name") },
                                placeholder = { Text("${draftConfig.ssid.ifBlank { "WiFi" }}-Guest") },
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
                                    IconButton(onClick = { showGuestPassword = !showGuestPassword }) {
                                        Icon(if (showGuestPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, null)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            )
                            SimpleSwitchRow("Block Guests from Main Devices", draftConfig.guestIsolated) {
                                draftConfig = draftConfig.copy(guestIsolated = it)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Guest Speed Limit", style = MaterialTheme.typography.labelLarge)
                                Text("${draftConfig.guestLimitMbps} Mbps", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = draftConfig.guestLimitMbps.toFloat(),
                                onValueChange = { draftConfig = draftConfig.copy(guestLimitMbps = it.roundToInt()) },
                                valueRange = 5f..200f
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { haptics.tap(); showDryRunDialog = true },
                                    modifier = Modifier.weight(1f),
                                    shape = CircleShape
                                ) { Text("Save Guest Settings") }
                                FilledTonalButton(
                                    onClick = {
                                        haptics.tap()
                                        onShareQr(
                                            draftConfig.guestSsid.ifBlank { "${draftConfig.ssid}-Guest" },
                                            draftConfig.guestPassword,
                                            "WPA2",
                                            false
                                        )
                                    },
                                    shape = CircleShape
                                ) { Icon(Icons.Rounded.QrCode2, "Guest QR", modifier = Modifier.size(18.dp)) }
                            }
                        }
                    }
                }

                // Pause Schedules + Reboot Router
                item {
                    SectionHeader(
                        title = "Pause Schedules",
                        subtitle = "Auto-pause windows when router API is linked",
                        trailing = {
                            FilledTonalButton(onClick = { haptics.tap(); showScheduleDialog = true }, shape = CircleShape) {
                                Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp)); Text("Add")
                            }
                        }
                    )
                    if (state.preferences.schedules.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.preferences.schedules.forEach { sched ->
                                ExpressiveCard(cornerRadius = 20.dp) {
                                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Schedule, null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sched.label, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${NetworkFormatters.formatScheduleTime(sched.startHour, sched.startMinute)} – ${NetworkFormatters.formatScheduleTime(sched.endHour, sched.endMinute)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Switch(checked = sched.enabled, onCheckedChange = { onToggleSchedule(sched) })
                                        IconButton(onClick = { onDeleteSchedule(sched.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, "Delete", tint = waveColors.bad)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    ExpressiveCard(cornerRadius = 22.dp) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Restart Router", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("Briefly drops Wi-Fi for 1–2 minutes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            OutlinedButton(
                                onClick = { haptics.blockOrAlert(); showRebootDialog = true },
                                shape = CircleShape
                            ) {
                                Icon(Icons.Rounded.RestartAlt, null, tint = waveColors.bad, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Restart", color = waveColors.bad)
                            }
                        }
                    }
                }
            }
        }
    }

    // In-App Hardened Router Admin Portal WebView (supports direct JioFiber page shortcuts)
    portalUrl?.let { targetUrl ->
        RouterWebPortalDialog(
            initialUrl = targetUrl,
            routerBrand = loginHint.brandName,
            suggestedUsername = loginHint.commonUsername,
            onDismiss = { portalUrl = null },
            onCopied = onShowMessage
        )
    }

    // Device Control Bottom Sheet (Disconnect/Block, Pause, Speed Limit, WOL, Collapsible Details)
    selectedDevice?.let { dev ->
        val fresh = state.devices.firstOrNull { it.id == dev.id } ?: dev
        RouterDeviceControlSheet(
            device = fresh,
            routerConnected = state.routerConnected,
            isJioMode = isJioMode,
            onDismiss = { selectedDevice = null },
            onToggleBlocked = { onToggleBlocked(fresh) },
            onSetBandwidthLimit = { d, u -> onSetBandwidthLimit(fresh, d, u) },
            onPauseDevice = { mins -> onPauseDevice(fresh, mins) },
            onWake = { onWakeDevice(fresh) },
            onPortScan = { selectedDevice = null; onPortScanDevice(fresh.ip) },
            onRenameTrust = { name, trusted ->
                onUpdateMeta(fresh, name, fresh.notes, trusted, fresh.category, fresh.staticIpNote, fresh.vlanNote, fresh.mac)
            },
            onRemove = { onRemoveDevice(fresh); selectedDevice = null },
            onOpenPortal = { pagePath ->
                selectedDevice = null
                portalUrl = if (pagePath != null) "${loginHint.adminUrl.trimEnd('/')}/platform.cgi?page=$pagePath" else loginHint.adminUrl
            }
        )
    }

    if (showAddDeviceDialog) {
        RouterAddDeviceDialog(
            onDismiss = { showAddDeviceDialog = false },
            onAdd = { name, mac, cat, guest ->
                onAddDevice(name, mac, cat, guest)
                showAddDeviceDialog = false
            }
        )
    }

    if (showDryRunDialog) {
        val diff = ConfigDiffEngine.diff(state.routerConfig, draftConfig)
        val uciTemplate = ConfigDiffEngine.formatOpenWrtTemplate(draftConfig)
        AlertDialog(
            onDismissRequest = { showDryRunDialog = false },
            title = { Text("Confirm Router Changes") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (diff.isEmpty()) {
                        Text("No settings changed yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        diff.forEach { d ->
                            Text("• ${d.field}: ${d.before} → ${d.after}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!state.routerConnected) {
                        Text(
                            "Not logged in yet. Sign in on the Login tab (JioFiber, OpenWrt, or Custom API) to push live changes, or save as a draft.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = {
                            copyPlain(context, "OpenWrt UCI", uciTemplate)
                            onShowMessage("Copied OpenWrt command template")
                        }) { Text("Copy OpenWrt Command") }
                    } else if (isJioMode) {
                        Text(
                            "JioFiber direct login updates Wi-Fi Name & Password via SSIDPSKSet. Channel/width/guest flags require the JioFiber Radio / Access Points page.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    showDryRunDialog = false
                    onApplyWifiConfig(draftConfig)
                }) { Text(if (state.routerConnected) "Apply Now" else "Save Draft") }
            },
            dismissButton = { TextButton(onClick = { showDryRunDialog = false }) { Text("Cancel") } }
        )
    }

    if (showRebootDialog) {
        AlertDialog(
            onDismissRequest = { showRebootDialog = false },
            title = { Text("Restart Router?") },
            text = { Text("Wi-Fi will disconnect briefly while your router reboots.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = waveColors.bad),
                    onClick = { showRebootDialog = false; onRebootRouter() }
                ) { Text("Restart") }
            },
            dismissButton = { TextButton(onClick = { showRebootDialog = false }) { Text("Cancel") } }
        )
    }

    if (showScheduleDialog) {
        RouterScheduleDialog(
            onDismiss = { showScheduleDialog = false },
            onSave = { sched -> onAddSchedule(sched); showScheduleDialog = false }
        )
    }
}

@Composable
private fun RouterDeviceRow(device: NetworkDevice, onClick: () -> Unit) {
    val waveColors = LocalWaveColors.current
    val statusColor = when {
        device.isBlocked -> waveColors.bad
        device.isPaused -> waveColors.warn
        device.isOnline -> waveColors.good
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusLabel = when {
        device.isCurrentDevice -> "This phone"
        device.isBlocked -> "Blocked"
        device.isPaused -> "Paused"
        device.hasSpeedLimit -> "Limited"
        device.isOnline -> "Online"
        else -> "Offline"
    }
    ExpressiveCard(cornerRadius = 20.dp, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(statusColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        device.isBlocked -> Icons.Rounded.PersonOff
                        device.isPaused -> Icons.Rounded.PauseCircle
                        device.hasSpeedLimit -> Icons.Rounded.Speed
                        else -> Icons.Rounded.Devices
                    },
                    contentDescription = null,
                    tint = statusColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    device.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${device.ip.ifBlank { device.mac }} · $statusLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = statusColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (device.downloadLimitMbps != null) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Text(
                        "${device.downloadLimitMbps}M",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RouterDeviceControlSheet(
    device: NetworkDevice,
    routerConnected: Boolean,
    isJioMode: Boolean,
    onDismiss: () -> Unit,
    onToggleBlocked: () -> Unit,
    onSetBandwidthLimit: (Int?, Int?) -> Unit,
    onPauseDevice: (Int?) -> Unit,
    onWake: () -> Unit,
    onPortScan: () -> Unit,
    onRenameTrust: (String, Boolean) -> Unit,
    onRemove: () -> Unit,
    onOpenPortal: (String?) -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var downSlider by remember(device.id) { mutableFloatStateOf((device.downloadLimitMbps ?: 0).toFloat()) }
    var upSlider by remember(device.id) { mutableFloatStateOf((device.uploadLimitMbps ?: 0).toFloat()) }
    var nickname by remember(device.id) { mutableStateOf(device.customNickname ?: device.name) }
    var trusted by remember(device.id) { mutableStateOf(device.isTrusted) }
    var showDetails by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(device.displayName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                device.ip.ifBlank { device.mac.ifBlank { "Saved device" } },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!routerConnected) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Log in on the Login tab or open Router Page to control devices.", style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
                        TextButton(onClick = { onOpenPortal(null) }) { Text("Portal") }
                    }
                }
            } else if (isJioMode) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "JioFiber syncs device rename directly. Block & speed limits open the exact JioFiber page:",
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { onOpenPortal("accessPoints.html") }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("MAC Filter") }
                            TextButton(onClick = { onOpenPortal("bandwidthProfiles.html") }, contentPadding = PaddingValues(horizontal = 8.dp)) { Text("Speed Profiles") }
                        }
                    }
                }
            }

            // Disconnect / Block & Pause
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = { haptics.blockOrAlert(); onToggleBlocked() },
                    colors = ButtonDefaults.buttonColors(containerColor = if (device.isBlocked) waveColors.good else waveColors.bad),
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Icon(if (device.isBlocked) Icons.Rounded.VerifiedUser else Icons.Rounded.Block, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (device.isBlocked) "Reconnect" else "Disconnect")
                }
                FilledTonalButton(
                    onClick = { haptics.tap(); onPauseDevice(if (device.isPaused) null else 60) },
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Icon(Icons.Rounded.PauseCircle, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (device.isPaused) "Resume" else "Pause 1h")
                }
            }

            // Speed Limits
            ExpressiveCard(containerColor = MaterialTheme.colorScheme.surfaceContainer, cornerRadius = 18.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Speed Limit (0 = Unlimited)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Download Cap", style = MaterialTheme.typography.bodySmall)
                        Text(if (downSlider < 1f) "Unlimited" else "${downSlider.roundToInt()} Mbps", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = downSlider, onValueChange = { downSlider = it }, valueRange = 0f..200f)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Upload Cap", style = MaterialTheme.typography.bodySmall)
                        Text(if (upSlider < 1f) "Unlimited" else "${upSlider.roundToInt()} Mbps", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                    }
                    Slider(value = upSlider, onValueChange = { upSlider = it }, valueRange = 0f..100f)
                    FilledTonalButton(
                        onClick = {
                            haptics.success()
                            onSetBandwidthLimit(
                                downSlider.roundToInt().takeIf { it > 0 },
                                upSlider.roundToInt().takeIf { it > 0 }
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape
                    ) { Text("Apply Speed Limit") }
                }
            }

            // Quick Actions
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (device.mac.isNotBlank()) {
                    OutlinedButton(onClick = { haptics.tap(); onWake() }, modifier = Modifier.weight(1f), shape = CircleShape) {
                        Icon(Icons.Rounded.Bolt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp)); Text("Wake")
                    }
                }
                if (NetworkFormatters.isValidIpv4(device.ip)) {
                    OutlinedButton(onClick = { haptics.tap(); onPortScan() }, modifier = Modifier.weight(1f), shape = CircleShape) {
                        Text("Check Ports")
                    }
                }
            }

            // Collapsible Details (hides unnecessary technical info by default!)
            TextButton(onClick = { showDetails = !showDetails }, contentPadding = PaddingValues(0.dp)) {
                Icon(if (showDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (showDetails) "Hide Details" else "More Details & Rename")
            }
            AnimatedVisibility(visible = showDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("Custom Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    SimpleSwitchRow("Mark as Trusted Device", trusted) { trusted = it }
                    Button(
                        onClick = { haptics.success(); onRenameTrust(nickname, trusted) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape
                    ) { Text("Save Label") }
                    if (device.mac.isNotBlank()) Text("MAC: ${device.mac}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                    if (device.vendor.isNotBlank()) Text("Brand: ${device.vendor}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (device.osFingerprint.isNotBlank()) Text("System: ${device.osFingerprint}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (device.openPorts.isNotEmpty()) Text("Open Ports: ${device.openPorts.joinToString(", ")}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall)
                    TextButton(onClick = { haptics.blockOrAlert(); onRemove() }) {
                        Text("Remove from List", color = waveColors.bad)
                    }
                }
            }
        }
    }
}

@Composable
private fun RouterAddDeviceDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, DeviceCategory, Boolean) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var mac by remember { mutableStateOf("") }
    var isGuest by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Device Name") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                OutlinedTextField(value = mac, onValueChange = { mac = it }, label = { Text("MAC Address") }, placeholder = { Text("AA:BB:CC:DD:EE:FF") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                SimpleSwitchRow("Guest Device", isGuest) { isGuest = it }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, mac, if (isGuest) DeviceCategory.GUEST else DeviceCategory.UNKNOWN, isGuest) },
                enabled = name.isNotBlank() && NetworkFormatters.isValidMac(mac)
            ) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun RouterScheduleDialog(onDismiss: () -> Unit, onSave: (ParentalSchedule) -> Unit) {
    var label by remember { mutableStateOf("Bedtime Pause") }
    var startHour by remember { mutableFloatStateOf(22f) }
    var endHour by remember { mutableFloatStateOf(7f) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Pause Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Name") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Text("Start: ${NetworkFormatters.formatScheduleTime(startHour.roundToInt(), 0)}")
                Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f)
                Text("End: ${NetworkFormatters.formatScheduleTime(endHour.roundToInt(), 0)}")
                Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    ParentalSchedule(
                        id = "sched-${UUID.randomUUID().toString().take(8)}",
                        label = label.ifBlank { "Pause Window" },
                        deviceMacs = emptyList(),
                        startHour = startHour.roundToInt(),
                        startMinute = 0,
                        endHour = endHour.roundToInt(),
                        endMinute = 0,
                        enabled = true
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SimpleSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

private fun copyPlain(context: Context, label: String, value: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, value))
}
