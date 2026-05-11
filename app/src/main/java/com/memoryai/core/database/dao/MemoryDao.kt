package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.SkipQueryVerification
import androidx.room.Update
import com.memoryai.core.database.entity.MemoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(memory: MemoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(memories: List<MemoryEntity>)

    @Update
    suspend fun update(memory: MemoryEntity)

    @Query("SELECT * FROM memories WHERE id = :id")
    suspend fun getById(id: String): MemoryEntity?

    @Query("SELECT * FROM memories WHERE id = :id")
    fun observeById(id: String): Flow<MemoryEntity?>

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active' AND deleted_at IS NULL
        ORDER BY COALESCE(
            (SELECT cs.created_at FROM capture_sessions cs WHERE cs.root_memory_id = memories.id),
            (SELECT cs.created_at FROM capture_sessions cs WHERE cs.id = memories.parent_session_id),
            memories.created_at
        ) DESC,
        CASE WHEN memories.parent_session_id IS NOT NULL THEN 1 ELSE 0 END ASC,
        memories.created_at ASC
        LIMIT :limit OFFSET :offset
        """
    )
    fun observeFeed(limit: Int = 50, offset: Int = 0): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active' AND deleted_at IS NULL
        ORDER BY COALESCE(
            (SELECT cs.created_at FROM capture_sessions cs WHERE cs.root_memory_id = memories.id),
            (SELECT cs.created_at FROM capture_sessions cs WHERE cs.id = memories.parent_session_id),
            memories.created_at
        ) DESC,
        CASE WHEN memories.parent_session_id IS NOT NULL THEN 1 ELSE 0 END ASC,
        memories.created_at ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun getFeed(limit: Int = 50, offset: Int = 0): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE category = :category AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        """
    )
    fun observeByCategory(category: String): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM memories
        WHERE urgency = :urgency AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        """
    )
    fun observeByUrgency(urgency: String): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM memories
        WHERE has_actions = 1 AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        """
    )
    fun observeWithActions(): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM memories
        WHERE parent_session_id = :sessionId AND deleted_at IS NULL
        ORDER BY created_at ASC
        """
    )
    suspend fun getBySessionId(sessionId: String): List<MemoryEntity>

    @Query("UPDATE memories SET deleted_at = :timestamp WHERE id = :id")
    suspend fun softDelete(id: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE memories SET status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE memories SET processing_status = :processingStatus, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateProcessingStatus(id: String, processingStatus: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE memories SET raw_text = :rawText, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateRawText(id: String, rawText: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE memories SET raw_text = :rawText, processed_text = NULL, processing_status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateRawTextAndClearProcessed(
        id: String,
        rawText: String,
        status: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("SELECT COUNT(*) FROM memories WHERE status = 'active' AND deleted_at IS NULL")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query(
        """
        SELECT * FROM memories
        WHERE (title LIKE '%' || :query || '%'
            OR raw_text LIKE '%' || :query || '%'
            OR IFNULL(processed_text, '') LIKE '%' || :query || '%')
        AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT 50
        """
    )
    fun searchByText(query: String): Flow<List<MemoryEntity>>

    @SkipQueryVerification
    @Query(
        """
        SELECT * FROM memories
        WHERE rowid IN (SELECT rowid FROM memory_fts WHERE memory_fts MATCH :query)
        AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT 50
        """
    )
    fun searchByFts(query: String): Flow<List<MemoryEntity>>

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active' AND deleted_at IS NULL
            AND created_at BETWEEN :start AND :end
        ORDER BY created_at ASC
        """
    )
    fun observeByDateRange(start: Long, end: Long): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories WHERE deleted_at IS NULL ORDER BY created_at ASC")
    suspend fun getAll(): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active'
            AND deleted_at IS NULL
            AND processing_status = 'done'
            AND (title != '' OR raw_text != '' OR IFNULL(processed_text, '') != '')
        ORDER BY updated_at DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentActiveForInsights(limit: Int = 100): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active'
            AND deleted_at IS NULL
            AND processing_status = 'done'
            AND created_at BETWEEN :startMs AND :endMs
            AND NOT EXISTS (
                SELECT 1 FROM capture_sessions cs
                JOIN memories child ON child.parent_session_id = cs.id
                    AND child.deleted_at IS NULL
                WHERE cs.root_memory_id = memories.id
            )
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    suspend fun getProcessedForDailyInsightsBetween(
        startMs: Long,
        endMs: Long,
        limit: Int
    ): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active'
            AND deleted_at IS NULL
            AND processing_status = 'done'
            AND created_at >= :startMs
            AND NOT EXISTS (
                SELECT 1 FROM capture_sessions cs
                JOIN memories child ON child.parent_session_id = cs.id
                    AND child.deleted_at IS NULL
                WHERE cs.root_memory_id = memories.id
            )
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    suspend fun getRecentProcessedForDailyInsights(
        startMs: Long,
        limit: Int
    ): List<MemoryEntity>

    @Query(
        """
        SELECT COUNT(*) FROM memories
        WHERE status = 'active'
            AND deleted_at IS NULL
            AND processing_status = 'done'
            AND COALESCE(processed_at, updated_at, created_at) > :generatedAt
            AND NOT EXISTS (
                SELECT 1 FROM capture_sessions cs
                JOIN memories child ON child.parent_session_id = cs.id
                    AND child.deleted_at IS NULL
                WHERE cs.root_memory_id = memories.id
            )
        """
    )
    suspend fun countProcessedDailyInsightInputsAfter(generatedAt: Long): Int

    @Query(
        """
        SELECT MAX(COALESCE(processed_at, updated_at, created_at)) FROM memories
        WHERE status = 'active'
            AND deleted_at IS NULL
            AND processing_status = 'done'
            AND COALESCE(processed_at, updated_at, created_at) > :generatedAt
            AND (
                has_actions = 1
                OR urgency IN ('low', 'medium', 'high')
                OR EXISTS (
                    SELECT 1 FROM timeline_events te
                    WHERE te.memory_id = memories.id
                )
            )
            AND NOT EXISTS (
                SELECT 1 FROM capture_sessions cs
                JOIN memories child ON child.parent_session_id = cs.id
                    AND child.deleted_at IS NULL
                WHERE cs.root_memory_id = memories.id
            )
        """
    )
    suspend fun getLatestHighSignalDailyInsightInputAfter(generatedAt: Long): Long?

    @Query(
        """
        SELECT COUNT(*) FROM memories
        WHERE status = 'active'
            AND deleted_at IS NULL
            AND updated_at > :generatedAt
        """
    )
    suspend fun countActiveUpdatedAfter(generatedAt: Long): Int

    @Query(
        """
        SELECT MAX(updated_at) FROM memories
        WHERE status = 'active' AND deleted_at IS NULL
        """
    )
    suspend fun getLatestActiveUpdatedAt(): Long?

    @Query(
        """
        SELECT * FROM memories
        WHERE status = 'active' AND deleted_at IS NULL
        AND created_at >= :startMs AND created_at <= :endMs
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    suspend fun getActiveCreatedBetween(startMs: Long, endMs: Long, limit: Int): List<MemoryEntity>

    @SkipQueryVerification
    @Query(
        """
        SELECT * FROM memories
        WHERE rowid IN (SELECT rowid FROM memory_fts WHERE memory_fts MATCH :query)
        AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    suspend fun searchByFtsOneShot(query: String, limit: Int = 15): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE (title LIKE '%' || :query || '%'
            OR raw_text LIKE '%' || :query || '%'
            OR IFNULL(processed_text, '') LIKE '%' || :query || '%')
        AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    suspend fun searchByTextOneShot(query: String, limit: Int = 15): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE category = :category AND id != :excludeId
        AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT :limit
        """
    )
    suspend fun findSimilarByCategory(category: String, excludeId: String, limit: Int = 5): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE processing_status = 'processing'
        AND updated_at < :cutoffMs
        AND deleted_at IS NULL
        """
    )
    suspend fun getStuckProcessing(cutoffMs: Long): List<MemoryEntity>

    @Query(
        """
        SELECT * FROM memories
        WHERE processing_status = 'failed'
        AND deleted_at IS NULL
        """
    )
    suspend fun getFailedMemories(): List<MemoryEntity>

    @Query("UPDATE memories SET superseded_by = :supersededById, status = 'superseded' WHERE id = :memoryId")
    suspend fun markSuperseded(memoryId: String, supersededById: String)
}
