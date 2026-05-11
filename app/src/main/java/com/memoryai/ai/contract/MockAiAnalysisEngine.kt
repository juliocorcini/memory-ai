package com.memoryai.ai.contract

import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemoryIntent
import com.memoryai.core.model.Sentiment
import com.memoryai.core.model.Urgency
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import javax.inject.Inject

class MockAiAnalysisEngine @Inject constructor() : AiAnalysisEngine {

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val memoryInput = input as AiInput.Memory
        val text = memoryInput.text?.trim()?.takeIf { it.isNotBlank() } ?: "Voice memo"
        val zone = ZoneId.systemDefault()
        val zonedNow = runCatching { Instant.parse(memoryInput.currentDateIso).atZone(zone) }
            .getOrElse { Instant.now().atZone(zone) }
        val today = zonedNow.toLocalDate()

        val rawSegments = splitIntoSegments(text)
        val isSingleTopic = rawSegments.size <= 1
        val segments = rawSegments.map { segmentText ->
            analyzeSegment(
                text = segmentText.trim().ifBlank { text },
                today = today,
                knownPeople = memoryInput.knownPeople
            )
        }

        val summary = when {
            segments.size == 1 -> segments.first().text.take(120)
            else -> buildString {
                append(segments.size)
                append(" topics: ")
                append(segments.joinToString("; ") { it.text.take(48) })
            }
        }

