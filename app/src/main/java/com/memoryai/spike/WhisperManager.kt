package com.memoryai.spike

import android.content.Context
import android.os.Debug
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import mx.valdora.whisper.WhisperContext
import java.io.File

class WhisperManager(private val context: Context) {

    private var whisperContext: WhisperContext? = null

    val isInitialized: Boolean get() = whisperContext != null

    companion object {
        private const val MODEL_PATH = "/data/local/tmp/llm/ggml-base.bin"
    }

    fun modelExists(): Boolean = File(MODEL_PATH).exists()

    suspend fun initialize(): SpikeMetrics = withContext(Dispatchers.IO) {
        val heapBefore = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
        val startTime = System.currentTimeMillis()

        try {
            whisperContext = WhisperContext(MODEL_PATH)
            val loadTime = System.currentTimeMillis() - startTime
            val heapAfter = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)

            SpikeMetrics(
                loadTimeMs = loadTime,
                nativeHeapBeforeMb = heapBefore,
                nativeHeapAfterMb = heapAfter,
                peakRamMb = heapAfter - heapBefore,
                success = true
            )
        } catch (e: Exception) {
            SpikeMetrics(
                loadTimeMs = System.currentTimeMillis() - startTime,
                success = false,
                errorMessage = "${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    suspend fun transcribe(audioFile: File): SpikeMetrics = withContext(Dispatchers.IO) {
        val ctx = whisperContext ?: return@withContext SpikeMetrics(
            success = false,
            errorMessage = "Whisper not initialized"
        )

        val heapBefore = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)
        val startTime = System.currentTimeMillis()

        try {
            val text = ctx.transcribe(audioFile)
            val inferenceTime = System.currentTimeMillis() - startTime
            val heapAfter = Debug.getNativeHeapAllocatedSize() / (1024 * 1024)

            SpikeMetrics(
                inferenceTimeMs = inferenceTime,
                nativeHeapBeforeMb = heapBefore,
                nativeHeapAfterMb = heapAfter,
                peakRamMb = heapAfter - heapBefore,
                rawResponse = text,
                success = true
            )
        } catch (e: Exception) {
            SpikeMetrics(
                inferenceTimeMs = System.currentTimeMillis() - startTime,
                success = false,
                errorMessage = "${e.javaClass.simpleName}: ${e.message}"
            )
        }
    }

    fun close() {
        try {
            whisperContext?.close()
            whisperContext = null
        } catch (_: Exception) { }
    }
}
