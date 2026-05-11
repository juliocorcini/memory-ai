package com.memoryai.core.model

data class DailyInsight(
    val id: String,
    val batchId: String,
    val cycleKey: String,
    val rank: Int,
    val title: String,
    val body: String,
    val actionLabel: String? = null,
    val sourceMemoryIdsJson: String,
    val inputSignature: String,
    val memoryCount: Int,
    val latestMemoryUpdatedAt: Long,
    val generatedAt: Long,
    val staleAfterAt: Long,
    val expiresAt: Long,
    val dismissedAt: Long? = null
)
