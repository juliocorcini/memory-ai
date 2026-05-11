package com.memoryai.ai.contract

import com.memoryai.core.model.MemorySource

sealed class AiInput {
    data class Memory(
        val text: String?,
        val audioPath: String?,
        val memoryId: String,
        val currentDateIso: String,
        val knownPeople: List<String>,
        val preferredLanguage: String? = null,
        val source: MemorySource? = null,
    ) : AiInput()
}
