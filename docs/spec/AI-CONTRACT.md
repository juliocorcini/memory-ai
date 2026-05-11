# Memory AI — AI Contracts (Prompt ↔ Code)

**Version:** 1.0  
**Purpose:** Single source of truth for every data structure shared between AI prompts, Gemma 4 function-calling JSON, and Kotlin code.  
**Rule:** If a prompt schema changes, this file changes. If this file changes, `CLASS-DIAGRAM.md` and `AI-PIPELINE.md` must be updated to match.  
**Precedence:** On any structural disagreement, **`AI-CONTRACT.md` wins** over `CLASS-DIAGRAM.md` and `AI-PIPELINE.md`.

**Conventions:** JSON property names are **snake_case** (Gemma function arguments). Kotlin uses **camelCase**. Embeddings are **not** part of these DTOs; they are produced in a later pipeline step (`AiEngine.embedText`).

**Mapping notes:**

- `analyze_memory` segment `category` strings (e.g. `task`, `shopping`, `general`) map to `MemoryCategory` in code via a fixed alias table. JSON examples use pipeline vocabulary.
- `analyze_memory` nested `entities` in JSON (`people`, `places`, …) are **normalized** to `List<EntityExtraction>` in Kotlin (one list, `EntityType` discriminates). Flattening is deterministic (see examples).
- `assigned_to` (JSON) ↔ `assignee` (Kotlin) for actions where applicable.

---

## Contract 1: Unified Memory Analysis (Prompt 4.1)

**Function name:** `analyze_memory`

### Kotlin input

`AiInput.Memory` — full aggregate `Memory` is defined in `CLASS-DIAGRAM.md` when the engine loads rows from the DB; for a fresh capture, only the fields below are required by the contract.

```kotlin
sealed class AiInput {
    data class Memory(
        val text: String?,
        val audioPath: String?,
        val memoryId: String,
        val currentDateIso: String,
        val knownPeople: List<String>
    ) : AiInput()
}
```

### Kotlin output

```kotlin
data class AiAnalysisResult(
    val transcription: String?,
    val title: String,
    val segments: List<AnalyzedSegment>,
    val isSingleTopic: Boolean,
    val summary: String
)

data class AnalyzedSegment(
    val title: String,
    val text: String,
    val category: MemoryCategory,
    val categoryConfidence: Float,
    val secondaryCategory: MemoryCategory?,
    val intent: String,
    val urgency: Urgency,
    val sentiment: Sentiment,
    val actions: List<ExtractedAction>,
    val entities: List<EntityExtraction>,
    val dates: List<ResolvedDate>,
    val followUpSuggestions: List<String>
)

data class ExtractedAction(
    val text: String,
    val verb: String,
    val status: ActionStatus,
    val assignee: String?,
    val dueDate: String?
)

data class EntityExtraction(
    val type: EntityType,
    val value: String,
    val normalized: String?,
    val relationship: String?,
    val confidence: Float
)

data class ResolvedDate(
    val originalText: String,
    val resolvedDate: String,
    val resolvedTime: String?,
    val isAllDay: Boolean,
    val reminderSuggested: Boolean
)
```

### JSON Schema (Gemma function `analyze_memory` — `parameters`)

