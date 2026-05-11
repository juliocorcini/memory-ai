package com.memoryai.core.model

data class MeetingChunk(
    val id: String,
    val meetingId: String,
    val chunkIndex: Int,
    val audioPath: String,
    val durationMs: Int,
    val transcript: String? = null,
    val speakersJson: String? = null,
    val processingStatus: ProcessingStatus = ProcessingStatus.PENDING_AI,
    val processedAt: Long? = null,
    val createdAt: Long
)
