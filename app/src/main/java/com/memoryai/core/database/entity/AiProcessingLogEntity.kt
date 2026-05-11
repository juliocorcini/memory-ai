package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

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
    indices = [
        Index("model_used"),
        Index("prompt_type"),
        Index("memory_id")
    ]
)
data class AiProcessingLogEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String? = null,

    @ColumnInfo(name = "model_used")
    val modelUsed: String,

    @ColumnInfo(name = "prompt_type")
    val promptType: String,

    @ColumnInfo(name = "input_tokens")
    val inputTokens: Int? = null,

    @ColumnInfo(name = "output_tokens")
    val outputTokens: Int? = null,

    @ColumnInfo(name = "inference_ms")
    val inferenceMs: Int,

    val success: Boolean = true,

    @ColumnInfo(name = "error_message")
    val errorMessage: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "execution_target")
    val executionTarget: String? = null,

    @ColumnInfo(name = "routing_reason")
    val routingReason: String? = null,

    @ColumnInfo(name = "provider_name")
    val providerName: String? = null,

    @ColumnInfo(name = "fallback_count", defaultValue = "0")
    val fallbackCount: Int = 0,

    @ColumnInfo(name = "was_background", defaultValue = "0")
    val wasBackground: Boolean = false,

    @ColumnInfo(name = "battery_state")
    val batteryState: String? = null,

    @ColumnInfo(name = "network_state")
    val networkState: String? = null,

    @ColumnInfo(name = "task_type")
    val taskType: String? = null,

    @ColumnInfo(name = "user_mode")
    val userMode: String? = null,

    @ColumnInfo(name = "input_text")
    val inputText: String? = null,

    @ColumnInfo(name = "output_text")
    val outputText: String? = null,

    @ColumnInfo(name = "request_json")
    val requestJson: String? = null,

    @ColumnInfo(name = "response_json")
    val responseJson: String? = null,
)
