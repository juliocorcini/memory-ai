package com.memoryai.core.ai

import android.content.Context
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class TranscriptionResult(
    val text: String,
    val success: Boolean,
    val durationMs: Long = 0,
    val errorMessage: String? = null
)

@Singleton
class WhisperTranscriber @Inject constructor(
    private val modelManager: ModelManager,
    @ApplicationContext private val context: Context
) {

    suspend fun transcribe(audioPath: String): TranscriptionResult = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        Log.d(TAG, "transcribe: path=$audioPath, whisperReady=${modelManager.isWhisperReady}")

        if (!modelManager.isWhisperReady) {
            Log.w(TAG, "transcribe: Whisper not ready, aborting")
            return@withContext TranscriptionResult(
                text = "",
                success = false,
                durationMs = System.currentTimeMillis() - start,
                errorMessage = "Whisper model is not ready"
            )
        }

        val input = File(audioPath)
        if (!input.exists()) {
            Log.w(TAG, "transcribe: file not found at $audioPath")
            return@withContext TranscriptionResult(
                text = "",
                success = false,
                durationMs = System.currentTimeMillis() - start,
                errorMessage = "Audio file not found"
            )
        }
        Log.d(TAG, "transcribe: file size=${input.length()} bytes, ext=${input.extension}")

        val ext = input.extension.lowercase()
        var tempWav: File? = null

        try {
            val wavFile: File = when (ext) {
                "wav" -> input
                "m4a" -> {
                    val out = File(
                        context.cacheDir,
                        "whisper_convert_${System.currentTimeMillis()}.wav"
                    )
                    tempWav = out
                    Log.d(TAG, "transcribe: converting M4A to WAV...")
                    val ok = AudioConverter.convertToWav(input, out)
                    if (!ok) {
                        Log.w(TAG, "transcribe: M4A->WAV conversion failed")
                        return@withContext TranscriptionResult(
                            text = "",
                            success = false,
                            durationMs = System.currentTimeMillis() - start,
                            errorMessage = "Failed to convert audio to WAV"
                        )
                    }
                    Log.d(TAG, "transcribe: conversion OK, WAV size=${out.length()} bytes")
                    out
                }
                else -> {
                    return@withContext TranscriptionResult(
                        text = "",
                        success = false,
                        durationMs = System.currentTimeMillis() - start,
                        errorMessage = "Unsupported audio extension (use .wav or .m4a)"
                    )
                }
            }

            val text = modelManager.whisperTranscribe(wavFile)
            val duration = System.currentTimeMillis() - start
            Log.d(TAG, "transcribe: OK in ${duration}ms, ${text.length} chars: ${text.take(100)}")
            TranscriptionResult(
                text = text,
                success = true,
                durationMs = duration
            )
        } catch (e: Exception) {
            Log.e(TAG, "transcribe: failed", e)
            TranscriptionResult(
                text = "",
                success = false,
                durationMs = System.currentTimeMillis() - start,
                errorMessage = "${e.javaClass.simpleName}: ${e.message}"
            )
        } finally {
            tempWav?.delete()
        }
    }

    companion object {
        private const val TAG = "WhisperTranscriber"
    }
}
