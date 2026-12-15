package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FormatUtils
import com.example.model.WipeTelemetry
import com.example.ui.theme.MonoMetricSmall
import java.util.Locale
import kotlin.math.max

@Composable
fun SpeedWaveformCard(
    telemetry: WipeTelemetry,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val samples = telemetry.speedHistoryMbPerSec
    val maxSample = samples.maxOrNull() ?: 0f
    val chartCeiling = max(50f, maxSample * 1.18f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("speed_waveform_card"),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = null,
                        tint = colorScheme.primary,
                    )
                    Text(
                        text = stringResource(R.string.chart_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                }

                Text(
                    text = String.format(Locale.US, "量程 %.0f MB/s", chartCeiling),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Real-time Speed Oscilloscope Canvas
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp),
                contentAlignment = Alignment.Center,
            ) {
                val lineColor = colorScheme.primary
                val secondaryColor = colorScheme.secondary
                val gridColor = colorScheme.outlineVariant
                val peakGuideColor = colorScheme.tertiary.copy(alpha = 0.6f)

                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val topPad = 8.dp.toPx()
                    val bottomPad = 6.dp.toPx()
                    val usableHeight = (h - topPad - bottomPad).coerceAtLeast(1f)

                    // Horizontal telemetry grid lines
                    val gridSteps = 3
                    for (i in 0..gridSteps) {
                        val y = topPad + usableHeight * (i.toFloat() / gridSteps.toFloat())
                        drawLine(
                            color = gridColor.copy(alpha = 0.65f),
                            start = Offset(0f, y),
                            end = Offset(w, y),
                            strokeWidth = 1.dp.toPx(),
                        )
                    }

                    if (samples.size >= 2) {
                        val stepX = w / (samples.size - 1).coerceAtLeast(1)
                        val points = samples.mapIndexed { idx, value ->
                            val norm = (value / chartCeiling).coerceIn(0f, 1f)
                            val x = idx * stepX
                            val y = topPad + usableHeight * (1f - norm)
                            Offset(x, y)
                        }

                        // Peak speed dashed line
                        if (maxSample > 0f) {
                            val peakY = topPad + usableHeight * (1f - (maxSample / chartCeiling).coerceIn(0f, 1f))
                            drawLine(
                                color = peakGuideColor,
                                start = Offset(0f, peakY),
                                end = Offset(w, peakY),
                                strokeWidth = 1.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                            )
                        }

                        val linePath = Path().apply {
                            moveTo(points.first().x, points.first().y)
                            for (i in 1 until points.size) {
                                val prev = points[i - 1]
                                val curr = points[i]
                                val midX = (prev.x + curr.x) / 2f
                                cubicTo(midX, prev.y, midX, curr.y, curr.x, curr.y)
                            }
                        }

                        val fillPath = Path().apply {
                            addPath(linePath)
                            lineTo(points.last().x, topPad + usableHeight)
                            lineTo(points.first().x, topPad + usableHeight)
                            close()
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    lineColor.copy(alpha = 0.34f),
                                    secondaryColor.copy(alpha = 0.08f),
                                    lineColor.copy(alpha = 0.0f),
                                ),
                                startY = topPad,
                                endY = topPad + usableHeight,
                            ),
                        )

                        drawPath(
                            path = linePath,
                            brush = Brush.horizontalGradient(
                                colors = listOf(lineColor, secondaryColor),
                            ),
                            style = Stroke(
                                width = 2.6.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = StrokeJoin.Round,
                            ),
                        )

                        // Active endpoint beacon
                        val lastPt = points.last()
                        drawCircle(
                            color = secondaryColor.copy(alpha = 0.28f),
                            radius = 7.dp.toPx(),
                            center = lastPt,
                        )
                        drawCircle(
                            color = secondaryColor,
                            radius = 3.5.dp.toPx(),
                            center = lastPt,
                        )
                    } else {
                        // Subtle standby baseline
                        val baseY = topPad + usableHeight * 0.85f
                        drawLine(
                            color = lineColor.copy(alpha = 0.35f),
                            start = Offset(0f, baseY),
                            end = Offset(w, baseY),
                            strokeWidth = 1.6.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                        )
                    }
                }

                if (samples.size < 2) {
                    Text(
                        text = "启动擦除后将实时绘制闪存写入速率波形",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 Speed Metric Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SpeedStatTile(
                    label = stringResource(R.string.metric_current_speed),
                    value = FormatUtils.formatSpeedCompact(telemetry.currentSpeedBytesPerSec),
                    accent = colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                SpeedStatTile(
                    label = stringResource(R.string.metric_avg_speed),
                    value = FormatUtils.formatSpeedCompact(telemetry.averageSpeedBytesPerSec),
                    accent = colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                SpeedStatTile(
                    label = stringResource(R.string.metric_peak_speed),
                    value = FormatUtils.formatSpeedCompact(telemetry.peakSpeedBytesPerSec),
                    accent = colorScheme.tertiary,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SpeedStatTile(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MonoMetricSmall,
                color = accent,
                maxLines = 1,
            )
        }
    }
}
