package com.memoryai.core.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.EntityDao
import com.memoryai.core.database.dao.MemoryChainDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.entity.MemoryChainEntity
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

/**
 * Detects relationships between a newly analyzed memory and existing ones.
 * Uses entity overlap, category match, and person co-occurrence as signals.
 */
@HiltWorker
class ChainDetectionWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val memoryDao: MemoryDao,
    private val memoryChainDao: MemoryChainDao,
    private val entityDao: EntityDao,
    private val personDao: PersonDao,
    private val uuidGenerator: UuidGenerator
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        val memoryId = inputData.getString(KEY_MEMORY_ID) ?: return Result.failure()
        Log.d(TAG, "Detecting chains for memory=$memoryId")

        return try {
            val memory = memoryDao.getById(memoryId) ?: return Result.failure()
            val memoryEntities = entityDao.getByMemoryId(memoryId)
            val memoryPeople = personDao.getPeopleForMemory(memoryId)
            val memoryWords = extractKeywords(memory.rawText, memory.processedText)

            val allMemories = memoryDao.getAll().filter {
                it.id != memoryId && it.status == "active" && it.deletedAt == null
            }

            val existingChains = memoryChainDao.getForMemory(memoryId)
            val alreadyChained = existingChains.flatMap { listOf(it.memoryAId, it.memoryBId) }.toSet()

            for (other in allMemories) {
                if (other.id in alreadyChained) continue

                var score = 0f
                var relType = "related"
                var description: String? = null

                if (memory.category == other.category) {
                    score += 0.3f
                    description = "Same category: ${memory.category}"
                }

                val otherPeople = personDao.getPeopleForMemory(other.id)
                val sharedPeople = memoryPeople.filter { p -> otherPeople.any { it.id == p.id } }
                if (sharedPeople.isNotEmpty()) {
                    score += 0.3f * sharedPeople.size.coerceAtMost(3)
                    description = "Shared people: ${sharedPeople.joinToString { it.name }}"
                    relType = "related"
                }

                val otherEntities = entityDao.getByMemoryId(other.id)
                val sharedEntities = memoryEntities.filter { me ->
                    otherEntities.any { oe ->
                        me.type == oe.type && me.value.equals(oe.value, ignoreCase = true)
                    }
                }
                if (sharedEntities.isNotEmpty()) {
                    score += 0.2f * sharedEntities.size.coerceAtMost(3)
                }

                val otherWords = extractKeywords(other.rawText, other.processedText)
                val wordOverlap = memoryWords.intersect(otherWords).size
                if (wordOverlap >= 3) {
                    score += 0.1f * wordOverlap.coerceAtMost(5)
                }

                if (memory.category == other.category && memoryWords.intersect(otherWords).size > 5) {
                    val timeDiff = kotlin.math.abs(memory.createdAt - other.createdAt)
                    if (timeDiff < 7 * 24 * 60 * 60 * 1000L) {
                        relType = "follows_up"
                        description = "Likely follow-up on same topic"
                    }
                }

                if (memory.category == other.category && sharedPeople.isNotEmpty()) {
                    val memorySentiment = memory.sentiment?.lowercase()
                    val otherSentiment = other.sentiment?.lowercase()
                    val contradictory = (memorySentiment == "positive" && otherSentiment == "negative") ||
                        (memorySentiment == "negative" && otherSentiment == "positive")
                    if (contradictory) {
                        relType = "conflicts"
                        score = (score + 0.3f).coerceAtMost(1f)
                        description = "Conflicting sentiments on same topic"
                    }
                }

                if (memory.category == other.category && wordOverlap >= 5) {
                    val isNewer = memory.createdAt > other.createdAt
                    val timeDiffHours = kotlin.math.abs(memory.createdAt - other.createdAt) / (60 * 60 * 1000L)
                    if (isNewer && timeDiffHours < SUPERSEDE_WINDOW_HOURS && score >= 0.5f) {
                        relType = "supersedes"
                        description = "Updates previous memory on same topic"
                        try {
                            memoryDao.markSuperseded(other.id, memory.id)
                        } catch (e: Exception) {
                            Log.w(TAG, "Failed to mark ${other.id} as superseded", e)
                        }
                    }
                }

                val conf = score.coerceIn(0f, 1f)
                if (conf >= CONFIDENCE_THRESHOLD) {
                    val (aId, bId) = if (memoryId < other.id) memoryId to other.id
                    else other.id to memoryId
                    try {
                        memoryChainDao.insert(
                            MemoryChainEntity(
                                id = uuidGenerator.generate(),
                                memoryAId = aId,
                                memoryBId = bId,
                                relationshipType = relType,
                                confidence = conf,
                                description = description,
                                createdAt = System.currentTimeMillis()
                            )
                        )
                    } catch (_: Exception) {
                        // unique constraint violation = chain already exists
                    }
                }
            }

            Log.d(TAG, "Chain detection complete for memory=$memoryId")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Chain detection failed for memory=$memoryId", e)
            Result.retry()
        }
    }

    private fun extractKeywords(rawText: String, processedText: String?): Set<String> {
        val text = (processedText ?: rawText).lowercase()
        return text.split(Regex("[\\s,.;:!?()\\[\\]{}\"']+"))
            .filter { it.length >= 4 }
            .toSet()
    }

    companion object {
        private const val TAG = "ChainDetectionWorker"
        const val KEY_MEMORY_ID = "memory_id"
        private const val CONFIDENCE_THRESHOLD = 0.3f
        private const val SUPERSEDE_WINDOW_HOURS = 168L
    }
}
