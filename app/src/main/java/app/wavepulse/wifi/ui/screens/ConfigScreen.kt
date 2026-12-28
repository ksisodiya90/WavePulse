package app.wavepulse.wifi.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wavepulse.wifi.domain.ConfigDiffEngine
import app.wavepulse.wifi.domain.NetworkFormatters
import app.wavepulse.wifi.model.ConfigAuditEntry
import app.wavepulse.wifi.model.HapticIntensity
import app.wavepulse.wifi.model.ParentalSchedule
import app.wavepulse.wifi.model.RouterAdapterMode
import app.wavepulse.wifi.model.RouterProfile
import app.wavepulse.wifi.model.RouterWifiConfig
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.model.ThemePreset
import app.wavepulse.wifi.model.UiStyle
import app.wavepulse.wifi.model.WavePulseUiState
import app.wavepulse.wifi.ui.components.ExpressiveCard
import app.wavepulse.wifi.ui.components.ScreenTitleHeader
import app.wavepulse.wifi.ui.components.SectionHeader
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ConfigScreen(
    state: WavePulseUiState,
    listState: LazyListState,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onApplyWifiConfig: (RouterWifiConfig) -> Unit,
    onRollbackConfig: (ConfigAuditEntry) -> Unit,
    onSuggestWifiProfile: (ssid: String, password: String, security: String, hidden: Boolean) -> Unit,
    onRebootRouter: () -> Unit,
    onSaveRouterProfile: (RouterProfile) -> Unit,
    onShareGuestQr: (ssid: String, password: String) -> Unit,
    onShareReport: () -> Unit,
    onExportEncryptedBackup: (passphrase: String) -> Unit,
    onImportEncryptedBackup: (passphrase: String) -> Unit,
    onClearLocalHistory: () -> Unit,
    onToggleSchedule: (ParentalSchedule) -> Unit,
    onAddSchedule: (ParentalSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onDynamicColorChange: (Boolean) -> Unit,
    onHapticIntensityChange: (HapticIntensity) -> Unit,
    onThemePresetChange: (ThemePreset) -> Unit,
    onUiStyleChange: (UiStyle) -> Unit,
    onScanlinesChange: (Boolean) -> Unit,
    onNeonBorderGlowChange: (Boolean) -> Unit,
    onShowLiveConsoleChange: (Boolean) -> Unit,
    onOpenRouterHub: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalWaveHaptics.current
    val waveColors = LocalWaveColors.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    var draftConfig by remember { mutableStateOf(state.routerConfig) }
    var draftProfile by remember { mutableStateOf(state.preferences.routerProfile) }
    var showPassword by remember { mutableStateOf(false) }
    var showGuestPassword by remember { mutableStateOf(false) }
    var showRebootDialog by remember { mutableStateOf(false) }
    var showDryRunDialog by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var backupDialogMode by remember { mutableStateOf<String?>(null) } // "export" | "import"
    var txPowerDetent by remember { mutableIntStateOf(draftConfig.txPowerPercent / 10) }

    LaunchedEffect(state.routerConfig) { draftConfig = state.routerConfig }
    LaunchedEffect(state.preferences.routerProfile) { draftProfile = state.preferences.routerProfile }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = { haptics.navSelect(); onBack() },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Back")
                }
                ScreenTitleHeader(
                    title = "Settings",
                    subtitle = "Themes, cyber HUD style, Wi-Fi, and backups",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 1. Look, Themes & Cyber Style (visual swatch gallery + UI style + FX toggles)
        item {
            SectionHeader("Look, Themes & Cyber Style", "Switch between Expressive, Neon Pink, Watchdog, CRT, and Terminal modes")
            Spacer(Modifier.height(4.dp))
            ExpressiveCard(cornerRadius = 26.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Color Theme", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ThemePreset.entries.forEach { preset ->
                            ThemePresetSwatchCard(
                                preset = preset,
                                selected = state.preferences.themePreset == preset,
                                onClick = {
                                    haptics.navSelect()
                                    onThemePresetChange(preset)
                                }
                            )
                        }
                    }

                    if (state.preferences.themePreset == ThemePreset.DEFAULT) {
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
                        SwitchRow("Match Phone Colors", state.preferences.dynamicColor) { onDynamicColorChange(it) }
                    } else {
                        Text(
                            text = state.preferences.themePreset.tagline + " — pick Expressive above to return to Light/System mode.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Tune, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Interface Style", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        UiStyle.entries.forEach { ui ->
                            val selected = state.preferences.uiStyle == ui
                            val btnShape = when (ui) {
                                UiStyle.EXPRESSIVE -> RoundedCornerShape(20.dp)
                                UiStyle.TACTICAL -> RoundedCornerShape(7.dp)
                                UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
                            }
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(btnShape)
                                    .clickable {
                                        haptics.navSelect()
                                        onUiStyleChange(ui)
                                    },
                                shape = btnShape,
                                color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = ui.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = if (ui == UiStyle.EXPRESSIVE) FontFamily.SansSerif else FontFamily.Monospace,
                                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = when (ui) {
                                            UiStyle.EXPRESSIVE -> "Soft M3"
                                            UiStyle.TACTICAL -> "Reticle HUD"
                                            UiStyle.TERMINAL -> "CLI Mono"
                                        },
                                        fontSize = 10.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Terminal, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Cyber Effects & Console", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    }
                    SwitchRow("CRT Scanlines Overlay", state.preferences.scanlinesEnabled) { haptics.tap(); onScanlinesChange(it) }
                    SwitchRow("Neon Border Glow", state.preferences.neonBorderGlow) { haptics.tap(); onNeonBorderGlowChange(it) }
                    SwitchRow("Watchdog Live Console (Real Events)", state.preferences.showLiveConsole) { haptics.tap(); onShowLiveConsoleChange(it) }

                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Vibration, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Touch Vibration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
                }
            }
        }

        // 2. Phone Wi-Fi Shortcuts
        item {
            SectionHeader("Phone Wi-Fi Controls", "Open Android Wi-Fi and scanning options")
            Spacer(Modifier.height(4.dp))
            ExpressiveCard(cornerRadius = 26.dp) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            haptics.tap()
                            val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) Intent(Settings.Panel.ACTION_WIFI)
                            else Intent(Settings.ACTION_WIFI_SETTINGS)
                            runCatching { context.startActivity(intent) }
                        },
                        shape = CircleShape
                    ) { Text("Quick Wi-Fi Panel") }
                    OutlinedButton(
                        onClick = { haptics.tap(); runCatching { context.startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) } },
                        shape = CircleShape
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp)); Text("Wi-Fi Settings")
                    }
                    OutlinedButton(
                        onClick = { haptics.tap(); runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) } },
                        shape = CircleShape
                    ) { Text("Developer Options") }
                }
            }
        }

        // 3. Router Control Center shortcut (all router login, devices, Wi-Fi & guest settings live in the Router tab)
        item {
            SectionHeader("Router & Wi-Fi Controls", "All login steps, devices, Wi-Fi & guest controls live in one tab")
            Spacer(Modifier.height(4.dp))
            ExpressiveCard(cornerRadius = 26.dp, onClick = { onOpenRouterHub() }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Rounded.Router, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Open Router Control Center", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (state.routerConnected) "Logged in · manage devices, Wi-Fi, guest & reboot"
                            else "Login guide, built-in admin portal, devices, Wi-Fi & guest",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                }
            }
        }

        // 4. Saved Data & Backup
        item {
            SectionHeader("Saved Data & Backup", "Stored privately on this phone · encrypted .wpb backup")
            Spacer(Modifier.height(4.dp))
            ExpressiveCard(cornerRadius = 26.dp) {
                Text(
                    "${state.snapshots.size} signal readings · ${state.roamingEvents.size} switches · ${state.heatmapPoints.size} map spots · ${state.devices.size} saved devices",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { haptics.tap(); backupDialogMode = "export" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.Backup, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("Export")
                    }
                    FilledTonalButton(onClick = { haptics.tap(); backupDialogMode = "import" }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp)) {
                        Icon(Icons.Rounded.Restore, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp)); Text("Restore")
                    }
                }
                Spacer(Modifier.height(6.dp))
                FilledTonalButton(onClick = { haptics.tap(); onShareReport() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp)); Text("Share Wi-Fi Report (No Passwords)")
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(onClick = { haptics.blockOrAlert(); onClearLocalHistory() }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Icon(Icons.Rounded.History, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp)); Text("Clear Scan History")
                }
            }
        }
    }

    if (showDryRunDialog) {
        DryRunDiffDialog(
            before = state.routerConfig,
            after = draftConfig,
            onDismiss = { showDryRunDialog = false },
            onApply = {
                showDryRunDialog = false
                haptics.success()
                onApplyWifiConfig(draftConfig)
            }
        )
    }

    if (showRebootDialog) {
        AlertDialog(
            onDismissRequest = { showRebootDialog = false },
            title = { Text("Restart Router?") },
            text = { Text("Everyone on Wi-Fi will lose connection for a minute while the router restarts.") },
            confirmButton = {
                Button(colors = ButtonDefaults.buttonColors(containerColor = waveColors.bad), onClick = { showRebootDialog = false; onRebootRouter() }) { Text("Restart") }
            },
            dismissButton = { TextButton(onClick = { showRebootDialog = false }) { Text("Cancel") } }
        )
    }

    if (showScheduleDialog) {
        AddScheduleDialog(onDismiss = { showScheduleDialog = false }, onSave = { onAddSchedule(it); showScheduleDialog = false })
    }

    backupDialogMode?.let { mode ->
        PassphraseDialog(
            isExport = mode == "export",
            onDismiss = { backupDialogMode = null },
            onConfirm = { pass ->
                backupDialogMode = null
                if (mode == "export") onExportEncryptedBackup(pass) else onImportEncryptedBackup(pass)
            }
        )
    }
}

