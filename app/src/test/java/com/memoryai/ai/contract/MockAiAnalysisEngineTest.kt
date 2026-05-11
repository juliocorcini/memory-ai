package com.memoryai.ai.contract

import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.MemoryCategory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class MockAiAnalysisEngineTest {

    @Test
    fun shoppingCommandCreatesPendingBuyActionInPortuguese() = runTest {
        val result = MockAiAnalysisEngine().analyze(
            AiInput.Memory(
                text = "Comprar leite e pão no mercado",
                audioPath = null,
                memoryId = "mem-1",
                currentDateIso = "2026-04-30T00:00:00Z",
                knownPeople = emptyList()
            )
        )

        val segment = result.segments.single()
        assertEquals(MemoryCategory.SHOPPING, segment.category)
        assertFalse(segment.actions.isEmpty())
        assertEquals("buy", segment.actions.single().verb)
        assertEquals(ActionStatus.PENDING, segment.actions.single().status)
    }

    @Test
    fun shoppingCommandCreatesPendingBuyActionInEnglish() = runTest {
        val result = MockAiAnalysisEngine().analyze(
            AiInput.Memory(
                text = "Buy milk and eggs",
                audioPath = null,
                memoryId = "mem-1",
                currentDateIso = "2026-04-30T00:00:00Z",
                knownPeople = emptyList()
            )
        )

        val segment = result.segments.single()
        assertEquals(MemoryCategory.SHOPPING, segment.category)
        assertFalse(segment.actions.isEmpty())
        assertEquals("buy", segment.actions.single().verb)
        assertEquals(ActionStatus.PENDING, segment.actions.single().status)
    }
}
