package com.memoryai.core.ai.policy

import android.util.Log
import com.memoryai.ai.contract.AiInput
import com.memoryai.ai.contract.CloudAiAnalysisEngine
import com.memoryai.ai.contract.GemmaAiAnalysisEngine
import com.memoryai.ai.contract.MockAiAnalysisEngine
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.system.AiExecutionContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiExecutionRunner @Inject constructor(
    private val policy: AiExecutionPolicy,
    private val gemmaEngine: GemmaAiAnalysisEngine,
    private val cloudEngine: CloudAiAnalysisEngine,
    private val mockEngine: MockAiAnalysisEngine,
    private val modelManager: ModelManager,
) {
    suspend fun execute(
        input: AiInput,
        context: AiExecutionContext
    ): AiExecutionResult {
        val decision = policy.decide(context)
        Log.i(TAG, "Decision: ${decision.target} reason=${decision.reason}")

        return when (decision.target) {
            AiExecutionTarget.LOCAL -> executeLocal(input, decision)
            AiExecutionTarget.CLOUD -> executeCloud(input, decision)
            AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK -> executeLocalThenCloud(input, decision)
            AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK -> executeCloudThenLocal(input, decision)
            AiExecutionTarget.DEFER -> AiExecutionResult.Deferred(decision.reason)
            AiExecutionTarget.ASK_USER -> AiExecutionResult.NeedsConsent(decision.reason)
        }
    }

    private suspend fun executeLocal(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        return try {
            val start = System.currentTimeMillis()
            val engineName: String
            val result = if (modelManager.isGemmaReady) {
                engineName = "gemma"
                gemmaEngine.analyze(input)
            } else {
                engineName = "mock"
                mockEngine.analyze(input)
            }
            AiExecutionResult.Success(
                result = result,
                provider = engineName,
                target = "local",
                reason = decision.reason,
                latencyMs = (System.currentTimeMillis() - start).toInt(),
                fallbackCount = 0,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Local execution failed", e)
            AiExecutionResult.Failed(decision.reason, e.message ?: "local_error")
        }
    }

    private suspend fun executeCloud(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        return try {
            val start = System.currentTimeMillis()
            Log.i(TAG, "Attempting cloud execution...")
            val result = cloudEngine.analyze(input)
            val providerName = result.cloudProvider ?: "cloud"
            AiExecutionResult.Success(
                result = result,
                provider = providerName,
                target = "cloud",
                reason = decision.reason,
                latencyMs = (System.currentTimeMillis() - start).toInt(),
                fallbackCount = 0,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Cloud execution failed: ${e.javaClass.simpleName}: ${e.message}", e)
            AiExecutionResult.Failed(decision.reason, "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    private suspend fun executeLocalThenCloud(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        val localResult = executeLocal(input, decision)
        if (localResult is AiExecutionResult.Success) return localResult

        Log.w(TAG, "Local failed, falling back to cloud")
        val cloudResult = executeCloud(input, decision)
        return when (cloudResult) {
            is AiExecutionResult.Success -> cloudResult.copy(
                fallbackCount = 1,
                reason = "${decision.reason}>cloud_fallback"
            )
            else -> cloudResult
        }
    }

    private suspend fun executeCloudThenLocal(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        val cloudResult = executeCloud(input, decision)
        if (cloudResult is AiExecutionResult.Success) return cloudResult

        Log.w(TAG, "Cloud failed, falling back to local")
        val localResult = executeLocal(input, decision)
        return when (localResult) {
            is AiExecutionResult.Success -> localResult.copy(
                fallbackCount = 1,
                reason = "${decision.reason}>local_fallback"
            )
            else -> localResult
        }
    }

    companion object {
        private const val TAG = "AiExecutionRunner"
    }
}
