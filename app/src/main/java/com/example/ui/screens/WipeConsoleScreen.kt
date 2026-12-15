package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AllInclusive
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FormatUtils
import com.example.model.WipeConfig
import com.example.model.WipePattern
import com.example.model.WipePhase
import com.example.model.WipeScope
import com.example.ui.WipeUiState
import com.example.ui.components.SpeedWaveformCard
import com.example.ui.components.StorageBarCard
import com.example.ui.components.TelemetryGaugeCard
import com.example.ui.theme.MonoMetricSmall
import kotlin.math.max

@Composable
fun WipeConsoleScreen(
    uiState: WipeUiState,
    onRefreshStorage: () -> Unit,
    onSelectPassPreset: (Int?, Boolean) -> Unit,
    onAdjustCustomPasses: (Int) -> Unit,
    onSelectPattern: (WipePattern) -> Unit,
    onSelectScope: (WipeScope) -> Unit,
    onRequestStart: () -> Unit,
    onConfirmStart: () -> Unit,
    onDismissConfirm: () -> Unit,
    onTogglePauseResume: () -> Unit,
    onStopWipe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isActive = uiState.telemetry.phase.isActive
    val isPaused = uiState.telemetry.phase == WipePhase.PAUSED

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Scrollable telemetry & config area
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier.widthIn(max = 1040.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            TelemetryGaugeCard(telemetry = uiState.telemetry)
                            StorageBarCard(
                                storage = uiState.storage,
                                onRefresh = onRefreshStorage,
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SpeedWaveformCard(telemetry = uiState.telemetry)
                            WipeConfigCard(
                                config = uiState.config,
                                enabled = !isActive,
                                onSelectPassPreset = onSelectPassPreset,
                                onAdjustCustomPasses = onAdjustCustomPasses,
                                onSelectPattern = onSelectPattern,
                                onSelectScope = onSelectScope,
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 600.dp)
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        TelemetryGaugeCard(telemetry = uiState.telemetry)
                        SpeedWaveformCard(telemetry = uiState.telemetry)
                        StorageBarCard(
                            storage = uiState.storage,
                            onRefresh = onRefreshStorage,
                        )
                        WipeConfigCard(
                            config = uiState.config,
                            enabled = !isActive,
                            onSelectPassPreset = onSelectPassPreset,
                            onAdjustCustomPasses = onAdjustCustomPasses,
                            onSelectPattern = onSelectPattern,
                            onSelectScope = onSelectScope,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }

            // Sticky Primary Control Bar
            ControlDockBar(
                isActive = isActive,
                isPaused = isPaused,
                onStartClick = onRequestStart,
                onPauseResumeClick = onTogglePauseResume,
                onStopClick = onStopWipe,
            )
        }
    }

    if (uiState.showConfirmDialog) {
        ConfirmStartWipeDialog(
            uiState = uiState,
            onConfirm = onConfirmStart,
            onDismiss = onDismissConfirm,
        )
    }
}

