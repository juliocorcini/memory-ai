package com.memoryai.core.insights

import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DailyInsightWorkEnqueuer @Inject constructor(
    private val workManager: WorkManager
) : DailyInsightEnqueuer {
    override fun refreshIfNeeded() {
        val request = OneTimeWorkRequestBuilder<DailyInsightRefreshWorker>()
            .addTag(DailyInsightRefreshWorker.WORK_TAG)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30L,
                TimeUnit.SECONDS
            )
            .build()

        workManager.enqueueUniqueWork(
            DailyInsightRefreshWorker.WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
