package com.memoryai.core.model

enum class ActionStatus(val jsonKey: String) {
    PENDING("pending"),
    IN_PROGRESS("in_progress"),
    DONE("done"),
    CANCELLED("cancelled"),
    WAITING("waiting");

    companion object {
        fun fromJson(value: String): ActionStatus =
            entries.find { it.jsonKey == value.lowercase() } ?: PENDING
    }
}
