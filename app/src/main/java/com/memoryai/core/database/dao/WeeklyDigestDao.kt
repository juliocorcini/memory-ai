package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.WeeklyDigestEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WeeklyDigestDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(digest: WeeklyDigestEntity)

    @Query("SELECT * FROM weekly_digests ORDER BY week_start DESC")
    fun observeAll(): Flow<List<WeeklyDigestEntity>>

    @Query("SELECT * FROM weekly_digests ORDER BY week_start DESC LIMIT 1")
    suspend fun getLatest(): WeeklyDigestEntity?

    @Query("SELECT * FROM weekly_digests WHERE week_start = :weekStart LIMIT 1")
    suspend fun getByWeekStart(weekStart: Long): WeeklyDigestEntity?

    @Query("DELETE FROM weekly_digests WHERE id = :id")
    suspend fun deleteById(id: String)
}
