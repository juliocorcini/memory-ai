package com.memoryai.core.model

data class CaptureSession(
    val id: String,
    val mode: String,
    val audioPath: String? = null,
    val durationMs: Int? = null,
    val memoryCount: Int = 0,
    val createdAt: Long
)
