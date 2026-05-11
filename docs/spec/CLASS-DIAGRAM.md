# Memory AI — Class Diagram & Domain Model

**Version:** 1.0  
**Date:** 2026-04-25  
**Architecture:** MVVM + Clean Architecture + Room + Hilt

This document is the single source of truth for Kotlin types, Room persistence, repositories, use cases, the AI engine contract, background workers, and presentation ViewModels. Field names in domain use `cleanText` (maps to `processed_text` in SQLite). Embeddings in Room are `BLOB` (serialized floats); in domain they are `FloatArray`.

**AI ↔ code contracts:** `AI-CONTRACT.md` is authoritative for every structure shared between Gemma function-calling JSON and Kotlin. If this file, `AI-PIPELINE.md`, and `AI-CONTRACT.md` disagree on names or fields, **`AI-CONTRACT.md` wins.**

---

## 1. Domain Models (`core/model/`)

All enumerations and data classes for the business layer. Mappers in `data/mapper/` convert to/from Room entities and DTOs.

### 1.1 Enumerations

```kotlin
package com.memoryai.core.model

enum class MemoryCategory {
    GENERAL,
    WORK,
    PERSONAL,
    HEALTH,
    FINANCE,
    TRAVEL,
    IDEAS,
    SOCIAL,
    LEARNING,
    SHOPPING
}

enum class MemoryType {
    STANDARD,
    MEETING,
    IMPORT
}

enum class MemorySource {
    VOICE,
    TEXT,
    SHARE,
    PHOTO
}

enum class MemoryRecordStatus {
    ACTIVE,
    ARCHIVED,
    SUPERSEDED
}

enum class ProcessingStatus {
    PENDING,
    QUEUED,
    PROCESSING,
    COMPLETED,
    PARTIAL,
    FAILED,
    CANCELLED
}

enum class Urgency {
    HIGH,
    MEDIUM,
    LOW,
    NONE
}

enum class Sentiment {
    POSITIVE,
    NEGATIVE,
    NEUTRAL,
    MIXED,
    ANXIOUS,
    EXCITED
}

enum class ActionStatus {
    PENDING,
    IN_PROGRESS,
    DONE,
    CANCELLED,
    WAITING
}

enum class EntityType {
    PERSON,
    PLACE,
    AMOUNT,
    PRODUCT,
    ORGANIZATION
}

enum class MemoryPersonRole {
    MENTIONED,
    ABOUT,
    ASSIGNED_TO,
    WAITING_ON
}

enum class MemoryChainRelationship {
    RELATED,
    CONFLICTS,
    UPDATES,
    FOLLOWS_UP,
    PATTERN
}

enum class CaptureSessionMode {
    QUICK,
    CONTINUOUS,
    EXTENDED
}

enum class TimelineEventStatus {
    UPCOMING,
    TODAY,
    PAST,
    DONE
}

enum class ReportType {
    DAILY,
    WEEKLY,
    MONTHLY,
    CUSTOM
}

enum class MeetingChunkProcessingStatus {
    PENDING,
    PROCESSING,
    DONE,
    FAILED
}

enum class MemorySyncStatus {
    LOCAL,
    PENDING,
    SYNCED
}

enum class SyncOperation {
    INSERT,
    UPDATE,
    DELETE
}

enum class SyncQueueStatus {
    PENDING,
    SYNCING,
    SYNCED,
    FAILED
}

enum class AiModelKind {
    GEMMA_4_E2B,
    GEMMA_4_E4B,
    EMBEDDING_GEMMA,
    MINI_LM_L6,
    CLOUD_GROQ,
    CLOUD_GEMINI
}
```

### 1.2 Core aggregate: Memory

```kotlin
package com.memoryai.core.model

data class Memory(
    val id: String,
    val rawText: String,
    val cleanText: String?,
    val audioPath: String?,
    val photoPath: String?,
    val ocrText: String?,
    val category: MemoryCategory,
    val categoryConfidence: Float,
    val secondaryCategory: MemoryCategory?,
    val source: MemorySource,
    val sourceApp: String?,
    val sourceUrl: String?,
    val status: MemoryRecordStatus,
    val supersededBy: String?,
    val intent: String?,
    val processingStatus: ProcessingStatus,
    val urgency: Urgency,
    val sentiment: Sentiment,
    val hasActions: Boolean,
    val latitude: Double?,
    val longitude: Double?,
    val locationAccuracy: Double?,
    val locationName: String?,
    val memoryType: MemoryType,
    val meetingSummary: String?,
    val meetingSpeakers: String?,
    val meetingDurationMin: Int?,
    val processingMode: String?,
    val aiModelUsed: String?,
    val embedding: FloatArray?,
    val parentSessionId: String?,
    val audioDurationMs: Int?,
    val syncStatus: MemorySyncStatus,
    val cloudId: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val processedAt: Long?,
    val deletedAt: Long?
)
```

### 1.3 Person, Memory–Person link, and Entity extraction

```kotlin
data class Person(
    val id: String,
    val name: String,
    val aliases: List<String>,
    val relationship: String?,
    val photoUri: String?,
    val notes: String?,
    val mentionCount: Int,
    val lastMentioned: Long,
    val createdAt: Long,
    val updatedAt: Long
)

data class MemoryPerson(
    val memoryId: String,
    val personId: String,
    val role: MemoryPersonRole
)

data class Entity(
    val id: String,
    val memoryId: String,
    val type: EntityType,
    val value: String,
    val normalized: String?,
    val startPos: Int?,
    val endPos: Int?,
    val confidence: Float,
    val createdAt: Long
)
```

### 1.4 Action, timeline, chains, and capture

```kotlin
data class ActionItem(
    val id: String,
    val memoryId: String,
    val text: String,
    val status: ActionStatus,
    val waitingOn: String?,
    val dueDate: Long?,
    val completedAt: Long?,
    val createdAt: Long,
    val updatedAt: Long
)

data class TimelineEvent(
    val id: String,
    val memoryId: String,
    val title: String,
    val eventDate: Long,
    val eventEndDate: Long?,
    val isAllDay: Boolean,
    val reminderOffsetMinutes: Int?,
    val reminderSent: Boolean,
    val status: TimelineEventStatus,
    val createdAt: Long
)

data class MemoryChain(
    val id: String,
    val memoryAId: String,
    val memoryBId: String,
    val relationship: MemoryChainRelationship,
    val confidence: Float,
    val description: String?,
    val createdAt: Long
)

data class CaptureSession(
    val id: String,
    val mode: CaptureSessionMode,
    val audioPath: String?,
    val durationMs: Int?,
    val memoryCount: Int,
    val createdAt: Long
)
```

