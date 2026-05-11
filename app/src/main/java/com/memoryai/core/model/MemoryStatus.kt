package com.memoryai.core.model

enum class MemoryStatus(val jsonKey: String) {
    ACTIVE("active"),
    ARCHIVED("archived"),
    SUPERSEDED("superseded");

    companion object {
        fun fromJson(value: String): MemoryStatus =
            entries.find { it.jsonKey == value.lowercase() } ?: ACTIVE
    }
}
