package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "capture_sessions")
data class CaptureSessionEntity(
    @PrimaryKey
    val id: String,

    val mode: String,

    @ColumnInfo(name = "audio_path")
    val audioPath: String? = null,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Int? = null,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int = 0,

    @ColumnInfo(name = "root_memory_id")
    val rootMemoryId: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
