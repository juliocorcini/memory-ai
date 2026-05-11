package com.memoryai.core.ai.policy

import com.memoryai.ai.contract.AiAnalysisResult

sealed class AiExecutionResult {
    data class Success(
        val result: AiAnalysisResult,
        val provider: String,
        val target: String,
        val reason: String,
        val latencyMs: Int,
        val fallbackCount: Int,
    ) : AiExecutionResult()

    data class Failed(
        val reason: String,
        val error: String
    ) : AiExecutionResult()

    data class Deferred(val reason: String) : AiExecutionResult()

    data class NeedsConsent(val reason: String) : AiExecutionResult()
}
