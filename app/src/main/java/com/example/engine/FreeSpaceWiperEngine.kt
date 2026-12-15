package com.example.engine

import android.content.Context
import android.os.StatFs
import com.example.model.StorageSnapshot
import com.example.model.WipeConfig
import com.example.model.WipePattern
import com.example.model.WipePhase
import com.example.model.WipeTelemetry
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.SecureRandom
import java.util.ArrayDeque
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

class FreeSpaceWiperEngine(private val context: Context) {

    companion object {
        private const val WORKSPACE_DIR_NAME = "wipe_workspace"
        private const val FILE_EXTENSION = ".wipe"
        private const val IO_BUFFER_BYTES = 4 * 1024 * 1024 // 4 MB write block
        private const val MAX_CHUNK_FILE_BYTES = 512L * 1024L * 1024L // 512 MB per file
        private const val TELEMETRY_INTERVAL_MS = 220L
        private const val SPEED_WINDOW_MS = 1200L
        private const val MAX_SPEED_SAMPLES = 60
        private const val MB_BYTES = 1024L * 1024L
    }

    private val workspaceDir: File
        get() = File(context.cacheDir, WORKSPACE_DIR_NAME)

    private val paused = AtomicBoolean(false)
    private val stopRequested = AtomicBoolean(false)

    fun setPaused(isPaused: Boolean) {
        paused.set(isPaused)
    }

    fun requestStop() {
        stopRequested.set(true)
        paused.set(false)
    }

    fun inspectStorage(): StorageSnapshot {
        val baseDir = context.cacheDir
        val stat = StatFs(baseDir.absolutePath)
        val totalBytes = stat.totalBytes
        val availableBytes = stat.availableBytes
        val wipeBufferBytes = calculateWorkspaceSize()
        return StorageSnapshot(
            totalBytes = totalBytes,
            availableBytes = availableBytes,
            wipeBufferBytes = wipeBufferBytes,
        )
    }

