package com.memoryai.core.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.memoryai.ai.contract.AiAnalysisEngine
import com.memoryai.ai.contract.AiInput
import com.memoryai.ai.contract.AnalyzedSegment
import com.memoryai.ai.contract.CloudAiAnalysisEngine
import com.memoryai.ai.contract.EntityExtraction
import com.memoryai.ai.contract.ResolvedDate
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.ai.TranscriptionLanguageNormalizer
import com.memoryai.core.ai.WhisperTranscriber
import com.memoryai.core.ai.policy.AiExecutionResult
import com.memoryai.core.ai.policy.AiExecutionRunner
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.AiProcessingLogDao
import com.memoryai.core.database.dao.CaptureSessionDao
import com.memoryai.core.database.dao.EntityDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.AiProcessingLogEntity
import com.memoryai.core.database.entity.CaptureSessionEntity
import com.memoryai.core.database.entity.EntityEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.MemoryPeopleEntity
import com.memoryai.core.database.entity.PersonEntity
import com.memoryai.core.database.entity.TimelineEventEntity
import com.memoryai.core.insights.DailyInsightEnqueuer
import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.CloudAudioStrategy
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemoryIntent
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.MemoryType
import com.memoryai.core.model.ProcessingStatus
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.notification.NotificationHelper
import com.memoryai.core.system.AppStateMonitor
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalTime
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

