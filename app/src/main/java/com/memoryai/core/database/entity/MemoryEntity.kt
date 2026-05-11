package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "memories",
    foreignKeys = [
        ForeignKey(
            entity = CaptureSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["parent_session_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("category"),
        Index("status"),
        Index(value = ["created_at"], orders = [Index.Order.DESC]),
        Index("urgency"),
        Index("has_actions"),
        Index("sync_status"),
        Index("parent_session_id"),
        Index("memory_type"),
        Index("latitude", "longitude"),
        Index("processing_status")
    ]
)
data class MemoryEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "parent_session_id")
    val parentSessionId: String? = null,

    @ColumnInfo(name = "raw_text")
    val rawText: String,

    @ColumnInfo(name = "processed_text")
    val processedText: String? = null,

    val title: String = "",

    val category: String = "general",

    @ColumnInfo(name = "category_confidence")
    val categoryConfidence: Float = 0f,

    @ColumnInfo(name = "secondary_category")
    val secondaryCategory: String? = null,

    val source: String = "voice",

    @ColumnInfo(name = "source_app")
    val sourceApp: String? = null,

    @ColumnInfo(name = "source_url")
    val sourceUrl: String? = null,

    val status: String = "active",

    @ColumnInfo(name = "superseded_by")
    val supersededBy: String? = null,

    val intent: String? = null,
    val urgency: String = "none",
    val sentiment: String? = null,

    @ColumnInfo(name = "has_actions")
    val hasActions: Boolean = false,

    @ColumnInfo(name = "audio_path")
    val audioPath: String? = null,

    @ColumnInfo(name = "audio_duration_ms")
    val audioDurationMs: Int? = null,

    @ColumnInfo(name = "photo_path")
    val photoPath: String? = null,

    @ColumnInfo(name = "ocr_text")
    val ocrText: String? = null,

    val embedding: ByteArray? = null,

    val latitude: Double? = null,
    val longitude: Double? = null,

    @ColumnInfo(name = "location_accuracy")
    val locationAccuracy: Float? = null,

    @ColumnInfo(name = "location_name")
    val locationName: String? = null,

    @ColumnInfo(name = "memory_type")
    val memoryType: String = "standard",

    @ColumnInfo(name = "meeting_summary")
    val meetingSummary: String? = null,

    @ColumnInfo(name = "meeting_speakers")
    val meetingSpeakers: String? = null,

    @ColumnInfo(name = "meeting_duration_min")
    val meetingDurationMin: Int? = null,

    @ColumnInfo(name = "processing_mode")
    val processingMode: String = "quality",

    @ColumnInfo(name = "ai_model_used")
    val aiModelUsed: String? = null,

    @ColumnInfo(name = "sync_status")
    val syncStatus: String = "local",

    @ColumnInfo(name = "cloud_id")
    val cloudId: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "processed_at")
    val processedAt: Long? = null,

    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,

    @ColumnInfo(name = "processing_status")
    val processingStatus: String = "done"
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is MemoryEntity) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}
