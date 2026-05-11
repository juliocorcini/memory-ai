package com.memoryai.di

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.memoryai.core.common.Constants
import com.memoryai.core.database.AppDatabase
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
import com.memoryai.core.database.migration.Migrations
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase {
        return Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            Constants.DATABASE_NAME
        )
            .addMigrations(*Migrations.ALL)
            .addCallback(object : RoomDatabase.Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    super.onCreate(db)
                    Migrations.createFtsTable(db)
                }
            })
            .build()
    }

    @Provides fun provideMemoryDao(db: AppDatabase): MemoryDao = db.memoryDao()
    @Provides fun provideEntityDao(db: AppDatabase): EntityDao = db.entityDao()
    @Provides fun providePersonDao(db: AppDatabase): PersonDao = db.personDao()
    @Provides fun provideActionItemDao(db: AppDatabase): ActionItemDao = db.actionItemDao()
    @Provides fun provideTimelineEventDao(db: AppDatabase): TimelineEventDao = db.timelineEventDao()
    @Provides fun provideMemoryChainDao(db: AppDatabase): MemoryChainDao = db.memoryChainDao()
    @Provides fun provideTagDao(db: AppDatabase): TagDao = db.tagDao()
    @Provides fun provideCaptureSessionDao(db: AppDatabase): CaptureSessionDao = db.captureSessionDao()
    @Provides fun provideSearchDao(db: AppDatabase): SearchDao = db.searchDao()
    @Provides fun provideSyncQueueDao(db: AppDatabase): SyncQueueDao = db.syncQueueDao()
    @Provides fun provideWeeklyDigestDao(db: AppDatabase): WeeklyDigestDao = db.weeklyDigestDao()
    @Provides fun provideReportDao(db: AppDatabase): ReportDao = db.reportDao()
    @Provides fun provideMeetingChunkDao(db: AppDatabase): MeetingChunkDao = db.meetingChunkDao()
    @Provides fun provideAiProcessingLogDao(db: AppDatabase): AiProcessingLogDao = db.aiProcessingLogDao()
    @Provides fun provideDailyInsightDao(db: AppDatabase): DailyInsightDao = db.dailyInsightDao()
}
