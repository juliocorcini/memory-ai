package com.memoryai.features.reports.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.ai.GemmaTaskProfile
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.ReportDao
import com.memoryai.core.database.entity.ReportEntity
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ReportItem(
    val id: String,
    val title: String,
    val type: String,
    val summary: String?,
    val memoryCount: Int,
    val createdAt: Long
)

data class ReportsUiState(
    val reports: List<ReportItem> = emptyList(),
    val isGenerating: Boolean = false
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportDao: ReportDao,
    private val memoryDao: MemoryDao,
    private val actionItemDao: ActionItemDao,
    private val personDao: PersonDao,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers,
    private val modelManager: ModelManager
) : ViewModel() {

    private val _isGenerating = MutableStateFlow(false)

    val uiState: StateFlow<ReportsUiState> = combine(
        reportDao.observeAll(),
        _isGenerating
    ) { entities, generating ->
        ReportsUiState(
            reports = entities.map { e ->
                ReportItem(
                    id = e.id,
                    title = e.title,
                    type = e.reportType,
                    summary = e.summary,
                    memoryCount = e.memoryCount,
                    createdAt = e.createdAt
                )
            },
            isGenerating = generating
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReportsUiState()
    )

    fun generateDailyReport() = generateReport("daily", 1)
    fun generateWeeklyReport() = generateReport("weekly", 7)
    fun generateMonthlyReport() = generateReport("monthly", 30)

    private fun generateReport(type: String, days: Int) {
        viewModelScope.launch(dispatchers.io) {
            _isGenerating.value = true
            try {
                val zone = ZoneId.systemDefault()
                val today = LocalDate.now()
                val startDate = today.minusDays(days.toLong())
                val startMs = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
                val endMs = today.atTime(23, 59, 59).atZone(zone).toInstant().toEpochMilli()

                val memories = memoryDao.getAll().filter {
                    it.createdAt in startMs..endMs && it.status == "active" && it.deletedAt == null
                }

                val categories = memories.groupBy { it.category }.mapValues { it.value.size }
                val totalActions = memories.sumOf { m ->
                    actionItemDao.getByMemoryId(m.id).size
                }
                val people = personDao.searchByName("").take(10)

                val fmt = DateTimeFormatter.ofPattern("MMM d, yyyy")
                val title = "${type.replaceFirstChar { it.uppercase() }} Report: " +
                    "${fmt.format(startDate)} – ${fmt.format(today)}"

                val templateSummary = "${memories.size} memories, $totalActions actions, " +
                    "${people.size} people referenced"

                val summary = if (modelManager.isGemmaReady) {
                    try {
                        modelManager.resetGemmaConversation()
                        val prompt =
                            "You are a personal memory assistant. Generate a $type report summary " +
                                "for the period ${fmt.format(startDate)} to ${fmt.format(today)}. " +
                                "Respond in the same language as the memories.\n\nData:\n" +
                                "- ${memories.size} memories\n" +
                                "- Categories: $categories\n" +
                                "- $totalActions action items\n" +
                                "- People: ${people.joinToString { it.name }}\n\n" +
                                "Top memories:\n" +
                                memories.take(10).joinToString("\n") {
                                    "- " + (it.processedText ?: it.rawText).take(100)
                                } +
                                "\n\nWrite a concise, insightful summary paragraph."
                        modelManager.gemmaInfer(GemmaTaskProfile.REPORT_DIGEST, prompt)
                    } catch (_: Exception) {
                        templateSummary
                    }
                } else {
                    templateSummary
                }

                val contentJson = buildString {
                    append("{\"memories\":${memories.size},")
                    append("\"actions\":$totalActions,")
                    append("\"categories\":{")
                    append(categories.entries.joinToString(",") { "\"${it.key}\":${it.value}" })
                    append("},")
                    append("\"people\":[")
                    append(people.joinToString(",") { "\"${it.name}\"" })
                    append("]}")
                }

                reportDao.insert(
                    ReportEntity(
                        id = uuidGenerator.generate(),
                        reportType = type,
                        periodStart = startMs,
                        periodEnd = endMs,
                        title = title,
                        contentJson = contentJson,
                        summary = summary,
                        memoryCount = memories.size,
                        createdAt = System.currentTimeMillis()
                    )
                )
            } finally {
                _isGenerating.value = false
            }
        }
    }
}
