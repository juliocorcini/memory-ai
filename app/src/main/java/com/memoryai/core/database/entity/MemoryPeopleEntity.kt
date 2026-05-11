package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "memory_people",
    primaryKeys = ["memory_id", "person_id"],
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["person_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("person_id")
    ]
)
data class MemoryPeopleEntity(
    @ColumnInfo(name = "memory_id")
    val memoryId: String,

    @ColumnInfo(name = "person_id")
    val personId: String,

    val role: String? = null
)