```json
{
  "type": "object",
  "required": ["transcription", "title", "segments", "is_single_topic", "summary"],
  "properties": {
    "transcription": { "type": ["string", "null"], "description": "Clean transcript; null if unusable" },
    "title": {
      "type": "string",
      "maxLength": 80,
      "description": "Short, specific, display-ready title for the whole memory, in the same language as the note. Do not use generic prefixes such as Note:, Memory:, or Task:."
    },
    "is_single_topic": { "type": "boolean" },
    "summary": { "type": "string" },
    "segments": {
      "type": "array",
      "items": {
        "type": "object",
        "required": [
          "title",
          "text",
          "category",
          "category_confidence",
          "intent",
          "urgency",
          "sentiment",
          "actions",
          "entities",
          "dates",
          "follow_up_suggestions"
        ],
        "properties": {
          "title": {
            "type": "string",
            "maxLength": 80,
            "description": "Short, specific, display-ready title for this segment, in the same language as the segment text."
          },
          "text": { "type": "string" },
          "category": {
            "type": "string",
            "enum": [
              "task", "idea", "person", "event", "health", "financial",
              "shopping", "location", "learning", "general"
            ]
          },
          "category_confidence": { "type": "number", "minimum": 0, "maximum": 1 },
          "secondary_category": {
            "type": ["string", "null"],
            "enum": [
              null, "task", "idea", "person", "event", "health", "financial",
              "shopping", "location", "learning", "general"
            ]
          },
          "intent": {
            "type": "string",
            "enum": [
              "do_something", "remember_info", "track_status", "decide",
              "delegate", "emotional", "creative"
            ]
          },
          "urgency": { "type": "string", "enum": ["high", "medium", "low", "none"] },
          "sentiment": {
            "type": "string",
            "enum": ["positive", "negative", "neutral", "anxious", "excited"]
          },
          "actions": {
            "type": "array",
            "items": {
              "type": "object",
              "required": ["text", "verb", "status"],
              "properties": {
                "text": { "type": "string" },
                "verb": { "type": "string" },
                "status": {
                  "type": "string",
                  "enum": ["pending", "in_progress", "done", "waiting"]
                },
                "assigned_to": { "type": ["string", "null"] },
                "due_date": { "type": ["string", "null"] }
              }
            }
          },
          "entities": {
            "type": "object",
            "properties": {
              "people": {
                "type": "array",
                "items": {
                  "type": "object",
                  "required": ["name"],
                  "properties": {
                    "name": { "type": "string" },
                    "relationship": { "type": ["string", "null"] }
                  }
                }
              },
              "places": { "type": "array", "items": { "type": "string" } },
              "amounts": {
                "type": "array",
                "items": {
                  "type": "object",
                  "properties": {
                    "value": { "type": "string" },
                    "currency": { "type": "string" }
                  }
                }
              },
              "products": { "type": "array", "items": { "type": "string" } },
              "organizations": { "type": "array", "items": { "type": "string" } }
            }
          },
          "dates": {
            "type": "array",
            "items": {
              "type": "object",
              "required": ["original_text", "resolved_date", "is_all_day", "reminder_suggested"],
              "properties": {
                "original_text": { "type": "string" },
                "resolved_date": { "type": "string", "description": "YYYY-MM-DD" },
                "resolved_time": { "type": ["string", "null"], "description": "HH:MM 24h" },
                "is_all_day": { "type": "boolean" },
                "reminder_suggested": { "type": "boolean" }
              }
            }
          },
          "follow_up_suggestions": { "type": "array", "items": { "type": "string" } }
        }
      }
    }
  }
}
```

### Example (Gemma function call `arguments`)

```json
{
  "transcription": "I need to buy milk. Oh and call the dentist tomorrow. My sister Ana's birthday is next week, she likes that perfume from Natura.",
  "title": "Milk, dentist, and Ana's gift",
  "is_single_topic": false,
  "summary": "Shopping, dentist appointment, and sister's birthday gift ideas",
  "segments": [
    {
      "title": "Buy milk",
      "text": "Buy milk",
      "category": "shopping",
      "category_confidence": 0.91,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "low",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Buy milk",
          "verb": "buy",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": [],
        "products": ["milk"],
        "organizations": []
      },
      "dates": [],
      "follow_up_suggestions": ["Add to shopping list?"]
    },
    {
      "title": "Call dentist tomorrow",
      "text": "Call the dentist tomorrow",
      "category": "task",
      "category_confidence": 0.88,
      "secondary_category": null,
      "intent": "do_something",
      "urgency": "high",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Call the dentist",
          "verb": "call",
          "status": "pending",
          "assigned_to": null,
          "due_date": "2026-04-26"
        }
      ],
      "entities": {
        "people": [{ "name": "dentist", "relationship": "healthcare_provider" }],
        "places": [],
        "amounts": [],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "tomorrow",
          "resolved_date": "2026-04-26",
          "resolved_time": "09:00",
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["I'll remind you tomorrow morning"]
    },
    {
      "title": "Ana's birthday gift",
      "text": "Sister Ana's birthday is next week, she likes Natura perfume",
      "category": "person",
      "category_confidence": 0.86,
      "secondary_category": "event",
      "intent": "remember_info",
      "urgency": "medium",
      "sentiment": "positive",
      "actions": [
        {
          "text": "Get birthday gift for Ana",
          "verb": "buy",
          "status": "pending",
          "assigned_to": null,
          "due_date": null
        }
      ],
      "entities": {
        "people": [{ "name": "Ana", "relationship": "sister" }],
        "places": [],
        "amounts": [],
        "products": ["Natura perfume"],
        "organizations": ["Natura"]
      },
      "dates": [
        {
          "original_text": "next week",
          "resolved_date": "2026-05-02",
          "resolved_time": null,
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": [
        "Set reminder to buy gift?",
        "Ana likes blue (from previous memories)"
      ]
    }
  ]
}
```

