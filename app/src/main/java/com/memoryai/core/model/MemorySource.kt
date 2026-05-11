package com.memoryai.core.model

enum class MemorySource(val jsonKey: String) {
    VOICE("voice"),
    TEXT("text"),
    SHARE("share"),
    PHOTO("photo");

    companion object {
        fun fromJson(value: String): MemorySource =
            entries.find { it.jsonKey == value.lowercase() } ?: VOICE
    }
}