### 1.5 Digest, report, meeting processing, and AI log

```kotlin
data class WeeklyDigest(
    val id: String,
    val weekStart: Long,
    val weekEnd: Long,
    val content: String,
    val statsJson: String?,
    val createdAt: Long
)

data class Report(
    val id: String,
    val reportType: ReportType,
    val periodStart: Long,
    val periodEnd: Long,
    val title: String,
    val contentJson: String,
    val summary: String?,
    val memoryCount: Int,
    val createdAt: Long
)

data class MeetingChunk(
    val id: String,
    val meetingId: String,
    val chunkIndex: Int,
    val audioPath: String,
    val durationMs: Int,
    val transcript: String?,
    val speakersJson: String?,
    val processingStatus: MeetingChunkProcessingStatus,
    val processedAt: Long?,
    val createdAt: Long
)

data class MeetingAnalysis(
    val summary: String,
    val actionItems: List<String>,
    val decisions: List<String>,
    val speakers: List<MeetingSpeaker>
)

data class MeetingSpeaker(
    val id: String,
    val label: String,
    val utteranceCount: Int
)

data class AiProcessingLog(
    val id: String,
    val memoryId: String?,
    val modelUsed: String,
    val promptType: String,
    val inputTokens: Int?,
    val outputTokens: Int?,
    val inferenceMs: Int,
    val success: Boolean,
    val errorMessage: String?,
    val createdAt: Long
)
```

### 1.6 Tags, settings, and Pro sync

```kotlin
data class Tag(
    val id: String,
    val name: String
)

data class MemoryTag(
    val memoryId: String,
    val tagId: String
)

data class UserSettings(
    val id: String,
    val aiQualityMode: String,
    val preferredEmbeddingModel: String,
    val notificationsEnabled: Boolean,
    val reminderDefaultOffsetMinutes: Int,
    val weeklyDigestEnabled: Boolean,
    val proCloudSyncEnabled: Boolean,
    val analyticsOptIn: Boolean,
    val localeTag: String,
    val lastModelDownloadCheckAt: Long?,
    val theme: String,
    val hapticFeedbackEnabled: Boolean
)

data class SyncQueueItem(
    val id: String,
    val entityType: String,
    val entityId: String,
    val operation: SyncOperation,
    val payload: String,
    val status: SyncQueueStatus,
    val retryCount: Int,
    val createdAt: Long,
    val syncedAt: Long?
)
```

### 1.7 AI and bulk-import value objects

