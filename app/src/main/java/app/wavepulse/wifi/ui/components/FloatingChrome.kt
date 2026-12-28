package app.wavepulse.wifi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.DataSourceBadge
import app.wavepulse.wifi.model.UiStyle
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import app.wavepulse.wifi.ui.theme.LocalWaveStyle

/**
 * Material 3 Expressive Floating Top Bar with Settings integrated cleanly in the bar:
 * [Wi-Fi Cookie Icon] [SSID + Status dot/subtitle] [Refresh Morph Pill] [Settings Morph Pill]
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingTopBar(
    ssid: String,
    subtitle: String,
    badge: DataSourceBadge,
    isScanning: Boolean,
    scrolled: Boolean,
    settingsOpen: Boolean = false,
    visible: Boolean = true,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val style = LocalWaveStyle.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme

    var refreshTurns by remember { mutableFloatStateOf(0f) }

    val hideProgress by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "topBarHide"
    )
    val rawElevation by animateDpAsState(
        targetValue = if (style.isCyber) 2.dp else if (scrolled) 10.dp else 4.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "topBarElevation"
    )
    val elevation = rawElevation.coerceAtLeast(0.dp)
    val rawHorizontalPad by animateDpAsState(
        targetValue = if (scrolled) 12.dp else 14.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "topBarPad"
    )
    val horizontalPad = rawHorizontalPad.coerceAtLeast(0.dp)
    val refreshAngle by animateFloatAsState(
        targetValue = refreshTurns,
        animationSpec = motion.slowSpatialSpec(),
        label = "refreshSpin"
    )
    val settingsAngle by animateFloatAsState(
        targetValue = if (settingsOpen) 60f else 0f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "settingsSpin"
    )

    val dotColor = when (badge) {
        DataSourceBadge.LIVE, DataSourceBadge.ROUTER -> waveColors.good
        DataSourceBadge.LIMITED -> waveColors.warn
        DataSourceBadge.OFFLINE -> waveColors.bad
    }
    val barShape = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> CircleShape
        UiStyle.TACTICAL -> RoundedCornerShape(10.dp)
        UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
    }
    val barBorderColor = when {
        style.neonBorderGlow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        style.isCyber -> waveColors.floatingBorder
        style.showHudDecor -> MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = -hideProgress * (size.height + 36f)
                alpha = (1f - hideProgress * 1.1f).coerceIn(0f, 1f)
            }
            .statusBarsPadding()
            .padding(horizontal = horizontalPad, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = barShape,
            color = waveColors.floatingSurface,
            tonalElevation = elevation,
            shadowElevation = elevation,
            border = BorderStroke(style.borderWidth, barBorderColor)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(
                            when (style.uiStyle) {
                                UiStyle.EXPRESSIVE -> MaterialShapes.Cookie9Sided.toShape()
                                UiStyle.TACTICAL -> RoundedCornerShape(6.dp)
                                UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
                            }
                        )
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .then(
                            if (style.showHudDecor) {
                                Modifier.border(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                                    if (style.isTactical) RoundedCornerShape(6.dp) else RoundedCornerShape(2.dp)
                                )
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = if (style.isCyber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (settingsOpen) {
                            if (style.showHudDecor) "SETTINGS" else "Settings"
                        } else ssid,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (style.isCyber && !settingsOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(if (style.useMono) RoundedCornerShape(1.dp) else CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = if (settingsOpen) "Tap Settings again to close"
                            else if (style.showHudDecor) "${badge.label.uppercase()} // $subtitle"
                            else "${badge.label} · $subtitle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Expressive Refresh Action
                TopBarMorphButton(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    contentColor = if (style.isCyber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                    onClick = {
                        haptics.pulseWave()
                        refreshTurns += 360f
                        onRefreshClick()
                    }
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            strokeWidth = 2.5.dp,
                            color = if (style.isCyber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(19.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh Wi-Fi",
                            tint = if (style.isCyber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier
                                .size(21.dp)
                                .rotate(refreshAngle)
                        )
                    }
                }

                Spacer(Modifier.width(6.dp))

                // Expressive Settings Action (moved cleanly from bottom bar!)
                val settingsBg by animateColorAsState(
                    targetValue = if (settingsOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    animationSpec = motion.fastEffectsSpec(),
                    label = "settingsBg"
                )
                val settingsFg by animateColorAsState(
                    targetValue = if (settingsOpen) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    animationSpec = motion.fastEffectsSpec(),
                    label = "settingsFg"
                )
                TopBarMorphButton(
                    containerColor = settingsBg,
                    contentColor = settingsFg,
                    onClick = {
                        haptics.navSelect()
                        onSettingsClick()
                    }
                ) {
                    Icon(
                        imageVector = if (settingsOpen) Icons.Rounded.Settings else Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = settingsFg,
                        modifier = Modifier
                            .size(21.dp)
                            .rotate(settingsAngle)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TopBarMorphButton(
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val style = LocalWaveStyle.current
    val motion = MaterialTheme.motionScheme
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = motion.fastSpatialSpec(),
        label = "topBtnScale"
    )
    val targetCorner = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> if (pressed) 12.dp else 20.dp
        UiStyle.TACTICAL -> if (pressed) 4.dp else 7.dp
        UiStyle.TERMINAL -> 2.dp
    }
    val corner by animateDpAsState(
        targetValue = targetCorner,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "topBtnCorner"
    )
    val btnShape = RoundedCornerShape(corner.coerceAtLeast(0.dp))
    Surface(
        modifier = Modifier
            .size(40.dp)
            .scale(scale)
            .clip(btnShape)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        shape = btnShape,
        color = containerColor,
        contentColor = contentColor,
        border = if (style.showHudDecor || style.neonBorderGlow) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = if (style.neonBorderGlow) 0.55f else 0.30f))
        } else null
    ) {
        Box(contentAlignment = Alignment.Center) {
            content()
        }
    }
}

/**
 * Context-aware pinned Scan Floating Action Button positioned in the thumb zone above the bottom bar.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PinnedScanFab(
    label: String,
    isScanning: Boolean,
    visible: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalWaveStyle.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme
    val hideProgress by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "fabHide"
    )
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = motion.fastSpatialSpec(),
        label = "fabPressScale"
    )
    val targetCorner = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> if (pressed) 14.dp else 22.dp
        UiStyle.TACTICAL -> if (pressed) 4.dp else 8.dp
        UiStyle.TERMINAL -> 2.dp
    }
    val fabCorner by animateDpAsState(
        targetValue = targetCorner,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "fabCorner"
    )
    ExtendedFloatingActionButton(
        onClick = {
            if (!isScanning && visible) {
                haptics.pulseWave()
                onClick()
            }
        },
        interactionSource = interaction,
        shape = RoundedCornerShape(fabCorner.coerceAtLeast(0.dp)),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = if (style.isCyber) 4.dp else 8.dp),
        modifier = modifier
            .graphicsLayer {
                translationY = hideProgress * (size.height + 260f)
                scaleX = (1f - hideProgress * 0.12f) * pressScale
                scaleY = (1f - hideProgress * 0.12f) * pressScale
                alpha = (1f - hideProgress * 1.15f).coerceIn(0f, 1f)
            }
            .navigationBarsPadding()
            .padding(end = 18.dp, bottom = 92.dp),
        icon = {
            if (isScanning) {
                CircularProgressIndicator(
                    strokeWidth = 2.5.dp,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Radar,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
            }
        },
        text = {
            Text(
                text = when {
                    isScanning -> if (style.showHudDecor) "SCANNING…" else "Scanning…"
                    style.showHudDecor -> label.uppercase()
                    else -> label
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    )
}

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isPrime: Boolean = false
)

// 4-tab floating navigation pill (Speed Test is the detached big circular button at the end)
private val NavDestinations = listOf(
    NavDestination(AppTab.PULSE, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(AppTab.ROUTER, Icons.Rounded.Router, Icons.Outlined.Router),
    NavDestination(AppTab.ANALYZE, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    NavDestination(AppTab.TOOLS, Icons.Rounded.Build, Icons.Outlined.Build)
)

/**
 * Floating bottom dock:
 * [ Home · Devices · Channels · Tools ]   (  Speed  )
 * The big circular Speed Test button sits last on the right and reports its resting
 * root coordinates so the full-page Speed Test screen can expand from and shrink back into it.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavBar(
    activeTab: AppTab,
    deviceCount: Int,
    isSpeedTesting: Boolean = false,
    speedOpen: Boolean = false,
    visible: Boolean = true,
    onTabSelected: (AppTab) -> Unit,
    onSpeedClick: () -> Unit,
    onSpeedButtonPositioned: (center: Offset, radius: Float) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val style = LocalWaveStyle.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme
    val hideProgress by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "navBarHide"
    )
    val dockShape = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> RoundedCornerShape(32.dp)
        UiStyle.TACTICAL -> RoundedCornerShape(10.dp)
        UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
    }
    val dockBorder = when {
        style.neonBorderGlow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
        style.isCyber -> waveColors.floatingBorder
        style.showHudDecor -> MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)
        else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = hideProgress * (size.height + 48f)
                alpha = (1f - hideProgress * 1.1f).coerceIn(0f, 1f)
            }
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 4-Tab Floating Pill
        Surface(
            modifier = Modifier.weight(1f),
            shape = dockShape,
            color = waveColors.floatingSurface,
            tonalElevation = if (style.isCyber) 2.dp else 10.dp,
            shadowElevation = if (style.isCyber) 4.dp else 12.dp,
            border = BorderStroke(style.borderWidth, dockBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavDestinations.forEach { dest ->
                    val selected = dest.tab == activeTab
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()

                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.90f else if (selected) 1.02f else 1f,
                        animationSpec = motion.fastSpatialSpec(),
                        label = "navScale"
                    )
                    val iconPop by animateFloatAsState(
                        targetValue = if (selected) 1.10f else 1f,
                        animationSpec = motion.fastSpatialSpec(),
                        label = "navIconPop"
                    )
                    val targetCorner = when (style.uiStyle) {
                        UiStyle.EXPRESSIVE -> if (pressed) 14.dp else 26.dp
                        UiStyle.TACTICAL -> if (pressed) 4.dp else 7.dp
                        UiStyle.TERMINAL -> 2.dp
                    }
                    val cornerRadius by animateDpAsState(
                        targetValue = targetCorner,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
                        label = "navCorner"
                    )
                    val itemShape = RoundedCornerShape(cornerRadius.coerceAtLeast(0.dp))
                    val pillColor by animateColorAsState(
                        targetValue = when {
                            selected && style.isCyber -> MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                            selected -> MaterialTheme.colorScheme.secondaryContainer
                            else -> Color.Transparent
                        },
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navPill"
                    )
                    val pillBorder by animateColorAsState(
                        targetValue = when {
                            selected && style.isCyber -> MaterialTheme.colorScheme.primary.copy(alpha = if (style.neonBorderGlow) 0.85f else 0.58f)
                            selected -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                            else -> Color.Transparent
                        },
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navPillBorder"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = when {
                            selected && style.isCyber -> MaterialTheme.colorScheme.primary
                            selected -> MaterialTheme.colorScheme.onSecondaryContainer
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f)
                        },
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navInk"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .scale(pressScale)
                            .clip(itemShape)
                            .background(pillColor)
                            .border(1.dp, pillBorder, itemShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                if (!selected) {
                                    haptics.navSelect()
                                    onTabSelected(dest.tab)
                                } else {
                                    haptics.tap()
                                }
                            }
                            .padding(vertical = 8.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.tab.label,
                                    tint = contentColor,
                                    modifier = Modifier
                                        .size(23.dp)
                                        .scale(iconPop)
                                )
                                if (dest.tab == AppTab.ROUTER && deviceCount > 0) {
                                    val countText = if (deviceCount > 99) "99+" else "$deviceCount"
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 9.dp, y = (-5).dp)
                                            .clip(if (style.useMono) RoundedCornerShape(2.dp) else CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                            .padding(horizontal = 4.dp, vertical = 1.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = countText,
                                            fontSize = 9.sp,
                                            lineHeight = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                            Text(
                                text = if (style.showHudDecor) dest.tab.label.uppercase() else dest.tab.label,
                                fontSize = if (style.useMono) 10.sp else 11.5.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Detached Big Circular Prime Speed Test Button (always circular so reveal morph matches cleanly)
        val speedInteraction = remember { MutableInteractionSource() }
        val speedPressed by speedInteraction.collectIsPressedAsState()
        val speedScale by animateFloatAsState(
            targetValue = if (speedPressed) 0.88f else if (speedOpen) 1.04f else 1f,
            animationSpec = motion.fastSpatialSpec(),
            label = "speedCircleScale"
        )
        Surface(
            modifier = Modifier
                .size(62.dp)
                .onGloballyPositioned { coords ->
                    // Capture resting center while dock is visible so circular reveal stays exact
                    if (visible && hideProgress < 0.05f) {
                        val pos = coords.positionInRoot()
                        val sz = coords.size
                        onSpeedButtonPositioned(
                            Offset(pos.x + sz.width / 2f, pos.y + sz.height / 2f),
                            minOf(sz.width, sz.height) / 2f
                        )
                    }
                }
                .scale(speedScale)
                .clip(CircleShape)
                .clickable(
                    interactionSource = speedInteraction,
                    indication = null
                ) {
                    haptics.pulseWave()
                    onSpeedClick()
                },
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            tonalElevation = if (style.isCyber) 4.dp else 10.dp,
            shadowElevation = if (style.isCyber) 8.dp else 14.dp,
            border = BorderStroke(
                if (style.neonBorderGlow) 2.2.dp else 1.5.dp,
                if (style.isCyber) MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f)
                else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isSpeedTesting) {
                    CircularProgressIndicator(
                        strokeWidth = 2.8.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = "Open Speed Test",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(29.dp)
                    )
                }
            }
        }
    }
}
