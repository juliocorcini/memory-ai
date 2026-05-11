package com.memoryai.spike

import android.Manifest
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.memoryai.ui.theme.MemoryAITheme
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SpikeActivity : ComponentActivity() {

    private var onPermissionResult: ((Boolean) -> Unit)? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        onPermissionResult?.invoke(granted)
    }

    fun requestAudioPermission(callback: (Boolean) -> Unit) {
        onPermissionResult = callback
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MemoryAITheme {
                SpikeScreen(this)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpikeScreen(activity: SpikeActivity? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    val gemmaManager = remember { GemmaManager(context) }
    val whisperManager = remember { WhisperManager(context) }
    val audioRecorder = remember { AudioRecorderHelper(context) }
    var statusLog by remember { mutableStateOf("Phase 0 Technical Spike\n${timestamp()}\n") }
    var isLoading by remember { mutableStateOf(false) }

    fun log(message: String) {
        statusLog += "\n$message"
    }

    DisposableEffect(Unit) {
        onDispose {
            gemmaManager.close()
            whisperManager.close()
        }
    }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Phase 0 Spike") }) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
                .verticalScroll(scrollState)
        ) {
            Text("-- GEMMA 4 E2B --", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))

            SpikeButton(
                label = "0B: Load Gemma 4 E2B",
                enabled = !isLoading,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- Loading Gemma 4 E2B ---")
                        if (!gemmaManager.modelExists()) {
                            log("ERROR: Model not found.")
                            log("Run: adb push gemma-4-E2B-it.litertlm /data/local/tmp/llm/")
                            isLoading = false
                            return@launch
                        }
                        log("Model found. Initializing engine...")
                        val metrics = gemmaManager.initialize()
                        if (metrics.success) {
                            log("OK: Engine loaded in ${metrics.loadTimeMs}ms")
                            log("  Heap: ${metrics.nativeHeapBeforeMb}MB -> ${metrics.nativeHeapAfterMb}MB (delta: ${metrics.peakRamMb}MB)")
                        } else {
                            log("FAIL: ${metrics.errorMessage}")
                        }
                        isLoading = false
                    }
                }
            )

            SpikeButton(
                label = "0B: Text Analysis",
                enabled = !isLoading && gemmaManager.isInitialized,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- Text Analysis ---")
                        val prompt = buildAnalyzeMemoryPrompt(
                            "Buy milk and eggs tomorrow at Walmart. " +
                                "Also call the dentist and schedule an appointment for next week."
                        )
                        log("Sending prompt (${prompt.length} chars)...")
                        val metrics = gemmaManager.sendTextPrompt(prompt)
                        if (metrics.success) {
                            log("OK: Response in ${metrics.inferenceTimeMs}ms")
                            log("  RAM delta: ${metrics.peakRamMb}MB")
                            log("  Response:\n${metrics.rawResponse.take(1200)}")
                        } else {
                            log("FAIL: ${metrics.errorMessage}")
                        }
                        isLoading = false
                    }
                }
            )

            SpikeButton(
                label = "0C: Record 10s + Gemma Audio",
                enabled = !isLoading && gemmaManager.isInitialized,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- 0C: Native Audio Test ---")
                        if (!audioRecorder.hasPermission()) {
                            log("Requesting mic permission...")
                            activity?.requestAudioPermission { granted ->
                                if (!granted) {
                                    statusLog += "\nERROR: Mic permission denied"
                                    isLoading = false
                                }
                            }
                            if (!audioRecorder.hasPermission()) {
                                isLoading = false
                                return@launch
                            }
                        }

                        val wavFile = File(context.cacheDir, "spike_audio_10s.wav")
                        log("Recording 10 seconds...")
                        val recorded = audioRecorder.recordWav(10_000L, wavFile)
                        if (!recorded) {
                            log("FAIL: Could not record audio")
                            isLoading = false
                            return@launch
                        }
                        log("OK: Recorded ${wavFile.length() / 1024}KB")

                        gemmaManager.resetConversation()
                        log("Sending audio to Gemma (native path)...")
                        val prompt = "Transcribe this audio and then analyze it. " +
                            "Return ONLY a JSON with: transcription, summary, and segments " +
                            "with category, intent, urgency, sentiment."
                        val metrics = gemmaManager.sendAudioPrompt(wavFile.absolutePath, prompt)
                        if (metrics.success) {
                            log("OK: Audio response in ${metrics.inferenceTimeMs}ms")
                            log("  RAM delta: ${metrics.peakRamMb}MB")
                            log("  Response:\n${metrics.rawResponse.take(1200)}")
                        } else {
                            log("FAIL: ${metrics.errorMessage}")
                            log("NOTE: Issue #1874 - Gemma 4 audio via Kotlin API may have limitations")
                        }
                        isLoading = false
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("-- WHISPER.CPP --", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))

            SpikeButton(
                label = "0D: Load Whisper (base)",
                enabled = !isLoading,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- Loading Whisper base ---")
                        if (!whisperManager.modelExists()) {
                            log("ERROR: ggml-base.bin not found.")
                            log("Run: adb push ggml-base.bin /data/local/tmp/llm/")
                            isLoading = false
                            return@launch
                        }
                        val metrics = whisperManager.initialize()
                        if (metrics.success) {
                            log("OK: Whisper loaded in ${metrics.loadTimeMs}ms")
                            log("  Heap: ${metrics.nativeHeapBeforeMb}MB -> ${metrics.nativeHeapAfterMb}MB (delta: ${metrics.peakRamMb}MB)")
                        } else {
                            log("FAIL: ${metrics.errorMessage}")
                        }
                        isLoading = false
                    }
                }
            )

            SpikeButton(
                label = "0D: Record 10s + Whisper Transcribe",
                enabled = !isLoading && whisperManager.isInitialized,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- 0D: Whisper Transcription Test ---")
                        if (!audioRecorder.hasPermission()) {
                            log("ERROR: Mic permission required")
                            isLoading = false
                            return@launch
                        }
                        val wavFile = File(context.cacheDir, "spike_whisper_10s.wav")
                        log("Recording 10 seconds...")
                        val recorded = audioRecorder.recordWav(10_000L, wavFile)
                        if (!recorded) {
                            log("FAIL: Could not record")
                            isLoading = false
                            return@launch
                        }
                        log("OK: Recorded ${wavFile.length() / 1024}KB")
                        log("Transcribing with Whisper...")
                        val metrics = whisperManager.transcribe(wavFile)
                        if (metrics.success) {
                            log("OK: Transcribed in ${metrics.inferenceTimeMs}ms")
                            log("  RAM delta: ${metrics.peakRamMb}MB")
                            log("  Text: ${metrics.rawResponse}")
                        } else {
                            log("FAIL: ${metrics.errorMessage}")
                        }
                        isLoading = false
                    }
                }
            )

            SpikeButton(
                label = "0D: Whisper -> Gemma Pipeline",
                enabled = !isLoading && whisperManager.isInitialized && gemmaManager.isInitialized,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- 0D: Whisper + Gemma Pipeline ---")
                        val wavFile = File(context.cacheDir, "spike_whisper_10s.wav")
                        if (!wavFile.exists()) {
                            log("Record audio first (button above)")
                            isLoading = false
                            return@launch
                        }
                        log("Transcribing with Whisper...")
                        val whisperMetrics = whisperManager.transcribe(wavFile)
                        if (!whisperMetrics.success) {
                            log("FAIL (Whisper): ${whisperMetrics.errorMessage}")
                            isLoading = false
                            return@launch
                        }
                        log("OK: Whisper -> \"${whisperMetrics.rawResponse.take(200)}\" (${whisperMetrics.inferenceTimeMs}ms)")

                        gemmaManager.resetConversation()
                        val prompt = buildAnalyzeMemoryPrompt(whisperMetrics.rawResponse)
                        log("Analyzing with Gemma...")
                        val gemmaMetrics = gemmaManager.sendTextPrompt(prompt)
                        if (gemmaMetrics.success) {
                            log("OK: Pipeline complete")
                            log("  Whisper: ${whisperMetrics.inferenceTimeMs}ms | Gemma: ${gemmaMetrics.inferenceTimeMs}ms")
                            log("  Total: ${whisperMetrics.inferenceTimeMs + gemmaMetrics.inferenceTimeMs}ms")
                            log("  Response:\n${gemmaMetrics.rawResponse.take(1200)}")
                            val validation = ContractValidator.validateAnalyzeMemory(gemmaMetrics.rawResponse)
                            log("  Contract: ${if (validation.valid) "PASS" else "FAIL"} - ${validation.summary}")
                        } else {
                            log("FAIL (Gemma): ${gemmaMetrics.errorMessage}")
                        }
                        isLoading = false
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))
            Text("-- CONTRACT VALIDATION --", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))

            SpikeButton(
                label = "0E: Function Calling (5 fixtures)",
                enabled = !isLoading && gemmaManager.isInitialized,
                onClick = {
                    isLoading = true
                    scope.launch {
                        log("--- 0E: Contract Validation (5 fixtures) ---")
                        val testInputs = listOf(
                            "Buy milk and eggs tomorrow at Walmart",
                            "Call the dentist tomorrow morning, it's urgent",
                            "My sister Ana's birthday is next week, she likes Natura perfume",
                            "Meeting with Rita at 3pm about Q3 hiring budget",
                            "I had a headache again after drinking coffee late"
                        )
                        var validCount = 0
                        var totalInferenceMs = 0L
                        for ((i, input) in testInputs.withIndex()) {
                            gemmaManager.resetConversation()
                            log("Test ${i + 1}/5: \"${input.take(50)}\"")
                            val prompt = buildAnalyzeMemoryPrompt(input)
                            val metrics = gemmaManager.sendTextPrompt(prompt)
                            if (metrics.success) {
                                totalInferenceMs += metrics.inferenceTimeMs
                                val result = ContractValidator.validateAnalyzeMemory(metrics.rawResponse)
                                if (result.valid) validCount++
                                log("  ${if (result.valid) "PASS" else "FAIL"} (${metrics.inferenceTimeMs}ms) ${result.summary}")
                                if (!result.valid) {
                                    result.errors.take(3).forEach { log("    -> $it") }
                                }
                            } else {
                                log("  ERROR: ${metrics.errorMessage}")
                            }
                        }
                        log("\n=== RESULTS ===")
                        log("JSON validity: $validCount/5 (${validCount * 20}%)")
                        log("Avg inference: ${totalInferenceMs / 5}ms")
                        log("Target: >=90% => ${if (validCount >= 5) "PASS" else if (validCount >= 4) "MARGINAL" else "FAIL"}")
                        isLoading = false
                    }
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (isLoading) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(modifier = Modifier.height(8.dp))
            }

            Text(
                text = statusLog,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    LaunchedEffect(statusLog) {
        scrollState.animateScrollTo(scrollState.maxValue)
    }
}

@Composable
private fun SpikeButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Text(label)
    }
}

