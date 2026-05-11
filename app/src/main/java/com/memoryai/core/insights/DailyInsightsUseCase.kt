package com.memoryai.core.insights

import android.util.Log
import com.google.gson.Gson
import com.memoryai.ai.contract.AiTitleFallback
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.DailyInsightEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.TimelineEventEntity
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.language.AppLanguages
import com.memoryai.core.model.DailyInsight
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Singleton
class DailyInsightsUseCase @Inject constructor(
    private val repository: DailyInsightRepository,
    private val generator: DailyInsightGenerator,
    private val memoryDao: MemoryDao,
    private val actionItemDao: ActionItemDao,
    private val timelineEventDao: TimelineEventDao,
    private val userPreferences: UserPreferences,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers
) {
    fun observeActiveInsights(now: Long = System.currentTimeMillis()): Flow<List<DailyInsight>> =
        repository.observeActiveInsights(now)

    suspend fun refreshIfNeeded(
        now: Long = System.currentTimeMillis(),
        force: Boolean = false
    ): DailyInsightRefreshResult = withContext(dispatchers.io) {
        val latestBatch = repository.getLatestBatch()
        val policy = evaluatePolicy(now, latestBatch, force)
        if (!policy.shouldRefresh) {
            return@withContext DailyInsightRefreshResult(refreshed = false, reason = policy.reason, count = 0)
        }

        val zone = ZoneId.systemDefault()
        val localNow = Instant.ofEpochMilli(now).atZone(zone)
        val today = localNow.toLocalDate()
        val dayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayEnd = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        val recentStart = today.minusDays(RECENT_DAYS).atStartOfDay(zone).toInstant().toEpochMilli()

        val selected = selectInputMemories(dayStart, dayEnd, recentStart)
        val inputData = buildInputData(selected, dayStart, dayEnd, zone)
        if (!hasEnoughMaterial(inputData)) {
            Log.d(TAG, "Skipping daily insights: insufficient material")
            return@withContext DailyInsightRefreshResult(
                refreshed = false,
                reason = "insufficient_material",
                count = 0
            )
        }

        val inputSignature = buildInputSignature(inputData)
        val settings = userPreferences.settings.first()
        val language = AppLanguages.normalizeTag(settings.preferredLanguage)
            .takeUnless { it == AppLanguages.AUTO }
            ?: "same language as the memories"

        val generated = generator.generate(
            memories = inputData,
            language = language,
            date = today.format(DateTimeFormatter.ISO_LOCAL_DATE),
            allowCloud = settings.cloudFallbackEnabled
        )
        if (generated.isEmpty()) {
            return@withContext DailyInsightRefreshResult(false, "empty_generation", 0)
        }

        val entities = toEntities(
            generated = generated,
            inputSignature = inputSignature,
            inputMemoryCount = inputData.size,
            latestMemoryUpdatedAt = selected.maxOf { it.updatedAt },
            now = now,
            today = today,
            zone = zone
        )
        repository.insertBatch(entities)
        DailyInsightRefreshResult(refreshed = true, reason = policy.reason, count = entities.size)
    }

    private suspend fun evaluatePolicy(
        now: Long,
        latestBatch: List<DailyInsight>,
        force: Boolean
    ): RefreshPolicy {
        if (force || latestBatch.isEmpty()) {
            return RefreshPolicy(true, if (force) "force" else "no_cache")
        }

        val latest = latestBatch.maxBy { it.generatedAt }
        if (now - latest.generatedAt < MIN_GENERATION_INTERVAL_MS) {
            return RefreshPolicy(false, "minimum_interval")
        }
        if (now >= latest.expiresAt) {
            return RefreshPolicy(true, "expired")
        }

        val newProcessedCount = memoryDao.countProcessedDailyInsightInputsAfter(latest.generatedAt)
        if (newProcessedCount >= NEW_MEMORY_THRESHOLD) {
            return RefreshPolicy(true, "new_memories")
        }

        val latestSignalAt = memoryDao.getLatestHighSignalDailyInsightInputAfter(latest.generatedAt)
        if (latestSignalAt != null && now - latestSignalAt >= SIGNAL_WAIT_MS) {
            return RefreshPolicy(true, "new_signal_memory")
        }

        if (now >= latest.staleAfterAt) {
            return RefreshPolicy(true, "stale")
        }
        return RefreshPolicy(false, "fresh")
    }

    private suspend fun selectInputMemories(
        dayStart: Long,
        dayEnd: Long,
        recentStart: Long
    ): List<MemoryEntity> {
        val todayMemories = memoryDao.getProcessedForDailyInsightsBetween(
            startMs = dayStart,
            endMs = dayEnd,
            limit = MAX_CLOUD_MEMORIES
        )
        val recentMemories = memoryDao.getRecentProcessedForDailyInsights(
            startMs = recentStart,
            limit = RECENT_MEMORY_LIMIT
        )
        return (todayMemories + recentMemories)
            .distinctBy { it.id }
            .sortedByDescending { it.createdAt }
            .take(MAX_CLOUD_MEMORIES)
    }

    private suspend fun buildInputData(
        memories: List<MemoryEntity>,
        dayStart: Long,
        dayEnd: Long,
        zone: ZoneId
    ): List<DailyInsightMemoryInput> {
        return memories.map { memory ->
            val actions = actionItemDao.getByMemoryId(memory.id)
            val events = timelineEventDao.getByMemoryId(memory.id)
            val due = earliestDue(actions, events, zone)
            DailyInsightMemoryInput(
                id = memory.id,
                title = AiTitleFallback.from(memory.title, memory.processedText, memory.rawText),
                text = compact(memory.processedText ?: memory.rawText, MAX_TEXT_CHARS)
                    .takeIf { it.isNotBlank() },
                category = memory.category,
                urgency = memory.urgency,
                due = due,
                actionFlags = actions
                    .filterNot { it.status == "done" }
                    .map { compact(it.text, MAX_ACTION_FLAG_CHARS) }
                    .filter { it.isNotBlank() }
                    .take(MAX_ACTION_FLAGS),
                hasActions = memory.hasActions || actions.isNotEmpty(),
                hasPendingAction = actions.any { it.status in OPEN_ACTION_STATUSES },
                updatedAt = Instant.ofEpochMilli(memory.updatedAt).toString(),
                isFromToday = memory.createdAt in dayStart..dayEnd
            )
        }
    }

    private fun hasEnoughMaterial(inputs: List<DailyInsightMemoryInput>): Boolean {
        if (inputs.isEmpty()) return false
        if (inputs.size >= 2) return true
        val only = inputs.first()
        return only.hasActions ||
            only.hasPendingAction ||
            only.due != null ||
            only.urgency in setOf("low", "medium", "high") ||
            !only.text.isNullOrBlank()
    }

    private fun earliestDue(
        actions: List<ActionItemEntity>,
        events: List<TimelineEventEntity>,
        zone: ZoneId
    ): String? {
        val actionDue = actions.mapNotNull { it.dueDate }.minOrNull()
        val eventDue = events.map { it.eventDate }.minOrNull()
        val due = listOfNotNull(actionDue, eventDue).minOrNull() ?: return null
        return Instant.ofEpochMilli(due).atZone(zone).toLocalDate().format(DateTimeFormatter.ISO_LOCAL_DATE)
    }

    private fun toEntities(
        generated: List<GeneratedDailyInsight>,
        inputSignature: String,
        inputMemoryCount: Int,
        latestMemoryUpdatedAt: Long,
        now: Long,
        today: LocalDate,
        zone: ZoneId
    ): List<DailyInsightEntity> {
        val batchId = uuidGenerator.generate()
        val cycleKey = today.format(DateTimeFormatter.ISO_LOCAL_DATE)
        val staleAfter = now + STALE_AFTER_MS
        val expiresAt = today.plusDays(1)
            .atTime(LocalTime.of(EXPIRES_HOUR, 0))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()

        return generated.take(MAX_INSIGHTS).mapIndexed { index, insight ->
            DailyInsightEntity(
                id = uuidGenerator.generate(),
                batchId = batchId,
                cycleKey = cycleKey,
                rank = index + 1,
                title = AiTitleFallback.from(insight.title, maxChars = MAX_TITLE_CHARS),
                body = compact(insight.body, MAX_BODY_CHARS),
                actionLabel = compact(insight.actionLabel, MAX_ACTION_LABEL_CHARS).takeIf { it.isNotBlank() },
                sourceMemoryIdsJson = gson.toJson(insight.sourceMemoryIds.distinct()),
                inputSignature = inputSignature,
                memoryCount = inputMemoryCount,
                latestMemoryUpdatedAt = latestMemoryUpdatedAt,
                generatedAt = now,
                staleAfterAt = staleAfter,
                expiresAt = expiresAt,
                dismissedAt = null
            )
        }
    }

    private fun buildInputSignature(inputs: List<DailyInsightMemoryInput>): String {
        val raw = inputs.joinToString("|") { input ->
            listOf(
                input.id,
                input.updatedAt.orEmpty(),
                input.title,
                input.category.orEmpty(),
                input.urgency.orEmpty(),
                input.due.orEmpty(),
                input.actionFlags.joinToString(",")
            ).joinToString(":")
        }
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { byte -> "%02x".format(byte.toInt() and 0xff) }
    }

    private fun compact(value: String?, maxChars: Int): String {
        val raw = value?.trim().orEmpty()
        if (raw.isBlank()) return ""
        val out = StringBuilder(raw.length)
        var pendingSpace = false
        for (char in raw) {
            if (char.isWhitespace()) {
                pendingSpace = out.isNotEmpty()
            } else {
                if (pendingSpace) out.append(' ')
                out.append(char)
                pendingSpace = false
            }
            if (out.length >= maxChars) break
        }
        return out.toString().trim()
    }

    private data class RefreshPolicy(
        val shouldRefresh: Boolean,
        val reason: String
    )

    private val gson = Gson()

    private companion object {
        private const val TAG = "DailyInsightsUseCase"
        private const val RECENT_DAYS = 7L
        private const val RECENT_MEMORY_LIMIT = 30
        private const val MAX_CLOUD_MEMORIES = 60
        private const val MAX_INSIGHTS = 5
        private const val NEW_MEMORY_THRESHOLD = 3
        private const val MIN_GENERATION_INTERVAL_MS = 90L * 60L * 1000L
        private const val SIGNAL_WAIT_MS = 30L * 60L * 1000L
        private const val STALE_AFTER_MS = 6L * 60L * 60L * 1000L
        private const val EXPIRES_HOUR = 4
        private const val MAX_TITLE_CHARS = 80
        private const val MAX_BODY_CHARS = 360
        private const val MAX_TEXT_CHARS = 700
        private const val MAX_ACTION_FLAG_CHARS = 48
        private const val MAX_ACTION_LABEL_CHARS = 48
        private const val MAX_ACTION_FLAGS = 8
        private val OPEN_ACTION_STATUSES = setOf("pending", "in_progress", "waiting")
    }
}

data class DailyInsightRefreshResult(
    val refreshed: Boolean,
    val reason: String,
    val count: Int
)
