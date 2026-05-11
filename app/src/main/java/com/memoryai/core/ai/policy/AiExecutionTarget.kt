package com.memoryai.core.ai.policy

enum class AiExecutionTarget {
    LOCAL,
    CLOUD,
    CLOUD_WITH_LOCAL_FALLBACK,
    LOCAL_WITH_CLOUD_FALLBACK,
    DEFER,
    ASK_USER;
}
