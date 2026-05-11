package com.memoryai

import android.app.Application
import android.util.Log
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.insights.DailyInsightEnqueuer
import com.memoryai.core.network.BetaCheckInManager
import com.memoryai.core.worker.BackupScheduler
import com.memoryai.core.worker.DigestScheduler
import com.memoryai.core.worker.PipelineOrchestrator
import com.memoryai.core.worker.ReminderScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class MemoryAiApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var reminderScheduler: ReminderScheduler

    @Inject
    lateinit var digestScheduler: DigestScheduler

    @Inject
    lateinit var backupScheduler: BackupScheduler

    @Inject
    lateinit var modelManager: ModelManager

    @Inject
    lateinit var memoryDao: MemoryDao

    @Inject
    lateinit var pipelineOrchestrator: PipelineOrchestrator

    @Inject
    lateinit var dailyInsightEnqueuer: DailyInsightEnqueuer

    @Inject
    lateinit var betaCheckInManager: BetaCheckInManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        reminderScheduler.ensureScheduled()
        digestScheduler.ensureScheduled()
        backupScheduler.ensureScheduled()
        dailyInsightEnqueuer.refreshIfNeeded()

        appScope.launch {
            Log.i(TAG, "Auto-loading AI models on app start...")
            modelManager.loadAll()
            Log.i(TAG, "AI model auto-load complete: gemma=${modelManager.isGemmaReady}, whisper=${modelManager.isWhisperReady}")
        }

        appScope.launch {
            recoverStuckMemories()
        }

        appScope.launch {
            betaCheckInManager.sendStartupCheckInIfDue()
        }
    }

    private suspend fun recoverStuckMemories() {
        try {
            val cutoff = System.currentTimeMillis() - STUCK_TIMEOUT_MS
            val stuck = memoryDao.getStuckProcessing(cutoff)
            if (stuck.isNotEmpty()) {
                Log.w(TAG, "Found ${stuck.size} stuck memories (processing for > ${STUCK_TIMEOUT_MS / 60000}min), re-queuing...")
                for (memory in stuck) {
                    Log.d(TAG, "Re-queuing stuck memory: ${memory.id}")
                    pipelineOrchestrator.enqueueUnifiedAnalysis(memory.id)
                }
            }

            val failed = memoryDao.getFailedMemories()
            if (failed.isNotEmpty() && modelManager.isGemmaReady) {
                Log.w(TAG, "Found ${failed.size} failed memories, retrying now that models are ready...")
                for (memory in failed) {
                    Log.d(TAG, "Retrying failed memory: ${memory.id}")
                    pipelineOrchestrator.enqueueUnifiedAnalysis(memory.id)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to recover stuck memories", e)
        }
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(Log.DEBUG)
            .build()

    companion object {
        private const val TAG = "MemoryAiApp"
        private const val STUCK_TIMEOUT_MS = 5 * 60 * 1000L
    }
}
