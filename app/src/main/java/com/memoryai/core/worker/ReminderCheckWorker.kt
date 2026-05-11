package com.memoryai.core.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.notification.NotificationHelper
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.text.DateFormat

@HiltWorker
class ReminderCheckWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val timelineEventDao: TimelineEventDao,
    private val memoryDao: MemoryDao,
    private val notificationHelper: NotificationHelper
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val now = System.currentTimeMillis()
        val pending = timelineEventDao.getPendingReminders(now)
        val dateTimeFormat = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT)
        for (event in pending) {
            val memory = memoryDao.getById(event.memoryId)
            val text = memory?.processedText?.takeIf { it.isNotBlank() }
                ?: memory?.rawText
                ?: event.title
            val dueLabel = dateTimeFormat.format(event.eventDate)
            notificationHelper.showReminder(event.memoryId, text, dueLabel)
            timelineEventDao.markReminderSent(event.id)
        }
        return Result.success()
    }
}