**Kotlin `AiAnalysisResult` for this example (after map + enum parse):** `transcription` = the string above; `title` = the root title above; `isSingleTopic` = false; `summary` = as above; `segments` = three `AnalyzedSegment` rows with segment titles; each `EntityExtraction` list is populated from the nested `entities` object with `confidence` defaulting to `1.0f` when the model does not supply per-entity confidence.

---

## Contract 2: Meeting Analysis (Prompt 4.2)

**Function name:** `analyze_meeting`  
**Kotlin input:** `AiInput.MeetingChunk` (transcript is **always** text from STT for chunks longer than 30s; `audioPath` is optional metadata only)

```kotlin
sealed class AiInput {
    data class MeetingChunk(
        val audioPath: String?,
        val chunkIndex: Int,
        val transcriptText: String,
        val previousSpeakers: List<String>
    ) : AiInput()
}
```

### Kotlin output

```kotlin
enum class MeetingTypeKind {
    STATUS_UPDATE, BRAINSTORM, DECISION, PLANNING, ONE_ON_ONE, GENERAL
}

data class MeetingChunkResult(
    val chunkIndex: Int,
    val speakers: List<MeetingSpeakerInfo>,
    val transcriptSegments: List<MeetingTranscriptSegment>,
    val summary: String,
    val actionItems: List<MeetingActionItem>,
    val keyDecisions: List<String>,
    val topicsDiscussed: List<String>,
    val durationMinutes: Double,
    val meetingType: MeetingTypeKind
)

data class MeetingSpeakerInfo(
    val id: String,
    val estimatedName: String?,
    val speakingTimePercent: Double
)

data class MeetingTranscriptSegment(
    val speakerId: String,
    val text: String,
    val timestampStart: String?
)

data class MeetingActionItem(
    val text: String,
    val assignedTo: String?,
    val dueDate: String?
)
```

### JSON Schema (Gemma function `analyze_meeting` — `parameters`)

```json
{
  "type": "object",
  "required": [
    "chunk_index",
    "speakers",
    "transcript_segments",
    "summary",
    "action_items",
    "key_decisions",
    "topics_discussed",
    "duration_minutes",
    "meeting_type"
  ],
  "properties": {
    "chunk_index": { "type": "integer", "minimum": 0 },
    "speakers": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["id", "speaking_time_percent"],
        "properties": {
          "id": { "type": "string" },
          "estimated_name": { "type": ["string", "null"] },
          "speaking_time_percent": { "type": "number" }
        }
      }
    },
    "transcript_segments": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["speaker_id", "text"],
        "properties": {
          "speaker_id": { "type": "string" },
          "text": { "type": "string" },
          "timestamp_start": { "type": ["string", "null"] }
        }
      }
    },
    "summary": { "type": "string" },
    "action_items": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["text"],
        "properties": {
          "text": { "type": "string" },
          "assigned_to": { "type": ["string", "null"] },
          "due_date": { "type": ["string", "null"] }
        }
      }
    },
    "key_decisions": { "type": "array", "items": { "type": "string" } },
    "topics_discussed": { "type": "array", "items": { "type": "string" } },
    "duration_minutes": { "type": "number" },
    "meeting_type": {
      "type": "string",
      "enum": [
        "status_update",
        "brainstorm",
        "decision",
        "planning",
        "one_on_one",
        "general"
      ]
    }
  }
}
```

*Note:* `AI-PIPELINE.md` §4.2 lists `chunk_index` only in prose; the runtime contract **requires** it so chunk results merge deterministically. If the model omits it, the client injects the value from `AiInput.MeetingChunk.chunkIndex`.

### Example (function `arguments`)

```json
{
  "chunk_index": 2,
  "speakers": [
    { "id": "speaker_1", "estimated_name": "Rita", "speaking_time_percent": 45 },
    { "id": "speaker_2", "estimated_name": null, "speaking_time_percent": 55 }
  ],
  "transcript_segments": [
    {
      "speaker_id": "speaker_1",
      "text": "Let's lock Q3 headcount at twelve engineers.",
      "timestamp_start": "00:12:30"
    },
    {
      "speaker_id": "speaker_2",
      "text": "Agreed, but we need a contractor for the video pipeline spike.",
      "timestamp_start": "00:12:55"
    }
  ],
  "summary": "The team agreed to cap Q3 hiring at 12 FTEs and to bring a contractor for a short video pipeline spike.",
  "action_items": [
    {
      "text": "Send updated budget spreadsheet",
      "assigned_to": "Rita",
      "due_date": "2026-04-28"
    },
    {
      "text": "Interview contractor candidates",
      "assigned_to": "speaker_2",
      "due_date": null
    }
  ],
  "key_decisions": [
    "Q3 engineering headcount limit: 12",
    "Use contractor for video spike instead of a new FTE"
  ],
  "topics_discussed": [
    "headcount",
    "contractor",
    "video pipeline",
    "timeline"
  ],
  "duration_minutes": 15.0,
  "meeting_type": "decision"
}
```

