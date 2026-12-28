package app.wavepulse.wifi.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.wavepulse.wifi.model.HealthGrade
import app.wavepulse.wifi.model.UiStyle
import app.wavepulse.wifi.ui.haptics.LocalWaveHaptics
import app.wavepulse.wifi.ui.theme.LocalWaveColors
import app.wavepulse.wifi.ui.theme.LocalWaveStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    borderColor: Color = Color.Unspecified,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val haptics = LocalWaveHaptics.current
    val style = LocalWaveStyle.current
    val primary = MaterialTheme.colorScheme.primary
    val fallbackOutline = MaterialTheme.colorScheme.outlineVariant

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.968f else 1f,
        animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
        label = "cardBounce"
    )
    val baseRadius = style.cardRadius(cornerRadius)
    val pressedRadius = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> (baseRadius - 6.dp).coerceAtLeast(14.dp)
        UiStyle.TACTICAL -> (baseRadius - 2.dp).coerceAtLeast(2.dp)
        UiStyle.TERMINAL -> 0.dp
    }
    // Non-bouncy spring + explicit clamp prevents negative corner px crashes in CornerBasedShape
    val animatedCorner by animateDpAsState(
        targetValue = if (onClick != null && pressed) pressedRadius else baseRadius,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "cardCornerMorph"
    )
    val cardShape = RoundedCornerShape(animatedCorner.coerceAtLeast(0.dp))

    val effectiveBorderColor = when {
        borderColor != Color.Unspecified -> borderColor
        style.neonBorderGlow || style.isCyber -> primary.copy(alpha = style.borderAlpha)
        style.showHudDecor -> primary.copy(alpha = 0.36f)
        else -> fallbackOutline.copy(alpha = 0.42f)
    }

    Surface(
        modifier = modifier
            .scale(scale)
            .clip(cardShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interaction, indication = null) {
                        haptics.tap()
                        onClick()
                    }
                } else Modifier
            )
            .then(
                if (style.isTactical) {
                    Modifier.drawWithContent {
                        drawContent()
                        val w = size.width
                        val h = size.height
                        if (w > 2f && h > 2f) {
                            val tick = minOf(10.dp.toPx(), w / 2f, h / 2f)
                            val stroke = 2.dp.toPx()
                            val c = primary.copy(alpha = if (style.neonBorderGlow) 0.95f else 0.72f)
                            // Top-left reticle bracket
                            drawLine(c, Offset(0f, stroke / 2f), Offset(tick, stroke / 2f), strokeWidth = stroke)
                            drawLine(c, Offset(stroke / 2f, 0f), Offset(stroke / 2f, tick), strokeWidth = stroke)
                            // Top-right reticle bracket
                            drawLine(c, Offset(w - tick, stroke / 2f), Offset(w, stroke / 2f), strokeWidth = stroke)
                            drawLine(c, Offset(w - stroke / 2f, 0f), Offset(w - stroke / 2f, tick), strokeWidth = stroke)
                            // Bottom-left reticle bracket
                            drawLine(c, Offset(0f, h - stroke / 2f), Offset(tick, h - stroke / 2f), strokeWidth = stroke)
                            drawLine(c, Offset(stroke / 2f, h - tick), Offset(stroke / 2f, h), strokeWidth = stroke)
                            // Bottom-right reticle bracket
                            drawLine(c, Offset(w - tick, h - stroke / 2f), Offset(w, h - stroke / 2f), strokeWidth = stroke)
                            drawLine(c, Offset(w - stroke / 2f, h - tick), Offset(w - stroke / 2f, h), strokeWidth = stroke)
                        }
                    }
                } else Modifier
            ),
        shape = cardShape,
        color = containerColor,
        border = BorderStroke(style.borderWidth, effectiveBorderColor),
        tonalElevation = if (style.isCyber) 0.dp else 1.dp
    ) {
        Column(
            modifier = Modifier.padding(if (style.useMono) 15.dp else 18.dp),
            content = content
        )
    }
}

