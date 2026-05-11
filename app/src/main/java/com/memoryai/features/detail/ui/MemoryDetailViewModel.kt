package com.memoryai.features.detail.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.EntityDao
import com.memoryai.core.database.dao.MemoryChainDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.mapper.MemoryMapper
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combineTransform
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class MemoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val memoryDao: MemoryDao,
    private val memoryRepository: MemoryRepository,
    private val analysisEnqueuer: UnifiedAnalysisEnqueuer,
    private val actionItemDao: ActionItemDao,
    private val entityDao: EntityDao,
    private val timelineEventDao: TimelineEventDao,
    private val memoryChainDao: MemoryChainDao,
    private val appDispatchers: AppDispatchers
) : ViewModel() {

    private val memoryId: String = checkNotNull(savedStateHandle["memoryId"])

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    private val _isEditing = MutableStateFlow(false)
    val isEditing: StateFlow<Boolean> = _isEditing.asStateFlow()

    private val _editText = MutableStateFlow("")
    val editText: StateFlow<String> = _editText.asStateFlow()

    val uiState: StateFlow<MemoryDetailUiState> = combineTransform(
        memoryDao.observeById(memoryId),
        actionItemDao.observeByMemoryId(memoryId),
        entityDao.observeByMemoryId(memoryId),
        timelineEventDao.observeByMemoryId(memoryId),
        memoryChainDao.observeForMemory(memoryId)
    ) { mem, actions, ents, timelines, chains ->
        val chainDisplays = chains.mapNotNull { chain ->
            val otherId = if (chain.memoryAId == memoryId) chain.memoryBId else chain.memoryAId
            val otherMem = memoryDao.getById(otherId) ?: return@mapNotNull null
            val preview = (otherMem.processedText ?: otherMem.rawText).take(80)
            ChainDisplay(
                chainId = chain.id,
                otherMemoryId = otherId,
                otherMemoryPreview = preview,
                relationshipType = chain.relationshipType,
                confidence = chain.confidence,
                description = chain.description
            )
        }
        val similar = if (mem != null) {
            memoryDao.findSimilarByCategory(mem.category, memoryId, 5).map {
                SimilarMemoryDisplay(
                    id = it.id,
                    preview = (it.processedText ?: it.rawText).take(80),
                    category = it.category
                )
            }
        } else {
            emptyList()
        }
        emit(
            MemoryDetailUiState(
                memory = mem?.let { MemoryMapper.toDomain(it) },
                actionItems = actions.map { MemoryMapper.actionItemToDomain(it) },
                entities = ents.map { MemoryMapper.entityToDomain(it) },
                timelineEvents = timelines.map { MemoryMapper.timelineEventToDomain(it) },
                relatedChains = chainDisplays,
                similarMemories = similar
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MemoryDetailUiState()
    )

    fun toggleActionDone(actionItemId: String) {
        viewModelScope.launch(appDispatchers.io) {
            val entity = actionItemDao.getById(actionItemId) ?: return@launch
            when (ActionStatus.fromJson(entity.status)) {
                ActionStatus.DONE -> actionItemDao.markPending(actionItemId)
                else -> actionItemDao.markDone(actionItemId)
            }
        }
    }

    fun deleteMemory() {
        viewModelScope.launch(appDispatchers.io) {
            memoryRepository.softDelete(memoryId)
            _deleted.value = true
        }
    }

    fun startEditing() {
        viewModelScope.launch(appDispatchers.io) {
            val raw = memoryDao.getById(memoryId)?.rawText.orEmpty()
            _editText.value = raw
            _isEditing.value = true
        }
    }

    fun updateEditText(text: String) {
        _editText.value = text
    }

    fun saveAndReprocess() {
        viewModelScope.launch(appDispatchers.io) {
            val newText = _editText.value
            memoryDao.updateRawTextAndClearProcessed(
                id = memoryId,
                rawText = newText,
                status = ProcessingStatus.PENDING_AI.jsonKey
            )
            analysisEnqueuer.enqueueUnifiedAnalysis(memoryId)
            _isEditing.value = false
        }
    }

    fun cancelEditing() {
        _isEditing.value = false
    }
}
