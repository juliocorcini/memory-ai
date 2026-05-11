package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "people",
    indices = [
        Index("name"),
        Index(value = ["memory_count"], orders = [Index.Order.DESC])
    ]
)
data class PersonEntity(
    @PrimaryKey
    val id: String,

    val name: String,
    val aliases: String? = null,
    val relationship: String? = null,

    @ColumnInfo(name = "photo_uri")
    val photoUri: String? = null,

    val notes: String? = null,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long
)
