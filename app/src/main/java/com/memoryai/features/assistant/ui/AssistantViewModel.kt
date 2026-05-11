package com.memoryai.features.assistant.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.memoryai.core.ai.GemmaTaskProfile
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.ai.NativeSpeechRecognizer
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.common.UuidGenerator
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.network.ChatRequest
import com.memoryai.core.network.MemoryAiApiService
import com.memoryai.R
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChatMessage(
    val id: String,
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis(),
    val sources: List<String> = emptyList(),
    /** Parallel to [sources] labels — empty when unknown. */
    val sourceMemoryIds: List<String> = emptyList(),
)

data class AssistantUiState(
    val messages: List<ChatMessage> = emptyList(),
    val isThinking: Boolean = false,
    val inputText: String = "",
    val isListening: Boolean = false
)

@HiltViewModel
class AssistantViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val memoryDao: MemoryDao,
    private val modelManager: ModelManager,
    private val uuidGenerator: UuidGenerator,
    private val dispatchers: AppDispatchers,
    private val userPreferences: UserPreferences,
    private val apiService: MemoryAiApiService,
    private val nativeSpeechRecognizer: NativeSpeechRecognizer,
) : ViewModel() {

    private fun welcomeMessage(): String =
        if (modelManager.isGemmaReady) {
            context.getString(R.string.assistant_welcome_gemma)
        } else {
            context.getString(R.string.assistant_welcome_basic)
        }

    private val _uiState = MutableStateFlow(
        AssistantUiState(
            messages = listOf(
                ChatMessage(id = "welcome", text = welcomeMessage(), isUser = false)
            )
        )
    )
    val uiState: StateFlow<AssistantUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            nativeSpeechRecognizer.liveText.collect { liveText ->
                if (liveText.isNotBlank()) {
                    _uiState.update { it.copy(inputText = liveText) }
                }
            }
        }
        viewModelScope.launch {
            nativeSpeechRecognizer.isListening.collect { listening ->
                _uiState.update { it.copy(isListening = listening) }
            }
        }
    }

    fun updateInput(text: String) {
        _uiState.update { it.copy(inputText = text) }
    }

    fun sendMessage() {
        val text = _uiState.value.inputText.trim()
        if (text.isEmpty()) return

        val userMsg = ChatMessage(
            id = uuidGenerator.generate(),
            text = text,
            isUser = true
        )
        _uiState.update {
            it.copy(
                messages = it.messages + userMsg,
                inputText = "",
                isThinking = true
            )
        }

        viewModelScope.launch(dispatchers.io) {
            val contextMemories = gatherRelevantMemories(text)
            val sourceLabels = contextMemories.mapIndexed { idx, m ->
                val preview = (m.processedText?.takeIf { it.isNotBlank() } ?: m.rawText).take(80)
                "[${idx + 1}] ${m.category}: $preview"
            }
            val sourceIds = contextMemories.map { it.id }

            val settings = userPreferences.settings.first()
            val canUseCloud = settings.aiProcessingMode != "local_only"
                && settings.cloudFallbackEnabled

            val response = try {
                if (modelManager.isGemmaReady) {
                    val fullPrompt = buildChatPrompt(text, contextMemories)
                    Log.d(TAG, "Using Gemma for chat, prompt length=${fullPrompt.length}")
                    modelManager.gemmaInfer(GemmaTaskProfile.ASSISTANT_RAG, fullPrompt)
                } else if (canUseCloud) {
                    Log.d(TAG, "Using cloud API for chat")
                    val memoryCtx = contextMemories.mapIndexed { idx, m ->
                        "[${idx + 1}] [${m.category}] ${(m.processedText?.takeIf { it.isNotBlank() } ?: m.rawText).take(200)}"
                    }.joinToString("\n")
                    val chatReq = ChatRequest(
                        message = text,
                        memoryContext = memoryCtx,
                        language = settings.preferredLanguage
                    )
                    val apiResponse = apiService.chat(chatReq)
                    if (apiResponse.isSuccessful) {
                        val body = apiResponse.body()
                        Log.i(TAG, "Cloud chat OK: provider=${body?.provider}, latency=${body?.latencyMs}ms")
                        body?.reply ?: "No response from AI."
                    } else {
                        val errorBody = apiResponse.errorBody()?.string()
                        Log.e(TAG, "Cloud chat failed: ${apiResponse.code()} $errorBody")
                        generateLocalResponse(text)
                    }
                } else {
                    generateLocalResponse(text)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Assistant inference failed", e)
                "Sorry, I could not complete that request (${e.message ?: "unknown error"}). Please try again."
            }

            val aiMsg = ChatMessage(
                id = uuidGenerator.generate(),
                text = response,
                isUser = false,
                sources = sourceLabels,
                sourceMemoryIds = sourceIds
            )
            _uiState.update {
                it.copy(
                    messages = it.messages + aiMsg,
                    isThinking = false
                )
            }
        }
    }

    fun startVoiceInput() {
        viewModelScope.launch(dispatchers.io) {
            val language = userPreferences.settings.first().preferredLanguage
                .takeUnless { it == "auto" }
                .orEmpty()
            nativeSpeechRecognizer.start(language)
        }
    }

    fun stopVoiceInput() {
        nativeSpeechRecognizer.stop()
    }

    private suspend fun gatherRelevantMemories(query: String): List<MemoryEntity> {
        val searchResults = try {
            memoryDao.searchByFtsOneShot("$query*", limit = 10)
        } catch (e: Exception) {
            Log.w(TAG, "FTS search failed for assistant, falling back to LIKE", e)
            try {
                memoryDao.searchByTextOneShot(query, limit = 10)
            } catch (e2: Exception) {
                Log.w(TAG, "LIKE search also failed", e2)
                emptyList()
            }
        }

        val recentMemories = try {
            memoryDao.getFeed(limit = 5)
        } catch (e: Exception) {
            emptyList()
        }

        val combined = (searchResults + recentMemories)
            .distinctBy { it.id }
            .take(15)

        Log.d(TAG, "Context: ${searchResults.size} search + ${recentMemories.size} recent = ${combined.size} total")
        return combined
    }

    private fun buildChatPrompt(userQuery: String, contextMemories: List<MemoryEntity>): String {
        return buildString {
            appendLine("You are Memory AI, a helpful personal assistant. You have access to the user's memories for context.")
            appendLine("When your answer relates to a memory, reference it by number (e.g., 'According to memory [1]...').")
            appendLine("Answer in the same language as the user's question.")
            appendLine()
            appendLine("NOTE: Both the user's question and the memory texts below may contain voice transcription errors.")
            appendLine("Infer the correct intended meaning from context rather than interpreting the text literally.")
            appendLine()
            if (contextMemories.isNotEmpty()) {
                appendLine("User's memories:")
                for ((idx, m) in contextMemories.withIndex()) {
                    val text = m.processedText?.takeIf { it.isNotBlank() } ?: m.rawText
                    appendLine("[${idx + 1}] [${m.category}] $text")
                }
                appendLine()
            }
            appendLine("User question: $userQuery")
            appendLine()
            appendLine("Respond naturally and helpfully. If the question relates to the user's memories, cite them by number. If it's a general question, answer it directly.")
        }
    }

    private suspend fun generateLocalResponse(query: String): String {
        val lower = query.lowercase()
        return when {
            lower.contains("how many") || lower.contains("quantas") || lower.contains("count") -> {
                val memories = memoryDao.getAll()
                val active = memories.filter { it.status == "active" && it.deletedAt == null }
                "You have ${active.size} active memories stored. " +
                    "Categories: ${active.groupBy { it.category }.map { "${it.key}: ${it.value.size}" }.joinToString(", ")}."
            }
            lower.contains("pending") || lower.contains("action") || lower.contains("todo") ||
                lower.contains("tarefa") || lower.contains("pendente") -> {
                val memories = memoryDao.getAll()
                val withActions = memories.filter { it.hasActions && it.status == "active" && it.deletedAt == null }
                if (withActions.isEmpty()) {
                    "You don't have any memories flagged with actions right now."
                } else {
                    "Memories with actions:\n" +
                        withActions.take(10).joinToString("\n") { m ->
                            "• ${(m.processedText ?: m.rawText).take(120)}"
                        }
                }
            }
            lower.contains("help") || lower.contains("ajuda") || lower.contains("what can") -> {
                "I can help with:\n" +
                    "• Memory counts and statistics\n" +
                    "• Finding specific memories\n" +
                    "• Action items and pending tasks\n" +
                    "• Searching your saved memories\n\n" +
                    "Load Gemma in Settings > AI Status for full conversational AI."
            }
            else -> {
                val matching = try {
                    memoryDao.searchByFtsOneShot("$query*", limit = 5)
                } catch (_: Exception) {
                    memoryDao.searchByTextOneShot(query, limit = 5)
                }
                if (matching.isNotEmpty()) {
                    "I found ${matching.size} memories related to \"$query\":\n" +
                        matching.joinToString("\n") { m ->
                            "• ${(m.processedText ?: m.rawText).take(80)}..."
                        }
                } else {
                    "I couldn't find specific memories about \"$query\". " +
                        "Try asking about counts, actions, or load AI models for richer help."
                }
            }
        }
    }

    companion object {
        private const val TAG = "AssistantVM"
    }

    override fun onCleared() {
        nativeSpeechRecognizer.destroy()
        super.onCleared()
    }
}
