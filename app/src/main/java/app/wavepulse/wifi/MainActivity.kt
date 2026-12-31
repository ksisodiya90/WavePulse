package app.wavepulse.wifi

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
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
import app.wavepulse.wifi.ui.components.ScanlinesOverlay
import app.wavepulse.wifi.ui.components.SignalFinderSheet
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.haptics.rememberWaveHaptics
import app.wavepulse.wifi.ui.screens.ChannelAnalyzerScreen
import app.wavepulse.wifi.ui.screens.ConfigScreen
import app.wavepulse.wifi.ui.screens.DevicesScreen
import app.wavepulse.wifi.ui.screens.PulseDashboardScreen
import app.wavepulse.wifi.ui.screens.RouterHubScreen
import app.wavepulse.wifi.ui.screens.SpeedTestScreen
import app.wavepulse.wifi.ui.screens.ToolsScreen
import app.wavepulse.wifi.ui.theme.WavePulseTheme
import kotlinx.coroutines.launch
import kotlin.math.hypot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { WavePulseRoot() }
    }
}

private data class QrSheetData(val ssid: String, val password: String, val security: String, val hidden: Boolean = false)

/**
 * Clips content to a growing/shrinking circle centered on the circular Speed Test button.
 */
private class CircularRevealShape(
    private val center: Offset,
    private val radius: Float
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path().apply {
            addOval(Rect(center = center, radius = radius.coerceAtLeast(1f)))
        }
        return Outline.Generic(path)
    }
}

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
    var lastMainTab by remember { mutableStateOf(AppTab.PULSE) }

    // Full-page Speed Test circular reveal state
    var speedTestOpen by remember { mutableStateOf(false) }
    var speedBtnCenter by remember { mutableStateOf(Offset.Zero) }
    var speedBtnRadius by remember { mutableFloatStateOf(90f) }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    LaunchedEffect(state.activeTab) {
        if (state.activeTab != AppTab.CONFIG && state.activeTab != AppTab.SPEED) {
            lastMainTab = state.activeTab
        }
    }

    // Back from top-bar Settings returns smoothly to previous tab
    BackHandler(enabled = state.activeTab == AppTab.CONFIG && !speedTestOpen) {
        haptics.navSelect()
        vm.selectTab(lastMainTab)
    }

    // Back from full-page Speed Test collapses right back into the circular Speed button
    BackHandler(enabled = speedTestOpen) {
        haptics.navSelect()
        speedTestOpen = false
    }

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

    // Wait for persisted theme/UI style from DataStore (~ms) so Frame 1 never flashes default Expressive
    // or runs unintended style transition springs on cold start.
    if (!state.preferencesLoaded) {
        Box(modifier = Modifier.fillMaxSize())
        return
    }

    WavePulseTheme(
        themeMode = state.preferences.themeMode,
        dynamicColor = state.preferences.dynamicColor,
        themePreset = state.preferences.themePreset,
        uiStyle = state.preferences.uiStyle,
        scanlinesEnabled = state.preferences.scanlinesEnabled,
        neonBorderGlow = state.preferences.neonBorderGlow,
        showLiveConsole = state.preferences.showLiveConsole
    ) {
        CompositionLocalProvider(LocalWaveHaptics provides haptics) {
            val pulseListState = rememberLazyListState()
            val routerListState = rememberLazyListState()
            val devicesListState = rememberLazyListState()
            val speedListState = rememberLazyListState()
            val analyzeListState = rememberLazyListState()
            val toolsListState = rememberLazyListState()
            val configListState = rememberLazyListState()
            val activeListState = when (state.activeTab) {
                AppTab.PULSE -> pulseListState
                AppTab.ROUTER, AppTab.DEVICES -> routerListState
                AppTab.ANALYZE -> analyzeListState
                AppTab.TOOLS -> toolsListState
                AppTab.CONFIG -> configListState
                AppTab.SPEED -> pulseListState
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
            LaunchedEffect(state.activeTab, speedTestOpen) {
                chromeVisible = true
                scrollAccum = 0f
            }

            val scrollConnection = remember {
                object : NestedScrollConnection {
                    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                        if (speedTestOpen) return Offset.Zero
                        val dy = available.y
                        if (dy < 0f) {
                            scrollAccum = if (scrollAccum > 0f) dy else scrollAccum + dy
                            if (scrollAccum < -48f && chromeVisible) {
                                chromeVisible = false
                            }
                        } else if (dy > 0f) {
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
            val hasScanFab = state.activeTab == AppTab.ANALYZE
            val contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = statusTop + 88.dp,
                bottom = navBottom + if (hasScanFab) 172.dp else 112.dp
            )

            // Smooth circular reveal expansion & collapse anchored to the circular Speed button
            val revealProgress by animateFloatAsState(
                targetValue = if (speedTestOpen) 1f else 0f,
                animationSpec = tween(durationMillis = 460, easing = FastOutSlowInEasing),
                label = "speedCircularReveal"
            )

            val slideSpec = MaterialTheme.motionScheme.defaultSpatialSpec<IntOffset>()
            val scaleSpec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            val fadeSpec = MaterialTheme.motionScheme.fastEffectsSpec<Float>()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .onSizeChanged { rootSize = it }
                    .nestedScroll(scrollConnection)
            ) {
                AnimatedContent(
                    targetState = state.activeTab,
                    transitionSpec = {
                        when {
                            targetState == AppTab.CONFIG -> {
                                (slideInVertically(slideSpec) { -it / 5 } + fadeIn(fadeSpec) + scaleIn(scaleSpec, initialScale = 0.96f)) togetherWith
                                    (fadeOut(fadeSpec) + scaleOut(scaleSpec, targetScale = 0.97f))
                            }
                            initialState == AppTab.CONFIG -> {
                                (fadeIn(fadeSpec) + scaleIn(scaleSpec, initialScale = 0.97f)) togetherWith
                                    (slideOutVertically(slideSpec) { -it / 5 } + fadeOut(fadeSpec) + scaleOut(scaleSpec, targetScale = 0.96f))
                            }
                            else -> {
                                val dir = if (targetState.ordinal > initialState.ordinal) 1 else -1
                                (slideInHorizontally(slideSpec) { dir * it / 4 } + fadeIn(fadeSpec) + scaleIn(scaleSpec, initialScale = 0.96f)) togetherWith
                                    (slideOutHorizontally(slideSpec) { -dir * it / 4 } + fadeOut(fadeSpec) + scaleOut(scaleSpec, targetScale = 0.97f))
                            }
                        }
                    },
                    label = "expressiveTabTransition"
                ) { tab ->
                    when (tab) {
                        AppTab.PULSE -> PulseDashboardScreen(
                            state = state,
                            listState = pulseListState,
                            contentPadding = contentPadding,
                            onRequestPermissions = requestWifiPermissions,
                            onRunSpeedTestAndOpen = { speedTestOpen = true },
                            onOpenQr = {
                                val cfg = state.routerConfig
                                qrSheet = QrSheetData(cfg.ssid, cfg.password, cfg.security, cfg.hiddenSsid)
                            },
                            onOpenSignalFinder = { showSignalFinder = true },
                            onShareReport = shareDiagnosticReport,
                            onNavigateTab = { target ->
                                if (target == AppTab.SPEED) speedTestOpen = true else vm.selectTab(target)
                            },
                            onScanLan = vm::runLanDiscovery,
                            onRefreshWifi = { vm.refreshAll(userInitiated = true) }
                        )
                        AppTab.ROUTER, AppTab.DEVICES -> RouterHubScreen(
                            state = state,
                            listState = routerListState,
                            contentPadding = contentPadding,
                            onSelectSection = vm::selectRouterSection,
                            onSaveRouterProfile = vm::saveRouterProfile,
                            onDisconnectRouter = vm::disconnectRouter,
                            onDiagnoseRouter = vm::diagnoseRouter,
                            onScanLan = vm::runLanDiscovery,
                            onAddDevice = vm::addDevice,
                            onRemoveDevice = vm::removeDevice,
                            onToggleBlocked = vm::toggleDeviceBlocked,
                            onSetBandwidthLimit = vm::setBandwidthLimit,
                            onPauseDevice = vm::pauseDevice,
                            onUpdateMeta = vm::updateDeviceMeta,
                            onWakeDevice = vm::wakeDevice,
                            onPortScanDevice = { ip -> vm.selectTab(AppTab.TOOLS); vm.runPortScan(ip) },
                            onApplyWifiConfig = vm::applyRouterConfig,
                            onSetGuestWifiEnabled = vm::setGuestWifiEnabled,
                            onRollbackConfig = vm::rollbackConfig,
                            onSuggestWifiProfile = vm::suggestWifiProfile,
                            onRebootRouter = vm::rebootRouter,
                            onShareQr = { s, p, sec, h -> qrSheet = QrSheetData(s, p, sec, h) },
                            onToggleSchedule = vm::toggleSchedule,
                            onAddSchedule = vm::addSchedule,
                            onDeleteSchedule = vm::deleteSchedule,
                            onShowMessage = vm::showExternalMessage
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
                            onRunTraceroute = vm::runTraceroute,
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
                            onBack = { vm.selectTab(lastMainTab) },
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
                            onHapticIntensityChange = vm::updateHapticIntensity,
                            onThemePresetChange = vm::updateThemePreset,
                            onUiStyleChange = vm::updateUiStyle,
                            onScanlinesChange = vm::updateScanlines,
                            onNeonBorderGlowChange = vm::updateNeonBorderGlow,
                            onShowLiveConsoleChange = vm::updateShowLiveConsole,
                            onOpenRouterHub = { vm.selectTab(AppTab.ROUTER) }
                        )
                        AppTab.SPEED -> PulseDashboardScreen(
                            state = state,
                            listState = pulseListState,
                            contentPadding = contentPadding,
                            onRequestPermissions = requestWifiPermissions,
                            onRunSpeedTestAndOpen = { speedTestOpen = true },
                            onOpenQr = {
                                val cfg = state.routerConfig
                                qrSheet = QrSheetData(cfg.ssid, cfg.password, cfg.security, cfg.hiddenSsid)
                            },
                            onOpenSignalFinder = { showSignalFinder = true },
                            onShareReport = shareDiagnosticReport,
                            onNavigateTab = { target ->
                                if (target == AppTab.SPEED) speedTestOpen = true else vm.selectTab(target)
                            },
                            onScanLan = vm::runLanDiscovery,
                            onRefreshWifi = { vm.refreshAll(userInitiated = true) }
                        )
                    }
                }

                FloatingTopBar(
                    ssid = state.wifiInfo?.ssid ?: "WavePulse",
                    subtitle = state.wifiInfo?.let {
                        val chText = if (it.channel > 0) "Ch ${it.channel}" else "${it.frequencyMhz} MHz"
                        "${it.band.label} · $chText · ${it.rssiDbm} dBm"
                    } ?: if (!state.readiness.isWifiEnabled) "Wi-Fi is off" else "Not connected",
                    badge = state.dataSourceBadge,
                    isScanning = state.isScanning,
                    scrolled = isScrolled,
                    settingsOpen = state.activeTab == AppTab.CONFIG,
                    visible = chromeVisible && !speedTestOpen,
                    onRefreshClick = { vm.refreshAll(userInitiated = true) },
                    onSettingsClick = {
                        if (state.activeTab == AppTab.CONFIG) vm.selectTab(lastMainTab)
                        else vm.selectTab(AppTab.CONFIG)
                    },
                    modifier = Modifier.align(Alignment.TopCenter)
                )

                if (state.activeTab == AppTab.ANALYZE) {
                    PinnedScanFab(
                        label = "Scan Networks",
                        isScanning = state.isScanning,
                        visible = chromeVisible && !speedTestOpen,
                        onClick = { vm.refreshAll(userInitiated = true) },
                        modifier = Modifier.align(Alignment.BottomEnd)
                    )
                }

                FloatingNavBar(
                    activeTab = state.activeTab,
                    deviceCount = state.devices.count { !it.isBlocked },
                    isSpeedTesting = state.speedTest.running || state.localThroughput.running,
                    speedOpen = speedTestOpen,
                    visible = chromeVisible,
                    onTabSelected = { target ->
                        speedTestOpen = false
                        vm.selectTab(target)
                    },
                    onSpeedClick = { speedTestOpen = true },
                    onSpeedButtonPositioned = { center, radius ->
                        speedBtnCenter = center
                        speedBtnRadius = radius
                    },
                    modifier = Modifier.align(Alignment.BottomCenter)
                )

                // Full-Page Speed Test Overlay expanding from & collapsing back into the circular Speed button
                if (speedTestOpen || revealProgress > 0.005f) {
                    val fallbackCenter = Offset(
                        x = (rootSize.width - 110f).coerceAtLeast(0f),
                        y = (rootSize.height - 110f).coerceAtLeast(0f)
                    )
                    val origin = if (speedBtnCenter != Offset.Zero) speedBtnCenter else fallbackCenter
                    val maxRadius = hypot(
                        maxOf(origin.x, rootSize.width - origin.x),
                        maxOf(origin.y, rootSize.height - origin.y)
                    ).coerceAtLeast(speedBtnRadius + 1f)
                    val currentRadius = speedBtnRadius + (maxRadius - speedBtnRadius) * revealProgress
                    val morphBg = lerp(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.background,
                        (revealProgress / 0.36f).coerceIn(0f, 1f)
                    )
                    val innerAlpha = ((revealProgress - 0.14f) / 0.44f).coerceIn(0f, 1f)
                    val innerScale = 0.94f + 0.06f * revealProgress

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircularRevealShape(center = origin, radius = currentRadius))
                            .background(morphBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    alpha = innerAlpha
                                    scaleX = innerScale
                                    scaleY = innerScale
                                }
                        ) {
                            SpeedTestScreen(
                                state = state,
                                listState = speedListState,
                                onBack = { speedTestOpen = false },
                                onRunSpeedTest = vm::runSpeedTest,
                                onRunLocalThroughput = vm::runLocalThroughput,
                                onRunDnsBenchmark = vm::runDnsBenchmark,
                                onPingTargetChange = vm::setPingTarget,
                                onTogglePing = vm::togglePingMonitor,
                                onShareReport = shareDiagnosticReport
                            )
                        }
                    }
                }

                if (state.preferences.scanlinesEnabled) {
                    ScanlinesOverlay()
                }

                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(
                            bottom = navBottom + if (!speedTestOpen && chromeVisible) {
                                if (hasScanFab) 160.dp else 96.dp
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
