package app.wavepulse.wifi.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.model.AppTab
import app.wavepulse.wifi.model.DataSourceBadge
import app.wavepulse.wifi.model.ThemeMode
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors

/**
 * Material 3 Expressive Floating Top Bar — pill surface docked cleanly beneath the status bar,
 * lifting and tightening on scroll with animated morphing Wi-Fi badge, mode pill, and haptic actions.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingTopBar(
    ssid: String,
    subtitle: String,
    badge: DataSourceBadge,
    isScanning: Boolean,
    scrolled: Boolean,
    themeMode: ThemeMode,
    onBadgeClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme

    val elevation by animateDpAsState(
        targetValue = if (scrolled) 10.dp else 4.dp,
        animationSpec = motion.defaultSpatialSpec(),
        label = "topBarElevation"
    )
    val horizontalPad by animateDpAsState(
        targetValue = if (scrolled) 14.dp else 16.dp,
        animationSpec = motion.fastSpatialSpec(),
        label = "topBarPad"
    )
    val iconSpin by animateFloatAsState(
        targetValue = if (isScanning) 360f else 0f,
        animationSpec = motion.slowSpatialSpec(),
        label = "refreshSpin"
    )

    val badgeContainer = when (badge) {
        DataSourceBadge.LIVE -> waveColors.goodContainer
        DataSourceBadge.HYBRID -> MaterialTheme.colorScheme.secondaryContainer
        DataSourceBadge.DEMO -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeContent = when (badge) {
        DataSourceBadge.LIVE -> waveColors.onGoodContainer
        DataSourceBadge.HYBRID -> MaterialTheme.colorScheme.onSecondaryContainer
        DataSourceBadge.DEMO -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = horizontalPad, vertical = 10.dp)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = CircleShape,
            color = waveColors.floatingSurface,
            tonalElevation = elevation,
            shadowElevation = elevation,
            border = BorderStroke(1.dp, waveColors.floatingBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(MaterialShapes.Cookie9Sided.toShape())
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Wifi,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(Modifier.width(10.dp))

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
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(badgeContent)
                        )
                        Text(
                            text = badge.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeContent
                        )
                    }
                }

                IconButton(
                    onClick = {
                        haptics.tap()
                        onToggleTheme()
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = when (themeMode) {
                            ThemeMode.LIGHT -> Icons.Rounded.LightMode
                            else -> Icons.Rounded.DarkMode
                        },
                        contentDescription = "Cycle Theme",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }

                IconButton(
                    onClick = {
                        haptics.pulseWave()
                        onRefreshClick()
                    },
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(iconSpin)
                    )
                }
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NavDestinations = listOf(
    NavDestination(AppTab.PULSE, Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq),
    NavDestination(AppTab.DEVICES, Icons.Rounded.Devices, Icons.Outlined.Devices),
    NavDestination(AppTab.ANALYZE, Icons.Rounded.Radar, Icons.Outlined.Radar),
    NavDestination(AppTab.TOOLS, Icons.Rounded.Handyman, Icons.Outlined.Handyman),
    NavDestination(AppTab.CONFIG, Icons.Rounded.Tune, Icons.Outlined.Tune)
)

/**
 * Material 3 Expressive Floating Navigation Bar — elevated translucent capsule dock
 * with bouncy spring pill indicator, press-scale response, and crisp haptic ticks.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingNavBar(
    activeTab: AppTab,
    deviceCount: Int,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val haptics = LocalWaveHaptics.current
    val motion = MaterialTheme.motionScheme

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp),
            color = waveColors.floatingSurface,
            tonalElevation = 10.dp,
            shadowElevation = 12.dp,
            border = BorderStroke(1.dp, waveColors.floatingBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavDestinations.forEach { dest ->
                    val selected = dest.tab == activeTab
                    val interaction = remember { MutableInteractionSource() }
                    val pressed by interaction.collectIsPressedAsState()
                    val pressScale by animateFloatAsState(
                        targetValue = if (pressed) 0.90f else if (selected) 1.03f else 1f,
                        animationSpec = motion.fastSpatialSpec(),
                        label = "navScale"
                    )
                    val pillColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navPill"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = motion.fastEffectsSpec(),
                        label = "navInk"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .scale(pressScale)
                            .clip(RoundedCornerShape(26.dp))
                            .background(pillColor)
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
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (dest.tab == AppTab.DEVICES && deviceCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                            Text(
                                text = dest.tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}