@Composable
fun MetricTile(
    label: String,
    value: String,
    sublabel: String,
    icon: ImageVector,
    tint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val style = LocalWaveStyle.current
    val iconShape = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> CircleShape
        UiStyle.TACTICAL -> RoundedCornerShape(6.dp)
        UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
    }
    ExpressiveCard(
        modifier = modifier,
        containerColor = containerColor,
        cornerRadius = 24.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (style.showHudDecor) label.uppercase() else label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(iconShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, null, tint = tint, modifier = Modifier.size(18.dp))
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = if (style.isCyber) tint else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 10.dp)
        )
        Text(
            text = sublabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HealthGaugeHero(
    score: Int,
    grade: HealthGrade,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val waveColors = LocalWaveColors.current
    val style = LocalWaveStyle.current
    val animatedScore by animateFloatAsState(
        targetValue = score.coerceIn(0, 100) / 100f,
        animationSpec = MaterialTheme.motionScheme.slowSpatialSpec(),
        label = "healthProgress"
    )
    val accent = when (grade) {
        HealthGrade.EXCELLENT -> waveColors.good
        HealthGrade.GOOD -> MaterialTheme.colorScheme.primary
        HealthGrade.FAIR -> waveColors.warn
        HealthGrade.POOR -> waveColors.bad
    }
    val badgeShape = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> CircleShape
        UiStyle.TACTICAL -> RoundedCornerShape(4.dp)
        UiStyle.TERMINAL -> RoundedCornerShape(2.dp)
    }

    Box(modifier = modifier.size(174.dp), contentAlignment = Alignment.Center) {
        if (style.showHudDecor) {
            Canvas(modifier = Modifier.size(174.dp)) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = size.minDimension / 2f - 2.dp.toPx()
                val tickInner = outerR - 6.dp.toPx()
                val tickColor = accent.copy(alpha = 0.48f)
                for (deg in 0 until 360 step 15) {
                    val rad = deg * PI / 180.0
                    val len = if (deg % 45 == 0) 8.dp.toPx() else 4.dp.toPx()
                    val r0 = outerR - len
                    drawLine(
                        color = if (deg % 90 == 0) accent.copy(alpha = 0.85f) else tickColor,
                        start = Offset(center.x + (r0 * cos(rad)).toFloat(), center.y + (r0 * sin(rad)).toFloat()),
                        end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                        strokeWidth = if (deg % 45 == 0) 2.2f else 1.2f
                    )
                }
                drawCircle(
                    color = accent.copy(alpha = 0.14f),
                    radius = tickInner - 14.dp.toPx(),
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .clip(MaterialShapes.Sunny.toShape())
                    .background(accent.copy(alpha = 0.13f))
            )
        }
        CircularWavyProgressIndicator(
            progress = { animatedScore },
            modifier = Modifier.size(if (style.showHudDecor) 152.dp else 166.dp),
            color = accent,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            stroke = Stroke(width = if (style.showHudDecor) 11f else 14f, cap = StrokeCap.Round),
            trackStroke = Stroke(width = if (style.showHudDecor) 8f else 12f, cap = StrokeCap.Round)
        )
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "$score",
                style = MaterialTheme.typography.displayLarge,
                color = if (style.isCyber) accent else MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = badgeShape,
                color = accent.copy(alpha = 0.18f),
                border = if (style.showHudDecor) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null
            ) {
                Text(
                    text = grade.label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 3.dp)
            )
        }
    }
}

@Composable
fun SparklineChart(
    values: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier,
    minValue: Float? = null,
    maxValue: Float? = null
) {
    val style = LocalWaveStyle.current
    Canvas(modifier = modifier.fillMaxWidth().height(64.dp)) {
        if (values.size < 2) return@Canvas
        if (style.showHudDecor) {
            val gridColor = lineColor.copy(alpha = 0.14f)
            for (i in 1..3) {
                val y = size.height * i / 4f
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
        }
        val min = minValue ?: values.minOrNull() ?: 0f
        val max = (maxValue ?: values.maxOrNull() ?: 1f).coerceAtLeast(min + 1f)
        val stepX = size.width / (values.size - 1).coerceAtLeast(1)

        val linePath = Path()
        val fillPath = Path()
        values.forEachIndexed { index, v ->
            val x = index * stepX
            val normalized = ((v - min) / (max - min)).coerceIn(0f, 1f)
            val y = size.height - normalized * (size.height - 8.dp.toPx()) - 4.dp.toPx()
            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, size.height)
                fillPath.lineTo(x, y)
            } else {
                val prevX = (index - 1) * stepX
                val midX = (prevX + x) / 2f
                val prevNorm = ((values[index - 1] - min) / (max - min)).coerceIn(0f, 1f)
                val prevY = size.height - prevNorm * (size.height - 8.dp.toPx()) - 4.dp.toPx()
                linePath.cubicTo(midX, prevY, midX, y, x, y)
                fillPath.cubicTo(midX, prevY, midX, y, x, y)
            }
        }
        fillPath.lineTo(size.width, size.height)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = if (style.isCyber) 0.34f else 0.28f), lineColor.copy(alpha = 0.02f))
            )
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )

        val lastNorm = ((values.last() - min) / (max - min)).coerceIn(0f, 1f)
        val lastY = size.height - lastNorm * (size.height - 8.dp.toPx()) - 4.dp.toPx()
        drawCircle(color = lineColor.copy(alpha = 0.30f), radius = 7.dp.toPx(), center = Offset(size.width, lastY))
        drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = Offset(size.width, lastY))
    }
}

@Composable
fun ScreenTitleHeader(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    val style = LocalWaveStyle.current
    val formattedTitle = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> title
        UiStyle.TACTICAL -> "// ${title.uppercase()}"
        UiStyle.TERMINAL -> "root@wavepulse:~/${title.lowercase().replace(" ", "_")}"
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = formattedTitle,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = if (style.isCyber) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val style = LocalWaveStyle.current
    val formattedTitle = when (style.uiStyle) {
        UiStyle.EXPRESSIVE -> title
        UiStyle.TACTICAL -> "[ ${title.uppercase()} ]"
        UiStyle.TERMINAL -> "> $title"
    }
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = formattedTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (style.showHudDecor) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        trailing?.invoke()
    }
}

/**
 * Lightweight, non-interactive CRT scanline overlay rendered cleanly via Canvas without blocking touch input.
 */
@Composable
fun ScanlinesOverlay(
    modifier: Modifier = Modifier,
    alpha: Float = 0.055f
) {
    val safeAlpha = alpha.coerceIn(0f, 0.25f)
    val lineColor = MaterialTheme.colorScheme.primary.copy(alpha = safeAlpha)
    val darkLine = Color.Black.copy(alpha = (safeAlpha * 1.4f).coerceAtMost(0.4f))
    Canvas(modifier = modifier.fillMaxSize()) {
        if (size.width <= 0f || size.height <= 0f || !size.height.isFinite()) return@Canvas
        val spacingPx = 3.5.dp.toPx().coerceAtLeast(4f)
        val strokePx = 1.dp.toPx().coerceAtLeast(1f)
        var y = 0f
        var odd = false
        while (y < size.height) {
            drawLine(
                color = if (odd) darkLine else lineColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx
            )
            y += spacingPx
            odd = !odd
        }
    }
}
