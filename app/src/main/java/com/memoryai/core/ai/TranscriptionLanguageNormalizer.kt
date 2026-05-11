package com.memoryai.core.ai

import android.util.Log
import com.memoryai.core.datastore.UserPreferences
import com.memoryai.core.language.AppLanguages
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first

@Singleton
class TranscriptionLanguageNormalizer @Inject constructor(
    private val modelManager: ModelManager,
    private val userPreferences: UserPreferences
) {
    suspend fun normalize(transcript: String, source: String): String {
        val original = transcript.trim()
        if (original.isBlank()) return transcript

        val languageTag = preferredLanguageTag()
        val promptLanguage = AppLanguages.promptName(languageTag) ?: return transcript
        if (!modelManager.isGemmaReady) {
            Log.d(TAG, "Skipping $source language normalization: Gemma is not ready")
            return transcript
        }

        return try {
            val corrected = cleanCorrectionOutput(
                modelManager.gemmaInfer(GemmaTaskProfile.LANGUAGE_NORMALIZE, buildCorrectionPrompt(original, promptLanguage)).trim()
            )
            if (isUsableCorrection(original, corrected)) {
                Log.d(TAG, "$source language normalization OK: ${corrected.take(80)}")
                corrected
            } else {
                Log.w(TAG, "$source language normalization discarded unusable output")
                transcript
            }
        } catch (e: Exception) {
            Log.w(TAG, "$source language normalization failed, using original transcript", e)
            transcript
        }
    }

    suspend fun preferredPromptLanguageName(): String? {
        return AppLanguages.promptName(preferredLanguageTag())
    }

    suspend fun preferredAudioLanguageTag(): String? {
        val tag = preferredLanguageTag()
        if (tag == AppLanguages.AUTO) return null
        return tag
    }

    private suspend fun preferredLanguageTag(): String {
        return try {
            AppLanguages.normalizeTag(userPreferences.settings.first().preferredLanguage)
        } catch (_: Exception) {
            AppLanguages.AUTO
        }
    }

    private fun buildCorrectionPrompt(transcript: String, promptLanguage: String): String {
        return """
            You are correcting an automatic speech recognition transcript.

            The speaker intended $promptLanguage.
            The transcript may contain words from another language because the speech model detected the wrong language.

            CRITICAL: Speech-to-text often replaces words with similar-sounding WRONG words.
            You MUST detect and fix these. Examples:
            - "fondo de olvido" or "fundo de olvido" → "fone de ouvido" (headphones)
            - "meia dúzia" → "meia dúzia" (half dozen - keep if correct)
            - "pra sempre" might actually be "presente" depending on context
            Think about what REAL phrase the speaker meant, not what was literally transcribed.
            If a phrase makes no sense in context, find the correct phrase that sounds similar.

            Rewrite the transcript in natural $promptLanguage.
            Fix all misheard words — the output must make logical sense.
            Preserve names, dates, numbers, brands, places, and tasks.
            Do not summarize.
            Do not add information.
            Return only the corrected transcript.

            Transcript:
            "$transcript"
        """.trimIndent()
    }

    private fun cleanCorrectionOutput(raw: String): String {
        var cleaned = raw.trim()
        if (cleaned.startsWith("```")) {
            cleaned = cleaned
                .lineSequence()
                .filterNot { it.trim().startsWith("```") }
                .joinToString("\n")
                .trim()
        }
        return cleaned
            .removeSurrounding("\"")
            .trim()
    }

    private fun isUsableCorrection(original: String, corrected: String): Boolean {
        if (corrected.isBlank()) return false
        val minLength = (original.length / 3).coerceAtLeast(1)
        val maxLength = (original.length * 3).coerceAtLeast(30)
        return corrected.length in minLength..maxLength
    }

    private companion object {
        private const val TAG = "LangNormalizer"
    }
}