---

## Contract 3: Report Generation (Prompt 4.3)

**Function name:** `generate_report`

### Kotlin input

```kotlin
sealed class AiInput {
    data class Report(
        val memories: List<Memory>,
        val period: ReportPeriod
    ) : AiInput()
}

sealed class ReportPeriod {
    data class Daily(val dayStart: Long) : ReportPeriod()
    data class Weekly(val weekStart: Long) : ReportPeriod()
    data class Monthly(val monthStart: Long) : ReportPeriod()
    data class Custom(val start: Long, val end: Long) : ReportPeriod()
}
```

### Kotlin output

```kotlin
data class ReportResult(
    val period: String,
    val totalMemories: Int,
    val sections: ReportSections,
    val executiveSummary: String
)

data class ReportSections(
    val timeSensitive: List<TimeSensitiveItem>,
    val pendingTasks: List<PendingTaskItem>,
    val completedTasks: List<String>,
    val ideasCaptured: List<String>,
    val peopleMentioned: List<PersonMentionStats>,
    val patternsDetected: List<String>,
    val financialSummary: FinancialSummaryBlock?,
    val healthNotes: List<String>?,
    val insights: List<String>
)

data class TimeSensitiveItem(
    val text: String,
    val date: String,
    val urgency: String
)

data class PendingTaskItem(
    val text: String,
    val sinceDate: String
)

data class PersonMentionStats(
    val name: String,
    val count: Int,
    val context: String
)

data class FinancialSummaryBlock(
    val totalMentioned: String,
    val items: List<String>
)
```

### JSON Schema (`generate_report` — `parameters`)

```json
{
  "type": "object",
  "required": ["period", "total_memories", "sections", "executive_summary"],
  "properties": {
    "period": { "type": "string" },
    "total_memories": { "type": "integer", "minimum": 0 },
    "executive_summary": { "type": "string" },
    "sections": {
      "type": "object",
      "required": [
        "time_sensitive",
        "pending_tasks",
        "completed_tasks",
        "ideas_captured",
        "people_mentioned",
        "patterns_detected",
        "insights"
      ],
      "properties": {
        "time_sensitive": {
          "type": "array",
          "items": {
            "type": "object",
            "required": ["text", "date", "urgency"],
            "properties": {
              "text": { "type": "string" },
              "date": { "type": "string" },
              "urgency": { "type": "string" }
            }
          }
        },
        "pending_tasks": {
          "type": "array",
          "items": {
            "type": "object",
            "required": ["text", "since_date"],
            "properties": {
              "text": { "type": "string" },
              "since_date": { "type": "string" }
            }
          }
        },
        "completed_tasks": { "type": "array", "items": { "type": "string" } },
        "ideas_captured": { "type": "array", "items": { "type": "string" } },
        "people_mentioned": {
          "type": "array",
          "items": {
            "type": "object",
            "required": ["name", "count", "context"],
            "properties": {
              "name": { "type": "string" },
              "count": { "type": "integer" },
              "context": { "type": "string" }
            }
          }
        },
        "patterns_detected": { "type": "array", "items": { "type": "string" } },
        "financial_summary": {
          "type": ["object", "null"],
          "properties": {
            "total_mentioned": { "type": "string" },
            "items": { "type": "array", "items": { "type": "string" } }
          }
        },
        "health_notes": { "type": ["array", "null"], "items": { "type": "string" } },
        "insights": { "type": "array", "items": { "type": "string" } }
      }
    }
  }
}
```

### Example (function `arguments`)

