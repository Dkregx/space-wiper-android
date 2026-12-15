package com.example.model

enum class RiskLevel(
    val label: String,
    val summary: String,
) {
    HIGH("高风险", "当前仍存在明显数据恢复或账号锁风险，不建议直接出售"),
    MEDIUM("中风险", "已具备基础防护，建议完成剩余关键步骤以降低风险"),
    LOW("低风险", "核心防恢复措施已基本到位，核对完剩余清单即可交机"),
    READY("可安全出售", "密钥销毁、剩余空间覆写与卖机检查均已就绪"),
}

enum class PreSaleSettingsAction(val buttonLabel: String) {
    NONE(""),
    ACCOUNTS("账号设置"),
    SECURITY("锁屏与安全"),
    FACTORY_RESET("重置设置"),
    GO_WIPE_CONSOLE("前往覆写"),
}

enum class PreSaleStage(
    val stepNumber: Int,
    val title: String,
    val subtitle: String,
) {
    BACKUP_UNBIND(1, "备份数据与账号解绑", "先保全个人资料，再退出云账号与查找设备，避免买家遇激活锁"),
    FACTORY_RESET(2, "恢复出厂设置（销毁主密钥）", "现代安卓最核心的防恢复步骤，直接摧毁原硬件文件加密密钥"),
    FREE_SPACE_WIPE(3, "开机后覆写全部剩余空间", "跳过登录直接开机，运行 2 轮 DoD 交替覆写强迫闪存回收旧块"),
    PHYSICAL_FINAL(4, "物理拔卡与最终核验", "取出实体 SIM / 存储卡并确认零临时残留，即可放心交机"),
}

data class PreSaleChecklistItem(
    val id: String,
    val stage: PreSaleStage,
    val title: String,
    val description: String,
    val weightPoints: Int,
    val settingsAction: PreSaleSettingsAction = PreSaleSettingsAction.NONE,
)

object PreSaleCatalog {
    const val ID_BACKUP_DATA = "backup_data"
    const val ID_REMOVE_ACCOUNTS = "remove_accounts"
    const val ID_REMOVE_LOCK_SCREEN = "remove_lock_screen"
    const val ID_FACTORY_RESET = "factory_reset"
    const val ID_POST_RESET_WIPE = "post_reset_wipe"
    const val ID_REMOVE_SIM_SD = "remove_sim_sd"

    val items: List<PreSaleChecklistItem> = listOf(
        PreSaleChecklistItem(
            id = ID_BACKUP_DATA,
            stage = PreSaleStage.BACKUP_UNBIND,
            title = "已备份重要资料与验证器",
            description = "照片、聊天记录、通讯录以及双因素验证器 (2FA) 密钥均已安全迁移",
            weightPoints = 6,
            settingsAction = PreSaleSettingsAction.NONE,
        ),
        PreSaleChecklistItem(
            id = ID_REMOVE_ACCOUNTS,
            stage = PreSaleStage.BACKUP_UNBIND,
            title = "已退出云账号并关闭查找设备",
            description = "退出 Google / 厂商云账号，防止买家开机触发 FRP 激活锁",
            weightPoints = 10,
            settingsAction = PreSaleSettingsAction.ACCOUNTS,
        ),
        PreSaleChecklistItem(
            id = ID_REMOVE_LOCK_SCREEN,
            stage = PreSaleStage.BACKUP_UNBIND,
            title = "已关闭锁屏密码与生物识别",
            description = "清除 PIN、图案、指纹与人脸，避免重置前或交机时产生解锁障碍",
            weightPoints = 6,
            settingsAction = PreSaleSettingsAction.SECURITY,
        ),
        PreSaleChecklistItem(
            id = ID_FACTORY_RESET,
            stage = PreSaleStage.FACTORY_RESET,
            title = "已执行系统「恢复出厂设置」",
            description = "彻底销毁原系统文件级加密 (FBE) 硬件密钥，令历史加密块永久失效",
            weightPoints = 14,
            settingsAction = PreSaleSettingsAction.FACTORY_RESET,
        ),
        PreSaleChecklistItem(
            id = ID_POST_RESET_WIPE,
            stage = PreSaleStage.FREE_SPACE_WIPE,
            title = "重置后已完成全盘剩余空间覆写",
            description = "建议使用本应用以 DoD 交替或随机模式完整覆写 1～2 轮全部剩余空间",
            weightPoints = 8,
            settingsAction = PreSaleSettingsAction.GO_WIPE_CONSOLE,
        ),
        PreSaleChecklistItem(
            id = ID_REMOVE_SIM_SD,
            stage = PreSaleStage.PHYSICAL_FINAL,
            title = "已取出实体 SIM 卡与外置存储卡",
            description = "检查卡槽并确认无遗留实体卡，如使用 eSIM 请在重置时一并清除",
            weightPoints = 6,
            settingsAction = PreSaleSettingsAction.NONE,
        ),
    )
}

