package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DiagnosticCheckResult
import com.example.model.DiagnosticSeverity
import com.example.model.PreSaleCatalog
import com.example.model.PreSaleChecklistItem
import com.example.model.PreSaleSettingsAction
import com.example.model.PreSaleStage
import com.example.ui.WipeUiState
import com.example.ui.components.RiskScoreGaugeCard
import com.example.ui.theme.MonoMetricSmall

@Composable
fun PreSaleGuideScreen(
    uiState: WipeUiState,
    onRefreshAudit: () -> Unit,
    onToggleChecklistItem: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onOpenSettingsAction: (PreSaleSettingsAction) -> Unit,
    onApplyRecommendedPresetAndGo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWide = maxWidth >= 820.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier
                        .widthIn(max = 1040.dp)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        RiskScoreGaugeCard(
                            assessment = uiState.riskAssessment,
                            onRefreshAudit = onRefreshAudit,
                        )
                        DeviceDiagnosticsCard(
                            diagnostics = uiState.riskAssessment.diagnostics,
                            androidVersion = uiState.securityAudit.androidVersionLabel,
                        )
                        HonestSecurityNoteCard()
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        FourStageWizardCard(
                            checkedIds = uiState.checkedPreSaleIds,
                            onApplyRecommendedPresetAndGo = onApplyRecommendedPresetAndGo,
                        )
                        PreSaleChecklistCard(
                            checkedIds = uiState.checkedPreSaleIds,
                            onToggleItem = onToggleChecklistItem,
                            onResetChecklist = onResetChecklist,
                            onActionClick = onOpenSettingsAction,
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    RiskScoreGaugeCard(
                        assessment = uiState.riskAssessment,
                        onRefreshAudit = onRefreshAudit,
                    )
                    DeviceDiagnosticsCard(
                        diagnostics = uiState.riskAssessment.diagnostics,
                        androidVersion = uiState.securityAudit.androidVersionLabel,
                    )
                    FourStageWizardCard(
                        checkedIds = uiState.checkedPreSaleIds,
                        onApplyRecommendedPresetAndGo = onApplyRecommendedPresetAndGo,
                    )
                    PreSaleChecklistCard(
                        checkedIds = uiState.checkedPreSaleIds,
                        onToggleItem = onToggleChecklistItem,
                        onResetChecklist = onResetChecklist,
                        onActionClick = onOpenSettingsAction,
                    )
                    HonestSecurityNoteCard()
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun DeviceDiagnosticsCard(
    diagnostics: List<DiagnosticCheckResult>,
    androidVersion: String,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("device_diagnostics_card"),
        shape = MaterialTheme.shapes.large,
        color = colorScheme.surface,
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.presale_diagnostics_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                }

                if (androidVersion.isNotBlank()) {
                    Text(
                        text = androidVersion,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                    )
                }
            }

            diagnostics.forEachIndexed { index, item ->
                DiagnosticItemRow(item = item)
                if (index < diagnostics.lastIndex) {
                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.65f))
                }
            }
        }
    }
}

@Composable
private fun DiagnosticItemRow(item: DiagnosticCheckResult) {
    val colorScheme = MaterialTheme.colorScheme
    val (icon, tint) = when (item.severity) {
        DiagnosticSeverity.PASS -> Icons.Rounded.CheckCircle to colorScheme.secondary
        DiagnosticSeverity.WARNING -> Icons.Rounded.WarningAmber to colorScheme.tertiary
        DiagnosticSeverity.RISK -> Icons.Rounded.ErrorOutline to colorScheme.error
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(item.id),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp),
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = "+${item.earnedPoints}/${item.maxPoints}",
                    style = MonoMetricSmall,
                    color = tint,
                )
            }
            Text(
                text = item.detail,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FourStageWizardCard(
    checkedIds: Set<String>,
    onApplyRecommendedPresetAndGo: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("four_stage_wizard_card"),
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
                    imageVector = Icons.Rounded.Route,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.presale_wizard_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurface,
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PreSaleStage.entries.forEach { stage ->
                    val stageItems = PreSaleCatalog.items.filter { it.stage == stage }
                    val done = stageItems.isNotEmpty() && stageItems.all { it.id in checkedIds }
                    val badgeBg = if (done) colorScheme.secondary else colorScheme.primaryContainer
                    val badgeFg = if (done) colorScheme.onSecondary else colorScheme.onPrimaryContainer

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(badgeBg),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "已完成",
                                    tint = badgeFg,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Text(
                                    text = stage.stepNumber.toString(),
                                    style = MonoMetricSmall,
                                    color = badgeFg,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = stage.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (done) colorScheme.secondary else colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stage.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onApplyRecommendedPresetAndGo,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("apply_presale_preset_button"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CleaningServices,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.presale_apply_preset),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun PreSaleChecklistCard(
    checkedIds: Set<String>,
    onToggleItem: (String) -> Unit,
    onResetChecklist: () -> Unit,
    onActionClick: (PreSaleSettingsAction) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("presale_checklist_card"),
        shape = MaterialTheme.shapes.large,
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Checklist,
                        contentDescription = null,
                        tint = colorScheme.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.presale_checklist_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = colorScheme.onSurface,
                    )
                }

                if (checkedIds.isNotEmpty()) {
                    TextButton(
                        onClick = onResetChecklist,
                        modifier = Modifier.testTag("reset_checklist_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.presale_reset_checklist))
                    }
                }
            }

            PreSaleCatalog.items.forEachIndexed { index, item ->
                val checked = item.id in checkedIds
                ChecklistItemRow(
                    item = item,
                    checked = checked,
                    onToggle = { onToggleItem(item.id) },
                    onActionClick = { onActionClick(item.settingsAction) },
                )
                if (index < PreSaleCatalog.items.lastIndex) {
                    HorizontalDivider(color = colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun ChecklistItemRow(
    item: PreSaleChecklistItem,
    checked: Boolean,
    onToggle: () -> Unit,
    onActionClick: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("checklist_item_${item.id}"),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.testTag("checklist_checkbox_${item.id}"),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = "阶段 ${item.stage.stepNumber}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    )
                }
                Text(
                    text = "+${item.weightPoints}分",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (checked) colorScheme.secondary else colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.labelLarge,
                color = if (checked) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
            )

            Text(
                text = item.description,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )

            if (item.settingsAction != PreSaleSettingsAction.NONE) {
                Spacer(modifier = Modifier.height(2.dp))
                OutlinedButton(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("checklist_action_${item.id}"),
                ) {
                    Text(
                        text = item.settingsAction.buttonLabel,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun HonestSecurityNoteCard() {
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
                    text = stringResource(R.string.presale_honest_note_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = colorScheme.onSurface,
                )
            }
            Text(
                text = stringResource(R.string.presale_honest_note_body),
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
