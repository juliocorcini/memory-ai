package com.memoryai.features.calendar.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.TimelineEventEntity
import com.memoryai.core.database.mapper.MemoryMapper
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val timelineEventDao: TimelineEventDao,
    private val actionItemDao: ActionItemDao,
    private val memoryDao: MemoryDao,
    private val appDispatchers: AppDispatchers
) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    private val eventWindowStart: Long
    private val eventWindowEnd: Long

    init {
        val today = LocalDate.now(zone)
        eventWindowStart = today.minusDays(400).atStartOfDay(zone).toInstant().toEpochMilli()
        eventWindowEnd = today.plusDays(400).atStartOfDay(zone).plusDays(1).toInstant().toEpochMilli() - 1
    }

    private val refreshTrigger = MutableStateFlow(0L)
    private val _currentMonth = MutableStateFlow(YearMonth.now())
    private val _selectedDate = MutableStateFlow<LocalDate?>(null)

    val currentMonth: StateFlow<YearMonth> = _currentMonth.asStateFlow()
    val selectedDate: StateFlow<LocalDate?> = _selectedDate.asStateFlow()

    private data class DataFlows(
        val events: List<TimelineEventEntity>,
        val pendingActions: List<ActionItemEntity>,
        val memories: List<MemoryEntity>
    )

    private data class UiFlows(
        val month: YearMonth,
        val selectedDate: LocalDate?
    )

    val uiState: StateFlow<CalendarUiState> = run {
        val dataFlow = combine(
            timelineEventDao.observeByDateRange(eventWindowStart, eventWindowEnd),
            actionItemDao.observePending(),
            memoryDao.observeByDateRange(eventWindowStart, eventWindowEnd)
        ) { events, pending, memories ->
            DataFlows(events, pending, memories)
        }

        val uiFlow = combine(
            _currentMonth,
            _selectedDate,
            refreshTrigger
        ) { month, date, _ ->
            UiFlows(month, date)
        }

        combine(dataFlow, uiFlow) { data, ui ->
            CalendarInputs(
                eventEntities = data.events,
                pendingEntities = data.pendingActions,
                memoryEntities = data.memories,
                month = ui.month,
                selectedDate = ui.selectedDate
            )
        }
            .flatMapLatest { input ->
                flow {
                    val events = input.eventEntities.map { MemoryMapper.timelineEventToDomain(it) }
                    val today = LocalDate.now(zone)
                    val startOfToday = today.atStartOfDay(zone).toInstant().toEpochMilli()
                    val endOfToday = today
                        .atTime(23, 59, 59, 999_999_999)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()

                    val todayEvents = events.filter { it.eventDate in startOfToday..endOfToday }

                    val upcomingStart = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
                    val upcomingEnd = today.plusDays(7)
                        .atTime(23, 59, 59, 999_999_999)
                        .atZone(zone)
                        .toInstant()
                        .toEpochMilli()
                    val upcomingEvents = events.filter { it.eventDate in upcomingStart..upcomingEnd }

                    val overdueActions = input.pendingEntities
                        .filter { entity ->
                            val due = entity.dueDate ?: return@filter false
                            due < startOfToday
                        }
                        .map { MemoryMapper.actionItemToDomain(it) }

                    val eventDates = events.map { event ->
                        Instant.ofEpochMilli(event.eventDate).atZone(zone).toLocalDate()
                    }.filter { YearMonth.from(it) == input.month }.toSet()

                    val activeMemories = input.memoryEntities
                        .filter { it.deletedAt == null && it.status == "active" }
                    val memoryDates = activeMemories
                        .map { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }
                        .filter { YearMonth.from(it) == input.month }
                        .toSet()

                    val datesWithEvents = eventDates + memoryDates
                    Log.d(TAG, "Calendar dots: eventDates=${eventDates.size}, memoryDates=${memoryDates.size}, total=${datesWithEvents.size}, month=${input.month}")

                    val selectedDateEvents = if (input.selectedDate != null) {
                        events.filter { event ->
                            Instant.ofEpochMilli(event.eventDate).atZone(zone).toLocalDate() == input.selectedDate
                        }
                    } else {
                        emptyList()
                    }

                    val selStart = input.selectedDate?.atStartOfDay(zone)?.toInstant()?.toEpochMilli()
                    val selEnd = input.selectedDate
                        ?.atTime(23, 59, 59, 999_999_999)
                        ?.atZone(zone)?.toInstant()?.toEpochMilli()

                    val memoryById = input.memoryEntities.associateBy { it.id }
                    val selectedDateMemoriesFromEvents = selectedDateEvents
                        .map { it.memoryId }
                        .distinct()
                        .mapNotNull { id -> memoryById[id]?.let { MemoryMapper.toDomain(it) } }

                    val selectedDateMemoriesDirect = if (selStart != null && selEnd != null) {
                        activeMemories
                            .filter { it.createdAt in selStart..selEnd }
                            .map { MemoryMapper.toDomain(it) }
                    } else {
                        emptyList()
                    }

                    val selectedDateMemories = (selectedDateMemoriesFromEvents + selectedDateMemoriesDirect)
                        .distinctBy { it.id }

                    emit(
                        CalendarUiState(
                            todayEvents = todayEvents,
                            upcomingEvents = upcomingEvents,
                            overdueActions = overdueActions,
                            selectedDate = input.selectedDate,
                            selectedDateEvents = selectedDateEvents,
                            selectedDateMemories = selectedDateMemories,
                            currentMonth = input.month,
                            datesWithEvents = datesWithEvents
                        )
                    )
                }
            }
            .flowOn(appDispatchers.io)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CalendarUiState(currentMonth = _currentMonth.value)
            )
    }

    fun selectDate(date: LocalDate?) {
        _selectedDate.value = date
    }

    fun changeMonth(yearMonth: YearMonth) {
        _currentMonth.value = yearMonth
    }

    fun refresh() {
        refreshTrigger.value = System.currentTimeMillis()
    }

    private data class CalendarInputs(
        val eventEntities: List<TimelineEventEntity>,
        val pendingEntities: List<ActionItemEntity>,
        val memoryEntities: List<MemoryEntity>,
        val month: YearMonth,
        val selectedDate: LocalDate?
    )

    companion object {
        private const val TAG = "CalendarViewModel"
    }
}