```kotlin
data class BulkImportItem(
    val orderIndex: Int,
    val proposedRawText: String,
    val proposedCategory: MemoryCategory,
    val proposedTitle: String?
)

sealed class AiInput {
    /** Prompt 4.1 — unified memory analysis (text and/or short audio; long audio is transcribed to text first). */
    data class Memory(
        val text: String?,
        val audioPath: String?,
        val memoryId: String,
        val currentDateIso: String,
        val knownPeople: List<String>
    ) : AiInput()

    /** Prompt 4.2 — one meeting segment (transcript already from STT; path for logging/correlation only). */
    data class MeetingChunk(
        val audioPath: String?,
        val chunkIndex: Int,
        val transcriptText: String,
        val previousSpeakers: List<String>
    ) : AiInput()

    /** Prompt 4.3 */
    data class Report(
        val memories: List<Memory>,
        val period: ReportPeriod
    ) : AiInput()

    /** Prompt 4.4 */
    data class Chat(
        val query: String,
        val relevantMemories: List<Memory>
    ) : AiInput()

    /** Prompt 4.5 */
    data class ChainDetection(
        val newMemory: Memory,
        val candidates: List<Memory>
    ) : AiInput()

    /** Prompt 4.6 */
    data class ConflictCheck(
        val newMemory: Memory,
        val candidates: List<Memory>
    ) : AiInput()

    /** Prompt 4.7 */
    data class BulkImport(
        val rawText: String,
        val currentDateIso: String
    ) : AiInput()

    /** Prompt 4.8 */
    data class PhotoMemory(
        val imagePath: String,
        val audioPath: String?,
        val currentDateIso: String
    ) : AiInput()

    /** Prompt 4.9 */
    data class Widget(
        val todayMemories: List<Memory>,
        val upcomingEvents: List<TimelineEvent>,
        val pendingTaskCount: Int
    ) : AiInput()
}

data class AiAnalysisResult(
    val transcription: String?,
    val segments: List<AnalyzedSegment>,
    val isSingleTopic: Boolean,
    val summary: String
)

data class AnalyzedSegment(
    val text: String,
    val category: MemoryCategory,
    val categoryConfidence: Float,
    val secondaryCategory: MemoryCategory?,
    val intent: String,
    val urgency: Urgency,
    val sentiment: Sentiment,
    val actions: List<ExtractedAction>,
    val entities: List<EntityExtraction>,
    val dates: List<ResolvedDate>,
    val followUpSuggestions: List<String>
)

data class ExtractedAction(
    val text: String,
    val verb: String,
    val status: ActionStatus,
    val assignee: String?,
    val dueDate: String?
)

data class EntityExtraction(
    val type: EntityType,
    val value: String,
    val normalized: String?,
    val relationship: String?,
    val confidence: Float
)

data class ResolvedDate(
    val originalText: String,
    val resolvedDate: String,
    val resolvedTime: String?,
    val isAllDay: Boolean,
    val reminderSuggested: Boolean
)

data class MeetingChunkResult(
    val chunkIndex: Int,
    val speakers: List<MeetingSpeakerInfo>,
    val transcriptSegments: List<MeetingTranscriptSegment>,
    val summary: String,
    val actionItems: List<MeetingActionItem>,
    val keyDecisions: List<String>,
    val topicsDiscussed: List<String>,
    val durationMinutes: Double,
    val meetingType: MeetingTypeKind
)

data class MeetingSpeakerInfo(
    val id: String,
    val estimatedName: String?,
    val speakingTimePercent: Double
)

data class MeetingTranscriptSegment(
    val speakerId: String,
    val text: String,
    val timestampStart: String?
)

data class MeetingActionItem(
    val text: String,
    val assignedTo: String?,
    val dueDate: String?
)

enum class MeetingTypeKind {
    STATUS_UPDATE,
    BRAINSTORM,
    DECISION,
    PLANNING,
    ONE_ON_ONE,
    GENERAL
}

data class ReportResult(
    val period: String,
    val totalMemories: Int,
    val sections: ReportSections,
    val executiveSummary: String
)

data class ReportSections(
    val timeSensitive: List<TimeSensitiveItem>,
    val pendingTasks: List<PendingTaskItem>,
    val completedTasks: List<String>,
    val ideasCaptured: List<String>,
    val peopleMentioned: List<PersonMentionStats>,
    val patternsDetected: List<String>,
    val financialSummary: FinancialSummaryBlock?,
    val healthNotes: List<String>?,
    val insights: List<String>
)

data class TimeSensitiveItem(
    val text: String,
    val date: String,
    val urgency: String
)

data class PendingTaskItem(
    val text: String,
    val sinceDate: String
)

data class PersonMentionStats(
    val name: String,
    val count: Int,
    val context: String
)

data class FinancialSummaryBlock(
    val totalMentioned: String,
    val items: List<String>
)

data class ChatResponse(
    val answer: String,
    val sourceMemoryIds: List<String>,
    val confidence: ChatAnswerConfidence,
    val followUpSuggestions: List<String>
)

enum class ChatAnswerConfidence {
    HIGH,
    MEDIUM,
    LOW
}

data class ChainResult(
    val memoryIds: List<String>,
    val connectionType: ChainConnectionType,
    val description: String,
    val insight: String?,
    val suggestedAction: String?
)

enum class ChainConnectionType {
    SAME_TOPIC,
    SAME_PERSON,
    CONTRADICTION,
    UPDATE,
    PATTERN,
    CAUSE_EFFECT,
    FOLLOW_UP
}

data class ConflictResult(
    val oldMemoryId: String,
    val newMemoryId: String,
    val conflictType: ConflictKind,
    val whatChanged: String,
    val oldValue: String,
    val newValue: String,
    val recommendation: ConflictRecommendation
)

enum class ConflictKind {
    UPDATE,
    CONTRADICTION,
    CORRECTION
}

enum class ConflictRecommendation {
    MARK_OLD_AS_SUPERSEDED,
    ASK_USER,
    KEEP_BOTH
}

data class BulkImportResult(
    val importedMemories: List<BulkImportedMemoryItem>,
    val totalNotesFound: Int,
    val sourceDetected: String?
)

data class BulkImportedMemoryItem(
    val originalText: String,
    val cleanedText: String,
    val category: String,
    val intent: String,
    val urgency: String,
    val entities: Map<String, Any>,
    val dates: List<Map<String, Any>>,
    val actions: List<Map<String, Any>>
)

/** Prompt 4.8 — same structured analysis as [AiAnalysisResult] plus image/OCR context (embeddings are computed outside this DTO). */
data class PhotoMemoryAnalysisResult(
    val ocrText: String,
    val imageDescription: String,
    val voiceTranscription: String?,
    val detectedType: PhotoImageKind,
    val analysis: AiAnalysisResult
)

enum class PhotoImageKind {
    RECEIPT,
    BUSINESS_CARD,
    DOCUMENT,
    PRODUCT,
    WHITEBOARD,
    LABEL,
    SCREENSHOT,
    GENERAL_PHOTO
}

data class WidgetData(
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val memoryCount: Int,
    val upcomingItemLine: String,
    val pendingTaskCount: Int,
    val insightLine: String
)

enum class ModelStatus {
    DOWNLOADING,
    READY,
    NOT_AVAILABLE
}

sealed class ReportPeriod {
    data class Daily(val dayStart: Long) : ReportPeriod()
    data class Weekly(val weekStart: Long) : ReportPeriod()
    data class Monthly(val monthStart: Long) : ReportPeriod()
    data class Custom(val start: Long, val end: Long) : ReportPeriod()
}
```

---

## 2. Room entities (`data/local/entity/`)

**Schema note:** `DATABASE.md` v5 now includes a dedicated `processing_status` column in the `memories` table (distinct from `status`, which is `MemoryRecordStatus`: active, archived, superseded). The `processing_status` tracks AI analysis state: `done`, `pending_ai`, `processing`, `failed`. The `people` table in `DATABASE.md` uses `memory_count`; map that column to domain `Person.mentionCount` in the mapper.

Type converters (package `data.local.converter`): `MemoryCategory` ↔ `String`, `FloatArray` ↔ `ByteArray`, `List<String>` ↔ `String` (JSON) where needed. FTS table `memory_fts` is managed via raw queries and Room `@RawQuery` or a separate `FtsMemoryEntity` as documented in `DATABASE.md`.

