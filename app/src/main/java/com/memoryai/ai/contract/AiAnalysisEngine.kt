package com.memoryai.ai.contract

interface AiAnalysisEngine {
    suspend fun analyze(input: AiInput): AiAnalysisResult
    fun isAvailable(): Boolean
}
