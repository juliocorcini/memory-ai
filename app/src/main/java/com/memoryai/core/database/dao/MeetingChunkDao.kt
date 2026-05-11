package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.MeetingChunkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MeetingChunkDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chunk: MeetingChunkEntity)

    @Query("SELECT * FROM meeting_chunks WHERE meeting_id = :meetingId ORDER BY chunk_index ASC")
    fun observeByMeeting(meetingId: String): Flow<List<MeetingChunkEntity>>

    @Query("SELECT * FROM meeting_chunks WHERE meeting_id = :meetingId ORDER BY chunk_index ASC")
    suspend fun getByMeeting(meetingId: String): List<MeetingChunkEntity>

    @Query("UPDATE meeting_chunks SET processing_status = :status, processed_at = :processedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, processedAt: Long)

    @Query("DELETE FROM meeting_chunks WHERE meeting_id = :meetingId")
    suspend fun deleteByMeeting(meetingId: String)
}
