package com.example.model

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class WipePattern(
    val label: String,
    val badge: String,
    val description: String,
) {
    ZEROS("全零覆写", "0x00", "写入全 0 字节流，速度最快"),
    ONES("全一覆写", "0xFF", "写入全 1 字节流，反转空闲位"),
    RANDOM("随机字节", "RND", "高熵不可压缩随机数据，防恢复"),
    ALTERNATING("DoD 交替", "MIX", "按 0x00 → 0xFF → 随机 逐轮循环"),
}

enum class WipeScope(
    val label: String,
    val capBytes: Long?,
) {
    FULL_FREE("全部剩余", null),
    CAP_512MB("512 MB", 512L * 1024L * 1024L),
    CAP_1GB("1 GB", 1024L * 1024L * 1024L),
    CAP_2GB("2 GB", 2L * 1024L * 1024L * 1024L),
    CAP_5GB("5 GB", 5L * 1024L * 1024L * 1024L),
}

enum class WipePhase {
    IDLE,
    PREPARING,
    WRITING,
    SYNCING,
    CLEANING,
    PAUSED,
    COMPLETED,
    STOPPED,
    ERROR;

    val isActive: Boolean
        get() = this == PREPARING || this == WRITING || this == SYNCING || this == CLEANING || this == PAUSED

    val isRunning: Boolean
        get() = this == PREPARING || this == WRITING || this == SYNCING || this == CLEANING
}

data class StorageSnapshot(
    val totalBytes: Long = 0L,
    val availableBytes: Long = 0L,
    val wipeBufferBytes: Long = 0L,
) {
    val usedExcludingWipeBytes: Long
        get() = max(0L, totalBytes - availableBytes - wipeBufferBytes)

    val usedRatio: Float
        get() = if (totalBytes > 0L) (usedExcludingWipeBytes.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f) else 0f

    val wipeBufferRatio: Float
        get() = if (totalBytes > 0L) (wipeBufferBytes.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f) else 0f

    val freeRatio: Float
        get() = if (totalBytes > 0L) (availableBytes.toDouble() / totalBytes).toFloat().coerceIn(0f, 1f) else 0f
}

data class WipeConfig(
    val plannedPasses: Int = 3,
    val isInfiniteLoop: Boolean = false,
    val pattern: WipePattern = WipePattern.ALTERNATING,
    val scope: WipeScope = WipeScope.FULL_FREE,
    val safetyReserveMb: Int = 256,
    val forceFsync: Boolean = true,
    val keepScreenOn: Boolean = true,
)

data class WipeTelemetry(
    val phase: WipePhase = WipePhase.IDLE,
    val currentPass: Int = 0,
    val totalPasses: Int? = 3,
    val activePatternBadge: String = "0x00",
    val passWrittenBytes: Long = 0L,
    val passTargetBytes: Long = 0L,
    val totalWrittenBytes: Long = 0L,
    val overallTargetBytes: Long? = null,
    val currentSpeedBytesPerSec: Double = 0.0,
    val averageSpeedBytesPerSec: Double = 0.0,
    val peakSpeedBytesPerSec: Double = 0.0,
    val speedHistoryMbPerSec: List<Float> = emptyList(),
    val elapsedMillis: Long = 0L,
    val etaMillis: Long? = null,
    val completedPassesCount: Int = 0,
    val statusDetail: String = "等待启动剩余空间覆写",
    val errorMessage: String? = null,
) {
    val passProgress: Float
        get() = when {
            phase == WipePhase.COMPLETED -> 1f
            passTargetBytes > 0L -> (passWrittenBytes.toDouble() / passTargetBytes).toFloat().coerceIn(0f, 1f)
            else -> 0f
        }

    val overallProgress: Float
        get() = when {
            phase == WipePhase.COMPLETED -> 1f
            totalPasses != null && totalPasses > 0 -> {
                val completedFraction = completedPassesCount.toFloat() / totalPasses.toFloat()
                val currentFraction = if (phase.isActive && completedPassesCount < totalPasses) {
                    passProgress / totalPasses.toFloat()
                } else {
                    0f
                }
                (completedFraction + currentFraction).coerceIn(0f, 1f)
            }
            else -> passProgress
        }
}

data class WipeHistoryRecord(
    val id: Long,
    val timestampMillis: Long,
    val patternLabel: String,
    val passesCompleted: Int,
    val plannedPasses: Int?,
    val totalBytesWritten: Long,
    val avgSpeedMbPerSec: Double,
    val peakSpeedMbPerSec: Double,
    val durationMillis: Long,
    val statusLabel: String,
    val isCompleted: Boolean,
    val isFullSpaceWipe: Boolean = false,
    val usesHighEntropyPattern: Boolean = false,
)

object FormatUtils {
    private const val KB = 1024.0
    private const val MB = 1024.0 * 1024.0
    private const val GB = 1024.0 * 1024.0 * 1024.0

    fun formatBytes(bytes: Long): String {
        val safe = max(0L, bytes).toDouble()
        return when {
            safe >= GB -> String.format(Locale.US, "%.2f GB", safe / GB)
            safe >= MB -> String.format(Locale.US, "%.1f MB", safe / MB)
            safe >= KB -> String.format(Locale.US, "%.0f KB", safe / KB)
            else -> "${max(0L, bytes)} B"
        }
    }

    fun formatSpeedValue(bytesPerSec: Double): String {
        val mbPerSec = max(0.0, bytesPerSec) / MB
        return when {
            mbPerSec >= 1000.0 -> String.format(Locale.US, "%.2f", mbPerSec / 1024.0)
            mbPerSec >= 100.0 -> String.format(Locale.US, "%.0f", mbPerSec)
            mbPerSec >= 10.0 -> String.format(Locale.US, "%.1f", mbPerSec)
            else -> String.format(Locale.US, "%.1f", mbPerSec)
        }
    }

    fun formatSpeedUnit(bytesPerSec: Double): String {
        val mbPerSec = max(0.0, bytesPerSec) / MB
        return if (mbPerSec >= 1000.0) "GB/s" else "MB/s"
    }

    fun formatSpeedCompact(bytesPerSec: Double): String {
        val mbPerSec = max(0.0, bytesPerSec) / MB
        return when {
            mbPerSec >= 1000.0 -> String.format(Locale.US, "%.2f GB/s", mbPerSec / 1024.0)
            mbPerSec >= 100.0 -> String.format(Locale.US, "%.0f MB/s", mbPerSec)
            else -> String.format(Locale.US, "%.1f MB/s", mbPerSec)
        }
    }

    fun formatDuration(millis: Long): String {
        val totalSeconds = max(0L, millis / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatPercent(progress: Float): String {
        val pct = (progress.coerceIn(0f, 1f) * 100f)
        return String.format(Locale.US, "%.1f%%", pct)
    }

    fun formatTimestamp(millis: Long): String {
        val formatter = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        return formatter.format(Date(millis))
    }
}
