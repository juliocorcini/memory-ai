package com.memoryai.core.worker

import android.content.Context
import android.util.Log
import androidx.lifecycle.LiveData
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadWorkManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val workManager = WorkManager.getInstance(context)

    fun enqueueDownload(modelId: String): String {
        val uniqueWorkName = "${DownloadModelsWorker.WORK_TAG}_$modelId"
        Log.d(TAG, "Enqueuing download work for $modelId as $uniqueWorkName")

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .setRequiresStorageNotLow(true)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<DownloadModelsWorker>()
            .setConstraints(constraints)
            .setInputData(workDataOf(DownloadModelsWorker.KEY_MODEL_ID to modelId))
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag(DownloadModelsWorker.WORK_TAG)
            .addTag(modelId)
            .build()

        workManager.enqueueUniqueWork(
            uniqueWorkName,
            ExistingWorkPolicy.KEEP,
            workRequest
        )

        return uniqueWorkName
    }

    fun cancelDownload(modelId: String) {
        val uniqueWorkName = "${DownloadModelsWorker.WORK_TAG}_$modelId"
        Log.d(TAG, "Cancelling download work for $modelId")
        workManager.cancelUniqueWork(uniqueWorkName)
    }

    fun cancelAllDownloads() {
        Log.d(TAG, "Cancelling all model downloads")
        workManager.cancelAllWorkByTag(DownloadModelsWorker.WORK_TAG)
    }

    fun observeDownload(modelId: String): LiveData<List<WorkInfo>> {
        val uniqueWorkName = "${DownloadModelsWorker.WORK_TAG}_$modelId"
        return workManager.getWorkInfosForUniqueWorkLiveData(uniqueWorkName)
    }

    fun observeAllDownloads(): LiveData<List<WorkInfo>> =
        workManager.getWorkInfosByTagLiveData(DownloadModelsWorker.WORK_TAG)

    fun isDownloadRunning(modelId: String): Boolean {
        val uniqueWorkName = "${DownloadModelsWorker.WORK_TAG}_$modelId"
        return try {
            val infos = workManager.getWorkInfosForUniqueWork(uniqueWorkName).get()
            infos.any { it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.ENQUEUED }
        } catch (_: Exception) {
            false
        }
    }

    companion object {
        private const val TAG = "DownloadWorkManager"
    }
}