```json
{
  "period": "April 21–25, 2026",
  "total_memories": 14,
  "executive_summary": "You front-loaded two health appointments, cleared three backlog tasks, and maintained steady learning notes. Financial mentions stayed light and time-sensitive school items are clustered at week end.",
  "sections": {
    "time_sensitive": [
      {
        "text": "School form due",
        "date": "2026-04-27",
        "urgency": "high"
      }
    ],
    "pending_tasks": [
      { "text": "Book dentist follow-up", "since_date": "2026-04-22" }
    ],
    "completed_tasks": [
      "Bought running shoes",
      "Sent invoice #1042"
    ],
    "ideas_captured": [
      "Batch voice notes before bed to reduce context switching"
    ],
    "people_mentioned": [
      {
        "name": "Rita",
        "count": 3,
        "context": "Sync on contractor hiring"
      }
    ],
    "patterns_detected": [
      "Recurring 'evening review' idea captures after 9pm"
    ],
    "financial_summary": {
      "total_mentioned": "BRL 480 across 2 notes",
      "items": ["Grocery BRL 120", "Concert tickets BRL 360"]
    },
    "health_notes": ["Logged mild headache 2× after late coffee"],
    "insights": [
      "Your task completion rate is higher on days with a single morning focus block (from memory timestamps only)."
    ]
  }
}
```

---

## Contract 4: Conversational Assistant (Prompt 4.4)

**Function name:** `chat_response`

### Kotlin input

```kotlin
sealed class AiInput {
    data class Chat(
        val query: String,
        val relevantMemories: List<Memory>
    ) : AiInput()
}
```

### Kotlin output

```kotlin
enum class ChatAnswerConfidence { HIGH, MEDIUM, LOW }

data class ChatResponse(
    val answer: String,
    val sourceMemoryIds: List<String>,
    val confidence: ChatAnswerConfidence,
    val followUpSuggestions: List<String>
)
```

### JSON Schema (`chat_response` — `parameters`)

```json
{
  "type": "object",
  "required": ["answer", "source_memory_ids", "confidence", "follow_up_suggestions"],
  "properties": {
    "answer": { "type": "string" },
    "source_memory_ids": { "type": "array", "items": { "type": "string" } },
    "confidence": { "type": "string", "enum": ["high", "medium", "low"] },
    "follow_up_suggestions": { "type": "array", "items": { "type": "string" } }
  }
}
```

### Example (function `arguments`)

```json
{
  "answer": "On April 24 you saved that your dentist follow-up is still pending. You had not yet booked a new slot. That is the only entry about the dentist in the memories provided.",
  "source_memory_ids": ["mem_8f1a2c9d4e"],
  "confidence": "high",
  "follow_up_suggestions": [
    "Want me to list all open health tasks?",
    "Show memos from the same week only?"
  ]
}
```

---

## Contract 5: Chain Detection (Prompt 4.5)

**Function name:** `detect_chains`

### Kotlin input

```kotlin
sealed class AiInput {
    data class ChainDetection(
        val newMemory: Memory,
        val candidates: List<Memory>
    ) : AiInput()
}
```

### Kotlin output

```kotlin
enum class ChainConnectionType {
    SAME_TOPIC, SAME_PERSON, CONTRADICTION, UPDATE, PATTERN, CAUSE_EFFECT, FOLLOW_UP
}

data class ChainResult(
    val memoryIds: List<String>,
    val connectionType: ChainConnectionType,
    val description: String,
    val insight: String?,
    val suggestedAction: String?
)
```

`List<ChainResult>` is the **Kotlin** return type. JSON wraps the list as `chains`.

### JSON Schema (`detect_chains` — `parameters`)

```json
{
  "type": "object",
  "required": ["chains"],
  "properties": {
    "chains": {
      "type": "array",
      "items": {
        "type": "object",
        "required": ["memory_ids", "connection_type", "description"],
        "properties": {
          "memory_ids": { "type": "array", "items": { "type": "string" } },
          "connection_type": {
            "type": "string",
            "enum": [
              "same_topic",
              "same_person",
              "contradiction",
              "update",
              "pattern",
              "cause_effect",
              "follow_up"
            ]
          },
          "description": { "type": "string" },
          "insight": { "type": ["string", "null"] },
          "suggested_action": { "type": ["string", "null"] }
        }
      }
    }
  }
}
```

### Example (function `arguments`)

```json
{
  "chains": [
    {
      "memory_ids": ["mem_new_01", "mem_a77", "mem_b12"],
      "connection_type": "same_person",
      "description": "All three memos discuss Ana’s birthday: gift ideas, party slot, and follow-up to buy perfume.",
      "insight": "You tend to log Ana-related items in short bursts; consider one consolidated birthday project note.",
      "suggested_action": "Merge into a single timeline project with subtasks"
    }
  ]
}
```

---

## Contract 6: Conflict Detection (Prompt 4.6)

**Function name:** `detect_conflicts`

### Kotlin input

```kotlin
sealed class AiInput {
    data class ConflictCheck(
        val newMemory: Memory,
        val candidates: List<Memory>
    ) : AiInput()
}
```

### Kotlin output

