package com.memoryai.core.database.mapper

import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.PersonEntity
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.MemoryStatus
import com.memoryai.core.model.Urgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryMapperTest {

    private val now = System.currentTimeMillis()

    private val sampleEntity = MemoryEntity(
        id = "mem-1",
        rawText = "Buy groceries tomorrow",
        title = "Groceries tomorrow",
        category = "shopping",
        categoryConfidence = 0.95f,
        source = "voice",
        status = "active",
        urgency = "medium",
        hasActions = true,
        createdAt = now,
        updatedAt = now
    )

    @Test
    fun `toDomain maps all fields correctly`() {
        val domain = MemoryMapper.toDomain(sampleEntity)
        assertEquals("mem-1", domain.id)
        assertEquals("Buy groceries tomorrow", domain.rawText)
        assertEquals("Groceries tomorrow", domain.title)
        assertEquals(MemoryCategory.SHOPPING, domain.category)
        assertEquals(0.95f, domain.categoryConfidence)
        assertEquals(MemorySource.VOICE, domain.source)
        assertEquals(MemoryStatus.ACTIVE, domain.status)
        assertEquals(Urgency.MEDIUM, domain.urgency)
        assertEquals(true, domain.hasActions)
    }

    @Test
    fun `round-trip preserves data`() {
        val domain = MemoryMapper.toDomain(sampleEntity)
        val backToEntity = MemoryMapper.toEntity(domain)
        assertEquals(sampleEntity.id, backToEntity.id)
        assertEquals(sampleEntity.rawText, backToEntity.rawText)
        assertEquals(sampleEntity.title, backToEntity.title)
        assertEquals(sampleEntity.category, backToEntity.category)
        assertEquals(sampleEntity.source, backToEntity.source)
        assertEquals(sampleEntity.urgency, backToEntity.urgency)
    }

    @Test
    fun `actionItem mapping round-trip`() {
        val entity = ActionItemEntity(
            id = "act-1",
            memoryId = "mem-1",
            text = "Buy milk",
            status = "pending",
            createdAt = now,
            updatedAt = now
        )
        val domain = MemoryMapper.actionItemToDomain(entity)
        assertEquals("act-1", domain.id)
        assertEquals("Buy milk", domain.text)
        assertEquals(ActionStatus.PENDING, domain.status)

        val back = MemoryMapper.actionItemToEntity(domain)
        assertEquals(entity.id, back.id)
        assertEquals(entity.text, back.text)
        assertEquals(entity.status, back.status)
    }

    @Test
    fun `person mapping handles aliases`() {
        val entity = PersonEntity(
            id = "p-1",
            name = "Ana",
            aliases = "my sister\u001Firmã",
            relationship = "sister",
            createdAt = now,
            updatedAt = now
        )
        val domain = MemoryMapper.personToDomain(entity)
        assertEquals("Ana", domain.name)
        assertEquals(listOf("my sister", "irmã"), domain.aliases)
        assertEquals("sister", domain.relationship)
    }

    @Test
    fun `person mapping handles null aliases`() {
        val entity = PersonEntity(
            id = "p-2",
            name = "Bob",
            aliases = null,
            createdAt = now,
            updatedAt = now
        )
        val domain = MemoryMapper.personToDomain(entity)
        assertEquals(emptyList<String>(), domain.aliases)
    }

    @Test
    fun `toDomain handles null optional fields`() {
        val minimal = MemoryEntity(
            id = "min-1",
            rawText = "test",
            createdAt = now,
            updatedAt = now
        )
        val domain = MemoryMapper.toDomain(minimal)
        assertEquals("", domain.title)
        assertNull(domain.processedText)
        assertNull(domain.intent)
        assertNull(domain.sentiment)
        assertNull(domain.audioPath)
        assertNull(domain.latitude)
    }
}
