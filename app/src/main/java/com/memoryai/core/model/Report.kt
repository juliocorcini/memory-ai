package com.memoryai.core.model

data class Report(
    val id: String,
    val reportType: String,
    val periodStart: Long,
    val periodEnd: Long,
    val title: String,
    val contentJson: String,
    val summary: String? = null,
    val memoryCount: Int = 0,
    val createdAt: Long
)
