package app.wavepulse.wifi

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.wavepulse.wifi.domain.DiagnosticReportBuilder
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.ui.WavePulseViewModel
import app.wavepulse.wifi.ui.components.FloatingNavBar
import app.wavepulse.wifi.ui.components.FloatingTopBar
import app.wavepulse.wifi.ui.components.PinnedScanFab
import app.wavepulse.wifi.ui.components.QrShareSheet
import app.wavepulse.wifi.ui.components.SignalFinderSheet
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.haptics.rememberWaveHaptics
import app.wavepulse.wifi.ui.screens.ChannelAnalyzerScreen
import app.wavepulse.wifi.ui.screens.ConfigScreen
import app.wavepulse.wifi.ui.screens.DevicesScreen
import app.wavepulse.wifi.ui.screens.PulseDashboardScreen
import app.wavepulse.wifi.ui.screens.ToolsScreen
import app.wavepulse.wifi.ui.theme.WavePulseTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WavePulseRoot() }
    }
}

private data class QrSheetData(val ssid: String, val password: String, val security: String, val hidden: Boolean = false)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun WavePulseRoot(vm: WavePulseViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by vm.uiState.collectAsStateWithLifecycle()
    val haptics = rememberWaveHaptics(state.preferences.hapticIntensity)
    val snackbarHostState = remember { SnackbarHostState() }
    var qrSheet by remember { mutableStateOf<QrSheetData?>(null) }
    var pendingBackupPass by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { vm.onPermissionsChanged() }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val pass = pendingBackupPass
        pendingBackupPass = ""
        if (uri != null && pass.length >= 6) {
            scope.launch {
                val res = vm.buildEncryptedBackupString(pass)
                res.onSuccess { text ->
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
                    }.onSuccess { vm.showExternalMessage("Encrypted backup exported") }
                        .onFailure { vm.showExternalMessage("Export write failed: ${it.message}") }
                }.onFailure { vm.showExternalMessage("Export failed: ${it.message}") }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val pass = pendingBackupPass
        pendingBackupPass = ""
        if (uri != null && pass.length >= 6) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()?.let { encoded ->
                vm.restoreEncryptedBackup(encoded, pass)
            } ?: vm.showExternalMessage("Could not read backup file")
        }
    }

    val requestWifiPermissions: () -> Unit = {
        val perms = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
            }
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    LaunchedEffect(state.toastMessage) {
        val msg = state.toastMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        vm.clearToast()
    }

    WavePulseTheme(themeMode = state.preferences.themeMode, dynamicColor = state.preferences.dynamicColor) {
        CompositionLocalProvider(LocalWaveHaptics provides haptics) {
            val pulseListState = rememberLazyListState()
            val devicesListState = rememberLazyListState()
            val analyzeListState = rememberLazyListState()
            val toolsListState = rememberLazyListState()
            val configListState = rememberLazyListState()
            val activeListState = when (state.activeTab) {
                AppTab.PULSE -> pulseListState
                AppTab.DEVICES -> devicesListState
                AppTab.ANALYZE -> analyzeListState
                AppTab.TOOLS -> toolsListState
                AppTab.CONFIG -> configListState
            }
            var showSignalFinder by remember { mutableStateOf(false) }
            var chromeVisible by remember { mutableStateOf(true) }
            var scrollAccum by remember { mutableFloatStateOf(0f) }

            val isScrolled by remember(activeListState) {
                derivedStateOf { activeListState.firstVisibleItemIndex > 0 || activeListState.firstVisibleItemScrollOffset > 16 }
            }
            val atTop by remember(activeListState) {
                derivedStateOf { activeListState.firstVisibleItemIndex == 0 && activeListState.firstVisibleItemScrollOffset <= 4 }
            }
            LaunchedEffect(state.activeTab, atTop) {
                if (atTop) {
                    chromeVisible = true
                    scrollAccum = 0f
                }
            }
            LaunchedEffect(state.activeTab) {
                chromeVisible = true
                scrollAccum = 0f
            }

            val scrollConnection = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        val dy = available.y
                        if (dy < 0f) {
                            // Scrolling down to view lower items
                            scrollAccum = if (scrollAccum > 0f) dy else scrollAccum + dy
                            if (scrollAccum < -48f && chromeVisible) {
                                chromeVisible = false
                            }
                        } else if (dy > 0f) {
                            // Scrolling up toward top items
                            scrollAccum = if (scrollAccum < 0f) dy else scrollAccum + dy
                            if (scrollAccum > 24f && !chromeVisible) {
                                chromeVisible = true
                            }
                        }
                        return Offset.Zero
                    }
                }
            }

            val shareDiagnosticReport: () -> Unit = {
                val rec = state.channelScores5.firstOrNull { it.isRecommended }
                    ?.let { "5 GHz Channel ${it.channel}" }
                    ?: state.channelScores24.firstOrNull { it.isRecommended }?.let { "2.4 GHz Channel ${it.channel}" }
                val report = DiagnosticReportBuilder.buildShareableReport(
                    wifi = state.wifiInfo,
                    health = state.healthReport,
                    deviceCount = state.devices.size,
                    nearbyCount = state.nearbyNetworks.size,
                    recommendedChannel = rec,
                    lastSpeed = state.preferences.speedHistory.firstOrNull()
                )
                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "WavePulse Wi-Fi Report")
                    putExtra(Intent.EXTRA_TEXT, report)
                }
                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share Wi-Fi Report")) }
            }

            val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            val hasScanFab = state.activeTab == AppTab.DEVICES || state.activeTab == AppTab.ANALYZE
            val contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 88.dp,
                bottom = navBottom + if (hasScanFab) 168.dp else 108.dp
            )
            val tabEffectsSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .nestedScroll(scrollConnection)
            ) {
                AnimatedContent(
                    targetState = state.activeTab,
                    transitionSpec = { fadeIn(tabEffectsSpec) togetherWith fadeOut(tabEffectsSpec) },
                    label = "tabTransition"
                ) { tab ->
                    when (tab) {
                        AppTab.PULSE -> PulseDashboardScreen(
                            state = state,
                            listState = pulseListState,
                            contentPadding = contentPadding,
                            onRequestPermissions = requestWifiPermissions,
                            onRunSpeedTestAndOpen = { vm.selectTab(AppTab.TOOLS) },
                            onOpenQr = {
                                val cfg = state.routerConfig
                                qrSheet = QrSheetData(cfg.ssid, cfg.password, cfg.security, cfg.hiddenSsid)
                            },
                            onOpenSignalFinder = { showSignalFinder = true },
                            onShareReport = shareDiagnosticReport,
                            onNavigateTab = vm::selectTab,
                            onScanLan = vm::runLanDiscovery,
                            onRefreshWifi = { vm.refreshAll(userInitiated = true) }
                        )
                        AppTab.DEVICES -> DevicesScreen(
                            state = state,
                            listState = devicesListState,
                            contentPadding = contentPadding,
                            onScanLan = vm::runLanDiscovery,
                            onAddDevice = vm::addDevice,
                            onRemoveDevice = vm::removeDevice,
                            onToggleBlocked = vm::toggleDeviceBlocked,
                            onSetBandwidthLimit = vm::setBandwidthLimit,
                            onPauseDevice = vm::pauseDevice,
                            onUpdateMeta = vm::updateDeviceMeta,
                            onWakeDevice = vm::wakeDevice,
                            onPortScanDevice = { ip -> vm.selectTab(AppTab.TOOLS); vm.runPortScan(ip) }
                        )
                        AppTab.ANALYZE -> ChannelAnalyzerScreen(
                            state = state,
                            listState = analyzeListState,
                            contentPadding = contentPadding,
                            onApplyRecommendedChannel = vm::applyRecommendedChannel,
                            onOpenSignalFinder = { showSignalFinder = true },
                            onRecordHeatmapPoint = vm::recordHeatmapPoint,
                            onChangeFloorPlan = vm::setActiveFloorPlan,
                            onClearHeatmap = vm::clearActiveHeatmap
                        )
                        AppTab.TOOLS -> ToolsScreen(
                            state = state,
                            listState = toolsListState,
                            contentPadding = contentPadding,
                            onRunLocalThroughput = vm::runLocalThroughput,
                            onRunTraceroute = vm::runTraceroute,
                            onRunSpeedTest = vm::runSpeedTest,
                            onPingTargetChange = vm::setPingTarget,
                            onTogglePing = vm::togglePingMonitor,
                            onClearOutages = vm::clearOutageLog,
                            onPortScanTargetChange = vm::setPortScanTarget,
                            onRunPortScan = { vm.runPortScan() },
                            onDnsQueryChange = vm::setDnsQuery,
                            onRunDnsLookup = vm::runDnsLookup,
                            onRunDnsBenchmark = vm::runDnsBenchmark,
                            onShareProfileQr = { p -> qrSheet = QrSheetData(p.ssid, p.password, p.security, p.hidden) }
                        )
                        AppTab.CONFIG -> ConfigScreen(
                            state = state,
                            listState = configListState,
                            contentPadding = contentPadding,
                            onApplyWifiConfig = vm::applyRouterConfig,
                            onRollbackConfig = vm::rollbackConfig,
                            onSuggestWifiProfile = vm::suggestWifiProfile,
                            onRebootRouter = vm::rebootRouter,
                            onSaveRouterProfile = vm::saveRouterProfile,
                            onShareGuestQr = { s, p -> qrSheet = QrSheetData(s, p, "WPA2") },
                            onShareReport = shareDiagnosticReport,
                            onExportEncryptedBackup = { pass ->
                                pendingBackupPass = pass
                                exportLauncher.launch("wavepulse-backup.wpb")
                            },
                            onImportEncryptedBackup = { pass ->
                                pendingBackupPass = pass
                                importLauncher.launch(arrayOf("*/*"))
                            },
                            onClearLocalHistory = vm::clearLocalHistory,
                            onToggleSchedule = vm::toggleSchedule,
                            onAddSchedule = vm::addSchedule,
                            onDeleteSchedule = vm::deleteSchedule,
                            onThemeModeChange = vm::updateThemeMode,
                            onDynamicColorChange = vm::updateDynamicColor,
                            onHapticIntensityChange = vm::updateHapticIntensity
                        )
                    }
                }

                FloatingTopBar(
                    ssid = state.wifiInfo?.ssid ?: "WavePulse",
                    subtitle = state.wifiInfo?.let {
                        val signalWord = when {
                            it.rssiDbm >= -60 -> "Strong"
                            it.rssiDbm >= -72 -> "Good"
                            else -> "Weak"
                        }
                        val chText = if (it.channel > 0) "Channel ${it.channel}" else "${it.frequencyMhz} MHz"
                        "${it.band.label} · $chText · $signalWord"
                    } ?: if (!state.readiness.isWifiEnabled) "Wi-Fi is turned off" else "Not connected to Wi-Fi",
                    badge = state.dataSourceBadge,
                    isScanning = state.isScanning,
                    scrolled = isScrolled,
                    visible = chromeVisible,
                    onBadgeClick = { vm.selectTab(AppTab.CONFIG) },
                    onRefreshClick = { vm.refreshAll(userInitiated = true) },
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = navBottom + if (chromeVisible) {
                                if (hasScanFab) 156.dp else 94.dp
                            } else 24.dp,
                            start = 20.dp,
                            end = 20.dp
                        )
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        shape = RoundedCornerShape(20.dp),
                        containerColor = MaterialTheme.colorScheme.inverseSurface,
                        contentColor = MaterialTheme.colorScheme.inverseOnSurface
                    )
                }

                if (state.activeTab == AppTab.DEVICES) {
                    PinnedScanFab(
                        label = "Scan Devices",
                        isScanning = state.isScanning,
                        visible = chromeVisible,
                        onClick = vm::runLanDiscovery,
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                } else if (state.activeTab == AppTab.ANALYZE) {
                    PinnedScanFab(
                        label = "Scan Networks",
                        isScanning = state.isScanning,
                        visible = chromeVisible,
                        onClick = { vm.refreshAll(userInitiated = true) },
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }

                FloatingNavBar(
                    activeTab = state.activeTab,
                    deviceCount = state.devices.count { !it.isBlocked },
                    visible = chromeVisible,
                    onTabSelected = vm::selectTab,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                if (showSignalFinder) {
                    SignalFinderSheet(
                        wifi = state.wifiInfo,
                        onDismiss = { showSignalFinder = false }
                    )
                }

                qrSheet?.let { qr ->
                    QrShareSheet(
                        ssid = qr.ssid,
                        password = qr.password,
                        security = qr.security,
                        hidden = qr.hidden,
                        onDismiss = { qrSheet = null },
                        onCopied = { msg -> qrSheet = null; vm.showExternalMessage(msg) }
                    )
                }
            }
        }
    }
}