```kotlin
enum class ConflictKind { UPDATE, CONTRADICTION, CORRECTION }
enum class ConflictRecommendation {
    MARK_OLD_AS_SUPERSEDED,
    ASK_USER,
    KEEP_BOTH
}

data class ConflictResult(
    val oldMemoryId: String,
    val newMemoryId: String,
    val conflictType: ConflictKind,
    val whatChanged: String,
    val oldValue: String,
    val newValue: String,
    val recommendation: ConflictRecommendation
)
```

`List<ConflictResult>` in Kotlin. JSON field: `conflicts`.

### JSON Schema (`detect_conflicts` — `parameters`)

```json
{
  "type": "object",
  "required": ["conflicts"],
  "properties": {
    "conflicts": {
      "type": "array",
      "items": {
        "type": "object",
        "required": [
          "old_memory_id",
          "new_memory_id",
          "conflict_type",
          "what_changed",
          "old_value",
          "new_value",
          "recommendation"
        ],
        "properties": {
          "old_memory_id": { "type": "string" },
          "new_memory_id": { "type": "string" },
          "conflict_type": {
            "type": "string",
            "enum": ["update", "contradiction", "correction"]
          },
          "what_changed": { "type": "string" },
          "old_value": { "type": "string" },
          "new_value": { "type": "string" },
          "recommendation": {
            "type": "string",
            "enum": [
              "mark_old_as_superseded",
              "ask_user",
              "keep_both"
            ]
          }
        }
      }
    }
  }
}
```

### Example (function `arguments`)

```json
{
  "conflicts": [
    {
      "old_memory_id": "mem_dentist_01",
      "new_memory_id": "mem_dentist_99",
      "conflict_type": "update",
      "what_changed": "Dentist appointment rescheduled from morning to 3:15 PM",
      "old_value": "2026-04-28T09:00",
      "new_value": "2026-04-28T15:15",
      "recommendation": "mark_old_as_superseded"
    }
  ]
}
```

---

## Contract 7: Bulk Import (Prompt 4.7)

**Function name:** `process_import`

### Kotlin input

```kotlin
sealed class AiInput {
    data class BulkImport(
        val rawText: String,
        val currentDateIso: String
    ) : AiInput()
}
```

### Kotlin output

```kotlin
data class BulkImportResult(
    val importedMemories: List<BulkImportedMemoryItem>,
    val totalNotesFound: Int,
    val sourceDetected: String?
)

data class BulkImportedMemoryItem(
    val originalText: String,
    val cleanedText: String,
    val category: String,
    val intent: String,
    val urgency: String,
    val entities: Map<String, Any>,
    val dates: List<Map<String, Any>>,
    val actions: List<Map<String, Any>>
)
```

*Implementation tip:* `Map<String, Any>` mirrors parsed JSON; production code can replace with a typed DTO after validation.

### JSON Schema (`process_import` — `parameters`)

```json
{
  "type": "object",
  "required": ["imported_memories", "total_notes_found"],
  "properties": {
    "imported_memories": {
      "type": "array",
      "items": {
        "type": "object",
        "required": [
          "original_text",
          "cleaned_text",
          "category",
          "intent",
          "urgency",
          "entities",
          "dates",
          "actions"
        ],
        "properties": {
          "original_text": { "type": "string" },
          "cleaned_text": { "type": "string" },
          "category": { "type": "string" },
          "intent": { "type": "string" },
          "urgency": { "type": "string" },
          "entities": { "type": "object" },
          "dates": { "type": "array", "items": { "type": "object" } },
          "actions": { "type": "array", "items": { "type": "object" } }
        }
      }
    },
    "total_notes_found": { "type": "integer", "minimum": 0 },
    "source_detected": { "type": ["string", "null"] }
  }
}
```

### Example (function `arguments`)

```json
{
  "imported_memories": [
    {
      "original_text": "- call mom\\n- fix bike chain",
      "cleaned_text": "Call mom. Fix bike chain.",
      "category": "task",
      "intent": "do_something",
      "urgency": "medium",
      "entities": {
        "people": [{ "name": "mom", "relationship": "parent" }],
        "places": ["home garage"],
        "amounts": []
      },
      "dates": [],
      "actions": [
        { "text": "Call mom", "verb": "call", "status": "pending" },
        { "text": "Fix bike chain", "verb": "fix", "status": "pending" }
      ]
    },
    {
      "original_text": "Idea: weekly review on Sundays",
      "cleaned_text": "Weekly personal review on Sundays",
      "category": "idea",
      "intent": "remember_info",
      "urgency": "low",
      "entities": { "people": [], "places": [], "amounts": [] },
      "dates": [
        {
          "original_text": "Sundays",
          "resolved_date": "2026-04-27",
          "resolved_time": null,
          "is_all_day": true
        }
      ],
      "actions": []
    }
  ],
  "total_notes_found": 2,
  "source_detected": "ChatGPT export"
}
```