    fun calculateWorkspaceSize(): Long {
        val dir = workspaceDir
        if (!dir.exists() || !dir.isDirectory) return 0L
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(FILE_EXTENSION) }
            ?.sumOf { it.length() }
            ?: 0L
    }

    fun cleanupWorkspace(): Long {
        val dir = workspaceDir
        if (!dir.exists()) return 0L
        var freed = 0L
        dir.listFiles()?.forEach { file ->
            if (file.isFile) {
                val len = file.length()
                if (file.delete()) {
                    freed += len
                }
            }
        }
        return freed
    }

    suspend fun runWipe(
        config: WipeConfig,
        onTelemetry: (WipeTelemetry) -> Unit,
        onStorageChanged: (StorageSnapshot) -> Unit,
    ): WipeTelemetry = withContext(Dispatchers.IO) {
        paused.set(false)
        stopRequested.set(false)

        val totalPasses = if (config.isInfiniteLoop) null else config.plannedPasses.coerceAtLeast(1)
        val speedHistory = ArrayList<Float>(MAX_SPEED_SAMPLES)
        val speedWindow = ArrayDeque<Pair<Long, Long>>() // (activeElapsedMs, cumulativeTotalWrittenBytes)

        var currentPass = 0
        var completedPasses = 0
        var totalWrittenBytes = 0L
        var peakSpeedBytesPerSec = 0.0
        var activeElapsedMs = 0L
        var lastTickTimeMs = System.nanoTime() / 1_000_000L
        var lastTelemetryPushMs = 0L

        var lastTelemetry = WipeTelemetry(
            phase = WipePhase.PREPARING,
            currentPass = 1,
            totalPasses = totalPasses,
            activePatternBadge = resolvePatternBadge(config.pattern, 1),
            statusDetail = "正在清理旧缓存并计算可覆写空间…",
        )
        onTelemetry(lastTelemetry)

        val buffer = ByteArray(IO_BUFFER_BYTES)
        val secureRandom = SecureRandom()
        var prngState = secureRandom.nextLong().let { if (it == 0L) 0x9E3779B97F4A7C15UL.toLong() else it }

        try {
            cleanupWorkspace()
            workspaceDir.mkdirs()
            onStorageChanged(inspectStorage())

            while (!stopRequested.get()) {
                currentCoroutineContext().ensureActive()
                if (totalPasses != null && completedPasses >= totalPasses) {
                    break
                }

                currentPass += 1
                val passPattern = resolveEffectivePattern(config.pattern, currentPass)
                val passBadge = passPattern.badge
                prepareStaticBuffer(buffer, passPattern)

                val snapshotBeforePass = inspectStorage()
                onStorageChanged(snapshotBeforePass)

                val safetyReserveBytes = config.safetyReserveMb.toLong() * MB_BYTES
                val maxWritableFree = max(0L, snapshotBeforePass.availableBytes - safetyReserveBytes)
                val passTargetBytes = config.scope.capBytes?.let { min(it, maxWritableFree) } ?: maxWritableFree

                if (passTargetBytes < 4L * MB_BYTES) {
                    lastTelemetry = lastTelemetry.copy(
                        phase = WipePhase.ERROR,
                        currentPass = currentPass,
                        totalPasses = totalPasses,
                        activePatternBadge = passBadge,
                        elapsedMillis = activeElapsedMs,
                        completedPassesCount = completedPasses,
                        currentSpeedBytesPerSec = 0.0,
                        statusDetail = "可用剩余空间不足（低于安全保留空间设置）",
                        errorMessage = "当前可用空间不足以执行擦除，请调低“安全保留空间”或先释放部分存储空间。",
                    )
                    onTelemetry(lastTelemetry)
                    return@withContext lastTelemetry
                }

                val overallTargetBytes = totalPasses?.let { passes ->
                    totalWrittenBytes + (passes - completedPasses).toLong() * passTargetBytes
                }

                var passWrittenBytes = 0L
                var chunkIndex = 0
                var diskFullReached = false
                lastTickTimeMs = System.nanoTime() / 1_000_000L

                lastTelemetry = lastTelemetry.copy(
                    phase = WipePhase.WRITING,
                    currentPass = currentPass,
                    totalPasses = totalPasses,
                    activePatternBadge = passBadge,
                    passWrittenBytes = 0L,
                    passTargetBytes = passTargetBytes,
                    totalWrittenBytes = totalWrittenBytes,
                    overallTargetBytes = overallTargetBytes,
                    completedPassesCount = completedPasses,
                    statusDetail = "第 $currentPass 轮写入中 · 模式 ${passPattern.label} ($passBadge)",
                    errorMessage = null,
                )
                onTelemetry(lastTelemetry)

                while (passWrittenBytes < passTargetBytes && !stopRequested.get() && !diskFullReached) {
                    currentCoroutineContext().ensureActive()

                    val chunkFile = File(
                        workspaceDir,
                        String.format("pass_%03d_chunk_%03d%s", currentPass, chunkIndex++, FILE_EXTENSION)
                    )
                    var chunkWritten = 0L
                    val chunkTarget = min(MAX_CHUNK_FILE_BYTES, passTargetBytes - passWrittenBytes)

                    try {
                        FileOutputStream(chunkFile).use { fos ->
                            while (chunkWritten < chunkTarget && !stopRequested.get()) {
                                currentCoroutineContext().ensureActive()

                                if (paused.get()) {
                                    lastTelemetry = lastTelemetry.copy(
                                        phase = WipePhase.PAUSED,
                                        currentSpeedBytesPerSec = 0.0,
                                        etaMillis = null,
                                        statusDetail = "已暂停 · 第 $currentPass 轮 (${FormatUtilsHelper.pct(passWrittenBytes, passTargetBytes)})",
                                    )
                                    onTelemetry(lastTelemetry)
                                    while (paused.get() && !stopRequested.get()) {
                                        currentCoroutineContext().ensureActive()
                                        delay(120L)
                                    }
                                    if (stopRequested.get()) break
                                    lastTickTimeMs = System.nanoTime() / 1_000_000L
                                    speedWindow.clear()
                                    speedWindow.addLast(activeElapsedMs to totalWrittenBytes)
                                    lastTelemetry = lastTelemetry.copy(
                                        phase = WipePhase.WRITING,
                                        statusDetail = "第 $currentPass 轮写入中 · 模式 ${passPattern.label} ($passBadge)",
                                    )
                                    onTelemetry(lastTelemetry)
                                }

                                // Safety check against real-time free space on FULL_FREE scope
                                val liveAvailable = StatFs(context.cacheDir.absolutePath).availableBytes
                                val remainingSafe = liveAvailable - safetyReserveBytes
                                if (remainingSafe <= 0L) {
                                    diskFullReached = true
                                    break
                                }

                                val remainingInChunk = chunkTarget - chunkWritten
                                val toWrite = min(
                                    min(IO_BUFFER_BYTES.toLong(), remainingInChunk),
                                    remainingSafe
                                ).toInt()
                                if (toWrite <= 0) {
                                    diskFullReached = true
                                    break
                                }

                                if (passPattern == WipePattern.RANDOM) {
                                    prngState = fillFastRandomBuffer(buffer, toWrite, prngState)
                                }

                                fos.write(buffer, 0, toWrite)
                                chunkWritten += toWrite
                                passWrittenBytes += toWrite
                                totalWrittenBytes += toWrite

                                val nowMs = System.nanoTime() / 1_000_000L
                                val deltaMs = max(0L, nowMs - lastTickTimeMs)
                                activeElapsedMs += deltaMs
                                lastTickTimeMs = nowMs

                                speedWindow.addLast(activeElapsedMs to totalWrittenBytes)
                                while (speedWindow.size > 2 && activeElapsedMs - speedWindow.first().first > SPEED_WINDOW_MS) {
                                    speedWindow.removeFirst()
                                }

                                if (nowMs - lastTelemetryPushMs >= TELEMETRY_INTERVAL_MS || passWrittenBytes >= passTargetBytes) {
                                    lastTelemetryPushMs = nowMs

                                    val instSpeed = computeWindowSpeed(speedWindow)
                                    val avgSpeed = if (activeElapsedMs > 100L) {
                                        totalWrittenBytes.toDouble() / (activeElapsedMs.toDouble() / 1000.0)
                                    } else {
                                        instSpeed
                                    }
                                    if (instSpeed > peakSpeedBytesPerSec) {
                                        peakSpeedBytesPerSec = instSpeed
                                    }

                                    val speedMb = (instSpeed / MB_BYTES.toDouble()).toFloat()
                                    if (speedHistory.size >= MAX_SPEED_SAMPLES) {
                                        speedHistory.removeAt(0)
                                    }
                                    speedHistory.add(speedMb)

                                    val etaMs = computeEta(
                                        totalPasses = totalPasses,
                                        completedPasses = completedPasses,
                                        passTargetBytes = passTargetBytes,
                                        passWrittenBytes = passWrittenBytes,
                                        speedBytesPerSec = if (avgSpeed > 1024.0) avgSpeed else instSpeed,
                                    )

                                    val updatedOverallTarget = totalPasses?.let { passes ->
                                        val alreadyDone = totalWrittenBytes - passWrittenBytes
                                        alreadyDone + (passes - completedPasses).toLong() * passTargetBytes
                                    }

                                    lastTelemetry = WipeTelemetry(
                                        phase = WipePhase.WRITING,
                                        currentPass = currentPass,
                                        totalPasses = totalPasses,
                                        activePatternBadge = passBadge,
                                        passWrittenBytes = passWrittenBytes,
                                        passTargetBytes = passTargetBytes,
                                        totalWrittenBytes = totalWrittenBytes,
                                        overallTargetBytes = updatedOverallTarget,
                                        currentSpeedBytesPerSec = instSpeed,
                                        averageSpeedBytesPerSec = avgSpeed,
                                        peakSpeedBytesPerSec = peakSpeedBytesPerSec,
                                        speedHistoryMbPerSec = speedHistory.toList(),
                                        elapsedMillis = activeElapsedMs,
                                        etaMillis = etaMs,
                                        completedPassesCount = completedPasses,
                                        statusDetail = "第 $currentPass 轮写入中 · 模式 ${passPattern.label} ($passBadge)",
                                        errorMessage = null,
                                    )
                                    onTelemetry(lastTelemetry)
                                    onStorageChanged(inspectStorage())
                                }
                            }

                            if (config.forceFsync && !stopRequested.get()) {
                                fos.flush()
                                runCatching { fos.fd.sync() }
                            }
                        }
                    } catch (ioe: IOException) {
                        val msg = ioe.message?.lowercase() ?: ""
                        if (msg.contains("enospc") || msg.contains("no space") || StatFs(context.cacheDir.absolutePath).availableBytes <= safetyReserveBytes + IO_BUFFER_BYTES) {
                            diskFullReached = true
                        } else {
                            throw ioe
                        }
                    }
                }

                if (stopRequested.get()) {
                    break
                }

                if (config.forceFsync) {
                    lastTelemetry = lastTelemetry.copy(
                        phase = WipePhase.SYNCING,
                        passWrittenBytes = passTargetBytes,
                        statusDetail = "第 $currentPass 轮覆写完毕，正在确认闪存落盘…",
                    )
                    onTelemetry(lastTelemetry)
                    delay(180L)
                }

                lastTelemetry = lastTelemetry.copy(
                    phase = WipePhase.CLEANING,
                    currentSpeedBytesPerSec = 0.0,
                    statusDetail = "第 $currentPass 轮清理临时块并释放空间…",
                )
                onTelemetry(lastTelemetry)

                cleanupWorkspace()
                onStorageChanged(inspectStorage())
                completedPasses += 1
                delay(240L)
            }

            val finalAvgSpeed = if (activeElapsedMs > 100L) {
                totalWrittenBytes.toDouble() / (activeElapsedMs.toDouble() / 1000.0)
            } else {
                0.0
            }

            val finalPhase = if (stopRequested.get()) WipePhase.STOPPED else WipePhase.COMPLETED
            val finalDetail = if (finalPhase == WipePhase.COMPLETED) {
                "已完成全部 $completedPasses 轮覆写，所有临时空间已安全释放"
            } else {
                "已安全中止（完成 $completedPasses 轮），所有临时文件已清理释放"
            }

            lastTelemetry = lastTelemetry.copy(
                phase = finalPhase,
                currentPass = max(1, currentPass),
                totalPasses = totalPasses,
                passWrittenBytes = if (finalPhase == WipePhase.COMPLETED) lastTelemetry.passTargetBytes else lastTelemetry.passWrittenBytes,
                totalWrittenBytes = totalWrittenBytes,
                currentSpeedBytesPerSec = 0.0,
                averageSpeedBytesPerSec = finalAvgSpeed,
                peakSpeedBytesPerSec = peakSpeedBytesPerSec,
                speedHistoryMbPerSec = speedHistory.toList(),
                elapsedMillis = activeElapsedMs,
                etaMillis = 0L,
                completedPassesCount = completedPasses,
                statusDetail = finalDetail,
                errorMessage = null,
            )
            onTelemetry(lastTelemetry)
            lastTelemetry
        } catch (ce: CancellationException) {
            val finalAvgSpeed = if (activeElapsedMs > 100L) {
                totalWrittenBytes.toDouble() / (activeElapsedMs.toDouble() / 1000.0)
            } else {
                0.0
            }
            lastTelemetry = lastTelemetry.copy(
                phase = WipePhase.STOPPED,
                currentSpeedBytesPerSec = 0.0,
                averageSpeedBytesPerSec = finalAvgSpeed,
                peakSpeedBytesPerSec = peakSpeedBytesPerSec,
                elapsedMillis = activeElapsedMs,
                etaMillis = null,
                completedPassesCount = completedPasses,
                statusDetail = "已中止擦除并释放临时空间",
            )
            onTelemetry(lastTelemetry)
            throw ce
        } catch (e: Exception) {
            lastTelemetry = lastTelemetry.copy(
                phase = WipePhase.ERROR,
                currentSpeedBytesPerSec = 0.0,
                elapsedMillis = activeElapsedMs,
                etaMillis = null,
                completedPassesCount = completedPasses,
                statusDetail = "写入过程发生异常，已自动清理临时文件",
                errorMessage = e.localizedMessage ?: "未知存储写入错误",
            )
            onTelemetry(lastTelemetry)
            lastTelemetry
        } finally {
            withContext(NonCancellable) {
                cleanupWorkspace()
                onStorageChanged(inspectStorage())
            }
        }
    }

    private fun resolveEffectivePattern(selected: WipePattern, passNumber: Int): WipePattern {
        if (selected != WipePattern.ALTERNATING) return selected
        return when ((passNumber - 1) % 3) {
            0 -> WipePattern.ZEROS
            1 -> WipePattern.ONES
            else -> WipePattern.RANDOM
        }
    }

    private fun resolvePatternBadge(selected: WipePattern, passNumber: Int): String {
        return resolveEffectivePattern(selected, passNumber).badge
    }

    private fun prepareStaticBuffer(buffer: ByteArray, pattern: WipePattern) {
        when (pattern) {
            WipePattern.ZEROS -> buffer.fill(0x00)
            WipePattern.ONES -> buffer.fill(0xFF.toByte())
            WipePattern.RANDOM, WipePattern.ALTERNATING -> Unit
        }
    }

    private fun fillFastRandomBuffer(buffer: ByteArray, length: Int, initialSeed: Long): Long {
        var x = initialSeed
        var i = 0
        val limit = length - 7
        while (i < limit) {
            x = x xor (x ushr 12)
            x = x xor (x shl 25)
            x = x xor (x ushr 27)
            val v = x * 2685821657736338717L
            buffer[i] = v.toByte()
            buffer[i + 1] = (v ushr 8).toByte()
            buffer[i + 2] = (v ushr 16).toByte()
            buffer[i + 3] = (v ushr 24).toByte()
            buffer[i + 4] = (v ushr 32).toByte()
            buffer[i + 5] = (v ushr 40).toByte()
            buffer[i + 6] = (v ushr 48).toByte()
            buffer[i + 7] = (v ushr 56).toByte()
            i += 8
        }
        while (i < length) {
            x = x xor (x ushr 12)
            x = x xor (x shl 25)
            x = x xor (x ushr 27)
            buffer[i++] = (x * 2685821657736338717L).toByte()
        }
        return x
    }

    private fun computeWindowSpeed(window: ArrayDeque<Pair<Long, Long>>): Double {
        if (window.size < 2) return 0.0
        val first = window.first()
        val last = window.last()
        val dtMs = last.first - first.first
        val dBytes = last.second - first.second
        if (dtMs <= 0L || dBytes <= 0L) return 0.0
        return dBytes.toDouble() / (dtMs.toDouble() / 1000.0)
    }

    private fun computeEta(
        totalPasses: Int?,
        completedPasses: Int,
        passTargetBytes: Long,
        passWrittenBytes: Long,
        speedBytesPerSec: Double,
    ): Long? {
        if (speedBytesPerSec <= 1024.0) return null
        val remainingPassBytes = max(0L, passTargetBytes - passWrittenBytes)
        val remainingBytes = if (totalPasses != null) {
            val remainingFuturePasses = max(0, totalPasses - completedPasses - 1)
            remainingPassBytes + remainingFuturePasses.toLong() * passTargetBytes
        } else {
            // In infinite loop mode, show ETA to finish the current pass
            remainingPassBytes
        }
        return ((remainingBytes.toDouble() / speedBytesPerSec) * 1000.0).toLong()
    }

    private object FormatUtilsHelper {
        fun pct(written: Long, target: Long): String {
            if (target <= 0L) return "0.0%"
            val v = (written.toDouble() / target.toDouble() * 100.0).coerceIn(0.0, 100.0)
            return String.format("%.1f%%", v)
        }
    }
}
