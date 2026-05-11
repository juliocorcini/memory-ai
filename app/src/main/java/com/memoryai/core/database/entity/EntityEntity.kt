package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
    indices = [
        Index("memory_id"),
        Index("type"),
        Index("value")
    ]
)
data class EntityEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    val type: String,
    val value: String,
    val normalized: String? = null,

    @ColumnInfo(name = "start_pos")
    val startPos: Int? = null,

    @ColumnInfo(name = "end_pos")
    val endPos: Int? = null,

    val confidence: Float = 1.0f,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