---

## Contract 8: Photo + OCR (Prompt 4.8)

**Function name:** `analyze_photo_memory`

**Kotlin input:** `AiInput.PhotoMemory`

```kotlin
sealed class AiInput {
    data class PhotoMemory(
        val imagePath: String,
        val audioPath: String?,
        val currentDateIso: String
    ) : AiInput()
}
```

### Kotlin output

`PhotoMemoryAnalysisResult` embeds a full `AiAnalysisResult` (Contract 1) in `analysis`, plus image/OCR fields. `ocrText` **duplicates** OCR text for fast persistence alongside nested analysis.

```kotlin
enum class PhotoImageKind {
    RECEIPT, BUSINESS_CARD, DOCUMENT, PRODUCT,
    WHITEBOARD, LABEL, SCREENSHOT, GENERAL_PHOTO
}

data class PhotoMemoryAnalysisResult(
    val ocrText: String,
    val imageDescription: String,
    val voiceTranscription: String?,
    val detectedType: PhotoImageKind,
    val analysis: AiAnalysisResult
)
```

`AiAnalysisResult` / `AnalyzedSegment` / `ExtractedAction` / `EntityExtraction` / `ResolvedDate` are exactly as in Contract 1.

### JSON Schema (`analyze_photo_memory` — `parameters`)

```json
{
  "type": "object",
  "required": [
    "image_description",
    "extracted_text",
    "combined_analysis",
    "detected_type"
  ],
  "properties": {
    "image_description": { "type": "string" },
    "extracted_text": { "type": "string", "description": "OCR (same as ocrText in Kotlin)" },
    "voice_transcription": { "type": ["string", "null"] },
    "detected_type": {
      "type": "string",
      "enum": [
        "receipt",
        "business_card",
        "document",
        "product",
        "whiteboard",
        "label",
        "screenshot",
        "general_photo"
      ]
    },
    "combined_analysis": {
      "type": "object",
      "required": [
        "transcription",
        "segments",
        "is_single_topic",
        "summary"
      ],
      "description": "Same shape as analyze_memory (Contract 1).",
      "properties": {
        "transcription": { "type": ["string", "null"] },
        "is_single_topic": { "type": "boolean" },
        "summary": { "type": "string" },
        "segments": { "type": "array" }
      }
    }
  }
}
```

*Mapping:* `combined_analysis` deserializes to `AiAnalysisResult` using the same adapter as `analyze_memory` (the `segments` item schema is identical to Contract 1).

### Example (function `arguments`)

```json
{
  "image_description": "Close-up of a printed store receipt on a kitchen counter. Logo visible, line items and total.",
  "extracted_text": "NATURA  Av. Paulista, 1000  TOTAL  R$ 189,90  PIX  12/04/2026",
  "voice_transcription": "This is the gift for Ana, keep the receipt for warranty.",
  "detected_type": "receipt",
  "combined_analysis": {
    "transcription": "This is the gift for Ana, keep the receipt for warranty.",
    "is_single_topic": true,
    "summary": "Receipt for Ana's gift; user wants the receipt kept for warranty",
    "segments": [
      {
        "text": "Gift for Ana; keep Natura receipt for warranty",
        "category": "shopping",
        "category_confidence": 0.9,
        "secondary_category": "person",
        "intent": "remember_info",
        "urgency": "low",
        "sentiment": "positive",
        "actions": [
          {
            "text": "File receipt for warranty",
            "verb": "file",
            "status": "pending",
            "assigned_to": null,
            "due_date": null
          }
        ],
        "entities": {
          "people": [{ "name": "Ana", "relationship": "sister" }],
          "places": ["Av. Paulista"],
          "amounts": [{ "value": "189,90", "currency": "BRL" }],
          "products": ["Natura gift"],
          "organizations": ["Natura"]
        },
        "dates": [
          {
            "original_text": "12/04/2026 on receipt",
            "resolved_date": "2026-04-12",
            "resolved_time": null,
            "is_all_day": true,
            "reminder_suggested": false
          }
        ],
        "follow_up_suggestions": ["Link this receipt to Ana's birthday project"]
      }
    ]
  }
}
```

