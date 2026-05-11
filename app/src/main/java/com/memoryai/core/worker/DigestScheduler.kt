package com.memoryai.core.worker

import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit
import javax.inject.Inject

class DigestScheduler @Inject constructor(
    private val workManager: WorkManager
) {
    fun ensureScheduled() {
        val request = PeriodicWorkRequestBuilder<DigestGeneratorWorker>(
            7, TimeUnit.DAYS
        ).build()
        workManager.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    companion object {
        private const val WORK_NAME = "digest_generator"
    }
}
