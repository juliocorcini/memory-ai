package com.memoryai.features.people.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.mapper.MemoryMapper
import com.memoryai.core.model.ActionItem
import com.memoryai.core.model.Memory
import com.memoryai.core.model.Person
import com.memoryai.core.model.TimelineEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PersonDetailUiState(
    val person: Person? = null,
    val memories: List<Memory> = emptyList(),
    val preferences: List<String> = emptyList(),
    val upcomingEvents: List<TimelineEvent> = emptyList(),
    val pendingActions: List<ActionItem> = emptyList()
)

@HiltViewModel
class PersonDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val personDao: PersonDao,
    private val memoryDao: MemoryDao,
    private val actionItemDao: ActionItemDao,
    private val timelineEventDao: TimelineEventDao
) : ViewModel() {

    private val personId: String = checkNotNull(savedStateHandle["personId"])

    private val _uiState = MutableStateFlow(PersonDetailUiState())
    val uiState: StateFlow<PersonDetailUiState> = _uiState.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PersonDetailUiState()
    )

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            val person = personDao.getById(personId)?.let { MemoryMapper.personToDomain(it) }
                ?: return@launch

            val memoryEntities = memoryDao.getAll()
            val personMemories = memoryEntities
                .filter { mem -> personDao.countMemoryPeopleLink(mem.id, personId) > 0 }
                .map { MemoryMapper.toDomain(it) }
                .sortedByDescending { it.createdAt }

            val allPendingActions = mutableListOf<ActionItem>()
            val allEvents = mutableListOf<TimelineEvent>()

            for (memory in personMemories) {
                val actions = actionItemDao.getByMemoryId(memory.id)
                    .filter { it.status == "pending" || it.status == "in_progress" }
                    .map { MemoryMapper.actionItemToDomain(it) }
                allPendingActions.addAll(actions)

                val events = timelineEventDao.getByMemoryId(memory.id)
                    .filter { it.status != "done" && it.eventDate > System.currentTimeMillis() }
                    .map { MemoryMapper.timelineEventToDomain(it) }
                allEvents.addAll(events)
            }

            val preferences = person.notes
                ?.split("\n", ",", ";")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?: emptyList()

            _uiState.value = PersonDetailUiState(
                person = person,
                memories = personMemories,
                preferences = preferences,
                upcomingEvents = allEvents.sortedBy { it.eventDate },
                pendingActions = allPendingActions
            )
        }
    }
}
