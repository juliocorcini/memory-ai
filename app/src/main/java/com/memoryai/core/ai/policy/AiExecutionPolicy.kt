package com.memoryai.core.ai.policy

import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.system.AiExecutionContext
import com.memoryai.core.system.AppLifecycleState
import com.memoryai.core.system.BatteryState
import com.memoryai.core.system.NetworkState
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiExecutionPolicy @Inject constructor() {

    fun decide(ctx: AiExecutionContext): AiRoutingDecision {
        return when (ctx.userMode) {
            AiProcessingMode.LOCAL_ONLY -> decideLocalOnly(ctx)
            AiProcessingMode.CLOUD_FIRST -> decideCloudFirst(ctx)
            AiProcessingMode.ASK_SENSITIVE -> decideAskSensitive(ctx)
            AiProcessingMode.BALANCED -> decideBalanced(ctx)
        }
    }

    private fun decideLocalOnly(ctx: AiExecutionContext): AiRoutingDecision {
        if (canRunLocally(ctx)) {
            return AiRoutingDecision(AiExecutionTarget.LOCAL, "user_chose_local_only")
        }
        return AiRoutingDecision(AiExecutionTarget.DEFER, "local_only_but_model_not_ready")
    }

    private fun decideCloudFirst(ctx: AiExecutionContext): AiRoutingDecision {
        if (ctx.networkState == NetworkState.OFFLINE) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "cloud_first_but_offline")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "cloud_first_offline_no_local")
        }
        return AiRoutingDecision(
            AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
            "user_chose_cloud_first"
        )
    }

    private fun decideAskSensitive(ctx: AiExecutionContext): AiRoutingDecision {
        val balanced = decideBalanced(ctx)
        val isCloudTarget = balanced.target in listOf(
            AiExecutionTarget.CLOUD,
            AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK
        )
        if (isCloudTarget && isSensitiveCategory(ctx.memoryCategory)) {
            return AiRoutingDecision(AiExecutionTarget.ASK_USER, "sensitive_memory_needs_consent")
        }
        return balanced
    }

    private fun decideBalanced(ctx: AiExecutionContext): AiRoutingDecision {
        // Rule 1: No network -> local or defer
        if (ctx.networkState == NetworkState.OFFLINE) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "offline")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "offline_no_local_model")
        }

        // Rule 2: Cloud not enabled -> local
        if (!ctx.isCloudEnabled) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "cloud_disabled_by_user")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "cloud_disabled_no_local_model")
        }

        // Rule 3: OCR -> always local (ML Kit is fast and free)
        if (ctx.taskType == AiTaskType.OCR) {
            return AiRoutingDecision(AiExecutionTarget.LOCAL, "ocr_always_local")
        }

        // Rule 4: Chat/interactive -> cloud first (user is waiting)
        if (ctx.taskType == AiTaskType.CHAT_RESPONSE && ctx.isUserWaiting) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "chat_user_waiting"
            )
        }

        // Rule 5: Battery low -> prefer cloud to save CPU
        if (ctx.batteryState == BatteryState.LOW) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "battery_low_offload_to_cloud"
            )
        }

        // Rule 6: Background + heavy task -> cloud (more reliable)
        if (ctx.appState == AppLifecycleState.BACKGROUND && isHeavyTask(ctx.taskType)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "background_heavy_task"
            )
        }

        // Rule 7: Background + any task -> try local first, cloud fallback
        if (ctx.appState == AppLifecycleState.BACKGROUND) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(
                    AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
                    "background_local_first"
                )
            else
                AiRoutingDecision(
                    AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                    "background_no_local_model"
                )
        }

        // Rule 8: Foreground + local model ready + short text -> local
        if (ctx.appState == AppLifecycleState.FOREGROUND
            && canRunLocally(ctx)
            && ctx.textLength < LONG_TEXT_THRESHOLD
            && !isHeavyTask(ctx.taskType)
        ) {
            return AiRoutingDecision(
                AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
                "foreground_short_text_local"
            )
        }

        // Rule 9: Foreground + heavy task -> cloud
        if (ctx.appState == AppLifecycleState.FOREGROUND && isHeavyTask(ctx.taskType)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "foreground_heavy_task"
            )
        }

        // Rule 10: Foreground + no local model -> cloud
        if (!canRunLocally(ctx)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "no_local_model_available"
            )
        }

        // Rule 11: Default balanced -> local first, cloud fallback
        return AiRoutingDecision(
            AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
            "balanced_default"
        )
    }

    private fun canRunLocally(ctx: AiExecutionContext): Boolean {
        return when (ctx.taskType) {
            AiTaskType.TRANSCRIPTION -> ctx.isWhisperReady
            AiTaskType.OCR -> true
            AiTaskType.SEMANTIC_SEARCH -> true
            else -> ctx.isGemmaReady
        }
    }

    private fun isSensitiveCategory(category: MemoryCategory?): Boolean {
        return category in SENSITIVE_CATEGORIES
    }

    private fun isHeavyTask(taskType: AiTaskType): Boolean {
        return taskType in HEAVY_TASKS
    }

    companion object {
        private const val LONG_TEXT_THRESHOLD = 800

        private val SENSITIVE_CATEGORIES = setOf(
            MemoryCategory.HEALTH,
            MemoryCategory.FINANCIAL,
            MemoryCategory.PERSON,
        )

        private val HEAVY_TASKS = setOf(
            AiTaskType.MEETING_SUMMARY,
            AiTaskType.WEEKLY_DIGEST,
            AiTaskType.SUMMARY,
        )
    }
}
