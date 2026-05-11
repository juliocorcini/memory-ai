package com.memoryai.core.model

enum class Sentiment(val jsonKey: String) {
    POSITIVE("positive"),
    NEGATIVE("negative"),
    NEUTRAL("neutral"),
    ANXIOUS("anxious"),
    EXCITED("excited");

    companion object {
        fun fromJson(value: String): Sentiment =
            entries.find { it.jsonKey == value.lowercase() } ?: NEUTRAL
    }
}
