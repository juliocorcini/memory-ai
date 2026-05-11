package com.memoryai.features.onboarding.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.memoryai.core.ai.DownloadableModel
import com.memoryai.core.ai.ModelDownloader
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.ai.ModelType
import com.memoryai.core.worker.DownloadModelsWorker
import com.memoryai.core.worker.DownloadWorkManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class AiSetupUiState(
    val gemmaModel: DownloadableModel? = null,
    val whisperModel: DownloadableModel? = null,
    val gemmaProgress: Int = 0,
    val whisperProgress: Int = 0,
    val gemmaStage: String = "",
    val whisperStage: String = "",
    val isGemmaDownloaded: Boolean = false,
    val isWhisperDownloaded: Boolean = false,
    val isGemmaDownloading: Boolean = false,
    val isWhisperDownloading: Boolean = false,
    val totalProgress: Float = 0f,
    val isOnWifi: Boolean = true,
    val isComplete: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class AiSetupViewModel @Inject constructor(
    private val modelDownloader: ModelDownloader,
    private val modelManager: ModelManager,
    private val downloadWorkManager: DownloadWorkManager,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiSetupUiState())
    val uiState: StateFlow<AiSetupUiState> = _uiState.asStateFlow()

    init {
        selectRecommendedModels()
        checkNetworkAndDownloadState()
    }

    private fun selectRecommendedModels() {
        val gemma = ModelDownloader.GEMMA_MODELS.find { it.recommended }
            ?: ModelDownloader.GEMMA_MODELS.firstOrNull()
        val whisper = ModelDownloader.WHISPER_MODELS.find { it.recommended }
            ?: ModelDownloader.WHISPER_MODELS.firstOrNull()

        _uiState.update {
            it.copy(
                gemmaModel = gemma,
                whisperModel = whisper,
                isGemmaDownloaded = gemma?.let { m -> modelDownloader.isModelDownloaded(m) } == true,
                isWhisperDownloaded = whisper?.let { m -> modelDownloader.isModelDownloaded(m) } == true
            )
        }
        updateTotalProgress()
    }

    private fun checkNetworkAndDownloadState() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork
        val caps = cm.getNetworkCapabilities(net)
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        _uiState.update { it.copy(isOnWifi = isWifi) }

        val state = _uiState.value
        if (state.gemmaModel != null && !state.isGemmaDownloaded) {
            observeExistingWork(state.gemmaModel.id)
        }
        if (state.whisperModel != null && !state.isWhisperDownloaded) {
            observeExistingWork(state.whisperModel.id)
        }
    }

    private fun observeExistingWork(modelId: String) {
        if (downloadWorkManager.isDownloadRunning(modelId)) {
            if (modelId.contains("gemma", ignoreCase = true)) {
                _uiState.update { it.copy(isGemmaDownloading = true, gemmaStage = "Resuming...") }
            } else {
                _uiState.update { it.copy(isWhisperDownloading = true, whisperStage = "Resuming...") }
            }
            observeWorkProgress(modelId)
        }
    }

    fun startDownload() {
        val state = _uiState.value
        if (state.gemmaModel != null && !state.isGemmaDownloaded && !state.isGemmaDownloading) {
            _uiState.update { it.copy(isGemmaDownloading = true, gemmaStage = "Starting...") }
            downloadWorkManager.enqueueDownload(state.gemmaModel.id)
            observeWorkProgress(state.gemmaModel.id)
        }
        if (state.whisperModel != null && !state.isWhisperDownloaded && !state.isWhisperDownloading) {
            _uiState.update { it.copy(isWhisperDownloading = true, whisperStage = "Starting...") }
            downloadWorkManager.enqueueDownload(state.whisperModel.id)
            observeWorkProgress(state.whisperModel.id)
        }
    }

    private fun observeWorkProgress(modelId: String) {
        val liveData = downloadWorkManager.observeDownload(modelId)
        viewModelScope.launch {
            liveData.observeForever { infos ->
                val info = infos.firstOrNull() ?: return@observeForever
                val percent = info.progress.getInt(DownloadModelsWorker.KEY_PROGRESS_PERCENT, 0)
                val stage = info.progress.getString(DownloadModelsWorker.KEY_PROGRESS_STAGE) ?: ""
                val isGemma = modelId.contains("gemma", ignoreCase = true)

                when (info.state) {
                    WorkInfo.State.RUNNING -> {
                        if (isGemma) {
                            _uiState.update { it.copy(gemmaProgress = percent, gemmaStage = stage) }
                        } else {
                            _uiState.update { it.copy(whisperProgress = percent, whisperStage = stage) }
                        }
                    }
                    WorkInfo.State.SUCCEEDED -> {
                        if (isGemma) {
                            _uiState.update {
                                it.copy(isGemmaDownloaded = true, isGemmaDownloading = false, gemmaProgress = 100, gemmaStage = "Complete")
                            }
                        } else {
                            _uiState.update {
                                it.copy(isWhisperDownloaded = true, isWhisperDownloading = false, whisperProgress = 100, whisperStage = "Complete")
                            }
                        }
                        checkAllComplete()
                    }
                    WorkInfo.State.FAILED -> {
                        val errMsg = "Download failed. Tap to retry."
                        if (isGemma) {
                            _uiState.update { it.copy(isGemmaDownloading = false, error = errMsg) }
                        } else {
                            _uiState.update { it.copy(isWhisperDownloading = false, error = errMsg) }
                        }
                    }
                    else -> { }
                }
                updateTotalProgress()
            }
        }
    }

    private fun updateTotalProgress() {
        val state = _uiState.value
        val gemmaWeight = 0.7f
        val whisperWeight = 0.3f
        val gemmaFrac = if (state.isGemmaDownloaded) 1f else state.gemmaProgress / 100f
        val whisperFrac = if (state.isWhisperDownloaded) 1f else state.whisperProgress / 100f
        val total = gemmaFrac * gemmaWeight + whisperFrac * whisperWeight
        _uiState.update { it.copy(totalProgress = total) }
    }

    private fun checkAllComplete() {
        val state = _uiState.value
        if (state.isGemmaDownloaded && state.isWhisperDownloaded) {
            _uiState.update { it.copy(isComplete = true) }
            viewModelScope.launch {
                try {
                    modelManager.loadAll()
                    Log.d(TAG, "Models loaded after download")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load models post-download", e)
                }
            }
        }
    }

    fun areModelsReady(): Boolean {
        val gemma = _uiState.value.gemmaModel
        val whisper = _uiState.value.whisperModel
        val gemmaOk = gemma == null || modelDownloader.isModelDownloaded(gemma)
        val whisperOk = whisper == null || modelDownloader.isModelDownloaded(whisper)
        return gemmaOk && whisperOk
    }

    companion object {
        private const val TAG = "AiSetupViewModel"
    }
}
