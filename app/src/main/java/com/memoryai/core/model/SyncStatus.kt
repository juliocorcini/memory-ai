package com.memoryai.core.model

enum class SyncStatus(val jsonKey: String) {
    LOCAL("local"),
    PENDING("pending"),
    SYNCED("synced");

    companion object {
        fun fromJson(value: String): SyncStatus =
            entries.find { it.jsonKey == value.lowercase() } ?: LOCAL
    }
}