```kotlin
package com.memoryai.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memories",
    indices = [
        Index(value = ["category"]),
        Index(value = ["status"]),
        Index(value = ["created_at"]),
        Index(value = ["urgency"]),
        Index(value = ["has_actions"]),
        Index(value = ["sync_status"]),
        Index(value = ["parent_session_id"]),
        Index(value = ["memory_type"]),
        Index(value = ["latitude", "longitude"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = CaptureSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_session_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ]
)
data class MemoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "parent_session_id")
    val parentSessionId: String?,

    @ColumnInfo(name = "raw_text")
    val rawText: String,

    @ColumnInfo(name = "processed_text")
    val processedText: String?,

    @ColumnInfo(name = "category")
    val category: String,

    @ColumnInfo(name = "category_confidence")
    val categoryConfidence: Float,

    @ColumnInfo(name = "secondary_category")
    val secondaryCategory: String?,

    @ColumnInfo(name = "source")
    val source: String,

    @ColumnInfo(name = "source_app")
    val sourceApp: String?,

    @ColumnInfo(name = "source_url")
    val sourceUrl: String?,

    @ColumnInfo(name = "status")
    val status: String,

    @ColumnInfo(name = "superseded_by")
    val supersededBy: String?,

    @ColumnInfo(name = "intent")
    val intent: String?,

    @ColumnInfo(name = "processing_status")
    val processingStatus: String,

    @ColumnInfo(name = "urgency")
    val urgency: String,

    @ColumnInfo(name = "sentiment")
    val sentiment: String?,

    @ColumnInfo(name = "has_actions")
    val hasActions: Boolean,

    @ColumnInfo(name = "audio_path")
    val audioPath: String?,

    @ColumnInfo(name = "audio_duration_ms")
    val audioDurationMs: Int?,

    @ColumnInfo(name = "photo_path")
    val photoPath: String?,

    @ColumnInfo(name = "ocr_text")
    val ocrText: String?,

    @ColumnInfo(name = "embedding")
    val embedding: ByteArray?,

    @ColumnInfo(name = "latitude")
    val latitude: Double?,

    @ColumnInfo(name = "longitude")
    val longitude: Double?,

    @ColumnInfo(name = "location_accuracy")
    val locationAccuracy: Double?,

    @ColumnInfo(name = "location_name")
    val locationName: String?,

    @ColumnInfo(name = "memory_type")
    val memoryType: String,

    @ColumnInfo(name = "meeting_summary")
    val meetingSummary: String?,

    @ColumnInfo(name = "meeting_speakers")
    val meetingSpeakers: String?,

    @ColumnInfo(name = "meeting_duration_min")
    val meetingDurationMin: Int?,

    @ColumnInfo(name = "processing_mode")
    val processingMode: String,

    @ColumnInfo(name = "ai_model_used")
    val aiModelUsed: String?,

    @ColumnInfo(name = "sync_status")
    val syncStatus: String,

    @ColumnInfo(name = "cloud_id")
    val cloudId: String?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "processed_at")
    val processedAt: Long?,

    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long?
)
```

```kotlin
@Entity(
    tableName = "people",
    indices = [Index("name"), Index("memory_count")]
)
data class PersonEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String,

    @ColumnInfo(name = "aliases")
    val aliases: String?,

    @ColumnInfo(name = "relationship")
    val relationship: String?,

    @ColumnInfo(name = "photo_uri")
    val photoUri: String?,

    @ColumnInfo(name = "notes")
    val notes: String?,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int,

    @ColumnInfo(name = "last_mentioned")
    val lastMentioned: Long,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
```

```kotlin
@Entity(
    tableName = "memory_people",
    primaryKeys = ["memory_id", "person_id"],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["person_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("person_id")]
)
data class MemoryPersonEntity(
    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    @ColumnInfo(name = "person_id")
    val personId: String,

    @ColumnInfo(name = "role")
    val role: String
)
```

```kotlin
@Entity(
    tableName = "entities",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("memory_id"), Index("type"), Index("value")]
)
data class EntityEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    @ColumnInfo(name = "type")
    val type: String,

    @ColumnInfo(name = "value")
    val value: String,

    @ColumnInfo(name = "normalized")
    val normalized: String?,

    @ColumnInfo(name = "start_pos")
    val startPos: Int?,

    @ColumnInfo(name = "end_pos")
    val endPos: Int?,

    @ColumnInfo(name = "confidence")
    val confidence: Float,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(
    tableName = "action_items",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("memory_id"), Index("status"), Index("due_date")]
)
data class ActionItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    @ColumnInfo(name = "text")
    val text: String,

    @ColumnInfo(name = "status")
    val status: String,

    @ColumnInfo(name = "waiting_on")
    val waitingOn: String?,

    @ColumnInfo(name = "due_date")
    val dueDate: Long?,

    @ColumnInfo(name = "completed_at")
    val completedAt: Long?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
```

```kotlin
@Entity(
    tableName = "timeline_events",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("event_date"), Index("status"), Index("reminder_sent", "event_date")]
)
data class TimelineEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "event_date")
    val eventDate: Long,

    @ColumnInfo(name = "event_end_date")
    val eventEndDate: Long?,

    @ColumnInfo(name = "is_all_day")
    val isAllDay: Boolean,

    @ColumnInfo(name = "reminder_offset")
    val reminderOffset: Int?,

    @ColumnInfo(name = "reminder_sent")
    val reminderSent: Boolean,

    @ColumnInfo(name = "status")
    val status: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(
    tableName = "memory_chains",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_a_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_b_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("memory_a_id"),
        Index("memory_b_id"),
        Index(
            value = ["memory_a_id", "memory_b_id"],
            unique = true
        )
    ]
)
data class MemoryChainEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "memory_a_id")
    val memoryAId: String,

    @ColumnInfo(name = "memory_b_id")
    val memoryBId: String,

    @ColumnInfo(name = "relationship_type")
    val relationshipType: String,

    @ColumnInfo(name = "confidence")
    val confidence: Float,

    @ColumnInfo(name = "description")
    val description: String?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(tableName = "capture_sessions")
data class CaptureSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "mode")
    val mode: String,

    @ColumnInfo(name = "audio_path")
    val audioPath: String?,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Int?,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(tableName = "weekly_digests", indices = [Index("week_start")])
data class WeeklyDigestEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "week_start")
    val weekStart: Long,

    @ColumnInfo(name = "week_end")
    val weekEnd: Long,

    @ColumnInfo(name = "content")
    val content: String,

    @ColumnInfo(name = "stats_json")
    val statsJson: String?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(
    tableName = "reports",
    indices = [Index("report_type"), Index("period_start")]
)
data class ReportEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "report_type")
    val reportType: String,

    @ColumnInfo(name = "period_start")
    val periodStart: Long,

    @ColumnInfo(name = "period_end")
    val periodEnd: Long,

    @ColumnInfo(name = "title")
    val title: String,

    @ColumnInfo(name = "content_json")
    val contentJson: String,

    @ColumnInfo(name = "summary")
    val summary: String?,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(
    tableName = "meeting_chunks",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["meeting_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("meeting_id", "chunk_index"), Index("processing_status")]
)
data class MeetingChunkEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "meeting_id")
    val meetingId: String,

    @ColumnInfo(name = "chunk_index")
    val chunkIndex: Int,

    @ColumnInfo(name = "audio_path")
    val audioPath: String,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Int,

    @ColumnInfo(name = "transcript")
    val transcript: String?,

    @ColumnInfo(name = "speakers_json")
    val speakersJson: String?,

    @ColumnInfo(name = "processing_status")
    val processingStatus: String,

    @ColumnInfo(name = "processed_at")
    val processedAt: Long?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(
    tableName = "ai_processing_log",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [Index("model_used"), Index("prompt_type"), Index("memory_id")]
)
data class AiProcessingLogEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String?,

    @ColumnInfo(name = "model_used")
    val modelUsed: String,

    @ColumnInfo(name = "prompt_type")
    val promptType: String,

    @ColumnInfo(name = "input_tokens")
    val inputTokens: Int?,

    @ColumnInfo(name = "output_tokens")
    val outputTokens: Int?,

    @ColumnInfo(name = "inference_ms")
    val inferenceMs: Int,

    @ColumnInfo(name = "success")
    val success: Boolean,

    @ColumnInfo(name = "error_message")
    val errorMessage: String?,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
```