@HiltWorker
class UnifiedAnalysisWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted workerParams: WorkerParameters,
    private val memoryDao: MemoryDao,
    private val actionItemDao: ActionItemDao,
    private val entityDao: EntityDao,
    private val personDao: PersonDao,
    private val timelineEventDao: TimelineEventDao,
    private val captureSessionDao: CaptureSessionDao,
    private val aiAnalysisEngine: AiAnalysisEngine,
    private val aiProcessingLogDao: AiProcessingLogDao,
    private val whisperTranscriber: WhisperTranscriber,
    private val modelManager: ModelManager,
    private val transcriptionLanguageNormalizer: TranscriptionLanguageNormalizer,
    private val uuidGenerator: UuidGenerator,
    private val notificationHelper: NotificationHelper,
    private val userPreferences: UserPreferences,
    private val aiExecutionRunner: AiExecutionRunner,
    private val appStateMonitor: AppStateMonitor,
    private val apiService: com.memoryai.core.network.MemoryAiApiService,
    private val cloudAiAnalysisEngine: CloudAiAnalysisEngine,
    private val dailyInsightEnqueuer: DailyInsightEnqueuer,
) : CoroutineWorker(context, workerParams) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return createForegroundInfo("AI processing...")
    }

    private fun createForegroundInfo(stage: String): ForegroundInfo {
        val notification = notificationHelper.buildForegroundNotification(stage)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NotificationHelper.FOREGROUND_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NotificationHelper.FOREGROUND_NOTIFICATION_ID, notification)
        }
    }

    override suspend fun doWork(): Result {
        val memoryId = inputData.getString(KEY_MEMORY_ID) ?: return Result.failure()
        Log.d(TAG, "Starting analysis for memory=$memoryId (attempt=${runAttemptCount})")

        try {
            setForeground(createForegroundInfo("Starting AI analysis..."))
        } catch (e: Exception) {
            Log.w(TAG, "Could not set foreground info", e)
        }

        val memoryEntity = memoryDao.getById(memoryId) ?: run {
            Log.w(TAG, "Memory $memoryId not found in DB")
            return Result.failure()
        }

        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_AI.jsonKey)

        return try {
            val isoNow = DateTimeFormatter.ISO_INSTANT.format(Instant.now())

            val isVoiceNote = memoryEntity.source == MemorySource.VOICE.jsonKey
                && !memoryEntity.audioPath.isNullOrBlank()
            val isPlaceholderText = memoryEntity.rawText.isNullOrBlank()
                || VOICE_PLACEHOLDERS.any { memoryEntity.rawText.equals(it, ignoreCase = true) }

            Log.d(TAG, "Memory state: source=${memoryEntity.source}, audioPath=${memoryEntity.audioPath}, " +
                "rawText=${memoryEntity.rawText?.take(80)}, processedText=${memoryEntity.processedText?.take(40)}, " +
                "isVoice=$isVoiceNote, isPlaceholder=$isPlaceholderText")

            val isPhotoMemory = !memoryEntity.photoPath.isNullOrBlank()
            val isPhotoPlaceholder = isPhotoMemory && (memoryEntity.rawText.isNullOrBlank()
                || PHOTO_PLACEHOLDERS.any { memoryEntity.rawText.equals(it, ignoreCase = true) })

            var ocrText: String? = null
            if (isPhotoPlaceholder) {
                Log.d(TAG, "Photo memory detected, attempting OCR for memory=$memoryId")
                ocrText = runOcr(memoryEntity.photoPath!!)
                if (!ocrText.isNullOrBlank()) {
                    memoryDao.updateRawText(memoryId, ocrText)
                    Log.d(TAG, "OCR OK (${ocrText.length} chars): ${ocrText.take(120)}")
                } else {
                    Log.d(TAG, "OCR produced no text")
                }
            }

            val settings = userPreferences.settings.first()
            val userMode = AiProcessingMode.fromKey(settings.aiProcessingMode)
            val canUseCloud = userMode == AiProcessingMode.CLOUD_FIRST
                || (userMode == AiProcessingMode.BALANCED && settings.cloudFallbackEnabled)

            var transcribedText: String? = null
            var prebuiltCloudAudioSuccess: AiExecutionResult.Success? = null

            if (isVoiceNote && isPlaceholderText) {
                updateStage("AI Enhancing audio to text...")

                if (canUseCloud && !memoryEntity.audioPath.isNullOrBlank()) {
                    val directAudio = tryCloudDirectAudioAnalysis(
                        memoryId = memoryId,
                        audioPath = memoryEntity.audioPath!!,
                        preferredLanguage = transcriptionLanguageNormalizer.preferredAudioLanguageTag(),
                        dateIso = isoNow,
                        audioStrategy = settings.cloudAudioStrategy,
                    )
                    if (directAudio != null) {
                        prebuiltCloudAudioSuccess = directAudio.success
                        transcribedText = directAudio.normalizedTranscription
                        Log.i(TAG, "Cloud direct audio analysis succeeded; skipping local transcription chain")
                    }
                }

                if (prebuiltCloudAudioSuccess == null) {
                    if (!modelManager.isWhisperReady) {
                        Log.d(TAG, "Whisper not ready, attempting to load within worker...")
                        if (modelManager.whisperModelExists()) {
                            modelManager.loadWhisper()
                        } else if (!canUseCloud) {
                            Log.e(TAG, "Whisper model file not found, cannot transcribe, no cloud fallback")
                            memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.FAILED.jsonKey)
                            return Result.failure()
                        } else {
                            Log.w(TAG, "Whisper not available, proceeding with cloud analysis (voice text may be limited)")
                        }
                    }

                    if (modelManager.isWhisperReady) {
                        Log.d(TAG, "Transcribing audio for memory=$memoryId")
                        val result = whisperTranscriber.transcribe(memoryEntity.audioPath!!)
                        if (result.success && result.text.isNotBlank()) {
                            transcribedText = transcriptionLanguageNormalizer.normalize(
                                transcript = result.text,
                                source = "voice note"
                            )
                            memoryDao.updateRawText(memoryId, transcribedText!!)
                            Log.d(TAG, "Transcription OK (${result.durationMs}ms, ${transcribedText!!.length} chars): ${transcribedText!!.take(120)}")
                        } else {
                            Log.w(TAG, "Transcription failed: ${result.errorMessage}")
                            if (!canUseCloud) {
                                memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.FAILED.jsonKey)
                                return Result.retry()
                            }
                        }
                    } else if (canUseCloud) {
                        Log.i(TAG, "Whisper not available, trying cloud transcription...")
                        transcribedText = tryCloudTranscription(memoryEntity.audioPath!!, settings.preferredLanguage)
                        if (transcribedText != null) {
                            memoryDao.updateRawText(memoryId, transcribedText!!)
                            Log.d(TAG, "Cloud transcription OK (${transcribedText!!.length} chars): ${transcribedText!!.take(120)}")
                        } else {
                            Log.w(TAG, "Cloud transcription also failed, proceeding with available text")
                        }
                    } else {
                        Log.e(TAG, "Whisper not ready and no cloud fallback")
                        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.FAILED.jsonKey)
                        return Result.retry()
                    }
                }
            }

            updateStage("AI processing...")

            val textForAi = transcribedText
                ?: ocrText?.takeIf { it.isNotBlank() }
                ?: memoryEntity.rawText?.takeIf { raw ->
                    raw.isNotBlank()
                        && !VOICE_PLACEHOLDERS.any { raw.equals(it, ignoreCase = true) }
                        && !PHOTO_PLACEHOLDERS.any { raw.equals(it, ignoreCase = true) }
                }
                ?: memoryEntity.processedText?.takeIf { it.isNotBlank() }
            Log.d(TAG, "textForAi source: ${when {
                prebuiltCloudAudioSuccess != null -> "cloud_direct_audio"
                transcribedText != null -> "whisper"
                ocrText != null -> "ocr"
                memoryEntity.rawText?.isNotBlank() == true -> "rawText"
                else -> "processedText"
            }}, text=${textForAi?.take(100)}")
            val input = AiInput.Memory(
                text = textForAi,
                audioPath = memoryEntity.audioPath,
                memoryId = memoryId,
                currentDateIso = isoNow,
                knownPeople = emptyList(),
                preferredLanguage = transcriptionLanguageNormalizer.preferredPromptLanguageName(),
                source = memoryEntity.source?.let { MemorySource.fromJson(it) },
            )

            val memCategory = preCategorize(memoryEntity)
            val execCtx = appStateMonitor.buildContext(
                userMode = userMode,
                isGemmaReady = modelManager.isGemmaReady,
                isWhisperReady = modelManager.isWhisperReady,
                isCloudEnabled = settings.cloudFallbackEnabled,
                memoryCategory = memCategory,
                taskType = AiTaskType.CATEGORIZATION,
                textLength = textForAi?.length ?: 0,
                isUserWaiting = false,
            )

            memoryDao.updateProcessingStatus(
                memoryId,
                if (execCtx.networkState != com.memoryai.core.system.NetworkState.OFFLINE
                    && settings.cloudFallbackEnabled)
                    ProcessingStatus.PROCESSING_CLOUD.jsonKey
                else
                    ProcessingStatus.PROCESSING_LOCAL.jsonKey
            )

            val inferenceStart = System.currentTimeMillis()
            val execResult: AiExecutionResult = prebuiltCloudAudioSuccess ?: run {
                if (!modelManager.isGemmaReady && modelManager.gemmaModelExists()) {
                    Log.d(TAG, "Gemma not ready, attempting to load within worker...")
                    modelManager.loadGemma()
                }
                aiExecutionRunner.execute(input, execCtx)
            }
            val inferenceMs = prebuiltCloudAudioSuccess?.latencyMs
                ?: (System.currentTimeMillis() - inferenceStart).toInt()

            when (execResult) {
                is AiExecutionResult.Deferred -> {
                    Log.w(TAG, "Execution deferred: ${execResult.reason}")
                    memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_RETRY.jsonKey)
                    return Result.retry()
                }
                is AiExecutionResult.NeedsConsent -> {
                    Log.i(TAG, "Needs user consent: ${execResult.reason}")
                    memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_CLOUD_CONSENT.jsonKey)
                    return Result.success()
                }
                is AiExecutionResult.Failed -> {
                    Log.e(TAG, "Execution failed: ${execResult.reason} / ${execResult.error}")
                    memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_RETRY.jsonKey)
                    return Result.retry()
                }
                is AiExecutionResult.Success -> {
                    Log.i(TAG, "Execution OK: provider=${execResult.provider}, target=${execResult.target}, latency=${execResult.latencyMs}ms")
                }
            }
            val successResult = execResult as AiExecutionResult.Success
            val result = successResult.result
            val primary = result.segments.firstOrNull()
            val now = System.currentTimeMillis()

            updateStage("Saving results...")

            val processedText = result.transcription?.takeIf { it.isNotBlank() }
                ?: result.summary.takeIf { it.isNotBlank() }
                ?: memoryEntity.rawText

            actionItemDao.deleteByMemoryId(memoryId)
            entityDao.deleteByMemoryId(memoryId)
            timelineEventDao.deleteByMemoryId(memoryId)

            val hasActions = result.segments.any { it.actions.isNotEmpty() }

            val multiTopic = !result.isSingleTopic && result.segments.size > 1
            val storageTargets: List<Pair<String, AnalyzedSegment>> = if (multiTopic) {
                val sessionId = uuidGenerator.generate()
                val session = CaptureSessionEntity(
                    id = sessionId,
                    mode = "multi_topic",
                    audioPath = memoryEntity.audioPath,
                    durationMs = memoryEntity.audioDurationMs,
                    memoryCount = result.segments.size + 1,
                    rootMemoryId = memoryId,
                    createdAt = now
                )
                captureSessionDao.insert(session)

                val parentUpdated = memoryEntity.copy(
                    processedText = processedText,
                    title = result.title,
                    category = primary?.category?.jsonKey ?: memoryEntity.category,
                    categoryConfidence = primary?.categoryConfidence ?: memoryEntity.categoryConfidence,
                    secondaryCategory = primary?.secondaryCategory?.jsonKey ?: memoryEntity.secondaryCategory,
                    intent = primary?.let { MemoryIntent.fromJson(it.intent).jsonKey } ?: memoryEntity.intent,
                    urgency = primary?.urgency?.jsonKey ?: memoryEntity.urgency,
                    sentiment = primary?.sentiment?.jsonKey ?: memoryEntity.sentiment,
                    hasActions = hasActions,
                    processingStatus = ProcessingStatus.DONE.jsonKey,
                    updatedAt = now,
                    processedAt = now
                )
                memoryDao.update(parentUpdated)

                result.segments.mapIndexed { index, segment ->
                    val childId = uuidGenerator.generate()
                    val child = MemoryEntity(
                        id = childId,
                        parentSessionId = sessionId,
                        rawText = segment.text,
                        processedText = segment.text,
                        title = segment.title,
                        category = segment.category.jsonKey,
                        categoryConfidence = segment.categoryConfidence,
                        secondaryCategory = segment.secondaryCategory?.jsonKey,
                        source = memoryEntity.source,
                        sourceApp = memoryEntity.sourceApp,
                        sourceUrl = memoryEntity.sourceUrl,
                        status = memoryEntity.status,
                        intent = MemoryIntent.fromJson(segment.intent).jsonKey,
                        urgency = segment.urgency.jsonKey,
                        sentiment = segment.sentiment.jsonKey,
                        hasActions = segment.actions.isNotEmpty(),
                        audioPath = null,
                        audioDurationMs = null,
                        photoPath = memoryEntity.photoPath,
                        ocrText = null,
                        embedding = null,
                        latitude = memoryEntity.latitude,
                        longitude = memoryEntity.longitude,
                        locationAccuracy = memoryEntity.locationAccuracy,
                        locationName = memoryEntity.locationName,
                        memoryType = MemoryType.SEGMENT.jsonKey,
                        meetingSummary = null,
                        meetingSpeakers = null,
                        meetingDurationMin = null,
                        processingMode = memoryEntity.processingMode,
                        aiModelUsed = memoryEntity.aiModelUsed,
                        syncStatus = memoryEntity.syncStatus,
                        cloudId = memoryEntity.cloudId,
                        createdAt = now + index,
                        updatedAt = now,
                        processedAt = now,
                        processingStatus = ProcessingStatus.DONE.jsonKey,
                        deletedAt = null
                    )
                    memoryDao.insert(child)
                    childId to segment
                }
            } else {
                val updated = memoryEntity.copy(
                    processedText = processedText,
                    title = primary?.title?.takeIf { it.isNotBlank() } ?: result.title,
                    category = primary?.category?.jsonKey ?: memoryEntity.category,
                    categoryConfidence = primary?.categoryConfidence ?: memoryEntity.categoryConfidence,
                    secondaryCategory = primary?.secondaryCategory?.jsonKey ?: memoryEntity.secondaryCategory,
                    intent = primary?.let { MemoryIntent.fromJson(it.intent).jsonKey } ?: memoryEntity.intent,
                    urgency = primary?.urgency?.jsonKey ?: memoryEntity.urgency,
                    sentiment = primary?.sentiment?.jsonKey ?: memoryEntity.sentiment,
                    hasActions = hasActions,
                    processingStatus = ProcessingStatus.DONE.jsonKey,
                    updatedAt = now,
                    processedAt = now
                )
                memoryDao.update(updated)
                listOfNotNull(primary?.let { memoryId to it })
            }

            for ((targetMemoryId, segment) in storageTargets) {
                actionItemDao.deleteByMemoryId(targetMemoryId)
                entityDao.deleteByMemoryId(targetMemoryId)
                timelineEventDao.deleteByMemoryId(targetMemoryId)
            }

            for ((targetMemoryId, segment) in storageTargets) {
                for (action in segment.actions) {
                    actionItemDao.insert(
                        ActionItemEntity(
                            id = uuidGenerator.generate(),
                            memoryId = targetMemoryId,
                            text = action.text,
                            status = action.status.jsonKey,
                            waitingOn = action.assignee,
                            dueDate = parseDueDateMillis(action.dueDate),
                            completedAt = null,
                            createdAt = now,
                            updatedAt = now
                        )
                    )
                }
                for (ext in segment.entities) {
                    entityDao.insert(
                        EntityEntity(
                            id = uuidGenerator.generate(),
                            memoryId = targetMemoryId,
                            type = ext.type.jsonKey,
                            value = ext.value,
                            normalized = ext.normalized,
                            startPos = null,
                            endPos = null,
                            confidence = ext.confidence,
                            createdAt = now
                        )
                    )
                    if (ext.type == EntityType.PERSON) {
                        linkPersonToMemory(ext, targetMemoryId, now)
                    }
                }
                for (date in segment.dates) {
                    insertTimelineEvent(targetMemoryId, segment, date, now)
                }
            }

            val loggingEnabled = settings.aiInteractionLoggingEnabled
            val requestJsonStr = if (loggingEnabled) {
                try {
                    com.google.gson.Gson().toJson(mapOf(
                        "text" to textForAi?.take(5000),
                        "language" to settings.preferredLanguage,
                        "date" to isoNow.take(10),
                        "taskType" to execCtx.taskType.key,
                        "mode" to execCtx.userMode.key
                    ))
                } catch (_: Exception) { null }
            } else null
            val responseJsonStr = if (loggingEnabled) {
                try {
                    com.google.gson.Gson().toJson(mapOf(
                        "summary" to result.summary,
                        "title" to result.title,
                        "category" to primary?.category?.jsonKey,
                        "segments" to result.segments.size,
                        "actions" to result.segments.sumOf { it.actions.size },
                        "entities" to result.segments.sumOf { it.entities.size },
                        "dates" to result.segments.sumOf { it.dates.size }
                    ))
                } catch (_: Exception) { null }
            } else null
            aiProcessingLogDao.insert(
                AiProcessingLogEntity(
                    id = uuidGenerator.generate(),
                    memoryId = memoryId,
                    modelUsed = successResult.provider,
                    promptType = "unified_analysis",
                    inferenceMs = inferenceMs,
                    success = true,
                    createdAt = now,
                    executionTarget = successResult.target,
                    routingReason = successResult.reason,
                    providerName = successResult.provider,
                    fallbackCount = successResult.fallbackCount,
                    wasBackground = execCtx.appState == com.memoryai.core.system.AppLifecycleState.BACKGROUND,
                    batteryState = execCtx.batteryState.name,
                    networkState = execCtx.networkState.name,
                    taskType = execCtx.taskType.key,
                    userMode = execCtx.userMode.key,
                    inputText = if (loggingEnabled) textForAi?.take(5000) else null,
                    outputText = if (loggingEnabled) result.summary.take(5000) else null,
                    requestJson = requestJsonStr,
                    responseJson = responseJsonStr,
                )
            )

            notificationHelper.showProcessingComplete(
                memoryId = memoryId,
                text = (primary?.title?.takeIf { it.isNotBlank() } ?: result.title).take(100)
            )
            dailyInsightEnqueuer.refreshIfNeeded()

            Log.d(TAG, "Analysis complete for memory=$memoryId, provider=${successResult.provider}, target=${successResult.target}, status=DONE, inference=${inferenceMs}ms")
            Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Analysis failed for memory=$memoryId", e)

            withContext(NonCancellable) {
                aiProcessingLogDao.insert(
                    AiProcessingLogEntity(
                        id = uuidGenerator.generate(),
                        memoryId = memoryId,
                        modelUsed = "unknown",
                        promptType = "unified_analysis",
                        inferenceMs = 0,
                        success = false,
                        errorMessage = e.message?.take(500),
                        createdAt = System.currentTimeMillis()
                    )
                )
                memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.FAILED.jsonKey)
            }
            Result.retry()
        }
    }

    private fun updateStage(stage: String) {
        Log.d(TAG, "Stage: $stage")
        notificationHelper.updateForegroundNotification(
            NotificationHelper.FOREGROUND_NOTIFICATION_ID,
            stage
        )
    }

    private suspend fun linkPersonToMemory(
        ext: EntityExtraction,
        targetMemoryId: String,
        now: Long
    ) {
        val displayName = ext.value.trim().ifBlank { ext.normalized?.trim().orEmpty() }
        if (displayName.isEmpty()) return
        val lookupName = ext.normalized?.trim()?.takeIf { it.isNotBlank() } ?: displayName
        val existing = personDao.getByName(lookupName)
            ?: personDao.getByName(displayName)
        val personId = existing?.id ?: uuidGenerator.generate()
        if (existing == null) {
            personDao.insert(
                PersonEntity(
                    id = personId,
                    name = displayName,
                    aliases = null,
                    relationship = ext.relationship,
                    photoUri = null,
                    notes = null,
                    memoryCount = 0,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
        if (personDao.countMemoryPeopleLink(targetMemoryId, personId) == 0) {
            personDao.insertMemoryPeople(
                MemoryPeopleEntity(
                    memoryId = targetMemoryId,
                    personId = personId,
                    role = ext.relationship
                )
            )
            personDao.incrementMemoryCount(personId, now)
        }
    }

    private suspend fun insertTimelineEvent(
        targetMemoryId: String,
        segment: AnalyzedSegment,
        date: ResolvedDate,
        now: Long
    ) {
        val eventMillis = parseDateTimeMillis(date.resolvedDate, date.resolvedTime) ?: return
        val isAllDay = date.isAllDay || date.resolvedTime.isNullOrBlank()
        val zone = ZoneId.systemDefault()

        val displayDate = try {
            val zoned = Instant.ofEpochMilli(eventMillis).atZone(zone)
            if (isAllDay) {
                zoned.toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
            } else {
                zoned.format(DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm"))
            }
        } catch (_: Exception) { date.originalText }

        val title = buildString {
            append(displayDate)
            append(" - ")
            append(segment.title.take(60))
        }
        timelineEventDao.insert(
            TimelineEventEntity(
                id = uuidGenerator.generate(),
                memoryId = targetMemoryId,
                title = title.take(200),
                eventDate = eventMillis,
                eventEndDate = null,
                isAllDay = isAllDay,
                reminderOffset = if (date.reminderSuggested) DEFAULT_REMINDER_OFFSET_MIN else null,
                reminderSent = false,
                status = "upcoming",
                createdAt = now
            )
        )
    }

    private suspend fun runOcr(photoPath: String): String? {
        return try {
            val file = java.io.File(photoPath)
            if (!file.exists()) return null
            val inputImage = com.google.mlkit.vision.common.InputImage.fromFilePath(
                applicationContext, android.net.Uri.fromFile(file)
            )
            val recognizer = com.google.mlkit.vision.text.TextRecognition.getClient(
                com.google.mlkit.vision.text.latin.TextRecognizerOptions.DEFAULT_OPTIONS
            )
            val result = suspendCancellableCoroutine<com.google.mlkit.vision.text.Text?> { cont ->
                recognizer.process(inputImage)
                    .addOnSuccessListener { visionText ->
                        cont.resume(visionText)
                    }
                    .addOnFailureListener { _ ->
                        cont.resume(null)
                    }
            }
            recognizer.close()
            result?.text?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            Log.w(TAG, "OCR failed for $photoPath", e)
            null
        }
    }

    private fun preCategorize(entity: MemoryEntity): MemoryCategory? {
        return entity.category?.let { catJson ->
            MemoryCategory.entries.find { it.jsonKey == catJson }
        }
    }

    private suspend fun tryCloudTranscription(audioPath: String, language: String): String? {
        return try {
            val file = java.io.File(audioPath)
            if (!file.exists() || file.length() == 0L) return null
            if (file.length() > 20 * 1024 * 1024) {
                Log.w(TAG, "Audio file too large for cloud transcription: ${file.length()} bytes")
                return null
            }
            val base64Audio = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
            val request = com.memoryai.core.network.TranscribeRequest(
                audio = base64Audio,
                language = language.take(2)
            )
            val response = apiService.transcribeAudio(request)
            if (response.isSuccessful) {
                val text = response.body()?.transcription?.trim()
                if (!text.isNullOrBlank()) text else null
            } else {
                Log.w(TAG, "Cloud transcription HTTP ${response.code()}: ${response.errorBody()?.string()?.take(200)}")
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud transcription failed: ${e.message}")
            null
        }
    }

    private suspend fun tryCloudDirectAudioAnalysis(
        memoryId: String,
        audioPath: String,
        preferredLanguage: String?,
        dateIso: String,
        audioStrategy: String,
    ): DirectAudioOutcome? = withContext(Dispatchers.IO) {
        try {
            val file = java.io.File(audioPath)
            if (!file.exists() || file.length() == 0L) {
                Log.w(TAG, "Cloud direct audio: file missing or empty")
                return@withContext null
            }
            if (file.length() > 20 * 1024 * 1024) {
                Log.w(TAG, "Audio file too large for cloud analyze-audio: ${file.length()} bytes")
                return@withContext null
            }
            val base64Audio = android.util.Base64.encodeToString(file.readBytes(), android.util.Base64.NO_WRAP)
            val startMs = System.currentTimeMillis()
            val (transcription, analysis) = cloudAiAnalysisEngine.analyzeWithAudio(
                audioBase64 = base64Audio,
                mimeType = "audio/mp4",
                language = preferredLanguage,
                date = dateIso.take(10),
                strategy = CloudAudioStrategy.normalize(audioStrategy),
            )
            val normalized = transcriptionLanguageNormalizer.normalize(
                transcript = transcription,
                source = "voice note",
            )
            memoryDao.updateRawText(memoryId, normalized)
            val latencyMs = (System.currentTimeMillis() - startMs).toInt()
            val success = AiExecutionResult.Success(
                result = analysis,
                provider = analysis.cloudProvider ?: "cloud-audio",
                target = "cloud",
                reason = "direct_audio_analysis",
                latencyMs = latencyMs,
                fallbackCount = 0,
            )
            DirectAudioOutcome(success, normalized)
        } catch (e: Exception) {
            Log.w(TAG, "Cloud direct audio analysis failed: ${e.message}", e)
            null
        }
    }

    private data class DirectAudioOutcome(
        val success: AiExecutionResult.Success,
        val normalizedTranscription: String,
    )

    companion object {
        private const val TAG = "UnifiedAnalysisWorker"
        const val KEY_MEMORY_ID = "memory_id"
        const val WORK_TAG = "unified_analysis"
        private const val DEFAULT_REMINDER_OFFSET_MIN = 15
        private val VOICE_PLACEHOLDERS = listOf("Voice note", "Voice memo", "")
        private val PHOTO_PLACEHOLDERS = listOf("Photo memory captured", "Photo memory", "")
    }
}

private fun parseDueDateMillis(raw: String?): Long? = parseDateTimeMillis(raw, null)

private fun parseDateTimeMillis(dateStr: String?, timeStr: String?): Long? {
    if (dateStr.isNullOrBlank()) return null
    return try {
        Instant.parse(dateStr).toEpochMilli()
    } catch (_: DateTimeParseException) {
        try {
            val localDate = LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE)
            val localTime = if (!timeStr.isNullOrBlank()) {
                try { LocalTime.parse(timeStr) } catch (_: Exception) { LocalTime.MIDNIGHT }
            } else {
                LocalTime.MIDNIGHT
            }
            localDate.atTime(localTime)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
