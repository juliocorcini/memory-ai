package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.DailyInsightEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DailyInsightDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(insight: DailyInsightEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(insights: List<DailyInsightEntity>)

    @Query(
        """
        SELECT * FROM daily_insights
        WHERE dismissed_at IS NULL
            AND expires_at > :now
            AND batch_id = (
                SELECT batch_id FROM daily_insights
                WHERE dismissed_at IS NULL
                    AND expires_at > :now
                ORDER BY generated_at DESC
                LIMIT 1
            )
        ORDER BY generated_at DESC, cycle_key DESC, rank ASC
        """
    )
    fun observeActive(now: Long): Flow<List<DailyInsightEntity>>

    @Query(
        """
        SELECT * FROM daily_insights
        WHERE batch_id = (
            SELECT batch_id FROM daily_insights
            ORDER BY generated_at DESC
            LIMIT 1
        )
        ORDER BY rank ASC
        """
    )
    suspend fun getLatestBatch(): List<DailyInsightEntity>

    @Query("SELECT MAX(generated_at) FROM daily_insights")
    suspend fun getLatestGeneratedAt(): Long?

    @Query("SELECT input_signature FROM daily_insights ORDER BY generated_at DESC LIMIT 1")
    suspend fun getLatestInputSignature(): String?

    @Query("UPDATE daily_insights SET dismissed_at = :dismissedAt WHERE id = :id")
    suspend fun dismiss(id: String, dismissedAt: Long = System.currentTimeMillis())

    @Query("UPDATE daily_insights SET dismissed_at = :dismissedAt WHERE batch_id = :batchId")
    suspend fun dismissBatch(batchId: String, dismissedAt: Long = System.currentTimeMillis())
}
