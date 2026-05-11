package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reports",
    indices = [
        Index("report_type"),
        Index(value = ["period_start"], orders = [Index.Order.DESC])
    ]
)
data class ReportEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "report_type")
    val reportType: String,

    @ColumnInfo(name = "period_start")
    val periodStart: Long,

    @ColumnInfo(name = "period_end")
    val periodEnd: Long,

    val title: String,

    @ColumnInfo(name = "content_json")
    val contentJson: String,

    val summary: String? = null,

    @ColumnInfo(name = "memory_count")
    val memoryCount: Int = 0,

    @ColumnInfo(name = "created_at")
    val createdAt: Long
)
