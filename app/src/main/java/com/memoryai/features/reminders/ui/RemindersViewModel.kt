package com.memoryai.features.reminders.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.mapper.MemoryMapper
import com.memoryai.core.model.TimelineEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RemindersUiState(
    val isLoading: Boolean = true,
    val overdueItems: List<TimelineEvent> = emptyList(),
    val upcomingItems: List<TimelineEvent> = emptyList()
)

@HiltViewModel
class RemindersViewModel @Inject constructor(
    private val timelineEventDao: TimelineEventDao
) : ViewModel() {

    private val now = System.currentTimeMillis()

    val uiState: StateFlow<RemindersUiState> = combine(
        timelineEventDao.observeOverdue(now),
        timelineEventDao.observeUpcoming(now)
    ) { overdue, upcoming ->
        RemindersUiState(
            isLoading = false,
            overdueItems = overdue.map { MemoryMapper.timelineEventToDomain(it) },
            upcomingItems = upcoming.map { MemoryMapper.timelineEventToDomain(it) }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = RemindersUiState()
    )

    fun markDone(eventId: String) {
        viewModelScope.launch {
            timelineEventDao.markDone(eventId)
        }
    }

    fun snooze(eventId: String, hours: Int = 3) {
        viewModelScope.launch {
            val newDate = System.currentTimeMillis() + hours * 3_600_000L
            timelineEventDao.snooze(eventId, newDate)
        }
    }
}
