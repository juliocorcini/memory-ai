package com.memoryai.ai.contract

import android.util.Log
import com.memoryai.core.ai.GemmaTaskProfile
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemoryIntent
import com.memoryai.core.model.MemorySource
import com.memoryai.core.model.Sentiment
import com.memoryai.core.model.Urgency
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GemmaAiAnalysisEngine @Inject constructor(
    private val modelManager: ModelManager
) : AiAnalysisEngine {

    override fun isAvailable(): Boolean = modelManager.isGemmaReady

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val memory = input as AiInput.Memory
        val userText = memory.text?.trim().orEmpty()
        val isVoice = memory.source == MemorySource.VOICE
        Log.d(TAG, "analyze: input text (${userText.length} chars): ${userText.take(150)}")

        return if (userText.length > LONG_TEXT_THRESHOLD) {
            Log.d(TAG, "analyze: TIER 3 — long text (${userText.length} chars), summary-first")
            analyzeLongText(userText, memory.currentDateIso, memory.preferredLanguage, isVoice)
        } else {
            Log.d(TAG, "analyze: TIER ${if (userText.length < 200) "1" else "2"} — single-pass")
            analyzeSinglePass(userText, memory.currentDateIso, memory.preferredLanguage, isVoice)
        }
    }

    private suspend fun analyzeSinglePass(
        userText: String,
        currentDateIso: String,
        preferredLanguage: String?,
        isVoiceNote: Boolean,
    ): AiAnalysisResult {
        val profile = GemmaTaskProfile.forTextLength(userText.length)
        Log.d(TAG, "singlePass: profile=${profile.name} for ${userText.length} chars")

        val prompt = buildAnalyzeMemoryPrompt(userText, currentDateIso, preferredLanguage, isVoiceNote)
        Log.d(TAG, "singlePass: prompt length=${prompt.length}")

        val raw = try {
            modelManager.gemmaInfer(profile, prompt)
        } catch (e: Exception) {
            Log.e(TAG, "singlePass: gemmaInfer failed", e)
            return buildFallbackResult(userText)
        }
        Log.d(TAG, "singlePass: raw response (${raw.length} chars): ${raw.take(500)}")

        val result = tryParseWithFallback(raw, userText, preferredLanguage)
        Log.d(TAG, "singlePass: final — segments=${result.segments.size}, " +
            "categories=${result.segments.map { it.category.jsonKey }}")
        return result
    }

    private suspend fun tryParseWithFallback(
        rawResponse: String,
        userText: String,
        preferredLanguage: String?
    ): AiAnalysisResult {
        try {
            return parseResponse(rawResponse, userText)
        } catch (e: Exception) {
            Log.w(TAG, "parse attempt 1 failed: ${e.message}")
        }

        val partialCategory = extractCategoryFromPartialJson(rawResponse)
        if (partialCategory != null && partialCategory != MemoryCategory.GENERAL) {
            Log.d(TAG, "extracted category from partial JSON: ${partialCategory.jsonKey}")
            return buildSingleSegmentResult(userText, partialCategory, 0.7f)
        }

        Log.d(TAG, "retrying with compact prompt")
        val retryPrompt = buildCompactRetryPrompt(userText, preferredLanguage)
        val retryRaw = try {
            modelManager.gemmaInfer(GemmaTaskProfile.FAST_CLASSIFY, retryPrompt)
        } catch (e2: Exception) {
            Log.e(TAG, "retry gemmaInfer failed", e2)
            return buildFallbackResult(userText)
        }
        Log.d(TAG, "retry raw (${retryRaw.length} chars): ${retryRaw.take(500)}")

        try {
            return parseResponse(retryRaw, userText)
        } catch (e2: Exception) {
            Log.w(TAG, "parse attempt 2 failed: ${e2.message}")
        }

        val retryPartial = extractCategoryFromPartialJson(retryRaw)
        if (retryPartial != null && retryPartial != MemoryCategory.GENERAL) {
            Log.d(TAG, "extracted category from retry partial JSON: ${retryPartial.jsonKey}")
            return buildSingleSegmentResult(userText, retryPartial, 0.65f)
        }

        Log.d(TAG, "all Gemma attempts failed, using keyword detection")
        return buildFallbackResult(userText)
    }

    private suspend fun analyzeLongText(
        userText: String,
        currentDateIso: String,
        preferredLanguage: String?,
        isVoiceNote: Boolean,
    ): AiAnalysisResult {
        val chunks = splitByRules(userText)
        val themesToAnalyze = chunks.take(MAX_THEMES)
        Log.d(TAG, "tier3: ${chunks.size} chunks from rules, analyzing ${themesToAnalyze.size}")

        if (themesToAnalyze.isEmpty()) return buildFallbackResult(userText)

        val localDate = parseCurrentLocalDate(currentDateIso)
        val today = localDate.format(ISO_DATE)
        val lang = if (preferredLanguage.isNullOrBlank()) "same language as the note" else preferredLanguage

        val systemPrompt = buildString {
            appendLine(ASR_CORRECTION_PREAMBLE)
            if (isVoiceNote) {
                appendLine(VOICE_NOTE_EMPHASIS)
            }
            appendLine(FIRST_PERSON_SUMMARY)
            appendLine(TITLE_RULE)
            appendLine("Classify each note. Return ONLY valid JSON, no extra text.")
            appendLine("Categories: task,idea,person,event,health,financial,shopping,location,learning,general")
            appendLine("financial=money/payments/bills/investments/salary/expenses/budget")
            appendLine("health=medical/fitness/symptoms/medication/exercise")
            appendLine("shopping=grocery lists/items to buy/products")
            appendLine("learning=studying/courses/books/tutorials")
            appendLine("task=todos/errands/deadlines/assignments")
            appendLine("ACTION RULE: shopping/errands with an action verb still require actions[].")
            appendLine("If the note says buy/comprar/purchase items, keep category=shopping, set secondary_category=task, intent=do_something, and add a pending action.")
            appendLine("event=meetings/appointments/conferences")
            appendLine("person=about a specific person/contact")
            appendLine("idea=creative concepts/brainstorms")
            appendLine("location=places/travel/addresses")
            appendLine("general=ONLY if nothing else fits")
            appendLine("Do NOT split. 1 segment per note. Language: $lang. Date: $today")
            append("""{"transcription":"<FIXED text, errors corrected>","title":"<short specific title>","is_single_topic":true,"summary":"<1st person, e.g. Vou comprar fone de ouvido>","segments":[{"title":"<short specific segment title>","text":"<FIXED text, errors corrected>","category":"<cat>","category_confidence":0.9,"secondary_category":null,"intent":"remember_info","urgency":"none","sentiment":"neutral","actions":[{"text":"...","verb":"buy","status":"pending","assigned_to":null,"due_date":null}],"entities":{"people":[],"amounts":[],"products":[]},"dates":[],"follow_up_suggestions":[]}]}""")
        }

        val firstThemePrompt = "$systemPrompt\nNote: \"${escapeForPrompt(themesToAnalyze[0])}\""
        Log.d(TAG, "tier3: pass 1 — SUMMARY_CLASSIFY, initializing session")
        val firstRaw = try {
            modelManager.gemmaInfer(GemmaTaskProfile.SUMMARY_CLASSIFY, firstThemePrompt)
        } catch (e: Exception) {
            Log.e(TAG, "tier3: first theme inference failed", e)
            return buildFallbackResult(userText)
        }
        Log.d(TAG, "tier3: theme 1 response (${firstRaw.length} chars): ${firstRaw.take(300)}")

        val allSegments = mutableListOf<AnalyzedSegment>()
        val firstResult = tryParseWithFallback(firstRaw, themesToAnalyze[0], preferredLanguage)
        allSegments.addAll(firstResult.segments)

        for (i in 1 until themesToAnalyze.size) {
            val theme = themesToAnalyze[i]
            Log.d(TAG, "tier3: theme ${i + 1}/${themesToAnalyze.size} — THEME_ANALYZE (session reuse)")

            kotlinx.coroutines.delay(THERMAL_PAUSE_MS)

            val themePrompt = "Note: \"${escapeForPrompt(theme)}\""
            val raw = try {
                modelManager.gemmaInfer(GemmaTaskProfile.THEME_ANALYZE, themePrompt)
            } catch (e: Exception) {
                Log.e(TAG, "tier3: theme $i failed", e)
                allSegments.add(buildFallbackSegment(theme))
                continue
            }
            Log.d(TAG, "tier3: theme ${i + 1} response (${raw.length} chars): ${raw.take(300)}")

            val result = tryParseWithFallback(raw, theme, preferredLanguage)
            allSegments.addAll(result.segments)
        }

        return if (allSegments.isEmpty()) {
            buildFallbackResult(userText)
        } else {
            AiAnalysisResult(
                transcription = userText,
                title = AiTitleFallback.from(allSegments.joinToString(" ") { it.title }, userText),
                segments = allSegments,
                isSingleTopic = allSegments.size <= 1,
                summary = userText.take(200)
            )
        }
    }

    private fun splitByRules(text: String): List<String> {
        val sentenceEnders = listOf(". ", "! ", "? ", ".\n", "!\n", "?\n")
        val sentences = mutableListOf<String>()
        var remaining = text
        while (remaining.isNotBlank()) {
            val nextSplit = sentenceEnders.mapNotNull { sep ->
                val idx = remaining.indexOf(sep)
                if (idx >= 0) idx + sep.length else null
            }.minOrNull()

            if (nextSplit != null && nextSplit < remaining.length) {
                sentences.add(remaining.substring(0, nextSplit).trim())
                remaining = remaining.substring(nextSplit).trim()
            } else {
                sentences.add(remaining.trim())
                break
            }
        }

        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            if (current.length + sentence.length > CHUNK_TARGET_CHARS && current.isNotBlank()) {
                chunks.add(current.toString().trim())
                current.clear()
            }
            if (current.isNotBlank()) current.append(" ")
            current.append(sentence)
        }
        if (current.isNotBlank()) chunks.add(current.toString().trim())

        return chunks.filter { it.length >= 20 }
    }

    private fun escapeForPrompt(text: String): String =
        text.take(2000).replace("\\", "\\\\").replace("\"", "\\\"")

    private fun buildAnalyzeMemoryPrompt(
        userText: String,
        currentDateIso: String,
        preferredLanguage: String?,
        isVoiceNote: Boolean = false,
    ): String {
        val localDate = parseCurrentLocalDate(currentDateIso)
        val today = localDate.format(ISO_DATE)
        val lang = if (preferredLanguage.isNullOrBlank()) "same language as the note" else preferredLanguage
        val escaped = escapeForPrompt(userText)
        return buildString {
            appendLine(ASR_CORRECTION_PREAMBLE)
            if (isVoiceNote) {
                appendLine(VOICE_NOTE_EMPHASIS)
            }
            appendLine(FIRST_PERSON_SUMMARY)
            appendLine(TITLE_RULE)
            appendLine("Classify this note. Return ONLY valid JSON, no extra text.")
            appendLine("Categories: task,idea,person,event,health,financial,shopping,location,learning,general")
            appendLine("financial=money/payments/bills/investments/salary/expenses/budget")
            appendLine("health=medical/fitness/symptoms/medication/exercise")
            appendLine("shopping=grocery lists/items to buy/products")
            appendLine("learning=studying/courses/books/tutorials")
            appendLine("task=todos/errands/deadlines/assignments")
            appendLine("ACTION RULE: shopping/errands with an action verb still require actions[].")
            appendLine("If the note says buy/comprar/purchase items, keep category=shopping, set secondary_category=task, intent=do_something, and add a pending action.")
            appendLine("event=meetings/appointments/conferences")
            appendLine("person=about a specific person/contact")
            appendLine("idea=creative concepts/brainstorms")
            appendLine("location=places/travel/addresses")
            appendLine("general=ONLY if nothing else fits")
            appendLine("Do NOT split notes about the same topic. 1 segment per note.")
            appendLine("Split ONLY if truly different topics exist (max 3 segments).")
            appendLine("Language: $lang. Date: $today")
            append("""{"transcription":"<FIXED text, errors corrected>","title":"<short specific title>","is_single_topic":true,"summary":"<1st person, e.g. Vou comprar fone de ouvido de manhã>","segments":[{"title":"<short specific segment title>","text":"<FIXED text, errors corrected>","category":"financial","category_confidence":0.9,"secondary_category":null,"intent":"remember_info","urgency":"medium","sentiment":"neutral","actions":[{"text":"...","verb":"buy","status":"pending","assigned_to":null,"due_date":null}],"entities":{"people":[],"amounts":["R$ 350"],"products":[]},"dates":[],"follow_up_suggestions":[]}]}""")
            appendLine()
            appendLine("Note: \"$escaped\"")
        }
    }

    private fun parseCurrentLocalDate(currentDateIso: String): LocalDate {
        val trimmed = currentDateIso.trim()
        if (trimmed.length >= 10) {
            runCatching { LocalDate.parse(trimmed.take(10)) }.getOrNull()?.let { return it }
        }
        return runCatching { Instant.parse(trimmed).atZone(ZoneId.systemDefault()).toLocalDate() }
            .getOrElse { LocalDate.now() }
    }

    fun parseResponse(rawJson: String, originalText: String): AiAnalysisResult {
        val jsonStr = JsonRepairUtil.extractJson(rawJson)
            ?: throw IllegalArgumentException("No JSON object in response")
        val root = JSONObject(jsonStr)

        val transcription = root.optString("transcription").takeIf { it.isNotBlank() }
        val isSingleTopic = root.optBoolean("is_single_topic", true)
        val summary = root.optString("summary").ifBlank { originalText.take(120) }
        val title = root.optString("title")
            .takeIf { it.isNotBlank() }
            ?: AiTitleFallback.from(summary, transcription, originalText)

        val segmentsJson = root.getJSONArray("segments")
        if (segmentsJson.length() == 0) {
            throw IllegalArgumentException("segments empty")
        }

        val segments = buildList {
            for (i in 0 until segmentsJson.length()) {
                when (val item = segmentsJson.opt(i)) {
                    is JSONObject -> add(parseSegment(item, originalText))
                    else -> Log.w(TAG, "parseResponse: skipping segment at index $i (not a JSON object)")
                }
            }
        }
        if (segments.isEmpty()) {
            throw IllegalArgumentException("no valid segments")
        }

        return AiAnalysisResult(
            transcription = transcription,
            title = title,
            segments = segments,
            isSingleTopic = isSingleTopic,
            summary = summary
        )
    }

    private fun parseSegment(obj: JSONObject, originalText: String): AnalyzedSegment {
        var text = obj.optString("text").trim()
        if (text.isBlank()) {
            Log.w(TAG, "parseSegment: text blank, falling back to original user note")
            text = originalText.trim()
        }
        val title = obj.optString("title")
            .takeIf { it.isNotBlank() }
            ?: AiTitleFallback.from(text, originalText)

        val categoryExplicit = obj.has("category") && !obj.isNull("category")
        val categoryStr = if (categoryExplicit) obj.optString("category").trim() else ""
        val category = when {
            !categoryExplicit || categoryStr.isBlank() -> {
                Log.w(TAG, "parseSegment: category missing or blank, using GENERAL")
                MemoryCategory.GENERAL
            }
            else -> resolveCategory(categoryStr)
        }

        val categoryConfidence = if (obj.has("category_confidence") && !obj.isNull("category_confidence")) {
            obj.optDouble("category_confidence", 0.5).toFloat().coerceIn(0f, 1f)
        } else {
            Log.w(TAG, "parseSegment: category_confidence missing, using 0.5")
            0.5f
        }

        val secondaryCategory = obj.optString("secondary_category", "")
            .takeIf { it.isNotBlank() }
            ?.let { s -> MemoryCategory.entries.find { it.jsonKey == s.lowercase() } }

        val intentExplicit = obj.has("intent") && !obj.isNull("intent")
        val intentRaw = if (intentExplicit) obj.optString("intent") else ""
        val resolvedIntent = (
            if (intentExplicit && intentRaw.isNotBlank()) {
                MemoryIntent.entries.find { it.jsonKey == intentRaw.lowercase() }
            } else {
                null
            }
            ) ?: run {
            if (!intentExplicit || intentRaw.isBlank()) {
                Log.w(TAG, "parseSegment: intent missing or blank, using REMEMBER_INFO")
            } else {
                Log.w(TAG, "parseSegment: unknown intent '$intentRaw', using REMEMBER_INFO")
            }
            MemoryIntent.REMEMBER_INFO
        }
        val urgencyExplicit = obj.has("urgency") && !obj.isNull("urgency")
        val urgencyRaw = if (urgencyExplicit) obj.optString("urgency") else ""
        val urgency = (
            if (urgencyExplicit && urgencyRaw.isNotBlank()) {
                Urgency.entries.find { it.jsonKey == urgencyRaw.lowercase() }
            } else {
                null
            }
            ) ?: run {
            if (!urgencyExplicit || urgencyRaw.isBlank()) {
                Log.w(TAG, "parseSegment: urgency missing or blank, using NONE")
            } else {
                Log.w(TAG, "parseSegment: unknown urgency '$urgencyRaw', using NONE")
            }
            Urgency.NONE
        }

        val sentimentExplicit = obj.has("sentiment") && !obj.isNull("sentiment")
        val sentimentRaw = if (sentimentExplicit) obj.optString("sentiment") else ""
        val sentiment = (
            if (sentimentExplicit && sentimentRaw.isNotBlank()) {
                Sentiment.entries.find { it.jsonKey == sentimentRaw.lowercase() }
            } else {
                null
            }
            ) ?: run {
            if (!sentimentExplicit || sentimentRaw.isBlank()) {
                Log.w(TAG, "parseSegment: sentiment missing or blank, using NEUTRAL")
            } else {
                Log.w(TAG, "parseSegment: unknown sentiment '$sentimentRaw', using NEUTRAL")
            }
            Sentiment.NEUTRAL
        }

        val parsedActions = parseActions(obj.optJSONArray("actions"))
        val actions = if (parsedActions.isEmpty() && category == MemoryCategory.SHOPPING) {
            buildFallbackActions(text)
        } else {
            parsedActions
        }
        val intent = if (actions.isNotEmpty() && resolvedIntent == MemoryIntent.REMEMBER_INFO) {
            MemoryIntent.DO_SOMETHING.jsonKey
        } else {
            resolvedIntent.jsonKey
        }
        val entities = parseEntities(obj.optJSONObject("entities"))
        val dates = parseDates(obj.optJSONArray("dates"))
        val followUps = parseStringList(obj.optJSONArray("follow_up_suggestions"))

        return AnalyzedSegment(
            title = title,
            text = text,
            category = category,
            categoryConfidence = categoryConfidence,
            secondaryCategory = secondaryCategory ?: if (category == MemoryCategory.SHOPPING && actions.isNotEmpty()) {
                MemoryCategory.TASK
            } else {
                null
            },
            intent = intent,
            urgency = urgency,
            sentiment = sentiment,
            actions = actions,
            entities = entities,
            dates = dates,
            followUpSuggestions = followUps
        )
    }

    private fun parseActions(arr: JSONArray?): List<ExtractedAction> {
        if (arr == null || arr.length() == 0) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ExtractedAction(
                        text = o.optString("text"),
                        verb = o.optString("verb"),
                        status = ActionStatus.fromJson(o.optString("status", "pending")),
                        assignee = if (!o.has("assigned_to") || o.isNull("assigned_to")) {
                            null
                        } else {
                            o.optString("assigned_to").takeIf { it.isNotBlank() }
                        },
                        dueDate = if (!o.has("due_date") || o.isNull("due_date")) {
                            null
                        } else {
                            o.optString("due_date").takeIf { it.isNotBlank() }
                        }
                    )
                )
            }
        }
    }

    private fun parseEntities(obj: JSONObject?): List<EntityExtraction> {
        if (obj == null) return emptyList()
        val out = mutableListOf<EntityExtraction>()
        parseEntityStrings(obj.optJSONArray("people"), EntityType.PERSON, out)
        parseEntityStrings(obj.optJSONArray("places"), EntityType.PLACE, out)
        parseEntityStrings(obj.optJSONArray("amounts"), EntityType.AMOUNT, out)
        parseEntityStrings(obj.optJSONArray("products"), EntityType.PRODUCT, out)
        parseEntityStrings(obj.optJSONArray("organizations"), EntityType.ORGANIZATION, out)
        return out
    }

    private fun parseEntityStrings(
        arr: JSONArray?,
        type: EntityType,
        out: MutableList<EntityExtraction>
    ) {
        if (arr == null) return
        for (i in 0 until arr.length()) {
            val item = arr.opt(i) ?: continue
            val value = when (item) {
                is String -> item.trim()
                else -> item.toString().trim()
            }
            if (value.isEmpty() || value == "null") continue
            out.add(
                EntityExtraction(
                    type = type,
                    value = value,
                    normalized = null,
                    relationship = null,
                    confidence = 1f
                )
            )
        }
    }

    private fun parseDates(arr: JSONArray?): List<ResolvedDate> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ResolvedDate(
                        originalText = o.optString("original_text"),
                        resolvedDate = o.optString("resolved_date"),
                        resolvedTime = o.optString("resolved_time").takeIf { it.isNotBlank() },
                        isAllDay = o.optBoolean("is_all_day", true),
                        reminderSuggested = o.optBoolean("reminder_suggested", false)
                    )
                )
            }
        }
    }

    private fun parseStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val s = arr.optString(i).trim()
                if (s.isNotEmpty()) add(s)
            }
        }
    }

    private fun extractCategoryFromPartialJson(raw: String): MemoryCategory? {
        val categoryPattern = Regex(""""category"\s*:\s*"([^"]+)"""")
        val match = categoryPattern.find(raw) ?: return null
        val catStr = match.groupValues[1].trim()
        return resolveCategory(catStr).also {
            Log.d(TAG, "extractCategoryFromPartialJson: found '$catStr' -> ${it.jsonKey}")
        }
    }

    private fun buildSingleSegmentResult(
        text: String,
        category: MemoryCategory,
        confidence: Float
    ): AiAnalysisResult {
        val actions = buildFallbackActions(text)
        return AiAnalysisResult(
            transcription = text,
            title = AiTitleFallback.from(text),
            segments = listOf(
                AnalyzedSegment(
                    title = AiTitleFallback.from(text),
                    text = text,
                    category = category,
                    categoryConfidence = confidence,
                    secondaryCategory = if (category == MemoryCategory.SHOPPING && actions.isNotEmpty()) {
                        MemoryCategory.TASK
                    } else {
                        null
                    },
                    intent = if (actions.isNotEmpty()) {
                        MemoryIntent.DO_SOMETHING.jsonKey
                    } else {
                        MemoryIntent.REMEMBER_INFO.jsonKey
                    },
                    urgency = Urgency.NONE,
                    sentiment = Sentiment.NEUTRAL,
                    actions = actions,
                    entities = emptyList(),
                    dates = emptyList(),
                    followUpSuggestions = emptyList()
                )
            ),
            isSingleTopic = true,
            summary = text.take(200)
        )
    }

    private fun buildFallbackSegment(text: String): AnalyzedSegment {
        val category = detectCategoryByKeywords(text)
        val actions = buildFallbackActions(text)
        return AnalyzedSegment(
            title = AiTitleFallback.from(text),
            text = text,
            category = category,
            categoryConfidence = if (category == MemoryCategory.GENERAL) 0f else 0.55f,
            secondaryCategory = if (category == MemoryCategory.SHOPPING && actions.isNotEmpty()) {
                MemoryCategory.TASK
            } else {
                null
            },
            intent = if (actions.isNotEmpty()) {
                MemoryIntent.DO_SOMETHING.jsonKey
            } else {
                MemoryIntent.REMEMBER_INFO.jsonKey
            },
            urgency = Urgency.NONE,
            sentiment = Sentiment.NEUTRAL,
            actions = actions,
            entities = emptyList(),
            dates = emptyList(),
            followUpSuggestions = emptyList()
        )
    }

    private fun buildFallbackResult(originalText: String): AiAnalysisResult {
        val text = originalText.ifBlank { " " }
        val detectedCategory = detectCategoryByKeywords(text)
        val actions = buildFallbackActions(text)
        Log.d(TAG, "buildFallbackResult: keyword-detected category=${detectedCategory.jsonKey}")
        return AiAnalysisResult(
            transcription = originalText.ifBlank { null },
            title = AiTitleFallback.from(text),
            segments = listOf(
                AnalyzedSegment(
                    title = AiTitleFallback.from(text),
                    text = text,
                    category = detectedCategory,
                    categoryConfidence = if (detectedCategory == MemoryCategory.GENERAL) 0f else 0.6f,
                    secondaryCategory = if (detectedCategory == MemoryCategory.SHOPPING && actions.isNotEmpty()) {
                        MemoryCategory.TASK
                    } else {
                        null
                    },
                    intent = if (actions.isNotEmpty()) {
                        MemoryIntent.DO_SOMETHING.jsonKey
                    } else {
                        MemoryIntent.REMEMBER_INFO.jsonKey
                    },
                    urgency = Urgency.NONE,
                    sentiment = Sentiment.NEUTRAL,
                    actions = actions,
                    entities = emptyList(),
                    dates = emptyList(),
                    followUpSuggestions = emptyList()
                )
            ),
            isSingleTopic = true,
            summary = text.take(200)
        )
    }

    private fun detectCategoryByKeywords(text: String): MemoryCategory {
        val lower = text.lowercase()
        data class CategoryScore(val category: MemoryCategory, val score: Int)
        val scores = mutableListOf<CategoryScore>()

        val financialKeywords = listOf("r\$", "reais", "paguei", "pagar", "pagamento", "conta", "investir", "investimento",
            "salário", "salario", "freelance", "imposto", "impostos", "orçamento", "orcamento", "dívida", "divida",
            "dinheiro", "gasto", "gastar", "receb", "transferir", "pix", "banco", "nuconta", "nubank", "rendimento",
            "despesa", "receita", "lucro", "fatura", "\$", "budget", "expense", "payment", "bill", "invest")
        scores.add(CategoryScore(MemoryCategory.FINANCIAL, financialKeywords.count { lower.contains(it) }))

        val healthKeywords = listOf("dor", "médico", "medico", "remédio", "remedio", "hospital", "saúde", "saude",
            "sintoma", "febre", "pressão", "pressao", "temperatura", "dipirona", "ibuprofeno", "academia",
            "exercício", "exercicio", "correr", "treino", "dieta", "fisioterapeuta", "psicólog", "terapia",
            "weight", "health", "doctor", "medicine", "symptom", "fitness", "gym")
        scores.add(CategoryScore(MemoryCategory.HEALTH, healthKeywords.count { lower.contains(it) }))

        val shoppingKeywords = listOf("comprar", "compras", "mercado", "supermercado", "lista", "arroz", "feijão",
            "feijao", "leite", "pão", "pao", "carne", "frango", "sabonete", "shampoo", "produto",
            "loja", "presente", "shopping", "buy", "purchase", "grocery", "groceries", "store",
            "milk", "eggs", "bread", "gift")
        scores.add(CategoryScore(MemoryCategory.SHOPPING, shoppingKeywords.count { lower.contains(it) }))

        val learningKeywords = listOf("estud", "curso", "livro", "aula", "aprender", "tutorial", "certificação",
            "certificacao", "kubernetes", "python", "programação", "programacao", "udemy", "universidade",
            "faculdade", "prova", "study", "learn", "course", "book", "tutorial")
        scores.add(CategoryScore(MemoryCategory.LEARNING, learningKeywords.count { lower.contains(it) }))

        val taskKeywords = listOf("preciso", "tenho que", "devo", "fazer", "terminar", "entregar", "prazo",
            "deadline", "projeto", "relatório", "relatorio", "tarefa", "pendente", "completar",
            "task", "todo", "finish", "complete", "assignment")
        scores.add(CategoryScore(MemoryCategory.TASK, taskKeywords.count { lower.contains(it) }))

        val eventKeywords = listOf("reunião", "reuniao", "meeting", "conferência", "conferencia", "festa",
            "aniversário", "aniversario", "casamento", "palestra", "evento", "às ", "as ", "horário",
            "horario", "appointment", "party", "conference")
        scores.add(CategoryScore(MemoryCategory.EVENT, eventKeywords.count { lower.contains(it) }))

        val personKeywords = listOf("conheci", "encontrei", "conversei", "amigo", "amiga", "colega",
            "namorad", "esposa", "marido", "irmão", "irmao", "irmã", "irma", "pai", "mãe", "mae",
            "pessoa", "contato", "met ", "friend", "colleague")
        scores.add(CategoryScore(MemoryCategory.PERSON, personKeywords.count { lower.contains(it) }))

        val locationKeywords = listOf("viagem", "viajar", "hotel", "aeroporto", "rua", "avenida",
            "endereço", "endereco", "cidade", "país", "pais", "visitar", "passagem",
            "travel", "trip", "visit", "address", "city")
        scores.add(CategoryScore(MemoryCategory.LOCATION, locationKeywords.count { lower.contains(it) }))

        val ideaKeywords = listOf("ideia", "idea", "inventar", "criar", "conceito", "projeto novo",
            "app de", "aplicativo de", "startup", "brainstorm", "inovação", "inovacao",
            "creative", "concept", "invention")
        scores.add(CategoryScore(MemoryCategory.IDEA, ideaKeywords.count { lower.contains(it) }))

        val best = scores.maxByOrNull { it.score }
        return if (best != null && best.score >= 2) best.category else MemoryCategory.GENERAL
    }

    private fun buildFallbackActions(text: String): List<ExtractedAction> {
        val lower = text.lowercase()
        for ((needle, verb) in FALLBACK_ACTION_VERBS) {
            if (!lower.contains(needle)) continue
            return listOf(
                ExtractedAction(
                    text = text.trim(),
                    verb = verb,
                    status = ActionStatus.PENDING,
                    assignee = null,
                    dueDate = null
                )
            )
        }
        return emptyList()
    }

    private fun buildCompactRetryPrompt(userText: String, preferredLanguage: String?): String {
        val escaped = escapeForPrompt(userText)
        val lang = if (preferredLanguage.isNullOrBlank()) "the same language as the note" else preferredLanguage
        return """FIX transcription errors: similar-sounding wrong words MUST be replaced (e.g. "fundo de olvido"→"fone de ouvido").
Summary MUST be in FIRST PERSON (e.g. "Vou comprar..."). NEVER use "A pessoa" or third person.
Return root "title" and each segment "title": short, specific, display-ready, same language as the note, no "Note:", "Memory:", "Task:" prefixes.
Classify this note. Return ONLY JSON. Categories: task,idea,person,event,health,financial,shopping,location,learning,general.
If it says buy/comprar/purchase items, use category=shopping, secondary_category=task, intent=do_something, and actions with status=pending.
{"transcription":"<FIXED text in $lang>","title":"<short specific title>","is_single_topic":true,"summary":"<1st person summary>","segments":[{"title":"<short specific segment title>","text":"<FIXED text>","category":"<category>","category_confidence":0.9,"secondary_category":null,"intent":"remember_info","urgency":"none","sentiment":"neutral","actions":[],"entities":{"people":[],"amounts":[],"products":[]},"dates":[],"follow_up_suggestions":[]}]}
Note: "$escaped""""
    }

    private fun resolveCategory(raw: String): MemoryCategory {
        val lower = raw.lowercase().trim()
        MemoryCategory.entries.find { it.jsonKey == lower }?.let { return it }
        val resolved = CATEGORY_ALIASES[lower]
        if (resolved != null) {
            Log.d(TAG, "resolveCategory: alias '$lower' -> ${resolved.jsonKey}")
            return resolved
        }
        Log.w(TAG, "resolveCategory: unknown '$raw', using GENERAL")
        return MemoryCategory.GENERAL
    }

    private companion object {
        private const val TAG = "GemmaEngine"
        private val ISO_DATE: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
        private const val LONG_TEXT_THRESHOLD = 800
        private const val MAX_THEMES = 4
        private const val CHUNK_TARGET_CHARS = 500
        private const val THERMAL_PAUSE_MS = 2000L

        private const val ASR_CORRECTION_PREAMBLE =
            "CRITICAL — FIX TRANSCRIPTION ERRORS: The input text comes from speech-to-text and CONTAINS ERRORS. " +
                "Words are often replaced by similar-sounding wrong words. " +
                "Examples: \"fundo de olvido\"→\"fone de ouvido\", \"meia dúzia\"→\"meia duzia\", " +
                "\"pra sempre\"→\"presente\", \"yo voy\"→\"eu vou\". " +
                "You MUST fix ALL such errors. Output the CORRECTED text that makes logical sense. " +
                "The \"transcription\" and segment \"text\" fields MUST contain the FIXED version, " +
                "NEVER repeat the broken input."

        private const val VOICE_NOTE_EMPHASIS =
            "This is a VOICE note with speech-to-text errors. EVERY word may be wrong. " +
                "Think: what real, common phrase sounds like this? Fix it. " +
                "If a phrase makes no sense (e.g. \"fundo de olvido\"), find the real phrase (\"fone de ouvido\")."

        private const val FIRST_PERSON_SUMMARY =
            "SUMMARY RULE: This is the user's OWN note. Write the summary in FIRST PERSON " +
                "(\"Vou comprar...\", \"Preciso fazer...\", \"Quero...\"). " +
                "NEVER use \"A pessoa\", \"O usuário\", or third person. " +
                "The user will see this text on their screen — it must feel like their own words."

        private const val TITLE_RULE =
            "TITLE RULE: Return a root \"title\" and every segments[].\"title\". " +
                "Titles must be short, specific, display-ready, in the same language as the note, " +
                "and must not use generic prefixes like \"Note:\", \"Memory:\", or \"Task:\"."

        private val CATEGORY_ALIASES = mapOf(
            "finance" to MemoryCategory.FINANCIAL,
            "finances" to MemoryCategory.FINANCIAL,
            "money" to MemoryCategory.FINANCIAL,
            "payment" to MemoryCategory.FINANCIAL,
            "expense" to MemoryCategory.FINANCIAL,
            "expenses" to MemoryCategory.FINANCIAL,
            "investment" to MemoryCategory.FINANCIAL,
            "budget" to MemoryCategory.FINANCIAL,
            "bill" to MemoryCategory.FINANCIAL,
            "bills" to MemoryCategory.FINANCIAL,
            "shop" to MemoryCategory.SHOPPING,
            "grocery" to MemoryCategory.SHOPPING,
            "groceries" to MemoryCategory.SHOPPING,
            "buy" to MemoryCategory.SHOPPING,
            "purchase" to MemoryCategory.SHOPPING,
            "compras" to MemoryCategory.SHOPPING,
            "medical" to MemoryCategory.HEALTH,
            "medicine" to MemoryCategory.HEALTH,
            "fitness" to MemoryCategory.HEALTH,
            "exercise" to MemoryCategory.HEALTH,
            "saude" to MemoryCategory.HEALTH,
            "saúde" to MemoryCategory.HEALTH,
            "study" to MemoryCategory.LEARNING,
            "studying" to MemoryCategory.LEARNING,
            "education" to MemoryCategory.LEARNING,
            "course" to MemoryCategory.LEARNING,
            "estudo" to MemoryCategory.LEARNING,
            "meeting" to MemoryCategory.EVENT,
            "appointment" to MemoryCategory.EVENT,
            "conference" to MemoryCategory.EVENT,
            "party" to MemoryCategory.EVENT,
            "evento" to MemoryCategory.EVENT,
            "reunião" to MemoryCategory.EVENT,
            "reuniao" to MemoryCategory.EVENT,
            "todo" to MemoryCategory.TASK,
            "tarefa" to MemoryCategory.TASK,
            "errand" to MemoryCategory.TASK,
            "travel" to MemoryCategory.LOCATION,
            "trip" to MemoryCategory.LOCATION,
            "viagem" to MemoryCategory.LOCATION,
            "place" to MemoryCategory.LOCATION,
            "contact" to MemoryCategory.PERSON,
            "people" to MemoryCategory.PERSON,
            "pessoa" to MemoryCategory.PERSON,
            "creative" to MemoryCategory.IDEA,
            "ideia" to MemoryCategory.IDEA,
            "concept" to MemoryCategory.IDEA,
            "brainstorm" to MemoryCategory.IDEA
        )

        private val FALLBACK_ACTION_VERBS: List<Pair<String, String>> = listOf(
            "buy" to "buy",
            "purchase" to "buy",
            "comprar" to "buy",
            "call" to "call",
            "phone" to "call",
            "ligar" to "call",
            "email" to "email",
            "send" to "send",
            "enviar" to "send",
            "pay" to "pay",
            "pagar" to "pay",
            "fix" to "fix",
            "schedule" to "schedule",
            "marcar" to "schedule",
            "finish" to "finish",
            "terminar" to "finish"
        )
    }
}
