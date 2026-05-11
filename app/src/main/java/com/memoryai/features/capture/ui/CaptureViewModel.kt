package com.memoryai.features.capture.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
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
import com.memoryai.features.capture.CaptureUiState
import com.memoryai.core.ai.ModelDownloader
import com.memoryai.core.ai.NativeSpeechRecognizer
import com.memoryai.core.ai.SttStatus
import com.memoryai.features.capture.data.AudioRecorder
import com.memoryai.features.capture.data.RecordingOutputFileFactory
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Named
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class CaptureViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val audioRecorder: AudioRecorder,
    private val memoryRepository: MemoryRepository,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers,
    private val analysisEnqueuer: UnifiedAnalysisEnqueuer,
    private val recordingOutputFileFactory: RecordingOutputFileFactory,
    private val locationProvider: LocationProvider,
    private val userPreferences: UserPreferences,
    @param:Named("voice_capture_placeholder") private val voicePlaceholder: String,
    val nativeStt: NativeSpeechRecognizer,
    private val modelDownloader: ModelDownloader
) : ViewModel() {

    private val _uiState = MutableStateFlow<CaptureUiState>(CaptureUiState.Idle)
    val uiState: StateFlow<CaptureUiState> = _uiState.asStateFlow()

    val liveTranscript: StateFlow<String> = nativeStt.liveText

    val sttStatus: StateFlow<SttStatus> = nativeStt.sttStatus

    private val _modelsAvailable = MutableStateFlow(true)
    val modelsAvailable: StateFlow<Boolean> = _modelsAvailable.asStateFlow()

    private var tickJob: Job? = null
    private var outputFile: java.io.File? = null

    init {
        checkModelsAvailable()
    }

    private fun checkModelsAvailable() {
        viewModelScope.launch {
            val settings = userPreferences.settings.first()
            val mode = settings.aiProcessingMode
            if (mode == "cloud_first" || (mode == "balanced" && settings.cloudFallbackEnabled)) {
                _modelsAvailable.value = true
                return@launch
            }
            val whisper = ModelDownloader.WHISPER_MODELS.find { it.recommended }
                ?: ModelDownloader.WHISPER_MODELS.firstOrNull()
            val gemma = ModelDownloader.GEMMA_MODELS.find { it.recommended }
                ?: ModelDownloader.GEMMA_MODELS.firstOrNull()
            val whisperOk = whisper == null || modelDownloader.isModelDownloaded(whisper)
            val gemmaOk = gemma == null || modelDownloader.isModelDownloaded(gemma)
            _modelsAvailable.value = whisperOk && gemmaOk
        }
    }

    fun startRecording() {
        Log.d(TAG, "startRecording: requested")
        if (_uiState.value is CaptureUiState.Recording) {
            Log.d(TAG, "startRecording: ignored (already recording)")
            return
        }
        tickJob?.cancel()
        viewModelScope.launch(dispatchers.io) {
            val file = try {
                recordingOutputFileFactory.createRecordingFile()
            } catch (e: Exception) {
                Log.e(TAG, "startRecording: failed to create output file", e)
                withContext(dispatchers.main) {
                    _uiState.value = CaptureUiState.Error(e.message ?: "Failed to create file")
                }
                return@launch
            }
            outputFile = file
            try {
                audioRecorder.start(file)
            } catch (e: Exception) {
                Log.e(TAG, "startRecording: recorder start failed", e)
                withContext(dispatchers.main) {
                    _uiState.value = CaptureUiState.Error(e.message ?: "Recording failed")
                }
                return@launch
            }
            val startedAtMs = System.currentTimeMillis()
            Log.d(TAG, "startRecording: recording started path=${file.absolutePath}")
            withContext(dispatchers.main) {
                triggerRecordingHaptic(isStop = false)
                _uiState.value = CaptureUiState.Recording(0L, 0f)
                startTicker(startedAtMs)
            }
        }
    }

    private fun startTicker(startedAtMs: Long) {
        tickJob?.cancel()
        tickJob = viewModelScope.launch {
            var silenceAccumMs = 0L
            while (isActive) {
                delay(TICK_MS)
                val elapsed = System.currentTimeMillis() - startedAtMs
                if (elapsed >= MAX_DURATION_MS) {
                    Log.d(TAG, "startTicker: max duration reached, stopping")
                    stopRecording()
                    break
                }
                val amp = audioRecorder.getMaxAmplitude()
                val rms = (amp / MAX_AMPLITUDE_FLOAT).coerceIn(0f, 1f)
                silenceAccumMs = if (rms < SILENCE_AMPLITUDE_THRESHOLD) {
                    silenceAccumMs + TICK_MS
                } else {
                    0L
                }
                if (silenceAccumMs >= SILENCE_THRESHOLD_MS) {
                    Log.d(TAG, "startTicker: silence for ${SILENCE_THRESHOLD_MS}ms, auto-stopping")
                    stopRecording()
                    break
                }
                _uiState.update { prev ->
                    if (prev is CaptureUiState.Recording) {
                        CaptureUiState.Recording(durationMs = elapsed, amplitudeRms = rms)
                    } else {
                        prev
                    }
                }
            }
        }
    }

    fun stopRecording() {
        Log.d(TAG, "stopRecording: requested")
        triggerRecordingHaptic(isStop = true)
        viewModelScope.launch(dispatchers.io) {
            stopRecordingInternal()
        }
    }

    fun cancelRecording() {
        Log.d(TAG, "cancelRecording: requested")
        viewModelScope.launch(dispatchers.io) {
            tickJob?.cancel()
            tickJob = null
            try {
                audioRecorder.stop()
            } catch (_: Exception) {
            }
            outputFile?.delete()
            outputFile = null
            withContext(dispatchers.main) {
                _uiState.value = CaptureUiState.Idle
            }
        }
    }

    private suspend fun stopRecordingInternal() {
        Log.d(TAG, "stopRecordingInternal: stopping encoder")
        tickJob?.cancel()
        tickJob = null
        val recording = _uiState.value as? CaptureUiState.Recording
        val durationMs = recording?.durationMs ?: 0L
        val file = outputFile
        try {
            audioRecorder.stop()
        } catch (_: Exception) {
        }
        outputFile = null

        if (file == null) {
            Log.w(TAG, "stopRecordingInternal: no output file, returning to idle")
            withContext(dispatchers.main) {
                if (_uiState.value !is CaptureUiState.Error) {
                    _uiState.value = CaptureUiState.Idle
                }
            }
            return
        }

        Log.d(TAG, "stopRecordingInternal: saving memory durationMs=$durationMs")
        withContext(dispatchers.main) {
            _uiState.value = CaptureUiState.Saving
        }

        try {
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
                rawText = voicePlaceholder,
                audioPath = file.absolutePath,
                audioDurationMs = durationMs.toInt().coerceAtLeast(0),
                source = MemorySource.VOICE,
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
            Log.d(TAG, "stopRecordingInternal: saved memory id=$id")
            withContext(dispatchers.main) {
                _uiState.value = CaptureUiState.Saved
            }
        } catch (e: Exception) {
            Log.e(TAG, "stopRecordingInternal: save failed", e)
            withContext(dispatchers.main) {
                _uiState.value = CaptureUiState.Error(e.message ?: "Save failed")
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun triggerRecordingHaptic(isStop: Boolean) {
        val durationMs = if (isStop) 45L else 35L
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(VibratorManager::class.java) ?: return@runCatching
                manager.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return@runCatching
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val effect = runCatching {
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                }.getOrNull()
                if (effect != null) {
                    vibrator.vibrate(effect)
                } else {
                    vibrator.vibrate(durationMs)
                }
            } else {
                vibrator.vibrate(durationMs)
            }
        }.onFailure { e ->
            Log.w(TAG, "triggerRecordingHaptic: failed", e)
        }
    }

    override fun onCleared() {
        Log.d(TAG, "onCleared: stopping recorder if active")
        tickJob?.cancel()
        nativeStt.destroy()
        try {
            audioRecorder.stop()
        } catch (_: Exception) {
        }
        super.onCleared()
    }

    private companion object {
        private const val TAG = "CaptureViewModel"
        const val MAX_DURATION_MS = 10 * 60 * 1000L
        const val TICK_MS = 100L
        const val MAX_AMPLITUDE_FLOAT = 32767f
        const val SILENCE_THRESHOLD_MS = 5_000L
        const val SILENCE_AMPLITUDE_THRESHOLD = 0.02f
    }
}
