package com.memoryai.core.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.memoryai.core.repository.MemoryRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@HiltWorker
class AutoBackupWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val memoryRepository: MemoryRepository
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        Log.d(TAG, "Starting auto-backup")
        return try {
            val memories = memoryRepository.getAll()
            if (memories.isEmpty()) {
                Log.d(TAG, "No memories to backup")
                return Result.success()
            }

            val backupDir = File(applicationContext.filesDir, BACKUP_DIR).apply { mkdirs() }
            val dateStr = LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
            val backupFile = File(backupDir, "backup_$dateStr.json")

            val body = buildString {
                append("[\n")
                memories.forEachIndexed { index, m ->
                    if (index > 0) append(",\n")
                    append("  {\n")
                    append("    \"id\": \"${m.id.jsonEscape()}\",\n")
                    append("    \"rawText\": \"${m.rawText.jsonEscape()}\",\n")
                    val pt = m.processedText
                    append("    \"processedText\": ${if (pt != null) "\"${pt.jsonEscape()}\"" else "null"},\n")
                    append("    \"category\": \"${m.category.jsonKey}\",\n")
                    append("    \"createdAt\": ${m.createdAt},\n")
                    append("    \"updatedAt\": ${m.updatedAt}\n")
                    append("  }")
                }
                append("\n]\n")
            }
            backupFile.writeText(body)

            cleanOldBackups(backupDir)

            Log.d(TAG, "Auto-backup complete: ${memories.size} memories -> ${backupFile.name}")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Auto-backup failed", e)
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }

    private fun cleanOldBackups(dir: File) {
        val files = dir.listFiles { f -> f.name.startsWith("backup_") && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() } ?: return
        if (files.size > MAX_BACKUPS) {
            files.drop(MAX_BACKUPS).forEach { old ->
                Log.d(TAG, "Deleting old backup: ${old.name}")
                old.delete()
            }
        }
    }

    private fun String.jsonEscape(): String = buildString(length + 8) {
        for (c in this@jsonEscape) {
            when (c) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> append(c)
            }
        }
    }

    companion object {
        private const val TAG = "AutoBackupWorker"
        private const val BACKUP_DIR = "auto_backups"
        private const val MAX_BACKUPS = 7
        const val WORK_NAME = "auto_backup"
    }
}
