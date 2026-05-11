package com.memoryai.core.model

enum class MemoryCategory(val jsonKey: String) {
    TASK("task"),
    IDEA("idea"),
    PERSON("person"),
    EVENT("event"),
    HEALTH("health"),
    FINANCIAL("financial"),
    SHOPPING("shopping"),
    LOCATION("location"),
    LEARNING("learning"),
    GENERAL("general");

    companion object {
        fun fromJson(value: String): MemoryCategory =
            entries.find { it.jsonKey == value.lowercase() } ?: GENERAL
    }
}
