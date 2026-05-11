package com.memoryai.core.model

enum class MemoryType(val jsonKey: String) {
    STANDARD("standard"),
    SEGMENT("segment"),
    MEETING("meeting"),
    IMPORT("import");

    companion object {
        fun fromJson(value: String): MemoryType =
            entries.find { it.jsonKey == value.lowercase() } ?: STANDARD
    }
}
