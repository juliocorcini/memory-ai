package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.EntityEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EntityDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: EntityEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(entities: List<EntityEntity>)

    @Query("SELECT * FROM entities WHERE memory_id = :memoryId")
    suspend fun getByMemoryId(memoryId: String): List<EntityEntity>

    @Query("SELECT * FROM entities WHERE memory_id = :memoryId")
    fun observeByMemoryId(memoryId: String): Flow<List<EntityEntity>>

    @Query("SELECT * FROM entities WHERE type = :type ORDER BY created_at DESC")
    fun observeByType(type: String): Flow<List<EntityEntity>>

    @Query("DELETE FROM entities WHERE memory_id = :memoryId")
    suspend fun deleteByMemoryId(memoryId: String)
}