@Composable
private fun DryRunDiffDialog(
    before: RouterWifiConfig,
    after: RouterWifiConfig,
    onDismiss: () -> Unit,
    onApply: () -> Unit
) {
    val context = LocalContext.current
    val diffs = remember(before, after) { ConfigDiffEngine.diff(before, after) }
    val copyText: (String, String) -> Unit = { label, text ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Preview Changes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (diffs.isEmpty()) {
                    Text("No settings were changed.")
                } else {
                    diffs.forEach { d ->
                        Text("${d.field}: ${d.before.ifBlank { "—" }} → ${d.after}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { copyText("OpenWrt CLI", ConfigDiffEngine.formatOpenWrtTemplate(after)) }, shape = CircleShape) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp)); Text("OpenWrt CLI")
                    }
                    OutlinedButton(onClick = { copyText("JSON Config", ConfigDiffEngine.formatJsonTemplate(after)) }, shape = CircleShape) {
                        Icon(Icons.Rounded.ContentCopy, null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp)); Text("JSON")
                    }
                }
            }
        },
        confirmButton = { Button(onClick = onApply) { Text("Save Changes") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun PassphraseDialog(isExport: Boolean, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isExport) "Save Encrypted Backup" else "Restore Encrypted Backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Enter a password (at least 6 characters) to lock or unlock your .wpb backup file.", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Backup Password") }, visualTransformation = PasswordVisualTransformation(), singleLine = true, shape = RoundedCornerShape(14.dp))
            }
        },
        confirmButton = { Button(onClick = { onConfirm(pass) }, enabled = pass.length >= 6) { Text(if (isExport) "Save File" else "Open File") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AddScheduleDialog(onDismiss: () -> Unit, onSave: (ParentalSchedule) -> Unit) {
    var label by remember { mutableStateOf("Study Hours") }
    var startHour by remember { mutableFloatStateOf(16f) }
    var endHour by remember { mutableFloatStateOf(19f) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Pause Schedule") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Schedule Name") }, singleLine = true, shape = RoundedCornerShape(14.dp))
                Text("Start Time: ${NetworkFormatters.formatScheduleTime(startHour.roundToInt(), 0)}")
                Slider(value = startHour, onValueChange = { startHour = it }, valueRange = 0f..23f)
                Text("End Time: ${NetworkFormatters.formatScheduleTime(endHour.roundToInt(), 0)}")
                Slider(value = endHour, onValueChange = { endHour = it }, valueRange = 0f..23f)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(ParentalSchedule(id = "sched-${UUID.randomUUID().toString().take(8)}", label = label.ifBlank { "Pause Window" }, deviceMacs = emptyList(), startHour = startHour.roundToInt(), startMinute = 0, endHour = endHour.roundToInt(), endMinute = 0, enabled = true))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemePresetSwatchCard(
    preset: ThemePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val bgColor = Color(preset.bgHex)
    val primaryColor = Color(preset.swatchHex)
    val accentColor = Color(preset.accentHex)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "swatchScale"
    )
    val corner by animateDpAsState(
        targetValue = if (pressed) 10.dp else 16.dp,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
        ),
        label = "swatchCorner"
    )
    val swatchShape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Surface(
        modifier = Modifier
            .width(114.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(swatchShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = swatchShape,
        color = bgColor,
        border = BorderStroke(
            width = if (selected) 2.2.dp else 1.dp,
            color = if (selected) primaryColor else primaryColor.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(primaryColor)
                    )
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = primaryColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(primaryColor.copy(alpha = 0.85f))
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = preset.label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFF3F6FA),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (preset == ThemePreset.DEFAULT) "Light / Dark" else "Cyber Dark",
                    fontSize = 10.sp,
                    color = Color(0xFFA9B7C4),
                    maxLines = 1
                )
            }
        }
    }
}
