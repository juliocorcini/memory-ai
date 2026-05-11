package com.memoryai.core.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.memoryai.core.ai.ModelDownloader
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.notification.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DownloadModelsWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val modelDownloader: ModelDownloader,
    private val modelManager: ModelManager,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(context, workerParams) {

    override suspend fun getForegroundInfo(): ForegroundInfo = createForegroundInfo("Downloading AI model...")

    private fun createForegroundInfo(stage: String): ForegroundInfo {
        val notification = notificationHelper.buildForegroundNotification(stage)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NotificationHelper.DOWNLOAD_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NotificationHelper.DOWNLOAD_NOTIFICATION_ID, notification)
        }
    }

    override suspend fun doWork(): Result {
        val modelId = inputData.getString(KEY_MODEL_ID) ?: return Result.failure()
        Log.d(TAG, "Starting download for model=$modelId (attempt=$runAttemptCount)")

        val model = ModelDownloader.AVAILABLE_MODELS.find { it.id == modelId }
        if (model == null) {
            Log.e(TAG, "Model $modelId not found in catalog")
            return Result.failure()
        }

        if (modelDownloader.isModelDownloaded(model)) {
            Log.d(TAG, "Model $modelId already downloaded")
            setProgress(workDataOf(
                KEY_PROGRESS_PERCENT to 100,
                KEY_PROGRESS_STAGE to "Already downloaded",
                KEY_MODEL_ID to modelId
            ))
            return Result.success(workDataOf(KEY_MODEL_ID to modelId))
        }

        try {
            setForeground(createForegroundInfo("Downloading ${model.displayName}..."))
        } catch (e: Exception) {
            Log.w(TAG, "Could not set foreground", e)
        }

        val success = modelDownloader.downloadModel(model) { percent, stage ->
            setProgressAsync(workDataOf(
                KEY_PROGRESS_PERCENT to percent,
                KEY_PROGRESS_STAGE to stage,
                KEY_MODEL_ID to modelId
            ))
            notificationHelper.updateForegroundNotification(
                NotificationHelper.DOWNLOAD_NOTIFICATION_ID,
                "${model.displayName}: $percent%"
            )
        }

        return if (success) {
            Log.d(TAG, "Download complete for $modelId")
            notificationHelper.cancelNotification(NotificationHelper.DOWNLOAD_NOTIFICATION_ID)
            notificationHelper.showDownloadComplete(model.displayName)
            Result.success(workDataOf(KEY_MODEL_ID to modelId))
        } else {
            Log.e(TAG, "Download failed for $modelId")
            notificationHelper.cancelNotification(NotificationHelper.DOWNLOAD_NOTIFICATION_ID)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    companion object {
        private const val TAG = "DownloadModelsWorker"
        const val KEY_MODEL_ID = "model_id"
        const val KEY_PROGRESS_PERCENT = "progress_percent"
        const val KEY_PROGRESS_STAGE = "progress_stage"
        const val WORK_TAG = "model_download"
    }
}
