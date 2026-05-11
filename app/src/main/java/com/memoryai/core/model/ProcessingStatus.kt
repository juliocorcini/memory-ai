package com.memoryai.core.model

enum class ProcessingStatus(val jsonKey: String) {
    SAVED("saved"),
    PENDING_AI("pending_ai"),
    PROCESSING_LOCAL("processing_local"),
    PROCESSING_CLOUD("processing_cloud"),
    PENDING_CLOUD_CONSENT("pending_cloud_consent"),
    PENDING_RETRY("pending_retry"),
    DONE("done"),
    FAILED("failed");

    companion object {
        fun fromJson(value: String): ProcessingStatus =
            entries.find { it.jsonKey == value.lowercase() } ?: DONE
    }
}
