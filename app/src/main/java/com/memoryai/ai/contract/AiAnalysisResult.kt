package com.memoryai.ai.contract

import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.Sentiment
import com.memoryai.core.model.Urgency

data class AiAnalysisResult(
    val transcription: String?,
    val title: String,
    val segments: List<AnalyzedSegment>,
    val isSingleTopic: Boolean,
    val summary: String,
    val cloudProvider: String? = null,
    val cloudModel: String? = null,
)

data class AnalyzedSegment(
    val title: String,
    val text: String,
    val category: MemoryCategory,
    val categoryConfidence: Float,
    val secondaryCategory: MemoryCategory?,
    val intent: String,
    val urgency: Urgency,
    val sentiment: Sentiment,
    val actions: List<ExtractedAction>,
    val entities: List<EntityExtraction>,
    val dates: List<ResolvedDate>,
    val followUpSuggestions: List<String>
)

data class ExtractedAction(
    val text: String,
    val verb: String,
    val status: ActionStatus,
    val assignee: String?,
    val dueDate: String?
)

data class EntityExtraction(
    val type: EntityType,
    val value: String,
    val normalized: String?,
    val relationship: String?,
    val confidence: Float
)

data class ResolvedDate(
    val originalText: String,
    val resolvedDate: String,
    val resolvedTime: String?,
    val isAllDay: Boolean,
    val reminderSuggested: Boolean
)