```kotlin
@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)]
)
data class TagEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "name")
    val name: String
)
```

```kotlin
@Entity(
    tableName = "memory_tags",
    primaryKeys = ["memory_id", "tag_id"],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tag_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("tag_id")]
)
data class MemoryTagEntity(
    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    @ColumnInfo(name = "tag_id")
    val tagId: String
)
```

```kotlin
@Entity(tableName = "user_settings", primaryKeys = ["key"])
data class UserSettingsEntryEntity(
    @ColumnInfo(name = "key")
    val key: String,

    @ColumnInfo(name = "value")
    val value: String
)
```

```kotlin
@Entity(
    tableName = "sync_queue",
    indices = [Index("status")]
)
data class SyncQueueItemEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "entity_type")
    val entityType: String,

    @ColumnInfo(name = "entity_id")
    val entityId: String,

    @ColumnInfo(name = "operation")
    val operation: String,

    @ColumnInfo(name = "payload")
    val payload: String,

    @ColumnInfo(name = "status")
    val status: String,

    @ColumnInfo(name = "retry_count")
    val retryCount: Int,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "synced_at")
    val syncedAt: Long?
)
```

**Note:** `MeetingAnalysis` is produced by the AI engine and is typically persisted as JSON inside `memories.meeting_summary` and related columns, or re-derived on demand. There is no separate `meeting_analyses` table in `DATABASE.md`; a future `Room` table may be added if you choose to store full `MeetingAnalysis` history.

---

## 3. Repository interfaces (`domain/repository/`)

All repositories are interfaces implemented in `data/repository/`. They expose `Flow` for reactive lists and `suspend` for one-shot operations.

```kotlin
package com.memoryai.domain.repository

import com.memoryai.core.model.*
import kotlinx.coroutines.flow.Flow

interface MemoryRepository {
    suspend fun getById(id: String): Memory?
    fun observeById(id: String): Flow<Memory?>
    fun observeAllActive(): Flow<List<Memory>>
    fun observeByCategory(category: MemoryCategory): Flow<List<Memory>>
    fun observeByPersonId(personId: String): Flow<List<Memory>>
    fun observeInDateRange(startInclusive: Long, endExclusive: Long): Flow<List<Memory>>
    suspend fun insert(memory: Memory): String
    suspend fun update(memory: Memory)
    suspend fun delete(id: String)
    suspend fun softDelete(id: String, deletedAt: Long)
    suspend fun countActive(): Int
    suspend fun searchFullText(query: String, limit: Int): List<Memory>
    suspend fun searchSemantic(embedding: FloatArray, topK: Int, threshold: Float): List<Memory>
    suspend fun getPendingForProcessing(): List<Memory>
    suspend fun getByParentSessionId(sessionId: String): List<Memory>
    suspend fun markProcessingStatus(id: String, status: ProcessingStatus, processedAt: Long?)
}

interface PersonRepository {
    suspend fun getById(id: String): Person?
    fun observeById(id: String): Flow<Person?>
    fun observeAllOrderByMentionCount(): Flow<List<Person>>
    suspend fun upsert(person: Person)
    suspend fun delete(id: String)
    suspend fun incrementMentionCount(personId: String, atMillis: Long)
    suspend fun linkMemory(memoryId: String, personId: String, role: MemoryPersonRole)
    suspend fun unlinkMemory(memoryId: String, personId: String)
    fun observeMemoryLinksForMemory(memoryId: String): Flow<List<MemoryPerson>>
    fun observeMemoryLinksForPerson(personId: String): Flow<List<MemoryPerson>>
    suspend fun searchByName(partial: String, limit: Int): List<Person>
}

interface ActionItemRepository {
    suspend fun getById(id: String): ActionItem?
    fun observeByMemoryId(memoryId: String): Flow<List<ActionItem>>
    fun observeOpenItems(): Flow<List<ActionItem>>
    fun observeByDueDateRange(start: Long, end: Long): Flow<List<ActionItem>>
    suspend fun insert(item: ActionItem)
    suspend fun update(item: ActionItem)
    suspend fun delete(id: String)
    suspend fun setStatus(id: String, status: ActionStatus, completedAt: Long?)
    suspend fun countOpen(): Int
}

interface TimelineRepository {
    suspend fun getById(id: String): TimelineEvent?
    fun observeById(id: String): Flow<TimelineEvent?>
    fun observeInRange(startInclusive: Long, endExclusive: Long): Flow<List<TimelineEvent>>
    fun observeForDay(startOfDay: Long, endOfDay: Long): Flow<List<TimelineEvent>>
    fun observePendingReminders(nowMillis: Long): Flow<List<TimelineEvent>>
    suspend fun insert(event: TimelineEvent)
    suspend fun update(event: TimelineEvent)
    suspend fun delete(id: String)
    suspend fun markReminderSent(id: String, sent: Boolean)
    suspend fun updateStatus(id: String, status: TimelineEventStatus)
}

interface ChainRepository {
    fun observeForMemory(memoryId: String): Flow<List<MemoryChain>>
    fun observeAll(): Flow<List<MemoryChain>>
    suspend fun insertChain(chain: MemoryChain)
    suspend fun insertAll(chains: List<MemoryChain>)
    suspend fun deleteBetween(aId: String, bId: String)
    suspend fun getBetween(aId: String, bId: String): MemoryChain?
    suspend fun deleteForMemory(memoryId: String)
}

interface ReportRepository {
    fun observeByType(reportType: ReportType): Flow<List<Report>>
    fun observeInPeriod(periodStart: Long, periodEnd: Long): Flow<List<Report>>
    suspend fun getById(id: String): Report?
    suspend fun insert(report: Report)
    suspend fun delete(id: String)
    suspend fun latestOfType(reportType: ReportType): Report?
}

interface WeeklyDigestRepository {
    suspend fun getById(id: String): WeeklyDigest?
    suspend fun getForWeekStart(weekStart: Long): WeeklyDigest?
    fun observeRecent(limit: Int): Flow<List<WeeklyDigest>>
    suspend fun insert(digest: WeeklyDigest)
    suspend fun delete(id: String)
}

interface MeetingRepository {
    suspend fun getChunkById(chunkId: String): MeetingChunk?
    fun observeChunksForMeeting(meetingId: String): Flow<List<MeetingChunk>>
    suspend fun insertChunk(chunk: MeetingChunk)
    suspend fun updateChunk(chunk: MeetingChunk)
    suspend fun getPendingChunksForMeeting(meetingId: String): List<MeetingChunk>
    suspend fun allChunksDone(meetingId: String): Boolean
    suspend fun deleteChunksForMeeting(meetingId: String)
    suspend fun getMeetingMemoryById(id: String): Memory?
}

interface SettingsRepository {
    fun observeUserSettings(): Flow<UserSettings>
    suspend fun getUserSettings(): UserSettings
    suspend fun updateUserSettings(settings: UserSettings)
    suspend fun updatePartial(transform: (UserSettings) -> UserSettings)
}

interface SyncRepository {
    fun observeQueue(): Flow<List<SyncQueueItem>>
    suspend fun enqueue(item: SyncQueueItem)
    suspend fun markStatus(id: String, status: SyncQueueStatus)
    suspend fun markSynced(id: String, syncedAt: Long)
    suspend fun incrementRetry(id: String)
    suspend fun clearSyncedOlderThan(millis: Long)
    suspend fun failedItems(): List<SyncQueueItem>
}

interface TagRepository {
    suspend fun getById(id: String): Tag?
    fun observeAll(): Flow<List<Tag>>
    suspend fun getOrCreateByName(name: String): Tag
    suspend fun delete(id: String)
    suspend fun link(memoryId: String, tagId: String)
    suspend fun unlink(memoryId: String, tagId: String)
    fun observeTagsForMemory(memoryId: String): Flow<List<Tag>>
}

interface AiProcessingLogRepository {
    suspend fun insert(log: AiProcessingLog)
    fun observeForMemory(memoryId: String): Flow<List<AiProcessingLog>>
    fun observeByPromptType(promptType: String): Flow<List<AiProcessingLog>>
    suspend fun countSince(sinceMillis: Long): Int
}

interface EntityRepository {
    suspend fun getById(id: String): Entity?
    fun observeByMemoryId(memoryId: String): Flow<List<Entity>>
    suspend fun insertAll(entities: List<Entity>)
    suspend fun deleteByMemoryId(memoryId: String)
}

interface CaptureSessionRepository {
    suspend fun getById(id: String): CaptureSession?
    fun observeById(id: String): Flow<CaptureSession?>
    suspend fun insert(session: CaptureSession)
    suspend fun updateMemoryCount(sessionId: String, count: Int)
    suspend fun delete(id: String)
}
```

