package com.memoryai.core.model

data class Person(
    val id: String,
    val name: String,
    val aliases: List<String> = emptyList(),
    val relationship: String? = null,
    val photoUri: String? = null,
    val notes: String? = null,
    val memoryCount: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)
