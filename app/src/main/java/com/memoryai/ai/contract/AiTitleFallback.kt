package com.memoryai.ai.contract

object AiTitleFallback {
    fun from(vararg candidates: String?, maxChars: Int = DEFAULT_MAX_CHARS): String {
        for (candidate in candidates) {
            val compact = candidate?.let(::collapseWhitespace)
                ?.let(::trimTitleEdges)
                ?.let(::stripGenericPrefix)
                .orEmpty()
            if (compact.isNotBlank()) {
                return limitTitle(compact, maxChars)
            }
        }
        return FALLBACK_TITLE
    }

    private fun collapseWhitespace(value: String): String {
        val out = StringBuilder(value.length)
        var pendingSpace = false
        for (char in value) {
            if (char.isWhitespace()) {
                pendingSpace = out.isNotEmpty()
            } else {
                if (pendingSpace) out.append(' ')
                out.append(char)
                pendingSpace = false
            }
        }
        return out.toString().trim()
    }

    private fun trimTitleEdges(value: String): String {
        var start = 0
        var end = value.length
        while (start < end && value[start].isTitleEdge()) start++
        while (end > start && value[end - 1].isTitleEdge()) end--
        return value.substring(start, end).trim()
    }

    private fun stripGenericPrefix(value: String): String {
        for (prefix in GENERIC_PREFIXES) {
            if (value.startsWith(prefix, ignoreCase = true)) {
                return trimTitleEdges(value.drop(prefix.length))
            }
        }
        return value
    }

    private fun limitTitle(value: String, maxChars: Int): String {
        if (value.length <= maxChars) return value
        val clipped = value.take(maxChars)
        val lastSpace = clipped.lastIndexOf(' ')
        val wordSafe = if (lastSpace >= MIN_WORD_SAFE_CUT) {
            clipped.take(lastSpace)
        } else {
            clipped
        }
        return trimTitleEdges(wordSafe)
    }

    private fun Char.isTitleEdge(): Boolean =
        this == '.' || this == ',' || this == ';' || this == ':' ||
            this == '!' || this == '?' || this == '"' || this == '\'' ||
            this == '(' || this == ')' || this == '[' || this == ']' ||
            this == '{' || this == '}' || this == '-' || this == '/'

    private const val DEFAULT_MAX_CHARS = 64
    private const val MIN_WORD_SAFE_CUT = 24
    private const val FALLBACK_TITLE = "Memory"
    private val GENERIC_PREFIXES = listOf("note:", "memory:", "task:", "memo:", "nota:", "memoria:", "tarefa:")
}