@Composable
private fun WipeConfigCard(
    config: WipeConfig,
    enabled: Boolean,
    onSelectPassPreset: (Int?, Boolean) -> Unit,
    onAdjustCustomPasses: (Int) -> Unit,
    onSelectPattern: (WipePattern) -> Unit,
    onSelectScope: (WipeScope) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.56f)
            .testTag("wipe_config_card"),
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
            // Section 1: Pass Count & Infinite Loop
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            imageVector = Icons.Rounded.Layers,
                            contentDescription = null,
                            tint = colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.config_passes_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                    }

                    // Custom +/- stepper
                    if (!config.isInfiniteLoop) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = { onAdjustCustomPasses(-1) },
                                enabled = enabled && config.plannedPasses > 1,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("passes_decrement_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "减少轮数",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = "${config.plannedPasses} 轮",
                                style = MonoMetricSmall,
                                color = colorScheme.primary,
                            )
                            IconButton(
                                onClick = { onAdjustCustomPasses(1) },
                                enabled = enabled && config.plannedPasses < 50,
                                modifier = Modifier
                                    .size(36.dp)
                                    .testTag("passes_increment_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "增加轮数",
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "持续循环直至手动停止",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.tertiary,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val presets = listOf(1, 3, 7)
                    presets.forEach { count ->
                        val selected = !config.isInfiniteLoop && config.plannedPasses == count
                        FilterChip(
                            selected = selected,
                            onClick = { if (enabled) onSelectPassPreset(count, false) },
                            enabled = enabled,
                            label = { Text(if (count == 3) "3 轮 (推荐)" else "$count 轮") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorScheme.primaryContainer,
                                selectedLabelColor = colorScheme.onPrimaryContainer,
                            ),
                            modifier = Modifier.testTag("pass_preset_$count"),
                        )
                    }
                    FilterChip(
                        selected = config.isInfiniteLoop,
                        onClick = { if (enabled) onSelectPassPreset(null, true) },
                        enabled = enabled,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.AllInclusive,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = { Text("无限循环") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colorScheme.tertiaryContainer,
                            selectedLabelColor = colorScheme.onTertiaryContainer,
                            selectedLeadingIconColor = colorScheme.onTertiaryContainer,
                        ),
                        modifier = Modifier.testTag("pass_preset_infinite"),
                    )
                }
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Section 2: Overwrite Pattern
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.config_pattern_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                }

                val patterns = WipePattern.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (rowIdx in 0 until 2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (colIdx in 0 until 2) {
                                val pattern = patterns[rowIdx * 2 + colIdx]
                                val isSelected = config.pattern == pattern
                                PatternOptionCard(
                                    pattern = pattern,
                                    selected = isSelected,
                                    enabled = enabled,
                                    onClick = { onSelectPattern(pattern) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                Text(
                    text = config.pattern.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Section 3: Target Wipe Scope
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = colorScheme.tertiary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.config_scope_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                    }

                    Text(
                        text = "保留 ${config.safetyReserveMb} MB",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    WipeScope.entries.forEach { scope ->
                        FilterChip(
                            selected = config.scope == scope,
                            onClick = { if (enabled) onSelectScope(scope) },
                            enabled = enabled,
                            label = { Text(scope.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorScheme.secondaryContainer,
                                selectedLabelColor = colorScheme.onSecondaryContainer,
                            ),
                            modifier = Modifier.testTag("scope_${scope.name.lowercase()}"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PatternOptionCard(
    pattern: WipePattern,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val borderColor = if (selected) colorScheme.primary else colorScheme.outlineVariant
    val containerColor = if (selected) colorScheme.primaryContainer.copy(alpha = 0.5f) else colorScheme.surfaceContainer

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag("pattern_${pattern.name.lowercase()}"),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = pattern.label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                maxLines = 1,
            )
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (selected) colorScheme.primary else colorScheme.surfaceVariant,
            ) {
                Text(
                    text = pattern.badge,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ControlDockBar(
    isActive: Boolean,
    isPaused: Boolean,
    onStartClick: () -> Unit,
    onPauseResumeClick: () -> Unit,
    onStopClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colorScheme.surface,
        tonalElevation = 2.dp,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                targetState = isActive,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "control_dock_transition",
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth(),
            ) { active ->
                if (!active) {
                    Button(
                        onClick = onStartClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("start_wipe_button"),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CleaningServices,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.action_start),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        FilledTonalButton(
                            onClick = onPauseResumeClick,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp)
                                .testTag("pause_resume_button"),
                            shape = RoundedCornerShape(16.dp),
                        ) {
                            Icon(
                                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isPaused) stringResource(R.string.action_resume) else stringResource(R.string.action_pause),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        Button(
                            onClick = onStopClick,
                            modifier = Modifier
                                .weight(1.25f)
                                .height(54.dp)
                                .testTag("stop_wipe_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorScheme.error,
                                contentColor = colorScheme.onError,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.action_stop),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConfirmStartWipeDialog(
    uiState: WipeUiState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val config = uiState.config
    val safetyBytes = config.safetyReserveMb.toLong() * 1024L * 1024L
    val writableBytes = max(0L, uiState.storage.availableBytes - safetyBytes)
    val perPassTarget = config.scope.capBytes?.let { kotlin.math.min(it, writableBytes) } ?: writableBytes
    val passDesc = if (config.isInfiniteLoop) "无限循环（手动停止）" else "${config.plannedPasses} 轮"

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.CleaningServices,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        },
        title = {
            Text(
                text = stringResource(R.string.confirm_title),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.confirm_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "单轮覆写量：约 ${FormatUtils.formatBytes(perPassTarget)}",
                            style = MonoMetricSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "擦除策略：$passDesc · ${config.pattern.label}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_start_dialog_button"),
            ) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_start_dialog_button"),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
