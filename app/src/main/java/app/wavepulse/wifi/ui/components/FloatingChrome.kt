package app.wavepulse.wifi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.DataSourceBadge
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors

/**
 * Simplified, high-contrast Floating Top Bar:
 * [Wi-Fi icon] [Network Name + Band/Signal] [Status Pill] [Refresh Pill]
 * Theme switching lives cleanly in Settings so the top bar stays spacious and readable.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingTopBar(
    ssid: String,
    subtitle: String,
    badge: DataSourceBadge,
    isScanning: Boolean,
    scrolled: Boolean,
    visible: Boolean = true,
    onBadgeClick: () -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme

    val hideProgress by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "topBarHide"
    )
    val elevation by animateDpAsState(
        targetValue = if (scrolled) 10.dp else 4.dp,
        animationSpec = motion.defaultSpatialSpec(),
        label = "topBarElevation"
    )
    val horizontalPad by animateDpAsState(
        targetValue = if (scrolled) 12.dp else 14.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "topBarPad"
    )

    val badgeContainer = when (badge) {
        DataSourceBadge.LIVE, DataSourceBadge.ROUTER -> waveColors.goodContainer
        DataSourceBadge.LIMITED -> waveColors.warnContainer
        DataSourceBadge.OFFLINE -> waveColors.badContainer
    }
    val badgeContent = when (badge) {
        DataSourceBadge.LIVE, DataSourceBadge.ROUTER -> waveColors.onGoodContainer
        DataSourceBadge.LIMITED -> waveColors.warn
        DataSourceBadge.OFFLINE -> waveColors.bad
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = -hideProgress * (size.height + 32f)
                alpha = (1f - hideProgress * 1.1f).coerceIn(0f, 1f)
            }
            .statusBarsPadding()
            .padding(horizontal = horizontalPad, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = waveColors.floatingSurface,
            tonalElevation = elevation,
            shadowElevation = elevation,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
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
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ssid,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = badgeContainer,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            haptics.tap()
                            onBadgeClick()
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(badgeContent)
                        )
                        Text(
                            text = badge.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeContent,
                            maxLines = 1
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    onClick = {
                        haptics.pulseWave()
                        onRefreshClick()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isScanning) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(19.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Refresh Wi-Fi",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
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
    val haptics = LocalWaveHaptics.current
    val hideProgress by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "fabHide"
    )
    ExtendedFloatingActionButton(
        onClick = {
            if (!isScanning && visible) {
                haptics.pulseWave()
                onClick()
            }
        },
        shape = RoundedCornerShape(22.dp),
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
        modifier = modifier
            .graphicsLayer {
                translationY = hideProgress * (size.height + 260f)
                scaleX = 1f - hideProgress * 0.12f
                scaleY = 1f - hideProgress * 0.12f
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
                text = if (isScanning) "Scanning…" else label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    )
}

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NavDestinations = listOf(
    NavDestination(AppTab.PULSE, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(AppTab.DEVICES, Icons.Rounded.Devices, Icons.Outlined.Devices),
    NavDestination(AppTab.ANALYZE, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    NavDestination(AppTab.TOOLS, Icons.Rounded.Build, Icons.Outlined.Build),
    NavDestination(AppTab.CONFIG, Icons.Rounded.Settings, Icons.Outlined.Settings)
)

/**
 * High-contrast Material 3 Expressive Floating Navigation Bar with clearly identifiable
 * icons, bold active pill outline, numeric device count badge, and readable tab names.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavBar(
    activeTab: AppTab,
    deviceCount: Int,
    visible: Boolean = true,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme
    val hideProgress by animateFloatAsState(
        targetValue = if (visible) 0f else 1f,
        animationSpec = motion.defaultSpatialSpec(),
        label = "navBarHide"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = hideProgress * (size.height + 40f)
                alpha = (1f - hideProgress * 1.1f).coerceIn(0f, 1f)
            }
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(30.dp),
            color = waveColors.floatingSurface,
            tonalElevation = 10.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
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
                        targetValue = if (pressed) 0.92f else 1f,
                        animationSpec = motion.fastSpatialSpec(),
                        label = "navScale"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navPill"
                    )
                    val pillBorder by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else Color.Transparent,
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navPillBorder"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f),
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navInk"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .scale(pressScale)
                            .clip(RoundedCornerShape(24.dp))
                            .background(pillColor)
                            .border(1.dp, pillBorder, RoundedCornerShape(24.dp))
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
                            Box {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(23.dp)
                                )
                                if (dest.tab == AppTab.DEVICES && deviceCount > 0) {
                                    val countText = if (deviceCount > 99) "99+" else "$deviceCount"
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 9.dp, y = (-5).dp)
                                            .clip(CircleShape)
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
                                text = dest.tab.label,
                                fontSize = 11.5.sp,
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
    }
}
