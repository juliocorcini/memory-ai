package com.memoryai.core.model

/** Values for [UserSettings.cloudAudioStrategy] — must match backend `analyze-audio` `strategy`. */
object CloudAudioStrategy {
    const val AUTO = "auto"
    const val GEMINI_MULTIMODAL = "gemini_multimodal"
    const val FAST_SPLIT = "fast_split"

    fun normalize(key: String?): String = when (key) {
        GEMINI_MULTIMODAL, FAST_SPLIT -> key
        else -> AUTO
    }
}
