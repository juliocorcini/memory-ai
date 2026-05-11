package com.memoryai.ai.contract

object JsonRepairUtil {
    fun repair(raw: String): String {
        var json = raw.trim()
        val fencePattern = Regex("```(?:json)?\\s*\\n?(.*?)\\n?```", RegexOption.DOT_MATCHES_ALL)
        fencePattern.find(json)?.let { json = it.groupValues[1].trim() }
        val openBraces = json.count { it == '{' }
        val closeBraces = json.count { it == '}' }
        if (openBraces > closeBraces) json += "}".repeat(openBraces - closeBraces)
        val openBrackets = json.count { it == '[' }
        val closeBrackets = json.count { it == ']' }
        if (openBrackets > closeBrackets) json += "]".repeat(openBrackets - closeBrackets)
        json = json.replace(Regex(",\\s*([}\\]])"), "$1")
        return json
    }

    fun extractJson(raw: String): String? {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start == -1 || end == -1 || start >= end) return null
        return repair(trimmed.substring(start, end + 1))
    }
}
