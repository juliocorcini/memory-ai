package com.memoryai.core.repository

import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.SyncQueueDao
import com.memoryai.core.database.entity.SyncQueueEntity
import com.memoryai.core.database.mapper.MemoryMapper
import com.memoryai.core.model.Memory
import com.memoryai.core.model.MemoryCategory
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject

class MemoryRepositoryImpl @Inject constructor(
    private val memoryDao: MemoryDao,
    private val syncQueueDao: SyncQueueDao,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers,
    private val timelineEventDao: com.memoryai.core.database.dao.TimelineEventDao,
    private val actionItemDao: com.memoryai.core.database.dao.ActionItemDao,
    private val entityDao: com.memoryai.core.database.dao.EntityDao
) : MemoryRepository {
    override fun observeFeed(limit: Int, offset: Int): Flow<List<Memory>> =
        memoryDao.observeFeed(limit, offset).map { entities ->
            entities.map { MemoryMapper.toDomain(it) }
        }

    override suspend fun getById(id: String): Memory? = withContext(dispatchers.io) {
        memoryDao.getById(id)?.let { MemoryMapper.toDomain(it) }
    }

    override suspend fun insert(memory: Memory) = withContext(dispatchers.io) {
        memoryDao.insert(MemoryMapper.toEntity(memory))
        syncQueueDao.insert(
            SyncQueueEntity(
                id = uuidGenerator.generate(),
                entityType = "memories",
                entityId = memory.id,
                operation = "insert",
                payload = "",
                status = "pending",
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun update(memory: Memory) = withContext(dispatchers.io) {
        memoryDao.update(MemoryMapper.toEntity(memory))
        syncQueueDao.insert(
            SyncQueueEntity(
                id = uuidGenerator.generate(),
                entityType = "memories",
                entityId = memory.id,
                operation = "update",
                payload = "",
                status = "pending",
                createdAt = System.currentTimeMillis()
            )
        )
    }

    override suspend fun softDelete(id: String) = withContext(dispatchers.io) {
        timelineEventDao.deleteByMemoryId(id)
        actionItemDao.deleteByMemoryId(id)
        entityDao.deleteByMemoryId(id)
        memoryDao.softDelete(id)
    }

    override fun observeCount(): Flow<Int> = memoryDao.observeCount()

    override fun search(query: String): Flow<List<Memory>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return memoryDao.observeFeed().map { entities ->
                entities.map { MemoryMapper.toDomain(it) }
            }
        }
        return memoryDao.searchByText(trimmed).map { entities ->
            entities.map { MemoryMapper.toDomain(it) }
        }
    }

    override fun getByDateRange(start: Long, end: Long): Flow<List<Memory>> =
        memoryDao.observeByDateRange(start, end).map { entities ->
            entities.map { MemoryMapper.toDomain(it) }
        }

    override suspend fun getAll(): List<Memory> = withContext(dispatchers.io) {
        memoryDao.getAll().map { MemoryMapper.toDomain(it) }
    }

    override fun observeByCategory(category: MemoryCategory): Flow<List<Memory>> =
        memoryDao.observeByCategory(category.jsonKey).map { entities ->
            entities.map { MemoryMapper.toDomain(it) }
        }
}
