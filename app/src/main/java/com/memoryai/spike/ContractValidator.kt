package com.memoryai.spike

import org.json.JSONArray
import org.json.JSONObject

data class ValidationResult(
    val valid: Boolean,
    val summary: String,
    val errors: List<String> = emptyList()
)

object ContractValidator {

    private val VALID_CATEGORIES = setOf(
        "task", "idea", "person", "event", "health",
        "financial", "shopping", "location", "learning", "general"
    )

    private val VALID_INTENTS = setOf(
        "do_something", "remember_info", "track_status",
        "decide", "delegate", "emotional", "creative"
    )

    private val VALID_URGENCIES = setOf("high", "medium", "low", "none")

    private val VALID_SENTIMENTS = setOf(
        "positive", "negative", "neutral", "anxious", "excited"
    )

    fun validateAnalyzeMemory(rawResponse: String): ValidationResult {
        val errors = mutableListOf<String>()

        val jsonStr = extractJson(rawResponse)
            ?: return ValidationResult(false, "No JSON found in response", listOf("Could not parse JSON"))

        val root: JSONObject
        try {
            root = JSONObject(jsonStr)
        } catch (e: Exception) {
            return ValidationResult(false, "Invalid JSON: ${e.message}", listOf(e.message ?: "parse error"))
        }

        if (!root.has("segments")) errors.add("missing 'segments'")
        if (!root.has("is_single_topic")) errors.add("missing 'is_single_topic'")
        if (!root.has("summary")) errors.add("missing 'summary'")

        if (root.has("segments")) {
            val segments = root.optJSONArray("segments") ?: JSONArray()
            if (segments.length() == 0) {
                errors.add("segments array is empty")
            }
            for (i in 0 until segments.length()) {
                val seg = segments.optJSONObject(i) ?: continue
                val prefix = "segment[$i]"
                if (!seg.has("text")) errors.add("$prefix missing 'text'")
                if (!seg.has("category")) {
                    errors.add("$prefix missing 'category'")
                } else {
                    val cat = seg.optString("category")
                    if (cat !in VALID_CATEGORIES) errors.add("$prefix invalid category '$cat'")
                }
                if (seg.has("intent")) {
                    val intent = seg.optString("intent")
                    if (intent !in VALID_INTENTS) errors.add("$prefix invalid intent '$intent'")
                }
                if (seg.has("urgency")) {
                    val urgency = seg.optString("urgency")
                    if (urgency !in VALID_URGENCIES) errors.add("$prefix invalid urgency '$urgency'")
                }
                if (seg.has("sentiment")) {
                    val sentiment = seg.optString("sentiment")
                    if (sentiment !in VALID_SENTIMENTS) errors.add("$prefix invalid sentiment '$sentiment'")
                }
            }
        }

        return if (errors.isEmpty()) {
            ValidationResult(true, "Valid JSON, all fields OK")
        } else {
            ValidationResult(false, "${errors.size} error(s): ${errors.first()}", errors)
        }
    }

    private fun extractJson(raw: String): String? {
        val trimmed = raw.trim()

        val withoutFences = if (trimmed.startsWith("```")) {
            val start = trimmed.indexOf('\n') + 1
            val end = trimmed.lastIndexOf("```")
            if (start > 0 && end > start) trimmed.substring(start, end).trim() else trimmed
        } else {
            trimmed
        }

        val braceStart = withoutFences.indexOf('{')
        val braceEnd = withoutFences.lastIndexOf('}')
        if (braceStart < 0 || braceEnd < 0 || braceEnd <= braceStart) return null

        return withoutFences.substring(braceStart, braceEnd + 1)
    }
}
