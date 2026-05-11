package com.memoryai.spike

import android.content.Context
import android.os.Debug
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class SpikeMetrics(
    val loadTimeMs: Long = 0,
    val inferenceTimeMs: Long = 0,
    val nativeHeapBeforeMb: Long = 0,
    val nativeHeapAfterMb: Long = 0,
    val peakRamMb: Long = 0,
    val rawResponse: String = "",
    val success: Boolean = false,
    val errorMessage: String? = null
)

class GemmaManager(private val context: Context) {

    private var engine: Engine? = null
    private var conversation: Conversation? = null

    val isInitialized: Boolean get() = engine != null && conversation != null

    companion object {
        private const val TAG = "MemoryAI_Spike"
        private const val MODEL_PATH = "/data/local/tmp/llm/gemma-4-E2B-it.litertlm"
    }

    fun modelExists(): Boolean = File(MODEL_PATH).exists()

    suspend fun initialize(): SpikeMetrics = withContext(Dispatchers.IO) {
        val heapBefore = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
        val startTime = System.currentTimeMillis()

        try {
            val config = EngineConfig(
                modelPath = MODEL_PATH,
                backend = Backend.CPU(),
                audioBackend = Backend.CPU(),
                cacheDir = context.cacheDir.absolutePath
            )

            val newEngine = Engine(config)
            newEngine.initialize()
            engine = newEngine

            val convConfig = ConversationConfig(
                samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7)
            )
            conversation = newEngine.createConversation(convConfig)

            val loadTime = System.currentTimeMillis() - startTime
            val heapAfter = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)

            val metrics = SpikeMetrics(
                loadTimeMs = loadTime,
                nativeHeapBeforeMb = heapBefore,
                nativeHeapAfterMb = heapAfter,
                peakRamMb = heapAfter - heapBefore,
                success = true
            )
            Log.i(TAG, "SPIKE_RESULT|INIT|OK|load=${loadTime}ms|heap_before=${heapBefore}MB|heap_after=${heapAfter}MB|delta=${heapAfter - heapBefore}MB")
            metrics
        } catch (e: Exception) {
            Log.e(TAG, "SPIKE_RESULT|INIT|FAIL|${e.javaClass.simpleName}: ${e.message}")
            SpikeMetrics(
                loadTimeMs = System.currentTimeMillis() - startTime,
                success = false,
                errorMessage = "${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    suspend fun sendTextPrompt(prompt: String): SpikeMetrics = withContext(Dispatchers.IO) {
        val conv = conversation ?: return@withContext SpikeMetrics(
            success = false,
            errorMessage = "Engine not initialized"
        )

        val heapBefore = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
        val startTime = System.currentTimeMillis()

        try {
            val response = conv.sendMessage(prompt)
            val inferenceTime = System.currentTimeMillis() - startTime
            val heapAfter = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)

            val responseStr = response.toString()
            Log.i(TAG, "SPIKE_RESULT|TEXT|OK|inference=${inferenceTime}ms|response_len=${responseStr.length}")
            SpikeMetrics(
                inferenceTimeMs = inferenceTime,
                nativeHeapBeforeMb = heapBefore,
                nativeHeapAfterMb = heapAfter,
                peakRamMb = heapAfter - heapBefore,
                rawResponse = responseStr,
                success = true
            )
        } catch (e: Exception) {
            Log.e(TAG, "SPIKE_RESULT|TEXT|FAIL|${e.javaClass.simpleName}: ${e.message}")
            SpikeMetrics(
                inferenceTimeMs = System.currentTimeMillis() - startTime,
                success = false,
                errorMessage = "${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    suspend fun sendAudioPrompt(audioFilePath: String, textPrompt: String): SpikeMetrics =
        withContext(Dispatchers.IO) {
            val conv = conversation ?: return@withContext SpikeMetrics(
                success = false,
                errorMessage = "Engine not initialized"
            )

            val heapBefore = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
            val startTime = System.currentTimeMillis()

            try {
                val contents = Contents.of(
                    Content.AudioFile(audioFilePath),
                    Content.Text(textPrompt)
                )
                val response = conv.sendMessage(contents)
                val inferenceTime = System.currentTimeMillis() - startTime
                val heapAfter = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)

                val responseStr = response.toString()
                Log.i(TAG, "SPIKE_RESULT|AUDIO|OK|inference=${inferenceTime}ms|response_len=${responseStr.length}")
                SpikeMetrics(
                    inferenceTimeMs = inferenceTime,
                    nativeHeapBeforeMb = heapBefore,
                    nativeHeapAfterMb = heapAfter,
                    peakRamMb = heapAfter - heapBefore,
                    rawResponse = responseStr,
                    success = true
                )
            } catch (e: Exception) {
                Log.e(TAG, "SPIKE_RESULT|AUDIO|FAIL|${e.javaClass.simpleName}: ${e.message}")
                SpikeMetrics(
                    inferenceTimeMs = System.currentTimeMillis() - startTime,
                    success = false,
                    errorMessage = "${e.javaClass.simpleName}: ${e.message}"
                )
            }
        }

    fun resetConversation() {
        try {
            conversation?.close()
            conversation = engine?.createConversation(
                ConversationConfig(
                    samplerConfig = SamplerConfig(topK = 40, topP = 0.95, temperature = 0.7)
                )
            )
        } catch (_: Exception) { }
    }

    fun close() {
        try {
            conversation?.close()
            conversation = null
            engine?.close()
            engine = null
        } catch (_: Exception) { }
    }
}