---

## 4. Use case classes (`domain/usecase/`)

Each use case is a single-responsibility class (interactor) injected via Hilt. They orchestrate repositories, `AiEngine`, and system services.

| Use case | Responsibility |
|----------|----------------|
| `SaveMemoryUseCase` | Insert or update a `Memory` and enqueue processing if needed. |
| `ProcessMemoryUseCase` | Run `AiEngine.analyzeMemory` and persist `AiAnalysisResult` (entities, actions, chain hints). |
| `SearchMemoriesUseCase` | Combine FTS, semantic search, and filters. |
| `GetFeedUseCase` | Paged or capped list for home feed. |
| `GetTimelineUseCase` | Load calendar and timeline for a range. |
| `GenerateReportUseCase` | Build `Report` entity from `ReportResult` via `AiEngine.generateReport(AiInput.Report)`. |
| `DetectChainsUseCase` | Run `AiEngine.detectChains`, map `ChainResult` to `MemoryChain` rows in `ChainRepository`. |
| `DetectConflictsUseCase` | Run `AiEngine.detectConflicts` and apply `ConflictResult` to memory status. |
| `ChatWithMemoriesUseCase` | Retrieve relevant `Memory` via embeddings, then `AiEngine.chat`. |
| `StartMeetingUseCase` | Create `Memory` of type `MEETING` and `CaptureSession` for recording. |
| `RecordMeetingChunkUseCase` | Split audio and create `MeetingChunk` rows. |
| `ProcessMeetingChunkUseCase` | Call `AiEngine.analyzeMeetingChunk` for one chunk. |
| `FinalizeMeetingUseCase` | Assemble full transcript, call `generateMeetingSummary`, update `Memory` and action items. |
| `StartBulkImportUseCase` | Create shell memories from import session. |
| `BulkImportUseCase` | `processBulkImport` and save multiple memories. |
| `ExportDataUseCase` | Export database subset or full backup (zip/json). |
| `ImportBackupUseCase` | Restore from local backup. |
| `EnrichWithLocationUseCase` | Set lat/lon/locationName from `FusedLocationProvider`. |
| `CreateActionItemsFromAnalysisUseCase` | Link `ActionItem` rows to a memory. |
| `UpdatePersonMentionsUseCase` | Recompute `mentionCount` and `lastMentioned` from links. |
| `ScheduleReminderUseCase` | Create/update `TimelineEvent` reminder offsets. |
| `GetWeeklyDigestUseCase` | Load or request generation of `WeeklyDigest`. |
| `EnsureEmbeddingUseCase` | Recompute `embedding` for a memory. |
| `PruneOldDataUseCase` | Soft-delete or purge per retention policy. |
| `SyncPushUseCase` | Pro: drain `SyncRepository` to cloud. |
| `SyncPullUseCase` | Pro: apply remote changes. |
| `ObservedSettingsUseCase` | Convenience wrapper for settings-driven UI. |
| `WidgetUpdateUseCase` | Build `WidgetData` for the home screen widget. |
| `DeleteMemoryCascadeUseCase` | Delete memory and dependent rows as needed. |
| `TagMemoryUseCase` | Attach and detach `Tag` and `MemoryTag`. |
| `LogAiProcessingUseCase` | Insert `AiProcessingLog` for observability. |

