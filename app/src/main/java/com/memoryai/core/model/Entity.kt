package com.memoryai.core.model

data class Entity(
    val id: String,
    val memoryId: String,
    val type: EntityType,
    val value: String,
    val normalized: String? = null,
    val startPos: Int? = null,
    val endPos: Int? = null,
    val confidence: Float = 1.0f,
    val createdAt: Long
)
