package com.memoryai.features.people.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.mapper.MemoryMapper
import com.memoryai.core.model.Person
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

private const val CLOSE_CIRCLE_THRESHOLD = 10

data class PeopleHubUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val closeCircle: List<Person> = emptyList(),
    val familiarFaces: List<Person> = emptyList(),
    val searchResults: List<Person> = emptyList(),
    val isSearching: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class PeopleHubViewModel @Inject constructor(
    private val personDao: PersonDao
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    val uiState: StateFlow<PeopleHubUiState> = combine(
        _searchQuery,
        _searchQuery
            .debounce(300)
            .flatMapLatest { query ->
                if (query.isBlank()) {
                    personDao.observeAllWithCount().map { entities ->
                        entities.map { MemoryMapper.personToDomain(it) }
                    }
                } else {
                    personDao.searchPeople(query).map { entities ->
                        entities.map { MemoryMapper.personToDomain(it) }
                    }
                }
            }
    ) { query, people ->
        if (query.isBlank()) {
            val (close, familiar) = people.partition { it.memoryCount >= CLOSE_CIRCLE_THRESHOLD }
            PeopleHubUiState(
                isLoading = false,
                searchQuery = query,
                closeCircle = close,
                familiarFaces = familiar,
                isSearching = false
            )
        } else {
            PeopleHubUiState(
                isLoading = false,
                searchQuery = query,
                searchResults = people,
                isSearching = true
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PeopleHubUiState()
    )

    fun updateSearch(query: String) {
        _searchQuery.value = query
    }
}
