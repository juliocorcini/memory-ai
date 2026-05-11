package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.CaptureSessionEntity

@Dao
interface CaptureSessionDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(session: CaptureSessionEntity)

    @Query("SELECT * FROM capture_sessions WHERE id = :id")
    suspend fun getById(id: String): CaptureSessionEntity?

    @Query("UPDATE capture_sessions SET memory_count = :count WHERE id = :id")
    suspend fun updateMemoryCount(id: String, count: Int)
}
