package com.memoryai.features.settings.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.memoryai.core.common.AppDispatchers
import com.memoryai.core.repository.MemoryRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.runBlocking

@Singleton
class ExportManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val memoryRepository: MemoryRepository,
    private val dispatchers: AppDispatchers
) {

    /**
     * Writes all memories as JSON under [Context.getCacheDir] and returns a shareable content [Uri].
     * Uses blocking I/O on the app IO dispatcher.
     */
    fun exportToJson(context: Context): Uri = runBlocking(dispatchers.io) {
        val memories = memoryRepository.getAll()
        val dir = exportDir(context)
        val file = File(dir, "memories_export_${System.currentTimeMillis()}.json")
        val body = buildString {
            append("[\n")
            memories.forEachIndexed { index, m ->
                if (index > 0) append(",\n")
                append("  {\n")
                append("    \"id\": \"").append(m.id.jsonEscape()).append("\",\n")
                append("    \"parentSessionId\": ")
                val parentSession = m.parentSessionId
                append(if (parentSession != null) "\"${parentSession.jsonEscape()}\"" else "null")
                append(",\n")
                append("    \"title\": \"").append(m.title.jsonEscape()).append("\",\n")
                append("    \"rawText\": \"").append(m.rawText.jsonEscape()).append("\",\n")
                append("    \"processedText\": ")
                append(
                    m.processedText?.let { "\"${it.jsonEscape()}\"" } ?: "null"
                )
                append(",\n")
                append("    \"category\": \"").append(m.category.jsonKey).append("\",\n")
                append("    \"createdAt\": ").append(m.createdAt).append(",\n")
                append("    \"updatedAt\": ").append(m.updatedAt).append("\n")
                append("  }")
            }
            append("\n]\n")
        }
        file.writeText(body)
        fileUri(context, file)
    }

    fun exportToMarkdown(context: Context): Uri = runBlocking(dispatchers.io) {
        val memories = memoryRepository.getAll()
        val dir = exportDir(context)
        val file = File(dir, "memories_export_${System.currentTimeMillis()}.md")
        val body = memories.joinToString("\n\n---\n\n") { m ->
            buildString {
                val heading = m.title.takeIf { it.isNotBlank() } ?: "Memory ${m.id}"
                append("# ").append(heading).append("\n\n")
                append("**Category:** ").append(m.category.jsonKey).append("\n\n")
                if (m.parentSessionId != null) {
                    append("**Session:** ").append(m.parentSessionId).append("\n\n")
                }
                append((m.processedText?.takeIf { it.isNotBlank() } ?: m.rawText).trim())
                append("\n")
            }
        }
        file.writeText(body)
        fileUri(context, file)
    }

    fun exportToCsv(context: Context): Uri = runBlocking(dispatchers.io) {
        val memories = memoryRepository.getAll()
        val dir = exportDir(context)
        val file = File(dir, "memories_export_${System.currentTimeMillis()}.csv")
        val lines = buildList {
            add("id,parentSessionId,title,category,createdAt,rawText,processedText")
            for (m in memories) {
                add(
                    listOf(
                        m.id.csvEscape(),
                        (m.parentSessionId ?: "").csvEscape(),
                        m.title.csvEscape(),
                        m.category.jsonKey,
                        m.createdAt.toString(),
                        m.rawText.csvEscape(),
                        (m.processedText ?: "").csvEscape()
                    ).joinToString(",")
                )
            }
        }
        file.writeText(lines.joinToString("\n"))
        fileUri(context, file)
    }

    private fun exportDir(context: Context): File =
        File(context.cacheDir, EXPORT_SUBDIR).apply { mkdirs() }

    private fun fileUri(context: Context, file: File): Uri {
        val authority = "${appContext.packageName}.fileprovider"
        return FileProvider.getUriForFile(context, authority, file)
    }

    private companion object {
        const val EXPORT_SUBDIR = "exports"
    }
}

private fun String.jsonEscape(): String = buildString(length + 8) {
    for (c in this@jsonEscape) {
        when (c) {
            '\\' -> append("\\\\")
            '"' -> append("\\\"")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> append(c)
        }
    }
}

private fun String.csvEscape(): String {
    val mustQuote = any { it == '"' || it == ',' || it == '\n' || it == '\r' }
    val escaped = replace("\"", "\"\"")
    return if (mustQuote) "\"$escaped\"" else escaped
}
