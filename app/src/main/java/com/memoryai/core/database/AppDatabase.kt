package com.memoryai.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.memoryai.core.database.converter.Converters
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.AiProcessingLogDao
import com.memoryai.core.database.dao.CaptureSessionDao
import com.memoryai.core.database.dao.DailyInsightDao
import com.memoryai.core.database.dao.EntityDao
import com.memoryai.core.database.dao.MeetingChunkDao
import com.memoryai.core.database.dao.MemoryChainDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.ReportDao
import com.memoryai.core.database.dao.SearchDao
import com.memoryai.core.database.dao.SyncQueueDao
import com.memoryai.core.database.dao.TagDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.dao.WeeklyDigestDao
import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.AiProcessingLogEntity
import com.memoryai.core.database.entity.CaptureSessionEntity
import com.memoryai.core.database.entity.DailyInsightEntity
import com.memoryai.core.database.entity.EntityEntity
import com.memoryai.core.database.entity.MeetingChunkEntity
import com.memoryai.core.database.entity.MemoryChainEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.MemoryPeopleEntity
import com.memoryai.core.database.entity.MemoryTagEntity
import com.memoryai.core.database.entity.PersonEntity
import com.memoryai.core.database.entity.ReportEntity
import com.memoryai.core.database.entity.SyncQueueEntity
import com.memoryai.core.database.entity.TagEntity
import com.memoryai.core.database.entity.TimelineEventEntity
import com.memoryai.core.database.entity.UserSettingEntity
import com.memoryai.core.database.entity.WeeklyDigestEntity

@Database(
    entities = [
        MemoryEntity::class,
        EntityEntity::class,
        PersonEntity::class,
        MemoryPeopleEntity::class,
        ActionItemEntity::class,
        TimelineEventEntity::class,
        MemoryChainEntity::class,
        TagEntity::class,
        MemoryTagEntity::class,
        CaptureSessionEntity::class,
        WeeklyDigestEntity::class,
        SyncQueueEntity::class,
        UserSettingEntity::class,
        MeetingChunkEntity::class,
        ReportEntity::class,
        AiProcessingLogEntity::class,
        DailyInsightEntity::class
    ],
    version = 6,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun entityDao(): EntityDao
    abstract fun personDao(): PersonDao
    abstract fun actionItemDao(): ActionItemDao
    abstract fun timelineEventDao(): TimelineEventDao
    abstract fun memoryChainDao(): MemoryChainDao
    abstract fun tagDao(): TagDao
    abstract fun captureSessionDao(): CaptureSessionDao
    abstract fun searchDao(): SearchDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun weeklyDigestDao(): WeeklyDigestDao
    abstract fun reportDao(): ReportDao
    abstract fun meetingChunkDao(): MeetingChunkDao
    abstract fun aiProcessingLogDao(): AiProcessingLogDao
    abstract fun dailyInsightDao(): DailyInsightDao
}
