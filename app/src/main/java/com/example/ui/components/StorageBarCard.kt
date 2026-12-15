package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FormatUtils
import com.example.model.StorageSnapshot
import com.example.ui.theme.MonoMetricSmall

@Composable
fun StorageBarCard(
    storage: StorageSnapshot,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colorScheme = MaterialTheme.colorScheme
    val usedRatio by animateFloatAsState(
        targetValue = storage.usedRatio,
        animationSpec = tween(250),
        label = "used_ratio",
    )
    val wipeRatio by animateFloatAsState(
        targetValue = storage.wipeBufferRatio,
        animationSpec = tween(200),
        label = "wipe_ratio",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_bar_card"),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 12.dp, bottom = 16.dp),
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
                        imageVector = Icons.Rounded.Storage,
                        contentDescription = null,
                        tint = colorScheme.secondary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.storage_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = colorScheme.onSurface,
                        )
                        Text(
                            text = "总容量 ${FormatUtils.formatBytes(storage.totalBytes)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("refresh_storage_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Segmented Storage Occupancy Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp)
                    .height(14.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(colorScheme.surfaceVariant),
            ) {
                Row(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    if (usedRatio > 0.002f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(usedRatio.coerceAtLeast(0.001f))
                                .background(colorScheme.onSurfaceVariant.copy(alpha = 0.55f))
                        )
                    }
                    if (wipeRatio > 0.002f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(wipeRatio.coerceAtLeast(0.001f))
                                .background(colorScheme.primary)
                        )
                    }
                    val freeWeight = (1f - usedRatio - wipeRatio).coerceAtLeast(0f)
                    if (freeWeight > 0.002f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(freeWeight)
                                .background(Color.Transparent)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                StorageLegendItem(
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    label = stringResource(R.string.storage_used),
                    value = FormatUtils.formatBytes(storage.usedExcludingWipeBytes),
                )
                StorageLegendItem(
                    color = colorScheme.primary,
                    label = stringResource(R.string.storage_wipe_buffer),
                    value = FormatUtils.formatBytes(storage.wipeBufferBytes),
                )
                StorageLegendItem(
                    color = colorScheme.secondary,
                    label = stringResource(R.string.storage_free),
                    value = FormatUtils.formatBytes(storage.availableBytes),
                )
            }
        }
    }
}

@Composable
private fun StorageLegendItem(
    color: Color,
    label: String,
    value: String,
) {
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MonoMetricSmall,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
