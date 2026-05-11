package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
    indices = [
        Index("meeting_id", "chunk_index"),
        Index("processing_status")
    ]
)
data class MeetingChunkEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "meeting_id")
    val meetingId: String,

    @ColumnInfo(name = "chunk_index")
    val chunkIndex: Int,

    @ColumnInfo(name = "audio_path")
    val audioPath: String,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Int,

    val transcript: String? = null,

    @ColumnInfo(name = "speakers_json")
    val speakersJson: String? = null,

    @ColumnInfo(name = "processing_status")
    val processingStatus: String = "pending",

    @ColumnInfo(name = "processed_at")
    val processedAt: Long? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
