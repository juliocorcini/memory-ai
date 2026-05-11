package com.memoryai.core.ai

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** UI-facing status for live speech-to-text during capture. */
enum class SttStatus {
    IDLE,
    LISTENING,
    UNAVAILABLE,
    TRANSCRIPTION_UNAVAILABLE,
}

@Singleton
class NativeSpeechRecognizer @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private var recognizer: SpeechRecognizer? = null

    /** Finalized phrases from [RecognitionListener.onResults]; partials are tracked separately. */
    private val committedText = StringBuilder()

    private var partialHypothesis: String = ""

    private var listenLanguageTag: String = ""

    private val mainHandler = Handler(Looper.getMainLooper())
    private var audioErrorRetryRunnable: Runnable? = null
    private var audioErrorRetries: Int = 0
    private var onDeviceTimeoutRunnable: Runnable? = null

    private val _liveText = MutableStateFlow("")
    val liveText: StateFlow<String> = _liveText.asStateFlow()

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _sttStatus = MutableStateFlow(SttStatus.IDLE)
    val sttStatus: StateFlow<SttStatus> = _sttStatus.asStateFlow()

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(languageTag: String = "") {
        if (_isListening.value) return

        cancelAudioRetries()
        listenLanguageTag = languageTag
        audioErrorRetries = 0
        triedOnDevice = false
        usingOnDevice = false
        gotReadyForSpeech = false
        noMatchCountWithoutReady = 0
        committedText.clear()
        partialHypothesis = ""
        emitLiveText()
        _sttStatus.value = SttStatus.IDLE

        if (!isAvailable) {
            Log.w(TAG, "STT unavailable: SpeechRecognizer.isRecognitionAvailable=false on this device")
            _sttStatus.value = SttStatus.UNAVAILABLE
            return
        }

        startListeningInternal(languageTag)
    }

    private fun startListeningInternal(languageTag: String) {
        try {
            recognizer?.destroy()
            recognizer = createRecognizerInstance()
            recognizer?.setRecognitionListener(listener)
            val intent = buildRecognizeIntent(languageTag)
            _isListening.value = true
            recognizer?.startListening(intent)
            if (usingOnDevice) startOnDeviceTimeout()
            Log.d(TAG, "Started listening (lang=${languageTag.ifBlank { "default" }}, triedOnDevice=$triedOnDevice, usingOnDevice=$usingOnDevice)")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer (triedOnDevice=$triedOnDevice)", e)
            if (triedOnDevice && usesOnDeviceRecognizer()) {
                Log.w(TAG, "On-device recognizer threw exception, falling back to network recognizer")
                try {
                    recognizer?.destroy()
                    recognizer = createRecognizerInstance()
                    recognizer?.setRecognitionListener(listener)
                    recognizer?.startListening(buildRecognizeIntent(languageTag))
                    _isListening.value = true
                    Log.d(TAG, "Fallback network recognizer started")
                    return
                } catch (e2: Exception) {
                    Log.e(TAG, "Network recognizer also failed", e2)
                }
            }
            _isListening.value = false
            _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
        }
    }

    private fun usesOnDeviceRecognizer(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    private var triedOnDevice = false
    private var usingOnDevice = false
    private var gotReadyForSpeech = false
    private var noMatchCountWithoutReady = 0
    private var onDeviceFailedThisSession = false

    private fun createRecognizerInstance(): SpeechRecognizer {
        if (!triedOnDevice && !onDeviceFailedThisSession && usesOnDeviceRecognizer()) {
            triedOnDevice = true
            usingOnDevice = true
            Log.i(TAG, ">>> Using createOnDeviceSpeechRecognizer (API 33+)")
            return SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        }
        usingOnDevice = false
        Log.i(TAG, ">>> Using createSpeechRecognizer (network path, triedOnDevice=$triedOnDevice, onDeviceFailed=$onDeviceFailedThisSession)")
        return SpeechRecognizer.createSpeechRecognizer(context)
    }

    private fun startOnDeviceTimeout() {
        cancelOnDeviceTimeout()
        Log.i(TAG, ">>> On-device timeout scheduled: ${ON_DEVICE_TIMEOUT_MS}ms")
        onDeviceTimeoutRunnable = Runnable {
            Log.i(TAG, ">>> On-device timeout FIRED (usingOnDevice=$usingOnDevice, gotReady=$gotReadyForSpeech, listening=${_isListening.value})")
            if (usingOnDevice && !gotReadyForSpeech && _isListening.value) {
                Log.w(TAG, ">>> On-device recognizer timeout — onReadyForSpeech never fired, switching to network")
                switchToNetworkRecognizer()
            }
        }
        mainHandler.postDelayed(onDeviceTimeoutRunnable!!, ON_DEVICE_TIMEOUT_MS)
    }

    private fun cancelOnDeviceTimeout() {
        onDeviceTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        onDeviceTimeoutRunnable = null
    }

    private fun switchToNetworkRecognizer() {
        cancelOnDeviceTimeout()
        Log.w(TAG, ">>> Switching from on-device to network recognizer")
        usingOnDevice = false
        onDeviceFailedThisSession = true
        noMatchCountWithoutReady = 0
        try {
            recognizer?.destroy()
            recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer?.setRecognitionListener(listener)
            recognizer?.startListening(buildRecognizeIntent(listenLanguageTag))
            gotReadyForSpeech = false
            Log.i(TAG, ">>> Network recognizer started after on-device failure")
        } catch (e: Exception) {
            Log.e(TAG, "Network recognizer also failed", e)
            _isListening.value = false
            _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
        }
    }

    private fun buildRecognizeIntent(languageTag: String): Intent =
        Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            if (languageTag.isNotBlank()) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            }
        }

    private fun cancelAudioRetries() {
        audioErrorRetryRunnable?.let { mainHandler.removeCallbacks(it) }
        audioErrorRetryRunnable = null
    }

    private fun scheduleAudioErrorRetry(errorName: String) {
        if (!_isListening.value) return
        if (audioErrorRetries >= MAX_AUDIO_ERROR_RETRIES) {
            if (triedOnDevice && usesOnDeviceRecognizer()) {
                Log.w(TAG, "On-device recognizer exhausted retries, falling back to network recognizer")
                audioErrorRetries = 0
                cancelAudioRetries()
                val r = Runnable {
                    audioErrorRetryRunnable = null
                    if (!_isListening.value) return@Runnable
                    try {
                        recognizer?.destroy()
                        recognizer = createRecognizerInstance()
                        recognizer?.setRecognitionListener(listener)
                        recognizer?.startListening(buildRecognizeIntent(listenLanguageTag))
                        Log.d(TAG, "STT: network fallback issued after on-device failures")
                    } catch (e: Exception) {
                        Log.e(TAG, "STT: network fallback also failed", e)
                        _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
                        _isListening.value = false
                    }
                }
                audioErrorRetryRunnable = r
                mainHandler.postDelayed(r, AUDIO_RETRY_DELAY_MS)
                return
            }
            Log.e(
                TAG,
                "STT unavailable: gave up after $MAX_AUDIO_ERROR_RETRIES retries for $errorName " +
                    "(mic conflict with MediaRecorder or busy recognizer — check device logs)"
            )
            _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
            _isListening.value = false
            audioErrorRetries = 0
            return
        }
        audioErrorRetries++
        Log.w(
            TAG,
            "STT: $errorName — retry $audioErrorRetries/$MAX_AUDIO_ERROR_RETRIES in ${AUDIO_RETRY_DELAY_MS}ms (triedOnDevice=$triedOnDevice)"
        )
        cancelAudioRetries()
        val r = Runnable {
            audioErrorRetryRunnable = null
            if (!_isListening.value) return@Runnable
            try {
                recognizer?.destroy()
                recognizer = createRecognizerInstance()
                recognizer?.setRecognitionListener(listener)
                recognizer?.startListening(buildRecognizeIntent(listenLanguageTag))
                Log.d(TAG, "STT: audio/busy retry issued (startListening, triedOnDevice=$triedOnDevice)")
            } catch (e: Exception) {
                Log.e(TAG, "STT: audio/busy retry failed", e)
                scheduleAudioErrorRetry("RETRY_EXCEPTION")
            }
        }
        audioErrorRetryRunnable = r
        mainHandler.postDelayed(r, AUDIO_RETRY_DELAY_MS)
    }

    fun stop() {
        cancelOnDeviceTimeout()
        cancelAudioRetries()
        try {
            recognizer?.stopListening()
        } catch (_: Exception) {
        }
        _isListening.value = false
        _sttStatus.value = SttStatus.IDLE
    }

    fun destroy() {
        cancelOnDeviceTimeout()
        cancelAudioRetries()
        try {
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
        _isListening.value = false
        _sttStatus.value = SttStatus.IDLE
        committedText.clear()
        partialHypothesis = ""
        audioErrorRetries = 0
        triedOnDevice = false
        usingOnDevice = false
        gotReadyForSpeech = false
        noMatchCountWithoutReady = 0
        _liveText.value = ""
    }

    private fun emitLiveText() {
        val committed = committedText.toString().trimEnd()
        val partial = partialHypothesis.trim()
        _liveText.value = when {
            committed.isEmpty() && partial.isEmpty() -> ""
            committed.isEmpty() -> partial
            partial.isEmpty() -> committed
            else -> "$committed $partial"
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            Log.d(TAG, "onReadyForSpeech (usingOnDevice=$usingOnDevice)")
            cancelOnDeviceTimeout()
            audioErrorRetries = 0
            gotReadyForSpeech = true
            noMatchCountWithoutReady = 0
            _sttStatus.value = SttStatus.LISTENING
        }

        override fun onBeginningOfSpeech() {
            Log.i(TAG, ">>> onBeginningOfSpeech — mic is receiving audio (usingOnDevice=$usingOnDevice)")
        }

        override fun onRmsChanged(rmsdB: Float) {}

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            Log.d(TAG, "onEndOfSpeech — restarting for continuous listening")
            if (_isListening.value) {
                try {
                    recognizer?.startListening(buildRecognizeIntent(listenLanguageTag))
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to restart listening", e)
                    _isListening.value = false
                    _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
                }
            }
        }

        override fun onError(error: Int) {
            val errorName = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "ERROR_AUDIO"
                SpeechRecognizer.ERROR_CLIENT -> "ERROR_CLIENT"
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "ERROR_INSUFFICIENT_PERMISSIONS"
                SpeechRecognizer.ERROR_NETWORK -> "ERROR_NETWORK"
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "ERROR_NETWORK_TIMEOUT"
                SpeechRecognizer.ERROR_NO_MATCH -> "ERROR_NO_MATCH"
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "ERROR_RECOGNIZER_BUSY"
                SpeechRecognizer.ERROR_SERVER -> "ERROR_SERVER"
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "ERROR_SPEECH_TIMEOUT"
                else -> "UNKNOWN($error)"
            }
            Log.w(TAG, "onError: $errorName")

            when (error) {
                SpeechRecognizer.ERROR_AUDIO,
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                    if (_isListening.value) {
                        scheduleAudioErrorRetry(errorName)
                    }
                }
                SpeechRecognizer.ERROR_CLIENT -> {
                    if (_isListening.value && usingOnDevice) {
                        Log.w(TAG, "ERROR_CLIENT with on-device recognizer — switching to network")
                        switchToNetworkRecognizer()
                    } else {
                        Log.w(TAG, "STT: ERROR_CLIENT — stopping recognition")
                        _isListening.value = false
                        _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
                    }
                }
                SpeechRecognizer.ERROR_NO_MATCH,
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                    if (!_isListening.value) return
                    if (usingOnDevice && !gotReadyForSpeech) {
                        noMatchCountWithoutReady++
                        Log.w(TAG, "ERROR_NO_MATCH without onReadyForSpeech (count=$noMatchCountWithoutReady, usingOnDevice=true) — on-device recognizer never started")
                        switchToNetworkRecognizer()
                        return
                    }
                    try {
                        recognizer?.startListening(buildRecognizeIntent(listenLanguageTag))
                    } catch (_: Exception) {
                        _isListening.value = false
                        _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
                    }
                }
                else -> {
                    if (_isListening.value && triedOnDevice && usesOnDeviceRecognizer()) {
                        Log.w(TAG, "STT: $errorName with on-device — falling back to network path")
                        scheduleAudioErrorRetry(errorName)
                    } else {
                        Log.w(TAG, "STT: non-recoverable error $errorName — stopping recognition")
                        _isListening.value = false
                        _sttStatus.value = SttStatus.TRANSCRIPTION_UNAVAILABLE
                    }
                }
            }
        }

        override fun onResults(results: Bundle?) {
            val texts = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = texts?.firstOrNull()?.trim().orEmpty()
            if (best.isNotEmpty()) {
                if (committedText.isNotEmpty()) committedText.append(' ')
                committedText.append(best)
                partialHypothesis = ""
                emitLiveText()
                Log.d(TAG, "onResults: $best")
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val texts = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = texts?.firstOrNull()?.trim().orEmpty()
            Log.i(TAG, ">>> onPartialResults: \"$partial\" (usingOnDevice=$usingOnDevice)")
            if (partial.isNotEmpty()) {
                partialHypothesis = partial
                emitLiveText()
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private companion object {
        private const val TAG = "NativeSpeechRecognizer"
        private const val MAX_AUDIO_ERROR_RETRIES = 3
        private const val AUDIO_RETRY_DELAY_MS = 300L
        private const val ON_DEVICE_TIMEOUT_MS = 1200L
    }
}
