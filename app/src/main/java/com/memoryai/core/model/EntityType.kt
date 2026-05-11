package com.memoryai.core.model

enum class EntityType(val jsonKey: String) {
    PERSON("person"),
    PLACE("place"),
    AMOUNT("amount"),
    DATE("date"),
    PRODUCT("product"),
    ORGANIZATION("organization"),
    PHONE("phone"),
    EMAIL("email");

    companion object {
        fun fromJson(value: String): EntityType =
            entries.find { it.jsonKey == value.lowercase() } ?: PERSON
    }
}
