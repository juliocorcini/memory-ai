package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "weekly_digests",
    indices = [Index(value = ["week_start"], orders = [Index.Order.DESC])]
)
data class WeeklyDigestEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "week_start")
    val weekStart: Long,

    @ColumnInfo(name = "week_end")
    val weekEnd: Long,

    val content: String,

    @ColumnInfo(name = "stats_json")
    val statsJson: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
