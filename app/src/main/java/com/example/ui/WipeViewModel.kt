package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.WipePreferencesRepository
import com.example.engine.DeviceSecurityAuditor
import com.example.engine.FreeSpaceWiperEngine
import com.example.model.DeviceSecurityAudit
import com.example.model.FormatUtils
import com.example.model.PreSaleCatalog
import com.example.model.RiskAssessment
import com.example.model.RiskAssessmentEvaluator
import com.example.model.StorageSnapshot
import com.example.model.WipeConfig
import com.example.model.WipeHistoryRecord
import com.example.model.WipePattern
import com.example.model.WipePhase
import com.example.model.WipeScope
import com.example.model.WipeTelemetry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class WipeUiState(
    val storage: StorageSnapshot = StorageSnapshot(),
    val config: WipeConfig = WipeConfig(),
    val telemetry: WipeTelemetry = WipeTelemetry(),
    val history: List<WipeHistoryRecord> = emptyList(),
    val securityAudit: DeviceSecurityAudit = DeviceSecurityAudit(),
    val riskAssessment: RiskAssessment = RiskAssessment(),
    val checkedPreSaleIds: Set<String> = emptySet(),
    val darkTheme: Boolean = true,
    val showConfirmDialog: Boolean = false,
    val snackbarMessage: String? = null,
)

class WipeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = WipePreferencesRepository(application.applicationContext)
    private val engine = FreeSpaceWiperEngine(application.applicationContext)
    private val auditor = DeviceSecurityAuditor(application.applicationContext)

    private val _uiState = MutableStateFlow(WipeUiState())
    val uiState: StateFlow<WipeUiState> = _uiState.asStateFlow()

    private var wipeJob: Job? = null

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { stored ->
                val snapshot = _uiState.value.storage
                val audit = auditor.audit(
                    history = stored.history,
                    residualWipeBytes = snapshot.wipeBufferBytes,
                )
                val assessment = RiskAssessmentEvaluator.evaluate(
                    audit = audit,
                    checkedIds = stored.checkedPreSaleIds,
                )
                _uiState.update { state ->
                    state.copy(
                        config = if (state.telemetry.phase.isActive) state.config else stored.config,
                        darkTheme = stored.darkTheme,
                        history = stored.history,
                        checkedPreSaleIds = stored.checkedPreSaleIds,
                        securityAudit = audit,
                        riskAssessment = assessment,
                    )
                }
            }
        }

        // Auto-detect and clean up any residual wipe files from an abnormal termination
        viewModelScope.launch(Dispatchers.IO) {
            val residualBytes = engine.calculateWorkspaceSize()
            if (residualBytes > 0L) {
                val freed = engine.cleanupWorkspace()
                val snapshot = engine.inspectStorage()
                updateStorageAndAudit(
                    snapshot = snapshot,
                    snackbar = "检测到上次异常残留临时文件，已自动释放 ${FormatUtils.formatBytes(freed)}",
                )
            } else {
                val snapshot = engine.inspectStorage()
                updateStorageAndAudit(snapshot = snapshot, snackbar = null)
            }
        }
    }

    private fun updateStorageAndAudit(snapshot: StorageSnapshot, snackbar: String? = null) {
        _uiState.update { state ->
            val audit = auditor.audit(
                history = state.history,
                residualWipeBytes = snapshot.wipeBufferBytes,
            )
            val assessment = RiskAssessmentEvaluator.evaluate(
                audit = audit,
                checkedIds = state.checkedPreSaleIds,
            )
            state.copy(
                storage = snapshot,
                securityAudit = audit,
                riskAssessment = assessment,
                snackbarMessage = snackbar ?: state.snackbarMessage,
            )
        }
    }

    fun refreshStorage() {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = engine.inspectStorage()
            updateStorageAndAudit(snapshot = snapshot)
        }
    }

    fun refreshSecurityAudit(showToast: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val snapshot = engine.inspectStorage()
            updateStorageAndAudit(
                snapshot = snapshot,
                snackbar = if (showToast) "已完成设备加密与卖机风险重新体检" else null,
            )
        }
    }

    fun togglePreSaleChecklistItem(itemId: String) {
        viewModelScope.launch {
            repository.togglePreSaleChecklistItem(itemId)
        }
    }

    fun resetPreSaleChecklist() {
        viewModelScope.launch {
            repository.resetPreSaleChecklist()
            _uiState.update { it.copy(snackbarMessage = "已重置卖机前检查清单") }
        }
    }

    /**
     * Applies the recommended pre-sale wipe preset:
     * 2 passes · DoD Alternating · Full Free Space · Forced fsync.
     * Returns true if applied (not currently busy wiping).
     */
    fun applyPreSaleRecommendedPreset(): Boolean {
        if (_uiState.value.telemetry.phase.isActive) {
            _uiState.update { it.copy(snackbarMessage = "当前正在擦除中，请等待完成或中止后再应用方案") }
            return false
        }
        val recommended = _uiState.value.config.copy(
            plannedPasses = 2,
            isInfiniteLoop = false,
            pattern = WipePattern.ALTERNATING,
            scope = WipeScope.FULL_FREE,
            forceFsync = true,
            keepScreenOn = true,
        )
        applyConfig(recommended)
        _uiState.update {
            it.copy(snackbarMessage = "已应用卖机推荐方案（2 轮 · DoD 交替 · 全部剩余空间 · 强制落盘）")
        }
        return true
    }

    fun showMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun cleanResidualManually() {
        if (_uiState.value.telemetry.phase.isActive) return
        viewModelScope.launch(Dispatchers.IO) {
            val freed = engine.cleanupWorkspace()
            val snapshot = engine.inspectStorage()
            val msg = if (freed > 0L) {
                "已清理残留临时覆写文件，释放 ${FormatUtils.formatBytes(freed)}"
            } else {
                "当前无残留临时文件，空间状态正常"
            }
            updateStorageAndAudit(snapshot = snapshot, snackbar = msg)
        }
    }

    fun toggleDarkTheme() {
        val next = !_uiState.value.darkTheme
        _uiState.update { it.copy(darkTheme = next) }
        viewModelScope.launch { repository.saveDarkTheme(next) }
    }

    fun updatePassPreset(passes: Int?, infinite: Boolean) {
        if (_uiState.value.telemetry.phase.isActive) return
        val updated = _uiState.value.config.copy(
            plannedPasses = passes?.coerceIn(1, 50) ?: _uiState.value.config.plannedPasses,
            isInfiniteLoop = infinite,
        )
        applyConfig(updated)
    }

    fun adjustCustomPasses(delta: Int) {
        if (_uiState.value.telemetry.phase.isActive) return
        val nextPasses = (_uiState.value.config.plannedPasses + delta).coerceIn(1, 50)
        val updated = _uiState.value.config.copy(
            plannedPasses = nextPasses,
            isInfiniteLoop = false,
        )
        applyConfig(updated)
    }

    fun updatePattern(pattern: WipePattern) {
        if (_uiState.value.telemetry.phase.isActive) return
        applyConfig(_uiState.value.config.copy(pattern = pattern))
    }

    fun updateScope(scope: WipeScope) {
        if (_uiState.value.telemetry.phase.isActive) return
        applyConfig(_uiState.value.config.copy(scope = scope))
    }

    fun updateSafetyReserveMb(mb: Int) {
        if (_uiState.value.telemetry.phase.isActive) return
        applyConfig(_uiState.value.config.copy(safetyReserveMb = mb.coerceIn(64, 2048)))
    }

    fun updateForceFsync(enabled: Boolean) {
        if (_uiState.value.telemetry.phase.isActive) return
        applyConfig(_uiState.value.config.copy(forceFsync = enabled))
    }

    fun updateKeepScreenOn(enabled: Boolean) {
        applyConfig(_uiState.value.config.copy(keepScreenOn = enabled))
    }

    private fun applyConfig(config: WipeConfig) {
        _uiState.update { state ->
            val resetTelemetry = if (!state.telemetry.phase.isActive) {
                state.telemetry.copy(
                    totalPasses = if (config.isInfiniteLoop) null else config.plannedPasses,
                    activePatternBadge = config.pattern.badge,
                )
            } else {
                state.telemetry
            }
            state.copy(config = config, telemetry = resetTelemetry)
        }
        viewModelScope.launch { repository.saveConfig(config) }
    }

    fun requestStartWipe() {
        if (_uiState.value.telemetry.phase.isActive) return
        _uiState.update { it.copy(showConfirmDialog = true) }
    }

    fun dismissConfirmDialog() {
        _uiState.update { it.copy(showConfirmDialog = false) }
    }

    fun confirmAndStartWipe() {
        _uiState.update { it.copy(showConfirmDialog = false) }
        if (wipeJob?.isActive == true) return

        val activeConfig = _uiState.value.config
        wipeJob = viewModelScope.launch {
            try {
                val finalTelemetry = engine.runWipe(
                    config = activeConfig,
                    onTelemetry = { telemetry ->
                        _uiState.update { it.copy(telemetry = telemetry) }
                    },
                    onStorageChanged = { snapshot ->
                        updateStorageAndAudit(snapshot = snapshot)
                    },
                )
                recordHistoryIfNeeded(activeConfig, finalTelemetry)
            } catch (_: CancellationException) {
                // Handled inside engine finally block
            }
        }
    }

    fun togglePauseResume() {
        val currentPhase = _uiState.value.telemetry.phase
        if (currentPhase == WipePhase.PAUSED) {
            engine.setPaused(false)
        } else if (currentPhase.isRunning) {
            engine.setPaused(true)
        }
    }

    fun stopWipe() {
        if (!_uiState.value.telemetry.phase.isActive) return
        engine.requestStop()
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearHistory()
            _uiState.update { it.copy(snackbarMessage = "已清空历史擦除记录") }
        }
    }

    fun consumeSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    private suspend fun recordHistoryIfNeeded(config: WipeConfig, result: WipeTelemetry) {
        if (result.totalWrittenBytes <= 0L && result.phase != WipePhase.COMPLETED) return
        val statusText = when (result.phase) {
            WipePhase.COMPLETED -> "已完成"
            WipePhase.STOPPED -> "手动中止"
            WipePhase.ERROR -> "写入受阻"
            else -> "已结束"
        }
        val isFullSpace = config.scope == WipeScope.FULL_FREE
        val isHighEntropy = config.pattern == WipePattern.RANDOM || config.pattern == WipePattern.ALTERNATING
        val record = WipeHistoryRecord(
            id = System.currentTimeMillis(),
            timestampMillis = System.currentTimeMillis(),
            patternLabel = config.pattern.label,
            passesCompleted = result.completedPassesCount,
            plannedPasses = if (config.isInfiniteLoop) null else config.plannedPasses,
            totalBytesWritten = result.totalWrittenBytes,
            avgSpeedMbPerSec = result.averageSpeedBytesPerSec / (1024.0 * 1024.0),
            peakSpeedMbPerSec = result.peakSpeedBytesPerSec / (1024.0 * 1024.0),
            durationMillis = result.elapsedMillis,
            statusLabel = statusText,
            isCompleted = result.phase == WipePhase.COMPLETED,
            isFullSpaceWipe = isFullSpace,
            usesHighEntropyPattern = isHighEntropy,
        )
        repository.addHistoryRecord(record)

        // Automatically mark the post-reset wipe checklist item completed when a full-space wipe finishes
        if (result.phase == WipePhase.COMPLETED && isFullSpace && result.completedPassesCount > 0) {
            repository.markPreSaleChecklistItemChecked(PreSaleCatalog.ID_POST_RESET_WIPE)
        }
    }

    override fun onCleared() {
        engine.requestStop()
        super.onCleared()
    }
}
