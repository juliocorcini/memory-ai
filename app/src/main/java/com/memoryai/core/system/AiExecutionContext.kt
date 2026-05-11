package com.memoryai.core.system

import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory

data class AiExecutionContext(
    val appState: AppLifecycleState,
    val networkState: NetworkState,
    val batteryState: BatteryState,
    val isGemmaReady: Boolean,
    val isWhisperReady: Boolean,
    val isCloudEnabled: Boolean,
    val userMode: AiProcessingMode,
    val memoryCategory: MemoryCategory?,
    val taskType: AiTaskType,
    val textLength: Int,
    val isUserWaiting: Boolean,
)
