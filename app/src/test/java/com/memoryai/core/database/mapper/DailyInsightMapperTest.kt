package com.memoryai.core.database.mapper

import com.memoryai.core.database.entity.DailyInsightEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DailyInsightMapperTest {

    @Test
    fun `round-trip preserves insight fields`() {
        val entity = DailyInsightEntity(
            id = "insight-1",
            batchId = "batch-1",
            cycleKey = "2026-04-29",
            rank = 1,
            title = "Follow up today",
            body = "Two recent memories mention open follow-ups.",
            actionLabel = null,
            sourceMemoryIdsJson = """["mem-1","mem-2"]""",
            inputSignature = "sig-1",
            memoryCount = 2,
            latestMemoryUpdatedAt = 1000L,
            generatedAt = 1100L,
            staleAfterAt = 1200L,
            expiresAt = 1300L,
            dismissedAt = null
        )

        val domain = DailyInsightMapper.toDomain(entity)
        val backToEntity = DailyInsightMapper.toEntity(domain)

        assertEquals(entity.id, domain.id)
        assertEquals(entity.title, domain.title)
        assertNull(domain.actionLabel)
        assertEquals(entity, backToEntity)
    }
}
