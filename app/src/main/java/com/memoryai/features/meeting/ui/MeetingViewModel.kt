package com.memoryai.features.meeting.ui

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.ai.NativeSpeechRecognizer
import com.memoryai.core.ai.TranscriptionLanguageNormalizer
import com.memoryai.core.ai.WhisperTranscriber
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.location.LocationProvider
import com.memoryai.core.database.dao.MeetingChunkDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.entity.MeetingChunkEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.MemoryType
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.network.MemoryAiApiService
import com.memoryai.core.network.TranscribeRequest
import com.memoryai.core.worker.UnifiedAnalysisEnqueuer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class MeetingUiState(
    val isRecording: Boolean = false,
    val elapsedSeconds: Int = 0,
    val chunkCount: Int = 0,
    /** Whisper transcripts for finished segments (updated as each chunk is transcribed). */
    val finalizedTranscriptSoFar: String = "",
    val isProcessing: Boolean = false,
    val resultMessage: String? = null
)

@HiltViewModel
class MeetingViewModel @Inject constructor(
    private val memoryDao: MemoryDao,
    private val meetingChunkDao: MeetingChunkDao,
    private val analysisEnqueuer: UnifiedAnalysisEnqueuer,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers,
    private val locationProvider: LocationProvider,
    private val userPreferences: UserPreferences,
    private val whisperTranscriber: WhisperTranscriber,
    private val transcriptionLanguageNormalizer: TranscriptionLanguageNormalizer,
    private val apiService: MemoryAiApiService,
    private val nativeStt: NativeSpeechRecognizer,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(MeetingUiState())
    val uiState: StateFlow<MeetingUiState> = _uiState.asStateFlow()

    val liveTranscript: StateFlow<String> = nativeStt.liveText

    private var timerJob: Job? = null
    private var chunkJob: Job? = null
    private var currentMeetingId: String? = null
    private val stopRequested = AtomicBoolean(false)

    private var mediaRecorder: MediaRecorder? = null
    private var currentChunkFile: File? = null
    private val chunkFiles = mutableListOf<File>()

    companion object {
        private const val TAG = "MeetingViewModel"
    }

    private fun startChunkRecording(meetingId: String, chunkIndex: Int): File {
        val dir = File(context.filesDir, "meetings")
        dir.mkdirs()
        val file = File(dir, "meeting_${meetingId}_chunk_${chunkIndex}.m4a")
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder.apply {
            setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setAudioSamplingRate(44_100)
            setOutputFile(file.absolutePath)
            prepare()
            start()
        }
        mediaRecorder = recorder
        currentChunkFile = file
        return file
    }

    fun startRecording() {
        val meetingId = uuidGenerator.generate()
        currentMeetingId = meetingId
        chunkFiles.clear()
        currentChunkFile = null
        stopRequested.set(false)
        _uiState.update {
            it.copy(
                isRecording = true,
                elapsedSeconds = 0,
                chunkCount = 0,
                finalizedTranscriptSoFar = "",
                resultMessage = null
            )
        }
        Log.d(TAG, "startRecording: meetingId=$meetingId")

        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                _uiState.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }

        chunkJob = viewModelScope.launch(dispatchers.io) {
            val now = System.currentTimeMillis()
            memoryDao.insert(
                MemoryEntity(
                    id = meetingId,
                    parentSessionId = null,
                    rawText = "Meeting in progress...",
                    processedText = null,
                    category = "general",
                    categoryConfidence = 0f,
                    secondaryCategory = null,
                    source = MemorySource.VOICE.jsonKey,
                    sourceApp = null, sourceUrl = null,
                    status = "recording",
                    intent = null, urgency = "none", sentiment = null,
                    hasActions = false,
                    audioPath = null,
                    audioDurationMs = 0,
                    photoPath = null, ocrText = null, embedding = null,
                    latitude = null, longitude = null, locationAccuracy = null, locationName = null,
                    memoryType = MemoryType.MEETING.jsonKey,
                    meetingSummary = "Recording...",
                    meetingSpeakers = null,
                    meetingDurationMin = 0,
                    processingMode = "quality",
                    aiModelUsed = null,
                    syncStatus = "local", cloudId = null,
                    createdAt = now, updatedAt = now,
                    processedAt = null,
                    processingStatus = ProcessingStatus.PENDING_AI.jsonKey,
                    deletedAt = null
                )
            )
            Log.d(TAG, "Inserted placeholder meeting memory for FK: $meetingId")
            val chunkIntervalSeconds = 30
            var chunkIndex = 0
            try {
                startChunkRecording(meetingId, chunkIndex)
                Log.d(TAG, "Started initial chunk recording #$chunkIndex")
                withContext(dispatchers.main) {
                    if (nativeStt.isAvailable) {
                        nativeStt.start()
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start initial chunk recording", e)
                return@launch
            }

            while (!stopRequested.get()) {
                delay(1_000L)
                val elapsed = _uiState.value.elapsedSeconds
                val chunkElapsed = elapsed - (chunkIndex * chunkIntervalSeconds)
                if (chunkElapsed < chunkIntervalSeconds) continue

                Log.d(TAG, "Chunk #$chunkIndex interval reached, rotating recorder")
                val completedFile = currentChunkFile
                try {
                    mediaRecorder?.stop()
                    mediaRecorder?.release()
                } catch (e: Exception) {
                    Log.w(TAG, "Error stopping recorder for chunk #$chunkIndex", e)
                }
                mediaRecorder = null

                chunkIndex++
                if (!stopRequested.get()) {
                    try {
                        startChunkRecording(meetingId, chunkIndex)
                    } catch (e: Exception) {
                        Log.e(TAG, "Failed to start chunk #$chunkIndex", e)
                        break
                    }
                }

                val completedChunkIndex = chunkIndex - 1
                var segmentAppend: String? = null
                if (completedFile != null && completedFile.exists()) {
                    withContext(NonCancellable) {
                        chunkFiles.add(completedFile)
                        Log.d(TAG, "Transcribing chunk #$completedChunkIndex...")
                        val (success, transcript) = transcribeChunk(completedFile.absolutePath)
                        Log.d(TAG, "Chunk #$completedChunkIndex transcription: ${transcript.take(80)}")

                        meetingChunkDao.insert(
                            MeetingChunkEntity(
                                id = uuidGenerator.generate(),
                                meetingId = meetingId,
                                chunkIndex = completedChunkIndex,
                                audioPath = completedFile.absolutePath,
                                durationMs = chunkIntervalSeconds * 1_000,
                                transcript = transcript.ifBlank { null },
                                speakersJson = null,
                                processingStatus = if (success) "done" else "failed",
                                processedAt = System.currentTimeMillis(),
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        segmentAppend = if (transcript.isBlank()) {
                            null
                        } else {
                            "[Segment ${completedChunkIndex + 1}] ${transcript.trim()}"
                        }
                    }
                }
                _uiState.update { s ->
                    val newFinalized = when {
                        segmentAppend == null -> s.finalizedTranscriptSoFar
                        s.finalizedTranscriptSoFar.isBlank() -> segmentAppend
                        else -> "${s.finalizedTranscriptSoFar}\n\n$segmentAppend"
                    }
                    s.copy(chunkCount = chunkIndex, finalizedTranscriptSoFar = newFinalized)
                }
            }
            Log.d(TAG, "Chunk loop exited, stopRequested=true")
        }
    }

    fun stopRecording() {
        Log.d(TAG, "stopRecording called")
        nativeStt.stop()
        stopRequested.set(true)
        timerJob?.cancel()
        timerJob = null

        val meetingId = currentMeetingId ?: return
        _uiState.update { it.copy(isRecording = false, isProcessing = true) }

        viewModelScope.launch(dispatchers.io) {
            chunkJob?.join()
            chunkJob = null
            Log.d(TAG, "Chunk loop finished, processing final chunk")

            val lastFile = currentChunkFile
            try {
                mediaRecorder?.stop()
                mediaRecorder?.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping final recorder", e)
            }
            mediaRecorder = null

            if (lastFile != null && lastFile.exists() && lastFile.length() > 0) {
                chunkFiles.add(lastFile)
                Log.d(TAG, "Transcribing final chunk (${lastFile.length()} bytes)...")
                val (success, transcript) = transcribeChunk(lastFile.absolutePath)
                Log.d(TAG, "Final chunk transcription: ${transcript.take(80)}")
                if (transcript.isNotBlank()) {
                    val chunkIndex = chunkFiles.size - 1
                    meetingChunkDao.insert(
                        MeetingChunkEntity(
                            id = uuidGenerator.generate(),
                            meetingId = meetingId,
                            chunkIndex = chunkIndex,
                            audioPath = lastFile.absolutePath,
                            durationMs = (_uiState.value.elapsedSeconds % 30) * 1_000,
                            transcript = transcript,
                            speakersJson = null,
                            processingStatus = if (success) "done" else "failed",
                            processedAt = System.currentTimeMillis(),
                            createdAt = System.currentTimeMillis()
                        )
                    )
                }
            }

            val now = System.currentTimeMillis()
            val chunks = meetingChunkDao.getByMeeting(meetingId)
            val totalDurationMin = _uiState.value.elapsedSeconds / 60
            Log.d(TAG, "Meeting finalized: ${chunks.size} chunks, ${totalDurationMin} min")

            val combinedTranscript = if (chunks.isEmpty()) {
                "Brief meeting — no full chunks captured."
            } else {
                chunks.joinToString("\n\n") { chunk ->
                    "[Segment ${chunk.chunkIndex + 1}] ${chunk.transcript.orEmpty()}"
                }
            }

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

            val meetingMemory = MemoryEntity(
                id = meetingId,
                parentSessionId = null,
                rawText = combinedTranscript,
                processedText = null,
                category = "general",
                categoryConfidence = 0f,
                secondaryCategory = null,
                source = MemorySource.VOICE.jsonKey,
                sourceApp = null,
                sourceUrl = null,
                status = "active",
                intent = null,
                urgency = "none",
                sentiment = null,
                hasActions = false,
                audioPath = null,
                audioDurationMs = _uiState.value.elapsedSeconds * 1_000,
                photoPath = null,
                ocrText = null,
                embedding = null,
                latitude = latitude,
                longitude = longitude,
                locationAccuracy = locationAccuracy,
                locationName = locationName,
                memoryType = MemoryType.MEETING.jsonKey,
                meetingSummary = "Meeting with ${chunks.size} segments, ${totalDurationMin} min",
                meetingSpeakers = """["Speaker A","Speaker B"]""",
                meetingDurationMin = totalDurationMin,
                processingMode = "quality",
                aiModelUsed = null,
                syncStatus = "local",
                cloudId = null,
                createdAt = now,
                updatedAt = now,
                processedAt = null,
                processingStatus = ProcessingStatus.PENDING_AI.jsonKey,
                deletedAt = null
            )
            memoryDao.update(meetingMemory)
            analysisEnqueuer.enqueueUnifiedAnalysis(meetingId)

            _uiState.update {
                it.copy(
                    isProcessing = false,
                    resultMessage = "Meeting saved — ${chunks.size} segments, ${totalDurationMin} min"
                )
            }
            currentMeetingId = null
        }
    }

    private suspend fun transcribeChunk(audioPath: String): Pair<Boolean, String> {
        val result = whisperTranscriber.transcribe(audioPath)
        if (result.success && result.text.isNotBlank()) {
            val normalized = transcriptionLanguageNormalizer.normalize(result.text, "meeting chunk")
            return true to normalized
        }

        val settings = userPreferences.settings.first()
        val canUseCloud = settings.aiProcessingMode != "local_only"
        if (!canUseCloud) return false to ""

        return try {
            val file = File(audioPath)
            if (!file.exists() || file.length() == 0L || file.length() > 20 * 1024 * 1024) {
                return false to ""
            }
            val base64 = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
            val response = apiService.transcribeAudio(TranscribeRequest(audio = base64, language = settings.preferredLanguage.take(2)))
            if (response.isSuccessful) {
                val text = response.body()?.transcription?.trim().orEmpty()
                if (text.isNotBlank()) {
                    Log.d(TAG, "Cloud transcription OK for chunk: ${text.take(80)}")
                    true to text
                } else false to ""
            } else {
                Log.w(TAG, "Cloud transcription HTTP ${response.code()}")
                false to ""
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud transcription failed: ${e.message}")
            false to ""
        }
    }

    fun clearResult() {
        _uiState.update { it.copy(resultMessage = null) }
    }

    override fun onCleared() {
        super.onCleared()
        nativeStt.stop()
        timerJob?.cancel()
        chunkJob?.cancel()
        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
    }
}