**Kotlin:** `ocrText` = `extracted_text`; `imageDescription` = `image_description`; `voiceTranscription` = `voice_transcription`; `detectedType` = `RECEIPT`; `analysis` = parsed `combined_analysis`.

---

## Contract 9: Widget Quick Summary (Prompt 4.9)

**Function name:** `generate_widget`  
`AI-PIPELINE.md` §4.9 describes free text; the implementation uses **function calling** for stable parsing. Wire format below is authoritative for code.

**Kotlin input:** `AiInput.Widget`

```kotlin
sealed class AiInput {
    data class Widget(
        val todayMemories: List<Memory>,
        val upcomingEvents: List<TimelineEvent>,
        val pendingTaskCount: Int
    ) : AiInput()
}
```

**Kotlin output:**

```kotlin
data class WidgetData(
    val title: String,
    val subtitle: String,
    val highlights: List<String>,
    val memoryCount: Int,
    val upcomingItemLine: String,
    val pendingTaskCount: Int,
    val insightLine: String
)
```

### JSON Schema (`generate_widget` — `parameters`)

```json
{
  "type": "object",
  "required": [
    "title",
    "subtitle",
    "highlights",
    "memory_count",
    "upcoming_item_line",
    "pending_task_count",
    "insight_line"
  ],
  "properties": {
    "title": { "type": "string", "maxLength": 40 },
    "subtitle": { "type": "string", "maxLength": 60 },
    "highlights": {
      "type": "array",
      "maxItems": 3,
      "items": { "type": "string" }
    },
    "memory_count": { "type": "integer", "minimum": 0 },
    "upcoming_item_line": {
      "type": "string",
      "description": "Most important upcoming item (event/deadline)"
    },
    "pending_task_count": { "type": "integer", "minimum": 0 },
    "insight_line": { "type": "string" }
  }
}
```

### Example (function `arguments`)

```json
{
  "title": "Today — Apr 25",
  "subtitle": "3 pending tasks · 5 memories",
  "highlights": [
    "School form due Mon",
    "Dentist follow-up open",
    "Q3 hiring note with Rita"
  ],
  "memory_count": 5,
  "upcoming_item_line": "School form — due April 27 (high priority)",
  "pending_task_count": 3,
  "insight_line": "You capture more tasks after 8pm; batch morning review"
}
```

---

## Contract 10: Daily Insights

**Endpoint:** `POST api/daily-insights`

Daily insights are generated from compact memory inputs. Android keeps the previous non-expired batch visible while a refresh is running, treats a batch as stale after 6h, and expires it at the next local 04:00.

### Kotlin network DTOs

```kotlin
data class DailyInsightsRequest(
    val memories: List<DailyInsightMemoryDto>,
    val language: String? = null,
    val date: String? = null
)

data class DailyInsightMemoryDto(
    val id: String,
    val title: String,
    val text: String? = null,
    val category: String? = null,
    val urgency: String? = null,
    val due: String? = null,
    val actionFlags: List<String>? = null,      // JSON: action_flags
    val hasActions: Boolean? = null,           // JSON: has_actions
    val hasPendingAction: Boolean? = null,     // JSON: has_pending_action
    val updatedAt: String? = null
)

data class DailyInsightsResponse(
    val insights: List<DailyInsightDto>
)

data class DailyInsightDto(
    val title: String?,
    val body: String?,
    val actionLabel: String?,                  // JSON: action_label
    val sourceMemoryIds: List<String>?,        // JSON: source_memory_ids
    val priority: String?
)
```

### JSON request

```json
{
  "language": "pt-BR",
  "date": "2026-04-30",
  "memories": [
    {
      "id": "memory-id",
      "title": "Enviar proposta para Ana",
      "text": "Preciso enviar a proposta revisada para Ana hoje.",
      "category": "task",
      "urgency": "high",
      "due": "2026-04-30",
      "action_flags": ["Enviar proposta revisada"],
      "has_actions": true,
      "has_pending_action": true,
      "updatedAt": "2026-04-30T12:00:00Z"
    }
  ]
}
```

### JSON response

```json
{
  "insights": [
    {
      "title": "Proposta da Ana ainda hoje",
      "body": "Voce marcou a proposta como urgente e com acao pendente para hoje.",
      "action_label": "Revisar",
      "source_memory_ids": ["memory-id"],
      "priority": "high"
    }
  ]
}
```

Android persists each generated batch as 3-5 `DailyInsightEntity` rows when enough signal exists. If cloud AI is unavailable, Android may persist 1-3 lightweight template insights grounded only in saved titles, dates, and actions.

---

*End of AI-CONTRACT.md v1.0.*
