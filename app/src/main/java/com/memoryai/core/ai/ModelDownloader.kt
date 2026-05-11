package com.memoryai.core.ai

import android.content.Context
import android.os.StatFs
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

data class DownloadableModel(
    val id: String,
    val displayName: String,
    val description: String,
    val fileName: String,
    val url: String,
    val sizeBytes: Long,
    val type: ModelType,
    val recommended: Boolean = false,
    val minRamMb: Int = 0,
    val sha256: String? = null,
    val repoId: String? = null,
    val format: String = "",
    val capabilities: List<String> = emptyList(),
    val license: String = "apache-2.0"
)

enum class ModelType { WHISPER, GEMMA }

data class DownloadProgress(
    val modelId: String,
    val bytesDownloaded: Long = 0,
    val totalBytes: Long = 0,
    val isDownloading: Boolean = false,
    val isComplete: Boolean = false,
    val error: String? = null,
    val stage: String = ""
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) bytesDownloaded.toFloat() / totalBytes.toFloat() else 0f
}

@Singleton
class ModelDownloader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _progress = MutableStateFlow<Map<String, DownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<String, DownloadProgress>> = _progress.asStateFlow()

    val modelsDir: File
        get() = File(context.filesDir, "ai_models").also { it.mkdirs() }

    fun getModelFile(model: DownloadableModel): File =
        File(modelsDir, model.fileName)

    fun isModelDownloaded(model: DownloadableModel): Boolean {
        val file = getModelFile(model)
        return file.exists() && file.length() > 0
    }

    fun getDownloadedSize(model: DownloadableModel): Long {
        val file = getModelFile(model)
        return if (file.exists()) file.length() else 0L
    }

    fun deleteModel(model: DownloadableModel): Boolean {
        val file = getModelFile(model)
        val partFile = File(file.parentFile, "${file.name}.part")
        partFile.delete()
        val deleted = file.delete()
        Log.d(TAG, "deleteModel: ${model.id} -> $deleted")
        return deleted
    }

    fun cancelDownload(modelId: String) {
        _progress.value = _progress.value + (modelId to DownloadProgress(
            modelId = modelId,
            isDownloading = false,
            error = "Cancelled"
        ))
    }

    fun getAvailableDiskSpaceBytes(): Long {
        return try {
            val stat = StatFs(modelsDir.absolutePath)
            stat.availableBlocksLong * stat.blockSizeLong
        } catch (e: Exception) {
            Long.MAX_VALUE
        }
    }

    suspend fun downloadModel(
        model: DownloadableModel,
        onProgress: (suspend (percent: Int, stage: String) -> Unit)? = null
    ): Boolean = withContext(Dispatchers.IO) {
        if (model.url.isBlank()) {
            Log.w(TAG, "downloadModel: no URL for ${model.id}")
            updateProgress(model.id, error = "No download URL available")
            return@withContext false
        }

        val freeSpace = getAvailableDiskSpaceBytes()
        val requiredSpace = model.sizeBytes + SPACE_BUFFER_BYTES
        if (freeSpace < requiredSpace) {
            val freeMb = freeSpace / (1024 * 1024)
            val requiredMb = requiredSpace / (1024 * 1024)
            Log.w(TAG, "downloadModel: not enough space. Free=${freeMb}MB, required=${requiredMb}MB")
            updateProgress(model.id, error = "Not enough storage space (${freeMb}MB free, ${requiredMb}MB needed)")
            return@withContext false
        }

        val file = getModelFile(model)
        val partFile = File(file.parentFile, "${file.name}.part")
        Log.d(TAG, "downloadModel: ${model.id} from ${model.url}")

        updateProgress(model.id, isDownloading = true, totalBytes = model.sizeBytes, stage = "Connecting...")

        try {
            var currentUrl = model.url
            var redirectCount = 0

            while (redirectCount < MAX_REDIRECTS) {
                val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", USER_AGENT)
                }
                connection.connect()

                val code = connection.responseCode
                if (code in 301..303 || code == 307 || code == 308) {
                    val location = connection.getHeaderField("Location")
                    connection.disconnect()
                    if (location.isNullOrBlank()) {
                        throw IllegalStateException("Redirect without Location header")
                    }
                    currentUrl = location
                    redirectCount++
                    continue
                }

                if (code != HttpURLConnection.HTTP_OK) {
                    connection.disconnect()
                    throw IllegalStateException("HTTP $code from server")
                }

                val totalBytes = if (connection.contentLengthLong > 0) {
                    connection.contentLengthLong
                } else {
                    model.sizeBytes
                }

                updateProgress(model.id, isDownloading = true, totalBytes = totalBytes, stage = "Downloading...")

                connection.inputStream.use { input ->
                    FileOutputStream(partFile).use { output ->
                        val buffer = ByteArray(BUFFER_SIZE)
                        var bytesRead: Int
                        var downloaded = 0L

                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            currentCoroutineContext().ensureActive()

                            val currentProgress = _progress.value[model.id]
                            if (currentProgress?.error == "Cancelled") {
                                partFile.delete()
                                return@withContext false
                            }

                            output.write(buffer, 0, bytesRead)
                            downloaded += bytesRead

                            if (downloaded % PROGRESS_UPDATE_INTERVAL < BUFFER_SIZE) {
                                val percent = if (totalBytes > 0) {
                                    (downloaded * 100 / totalBytes).toInt().coerceIn(0, 100)
                                } else 0
                                updateProgress(
                                    model.id,
                                    bytesDownloaded = downloaded,
                                    totalBytes = totalBytes,
                                    isDownloading = true,
                                    stage = "Downloading..."
                                )
                                try {
                                    onProgress?.invoke(percent, "Downloading...")
                                } catch (_: Exception) { }
                            }
                        }
                    }
                }
                connection.disconnect()
                break
            }

            if (!partFile.exists() || partFile.length() == 0L) {
                throw IllegalStateException("Download produced empty file")
            }

            if (model.sha256 != null) {
                updateProgress(model.id, isDownloading = true, stage = "Verifying integrity...",
                    bytesDownloaded = partFile.length(), totalBytes = partFile.length())
                val actualHash = computeSha256(partFile)
                if (!actualHash.equals(model.sha256, ignoreCase = true)) {
                    partFile.delete()
                    throw IllegalStateException("SHA256 mismatch: expected ${model.sha256}, got $actualHash")
                }
                Log.d(TAG, "SHA256 verified for ${model.id}")
            }

            if (file.exists()) file.delete()
            if (!partFile.renameTo(file)) {
                throw IllegalStateException("Failed to rename .part file to final name")
            }

            updateProgress(
                model.id,
                bytesDownloaded = file.length(),
                totalBytes = file.length(),
                isDownloading = false,
                isComplete = true,
                stage = "Complete"
            )
            Log.d(TAG, "downloadModel: ${model.id} complete, size=${file.length()}")
            true
        } catch (e: CancellationException) {
            partFile.delete()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "downloadModel: ${model.id} failed", e)
            partFile.delete()
            updateProgress(model.id, isDownloading = false, error = "${e.javaClass.simpleName}: ${e.message}")
            false
        }
    }

    private fun updateProgress(
        modelId: String,
        bytesDownloaded: Long = 0,
        totalBytes: Long = 0,
        isDownloading: Boolean = false,
        isComplete: Boolean = false,
        error: String? = null,
        stage: String = ""
    ) {
        _progress.value = _progress.value + (modelId to DownloadProgress(
            modelId = modelId,
            bytesDownloaded = bytesDownloaded,
            totalBytes = totalBytes,
            isDownloading = isDownloading,
            isComplete = isComplete,
            error = error,
            stage = stage
        ))
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered(BUFFER_SIZE).use { input ->
            val buffer = ByteArray(BUFFER_SIZE)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val TAG = "ModelDownloader"
        private const val BUFFER_SIZE = 32_768
        private const val PROGRESS_UPDATE_INTERVAL = 512 * 1024L
        private const val CONNECT_TIMEOUT_MS = 30_000
        private const val READ_TIMEOUT_MS = 120_000
        private const val MAX_REDIRECTS = 10
        private const val SPACE_BUFFER_BYTES = 100 * 1024 * 1024L
        private const val USER_AGENT = "MemoryAI/1.0 (Android)"

        val AVAILABLE_MODELS = listOf(
            DownloadableModel(
                id = "whisper-tiny",
                displayName = "Whisper Tiny",
                description = "Fastest, lowest accuracy. Good for quick notes on low-RAM devices. ~75 MB download, ~100 MB RAM at inference.",
                fileName = "ggml-tiny.bin",
                url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-tiny.bin",
                sizeBytes = 75_000_000L,
                type = ModelType.WHISPER,
                minRamMb = 2048,
                repoId = "ggerganov/whisper.cpp",
                format = "ggml-bin",
                capabilities = listOf("speech-to-text")
            ),
            DownloadableModel(
                id = "whisper-base",
                displayName = "Whisper Base",
                description = "Balanced speed and accuracy for most devices. ~142 MB download, ~190 MB RAM at inference.",
                fileName = "ggml-base.bin",
                url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-base.bin",
                sizeBytes = 142_000_000L,
                type = ModelType.WHISPER,
                recommended = true,
                minRamMb = 3072,
                repoId = "ggerganov/whisper.cpp",
                format = "ggml-bin",
                capabilities = listOf("speech-to-text")
            ),
            DownloadableModel(
                id = "whisper-small",
                displayName = "Whisper Small",
                description = "Best multilingual accuracy. Ideal for devices with 6+ GB RAM. ~466 MB download, ~600 MB RAM at inference.",
                fileName = "ggml-small.bin",
                url = "https://huggingface.co/ggerganov/whisper.cpp/resolve/main/ggml-small.bin",
                sizeBytes = 466_000_000L,
                type = ModelType.WHISPER,
                minRamMb = 4096,
                repoId = "ggerganov/whisper.cpp",
                format = "ggml-bin",
                capabilities = listOf("speech-to-text", "multilingual")
            ),
            DownloadableModel(
                id = "gemma-4-e2b",
                displayName = "Gemma 4 E2B",
                description = "Efficient LLM for categorization, analysis, and assistant. Best balance of speed and quality. ~2.58 GB download, 6+ GB RAM. GPU accelerated.",
                fileName = "gemma-4-E2B-it.litertlm",
                url = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
                sizeBytes = 2_770_000_000L,
                type = ModelType.GEMMA,
                recommended = true,
                minRamMb = 6144,
                sha256 = "ab7838cdfc8f77e54d8ca45eadceb20452d9f01e4bfade03e5dce27911b27e42",
                repoId = "litert-community/gemma-4-E2B-it-litert-lm",
                format = "litertlm",
                capabilities = listOf("text", "function-calling", "categorization", "analysis", "assistant")
            ),
            DownloadableModel(
                id = "gemma-4-e4b",
                displayName = "Gemma 4 E4B",
                description = "Premium LLM with higher accuracy. Better for complex analysis, meetings, and reports. ~3.65 GB download, 8+ GB RAM. GPU accelerated.",
                fileName = "gemma-4-E4B-it.litertlm",
                url = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
                sizeBytes = 3_654_467_584L,
                type = ModelType.GEMMA,
                minRamMb = 8192,
                sha256 = "f335f2bfd1b758dc6476db16c0f41854bd6237e2658d604cbe566bcefd00a7bc",
                repoId = "litert-community/gemma-4-E4B-it-litert-lm",
                format = "litertlm",
                capabilities = listOf("text", "function-calling", "categorization", "analysis", "assistant", "vision")
            )
        )

        val WHISPER_MODELS get() = AVAILABLE_MODELS.filter { it.type == ModelType.WHISPER }
        val GEMMA_MODELS get() = AVAILABLE_MODELS.filter { it.type == ModelType.GEMMA }
    }
}
