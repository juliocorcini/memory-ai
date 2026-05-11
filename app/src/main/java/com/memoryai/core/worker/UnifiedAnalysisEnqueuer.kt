package com.memoryai.core.worker

fun interface UnifiedAnalysisEnqueuer {
    fun enqueueUnifiedAnalysis(memoryId: String)
}
