package com.memoryai.ai.contract

import android.util.Log
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemoryIntent
import com.memoryai.core.model.Sentiment
import com.memoryai.core.model.Urgency
import com.memoryai.core.network.AnalyzeAudioRequest
import com.memoryai.core.network.AnalyzeMemoryRequest
import com.memoryai.core.network.AnalyzeMemoryResponse
import com.memoryai.core.network.EntitiesDto
import com.memoryai.core.network.MemoryAiApiService
import com.memoryai.core.network.SegmentDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudAiAnalysisEngine @Inject constructor(
    private val apiService: MemoryAiApiService
) : AiAnalysisEngine {

    override fun isAvailable(): Boolean = true

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val memory = input as AiInput.Memory
        val text = memory.text?.trim().orEmpty()
        if (text.isBlank()) return buildEmptyResult()

        val request = AnalyzeMemoryRequest(
            text = text,
            language = memory.preferredLanguage,
            date = memory.currentDateIso.take(10),
            taskType = "critical"
        )

        val response = apiService.analyzeMemory(request)

        if (!response.isSuccessful) {
            val code = response.code()
            val body = response.errorBody()?.string()
            Log.e(TAG, "Cloud API error $code: $body")
            throw CloudApiException(code, body ?: "Unknown error")
        }

        val dto = response.body() ?: throw CloudApiException(0, "Empty response body")
        Log.i(TAG, "Cloud analysis OK: provider=${dto.meta?.provider}, latency=${dto.meta?.latencyMs}ms")
        return mapToResult(dto, text).copy(
            cloudProvider = dto.meta?.provider,
        )
    }

    suspend fun analyzeWithAudio(
        audioBase64: String,
        mimeType: String,
        language: String?,
        date: String?,
        strategy: String? = null,
    ): Pair<String, AiAnalysisResult> {
        if (audioBase64.isBlank()) {
            throw IllegalArgumentException("Empty audio payload")
        }
        val request = AnalyzeAudioRequest(
            audio = audioBase64,
            mimeType = mimeType,
            language = language,
            date = date,
            strategy = strategy,
        )
        val response = apiService.analyzeAudio(request)
        if (!response.isSuccessful) {
            val code = response.code()
            val body = response.errorBody()?.string()
            Log.e(TAG, "Cloud analyze-audio error $code: $body")
            throw CloudApiException(code, body ?: "Unknown error")
        }
        val envelope = response.body() ?: throw CloudApiException(0, "Empty response body")
        val transcription = envelope.transcription.trim()
        if (transcription.isBlank()) {
            throw CloudApiException(0, "Empty transcription from analyze-audio")
        }
        val analysisDto = envelope.analysis
        Log.i(
            TAG,
            "Cloud analyze-audio OK: transcriptionLen=${transcription.length}, " +
                "provider=${analysisDto.meta?.provider}, latency=${analysisDto.meta?.latencyMs}ms"
        )
        val result = mapToResult(analysisDto, transcription).copy(
            cloudProvider = analysisDto.meta?.provider,
        )
        return Pair(transcription, result)
    }

    private fun mapToResult(dto: AnalyzeMemoryResponse, fallback: String): AiAnalysisResult {
        return AiAnalysisResult(
            transcription = dto.transcription,
            title = AiTitleFallback.from(dto.title, dto.summary, dto.transcription, fallback),
            segments = dto.segments.map { mapSegment(it, fallback) },
            isSingleTopic = dto.isSingleTopic,
            summary = dto.summary
        )
    }

    private fun mapSegment(dto: SegmentDto, fallbackText: String): AnalyzedSegment {
        return AnalyzedSegment(
            title = AiTitleFallback.from(dto.title, dto.text, fallbackText),
            text = dto.text.ifBlank { fallbackText },
            category = MemoryCategory.entries.find { it.jsonKey == dto.category.lowercase() }
                ?: MemoryCategory.GENERAL,
            categoryConfidence = dto.categoryConfidence.coerceIn(0f, 1f),
            secondaryCategory = dto.secondaryCategory?.let { sc ->
                MemoryCategory.entries.find { it.jsonKey == sc.lowercase() }
            },
            intent = dto.intent ?: MemoryIntent.REMEMBER_INFO.jsonKey,
            urgency = Urgency.entries.find { it.jsonKey == (dto.urgency ?: "none").lowercase() }
                ?: Urgency.NONE,
            sentiment = Sentiment.entries.find { it.jsonKey == (dto.sentiment ?: "neutral").lowercase() }
                ?: Sentiment.NEUTRAL,
            actions = dto.actions?.map { a ->
                ExtractedAction(
                    text = a.text,
                    verb = a.verb ?: "",
                    status = ActionStatus.fromJson(a.status ?: "pending"),
                    assignee = a.assignedTo,
                    dueDate = a.dueDate
                )
            } ?: emptyList(),
            entities = mapEntities(dto.entities),
            dates = dto.dates?.map { d ->
                ResolvedDate(
                    originalText = d.originalText,
                    resolvedDate = d.resolvedDate,
                    resolvedTime = d.resolvedTime,
                    isAllDay = d.isAllDay,
                    reminderSuggested = d.reminderSuggested
                )
            } ?: emptyList(),
            followUpSuggestions = dto.followUpSuggestions ?: emptyList()
        )
    }

    private fun mapEntities(dto: EntitiesDto?): List<EntityExtraction> {
        if (dto == null) return emptyList()
        val result = mutableListOf<EntityExtraction>()
        dto.people?.forEach { result.add(EntityExtraction(EntityType.PERSON, it, null, null, 1f)) }
        dto.places?.forEach { result.add(EntityExtraction(EntityType.PLACE, it, null, null, 1f)) }
        dto.amounts?.forEach { result.add(EntityExtraction(EntityType.AMOUNT, it, null, null, 1f)) }
        dto.products?.forEach { result.add(EntityExtraction(EntityType.PRODUCT, it, null, null, 1f)) }
        dto.organizations?.forEach { result.add(EntityExtraction(EntityType.ORGANIZATION, it, null, null, 1f)) }
        return result
    }

    private fun buildEmptyResult() = AiAnalysisResult(
        transcription = null,
        title = AiTitleFallback.from(null),
        segments = listOf(
            AnalyzedSegment(
                title = AiTitleFallback.from(null),
                text = "", category = MemoryCategory.GENERAL, categoryConfidence = 0f,
                secondaryCategory = null, intent = MemoryIntent.REMEMBER_INFO.jsonKey,
                urgency = Urgency.NONE, sentiment = Sentiment.NEUTRAL,
                actions = emptyList(), entities = emptyList(),
                dates = emptyList(), followUpSuggestions = emptyList()
            )
        ),
        isSingleTopic = true, summary = ""
    )

    companion object {
        private const val TAG = "CloudEngine"
    }
}
