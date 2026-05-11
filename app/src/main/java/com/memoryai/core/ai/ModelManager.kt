package com.memoryai.core.ai

import android.content.Context
import android.os.Debug
import android.util.Log
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import mx.valdora.whisper.WhisperContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

enum class ModelStatus {
    NOT_FOUND,
    LOADING,
    READY,
    ERROR
}

data class AiModelState(
    val gemmaStatus: ModelStatus = ModelStatus.NOT_FOUND,
    val whisperStatus: ModelStatus = ModelStatus.NOT_FOUND,
    val gemmaError: String? = null,
    val whisperError: String? = null,
    val gemmaLoadTimeMs: Long = 0,
    val whisperLoadTimeMs: Long = 0,
    val nativeHeapMb: Long = 0,
    val activeGemmaPath: String? = null,
    val activeWhisperPath: String? = null
)

@Singleton
class ModelManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private val _state = MutableStateFlow(AiModelState())
    val state: StateFlow<AiModelState> = _state.asStateFlow()

    val isGemmaReady: Boolean get() = _state.value.gemmaStatus == ModelStatus.READY
    val isWhisperReady: Boolean get() = _state.value.whisperStatus == ModelStatus.READY

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var whisperContext: WhisperContext? = null

    private val gemmaLoadMutex = Mutex()
    private val whisperLoadMutex = Mutex()

    companion object {
        private const val TAG = "ModelManager"
        const val GEMMA_ADB_PATH = "/data/local/tmp/llm/gemma-4-E2B-it.litertlm"
        const val WHISPER_ADB_PATH = "/data/local/tmp/llm/ggml-base.bin"

        private fun nativeHeapMb(): Long =
            Debug.getNativeHeapAllocatedSize() / (1024L * 1024L)

        private fun conversationConfig(profile: GemmaTaskProfile? = null): ConversationConfig {
            val p = profile ?: GemmaTaskProfile.FULL_ANALYZE
            return ConversationConfig(
                samplerConfig = SamplerConfig(
                    topK = p.topK,
                    topP = p.topP.toDouble(),
                    temperature = p.temperature.toDouble()
                )
            )
        }
    }

    private val internalModelsDir: File
        get() = File(context.filesDir, "ai_models")

    fun resolveGemmaPath(): String? {
        val internalFiles = internalModelsDir.listFiles()?.filter { it.name.endsWith(".litertlm") }
        if (!internalFiles.isNullOrEmpty()) return internalFiles.first().absolutePath
        val adb = File(GEMMA_ADB_PATH)
        if (adb.exists()) return adb.absolutePath
        return null
    }

    fun resolveWhisperPath(): String? {
        val internalFiles = internalModelsDir.listFiles()?.filter {
            it.name.startsWith("ggml-") && it.name.endsWith(".bin")
        }
        if (!internalFiles.isNullOrEmpty()) return internalFiles.first().absolutePath
        val adb = File(WHISPER_ADB_PATH)
        if (adb.exists()) return adb.absolutePath
        return null
    }

    fun gemmaModelExists(): Boolean = resolveGemmaPath() != null

    fun whisperModelExists(): Boolean = resolveWhisperPath() != null

    suspend fun loadGemma() = withContext(Dispatchers.IO) {
        gemmaLoadMutex.withLock {
            val alreadyReady = synchronized(this@ModelManager) {
                engine != null && conversation != null &&
                    _state.value.gemmaStatus == ModelStatus.READY
            }
            if (alreadyReady) {
                _state.update { it.copy(nativeHeapMb = nativeHeapMb()) }
                return@withLock
            }

            val gemmaPath = resolveGemmaPath()
            if (gemmaPath == null) {
                _state.update {
                    it.copy(
                        gemmaStatus = ModelStatus.NOT_FOUND,
                        gemmaError = "Gemma model file not found",
                        nativeHeapMb = nativeHeapMb()
                    )
                }
                Log.w(TAG, "loadGemma: no model found in internal storage or ADB path")
                return@withLock
            }
            Log.d(TAG, "loadGemma: using path=$gemmaPath")

            _state.update {
                it.copy(
                    gemmaStatus = ModelStatus.LOADING,
                    gemmaError = null,
                    nativeHeapMb = nativeHeapMb()
                )
            }

            val start = System.currentTimeMillis()
            try {
                val cacheDirPath = context.cacheDir.absolutePath
                val gpuConfig = EngineConfig(
                    modelPath = gemmaPath,
                    backend = Backend.GPU(),
                    audioBackend = Backend.CPU(),
                    cacheDir = cacheDirPath
                )
                val cpuConfig = EngineConfig(
                    modelPath = gemmaPath,
                    backend = Backend.CPU(),
                    audioBackend = Backend.CPU(),
                    cacheDir = cacheDirPath
                )

                Log.i(TAG, "loadGemma: attempting GPU backend first...")
                val (newEngine, backendUsed) = run {
                    var gpuEngine: Engine? = null
                    try {
                        gpuEngine = Engine(gpuConfig)
                        gpuEngine.initialize()
                        Log.i(TAG, "loadGemma: GPU backend initialized successfully")
                        Pair(gpuEngine, "GPU")
                    } catch (gpuEx: Exception) {
                        runCatching { gpuEngine?.close() }
                        Log.w(TAG, "loadGemma: GPU init failed (${gpuEx.message}), falling back to CPU")
                        val eng = Engine(cpuConfig)
                        eng.initialize()
                        Log.i(TAG, "loadGemma: CPU backend initialized successfully")
                        Pair(eng, "CPU")
                    }
                }

                val newConversation = newEngine.createConversation(conversationConfig())
                val elapsed = System.currentTimeMillis() - start

                synchronized(this@ModelManager) {
                    runCatching { conversation?.close() }
                    runCatching { engine?.close() }
                    engine = newEngine
                    conversation = newConversation
                }

                _state.update {
                    it.copy(
                        gemmaStatus = ModelStatus.READY,
                        gemmaError = null,
                        gemmaLoadTimeMs = elapsed,
                        nativeHeapMb = nativeHeapMb(),
                        activeGemmaPath = gemmaPath
                    )
                }
                Log.i(TAG, "loadGemma: OK in ${elapsed}ms (backend=$backendUsed)")
            } catch (e: Exception) {
                val elapsed = System.currentTimeMillis() - start
                synchronized(this@ModelManager) {
                    runCatching { conversation?.close() }
                    runCatching { engine?.close() }
                    conversation = null
                    engine = null
                }
                val msg = "${e.javaClass.simpleName}: ${e.message}"
                _state.update {
                    it.copy(
                        gemmaStatus = ModelStatus.ERROR,
                        gemmaError = msg,
                        gemmaLoadTimeMs = elapsed,
                        nativeHeapMb = nativeHeapMb()
                    )
                }
                Log.e(TAG, "loadGemma: failed", e)
            }
        }
    }

    suspend fun loadWhisper() = withContext(Dispatchers.IO) {
        whisperLoadMutex.withLock {
            val alreadyReady = synchronized(this@ModelManager) {
                whisperContext != null && _state.value.whisperStatus == ModelStatus.READY
            }
            if (alreadyReady) {
                _state.update { it.copy(nativeHeapMb = nativeHeapMb()) }
                return@withLock
            }

            val whisperPath = resolveWhisperPath()
            if (whisperPath == null) {
                _state.update {
                    it.copy(
                        whisperStatus = ModelStatus.NOT_FOUND,
                        whisperError = "Whisper model file not found",
                        nativeHeapMb = nativeHeapMb()
                    )
                }
                Log.w(TAG, "loadWhisper: no model found in internal storage or ADB path")
                return@withLock
            }
            Log.d(TAG, "loadWhisper: using path=$whisperPath")

            _state.update {
                it.copy(
                    whisperStatus = ModelStatus.LOADING,
                    whisperError = null,
                    nativeHeapMb = nativeHeapMb()
                )
            }

            val start = System.currentTimeMillis()
            try {
                val ctx = WhisperContext(whisperPath)
                val elapsed = System.currentTimeMillis() - start
                synchronized(this@ModelManager) {
                    runCatching { whisperContext?.close() }
                    whisperContext = ctx
                }
                _state.update {
                    it.copy(
                        whisperStatus = ModelStatus.READY,
                        whisperError = null,
                        whisperLoadTimeMs = elapsed,
                        nativeHeapMb = nativeHeapMb(),
                        activeWhisperPath = whisperPath
                    )
                }
                Log.i(TAG, "loadWhisper: OK in ${elapsed}ms")
            } catch (e: Exception) {
                val elapsed = System.currentTimeMillis() - start
                synchronized(this@ModelManager) {
                    runCatching { whisperContext?.close() }
                    whisperContext = null
                }
                val msg = "${e.javaClass.simpleName}: ${e.message}"
                _state.update {
                    it.copy(
                        whisperStatus = ModelStatus.ERROR,
                        whisperError = msg,
                        whisperLoadTimeMs = elapsed,
                        nativeHeapMb = nativeHeapMb()
                    )
                }
                Log.e(TAG, "loadWhisper: failed", e)
            }
        }
    }

    suspend fun loadAll() {
        loadWhisper()
        loadGemma()
    }

    fun resetGemmaConversation() {
        synchronized(this@ModelManager) {
            val eng = engine ?: return
            try {
                conversation?.close()
                conversation = eng.createConversation(conversationConfig())
            } catch (e: Exception) {
                Log.e(TAG, "resetGemmaConversation: failed", e)
            }
        }
    }

    suspend fun gemmaInfer(prompt: String): String = withContext(Dispatchers.IO) {
        val conv = synchronized(this@ModelManager) {
            conversation ?: throw IllegalStateException("Gemma is not initialized")
        }
        val response = conv.sendMessage(prompt)
        response.toString()
    }

    suspend fun gemmaInfer(profile: GemmaTaskProfile, prompt: String): String = withContext(Dispatchers.IO) {
        val eng = synchronized(this@ModelManager) {
            engine ?: throw IllegalStateException("Gemma is not initialized")
        }
        if (profile.resetConversation) {
            synchronized(this@ModelManager) {
                runCatching { conversation?.close() }
                conversation = eng.createConversation(conversationConfig(profile))
            }
        }
        val conv = synchronized(this@ModelManager) {
            conversation ?: throw IllegalStateException("Gemma conversation not available")
        }
        val trimmedPrompt = if (prompt.length > profile.maxInputTokens * 4) {
            Log.w(TAG, "gemmaInfer: trimmed prompt from ${prompt.length} to ${profile.maxInputTokens * 4} chars (profile=${profile.name})")
            prompt.take(profile.maxInputTokens * 4)
        } else {
            prompt
        }
        Log.d(TAG, "gemmaInfer: profile=${profile.name} maxOutput=${profile.maxOutputTokens} temp=${profile.temperature} topK=${profile.topK} promptChars=${trimmedPrompt.length}")
        val startMs = System.currentTimeMillis()
        val response = conv.sendMessage(trimmedPrompt)
        val elapsedMs = System.currentTimeMillis() - startMs
        val result = response.toString()
        Log.d(TAG, "gemmaInfer: completed in ${elapsedMs}ms, responseChars=${result.length}")
        result
    }

    suspend fun whisperTranscribe(audioFile: File): String = withContext(Dispatchers.IO) {
        val ctx = synchronized(this@ModelManager) {
            whisperContext ?: throw IllegalStateException("Whisper is not initialized")
        }
        // TODO: set language=auto when binding supports it
        ctx.transcribe(audioFile)
    }

    fun unloadAll() {
        synchronized(this@ModelManager) {
            runCatching { conversation?.close() }
            conversation = null
            runCatching { engine?.close() }
            engine = null
            runCatching { whisperContext?.close() }
            whisperContext = null
        }
        _state.update {
            AiModelState(nativeHeapMb = nativeHeapMb())
        }
        Log.i(TAG, "unloadAll: complete")
    }
}
