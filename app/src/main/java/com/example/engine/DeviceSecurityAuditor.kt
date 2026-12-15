package com.example.engine

import android.app.KeyguardManager
import android.app.admin.DevicePolicyManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.example.model.DeviceSecurityAudit
import com.example.model.PreSaleSettingsAction
import com.example.model.WipeHistoryRecord

class DeviceSecurityAuditor(private val context: Context) {

    fun audit(
        history: List<WipeHistoryRecord>,
        residualWipeBytes: Long,
    ): DeviceSecurityAudit {
        val (encrypted, encryptionLabel) = inspectStorageEncryption()
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isScreenLockSet = runCatching { keyguardManager?.isDeviceSecure == true }.getOrDefault(false)

        val completedRuns = history.filter { it.isCompleted && it.passesCompleted > 0 }
        val hasCompletedFullSpaceWipe = completedRuns.any { it.isFullSpaceWipe }
        val hasCompletedHighEntropyWipe = completedRuns.any { it.isFullSpaceWipe && it.usesHighEntropyPattern }

        return DeviceSecurityAudit(
            isHardwareEncrypted = encrypted,
            encryptionLabel = encryptionLabel,
            isScreenLockSet = isScreenLockSet,
            hasCompletedFullSpaceWipe = hasCompletedFullSpaceWipe,
            hasCompletedHighEntropyWipe = hasCompletedHighEntropyWipe,
            hasAnyCompletedWipe = completedRuns.isNotEmpty(),
            residualWipeBytes = residualWipeBytes,
            androidVersionLabel = "Android ${Build.VERSION.RELEASE}",
        )
    }

    @Suppress("DEPRECATION")
    private fun inspectStorageEncryption(): Pair<Boolean, String> {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
        val status = runCatching { dpm?.storageEncryptionStatus }.getOrNull()
        return when (status) {
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_PER_USER ->
                true to "文件级硬件加密 (FBE)"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE ->
                true to "全盘存储加密 (Active)"
            DevicePolicyManager.ENCRYPTION_STATUS_ACTIVE_DEFAULT_KEY ->
                true to "默认密钥存储加密"
            DevicePolicyManager.ENCRYPTION_STATUS_INACTIVE -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    true to "系统级文件加密 (Android ${Build.VERSION.RELEASE})"
                } else {
                    false to "未检测到存储加密"
                }
            }
            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    true to "文件级硬件加密 (Android ${Build.VERSION.RELEASE})"
                } else {
                    false to "加密状态未知"
                }
            }
        }
    }

    companion object {
        /**
         * Safely opens the matching Android system settings screen using zero-permission Intents,
         * falling back to main Settings if the OEM removed a sub-settings activity.
         */
        fun openSystemSettings(context: Context, action: PreSaleSettingsAction): Boolean {
            val intentActions = when (action) {
                PreSaleSettingsAction.ACCOUNTS -> listOf(
                    Settings.ACTION_SYNC_SETTINGS,
                    Settings.ACTION_SETTINGS,
                )
                PreSaleSettingsAction.SECURITY -> listOf(
                    Settings.ACTION_SECURITY_SETTINGS,
                    Settings.ACTION_SETTINGS,
                )
                PreSaleSettingsAction.FACTORY_RESET -> listOf(
                    Settings.ACTION_PRIVACY_SETTINGS,
                    Settings.ACTION_SETTINGS,
                )
                PreSaleSettingsAction.NONE, PreSaleSettingsAction.GO_WIPE_CONSOLE -> return false
            }

            for (intentAction in intentActions) {
                val intent = Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    context.startActivity(intent)
                    return true
                } catch (_: ActivityNotFoundException) {
                    // Try next fallback action
                } catch (_: SecurityException) {
                    // Try next fallback action
                }
            }
            return false
        }
    }
}
