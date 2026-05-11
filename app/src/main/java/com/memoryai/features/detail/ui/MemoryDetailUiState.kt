package com.memoryai.features.detail.ui

import com.memoryai.core.model.ActionItem
import com.memoryai.core.model.Entity
import com.memoryai.core.model.Memory
import com.memoryai.core.model.TimelineEvent

data class MemoryDetailUiState(
    val memory: Memory? = null,
    val actionItems: List<ActionItem> = emptyList(),
    val entities: List<Entity> = emptyList(),
    val timelineEvents: List<TimelineEvent> = emptyList(),
    val relatedChains: List<ChainDisplay> = emptyList(),
    val similarMemories: List<SimilarMemoryDisplay> = emptyList()
)

data class SimilarMemoryDisplay(
    val id: String,
    val preview: String,
    val category: String
)

data class ChainDisplay(
    val chainId: String,
    val otherMemoryId: String,
    val otherMemoryPreview: String,
    val relationshipType: String,
    val confidence: Float,
    val description: String?
)
