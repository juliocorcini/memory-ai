package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.AiProcessingLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AiProcessingLogDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: AiProcessingLogEntity)

    @Query("SELECT * FROM ai_processing_log ORDER BY created_at DESC LIMIT :limit")
    fun observeRecent(limit: Int = 50): Flow<List<AiProcessingLogEntity>>

    @Query("SELECT * FROM ai_processing_log WHERE memory_id = :memoryId ORDER BY created_at DESC")
    suspend fun getByMemory(memoryId: String): List<AiProcessingLogEntity>

    @Query("SELECT COUNT(*) FROM ai_processing_log WHERE success = 1")
    suspend fun countSuccessful(): Int

    @Query("SELECT AVG(inference_ms) FROM ai_processing_log WHERE success = 1")
    suspend fun averageInferenceMs(): Float?
}
