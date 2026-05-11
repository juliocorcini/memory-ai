package com.memoryai.features.search.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.mapper.MemoryMapper
import com.memoryai.core.model.MemoryCategory
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val memoryDao: MemoryDao,
    private val appDispatchers: AppDispatchers
) : ViewModel() {

    val query = MutableStateFlow("")

    private val _selectedCategory = MutableStateFlow<MemoryCategory?>(null)
    val selectedCategory: StateFlow<MemoryCategory?> = _selectedCategory.asStateFlow()

    val uiState: StateFlow<SearchUiState> = combine(
        query.debounce(300).map { it.trim() },
        _selectedCategory
    ) { trimmed, category -> trimmed to category }
        .flatMapLatest { (trimmed, category) ->
            if (trimmed.isEmpty()) {
                flowOf(SearchUiState.Empty)
            } else {
                searchMemories(trimmed).map { entities ->
                    var list = entities.map { MemoryMapper.toDomain(it) }
                    if (category != null) {
                        list = list.filter { it.category == category }
                    }
                    Log.d(TAG, "Search results for '$trimmed': ${list.size} (category filter: $category)")
                    SearchUiState.Results(memories = list, query = trimmed)
                }
            }
        }
        .flowOn(appDispatchers.io)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SearchUiState.Empty
        )

    fun setCategoryFilter(category: MemoryCategory?) {
        _selectedCategory.update { category }
    }

    private fun searchMemories(query: String): Flow<List<MemoryEntity>> = flow {
        val ftsQuery = "$query*"
        try {
            Log.d(TAG, "Attempting FTS search: '$ftsQuery'")
            emitAll(memoryDao.searchByFts(ftsQuery))
        } catch (e: Exception) {
            Log.w(TAG, "FTS search failed, falling back to LIKE for '$query'", e)
            emitAll(memoryDao.searchByText(query))
        }
    }

    companion object {
        private const val TAG = "SearchVM"
    }
}
