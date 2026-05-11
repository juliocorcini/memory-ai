package com.memoryai.core.model

data class TimelineEvent(
    val id: String,
    val memoryId: String,
    val title: String,
    val eventDate: Long,
    val eventEndDate: Long? = null,
    val isAllDay: Boolean = true,
    val reminderOffset: Int? = null,
    val reminderSent: Boolean = false,
    val status: String = "upcoming",
    val createdAt: Long
)
