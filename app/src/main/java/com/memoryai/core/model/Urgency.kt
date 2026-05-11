package com.memoryai.core.model

enum class Urgency(val jsonKey: String) {
    HIGH("high"),
    MEDIUM("medium"),
    LOW("low"),
    NONE("none");

    companion object {
        fun fromJson(value: String): Urgency =
            entries.find { it.jsonKey == value.lowercase() } ?: NONE
    }
}
