package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.memoryai.core.database.entity.MemoryTagEntity
import com.memoryai.core.database.entity.TagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(tag: TagEntity)

    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAll(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE name = :name")
    suspend fun getByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemoryTag(link: MemoryTagEntity)

    @Query(
        """
        SELECT t.* FROM tags t
        JOIN memory_tags mt ON t.id = mt.tag_id
        WHERE mt.memory_id = :memoryId
        """
    )
    suspend fun getTagsForMemory(memoryId: String): List<TagEntity>

    @Query("DELETE FROM memory_tags WHERE memory_id = :memoryId AND tag_id = :tagId")
    suspend fun removeMemoryTag(memoryId: String, tagId: String)
}
