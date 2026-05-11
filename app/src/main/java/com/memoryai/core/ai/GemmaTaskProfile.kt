package com.memoryai.core.ai

enum class GemmaTaskProfile(
    val maxInputTokens: Int,
    val maxOutputTokens: Int,
    val temperature: Float,
    val topK: Int,
    val topP: Float,
    val description: String,
    val resetConversation: Boolean = true
) {
    FAST_CLASSIFY(
        maxInputTokens = 512,
        maxOutputTokens = 512,
        temperature = 0.3f,
        topK = 10,
        topP = 0.85f,
        description = "Quick category, urgency, short title"
    ),
    LANGUAGE_NORMALIZE(
        maxInputTokens = 1500,
        maxOutputTokens = 1500,
        temperature = 0.2f,
        topK = 5,
        topP = 0.9f,
        description = "Fix Whisper PT/ES ASR artifacts"
    ),
    FULL_ANALYZE(
        maxInputTokens = 4000,
        maxOutputTokens = 2000,
        temperature = 0.4f,
        topK = 15,
        topP = 0.9f,
        description = "Complete memory analysis with entities, dates, actions"
    ),
    STREAM_SPLIT(
        maxInputTokens = 8000,
        maxOutputTokens = 2000,
        temperature = 0.4f,
        topK = 15,
        topP = 0.9f,
        description = "Split long recording into distinct topic segments"
    ),
    ASSISTANT_RAG(
        maxInputTokens = 6000,
        maxOutputTokens = 900,
        temperature = 0.7f,
        topK = 30,
        topP = 0.92f,
        description = "Chat with memory context (RAG)",
        resetConversation = false
    ),
    REPORT_DIGEST(
        maxInputTokens = 16000,
        maxOutputTokens = 2500,
        temperature = 0.5f,
        topK = 20,
        topP = 0.9f,
        description = "Weekly/monthly digest report"
    ),
    MEETING_CHUNK(
        maxInputTokens = 8000,
        maxOutputTokens = 2000,
        temperature = 0.4f,
        topK = 15,
        topP = 0.88f,
        description = "Analyze meeting audio chunk with speakers"
    ),
    PHOTO_ANALYZE(
        maxInputTokens = 2000,
        maxOutputTokens = 800,
        temperature = 0.4f,
        topK = 15,
        topP = 0.9f,
        description = "Analyze photo OCR text and annotations"
    ),
    ENTITY_EXTRACT(
        maxInputTokens = 2000,
        maxOutputTokens = 600,
        temperature = 0.2f,
        topK = 10,
        topP = 0.85f,
        description = "Extract people, places, organizations, amounts"
    ),
    JSON_REPAIR(
        maxInputTokens = 4000,
        maxOutputTokens = 4000,
        temperature = 0.1f,
        topK = 5,
        topP = 0.8f,
        description = "Repair malformed JSON from previous response"
    ),
    DEEP_ANALYSIS(
        maxInputTokens = 32000,
        maxOutputTokens = 4000,
        temperature = 0.5f,
        topK = 20,
        topP = 0.9f,
        description = "Deep analysis with full 32k context window"
    ),
    SUMMARY_CLASSIFY(
        maxInputTokens = 8000,
        maxOutputTokens = 800,
        temperature = 0.3f,
        topK = 10,
        topP = 0.85f,
        description = "Quick summary + theme categories for long notes (Tier 3 pass 1)",
        resetConversation = true
    ),
    THEME_ANALYZE(
        maxInputTokens = 2000,
        maxOutputTokens = 600,
        temperature = 0.3f,
        topK = 10,
        topP = 0.85f,
        description = "Analyze a single theme from a long note (Tier 3 pass 2, reuses session)",
        resetConversation = false
    );

    companion object {
        fun forTextLength(charCount: Int): GemmaTaskProfile = when {
            charCount < 200 -> FAST_CLASSIFY
            charCount < 800 -> FULL_ANALYZE
            else -> FULL_ANALYZE
        }
    }
}
