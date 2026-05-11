package com.memoryai.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import com.memoryai.core.database.entity.MemoryEntity

@Dao
interface SearchDao {

    @Query(
        """
        SELECT * FROM memories
        WHERE (title LIKE '%' || :query || '%'
            OR raw_text LIKE '%' || :query || '%'
            OR processed_text LIKE '%' || :query || '%'
            OR ocr_text LIKE '%' || :query || '%')
        AND status = 'active' AND deleted_at IS NULL
        ORDER BY created_at DESC
        LIMIT 30
        """
    )
    suspend fun search(query: String): List<MemoryEntity>

    @Query("SELECT COUNT(*) FROM memories WHERE status = 'active' AND deleted_at IS NULL")
    suspend fun getActiveMemoryCount(): Int
}
