package com.memoryai.core.worker

import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PipelineOrchestrator @Inject constructor(
    private val workManager: WorkManager
) : UnifiedAnalysisEnqueuer {
    override fun enqueueUnifiedAnalysis(memoryId: String) {
        val analysisRequest = OneTimeWorkRequestBuilder<UnifiedAnalysisWorker>()
            .setInputData(workDataOf(UnifiedAnalysisWorker.KEY_MEMORY_ID to memoryId))
            .addTag(UnifiedAnalysisWorker.WORK_TAG)
            .addTag("memory_$memoryId")
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                TimeUnit.SECONDS
            )
            .build()

        val chainRequest = OneTimeWorkRequestBuilder<ChainDetectionWorker>()
            .setInputData(workDataOf(ChainDetectionWorker.KEY_MEMORY_ID to memoryId))
            .addTag("chain_detection")
            .build()

        workManager.beginUniqueWork(
            "${UNIQUE_PREFIX}_$memoryId",
            ExistingWorkPolicy.REPLACE,
            analysisRequest
        ).then(chainRequest).enqueue()
    }

    private companion object {
        const val UNIQUE_PREFIX = "unified_analysis"
    }
}
