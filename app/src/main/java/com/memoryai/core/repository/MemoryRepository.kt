package com.memoryai.core.repository

import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import kotlinx.coroutines.flow.Flow

interface MemoryRepository {
    fun observeFeed(limit: Int = 50, offset: Int = 0): Flow<List<Memory>>
    suspend fun getById(id: String): Memory?
    suspend fun insert(memory: Memory)
    suspend fun update(memory: Memory)
    suspend fun softDelete(id: String)
    fun observeCount(): Flow<Int>
    fun search(query: String): Flow<List<Memory>>
    fun getByDateRange(start: Long, end: Long): Flow<List<Memory>>
    suspend fun getAll(): List<Memory>
    fun observeByCategory(category: MemoryCategory): Flow<List<Memory>>
}
