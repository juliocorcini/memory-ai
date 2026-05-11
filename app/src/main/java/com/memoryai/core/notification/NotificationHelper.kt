package com.memoryai.core.notification

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.memoryai.MainActivity
import com.memoryai.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val notificationManagerCompat = NotificationManagerCompat.from(context)

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val systemService = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        listOf(
            NotificationChannel(
                CHANNEL_ANALYSIS,
                "Analysis",
                NotificationManager.IMPORTANCE_DEFAULT
            ),
            NotificationChannel(
                CHANNEL_REMINDERS,
                "Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ),
            NotificationChannel(
                CHANNEL_PROCESSING,
                "AI Processing",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            },
            NotificationChannel(
                CHANNEL_DOWNLOAD,
                "Model Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                setShowBadge(false)
            }
        ).forEach(systemService::createNotificationChannel)
    }

    private fun hasNotificationPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context, Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun buildForegroundNotification(stage: String): Notification {
        return NotificationCompat.Builder(context, CHANNEL_PROCESSING)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Memory AI")
            .setContentText(stage)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(0, 0, true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    fun updateForegroundNotification(notificationId: Int, stage: String) {
        if (!hasNotificationPermission()) return
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_PROCESSING)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Memory AI")
                .setContentText(stage)
                .setOngoing(true)
                .setSilent(true)
                .setProgress(0, 0, true)
                .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                .build()
            notificationManagerCompat.notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException updating foreground notification", e)
        }
    }

    fun showProcessingComplete(memoryId: String, text: String) {
        if (!hasNotificationPermission()) {
            Log.d(TAG, "Skipping notification: POST_NOTIFICATIONS not granted")
            return
        }
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_ANALYSIS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Analysis complete")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setContentIntent(deepLinkPendingIntent(memoryId))
                .setAutoCancel(true)
                .build()
            notificationManagerCompat.notify(memoryId.hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting notification", e)
        }
    }

    fun showReminder(memoryId: String, text: String, dueDate: String?) {
        if (!hasNotificationPermission()) {
            Log.d(TAG, "Skipping reminder notification: POST_NOTIFICATIONS not granted")
            return
        }
        try {
            val body = buildString {
                append(text)
                if (!dueDate.isNullOrBlank()) {
                    append("\n")
                    append(dueDate)
                }
            }
            val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("Reminder")
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(deepLinkPendingIntent(memoryId))
                .setAutoCancel(true)
                .build()
            notificationManagerCompat.notify((memoryId + "_reminder").hashCode(), notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting reminder", e)
        }
    }

    fun showDownloadComplete(modelName: String) {
        if (!hasNotificationPermission()) return
        try {
            val notification = NotificationCompat.Builder(context, CHANNEL_DOWNLOAD)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("AI Model Ready")
                .setContentText("$modelName downloaded successfully")
                .setAutoCancel(true)
                .build()
            notificationManagerCompat.notify(DOWNLOAD_COMPLETE_NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "SecurityException posting download-complete notification", e)
        }
    }

    fun cancelNotification(id: Int) {
        notificationManagerCompat.cancel(id)
    }

    private fun deepLinkPendingIntent(memoryId: String): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("memoryai://memory/$memoryId")).apply {
            setClass(context, MainActivity::class.java)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val requestCode = memoryId.hashCode()
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    companion object {
        const val TAG = "NotificationHelper"
        const val CHANNEL_ANALYSIS = "analysis"
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_PROCESSING = "ai_processing"
        const val CHANNEL_DOWNLOAD = "model_download"
        const val FOREGROUND_NOTIFICATION_ID = 42001
        const val DOWNLOAD_NOTIFICATION_ID = 42002
        const val DOWNLOAD_COMPLETE_NOTIFICATION_ID = 42003
    }
}
