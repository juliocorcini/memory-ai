package com.memoryai.core.model

enum class AiTaskType(val key: String) {
    TRANSCRIPTION("transcription"),
    CATEGORIZATION("categorization"),
    ENTITY_EXTRACTION("entity_extraction"),
    CHAT_RESPONSE("chat_response"),
    SUMMARY("summary"),
    OCR("ocr"),
    MEETING_SUMMARY("meeting_summary"),
    WEEKLY_DIGEST("weekly_digest"),
    SEMANTIC_SEARCH("semantic_search");
}