enum class DiagnosticSeverity {
    PASS,
    WARNING,
    RISK,
}

data class DiagnosticCheckResult(
    val id: String,
    val title: String,
    val detail: String,
    val severity: DiagnosticSeverity,
    val earnedPoints: Int,
    val maxPoints: Int,
)

data class DeviceSecurityAudit(
    val isHardwareEncrypted: Boolean = true,
    val encryptionLabel: String = "文件级硬件加密 (FBE)",
    val isScreenLockSet: Boolean = false,
    val hasCompletedFullSpaceWipe: Boolean = false,
    val hasCompletedHighEntropyWipe: Boolean = false,
    val hasAnyCompletedWipe: Boolean = false,
    val residualWipeBytes: Long = 0L,
    val androidVersionLabel: String = "",
)

data class RiskAssessment(
    val score: Int = 0,
    val level: RiskLevel = RiskLevel.HIGH,
    val diagnostics: List<DiagnosticCheckResult> = emptyList(),
    val checkedIds: Set<String> = emptySet(),
    val pendingRisks: List<String> = emptyList(),
) {
    val checklistCompletedCount: Int
        get() = PreSaleCatalog.items.count { it.id in checkedIds }

    val checklistTotalCount: Int
        get() = PreSaleCatalog.items.size
}

object RiskAssessmentEvaluator {

