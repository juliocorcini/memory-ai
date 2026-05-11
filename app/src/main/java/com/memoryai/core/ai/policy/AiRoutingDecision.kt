package com.memoryai.core.ai.policy

data class AiRoutingDecision(
    val target: AiExecutionTarget,
    val reason: String,
    val provider: String? = null,
)
