package com.memoryai.features.tasks.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.entity.ActionItemWithMemory
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TaskTab { OPEN, DONE }

enum class TaskDateGroup { OVERDUE, TODAY, TOMORROW, THIS_WEEK, LATER, NO_DATE }

data class TasksUiState(
    val isLoading: Boolean = true,
    val selectedTab: TaskTab = TaskTab.OPEN,
    val openGroups: Map<TaskDateGroup, List<ActionItemWithMemory>> = emptyMap(),
    val doneItems: List<ActionItemWithMemory> = emptyList()
)

@HiltViewModel
class TasksViewModel @Inject constructor(
    private val actionItemDao: ActionItemDao
) : ViewModel() {

    private val selectedTab = MutableStateFlow(TaskTab.OPEN)

    val uiState: StateFlow<TasksUiState> = combine(
        selectedTab,
        actionItemDao.observeOpenWithMemory(),
        actionItemDao.observeDoneWithMemory()
    ) { tab, openItems, doneItems ->
        TasksUiState(
            isLoading = false,
            selectedTab = tab,
            openGroups = groupByDate(openItems),
            doneItems = doneItems
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TasksUiState()
    )

    fun selectTab(tab: TaskTab) {
        selectedTab.value = tab
    }

    fun toggleDone(itemId: String, currentlyDone: Boolean) {
        viewModelScope.launch {
            if (currentlyDone) {
                actionItemDao.markPending(itemId)
            } else {
                actionItemDao.markDone(itemId)
            }
        }
    }

    private fun groupByDate(items: List<ActionItemWithMemory>): Map<TaskDateGroup, List<ActionItemWithMemory>> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()

        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis

        cal.add(Calendar.DAY_OF_YEAR, 1)
        val startOfTomorrow = cal.timeInMillis

        cal.add(Calendar.DAY_OF_YEAR, 1)
        val startOfDayAfterTomorrow = cal.timeInMillis

        cal.timeInMillis = startOfToday
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        cal.add(Calendar.WEEK_OF_YEAR, 1)
        val endOfThisWeek = cal.timeInMillis

        val grouped = mutableMapOf<TaskDateGroup, MutableList<ActionItemWithMemory>>()

        for (item in items) {
            val due = item.dueDate
            val group = when {
                due == null -> TaskDateGroup.NO_DATE
                due < startOfToday -> TaskDateGroup.OVERDUE
                due < startOfTomorrow -> TaskDateGroup.TODAY
                due < startOfDayAfterTomorrow -> TaskDateGroup.TOMORROW
                due < endOfThisWeek -> TaskDateGroup.THIS_WEEK
                else -> TaskDateGroup.LATER
            }
            grouped.getOrPut(group) { mutableListOf() }.add(item)
        }

        val order = TaskDateGroup.entries
        return grouped.toSortedMap(compareBy { order.indexOf(it) })
    }
}
