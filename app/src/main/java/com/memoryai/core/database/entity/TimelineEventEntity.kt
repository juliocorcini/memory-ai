package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
    indices = [
        Index("memory_id"),
        Index("event_date"),
        Index("status"),
        Index("reminder_sent", "event_date")
    ]
)
data class TimelineEventEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    val title: String,

    @ColumnInfo(name = "event_date")
    val eventDate: Long,

    @ColumnInfo(name = "event_end_date")
    val eventEndDate: Long? = null,

    @ColumnInfo(name = "is_all_day")
    val isAllDay: Boolean = true,

    @ColumnInfo(name = "reminder_offset")
    val reminderOffset: Int? = null,

    @ColumnInfo(name = "reminder_sent")
    val reminderSent: Boolean = false,

    val status: String = "upcoming",

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
