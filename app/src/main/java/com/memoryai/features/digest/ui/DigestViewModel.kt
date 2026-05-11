package com.memoryai.features.digest.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import android.util.Log
import com.memoryai.core.ai.GemmaTaskProfile
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.AiProcessingLogDao
import com.memoryai.core.database.dao.WeeklyDigestDao
import com.memoryai.core.database.entity.AiProcessingLogEntity
import com.memoryai.core.database.entity.WeeklyDigestEntity
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.network.ChatRequest
import com.memoryai.core.network.MemoryAiApiService
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

data class DigestItem(
    val id: String,
    val title: String,
    val content: String,
    val weekRange: String,
    val weekStartMs: Long,
    val weekEndMs: Long,
    val createdAt: Long,
    val totalMemories: Int,
    val pendingTasks: Int,
    val ideasCaptured: Int
)

data class DigestHighlight(
    val memoryId: String,
    val title: String,
    val category: MemoryCategory,
    val createdAt: Long
)

data class DigestUiState(
    val digests: List<DigestItem> = emptyList(),
    val weekHighlights: List<DigestHighlight> = emptyList(),
    val isGenerating: Boolean = false,
    val isEmpty: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DigestViewModel @Inject constructor(
    private val weeklyDigestDao: WeeklyDigestDao,
    private val memoryDao: MemoryDao,
    private val actionItemDao: ActionItemDao,
    private val personDao: PersonDao,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers,
    private val modelManager: ModelManager,
    private val userPreferences: UserPreferences,
    private val apiService: MemoryAiApiService,
    private val aiProcessingLogDao: AiProcessingLogDao
) : ViewModel() {

    private val _isGenerating = MutableStateFlow(false)

    private val highlightsFlow: kotlinx.coroutines.flow.Flow<List<DigestHighlight>> =
        weeklyDigestDao.observeAll().flatMapLatest { entities ->
            flow {
                val first = entities.firstOrNull()
                if (first == null) {
                    emit(emptyList())
                } else {
                    val memories = memoryDao.getActiveCreatedBetween(
                        first.weekStart,
                        first.weekEnd,
                        limit = 5
                    )
                    emit(
                        memories.map { entity ->
                            val text = (entity.processedText ?: entity.rawText).trim()
                                .replace(Regex("\\s+"), " ")
                            val title = when {
                                text.isBlank() -> "—"
                                text.length <= 72 -> text
                                else -> text.take(72).trimEnd() + "…"
                            }
                            DigestHighlight(
                                memoryId = entity.id,
                                title = title,
                                category = MemoryCategory.fromJson(entity.category),
                                createdAt = entity.createdAt
                            )
                        }
                    )
                }
            }.flowOn(dispatchers.io)
        }

    val uiState: StateFlow<DigestUiState> = combine(
        weeklyDigestDao.observeAll(),
        _isGenerating,
        highlightsFlow
    ) { entities, generating, highlights ->
        val items = entities.map { entity ->
            val zone = ZoneId.systemDefault()
            val start = java.time.Instant.ofEpochMilli(entity.weekStart)
                .atZone(zone).toLocalDate()
            val end = java.time.Instant.ofEpochMilli(entity.weekEnd)
                .atZone(zone).toLocalDate()
            val fmt = DateTimeFormatter.ofPattern("MMM d")
            val (totalMemories, pendingTasks, ideasCaptured) = parseDigestStats(entity.statsJson)
            DigestItem(
                id = entity.id,
                title = "Week of ${fmt.format(start)} – ${fmt.format(end)}",
                content = entity.content,
                weekRange = "${fmt.format(start)} – ${fmt.format(end)}",
                weekStartMs = entity.weekStart,
                weekEndMs = entity.weekEnd,
                createdAt = entity.createdAt,
                totalMemories = totalMemories,
                pendingTasks = pendingTasks,
                ideasCaptured = ideasCaptured
            )
        }
        DigestUiState(
            digests = items,
            weekHighlights = highlights,
            isGenerating = generating,
            isEmpty = items.isEmpty() && !generating
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DigestUiState()
    )

    private suspend fun tryCloudDigest(prompt: String): String? {
        return try {
            val settings = userPreferences.settings.first()
            val canUseCloud = settings.aiProcessingMode != "local_only" && settings.cloudFallbackEnabled
            if (!canUseCloud) return null

            val chatReq = ChatRequest(
                message = prompt,
                memoryContext = "",
                language = settings.preferredLanguage
            )
            val response = apiService.chat(chatReq)
            if (response.isSuccessful) {
                response.body()?.reply
            } else {
                Log.w("DigestVM", "Cloud digest HTTP ${response.code()}")
                null
            }
        } catch (e: Exception) {
            Log.w("DigestVM", "Cloud digest failed: ${e.message}")
            null
        }
    }

    fun generateCurrentWeekDigest() {
        viewModelScope.launch(dispatchers.io) {
            _isGenerating.value = true
            try {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now()
                val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
                val weekEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
                val startMs = weekStart.atStartOfDay(zone).toInstant().toEpochMilli()
                val endMs = weekEnd.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()

                val existing = weeklyDigestDao.getByWeekStart(startMs)
                if (existing != null) {
                    weeklyDigestDao.deleteById(existing.id)
                }

                val memories = memoryDao.getAll().filter {
                    it.createdAt in startMs..endMs && it.status == "active" && it.deletedAt == null
                }
                val categories = memories.groupBy { it.category }
                    .mapValues { it.value.size }
                    .entries
                    .sortedByDescending { it.value }

                val totalActions = memories.sumOf { m ->
                    actionItemDao.getByMemoryId(m.id).size
                }
                val doneActions = memories.sumOf { m ->
                    actionItemDao.getByMemoryId(m.id).count { it.status == "done" }
                }

                val people = personDao.searchByName("").take(5)

                val ideasCount = memories.count { it.category.equals("idea", ignoreCase = true) }
                val pending = (totalActions - doneActions).coerceAtLeast(0)

                val templateContent = buildString {
                    append("## Weekly Summary\n\n")
                    append("**${memories.size}** memories captured this week.\n\n")

                    if (categories.isNotEmpty()) {
                        append("### Categories\n")
                        categories.forEach { (cat, count) ->
                            append("- **${cat.replaceFirstChar { it.uppercase() }}**: $count\n")
                        }
                        append("\n")
                    }

                    append("### Actions\n")
                    append("- Total: $totalActions\n")
                    append("- Completed: $doneActions\n")
                    append("- Pending: ${totalActions - doneActions}\n\n")

                    if (people.isNotEmpty()) {
                        append("### People Mentioned\n")
                        people.forEach { p ->
                            append("- ${p.name}")
                            p.relationship?.let { append(" ($it)") }
                            append("\n")
                        }
                        append("\n")
                    }

                    val topMemory = memories.maxByOrNull { it.rawText.length }
                    if (topMemory != null) {
                        append("### Highlight\n")
                        val preview = (topMemory.processedText ?: topMemory.rawText).take(200)
                        append("> $preview\n")
                    }
                }

                val digestPrompt =
                    "You are a personal memory assistant. Summarize this week's memories " +
                        "into an insightful weekly digest. Highlight patterns, key themes, " +
                        "and actionable suggestions. Respond in the same language as the " +
                        "memories.\n\nMemories this week:\n" +
                        memories.take(20).joinToString("\n") {
                            "- ${(it.processedText ?: it.rawText).take(150)}"
                        } +
                        "\n\nCategories: " +
                        categories.joinToString { "${it.key}: ${it.value}" } +
                        "\nActions: $totalActions total, $doneActions done\n\n" +
                        "Write a brief, insightful weekly summary in markdown format."

                val digestStartMs = System.currentTimeMillis()
                var digestProvider = "template"
                var digestTarget = "none"
                val content = if (modelManager.isGemmaReady) {
                    try {
                        modelManager.resetGemmaConversation()
                        digestProvider = "gemma"
                        digestTarget = "local"
                        modelManager.gemmaInfer(GemmaTaskProfile.REPORT_DIGEST, digestPrompt)
                    } catch (e: Exception) {
                        Log.w("DigestVM", "Gemma digest failed", e)
                        val cloudResult = tryCloudDigest(digestPrompt)
                        if (cloudResult != null) {
                            digestProvider = "cloud_chat"
                            digestTarget = "cloud"
                            cloudResult
                        } else {
                            digestProvider = "template"
                            digestTarget = "none"
                            templateContent
                        }
                    }
                } else {
                    val cloudResult = tryCloudDigest(digestPrompt)
                    if (cloudResult != null) {
                        digestProvider = "cloud_chat"
                        digestTarget = "cloud"
                        cloudResult
                    } else {
                        digestProvider = "template"
                        digestTarget = "none"
                        templateContent
                    }
                }
                val digestElapsedMs = (System.currentTimeMillis() - digestStartMs).toInt()

                val settings = userPreferences.settings.first()
                aiProcessingLogDao.insert(
                    AiProcessingLogEntity(
                        id = uuidGenerator.generate(),
                        memoryId = null,
                        modelUsed = digestProvider,
                        promptType = "weekly_digest",
                        inferenceMs = digestElapsedMs,
                        success = true,
                        createdAt = System.currentTimeMillis(),
                        executionTarget = digestTarget,
                        routingReason = "weekly_digest_generation",
                        providerName = digestProvider,
                        inputText = if (settings.aiInteractionLoggingEnabled) digestPrompt.take(5000) else null,
                        outputText = if (settings.aiInteractionLoggingEnabled) content.take(5000) else null,
                    )
                )

                val statsJson =
                    "{\"memories\":${memories.size}," +
                        "\"actions\":$totalActions,\"done\":$doneActions," +
                        "\"pending\":$pending," +
                        "\"ideas\":$ideasCount," +
                        "\"categories\":${categories.size}}"

                weeklyDigestDao.insert(
                    WeeklyDigestEntity(
                        id = uuidGenerator.generate(),
                        weekStart = startMs,
                        weekEnd = endMs,
                        content = content,
                        statsJson = statsJson,
                        createdAt = System.currentTimeMillis()
                    )
                )
            } finally {
                _isGenerating.value = false
            }
        }
    }
}

private fun parseDigestStats(json: String?): Triple<Int, Int, Int> {
    if (json.isNullOrBlank()) return Triple(0, 0, 0)
    return try {
        val o = JSONObject(json)
        val memories = o.optInt("memories", 0)
        val pending = if (o.has("pending")) {
            o.optInt("pending", 0).coerceAtLeast(0)
        } else {
            val actions = o.optInt("actions", 0)
            val done = o.optInt("done", 0)
            (actions - done).coerceAtLeast(0)
        }
        val ideas = o.optInt("ideas", 0).coerceAtLeast(0)
        Triple(memories, pending, ideas)
    } catch (_: Exception) {
        Triple(0, 0, 0)
    }
}
