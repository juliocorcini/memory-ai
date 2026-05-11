package com.memoryai.core.database.entity

import androidx.room.ColumnInfo

data class ActionItemWithMemory(
    val id: String,
    @ColumnInfo(name = "memory_id") val memoryId: String,
    val text: String,
    val status: String,
    @ColumnInfo(name = "due_date") val dueDate: Long?,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "memory_text") val memorySummary: String?,
    @ColumnInfo(name = "memory_category") val memoryCategory: String?,
    @ColumnInfo(name = "memory_urgency") val memoryUrgency: String?
)
