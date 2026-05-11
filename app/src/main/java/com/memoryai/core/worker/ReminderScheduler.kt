package com.memoryai.core.worker

import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderScheduler @Inject constructor(
    private val workManager: WorkManager
) {
    fun ensureScheduled() {
        val request = PeriodicWorkRequestBuilder<ReminderCheckWorker>(
            REPEAT_INTERVAL_MINUTES,
            TimeUnit.MINUTES
        ).build()
        workManager.enqueueUniquePeriodicWork(
            UNIQUE_WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
        Log.d(TAG, "Reminder checker scheduled every $REPEAT_INTERVAL_MINUTES min")
    }

    private companion object {
        const val TAG = "ReminderScheduler"
        const val UNIQUE_WORK_NAME = "reminder_check"
        const val REPEAT_INTERVAL_MINUTES = 15L
    }
}
