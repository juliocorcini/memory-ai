package com.memoryai.features.feed.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.insights.DailyInsightEnqueuer
import com.memoryai.core.insights.DailyInsightsUseCase
import com.memoryai.core.location.LocationProvider
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Presents the memory feed, including segment memories produced by multi-topic (stream) analysis.
 * Items are ordered so a capture session’s root memory appears before its segment rows.
 */
@HiltViewModel
class FeedViewModel @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val uuidGenerator: UuidGenerator,
    private val analysisEnqueuer: UnifiedAnalysisEnqueuer,
    private val dailyInsightsUseCase: DailyInsightsUseCase,
    private val dailyInsightEnqueuer: DailyInsightEnqueuer,
    private val appDispatchers: AppDispatchers,
    private val locationProvider: LocationProvider,
    private val userPreferences: UserPreferences
) : ViewModel() {

    val uiState: StateFlow<FeedUiState> = combine(
        memoryRepository.observeFeed(),
        memoryRepository.observeCount(),
        dailyInsightsUseCase.observeActiveInsights(now = System.currentTimeMillis())
    ) { memories, count, dailyInsights ->
        if (memories.isEmpty()) {
            FeedUiState.Empty
        } else {
            FeedUiState.Content(
                feedItems = buildFeedItems(memories),
                memoryCount = count,
                dailyInsights = dailyInsights
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = FeedUiState.Loading
    )

    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    init {
        dailyInsightEnqueuer.refreshIfNeeded()
    }

    fun refresh() {
        viewModelScope.launch {
            _isRefreshing.value = true
            dailyInsightEnqueuer.refreshIfNeeded()
            delay(400)
            _isRefreshing.value = false
        }
    }

    fun saveTextMemory(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch(appDispatchers.io) {
            val now = System.currentTimeMillis()
            val id = uuidGenerator.generate()
            val loc = resolveCaptureLocation()
            val memory = Memory(
                id = id,
                rawText = text,
                source = MemorySource.TEXT,
                processingStatus = ProcessingStatus.PENDING_AI,
                createdAt = now,
                updatedAt = now,
                latitude = loc.latitude,
                longitude = loc.longitude,
                locationAccuracy = loc.locationAccuracy,
                locationName = loc.locationName
            )
            memoryRepository.insert(memory)
            analysisEnqueuer.enqueueUnifiedAnalysis(id)
        }
    }

    fun savePhotoMemory(photoPath: String, annotation: String) {
        viewModelScope.launch(appDispatchers.io) {
            val now = System.currentTimeMillis()
            val id = uuidGenerator.generate()
            val rawText = annotation.ifBlank { "Photo memory captured" }
            val loc = resolveCaptureLocation()
            val memory = Memory(
                id = id,
                rawText = rawText,
                source = MemorySource.PHOTO,
                photoPath = photoPath,
                processingStatus = ProcessingStatus.PENDING_AI,
                createdAt = now,
                updatedAt = now,
                latitude = loc.latitude,
                longitude = loc.longitude,
                locationAccuracy = loc.locationAccuracy,
                locationName = loc.locationName
            )
            memoryRepository.insert(memory)
            analysisEnqueuer.enqueueUnifiedAnalysis(id)
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch(appDispatchers.io) {
            memoryRepository.softDelete(memoryId)
        }
    }

    fun reprocessMemory(memoryId: String) {
        viewModelScope.launch(appDispatchers.io) {
            analysisEnqueuer.enqueueUnifiedAnalysis(memoryId)
        }
    }

    private data class ResolvedCaptureLocation(
        val latitude: Double? = null,
        val longitude: Double? = null,
        val locationAccuracy: Float? = null,
        val locationName: String? = null
    )

    private suspend fun resolveCaptureLocation(): ResolvedCaptureLocation {
        var latitude: Double? = null
        var longitude: Double? = null
        var locationAccuracy: Float? = null
        var locationName: String? = null
        try {
            val locationEnabled = userPreferences.settings.first().locationEnabled
            if (locationEnabled) {
                val loc = locationProvider.getLastLocation()
                if (loc != null) {
                    latitude = loc.latitude
                    longitude = loc.longitude
                    locationAccuracy = loc.accuracy
                    locationName = locationProvider.reverseGeocode(loc.latitude, loc.longitude)
                }
            }
        } catch (_: Exception) {
        }
        return ResolvedCaptureLocation(latitude, longitude, locationAccuracy, locationName)
    }
}

internal fun buildFeedItems(memories: List<Memory>): List<FeedItem> {
    val items = mutableListOf<FeedItem>()
    var pendingParent: Memory? = null
    val pendingChildren = mutableListOf<Memory>()

    fun flushPendingParent() {
        val parent = pendingParent
        if (parent != null) {
            if (pendingChildren.isEmpty()) {
                items += FeedItem.SingleMemory(parent)
            } else {
                items += FeedItem.MultiNoteGroup(
                    parent = parent,
                    children = pendingChildren.toList()
                )
            }
        }
        pendingParent = null
        pendingChildren.clear()
    }

    memories.forEach { memory ->
        if (memory.parentSessionId == null) {
            flushPendingParent()
            pendingParent = memory
        } else if (pendingParent == null) {
            items += FeedItem.SingleMemory(memory)
        } else {
            pendingChildren += memory
        }
    }

    flushPendingParent()
    return items
}
