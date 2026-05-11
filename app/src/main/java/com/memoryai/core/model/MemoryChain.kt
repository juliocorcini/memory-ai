package com.memoryai.core.model

data class MemoryChain(
    val id: String,
    val memoryAId: String,
    val memoryBId: String,
    val relationshipType: String,
    val confidence: Float,
    val description: String? = null,
    val createdAt: Long
)
