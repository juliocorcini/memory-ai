package com.memoryai.di

import android.util.Log
import com.memoryai.ai.contract.AiAnalysisEngine
import com.memoryai.ai.contract.AiAnalysisResult
import com.memoryai.ai.contract.AiInput
import com.memoryai.ai.contract.CloudAiAnalysisEngine
import com.memoryai.ai.contract.GemmaAiAnalysisEngine
import com.memoryai.ai.contract.MockAiAnalysisEngine
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.ai.policy.AiExecutionPolicy
import com.memoryai.core.ai.policy.AiExecutionRunner
import com.memoryai.core.network.MemoryAiApiService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides
    @Singleton
    fun provideAiAnalysisEngine(
        modelManager: ModelManager,
        gemmaEngine: GemmaAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine
    ): AiAnalysisEngine {
        return DelegatingAiAnalysisEngine(modelManager, gemmaEngine, mockEngine)
    }

    @Provides
    @Singleton
    fun provideCloudAiAnalysisEngine(
        apiService: MemoryAiApiService
    ): CloudAiAnalysisEngine {
        return CloudAiAnalysisEngine(apiService)
    }

    @Provides
    @Singleton
    fun provideAiExecutionRunner(
        policy: AiExecutionPolicy,
        gemmaEngine: GemmaAiAnalysisEngine,
        cloudEngine: CloudAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine,
        modelManager: ModelManager,
    ): AiExecutionRunner {
        return AiExecutionRunner(policy, gemmaEngine, cloudEngine, mockEngine, modelManager)
    }
}

class DelegatingAiAnalysisEngine(
    private val modelManager: ModelManager,
    private val gemmaEngine: GemmaAiAnalysisEngine,
    private val mockEngine: MockAiAnalysisEngine
) : AiAnalysisEngine {

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        return if (modelManager.isGemmaReady) {
            Log.i("AiModule", "Using GemmaEngine")
            gemmaEngine.analyze(input)
        } else {
            Log.i("AiModule", "Using MockEngine (fallback)")
            mockEngine.analyze(input)
        }
    }

    override fun isAvailable(): Boolean =
        modelManager.isGemmaReady || mockEngine.isAvailable()
}
