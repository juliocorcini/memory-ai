package com.memoryai.core.model

data class WeeklyDigest(
    val id: String,
    val weekStart: Long,
    val weekEnd: Long,
    val content: String,
    val statsJson: String? = null,
    val createdAt: Long
)
