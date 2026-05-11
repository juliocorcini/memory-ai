package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.ActionItemWithMemory
import kotlinx.coroutines.flow.Flow

@Dao
interface ActionItemDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ActionItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ActionItemEntity>)

    @Update
    suspend fun update(item: ActionItemEntity)

    @Query("SELECT * FROM action_items WHERE id = :id")
    suspend fun getById(id: String): ActionItemEntity?

    @Query("SELECT * FROM action_items WHERE memory_id = :memoryId")
    suspend fun getByMemoryId(memoryId: String): List<ActionItemEntity>

    @Query("SELECT * FROM action_items WHERE memory_id = :memoryId")
    fun observeByMemoryId(memoryId: String): Flow<List<ActionItemEntity>>

    @Query(
        """
        SELECT * FROM action_items
        WHERE status IN ('pending', 'in_progress', 'waiting')
        ORDER BY
            CASE status WHEN 'waiting' THEN 2 ELSE 1 END,
            due_date ASC,
            created_at DESC
        """
    )
    fun observePending(): Flow<List<ActionItemEntity>>

    @Query("UPDATE action_items SET status = :status, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE action_items SET status = 'done', completed_at = :completedAt, updated_at = :updatedAt WHERE id = :id")
    suspend fun markDone(id: String, completedAt: Long = System.currentTimeMillis(), updatedAt: Long = System.currentTimeMillis())

    @Query(
        """
        UPDATE action_items
        SET status = 'pending', completed_at = NULL, updated_at = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun markPending(id: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM action_items WHERE memory_id = :memoryId")
    suspend fun deleteByMemoryId(memoryId: String)

    @Query(
        """
        SELECT * FROM action_items
        WHERE status IN ('pending', 'in_progress', 'waiting')
        ORDER BY due_date ASC, created_at DESC
        """
    )
    fun observeAll(): Flow<List<ActionItemEntity>>

    @Query(
        """
        SELECT * FROM action_items
        WHERE due_date IS NOT NULL AND due_date < :now
            AND status IN ('pending', 'in_progress', 'waiting')
        ORDER BY due_date ASC
        """
    )
    fun observeOverdue(now: Long): Flow<List<ActionItemEntity>>

    @Query(
        """
        SELECT a.id, a.memory_id, a.text, a.status, a.due_date, a.completed_at, a.created_at,
               m.processed_text AS memory_text, m.category AS memory_category, m.urgency AS memory_urgency
        FROM action_items a
        LEFT JOIN memories m ON a.memory_id = m.id
        WHERE a.status IN ('pending', 'in_progress', 'waiting')
        ORDER BY a.due_date ASC, a.created_at DESC
        """
    )
    fun observeOpenWithMemory(): Flow<List<ActionItemWithMemory>>

    @Query(
        """
        SELECT a.id, a.memory_id, a.text, a.status, a.due_date, a.completed_at, a.created_at,
               m.processed_text AS memory_text, m.category AS memory_category, m.urgency AS memory_urgency
        FROM action_items a
        LEFT JOIN memories m ON a.memory_id = m.id
        WHERE a.status = 'done'
        ORDER BY a.completed_at DESC, a.created_at DESC
        """
    )
    fun observeDoneWithMemory(): Flow<List<ActionItemWithMemory>>
}
