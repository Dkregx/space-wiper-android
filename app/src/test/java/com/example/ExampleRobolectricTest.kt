package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.engine.FreeSpaceWiperEngine
import com.example.model.DeviceSecurityAudit
import com.example.model.FormatUtils
import com.example.model.PreSaleCatalog
import com.example.model.RiskAssessmentEvaluator
import com.example.model.RiskLevel
import com.example.model.WipePhase
import com.example.model.WipeTelemetry
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("净空擦除", appName)
    }

    @Test
    fun `workspace cleanup removes residual wipe chunks`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val engine = FreeSpaceWiperEngine(context)
        val workspaceDir = File(context.cacheDir, "wipe_workspace").apply { mkdirs() }
        val dummyFile = File(workspaceDir, "pass_001_chunk_000.wipe")
        dummyFile.writeBytes(ByteArray(4096) { 0x55 })

        assertTrue(engine.calculateWorkspaceSize() >= 4096L)
        val freed = engine.cleanupWorkspace()
        assertEquals(4096L, freed)
        assertEquals(0L, engine.calculateWorkspaceSize())
    }

    @Test
    fun `telemetry progress and formatting behave accurately`() {
        val telemetry = WipeTelemetry(
            phase = WipePhase.WRITING,
            currentPass = 2,
            totalPasses = 4,
            passWrittenBytes = 500L,
            passTargetBytes = 1000L,
            completedPassesCount = 1,
        )
        assertEquals(0.5f, telemetry.passProgress, 0.001f)
        assertEquals(0.375f, telemetry.overallProgress, 0.001f)
        assertEquals("50.0%", FormatUtils.formatPercent(telemetry.passProgress))
        assertEquals("01:05", FormatUtils.formatDuration(65_000L))
    }

    @Test
    fun `risk assessment reaches ready score when all protections and checklist complete`() {
        val fullAudit = DeviceSecurityAudit(
            isHardwareEncrypted = true,
            isScreenLockSet = false,
            hasCompletedFullSpaceWipe = true,
            hasCompletedHighEntropyWipe = true,
            hasAnyCompletedWipe = true,
            residualWipeBytes = 0L,
        )
        val allChecked = PreSaleCatalog.items.map { it.id }.toSet()
        val result = RiskAssessmentEvaluator.evaluate(fullAudit, allChecked)
        assertEquals(100, result.score)
        assertEquals(RiskLevel.READY, result.level)
        assertTrue(result.pendingRisks.isEmpty())
    }

    @Test
    fun `risk assessment flags high risk when unencrypted and nothing completed`() {
        val weakAudit = DeviceSecurityAudit(
            isHardwareEncrypted = false,
            isScreenLockSet = true,
            hasCompletedFullSpaceWipe = false,
            hasCompletedHighEntropyWipe = false,
            hasAnyCompletedWipe = false,
            residualWipeBytes = 1024L * 1024L,
        )
        val result = RiskAssessmentEvaluator.evaluate(weakAudit, emptySet())
        assertEquals(0, result.score)
        assertEquals(RiskLevel.HIGH, result.level)
        assertTrue(result.pendingRisks.isNotEmpty())
    }
}
