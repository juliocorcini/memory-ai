package com.memoryai.core.network

import com.google.gson.annotations.SerializedName

// ══════════════════════════════════════════════════════════════════
// REQUEST DTOs
// ══════════════════════════════════════════════════════════════════

data class AnalyzeMemoryRequest(
    val text: String,
    val language: String? = null,
    val date: String? = null,
    @SerializedName("taskType") val taskType: String = "critical"
)

data class ChatRequest(
    val message: String,
    val memoryContext: String = "",
    val language: String = "pt-BR"
)

data class TranscribeRequest(
    val audio: String,
    val language: String = "pt"
)

data class AnalyzeAudioRequest(
    val audio: String,
    val mimeType: String,
    val language: String? = null,
    val date: String? = null,
    /** `"auto"`, `"gemini_multimodal"`, or `"fast_split"`. */
    val strategy: String? = null
)

data class BetaCheckInRequest(
    @SerializedName("install_id") val installId: String,
    val name: String,
    val email: String,
    val device: BetaDeviceDto,
    val app: BetaAppDto,
    val locale: String,
    val timezone: String,
    @SerializedName("consent_at") val consentAt: String?,
    @SerializedName("checked_in_at") val checkedInAt: String
)

data class BetaDeviceDto(
    val manufacturer: String,
    val model: String,
    @SerializedName("android_sdk") val androidSdk: Int,
    @SerializedName("android_release") val androidRelease: String
)

data class BetaAppDto(
    @SerializedName("application_id") val applicationId: String,
    @SerializedName("version_name") val versionName: String,
    @SerializedName("version_code") val versionCode: Long,
    @SerializedName("build_type") val buildType: String
)

// ══════════════════════════════════════════════════════════════════
// RESPONSE DTOs
// ══════════════════════════════════════════════════════════════════

data class AnalyzeMemoryResponse(
    val transcription: String?,
    @SerializedName("is_single_topic") val isSingleTopic: Boolean,
    val title: String?,
    val summary: String,
    val segments: List<SegmentDto>,
    @SerializedName("_meta") val meta: MetaDto? = null
)

data class AnalyzeAudioResponse(
    val transcription: String,
    val analysis: AnalyzeMemoryResponse
)

data class MetaDto(
    val provider: String?,
    @SerializedName("latencyMs") val latencyMs: Int?
)

data class SegmentDto(
    val title: String?,
    val text: String,
    val category: String,
    @SerializedName("category_confidence") val categoryConfidence: Float,
    @SerializedName("secondary_category") val secondaryCategory: String?,
    val intent: String?,
    val urgency: String?,
    val sentiment: String?,
    val actions: List<ActionDto>?,
    val entities: EntitiesDto?,
    val dates: List<DateDto>?,
    @SerializedName("follow_up_suggestions") val followUpSuggestions: List<String>?
)

data class ActionDto(
    val text: String,
    val verb: String?,
    val status: String?,
    @SerializedName("assigned_to") val assignedTo: String?,
    @SerializedName("due_date") val dueDate: String?
)

data class EntitiesDto(
    val people: List<String>?,
    val places: List<String>?,
    val amounts: List<String>?,
    val products: List<String>?,
    val organizations: List<String>?
)

data class DateDto(
    @SerializedName("original_text") val originalText: String,
    @SerializedName("resolved_date") val resolvedDate: String,
    @SerializedName("resolved_time") val resolvedTime: String?,
    @SerializedName("is_all_day") val isAllDay: Boolean,
    @SerializedName("reminder_suggested") val reminderSuggested: Boolean
)

data class TranscribeResponse(
    val transcription: String,
    val provider: String? = null,
    val latencyMs: Int? = null,
    val language: String? = null
)

data class ChatResponse(
    val reply: String,
    val provider: String?,
    val latencyMs: Int?
)

data class DailyInsightsRequest(
    val memories: List<DailyInsightMemoryDto>,
    val language: String? = null,
    val date: String? = null
)

data class DailyInsightMemoryDto(
    val id: String,
    val title: String,
    val text: String? = null,
    val category: String? = null,
    val urgency: String? = null,
    val due: String? = null,
    @SerializedName("action_flags") val actionFlags: List<String>? = null,
    @SerializedName("has_actions") val hasActions: Boolean? = null,
    @SerializedName("has_pending_action") val hasPendingAction: Boolean? = null,
    val updatedAt: String? = null
)

data class DailyInsightsResponse(
    val insights: List<DailyInsightDto>
)

data class BetaCheckInResponse(
    val ok: Boolean? = null,
    val message: String? = null
)

data class DailyInsightDto(
    val title: String?,
    val body: String?,
    @SerializedName("action_label") val actionLabel: String?,
    @SerializedName("source_memory_ids") val sourceMemoryIds: List<String>?,
    val priority: String?
)
