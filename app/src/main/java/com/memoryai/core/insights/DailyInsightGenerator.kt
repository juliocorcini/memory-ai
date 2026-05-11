package com.memoryai.core.insights

import android.util.Log
import com.memoryai.ai.contract.AiTitleFallback
import com.memoryai.core.network.DailyInsightDto
import com.memoryai.core.network.DailyInsightMemoryDto
import com.memoryai.core.network.DailyInsightsRequest
import com.memoryai.core.network.MemoryAiApiService
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DailyInsightGenerator @Inject constructor(
    private val apiService: MemoryAiApiService
) {
    suspend fun generate(
        memories: List<DailyInsightMemoryInput>,
        language: String,
        date: String,
        allowCloud: Boolean
    ): List<GeneratedDailyInsight> {
        if (memories.isEmpty()) return emptyList()
        if (allowCloud) {
            val cloud = runCatching { generateCloud(memories, language, date) }
                .onFailure { Log.w(TAG, "Cloud daily insights unavailable: ${it.message}") }
                .getOrNull()
            if (!cloud.isNullOrEmpty()) {
                return cloud
            }
        }
        return generateFallback(memories, language)
    }

    private suspend fun generateCloud(
        memories: List<DailyInsightMemoryInput>,
        language: String,
        date: String
    ): List<GeneratedDailyInsight> {
        val request = DailyInsightsRequest(
            memories = memories.take(MAX_CLOUD_MEMORIES).map { input ->
                DailyInsightMemoryDto(
                    id = input.id,
                    title = input.title,
                    text = input.text,
                    category = input.category,
                    urgency = input.urgency,
                    due = input.due,
                    actionFlags = input.actionFlags.takeIf { it.isNotEmpty() },
                    hasActions = input.hasActions,
                    hasPendingAction = input.hasPendingAction,
                    updatedAt = input.updatedAt
                )
            },
            language = language,
            date = date
        )
        val response = apiService.dailyInsights(request)
        if (!response.isSuccessful) {
            throw IllegalStateException("HTTP ${response.code()}: ${response.errorBody()?.string()?.take(160)}")
        }
        val body = response.body() ?: throw IllegalStateException("Empty daily insights response")
        val allowedIds = memories.map { it.id }.toSet()
        return body.insights
            .mapNotNull { it.toGenerated(allowedIds) }
            .take(MAX_INSIGHTS)
    }

    private fun DailyInsightDto.toGenerated(allowedIds: Set<String>): GeneratedDailyInsight? {
        val sourceIds = sourceMemoryIds.orEmpty()
            .filter { it in allowedIds }
            .distinct()
        if (sourceIds.isEmpty()) return null
        val safeBody = compact(body, MAX_BODY_CHARS)
        if (safeBody.isBlank()) return null
        val safeTitle = AiTitleFallback.from(title, safeBody, maxChars = MAX_TITLE_CHARS)
        return GeneratedDailyInsight(
            title = safeTitle,
            body = safeBody,
            actionLabel = compact(actionLabel, MAX_ACTION_CHARS).takeIf { it.isNotBlank() },
            sourceMemoryIds = sourceIds,
            priority = priority.normalizePriority()
        )
    }

    private fun generateFallback(
        memories: List<DailyInsightMemoryInput>,
        language: String
    ): List<GeneratedDailyInsight> {
        val pt = language.lowercase().startsWith("pt")
        val out = mutableListOf<GeneratedDailyInsight>()

        val signal = memories.firstOrNull {
            it.hasPendingAction || it.hasActions || it.due != null || it.urgency in SIGNAL_URGENCIES
        }
        if (signal != null) {
            out.add(
                GeneratedDailyInsight(
                    title = signal.title,
                    body = if (pt) {
                        "Esta memoria tem acao, prazo ou urgencia marcada. Vale revisar antes de seguir o dia."
                    } else {
                        "This memory has an action, date, or urgency marker. It is worth a quick review before the day moves on."
                    },
                    actionLabel = if (pt) "Revisar" else "Review",
                    sourceMemoryIds = listOf(signal.id),
                    priority = if (signal.urgency == "high") "high" else "medium"
                )
            )
        }

        val todayItems = memories.filter { it.isFromToday }.take(3)
        if (todayItems.size >= 2) {
            val title = AiTitleFallback.from(todayItems.joinToString(" + ") { it.title }, maxChars = MAX_TITLE_CHARS)
            val names = todayItems.joinToString("; ") { it.title }
            out.add(
                GeneratedDailyInsight(
                    title = title,
                    body = if (pt) {
                        "Hoje aparecem estes registros salvos: ${compact(names, 180)}."
                    } else {
                        "Today includes these saved memories: ${compact(names, 180)}."
                    },
                    actionLabel = null,
                    sourceMemoryIds = todayItems.map { it.id },
                    priority = "low"
                )
            )
        }

        if (out.isEmpty()) {
            val latest = memories.first()
            out.add(
                GeneratedDailyInsight(
                    title = latest.title,
                    body = if (pt) {
                        "Resumo leve com base no titulo salvo: ${compact(latest.title, 140)}."
                    } else {
                        "Lightweight summary from the saved title: ${compact(latest.title, 140)}."
                    },
                    actionLabel = null,
                    sourceMemoryIds = listOf(latest.id),
                    priority = "low"
                )
            )
        }

        return out.distinctBy { it.sourceMemoryIds.joinToString("|") }.take(MAX_FALLBACK_INSIGHTS)
    }

    private fun String?.normalizePriority(): String = when (this?.lowercase()) {
        "high", "medium", "low" -> this.lowercase()
        else -> "medium"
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

    private companion object {
        private const val TAG = "DailyInsightGenerator"
        private const val MAX_CLOUD_MEMORIES = 60
        private const val MAX_INSIGHTS = 5
        private const val MAX_FALLBACK_INSIGHTS = 3
        private const val MAX_TITLE_CHARS = 80
        private const val MAX_BODY_CHARS = 360
        private const val MAX_ACTION_CHARS = 48
        private val SIGNAL_URGENCIES = setOf("low", "medium", "high")
    }
}

data class DailyInsightMemoryInput(
    val id: String,
    val title: String,
    val text: String?,
    val category: String?,
    val urgency: String?,
    val due: String?,
    val actionFlags: List<String>,
    val hasActions: Boolean,
    val hasPendingAction: Boolean,
    val updatedAt: String?,
    val isFromToday: Boolean
)

data class GeneratedDailyInsight(
    val title: String,
    val body: String,
    val actionLabel: String?,
    val sourceMemoryIds: List<String>,
    val priority: String
)
