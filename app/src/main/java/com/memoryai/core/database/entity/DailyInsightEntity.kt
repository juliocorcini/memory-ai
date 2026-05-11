package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "daily_insights",
    indices = [
        Index("batch_id"),
        Index(value = ["cycle_key", "rank"]),
        Index(value = ["generated_at"], orders = [Index.Order.DESC]),
        Index("expires_at"),
        Index("dismissed_at")
    ]
)
data class DailyInsightEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "batch_id")
    val batchId: String,

    @ColumnInfo(name = "cycle_key")
    val cycleKey: String,

    val rank: Int,

    val title: String,

    val body: String,

    @ColumnInfo(name = "action_label")
    val actionLabel: String? = null,

    @ColumnInfo(name = "source_memory_ids_json")
    val sourceMemoryIdsJson: String,

    @ColumnInfo(name = "input_signature")
    val inputSignature: String,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int,

    @ColumnInfo(name = "latest_memory_updated_at")
    val latestMemoryUpdatedAt: Long,

    @ColumnInfo(name = "generated_at")
    val generatedAt: Long,

    @ColumnInfo(name = "stale_after_at")
    val staleAfterAt: Long,

    @ColumnInfo(name = "expires_at")
    val expiresAt: Long,

    @ColumnInfo(name = "dismissed_at")
    val dismissedAt: Long? = null
)
