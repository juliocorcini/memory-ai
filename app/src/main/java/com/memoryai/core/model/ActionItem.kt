package com.memoryai.core.model

data class ActionItem(
    val id: String,
    val memoryId: String,
    val text: String,
    val status: ActionStatus = ActionStatus.PENDING,
    val waitingOn: String? = null,
    val dueDate: Long? = null,
    val completedAt: Long? = null,
    val createdAt: Long,
    val updatedAt: Long
)
