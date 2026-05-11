package com.memoryai.core.insights

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DailyInsightRefreshWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val useCase: DailyInsightsUseCase
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val result = useCase.refreshIfNeeded()
            Log.d(TAG, "Daily insights refresh result: $result")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Daily insights refresh failed", e)
            Result.retry()
        }
    }

    companion object {
        const val WORK_NAME = "daily_insights_refresh"
        const val WORK_TAG = "daily_insights"
        private const val TAG = "DailyInsightRefreshWorker"
    }
}