    fun evaluate(
        audit: DeviceSecurityAudit,
        checkedIds: Set<String>,
    ): RiskAssessment {
        val diagnostics = mutableListOf<DiagnosticCheckResult>()
        val pendingRisks = mutableListOf<String>()

        // 1. Hardware Storage Encryption (18 pts)
        val encEarned = if (audit.isHardwareEncrypted) 18 else 0
        diagnostics += DiagnosticCheckResult(
            id = "diag_encryption",
            title = "系统存储加密状态",
            detail = if (audit.isHardwareEncrypted) {
                "${audit.encryptionLabel} 已启用，删除文件后密钥难以还原"
            } else {
                "未检测到活跃硬件加密，强烈建议执行多轮随机覆写"
            },
            severity = if (audit.isHardwareEncrypted) DiagnosticSeverity.PASS else DiagnosticSeverity.RISK,
            earnedPoints = encEarned,
            maxPoints = 18,
        )
        if (!audit.isHardwareEncrypted) {
            pendingRisks += "设备未开启硬件存储加密，普通恢复风险显著偏高"
        }

        // 2. Full Free-Space Wipe Coverage (18 pts)
        val wipeEarned = when {
            audit.hasCompletedFullSpaceWipe && audit.hasCompletedHighEntropyWipe -> 18
            audit.hasCompletedFullSpaceWipe -> 14
            audit.hasAnyCompletedWipe -> 7
            else -> 0
        }
        val wipeSeverity = when {
            wipeEarned >= 18 -> DiagnosticSeverity.PASS
            wipeEarned >= 7 -> DiagnosticSeverity.WARNING
            else -> DiagnosticSeverity.RISK
        }
        val wipeDetail = when {
            audit.hasCompletedFullSpaceWipe && audit.hasCompletedHighEntropyWipe ->
                "已完成全盘剩余空间高熵（随机/DoD）覆写"
            audit.hasCompletedFullSpaceWipe ->
                "已完成全盘剩余空间覆写，建议追加一轮随机/DoD 覆写更稳妥"
            audit.hasAnyCompletedWipe ->
                "仅检测到限定容量测试覆写，尚未完整覆写全部剩余空间"
            else ->
                "尚未检测到已完成的剩余空间覆写记录"
        }
        diagnostics += DiagnosticCheckResult(
            id = "diag_wipe_coverage",
            title = "全盘剩余空间覆写记录",
            detail = wipeDetail,
            severity = wipeSeverity,
            earnedPoints = wipeEarned,
            maxPoints = 18,
        )
        if (wipeEarned < 18) {
            pendingRisks += "尚未完成「全部剩余空间」随机或 DoD 交替覆写"
        }

        // 3. Screen Lock Removal Check (8 pts)
        val lockEarned = if (!audit.isScreenLockSet) 8 else 0
        diagnostics += DiagnosticCheckResult(
            id = "diag_screen_lock",
            title = "锁屏密码与安全锁",
            detail = if (!audit.isScreenLockSet) {
                "当前未设置锁屏密码，符合二手交机要求"
            } else {
                "检测到设备仍设置了锁屏密码，卖机前建议先解除并退出云账号"
            },
            severity = if (!audit.isScreenLockSet) DiagnosticSeverity.PASS else DiagnosticSeverity.WARNING,
            earnedPoints = lockEarned,
            maxPoints = 8,
        )
        if (audit.isScreenLockSet) {
            pendingRisks += "检测到系统锁屏密码仍开启，出机前请先关闭"
        }

        // 4. Residual Workspace Cleanliness (6 pts)
        val cleanEarned = if (audit.residualWipeBytes == 0L) 6 else 0
        diagnostics += DiagnosticCheckResult(
            id = "diag_residual",
            title = "临时覆写块残留检测",
            detail = if (audit.residualWipeBytes == 0L) {
                "临时覆写工作区干净，无残余文件占用空间"
            } else {
                "发现 ${FormatUtils.formatBytes(audit.residualWipeBytes)} 临时覆写残留，请先清理"
            },
            severity = if (audit.residualWipeBytes == 0L) DiagnosticSeverity.PASS else DiagnosticSeverity.RISK,
            earnedPoints = cleanEarned,
            maxPoints = 6,
        )
        if (audit.residualWipeBytes > 0L) {
            pendingRisks += "存在未释放的临时覆写文件，请清理后再验机"
        }

        // Checklist score (total 50 pts)
        val autoScore = diagnostics.sumOf { it.earnedPoints }
        val checklistScore = PreSaleCatalog.items
            .filter { it.id in checkedIds }
            .sumOf { it.weightPoints }

        if (PreSaleCatalog.ID_FACTORY_RESET !in checkedIds) {
            pendingRisks += "尚未确认执行「恢复出厂设置」（销毁硬件主密钥最关键一步）"
        }
        if (PreSaleCatalog.ID_REMOVE_ACCOUNTS !in checkedIds) {
            pendingRisks += "尚未确认退出云账号与查找设备，买家可能遭遇激活锁"
        }

        val totalScore = (autoScore + checklistScore).coerceIn(0, 100)
        val level = when {
            totalScore >= 90 && PreSaleCatalog.ID_FACTORY_RESET in checkedIds && PreSaleCatalog.ID_REMOVE_ACCOUNTS in checkedIds ->
                RiskLevel.READY
            totalScore >= 72 -> RiskLevel.LOW
            totalScore >= 45 -> RiskLevel.MEDIUM
            else -> RiskLevel.HIGH
        }

        return RiskAssessment(
            score = totalScore,
            level = level,
            diagnostics = diagnostics,
            checkedIds = checkedIds,
            pendingRisks = pendingRisks.take(4),
        )
    }
}
