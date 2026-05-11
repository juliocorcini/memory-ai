package com.memoryai.features.bulkimport.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.MemoryType
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BulkImportUiState(
    val inputText: String = "",
    val separator: ImportSeparator = ImportSeparator.DOUBLE_NEWLINE,
    val preview: List<String> = emptyList(),
    val isImporting: Boolean = false,
    val importedCount: Int = 0,
    val showSuccess: Boolean = false
)

enum class ImportSeparator(val label: String, val regex: String) {
    DOUBLE_NEWLINE("Double newline", "\n\\s*\n"),
    SINGLE_NEWLINE("Each line", "\n"),
    DASH_SEPARATOR("Dash (---)", "---"),
    NUMBERED("Numbered (1. 2. 3.)", "\\d+\\.\\s");
}

@HiltViewModel
class BulkImportViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val analysisEnqueuer: UnifiedAnalysisEnqueuer,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers
) : ViewModel() {

    private val _uiState = MutableStateFlow(BulkImportUiState())
    val uiState: StateFlow<BulkImportUiState> = _uiState.asStateFlow()

    fun updateInput(text: String) {
        _uiState.update { state ->
            val chunks = splitText(text, state.separator)
            state.copy(inputText = text, preview = chunks)
        }
    }

    fun setSeparator(separator: ImportSeparator) {
        _uiState.update { state ->
            val chunks = splitText(state.inputText, separator)
            state.copy(separator = separator, preview = chunks)
        }
    }

    fun importAll() {
        val chunks = _uiState.value.preview.filter { it.isNotBlank() }
        if (chunks.isEmpty()) return

        viewModelScope.launch(dispatchers.io) {
            _uiState.update { it.copy(isImporting = true) }
            var count = 0
            for (chunk in chunks) {
                val now = System.currentTimeMillis()
                val id = uuidGenerator.generate()
                val memory = Memory(
                    id = id,
                    rawText = chunk.trim(),
                    source = MemorySource.TEXT,
                    memoryType = MemoryType.IMPORT,
                    processingStatus = ProcessingStatus.PENDING_AI,
                    createdAt = now,
                    updatedAt = now
                )
                memoryRepository.insert(memory)
                analysisEnqueuer.enqueueUnifiedAnalysis(id)
                count++
            }
            _uiState.update {
                it.copy(
                    isImporting = false,
                    importedCount = count,
                    showSuccess = true,
                    inputText = "",
                    preview = emptyList()
                )
            }
        }
    }

    fun dismissSuccess() {
        _uiState.update { it.copy(showSuccess = false) }
    }

    private fun splitText(text: String, separator: ImportSeparator): List<String> {
        if (text.isBlank()) return emptyList()
        return text.split(Regex(separator.regex))
            .map { it.trim() }
            .filter { it.isNotBlank() }
    }
}