**Skeleton definitions (all interactor classes):**

```kotlin
package com.memoryai.domain.usecase

import com.memoryai.core.model.*
import com.memoryai.data.ai.AiEngine
import com.memoryai.domain.repository.*
import javax.inject.Inject

class SaveMemoryUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(memory: Memory): String
}

class ProcessMemoryUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val personRepository: PersonRepository,
    private val actionItemRepository: ActionItemRepository,
    private val chainRepository: ChainRepository,
    private val aiEngine: AiEngine,
    private val logAiProcessingUseCase: LogAiProcessingUseCase
) {
    suspend operator fun invoke(memoryId: String, input: AiInput.Memory)
}

class SearchMemoriesUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(query: String, semantic: Boolean, limit: Int): List<Memory>
}

class GetFeedUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    operator fun invoke(): kotlinx.coroutines.flow.Flow<List<Memory>>
}

class GetTimelineUseCase @Inject constructor(
    private val timelineRepository: TimelineRepository
) {
    operator fun invoke(start: Long, end: Long): kotlinx.coroutines.flow.Flow<List<TimelineEvent>>
}

class GenerateReportUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val reportRepository: ReportRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(period: ReportPeriod): Report
}

class DetectChainsUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val chainRepository: ChainRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(newMemory: Memory)
}

class DetectConflictsUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val chainRepository: ChainRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(newMemory: Memory)
}

class ChatWithMemoriesUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(query: String): ChatResponse
}

class StartMeetingUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val meetingRepository: MeetingRepository
) {
    suspend operator fun invoke(sessionId: String): Memory
}

class RecordMeetingChunkUseCase @Inject constructor(
    private val meetingRepository: MeetingRepository
) {
    suspend operator fun invoke(meetingId: String, index: Int, audioPath: String, durationMs: Int)
}

class ProcessMeetingChunkUseCase @Inject constructor(
    private val meetingRepository: MeetingRepository,
    private val aiEngine: AiEngine,
    private val logAiProcessingUseCase: LogAiProcessingUseCase
) {
    suspend operator fun invoke(chunkId: String)
}

class FinalizeMeetingUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val meetingRepository: MeetingRepository,
    private val actionItemRepository: ActionItemRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(meetingId: String)
}

class StartBulkImportUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(rawText: String, sessionLabel: String): String
}

class BulkImportUseCase @Inject constructor(
    private val saveMemoryUseCase: SaveMemoryUseCase,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(rawText: String, parentSessionId: String)
}

class ExportDataUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(destinationPath: String, includeMedia: Boolean)
}

class ImportBackupUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(sourcePath: String)
}

class EnrichWithLocationUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(memoryId: String, lat: Double, lon: Double, name: String?, accuracy: Double)
}

class CreateActionItemsFromAnalysisUseCase @Inject constructor(
    private val actionItemRepository: ActionItemRepository
) {
    suspend operator fun invoke(memoryId: String, actions: List<ExtractedAction>)
}

class UpdatePersonMentionsUseCase @Inject constructor(
    private val personRepository: PersonRepository
) {
    suspend operator fun invoke(personId: String)
}

class ScheduleReminderUseCase @Inject constructor(
    private val timelineRepository: TimelineRepository
) {
    suspend operator fun invoke(timelineEventId: String, offsetMinutes: Int?)
}

class GetWeeklyDigestUseCase @Inject constructor(
    private val weeklyDigestRepository: WeeklyDigestRepository
) {
    suspend operator fun invoke(weekStart: Long): WeeklyDigest
}

class EnsureEmbeddingUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(memoryId: String)
}

class PruneOldDataUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository
) {
    suspend operator fun invoke(olderThanMillis: Long)
}

class SyncPushUseCase @Inject constructor(
    private val syncRepository: SyncRepository
) {
    suspend operator fun invoke()
}

class SyncPullUseCase @Inject constructor(
    private val syncRepository: SyncRepository
) {
    suspend operator fun invoke()
}

class ObservedSettingsUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(): kotlinx.coroutines.flow.Flow<UserSettings>
}

class WidgetUpdateUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val aiEngine: AiEngine
) {
    suspend operator fun invoke(): WidgetData
}

class DeleteMemoryCascadeUseCase @Inject constructor(
    private val memoryRepository: MemoryRepository,
    private val actionItemRepository: ActionItemRepository,
    private val timelineRepository: TimelineRepository
) {
    suspend operator fun invoke(memoryId: String)
}

class TagMemoryUseCase @Inject constructor(
    private val tagRepository: TagRepository
) {
    suspend fun addTag(memoryId: String, tagId: String)
    suspend fun removeTag(memoryId: String, tagId: String)
}

class LogAiProcessingUseCase @Inject constructor(
    private val aiProcessingLogRepository: AiProcessingLogRepository
) {
    suspend operator fun invoke(log: AiProcessingLog)
}
```

---

## 5. AI engine interface

Implemented in `data/ai/LiteRtAiEngine` using LiteRT-LM and Gemma 4.

```kotlin
package com.memoryai.data.ai

import com.memoryai.core.model.*

interface AiEngine {
    suspend fun analyzeMemory(input: AiInput.Memory): AiAnalysisResult
    suspend fun analyzeMeetingChunk(input: AiInput.MeetingChunk): MeetingChunkResult
    suspend fun generateMeetingSummary(
        transcript: String,
        chunks: List<MeetingChunkResult>
    ): MeetingAnalysis
    suspend fun generateReport(input: AiInput.Report): ReportResult
    suspend fun chat(input: AiInput.Chat): ChatResponse
    suspend fun detectChains(input: AiInput.ChainDetection): List<ChainResult>
    suspend fun detectConflicts(input: AiInput.ConflictCheck): List<ConflictResult>
    suspend fun processBulkImport(input: AiInput.BulkImport): BulkImportResult
    suspend fun analyzePhotoMemory(input: AiInput.PhotoMemory): PhotoMemoryAnalysisResult
    suspend fun generateWidgetSummary(input: AiInput.Widget): WidgetData
    suspend fun embedText(text: String): FloatArray
    fun getModelStatus(): ModelStatus
}

```

---

## 6. WorkManager workers

Package: `work/`. Each worker has a Hilt `WorkerFactory` and unique `String` work name for chaining and cancellation.

