package com.memoryai.features.share

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.location.LocationProvider
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.repository.MemoryRepository
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel
class ShareReceiverViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryRepository: MemoryRepository,
    private val uuidGenerator: UuidGenerator,
    private val analysisEnqueuer: UnifiedAnalysisEnqueuer,
    private val appDispatchers: AppDispatchers,
    private val locationProvider: LocationProvider,
    private val userPreferences: UserPreferences
) : ViewModel() {

    private val _saveComplete = MutableStateFlow(false)
    val saveComplete: StateFlow<Boolean> = _saveComplete.asStateFlow()

    fun saveSharedText(rawText: String, sourceApp: String?) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        viewModelScope.launch(appDispatchers.io) {
            val now = System.currentTimeMillis()
            val id = uuidGenerator.generate()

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

            val memory = Memory(
                id = id,
                rawText = text,
                source = MemorySource.SHARE,
                sourceApp = sourceApp,
                processingStatus = ProcessingStatus.PENDING_AI,
                createdAt = now,
                updatedAt = now,
                latitude = latitude,
                longitude = longitude,
                locationAccuracy = locationAccuracy,
                locationName = locationName
            )
            memoryRepository.insert(memory)
            analysisEnqueuer.enqueueUnifiedAnalysis(id)
            _saveComplete.value = true
        }
    }

    fun saveSharedAudio(audioUri: Uri, sourceApp: String?) {
        viewModelScope.launch(appDispatchers.io) {
            val now = System.currentTimeMillis()
            val id = uuidGenerator.generate()

            val destFile = File(context.filesDir, "audio/$id.m4a")
            destFile.parentFile?.mkdirs()
            try {
                val input = context.contentResolver.openInputStream(audioUri) ?: return@launch
                input.use { stream ->
                    destFile.outputStream().use { output ->
                        stream.copyTo(output)
                    }
                }
            } catch (_: Exception) {
                return@launch
            }

            val memory = Memory(
                id = id,
                rawText = "Voice note",
                audioPath = destFile.absolutePath,
                source = MemorySource.VOICE,
                sourceApp = sourceApp,
                processingStatus = ProcessingStatus.PENDING_AI,
                createdAt = now,
                updatedAt = now
            )
            memoryRepository.insert(memory)
            analysisEnqueuer.enqueueUnifiedAnalysis(id)
            _saveComplete.value = true
        }
    }

    fun saveSharedImage(imageUri: Uri, sourceApp: String?) {
        viewModelScope.launch(appDispatchers.io) {
            val now = System.currentTimeMillis()
            val id = uuidGenerator.generate()

            val destFile = File(context.filesDir, "photos/$id.jpg")
            destFile.parentFile?.mkdirs()
            try {
                val input = context.contentResolver.openInputStream(imageUri) ?: return@launch
                input.use { stream ->
                    destFile.outputStream().use { output ->
                        stream.copyTo(output)
                    }
                }
            } catch (_: Exception) {
                return@launch
            }

            val memory = Memory(
                id = id,
                rawText = "Photo memory captured",
                source = MemorySource.SHARE,
                sourceApp = sourceApp,
                photoPath = destFile.absolutePath,
                processingStatus = ProcessingStatus.PENDING_AI,
                createdAt = now,
                updatedAt = now
            )
            memoryRepository.insert(memory)
            analysisEnqueuer.enqueueUnifiedAnalysis(id)
            _saveComplete.value = true
        }
    }
}
