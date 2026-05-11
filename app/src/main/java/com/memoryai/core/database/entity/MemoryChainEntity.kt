package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
        Index(value = ["memory_a_id", "memory_b_id"], unique = true)
    ]
)
data class MemoryChainEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "memory_a_id")
    val memoryAId: String,

    @ColumnInfo(name = "memory_b_id")
    val memoryBId: String,

    @ColumnInfo(name = "relationship_type")
    val relationshipType: String,

    val confidence: Float,

    val description: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
