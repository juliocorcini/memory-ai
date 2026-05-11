package com.memoryai.core.model

enum class AiProcessingMode(val key: String, val displayName: String) {
    BALANCED("balanced", "Balanced (Recommended)"),
    LOCAL_ONLY("local_only", "Local Only"),
    CLOUD_FIRST("cloud_first", "Cloud First"),
    ASK_SENSITIVE("ask_sensitive", "Ask for Sensitive");

    companion object {
        fun fromKey(key: String): AiProcessingMode =
            entries.find { it.key == key } ?: BALANCED
    }
}
