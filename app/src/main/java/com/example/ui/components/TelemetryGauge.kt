package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FormatUtils
import com.example.model.WipePhase
import com.example.model.WipeTelemetry
import com.example.ui.theme.MonoMetricLarge
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun TelemetryGaugeCard(
    telemetry: WipeTelemetry,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val accentColor by animateColorAsState(
        targetValue = when (telemetry.phase) {
            WipePhase.WRITING, WipePhase.PREPARING -> colorScheme.primary
            WipePhase.SYNCING, WipePhase.CLEANING, WipePhase.PAUSED -> colorScheme.tertiary
            WipePhase.COMPLETED -> colorScheme.secondary
            WipePhase.ERROR -> colorScheme.error
            else -> colorScheme.primary
        },
        animationSpec = tween(260),
        label = "gauge_accent",
    )

    val animatedPassProgress by animateFloatAsState(
        targetValue = telemetry.passProgress,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "pass_progress",
    )

    val animatedOverallProgress by animateFloatAsState(
        targetValue = telemetry.overallProgress,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "overall_progress",
    )

    val pulseTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )

    val phaseLabel = when (telemetry.phase) {
        WipePhase.IDLE -> stringResource(R.string.phase_idle)
        WipePhase.PREPARING -> stringResource(R.string.phase_preparing)
        WipePhase.WRITING -> stringResource(R.string.phase_writing)
        WipePhase.SYNCING -> stringResource(R.string.phase_syncing)
        WipePhase.CLEANING -> stringResource(R.string.phase_cleaning)
        WipePhase.PAUSED -> stringResource(R.string.phase_paused)
        WipePhase.COMPLETED -> stringResource(R.string.phase_completed)
        WipePhase.STOPPED -> stringResource(R.string.phase_stopped)
        WipePhase.ERROR -> stringResource(R.string.phase_error)
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("telemetry_gauge_card"),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top status bar inside hero card
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                accentColor.copy(
                                    alpha = if (telemetry.phase.isRunning) pulseAlpha else 0.9f
                                )
                            )
                    )
                    Text(
                        text = phaseLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = accentColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, colorScheme.outlineVariant),
                ) {
                    val passText = when {
                        telemetry.totalPasses == null && telemetry.currentPass > 0 ->
                            "∞ 第 ${telemetry.currentPass} 轮 · ${telemetry.activePatternBadge}"
                        telemetry.totalPasses == null ->
                            "∞ 无限循环 · ${telemetry.activePatternBadge}"
                        telemetry.currentPass > 0 ->
                            "第 ${telemetry.currentPass}/${telemetry.totalPasses} 轮 · ${telemetry.activePatternBadge}"
                        else ->
                            "计划 ${telemetry.totalPasses} 轮 · ${telemetry.activePatternBadge}"
                    }
                    Text(
                        text = passText,
                        style = MaterialTheme.typography.labelMedium,
                        color = colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Radial Gauge Canvas
            Box(
                modifier = Modifier
                    .widthIn(max = 250.dp)
                    .fillMaxWidth(0.72f)
                    .aspectRatio(1f),
                contentAlignment = Alignment.Center,
            ) {
                val trackColor = colorScheme.surfaceVariant
                val tickInactive = colorScheme.outline.copy(alpha = 0.45f)
                val secondaryGlow = colorScheme.secondary

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val startAngle = 140f
                    val sweepTotal = 260f
                    val strokePx = size.minDimension * 0.068f
                    val outerPad = size.minDimension * 0.11f
                    val arcSize = Size(size.width - outerPad * 2f, size.height - outerPad * 2f)
                    val topLeft = Offset(outerPad, outerPad)
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Outer calibration tick marks
                    val tickCount = 52
                    val tickOuterRadius = size.minDimension * 0.485f
                    val tickInnerRadius = size.minDimension * 0.445f
                    for (i in 0..tickCount) {
                        val frac = i.toFloat() / tickCount.toFloat()
                        val deg = startAngle + sweepTotal * frac
                        val rad = deg * (PI / 180.0)
                        val cosA = cos(rad).toFloat()
                        val sinA = sin(rad).toFloat()
                        val isLit = frac <= animatedPassProgress && animatedPassProgress > 0.002f
                        val isMajor = i % 13 == 0
                        val innerR = if (isMajor) tickInnerRadius - 3.dp.toPx() else tickInnerRadius
                        drawLine(
                            color = if (isLit) accentColor else tickInactive,
                            start = Offset(center.x + innerR * cosA, center.y + innerR * sinA),
                            end = Offset(center.x + tickOuterRadius * cosA, center.y + tickOuterRadius * sinA),
                            strokeWidth = if (isMajor) 2.2.dp.toPx() else 1.2.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }

                    // Background track arc
                    drawArc(
                        color = trackColor,
                        startAngle = startAngle,
                        sweepAngle = sweepTotal,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    // Active sweep glow + crisp foreground arc
                    val activeSweep = (sweepTotal * animatedPassProgress).coerceAtLeast(
                        if (telemetry.phase.isRunning) 4f else 0f
                    )
                    if (activeSweep > 0f) {
                        drawArc(
                            color = accentColor.copy(alpha = 0.22f),
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx * 1.65f, cap = StrokeCap.Round),
                        )

                        drawArc(
                            brush = Brush.sweepGradient(
                                0.0f to accentColor,
                                0.55f to secondaryGlow,
                                1.0f to accentColor,
                                center = center,
                            ),
                            startAngle = startAngle,
                            sweepAngle = activeSweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }

                // Center digital telemetry readout
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(top = 12.dp),
                ) {
                    Text(
                        text = FormatUtils.formatPercent(animatedPassProgress),
                        style = MonoMetricLarge,
                        color = colorScheme.onSurface,
                        modifier = Modifier.testTag("gauge_percent_text"),
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = FormatUtils.formatSpeedValue(telemetry.currentSpeedBytesPerSec),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoMetricSmall.fontFamily,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = accentColor,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag("gauge_speed_text"),
                            )
                            Text(
                                text = FormatUtils.formatSpeedUnit(telemetry.currentSpeedBytesPerSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor.copy(alpha = 0.85f),
                                modifier = Modifier.padding(bottom = 1.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val writtenLabel = if (telemetry.passTargetBytes > 0L) {
                        "${FormatUtils.formatBytes(telemetry.passWrittenBytes)} / ${FormatUtils.formatBytes(telemetry.passTargetBytes)}"
                    } else {
                        "等待开始覆写"
                    }
                    Text(
                        text = writtenLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Status detail line
            Text(
                text = telemetry.errorMessage ?: telemetry.statusDetail,
                style = MaterialTheme.typography.bodySmall,
                color = if (telemetry.errorMessage != null) colorScheme.error else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            // Overall multi-pass progress bar (when totalPasses > 1 or infinite loop)
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val leftSummary = if (telemetry.totalPasses != null) {
                    "总进度 (${telemetry.completedPassesCount}/${telemetry.totalPasses} 轮完成)"
                } else {
                    "循环累计已完成 ${telemetry.completedPassesCount} 轮"
                }
                Text(
                    text = leftSummary,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (telemetry.totalPasses != null) {
                        FormatUtils.formatPercent(animatedOverallProgress)
                    } else {
                        FormatUtils.formatBytes(telemetry.totalWrittenBytes)
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = colorScheme.onSurface,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { animatedOverallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = accentColor,
                trackColor = colorScheme.surfaceVariant,
            )

            // Bottom telemetry strip: Elapsed / ETA / Total Written
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                CompactStatColumn(
                    label = stringResource(R.string.metric_elapsed),
                    value = FormatUtils.formatDuration(telemetry.elapsedMillis),
                    alignment = Alignment.Start,
                    modifier = Modifier.weight(1f),
                )
                CompactStatColumn(
                    label = stringResource(R.string.metric_eta),
                    value = telemetry.etaMillis?.let { FormatUtils.formatDuration(it) } ?: "--:--",
                    alignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                )
                CompactStatColumn(
                    label = stringResource(R.string.metric_total_written),
                    value = FormatUtils.formatBytes(telemetry.totalWrittenBytes),
                    alignment = Alignment.End,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun CompactStatColumn(
    label: String,
    value: String,
    alignment: Alignment.Horizontal,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