| Worker class | Work name (constant) | Role |
|--------------|----------------------|------|
| `UnifiedAnalysisWorker` | `memoryai.work.UNIFIED_ANALYSIS` | Runs `ProcessMemoryUseCase` for a single `memoryId`. |
| `MeetingChunkWorker` | `memoryai.work.MEETING_CHUNK` | Processes one `MeetingChunk` by id. |
| `MeetingFinalizeWorker` | `memoryai.work.MEETING_FINALIZE` | Invokes `FinalizeMeetingUseCase` when all chunks are `DONE` or on user stop. |
| `ChainDetectionWorker` | `memoryai.work.CHAIN_DETECTION` | Runs `DetectChainsUseCase` and `DetectConflictsUseCase` for a new or updated memory. |
| `ReportGenerationWorker` | `memoryai.work.REPORT_GENERATION` | Calls `GenerateReportUseCase` for a given period. |
| `BulkImportWorker` | `memoryai.work.BULK_IMPORT` | Runs `BulkImportUseCase` for a session. |
| `PendingMemoriesWorker` | `memoryai.work.PENDING_MEMORIES` | After AI model download completes, processes all `ProcessingStatus` pending/queued. |
| `WeeklyDigestWorker` | `memoryai.work.WEEKLY_DIGEST` | Periodic; builds weekly digest and stores `WeeklyDigestEntity`. |
| `ReminderWorker` | `memoryai.work.REMINDER` | Periodic; checks `TimelineEvent` for due reminders, posts notifications. |

**Constraints (typical):** `NetworkType.NOT_REQUIRED` for on-device-only workers; `RequiresBatteryNotLow` optional for long CPU work; one-time vs periodic unique work per tag.

---

## 7. ViewModels

Package: `presentation/`. All expose `StateFlow` or `Flow` to Compose UI and use `viewModelScope` with `MainDispatcher` for navigation events.

| ViewModel | Primary state / use cases |
|-----------|--------------------------|
| `FeedViewModel` | Feed list, pull refresh, `GetFeedUseCase`, `ProcessMemoryUseCase` triggers. |
| `CaptureViewModel` | Recording state, `SaveMemoryUseCase`, `EnrichWithLocationUseCase`. |
| `SearchViewModel` | Query, results, `SearchMemoriesUseCase`. |
| `CalendarViewModel` | `GetTimelineUseCase`, selected day. |
| `PeopleViewModel` | `PersonRepository.observeAll`, search. |
| `PersonDetailViewModel` | Person + `observeByPersonId` memories, merge actions. |
| `AssistantViewModel` | `ChatWithMemoriesUseCase` conversation state. |
| `SettingsViewModel` | `SettingsRepository`, model download, toggles. |
| `MeetingViewModel` | `StartMeetingUseCase`, chunk pipeline, `MeetingRepository` chunk flows. |
| `ReportViewModel` | `GenerateReportUseCase`, `ReportRepository.observe`. |
| `BulkImportViewModel` | `BulkImportUseCase` progress, session id. |
| `WidgetViewModel` | `WidgetUpdateUseCase` (used by `Glance` / widget provider, not only Compose if applicable). |

---

## 8. Relationship diagram (ASCII)

```
                                    +------------------+
                                    | capture_sessions |
                                    +--------+---------+
                                             |
         +------------------+----------------+---------------+--------------------+
         |                  |                |               |                    |
   +-----v------+     +------v------+  +------v------+  +----v------+     +------v------+
   |  memories  |<----| memory_   |  |  entities  |  |  tags     |<----| memory_tags  |
   |  (1 row    |     |  people    |  |  (N per    |  |  (M rows) |     | (junction)  |
   |  per        |     | (junction) |  |  memory)   |  +-----------+     +-------------+
   |  thought)  |     +------------+  +------------+
   +------+------+            |              |
          |                    |              |
          |             +------v------+       |
          |             |   people    |       |
          |             +-------------+       |
          |                                   |
  +-------v------+  +--------v------+  +----v------------+  +-----------------+
  | action_items  |  | timeline_     |  |  memory_chains  |  |  meeting_chunks |
  |               |  | events        |  |  (A <-> B)     |  |  (per meeting)  |
  +---------------+  +--------------+  +-----------------+  +-----------------+
          |                  |                 |
          |                  v                 v
   (FK memory_id)     (reminder fields)  (graph over memories)
          |                  |                 |
          +------------------+-----------------+
                                    |
                    +---------------v----------------+
                    |  reports  |  weekly_digests   |
                    |  (history)|  (generated)      |
                    +------------------------------+
                    |  ai_processing_log           |
                    |  (diagnostics)               |
                    +------------------------------+
                    |  user_settings  | sync_queue  |
                    |  (K-V rows)     |  (Pro)      |
                    +------------------------------+
                    |  memory_fts  (FTS5 virtual)  |
                    +------------------------------+

Flow:
  * One CaptureSession can parent many Memory rows (field parent_session_id on Memory).
  * One Memory can link to many people via memory_people; one Person can link to many memories.
  * One Memory can have many entity rows, action_items, timeline_events, meeting_chunks, tags.
  * memory_chains always references two distinct memories; relationship is typed (related, conflicts, updates, follows_up, pattern).
  * meeting_chunks always reference a Memory of type meeting.
  * reports and weekly_digests are standalone aggregates; both derive from the same Memory pool by time.
  * sync_queue is orthogonal (Pro) and references logical entity id + type, not a strict FK in SQLite.
  * AI logs may reference a Memory or be general (nullable memory_id).
```

---

## 9. Implementation notes

- **Mappers:** `MemoryMapper` maps `MemoryEntity` ↔ `Memory` with `cleanText` ↔ `processedText`, `List<String>` ↔ JSON for `meetingSpeakers` when you promote from raw string to structured lists in domain.
- **Equal embeddings:** `Memory` and `FloatArray?` in domain: override `equals`/`hashCode` in data layer comparisons or do not use data class `copy` in equality tests for memories with embeddings; prefer stable ids for diffing in UI.
- **Pro:** `SyncQueueItem` and `SyncRepository` are gated by subscription; workers skip enqueue when not Pro.
- **Hilt:** All repositories are bound in `RepositoryModule`, `AiEngine` in `AiModule`, workers with `@HiltWorker` and `WorkerModule`.

**End of document.**
