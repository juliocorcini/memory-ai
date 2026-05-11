package com.memoryai.features.search.ui

import com.memoryai.core.model.Memory

sealed interface SearchUiState {
    data object Empty : SearchUiState
    data class Results(val memories: List<Memory>, val query: String) : SearchUiState
}