private fun timestamp(): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())

private fun buildAnalyzeMemoryPrompt(userText: String): String {
    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    val dayName = SimpleDateFormat("EEEE", Locale.US).format(Date())
    return """
You are a personal memory assistant. Analyze the user's note and extract structured information.

You MUST respond ONLY with a JSON object matching this exact schema (no markdown, no explanation, just the JSON):
{
  "transcription": "<cleaned text>",
  "is_single_topic": <true or false>,
  "summary": "<one sentence summary>",
  "segments": [
    {
      "text": "<segment text>",
      "category": "<one of: task, idea, person, event, health, financial, shopping, location, learning, general>",
      "category_confidence": <0.0 to 1.0>,
      "intent": "<one of: do_something, remember_info, track_status, decide, delegate, emotional, creative>",
      "urgency": "<one of: high, medium, low, none>",
      "sentiment": "<one of: positive, negative, neutral, anxious, excited>",
      "actions": [{"text": "<action>", "verb": "<verb>", "status": "pending", "assigned_to": null, "due_date": null}],
      "entities": {"people": [], "places": [], "amounts": [], "products": [], "organizations": []},
      "dates": [{"original_text": "<text>", "resolved_date": "<YYYY-MM-DD>", "resolved_time": null, "is_all_day": true, "reminder_suggested": false}],
      "follow_up_suggestions": []
    }
  ]
}

Current date: $today
Day: $dayName

User note: "$userText"
""".trimIndent()
}
