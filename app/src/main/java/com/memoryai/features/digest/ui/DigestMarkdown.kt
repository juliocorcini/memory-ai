package com.memoryai.features.digest.ui

/**
 * Splits weekly digest markdown on "## " headings for Stitch-style insight cards.
 */
data class DigestMarkdownSection(
    val title: String,
    val body: String
)

fun parseDigestMarkdownSections(content: String, maxSections: Int = 4): List<DigestMarkdownSection> {
    val trimmed = content.trim()
    if (trimmed.isEmpty()) return emptyList()
    val pattern = Regex("^##\\s+(.+)$", RegexOption.MULTILINE)
    val matches = pattern.findAll(trimmed).toList()
    if (matches.isEmpty()) {
        return listOf(DigestMarkdownSection(title = "", body = trimmed))
    }
    return matches.mapIndexed { index, match ->
        val title = match.groupValues[1].trim()
        val start = match.range.last + 1
        val end = matches.getOrNull(index + 1)?.range?.first ?: trimmed.length
        val body = trimmed.substring(start, end).trim()
        DigestMarkdownSection(title = title, body = body)
    }
        .filter { it.title.isNotBlank() || it.body.isNotBlank() }
        .take(maxSections)
}
