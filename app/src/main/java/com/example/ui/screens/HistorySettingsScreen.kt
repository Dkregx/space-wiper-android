package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FormatUtils
import com.example.model.WipeConfig
import com.example.model.WipeHistoryRecord
import com.example.ui.WipeUiState
import com.example.ui.theme.MonoMetricSmall
import java.util.Locale

@Composable
fun HistorySettingsScreen(
    uiState: WipeUiState,
    onUpdateSafetyReserveMb: (Int) -> Unit,
    onUpdateForceFsync: (Boolean) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onCleanResidual: () -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActive = uiState.telemetry.phase.isActive
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Engine Settings Card
            item(key = "settings_card") {
                EngineSettingsCard(
                    config = uiState.config,
                    residualBytes = uiState.storage.wipeBufferBytes,
                    enabled = !isActive,
                    onUpdateSafetyReserveMb = onUpdateSafetyReserveMb,
                    onUpdateForceFsync = onUpdateForceFsync,
                    onUpdateKeepScreenOn = onUpdateKeepScreenOn,
                    onCleanResidual = onCleanResidual,
                )
            }

            // History Header
            item(key = "history_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = colorScheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.history_section_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                    }

                    if (uiState.history.isNotEmpty()) {
                        TextButton(
                            onClick = onClearHistory,
                            modifier = Modifier.testTag("clear_history_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_clear_history))
                        }
                    }
                }
            }

            if (uiState.history.isEmpty()) {
                item(key = "history_empty") {
                    EmptyHistoryCard()
                }
            } else {
                items(
                    items = uiState.history,
                    key = { it.id },
                ) { record ->
                    HistoryRecordCard(record = record)
                }
            }

            // How it works / Info card
            item(key = "info_card") {
                InfoExplainerCard()
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun EngineSettingsCard(
    config: WipeConfig,
    residualBytes: Long,
    enabled: Boolean,
    onUpdateSafetyReserveMb: (Int) -> Unit,
    onUpdateForceFsync: (Boolean) -> Unit,
    onUpdateKeepScreenOn: (Boolean) -> Unit,
    onCleanResidual: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("engine_settings_card"),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = colorScheme.primary,
                )
                Text(
                    text = stringResource(R.string.settings_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )
            }

            // Safety Reserve Buffer
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.setting_reserve_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.setting_reserve_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val options = listOf(64, 128, 256, 512, 1024)
                    options.forEach { mb ->
                        val label = if (mb >= 1024) "1 GB" else "$mb MB"
                        FilterChip(
                            selected = config.safetyReserveMb == mb,
                            onClick = { if (enabled) onUpdateSafetyReserveMb(mb) },
                            enabled = enabled,
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorScheme.primaryContainer,
                                selectedLabelColor = colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("reserve_chip_$mb"),
                        )
                    }
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // fsync toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.setting_fsync_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.setting_fsync_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = config.forceFsync,
                    onCheckedChange = onUpdateForceFsync,
                    enabled = enabled,
                    modifier = Modifier.testTag("fsync_switch"),
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Keep screen on toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.setting_keep_screen_on_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.setting_keep_screen_on_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = config.keepScreenOn,
                    onCheckedChange = onUpdateKeepScreenOn,
                    modifier = Modifier.testTag("keep_screen_on_switch"),
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Manual residual cleanup
            OutlinedButton(
                onClick = onCleanResidual,
                enabled = enabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("clean_residual_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoDelete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                val suffix = if (residualBytes > 0L) " (${FormatUtils.formatBytes(residualBytes)})" else ""
                Text(text = stringResource(R.string.action_clean_residual) + suffix)
            }
        }
    }
}

@Composable
private fun EmptyHistoryCard() {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = stringResource(R.string.history_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurface,
            )
            Text(
                text = stringResource(R.string.history_empty_desc),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryRecordCard(record: WipeHistoryRecord) {
    val colorScheme = MaterialTheme.colorScheme
    val statusColor = when {
        record.isCompleted -> colorScheme.secondary
        record.statusLabel.contains("受阻") -> colorScheme.error
        else -> colorScheme.tertiary
    }
    val statusIcon = when {
        record.isCompleted -> Icons.Rounded.CheckCircle
        record.statusLabel.contains("受阻") -> Icons.Rounded.ErrorOutline
        else -> Icons.Rounded.PauseCircleOutline
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("history_record_${record.id}"),
        shape = MaterialTheme.shapes.medium,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = record.statusLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "· ${record.patternLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                Text(
                    text = FormatUtils.formatTimestamp(record.timestampMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val passSummary = if (record.plannedPasses != null) {
                    "${record.passesCompleted}/${record.plannedPasses} 轮"
                } else {
                    "∞ ${record.passesCompleted} 轮"
                }
                HistoryMetricPair("覆写总量", FormatUtils.formatBytes(record.totalBytesWritten))
                HistoryMetricPair("完成轮数", passSummary)
                HistoryMetricPair("均速", String.format(Locale.US, "%.1f MB/s", record.avgSpeedMbPerSec))
                HistoryMetricPair("耗时", FormatUtils.formatDuration(record.durationMillis))
            }
        }
    }
}

@Composable
private fun HistoryMetricPair(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MonoMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun InfoExplainerCard() {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.setting_info_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.setting_info_body),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
