package com.memoryai.features.aistatus.ui

import android.app.ActivityManager
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.ai.AiModelState
import com.memoryai.core.ai.DownloadProgress
import com.memoryai.core.ai.DownloadableModel
import com.memoryai.core.ai.ModelDownloader
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.database.dao.AiProcessingLogDao
import com.memoryai.core.database.entity.AiProcessingLogEntity
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.worker.DownloadWorkManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ModelFileInfo(
    val model: DownloadableModel,
    val isDownloaded: Boolean,
    val downloadedSizeBytes: Long,
    val isActive: Boolean
)

@HiltViewModel
class AiStatusViewModel @Inject constructor(
    private val modelManager: ModelManager,
    private val modelDownloader: ModelDownloader,
    private val downloadWorkManager: DownloadWorkManager,
    private val aiProcessingLogDao: AiProcessingLogDao,
    private val dispatchers: AppDispatchers,
    private val userPreferences: UserPreferences,
    @ApplicationContext private val context: Context
) : ViewModel() {

    val modelState: StateFlow<AiModelState> = modelManager.state

    val downloadProgress: StateFlow<Map<String, DownloadProgress>> = modelDownloader.progress

    private val _avgInferenceMs = MutableStateFlow(0f)
    val avgInferenceMs: StateFlow<Float> = _avgInferenceMs.asStateFlow()

    private val _modelFiles = MutableStateFlow<List<ModelFileInfo>>(emptyList())
    val modelFiles: StateFlow<List<ModelFileInfo>> = _modelFiles.asStateFlow()

    val isLoggingEnabled: StateFlow<Boolean> = userPreferences.settings
        .map { it.aiInteractionLoggingEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun toggleLogging(enabled: Boolean) {
        viewModelScope.launch { userPreferences.updateAiInteractionLogging(enabled) }
    }

    val lastLogEntries: StateFlow<List<AiProcessingLogEntity>> =
        aiProcessingLogDao.observeRecent(50).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            emptyList()
        )

    init {
        viewModelScope.launch(dispatchers.io) {
            val avg = aiProcessingLogDao.averageInferenceMs()
            _avgInferenceMs.value = when {
                avg == null -> 0f
                avg.isNaN() -> 0f
                else -> avg
            }
        }
        refreshModelFiles()
    }

    fun refreshModelFiles() {
        viewModelScope.launch(dispatchers.io) {
            val activeWhisper = modelManager.state.value.activeWhisperPath
            val activeGemma = modelManager.state.value.activeGemmaPath

            val files = ModelDownloader.AVAILABLE_MODELS.map { model ->
                val downloaded = modelDownloader.isModelDownloaded(model)
                val size = modelDownloader.getDownloadedSize(model)
                val modelPath = modelDownloader.getModelFile(model).absolutePath
                val isActive = when {
                    activeWhisper == modelPath -> true
                    activeGemma == modelPath -> true
                    else -> false
                }
                ModelFileInfo(
                    model = model,
                    isDownloaded = downloaded,
                    downloadedSizeBytes = size,
                    isActive = isActive
                )
            }
            _modelFiles.value = files
        }
    }

    fun downloadModel(model: DownloadableModel) {
        downloadWorkManager.enqueueDownload(model.id)
    }

    fun cancelDownload(modelId: String) {
        downloadWorkManager.cancelDownload(modelId)
    }

    fun deleteModel(model: DownloadableModel) {
        viewModelScope.launch(dispatchers.io) {
            if (modelDownloader.isModelDownloaded(model)) {
                modelManager.unloadAll()
                modelDownloader.deleteModel(model)
                refreshModelFiles()
            }
        }
    }

    fun loadGemma() {
        viewModelScope.launch(dispatchers.io) {
            modelManager.loadGemma()
            refreshModelFiles()
        }
    }

    fun loadWhisper() {
        viewModelScope.launch(dispatchers.io) {
            modelManager.loadWhisper()
            refreshModelFiles()
        }
    }

    fun loadAll() {
        viewModelScope.launch(dispatchers.io) {
            modelManager.loadAll()
            refreshModelFiles()
        }
    }

    fun unloadAll() {
        viewModelScope.launch(dispatchers.io) {
            modelManager.unloadAll()
            refreshModelFiles()
        }
    }

    fun getDeviceRamMb(): Int {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        return (memInfo.totalMem / (1024L * 1024L)).toInt()
    }
}
