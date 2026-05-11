package com.memoryai.features.calendar.ui

import com.memoryai.core.model.ActionItem
import com.memoryai.core.model.Memory
import com.memoryai.core.model.TimelineEvent
import java.time.LocalDate
import java.time.YearMonth

data class CalendarUiState(
    val todayEvents: List<TimelineEvent> = emptyList(),
    val upcomingEvents: List<TimelineEvent> = emptyList(),
    val overdueActions: List<ActionItem> = emptyList(),
    val selectedDate: LocalDate? = null,
    val selectedDateEvents: List<TimelineEvent> = emptyList(),
    val selectedDateMemories: List<Memory> = emptyList(),
    val currentMonth: YearMonth = YearMonth.now(),
    val datesWithEvents: Set<LocalDate> = emptySet()
)
