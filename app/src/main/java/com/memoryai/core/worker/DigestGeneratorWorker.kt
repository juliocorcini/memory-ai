package com.memoryai.core.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.WeeklyDigestDao
import com.memoryai.core.database.entity.WeeklyDigestEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

@HiltWorker
class DigestGeneratorWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val memoryDao: MemoryDao,
    private val weeklyDigestDao: WeeklyDigestDao,
    private val uuidGenerator: UuidGenerator
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val zone = ZoneId.systemDefault()
            val lastWeekStart = LocalDate.now()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val lastWeekEnd = lastWeekStart.plusDays(6)
            val startMs = lastWeekStart.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = lastWeekEnd.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()

            if (weeklyDigestDao.getByWeekStart(startMs) != null) {
                Log.d(TAG, "Digest already exists for this week")
                return Result.success()
            }

            val memories = memoryDao.getAll().filter {
                it.createdAt in startMs..endMs && it.status == "active" && it.deletedAt == null
            }

            if (memories.isEmpty()) {
                Log.d(TAG, "No memories for this week window")
                return Result.success()
            }

            val categories = memories.groupBy { it.category }.mapValues { it.value.size }
            val ideasCount = memories.count { it.category.equals("idea", ignoreCase = true) }
            val content = buildString {
                append("## Auto-generated Weekly Digest\n\n")
                append("**${memories.size}** memories captured.\n\n")
                if (categories.isNotEmpty()) {
                    append("### Categories\n")
                    categories.entries.sortedByDescending { it.value }.forEach { (cat, count) ->
                        append("- **${cat.replaceFirstChar { it.uppercase() }}**: $count\n")
                    }
                }
            }

            weeklyDigestDao.insert(
                WeeklyDigestEntity(
                    id = uuidGenerator.generate(),
                    weekStart = startMs,
                    weekEnd = endMs,
                    content = content,
                    statsJson = """{"memories":${memories.size},"pending":0,"ideas":$ideasCount,"categories":${categories.size}}""",
                    createdAt = System.currentTimeMillis()
                )
            )
            Log.d(TAG, "Weekly digest generated successfully")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Digest generation failed", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "DigestGeneratorWorker"
    }
}
