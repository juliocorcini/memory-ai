package com.memoryai.features.feed.ui

import com.memoryai.core.model.DailyInsight
import com.memoryai.core.model.Memory

sealed interface FeedItem {
    val id: String

    data class SingleMemory(val memory: Memory) : FeedItem {
        override val id: String = memory.id
    }

    data class MultiNoteGroup(
        val parent: Memory,
        val children: List<Memory>
    ) : FeedItem {
        override val id: String = parent.id
    }
}

sealed interface FeedUiState {
    data object Loading : FeedUiState
    data class Content(
        val feedItems: List<FeedItem>,
        val memoryCount: Int,
        val dailyInsights: List<DailyInsight>
    ) : FeedUiState
    data object Empty : FeedUiState
}
