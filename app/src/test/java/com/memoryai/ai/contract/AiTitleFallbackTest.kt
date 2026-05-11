package com.memoryai.ai.contract

import org.junit.Assert.assertEquals
import org.junit.Test

class AiTitleFallbackTest {

    @Test
    fun fromUsesFirstNonBlankCandidate() {
        val title = AiTitleFallback.from("   ", " Comprar fone de ouvido sem fio ")

        assertEquals("Comprar fone de ouvido sem fio", title)
    }

    @Test
    fun fromCollapsesWhitespaceAndCutsAtWordBoundary() {
        val title = AiTitleFallback.from(
            "Comprar    fone de ouvido sem fio com cancelamento de ruido para viagem",
            maxChars = 42
        )

        assertEquals("Comprar fone de ouvido sem fio com", title)
    }

    @Test
    fun fromFallsBackWhenNoCandidateHasText() {
        val title = AiTitleFallback.from(null, "   ")

        assertEquals("Memory", title)
    }

    @Test
    fun fromRemovesGenericPrefix() {
        val title = AiTitleFallback.from("Task: call the dentist")

        assertEquals("call the dentist", title)
    }
}
