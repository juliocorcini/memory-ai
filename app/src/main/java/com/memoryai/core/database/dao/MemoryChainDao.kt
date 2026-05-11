package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.MemoryChainEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryChainDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chain: MemoryChainEntity)

    @Query(
        """
        SELECT * FROM memory_chains
        WHERE memory_a_id = :memoryId OR memory_b_id = :memoryId
        ORDER BY confidence DESC
        """
    )
    fun observeForMemory(memoryId: String): Flow<List<MemoryChainEntity>>

    @Query(
        """
        SELECT * FROM memory_chains
        WHERE memory_a_id = :memoryId OR memory_b_id = :memoryId
        ORDER BY confidence DESC
        """
    )
    suspend fun getForMemory(memoryId: String): List<MemoryChainEntity>
}