        return AiAnalysisResult(
            transcription = text,
            title = if (segments.size == 1) {
                segments.first().title
            } else {
                AiTitleFallback.from(segments.joinToString("; ") { it.title })
            },
            segments = segments,
            isSingleTopic = isSingleTopic,
            summary = summary
        )
    }

    override fun isAvailable(): Boolean = true

    private fun splitIntoSegments(raw: String): List<String> {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return listOf("")
        val parts = TOPIC_SPLIT_PATTERN.split(trimmed)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.isEmpty()) listOf(trimmed) else parts
    }

    private fun analyzeSegment(
        text: String,
        today: LocalDate,
        knownPeople: List<String>
    ): AnalyzedSegment {
        val lower = text.lowercase()
        val category = guessCategory(lower)
        val secondary = guessSecondaryCategory(lower, category)
        val intent = guessIntent(lower, category)
        val urgency = guessUrgency(lower)
        val sentiment = guessSentiment(lower)
        val actions = extractActions(text, lower, today)
        val peopleFromText = extractPeople(text, knownPeople)
        val entities = peopleFromText.map { pe ->
            EntityExtraction(
                type = EntityType.PERSON,
                value = pe.display,
                normalized = pe.normalized,
                relationship = pe.relationshipHint,
                confidence = pe.confidence
            )
        }
        val dates = extractResolvedDates(lower, today)
        val followUps = followUpSuggestions(category, intent, lower)

        return AnalyzedSegment(
            title = AiTitleFallback.from(text),
            text = text,
            category = category,
            categoryConfidence = 0.82f,
            secondaryCategory = secondary,
            intent = intent.jsonKey,
            urgency = urgency,
            sentiment = sentiment,
            actions = actions,
            entities = entities,
            dates = dates,
            followUpSuggestions = followUps
        )
    }

    private fun guessCategory(lower: String): MemoryCategory = when {
        lower.contains("buy") || lower.contains("shop") || lower.contains("grocery") ||
            lower.contains("milk") || lower.contains("comprar") || lower.contains("mercado") ||
            lower.contains("supermercado") -> MemoryCategory.SHOPPING

        lower.contains("call") || lower.contains("phone") || lower.contains("email") ||
            lower.contains("send") || lower.contains("fix") || lower.contains("task") ||
            lower.contains("need to") || lower.contains("remind") || lower.contains("deadline") ||
            lower.contains("ligar") || lower.contains("preciso") || lower.contains("lembrar de") ||
            lower.contains("tarefa") -> MemoryCategory.TASK

        lower.contains("idea") || lower.contains("think") || lower.contains("maybe") ||
            lower.contains("ideia") || lower.contains("talvez") || lower.contains("pensando") ->
            MemoryCategory.IDEA

        lower.contains("meet") || lower.contains("birthday") || lower.contains("appointment") ||
            lower.contains("party") || lower.contains("wedding") || lower.contains("event") ||
            lower.contains("encontro") || lower.contains("aniversário") || lower.contains("festa") ||
            lower.contains("consulta") || lower.contains("reunião") -> MemoryCategory.EVENT

        lower.contains("doctor") || lower.contains("headache") || lower.contains("medicine") ||
            lower.contains("health") || lower.contains("médico") || lower.contains("dor") ||
            lower.contains("remédio") || lower.contains("saúde") -> MemoryCategory.HEALTH

        lower.contains("pay") || lower.contains("price") || lower.contains("cost") ||
            lower.contains("budget") || lower.contains("$") || lower.contains("€") ||
            lower.contains("pagar") || lower.contains("dinheiro") || lower.contains("banco") ->
            MemoryCategory.FINANCIAL

        lower.contains("trip") || lower.contains("airport") || lower.contains("address") ||
            lower.contains("location") || lower.contains("map") || lower.contains("viagem") ||
            lower.contains("endereço") || lower.contains("lugar") -> MemoryCategory.LOCATION

        lower.contains("learn") || lower.contains("course") || lower.contains("study") ||
            lower.contains("book") || lower.contains("aprender") || lower.contains("curso") ||
            lower.contains("estudar") -> MemoryCategory.LEARNING

        PEOPLE_HINT.any { lower.contains(it) } -> MemoryCategory.PERSON
        else -> MemoryCategory.GENERAL
    }

    private fun guessSecondaryCategory(lower: String, primary: MemoryCategory): MemoryCategory? {
        if (primary != MemoryCategory.GENERAL) return null
        return when {
            lower.contains("meet") || lower.contains("appointment") -> MemoryCategory.EVENT
            lower.contains("call") || lower.contains("ligar") -> MemoryCategory.TASK
            else -> null
        }
    }

    private fun guessIntent(lower: String, category: MemoryCategory): MemoryIntent = when {
        lower.contains("?") || lower.contains("should i") || lower.contains("devo") ->
            MemoryIntent.DECIDE

        lower.contains("delegate") || lower.contains("assign") || lower.contains("encaminhar") ->
            MemoryIntent.DELEGATE

        lower.contains("feel") || lower.contains("anxious") || lower.contains("happy") ||
            lower.contains("sad") || lower.contains("sentir") || lower.contains("ansioso") ->
            MemoryIntent.EMOTIONAL

        lower.contains("idea") || lower.contains("brainstorm") || lower.contains("ideia") ->
            MemoryIntent.CREATIVE

        category == MemoryCategory.TASK || category == MemoryCategory.SHOPPING ||
            ACTION_VERB_KEYS.any { lower.contains(it.first) } -> MemoryIntent.DO_SOMETHING

        lower.contains("waiting") || lower.contains("status") || lower.contains("aguardando") ->
            MemoryIntent.TRACK_STATUS

        else -> MemoryIntent.REMEMBER_INFO
    }

    private fun guessUrgency(lower: String): Urgency = when {
        lower.contains("asap") || lower.contains("urgent") || lower.contains("hoje ainda") ||
            lower.contains("urgente") || lower.contains("agora") -> Urgency.HIGH

        lower.contains("today") || lower.contains("tonight") || lower.contains("hoje") ||
            lower.contains("esta noite") -> Urgency.MEDIUM

        lower.contains("soon") || lower.contains("this week") || lower.contains("esta semana") ||
            lower.contains("em breve") -> Urgency.LOW

        else -> Urgency.NONE
    }

    private fun guessSentiment(lower: String): Sentiment = when {
        lower.contains("great") || lower.contains("love") || lower.contains("excited") ||
            lower.contains("ótimo") || lower.contains("feliz") || lower.contains("adoro") ->
            Sentiment.POSITIVE

        lower.contains("worried") || lower.contains("stress") || lower.contains("angry") ||
            lower.contains("preocupado") || lower.contains("estresse") || lower.contains("raiva") ->
            Sentiment.NEGATIVE

        else -> Sentiment.NEUTRAL
    }

    private fun extractActions(rawSegment: String, lower: String, today: LocalDate): List<ExtractedAction> {
        val iso = DateTimeFormatter.ISO_LOCAL_DATE
        val found = mutableListOf<ExtractedAction>()
        for ((needle, verb) in ACTION_VERB_KEYS) {
            if (!lower.contains(needle)) continue
            val dueDateIso = extractDueDateNearNeedle(lower, needle, today, iso)
            found.add(
                ExtractedAction(
                    text = rawSegment.trim(),
                    verb = verb,
                    status = ActionStatus.PENDING,
                    assignee = null,
                    dueDate = dueDateIso
                )
            )
            break
        }
        if (found.isEmpty() && (lower.contains("need to") || lower.contains("preciso"))) {
            found.add(
                ExtractedAction(
                    text = rawSegment.trim(),
                    verb = "do",
                    status = ActionStatus.PENDING,
                    assignee = null,
                    dueDate = null
                )
            )
        }
        return found
    }

    private fun extractDueDateNearNeedle(
        lower: String,
        needle: String,
        today: LocalDate,
        iso: DateTimeFormatter
    ): String? {
        val idx = lower.indexOf(needle)
        if (idx < 0) return null
        val window = lower.substring(idx).take(100)
        return when {
            window.contains("tomorrow") || window.contains("amanhã") || window.contains("amanha") ->
                today.plusDays(1).format(iso)

            window.contains("next week") || window.contains("semana que vem") ->
                today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)).format(iso)

            window.contains("today") || window.contains("hoje") -> today.format(iso)
            else -> null
        }
    }

    private fun extractPeople(text: String, knownPeople: List<String>): List<PersonGuess> {
        val results = mutableListOf<PersonGuess>()
        val seen = mutableSetOf<String>()
        for (known in knownPeople) {
            val trimmed = known.trim()
            if (trimmed.isEmpty()) continue
            if (text.contains(trimmed, ignoreCase = true)) {
                val key = trimmed.lowercase()
                if (seen.add(key)) {
                    results.add(
                        PersonGuess(
                            display = trimmed,
                            normalized = trimmed,
                            relationshipHint = null,
                            confidence = 0.95f
                        )
                    )
                }
            }
        }
        for (match in NAME_PATTERN.findAll(text)) {
            addPersonGuessFromMatch(results, seen, text, match.groupValues[1])
        }
        for (match in CONTEXT_NAME_PATTERN.findAll(text)) {
            addPersonGuessFromMatch(results, seen, text, match.groupValues[1])
        }
        return results
    }

    private fun extractResolvedDates(lower: String, today: LocalDate): List<ResolvedDate> {
        val out = mutableListOf<ResolvedDate>()
        val formatter = DateTimeFormatter.ISO_LOCAL_DATE

        fun add(original: String, date: LocalDate, time: String? = null, allDay: Boolean = true) {
            out.add(
                ResolvedDate(
                    originalText = original,
                    resolvedDate = date.format(formatter),
                    resolvedTime = time,
                    isAllDay = allDay,
                    reminderSuggested = true
                )
            )
        }

        if (TOMORROW_EN.any { lower.contains(it) } || TOMORROW_PT.any { lower.contains(it) }) {
            add("tomorrow", today.plusDays(1))
        }
        if (TODAY_EN.any { lower.contains(it) } || TODAY_PT.any { lower.contains(it) }) {
            add("today", today)
        }
        if (NEXT_WEEK_EN.any { lower.contains(it) } || NEXT_WEEK_PT.any { lower.contains(it) }) {
            add("next week", today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)))
        }
        if (lower.contains("next friday") || lower.contains("próxima sexta") ||
            lower.contains("proxima sexta")
        ) {
            add("next friday", today.with(TemporalAdjusters.next(DayOfWeek.FRIDAY)))
        }
        if (lower.contains("next monday") || lower.contains("próxima segunda") ||
            lower.contains("proxima segunda")
        ) {
            add("next monday", today.with(TemporalAdjusters.next(DayOfWeek.MONDAY)))
        }

        for ((monthEn, monthNum) in MONTHS_EN) {
            if (lower.contains("in $monthEn")) {
                add("in $monthEn", LocalDate.of(today.year, monthNum, 15))
            }
        }
        for ((monthPt, monthNum) in MONTHS_PT) {
            if (lower.contains("em $monthPt") || lower.contains("no $monthPt")) {
                add("em $monthPt", LocalDate.of(today.year, monthNum, 15))
            }
        }

        return out.distinctBy { it.originalText to it.resolvedDate }
    }

    private fun followUpSuggestions(
        category: MemoryCategory,
        intent: MemoryIntent,
        lower: String
    ): List<String> {
        val base = mutableListOf<String>()
        when (category) {
            MemoryCategory.TASK -> {
                base.add("Set a concrete due date and owner for this task.")
                base.add("Break this into smaller checklist steps.")
            }

            MemoryCategory.EVENT -> {
                base.add("Confirm time zone and send a calendar invite.")
                base.add("Add travel buffer if you need to commute.")
            }

            MemoryCategory.SHOPPING -> {
                base.add("Attach a store or product link to compare prices.")
            }

            MemoryCategory.HEALTH -> {
                base.add("Book the appointment and add prep instructions.")
            }

            MemoryCategory.FINANCIAL -> {
                base.add("Record amount and payment method when you complete it.")
            }

            MemoryCategory.PERSON -> {
                base.add("Note how you know this person and last contact date.")
            }

            else -> {
                base.add("Add any links or references mentioned in this memory.")
            }
        }
        if (intent == MemoryIntent.DECIDE) {
            base.add("List pros and cons in a short bullet list.")
        }
        if (lower.contains("call") || lower.contains("ligar")) {
            base.add("Draft talking points before the call.")
        }
        return base.distinct().take(4)
    }

    private fun addPersonGuessFromMatch(
        results: MutableList<PersonGuess>,
        seen: MutableSet<String>,
        text: String,
        rawName: String
    ) {
        val name = rawName.trim()
        val cap = name.split("\\s+".toRegex()).joinToString(" ") { part ->
            part.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
        if (cap.length < 2 || STOP_NAME_TOKENS.contains(cap.lowercase())) return
        val key = cap.lowercase()
        if (!seen.add(key)) return
        val rel = when {
            text.contains("my boss", ignoreCase = true) -> "manager"
            text.contains("meu chefe", ignoreCase = true) -> "manager"
            else -> null
        }
        results.add(
            PersonGuess(
                display = cap,
                normalized = cap,
                relationshipHint = rel,
                confidence = 0.72f
            )
        )
    }

    private data class PersonGuess(
        val display: String,
        val normalized: String,
        val relationshipHint: String?,
        val confidence: Float
    )

    private companion object {
        val TOPIC_SPLIT_PATTERN = Regex(
            pattern = """\s*(?:\.\.\.|…|\band\s+also\b|\boh\s+and\b|\bby\s+the\s+way\b|\banother\s+thing\b""" +
                """|\balso\b|\balém\s+disso\b|\boutra\s+coisa\b|\baliás\b|\boh\s+e\b|\be\s+também\b)\s*""",
            options = setOf(RegexOption.IGNORE_CASE)
        )

        val PEOPLE_HINT = listOf("friend", "mom", "dad", "wife", "husband", "colleague", "amigo", "pai", "mãe")

        val ACTION_VERB_KEYS: List<Pair<String, String>> = listOf(
            "call" to "call",
            "phone" to "call",
            "ligar" to "call",
            "email" to "email",
            "send" to "send",
            "enviar" to "send",
            "buy" to "buy",
            "purchase" to "buy",
            "comprar" to "buy",
            "pay" to "pay",
            "pagar" to "pay",
            "fix" to "fix",
            "schedule" to "schedule",
            "marcar" to "schedule",
            "remind" to "remind",
            "finish" to "finish",
            "write" to "write"
        )

        val TOMORROW_EN = listOf("tomorrow")
        val TOMORROW_PT = listOf("amanhã", "amanha")
        val TODAY_EN = listOf("today")
        val TODAY_PT = listOf("hoje")
        val NEXT_WEEK_EN = listOf("next week")
        val NEXT_WEEK_PT = listOf("semana que vem", "na próxima semana", "na proxima semana")

        val MONTHS_EN: List<Pair<String, Int>> = listOf(
            "january" to 1,
            "february" to 2,
            "march" to 3,
            "april" to 4,
            "may" to 5,
            "june" to 6,
            "july" to 7,
            "august" to 8,
            "september" to 9,
            "october" to 10,
            "november" to 11,
            "december" to 12
        )

        val MONTHS_PT: List<Pair<String, Int>> = listOf(
            "janeiro" to 1,
            "fevereiro" to 2,
            "março" to 3,
            "marco" to 3,
            "abril" to 4,
            "maio" to 5,
            "junho" to 6,
            "julho" to 7,
            "agosto" to 8,
            "setembro" to 9,
            "outubro" to 10,
            "novembro" to 11,
            "dezembro" to 12
        )

        val STOP_NAME_TOKENS: Set<String> = buildSet {
            addAll(
                listOf(
                    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
                    "January", "February", "March", "April", "June", "July", "August",
                    "September", "October", "November", "December",
                    "Today", "Tomorrow", "Tonight", "Next", "Buy", "Call", "Need", "Voice", "Memo"
                ).map { it.lowercase() }
            )
        }

        val NAME_PATTERN = Regex(
            """\b(?:Dr\.|Mr\.|Mrs\.|Ms\.|Sr\.|Sra\.|Dona|Dono)\s+([A-ZÁÉÍÓÚÂÊÔÃÕÇ][a-záéíóúâêôãõç]+(?:\s+[A-ZÁÉÍÓÚÂÊÔÃÕÇ][a-záéíóúâêôãõç]+)?)\b"""
        )

        val CONTEXT_NAME_PATTERN = Regex(
            """\b(?:with|from|met|visit|visit\s+with|call|\bcom\b|\bpara\b)\s+([A-ZÁÉÍÓÚÂÊÔÃÕÇa-záéíóúâêôãõç][a-záéíóúâêôãõç]+(?:\s+[A-ZÁÉÍÓÚÂÊÔÃÕÇa-záéíóúâêôãõç][a-záéíóúâêôãõç]+)?)\b""",
            RegexOption.IGNORE_CASE
        )
    }
}
