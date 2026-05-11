package com.memoryai.core.model

enum class ProcessingMode(val jsonKey: String) {
    QUALITY("quality"),
    FAST("fast");

    companion object {
        fun fromJson(value: String): ProcessingMode =
            entries.find { it.jsonKey == value.lowercase() } ?: QUALITY
    }
}
