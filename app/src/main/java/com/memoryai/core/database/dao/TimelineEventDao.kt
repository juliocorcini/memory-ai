package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.TimelineEventEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TimelineEventDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: TimelineEventEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(events: List<TimelineEventEntity>)

    @Query(
        """
        SELECT * FROM timeline_events
        WHERE event_date BETWEEN :startOfDay AND :endOfDay AND status != 'done'
        ORDER BY event_date ASC
        """
    )
    fun observeToday(startOfDay: Long, endOfDay: Long): Flow<List<TimelineEventEntity>>

    @Query(
        """
        SELECT * FROM timeline_events
        WHERE reminder_sent = 0 AND status = 'upcoming'
            AND (event_date + reminder_offset * 60000) <= :now
        ORDER BY event_date ASC
        """
    )
    suspend fun getPendingReminders(now: Long): List<TimelineEventEntity>

    @Query("UPDATE timeline_events SET reminder_sent = 1 WHERE id = :id")
    suspend fun markReminderSent(id: String)

    @Query("SELECT * FROM timeline_events WHERE memory_id = :memoryId")
    suspend fun getByMemoryId(memoryId: String): List<TimelineEventEntity>

    @Query(
        """
        SELECT * FROM timeline_events
        WHERE memory_id = :memoryId
        ORDER BY event_date ASC
        """
    )
    fun observeByMemoryId(memoryId: String): Flow<List<TimelineEventEntity>>

    @Query(
        """
        SELECT * FROM timeline_events
        WHERE event_date > :now AND status != 'done'
        ORDER BY event_date ASC
        """
    )
    fun observeUpcoming(now: Long): Flow<List<TimelineEventEntity>>

    @Query(
        """
        SELECT * FROM timeline_events
        WHERE event_date BETWEEN :start AND :end AND status != 'done'
        ORDER BY event_date ASC
        """
    )
    fun observeByDateRange(start: Long, end: Long): Flow<List<TimelineEventEntity>>

    @Query(
        """
        SELECT * FROM timeline_events
        WHERE event_date < :now AND status != 'done'
        ORDER BY event_date ASC
        """
    )
    fun observeOverdue(now: Long): Flow<List<TimelineEventEntity>>

    @Query("DELETE FROM timeline_events WHERE memory_id = :memoryId")
    suspend fun deleteByMemoryId(memoryId: String)

    @Query("UPDATE timeline_events SET status = 'done' WHERE id = :id")
    suspend fun markDone(id: String)

    @Query("UPDATE timeline_events SET event_date = :newDate WHERE id = :id")
    suspend fun snooze(id: String, newDate: Long)
}
