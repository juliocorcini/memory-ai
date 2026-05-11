package com.memoryai.core.model

enum class MemoryIntent(val jsonKey: String) {
    DO_SOMETHING("do_something"),
    REMEMBER_INFO("remember_info"),
    TRACK_STATUS("track_status"),
    DECIDE("decide"),
    DELEGATE("delegate"),
    EMOTIONAL("emotional"),
    CREATIVE("creative");

    companion object {
        fun fromJson(value: String): MemoryIntent =
            entries.find { it.jsonKey == value.lowercase() } ?: REMEMBER_INFO
    }
}
