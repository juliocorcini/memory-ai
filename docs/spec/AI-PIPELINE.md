# Memory AI — AI Processing Pipeline v5 (The Super AI File)

> Gemma 4 E2B/E4B. **Three-tier audio:** ≤30s native Gemma; **>30s–10 min** Whisper.cpp (base Q8_0) → text → Gemma; **meeting mode** Whisper.cpp sliding window (30s / 5s stride) + Gemma on text. Function calling. Every prompt. Every scenario.

**Version:** 5.0 (Gemma 4 Rewrite — THE definitive AI reference)
**Date:** 2026-04-25

**Contracts:** Authoritative JSON ↔ Kotlin types and function names are in `AI-CONTRACT.md` (v1.0+). This file holds prompts and tool sketches; on any structural conflict, `AI-CONTRACT.md` wins. Widget (§4.9) uses the `generate_widget` function schema defined there.

---

## 1. The Gemma 4 Revolution

### What Changed and Why

**v4 (previous):** Gemma 2B (4-bit) via MediaPipe + Whisper.cpp for transcription
**v5 (now):** Gemma 4 E2B/E4B — ONE model does structured understanding; **short audio (≤ 30s)** can use native audio in a single call; **longer audio** and **meeting chunks** are transcribed with **Whisper.cpp** first, then analyzed as text (see **three-tier** audio architecture below).

**Why Gemma 4 changes everything:**

1. **Native audio input (short clips only)** — Gemma 4 E2B/E4B can process raw audio directly for **recordings up to 30 seconds per prompt** (see constraint below). For typical quick captures, one model call can still do transcription + analysis together.

   **Three-tier audio architecture (authoritative):**
   - **Tier 1 — Audio ≤ 30s:** Gemma 4 **native audio** → single-pass transcription + analysis (one call; best path).
   - **Tier 2 — Audio > 30s (up to 10 min product cap):** **Whisper.cpp** (base **Q8_0**, ~78 MB on disk, ~190 MB RAM at inference) → **text** → Gemma 4 text analysis. Batch after record → stop (e.g. ~5 s audio in ~1–2 s on target hardware).
   - **Tier 3 — Meeting mode (5-min chunks):** **Whisper.cpp** with **sliding window** (30 s window, 5 s stride) for **partial** live text + **per-chunk** full transcription of each 5-min segment → text → Gemma 4 per chunk. Apache 2.0–compatible; **99 languages**; no network; JNI on Android; **~1.6×** faster than real-time on Pixel 8 (reference); **not** concurrent with Gemma in the same process—schedule sequentially.

   **CRITICAL CONSTRAINT: Gemma 4 audio input is limited to 30 seconds maximum per prompt (25 tokens/second, 750 tokens max for audio).** For recordings longer than 30 seconds, the pipeline **MUST** transcribe to text first via **Whisper.cpp**, then pass **text** to Gemma 4 for analysis.
2. **Native function calling / structured JSON** — Instead of hoping the LLM outputs valid JSON, Gemma 4 has built-in structured output support. Define the schema → model outputs conforming data. MUCH more reliable than Gemma 2B.
3. **128K context window** — Can process very long texts, including entire meeting transcripts.
4. **Apache 2.0 license** — Completely free for commercial use, no legal ambiguity.
5. **Smaller + better** — E2B (~1.5GB at Q4) outperforms Gemma 3 27B on several tasks. E4B (~5GB at Q4) has thinking mode and deeper reasoning.
6. **140+ languages** — Native multilingual support, no language-specific code needed.
7. **52 tokens/sec on Samsung S26 Ultra** — Fast enough for real-time streaming.
8. **60% less battery drain** than previous generation.

### Model Comparison: E2B vs E4B

| Aspect | Gemma 4 E2B | Gemma 4 E4B |
|--------|-------------|-------------|
| Effective params | ~2.3B | ~4.5B |
| RAM (Q4) | ~1.5-3 GB | ~5 GB |
| Download size (Q4) | ~1.6 GB | ~3.2 GB |
| Context window | 128K tokens | 128K tokens |
| Audio input | Yes (native, **≤ 30s per prompt**) | Yes (native, **≤ 30s per prompt**) |
| Image input | Yes | Yes |
| Function calling | Yes | Yes |
| Thinking mode | No | Yes |
| Tool use | Yes | Yes |
| Speed (flagship GPU) | ~50+ tokens/sec | ~15-25 tokens/sec |
| Speed (mid-range CPU) | ~5-15 tokens/sec | ~3-8 tokens/sec |
| Min Android | 6GB+ RAM devices | 8GB+ RAM devices |
| License | Apache 2.0 | Apache 2.0 |
| Best for | Most phones, quick analysis | Flagship phones, deep reasoning |

### Integration Path

```kotlin
// Primary: LiteRT-LM (Google's recommended runtime for Gemma 4)
dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:latest")
}

// Alternative: Google AI Edge SDK
dependencies {
    implementation("com.google.ai.edge:ai-edge-sdk:0.3.0")
}

// Fallback: MediaPipe LLM Inference (deprecated but still works)
dependencies {
    implementation("com.google.mediapipe:tasks-genai:0.10.20")
}
```

---

## 2. Device Tier Strategy

```
Tier 1: Flagship phones (8GB+ RAM, NPU)
├── Use Gemma 4 E4B (best quality, thinking mode)
├── Short audio (≤ 30s): native audio → transcription + understanding in ONE call
├── Long audio / meetings: **Whisper.cpp** transcribe first → Gemma 4 on text; full meeting mode support (sliding window + chunk STT)
├── Speed: ~15-25 tokens/sec
└── All features at maximum quality

Tier 2: Mid-range phones (6-8GB RAM)
├── Use Gemma 4 E2B (excellent quality, fastest)
├── Short audio (≤ 30s): native audio → one call; longer: **Whisper.cpp** → text → Gemma 4
├── Meeting mode: shorter meetings (< 30 min), chunks transcribed then analyzed as text
├── Speed: ~5-15 tokens/sec (CPU), ~30-50 tokens/sec (GPU)
└── All features at great quality

Tier 3: Older phones (4-6GB RAM)
├── Use Gemma 4 E2B with conservative memory management
├── If doesn't fit: Whisper.cpp (tiny) + Cloud AI for analysis
├── Meeting mode: not recommended (use basic voice capture)
└── Good quality, some features limited

Tier 4: Very old phones (< 4GB RAM)
├── **Whisper.cpp** (lightweight STT) + Cloud AI when online where device can load models
├── Basic local save when offline (raw audio; retry when resources allow)
├── Functional but limited AI
└── Encourage device upgrade for best experience

Fallback chain: E4B → E2B → Cloud API (Groq/Gemini) → **Whisper.cpp** (transcription only) + Basic save
```

---

## 3. Architecture Options for Audio Processing

### Option A: Single-Pass Audio → Structured Output (PREFERRED)

```
USER RECORDS AUDIO
        │
        ▼
┌─────────────────────────────────┐
│  Gemma 4 E2B/E4B                │
│  Input: raw audio + prompt       │
│  Output: structured JSON with:   │
│  - Transcription                 │
│  - Splits (if multi-topic)       │
│  - Categories                    │
│  - Entities                      │
│  - Dates                         │
│  - Actions                       │
│  - Meaning analysis              │
│  ALL IN ONE CALL (audio ≤ 30s)  │
└─────────────────────────────────┘
```

**CRITICAL CONSTRAINT:** Native audio in this path is only valid for **≤ 30 seconds** of audio per prompt (25 tokens/second, 750 max audio tokens). If the recording exceeds 30 seconds, do **not** pass raw audio to Gemma 4; transcribe first with **Whisper.cpp**, then run the same structured analysis on **text**.

**Pros:** One model, one call (for short audio), maximum coherence between transcription and analysis
**Cons:** Slower for the single call (~15-30 sec), if audio processing fails everything fails, no live preview text; **30s cap** means long clips need two-pass transcription → Gemma 4 on text

### Option B: Two-Pass — Preview + Deep Analysis (RECOMMENDED DEFAULT)

```
USER RECORDS AUDIO
        │
        ├──▶ [When needed: long / meeting] Whisper.cpp streaming (30s / 5s) live partial text
        │
        ▼
┌──────────────────────────┐
│  INSTANT: Save audio +   │ → User sees "Memory saved ✓"
│  preview / partial text  │ → Card in feed with preview text
│  to DB                   │
└──────────┬───────────────┘
           │ (WorkManager, background)
           ▼
┌──────────────────────────┐
│  Gemma 4 Analysis        │ → If audio **≤ 30s**: raw audio → structured JSON
│  (see §5.1 branching)   │ → If audio **> 30s**: text from STT → same JSON
│  Transcription + ALL     │   (Transcription + ALL analysis, one Gemma call)
└──────────┬───────────────┘
           │
           ▼
┌──────────────────────────┐
│  Store results, update   │ → Card updates with categories,
│  DB, schedule reminders  │   entities, actions, dates
└──────────────────────────┘
```

**Pros:** User gets instant feedback (preview text), deep analysis happens in background, live preview during recording
**Cons:** Two engines for long audio (**Whisper.cpp** for STT + Gemma 4 for analysis), slightly more complex; Gemma+Whisper must not run **concurrent** inference—serialize jobs

### Decision: Use Option B as Default

Option B gives the best user experience: instant save + live preview + deep background analysis. Option A can be offered as "Direct AI Processing" toggle for users who prefer fewer steps.

---

## 4. All AI Prompts — Complete Reference

### 4.1 PROMPT: Unified Memory Analysis (The Core Prompt)

This is the MAIN prompt that processes every memory. It uses Gemma 4's function calling for structured output.

**When used:** After every voice or text capture
**Model:** Gemma 4 E2B or E4B
**Input:** **Audio file (≤ 30s only; longer audio → transcribe to text first)** OR text
**Output:** Structured JSON (via function calling)

```
SYSTEM:
You are a personal memory assistant embedded in a mobile app. You analyze voice 
notes and text that users capture throughout their day. Your job is to deeply 
understand what was said and extract ALL useful structured information.

You MUST respond by calling the `analyze_memory` function with the complete analysis.

TOOLS:
{
  "name": "analyze_memory",
  "description": "Analyze a user's memory and extract structured information",
  "parameters": {
    "type": "object",
    "required": ["transcription", "title", "segments", "is_single_topic", "summary"],
    "properties": {
      "transcription": {
        "type": "string",
        "description": "Clean transcription of the audio (remove filler words like um, eh, uh)"
      },
      "title": {
        "type": "string",
        "description": "Short, specific, display-ready title for the whole memory, same language as the note, with no generic prefixes"
      },
      "segments": {
        "type": "array",
        "description": "Each distinct topic becomes a separate segment. Single-topic = 1 segment.",
        "items": {
          "type": "object",
          "required": ["title", "text", "category", "intent", "urgency"],
          "properties": {
            "title": {
              "type": "string",
              "description": "Short, specific, display-ready title for this segment"
            },
            "text": {
              "type": "string",
              "description": "Clean text of this segment"
            },
            "category": {
              "type": "string",
              "enum": ["task", "idea", "person", "event", "health", "financial", "shopping", "location", "learning", "general"]
            },
            "intent": {
              "type": "string",
              "enum": ["do_something", "remember_info", "track_status", "decide", "delegate", "emotional", "creative"]
            },
            "urgency": {
              "type": "string",
              "enum": ["high", "medium", "low", "none"]
            },
            "sentiment": {
              "type": "string",
              "enum": ["positive", "negative", "neutral", "anxious", "excited"]
            },
            "actions": {
              "type": "array",
              "items": {
                "type": "object",
                "properties": {
                  "text": {"type": "string"},
                  "verb": {"type": "string"},
                  "status": {"type": "string", "enum": ["pending", "in_progress", "done", "waiting"]},
                  "assigned_to": {"type": "string", "nullable": true}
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
                    "properties": {
                      "name": {"type": "string"},
                      "relationship": {"type": "string", "nullable": true}
                    }
                  }
                },
                "places": {"type": "array", "items": {"type": "string"}},
                "amounts": {
                  "type": "array",
                  "items": {
                    "type": "object",
                    "properties": {
                      "value": {"type": "string"},
                      "currency": {"type": "string"}
                    }
                  }
                },
                "products": {"type": "array", "items": {"type": "string"}},
                "organizations": {"type": "array", "items": {"type": "string"}}
              }
            },
            "dates": {
              "type": "array",
              "items": {
                "type": "object",
                "properties": {
                  "original_text": {"type": "string"},
                  "resolved_date": {"type": "string", "description": "ISO format YYYY-MM-DD"},
                  "resolved_time": {"type": "string", "nullable": true, "description": "HH:MM 24h format"},
                  "is_all_day": {"type": "boolean"}
                }
              }
            },
            "follow_up_suggestions": {
              "type": "array",
              "items": {"type": "string"}
            }
          }
        }
      },
      "is_single_topic": {"type": "boolean"},
      "summary": {
        "type": "string",
        "description": "One-sentence summary of the entire note"
      }
    }
  }
}

USER:
[If audio input]: <audio>path/to/recording.wav</audio>
[If text input]: "{user_typed_text}"

Context — current date: {YYYY-MM-DD}, day: {day_of_week}
Known people: {comma_separated_list_of_known_people_names_and_relationships}
```

**Example input:** Audio of user saying "I need to buy milk... Oh and call the dentist tomorrow... My sister Ana's birthday is next week, she likes that perfume from Natura"

**Expected output (function call):**
```json
{
  "name": "analyze_memory",
    "arguments": {
      "transcription": "I need to buy milk. Oh and call the dentist tomorrow. My sister Ana's birthday is next week, she likes that perfume from Natura.",
      "title": "Milk, dentist, and Ana's gift",
      "segments": [
        {
          "title": "Buy milk",
          "text": "Buy milk",
        "category": "shopping",
        "intent": "do_something",
        "urgency": "low",
        "sentiment": "neutral",
        "actions": [{"text": "Buy milk", "verb": "buy", "status": "pending", "assigned_to": null}],
        "entities": {"people": [], "places": [], "amounts": [], "products": ["milk"], "organizations": []},
        "dates": [],
        "follow_up_suggestions": ["Add to shopping list?"]
        },
        {
          "title": "Call dentist tomorrow",
          "text": "Call the dentist tomorrow",
        "category": "task",
        "intent": "do_something",
        "urgency": "high",
        "sentiment": "neutral",
        "actions": [{"text": "Call the dentist", "verb": "call", "status": "pending", "assigned_to": null}],
        "entities": {"people": [{"name": "dentist", "relationship": "healthcare_provider"}], "places": [], "amounts": [], "products": [], "organizations": []},
        "dates": [{"original_text": "tomorrow", "resolved_date": "2026-04-26", "resolved_time": "09:00", "is_all_day": true}],
        "follow_up_suggestions": ["I'll remind you tomorrow morning"]
      },
      {
        "title": "Ana's birthday gift",
        "text": "Sister Ana's birthday is next week, she likes Natura perfume",
        "category": "person",
        "intent": "remember_info",
        "urgency": "medium",
        "sentiment": "positive",
        "actions": [{"text": "Get birthday gift for Ana", "verb": "buy", "status": "pending", "assigned_to": null}],
        "entities": {"people": [{"name": "Ana", "relationship": "sister"}], "places": [], "amounts": [], "products": ["Natura perfume"], "organizations": ["Natura"]},
        "dates": [{"original_text": "next week", "resolved_date": "2026-05-02", "resolved_time": null, "is_all_day": true}],
        "follow_up_suggestions": ["Set reminder to buy gift?", "Ana likes blue (from previous memories)"]
      }
    ],
    "is_single_topic": false,
    "summary": "Shopping, dentist appointment, and sister's birthday gift ideas"
  }
}
```

---

### 4.2 PROMPT: Meeting Mode Analysis

**When used:** User explicitly starts a "Meeting" recording
**Model:** Gemma 4 E4B (preferred for quality) or E2B
**Input:** **Text transcript** of meeting segments (5-minute chunks are **> 30s** — **cannot** use native audio per chunk; each chunk is transcribed by **Whisper.cpp** first; live partials use the same engine with a **30s / 5s** sliding window). Optional: final merge pass over **merged transcript text** only.
**Output:** Meeting summary with speaker diarization

```
SYSTEM:
You are analyzing a meeting recording. Multiple people are speaking.
Your job is to:
1. Identify different speakers (Speaker 1, Speaker 2, etc.)
2. Transcribe what each speaker said
3. Create a structured meeting summary
4. Extract ALL action items with who is responsible

Call the `analyze_meeting` function with your analysis.

TOOLS:
{
  "name": "analyze_meeting",
  "parameters": {
    "type": "object",
    "required": ["speakers", "transcript_segments", "summary", "action_items", "key_decisions", "topics_discussed"],
    "properties": {
      "speakers": {
        "type": "array",
        "description": "Detected speakers",
        "items": {
          "type": "object",
          "properties": {
            "id": {"type": "string", "description": "speaker_1, speaker_2, etc."},
            "estimated_name": {"type": "string", "nullable": true, "description": "If a name is mentioned"},
            "speaking_time_percent": {"type": "number"}
          }
        }
      },
      "transcript_segments": {
        "type": "array",
        "items": {
          "type": "object",
          "properties": {
            "speaker_id": {"type": "string"},
            "text": {"type": "string"},
            "timestamp_start": {"type": "string", "nullable": true}
          }
        }
      },
      "summary": {"type": "string", "description": "2-5 sentence meeting summary"},
      "action_items": {
        "type": "array",
        "items": {
          "type": "object",
          "properties": {
            "text": {"type": "string"},
            "assigned_to": {"type": "string", "nullable": true},
            "due_date": {"type": "string", "nullable": true}
          }
        }
      },
      "key_decisions": {"type": "array", "items": {"type": "string"}},
      "topics_discussed": {"type": "array", "items": {"type": "string"}},
      "duration_minutes": {"type": "number"},
      "meeting_type": {
        "type": "string",
        "enum": ["status_update", "brainstorm", "decision", "planning", "one_on_one", "general"]
      }
    }
  }
}

USER:
(Per-chunk or full pass): Pass **transcribed text** for each segment, not raw meeting audio, e.g.:
"Transcript (chunk 1 / full): {transcript_text}"

Context — current date: {YYYY-MM-DD}
Meeting started by: {user_name}
Known colleagues: {list_of_known_people}
```

---

### 4.3 PROMPT: On-Demand Report Generation

**When used:** User requests a report (today, this week, this month, custom)
**Model:** Gemma 4 E2B or E4B
**Input:** List of memories for the requested period (text, not audio)
**Output:** Structured report

```
SYSTEM:
You are generating a personal report based on the user's memories.
Analyze ALL the memories provided and create a comprehensive, insightful report.
Look for patterns, identify what's urgent, celebrate accomplishments, and surface insights.

Call the `generate_report` function with your analysis.

TOOLS:
{
  "name": "generate_report",
  "parameters": {
    "type": "object",
    "required": ["period", "total_memories", "sections"],
    "properties": {
      "period": {"type": "string", "description": "e.g., 'April 21-25, 2026'"},
      "total_memories": {"type": "integer"},
      "sections": {
        "type": "object",
        "properties": {
          "time_sensitive": {
            "type": "array",
            "description": "Upcoming events, deadlines, overdue items",
            "items": {"type": "object", "properties": {"text": {"type": "string"}, "date": {"type": "string"}, "urgency": {"type": "string"}}}
          },
          "pending_tasks": {
            "type": "array",
            "items": {"type": "object", "properties": {"text": {"type": "string"}, "since_date": {"type": "string"}}}
          },
          "completed_tasks": {
            "type": "array",
            "items": {"type": "string"}
          },
          "ideas_captured": {
            "type": "array",
            "items": {"type": "string"}
          },
          "people_mentioned": {
            "type": "array",
            "items": {"type": "object", "properties": {"name": {"type": "string"}, "count": {"type": "integer"}, "context": {"type": "string"}}}
          },
          "patterns_detected": {
            "type": "array",
            "description": "Recurring themes, repeated complaints, habits",
            "items": {"type": "string"}
          },
          "financial_summary": {
            "type": "object",
            "nullable": true,
            "properties": {
              "total_mentioned": {"type": "string"},
              "items": {"type": "array", "items": {"type": "string"}}
            }
          },
          "health_notes": {
            "type": "array",
            "nullable": true,
            "items": {"type": "string"}
          },
          "insights": {
            "type": "array",
            "description": "Non-obvious observations the AI notices",
            "items": {"type": "string"}
          }
        }
      },
      "executive_summary": {"type": "string", "description": "3-5 sentence overview of the period"}
    }
  }
}

USER:
Generate a {period_type} report.
Period: {start_date} to {end_date}

Memories for this period:
{memories_json_array}
```

---

### 4.4 PROMPT: Conversational Assistant (Chat with Memories)

**When used:** User asks a question in the chat interface
**Model:** Gemma 4 E2B or E4B (on-device) / Cloud LLM for Pro
**Input:** User question + relevant memories (retrieved by search)
**Output:** Natural language answer

```
SYSTEM:
You are the user's personal memory assistant. You have access to their saved memories.
Answer their question based ONLY on information from their memories.
If you don't have enough information, say so honestly.
Always cite which memory/date your answer comes from.
Be concise and helpful.

Call the `chat_response` function with your answer.

TOOLS:
{
  "name": "chat_response",
  "parameters": {
    "type": "object",
    "required": ["answer", "source_memory_ids", "follow_up_suggestions"],
    "properties": {
      "answer": {"type": "string"},
      "source_memory_ids": {
        "type": "array",
        "items": {"type": "string"},
        "description": "IDs of memories used to answer"
      },
      "confidence": {
        "type": "string",
        "enum": ["high", "medium", "low"],
        "description": "How confident you are in the answer"
      },
      "follow_up_suggestions": {
        "type": "array",
        "items": {"type": "string"},
        "description": "Suggested follow-up questions"
      }
    }
  }
}

USER:
Question: "{user_question}"

Relevant memories:
{list_of_memories_with_ids_and_dates}
```

---

### 4.5 PROMPT: Memory Chain Detection

**When used:** After new memory is processed, and periodically (every 6 hours)
**Model:** Gemma 4 E2B
**Input:** New memory + list of recent/similar memories
**Output:** Detected connections

```
SYSTEM:
Analyze these memories and find meaningful connections between them.
Look for: shared topics, people, ongoing situations, contradictions, patterns, or cause-and-effect.
Only report REAL connections, not superficial ones.

Call the `detect_chains` function.

TOOLS:
{
  "name": "detect_chains",
  "parameters": {
    "type": "object",
    "required": ["chains"],
    "properties": {
      "chains": {
        "type": "array",
        "items": {
          "type": "object",
          "properties": {
            "memory_ids": {"type": "array", "items": {"type": "string"}},
            "connection_type": {
              "type": "string",
              "enum": ["same_topic", "same_person", "contradiction", "update", "pattern", "cause_effect", "follow_up"]
            },
            "description": {"type": "string"},
            "insight": {"type": "string", "nullable": true, "description": "Non-obvious insight from this chain"},
            "suggested_action": {"type": "string", "nullable": true}
          }
        }
      }
    }
  }
}

USER:
New memory (just saved): {new_memory_json}

Recent/similar memories to compare against:
{list_of_candidate_memories}
```

---

### 4.6 PROMPT: Conflict Detection

**When used:** When a new memory might contradict an existing one
**Model:** Gemma 4 E2B
**Input:** New memory + potentially conflicting memories
**Output:** Conflict analysis

```
SYSTEM:
Compare the new memory against existing ones. Determine if there are any 
UPDATES or CONTRADICTIONS (e.g., changed phone number, rescheduled meeting, 
different price for the same thing).

Call the `detect_conflicts` function.

TOOLS:
{
  "name": "detect_conflicts",
  "parameters": {
    "type": "object",
    "required": ["conflicts"],
    "properties": {
      "conflicts": {
        "type": "array",
        "items": {
          "type": "object",
          "properties": {
            "old_memory_id": {"type": "string"},
            "new_memory_id": {"type": "string"},
            "conflict_type": {"type": "string", "enum": ["update", "contradiction", "correction"]},
            "what_changed": {"type": "string"},
            "old_value": {"type": "string"},
            "new_value": {"type": "string"},
            "recommendation": {"type": "string", "enum": ["mark_old_as_superseded", "ask_user", "keep_both"]}
          }
        }
      }
    }
  }
}

USER:
New memory: {new_memory_json}
Potentially conflicting memories: {list_of_similar_memories}
```

---

### 4.7 PROMPT: Bulk Import Processing

**When used:** User pastes multiple notes at once (from ChatGPT, other apps, etc.)
**Model:** Gemma 4 E2B or E4B
**Input:** Large text block with multiple notes
**Output:** Separated and analyzed notes

```
SYSTEM:
The user is importing notes from another app. The input contains multiple 
separate notes mixed together. Your job is to:
1. Separate each distinct note
2. Analyze each one as if it were a new memory
3. Return an array of analyzed memories

Call the `process_import` function.

TOOLS:
{
  "name": "process_import",
  "parameters": {
    "type": "object",
    "required": ["imported_memories"],
    "properties": {
      "imported_memories": {
        "type": "array",
        "items": {
          "type": "object",
          "properties": {
            "original_text": {"type": "string"},
            "cleaned_text": {"type": "string"},
            "category": {"type": "string"},
            "intent": {"type": "string"},
            "urgency": {"type": "string"},
            "entities": {"type": "object"},
            "dates": {"type": "array"},
            "actions": {"type": "array"}
          }
        }
      },
      "total_notes_found": {"type": "integer"},
      "source_detected": {"type": "string", "nullable": true, "description": "e.g., 'ChatGPT export', 'plain text'"}
    }
  }
}

USER:
The user imported the following text. Separate it into individual notes and analyze each one:

"{pasted_text}"

Context — current date: {YYYY-MM-DD}
```

---

### 4.8 PROMPT: Photo + OCR Analysis

**When used:** User captures a photo with voice annotation
**Model:** Gemma 4 E4B (for image + audio) or E2B
**Input:** Image + optional audio annotation
**Output:** Structured analysis combining visual + verbal info

```
SYSTEM:
The user took a photo and optionally added a voice note about it.
Analyze both the image content and the voice annotation together.
Extract ALL useful information: text in the image (OCR), objects, context from the voice note.

Call the `analyze_photo_memory` function.

TOOLS:
{
  "name": "analyze_photo_memory",
  "parameters": {
    "type": "object",
    "required": ["image_description", "extracted_text", "combined_analysis"],
    "properties": {
      "image_description": {"type": "string"},
      "extracted_text": {"type": "string", "description": "Any text visible in the image (OCR)"},
      "voice_transcription": {"type": "string", "nullable": true},
      "combined_analysis": {
        "type": "object",
        "description": "Full analysis combining image + voice",
        "properties": {
          "category": {"type": "string"},
          "entities": {"type": "object"},
          "actions": {"type": "array"},
          "dates": {"type": "array"},
          "follow_up_suggestions": {"type": "array", "items": {"type": "string"}}
        }
      },
      "detected_type": {
        "type": "string",
        "enum": ["receipt", "business_card", "document", "product", "whiteboard", "label", "screenshot", "general_photo"],
        "description": "What kind of image this is"
      }
    }
  }
}

USER:
<image>path/to/photo.jpg</image>
[If voice annotation ≤30s]: <audio>path/to/annotation.wav</audio>
[If voice annotation >30s]: use transcribed text of annotation (STT) + same analysis prompt as text branch

Context — current date: {YYYY-MM-DD}
```

---

### 4.9 PROMPT: Widget Quick Summary

**When used:** Widget needs to display a quick summary for home screen
**Model:** Gemma 4 E2B (optimized for speed)
**Input:** Today's memories + upcoming events
**Output:** Brief widget content

```
SYSTEM:
Generate a brief summary for a home screen widget. Keep it extremely concise.
Maximum 3 lines of text.

USER:
Today's memories: {list}
Upcoming events (next 3 days): {list}
Pending tasks: {count}

Generate a widget summary with: most important upcoming item, count of pending tasks, 
and one brief insight.
```

---

### 4.10 PROMPT: Daily Insights

**When used:** Refreshing the feed's daily insight batch
**Model:** Cloud structured JSON when available; deterministic Android templates when unavailable
**Input:** Local-day memories + up to 7 days / 30 recent processed memories, excluding multi-topic parents when child segments exist
**Output:** 3-5 grounded insight cards when enough signal exists; 1-3 lightweight template cards on fallback

```
SYSTEM:
You are Memory AI creating a small set of personal daily insights from the user's saved memories.
Return ONLY valid JSON, no markdown and no extra text.
Use ONLY facts present in the input. Never invent people, places, deadlines, causes, or consequences.
Tone: light, personal, contextual, and varied. Do NOT write a mechanical task list, notification digest, or generic productivity tips.
Use dates, due fields, urgency, and action flags when relevant.

Each insight must have:
- "title": short and specific.
- "body": one or two natural sentences.
- "action_label": optional short action text when a clear next action exists.
- "source_memory_ids": one or more ids copied exactly from the input memories.
- "priority": "high", "medium", or "low".

Return exactly:
{"insights":[{"title":"<short contextual title>","body":"<grounded insight>","action_label":"<optional action>","source_memory_ids":["memory-id"],"priority":"medium"}]}

USER:
Date: {YYYY-MM-DD}
Language: {preferred_language}
Memories: {compact memory list with id, title, text, category, urgency, due, action_flags}
```

Android refresh policy:
- Keep showing the latest non-expired cache while a refresh runs.
- Stale after 6h (`stale_after_at`).
- Expire at next local 04:00.
- Refresh early after 3+ new processed memories since the batch.
- Refresh early when a new action/date/urgency memory exists and 30 minutes have passed.
- Enforce a general 90-minute minimum between generations.

---

## 5. Complete Processing Pipeline

### 5.1 Standard Memory (Voice or Text)

```
USER CAPTURES VOICE/TEXT
         │
         ├──▶ [LIVE] Whisper.cpp shows partial text (30s / 5s stream) when long / meeting; ≤30s may show waveform only until Gemma
         │
         ▼
┌─────────────────────────────────────────┐
│  INSTANT (< 1 second)                    │
│  1. Save audio file to internal storage  │
│  2. Save latest preview / partial text    │
│  3. Save GPS location (if permission)    │
│  4. Create memory in Room: status=PENDING│
│  5. Show "Memory saved ✓" + haptic       │
│  6. Card appears in feed with shimmer    │
│  USER IS FREE TO GO                      │
└──────────────┬──────────────────────────┘
               │
               ▼  (WorkManager background chain)
┌─────────────────────────────────────────┐
│  STEP 1: GEMMA 4 UNIFIED ANALYSIS       │
│  (5-20 seconds)                          │
│                                          │
│  Branch on **audio duration**:            │
│  • **Audio ≤ 30s:** Send **raw audio**   │
│    + prompt 4.1 (native audio path)     │
│  • **Audio > 30s (up to 10 min cap):**  │
│    1) Transcribe: **Whisper.cpp** (base  │
│       Q8_0) batch on full file or segment │
│    2) Send **transcript text** +        │
│       prompt 4.1 (no raw audio to Gemma)  │
│  • **Text capture:** Send text +         │
│    prompt 4.1 only                       │
│                                          │
│  Gemma 4 returns function call with:     │
│  ✓ Root + segment display titles         │
│  ✓ Clean transcription (from model or   │
│    echoed from STT when long audio)     │
│  ✓ Stream splitting                      │
│  ✓ Categorization                        │
│  ✓ Entity extraction (all types)         │
│  ✓ Date/time resolution                  │
│  ✓ Intent + meaning analysis             │
│  ✓ Action extraction + urgency           │
│  ✓ Sentiment                             │
│  ✓ Follow-up suggestions                 │
│                                          │
│  Function calling = reliable JSON        │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  STEP 2: VALIDATION + STORAGE            │
│  (< 2 seconds)                           │
│                                          │
│  1. Validate function call output        │
│  2. If multi-segment → create child      │
│     memories linked to parent            │
│  3. Store categories, entities, actions   │
│  4. Resolve people against known DB      │
│  5. Create timeline_events for dates     │
│  6. Schedule reminders (AlarmManager)    │
│  7. Remove shimmer, show full card       │
│  8. Push notification: "Memory analyzed" │
└──────────────┬──────────────────────────┘
               │
               ▼
┌─────────────────────────────────────────┐
│  STEP 3: EMBEDDING + CHAINS              │
│  (2-5 seconds)                           │
│                                          │
│  1. Generate embedding (EmbeddingGemma   │
│     or MiniLM)                           │
│  2. Compare with recent memories         │
│  3. If similarity > threshold → run      │
│     chain detection (prompt 4.5)         │
│  4. If potential conflict → run          │
│     conflict check (prompt 4.6)          │
│  5. If chains found → push notification  │
│     "We found connections in your        │
│      memories"                           │
└─────────────────────────────────────────┘
```

### 5.2 Meeting Recording (Progressive Processing)

The key insight: **process each 5-minute chunk WHILE the meeting is still being recorded** — but **5-minute chunks exceed Gemma 4’s 30s native-audio limit**, so **meeting chunks CANNOT use native audio**. For each chunk: **Whisper.cpp transcribes to text first** (batch per chunk; **sliding 30s / 5s** for in-meeting partials) → **Gemma 4 analyzes TEXT** (prompt 4.2) for meaning, entities, and speakers. This way, when the meeting ends, most of the work is already done — only the final chunk and the summary pass remain.

```
USER STARTS "MEETING MODE"
         │
         ▼
┌──────────────────────────────────────────────────┐
│  RECORDING + PROGRESSIVE PROCESSING               │
│                                                    │
│  [0:00 - 5:00] Record chunk 1                     │
│       └──▶ Save chunk_1.m4a                       │
│                                                    │
│  [5:00 - 10:00] Record chunk 2                    │
│       ├──▶ Save chunk_2.m4a                       │
│       └──▶ [WorkManager] Process chunk_1 →         │
│            STT (Whisper.cpp) → text                 │
│            → Gemma 4 **text** analysis (4.2)        │
│            → partial transcript + speakers         │
│            → store as meeting_chunk record         │
│                                                    │
│  [10:00 - 15:00] Record chunk 3                   │
│       ├──▶ Save chunk_3.m4a                       │
│       └──▶ [WorkManager] Process chunk_2            │
│                                                    │
│  ... continues every 5 minutes ...                 │
│                                                    │
│  [Timer visible] "Meeting in progress — 25:00"    │
│  [Live partial text via Whisper.cpp streaming]    │
│  [Processed chunks indicator: "3/5 analyzed"]      │
│  User taps "End Meeting"                           │
└──────────────┬───────────────────────────────────┘
               │
               ▼
┌──────────────────────────────────────────────────┐
│  FINAL PROCESSING (10-30 seconds only!)            │
│                                                    │
│  1. Process LAST chunk (the only unprocessed one)  │
│  2. MERGE all chunk results:                       │
│     - Combine partial transcripts                  │
│     - Unify speaker IDs across chunks              │
│     - Merge speaker timelines                      │
│  3. SUMMARY PASS: Send merged transcript to         │
│     Gemma 4 for final meeting analysis:            │
│     - Executive summary (2-5 sentences)            │
│     - Action items with assignees                  │
│     - Key decisions made                           │
│     - Topics discussed                             │
│  4. Save as "Meeting" memory type                  │
│  5. Push: "Meeting summary ready — 3 action items" │
└──────────────────────────────────────────────────┘
```

**Why progressive processing is better:**
- A 30-minute meeting has ~6 chunks. By the time the meeting ends, 5 are already processed.
- Final wait: only ~10-30 seconds (process 1 chunk + summary), NOT 2-3 minutes.
- If the app crashes mid-meeting, processed chunks are already saved.
- User sees "3/5 chunks analyzed" during recording — feels fast and reliable.

**Chunk processing prompt (per-chunk):** (input is **text** from STT, not raw audio — chunk is 5 min > 30s)
```
SYSTEM: You are given the transcript of a meeting segment (already transcribed from audio).
Identify speakers, refine wording if needed, and structure this segment.
This is chunk {N} of an ongoing meeting.
{If N > 1}: Previous speakers were: {speaker_list_from_previous_chunks}

USER: Transcript of segment {N}:
{chunk_transcript_text_from_stt}
```

**Summary merge prompt (after all chunks):**
```
SYSTEM: You have the full transcript of a meeting, assembled from chunks.
Create a comprehensive meeting summary.

USER: Full transcript:
{merged_transcript_all_chunks}

Context: Meeting duration: {total_minutes} minutes, {num_speakers} speakers
```

```kotlin
// Meeting chunk processing during recording
class MeetingChunkProcessor(
    private val gemmaEngine: GemmaEngine,
    private val meetingDao: MeetingDao
) {
    private val chunkResults = mutableListOf<ChunkResult>()

    fun processChunkInBackground(chunkPath: String, chunkIndex: Int) {
        val previousSpeakers = chunkResults.flatMap { it.speakers }.distinct()
        val transcript = whisperTranscriber.transcribeFile(chunkPath) // Whisper.cpp — chunk > 30s, no native audio
        val result = gemmaEngine.analyzeMeetingChunkTranscript(transcript, chunkIndex, previousSpeakers)
        chunkResults.add(result)
        meetingDao.insertChunkResult(result)
    }

    fun finalizeAfterLastChunk(meetingId: String): MeetingAnalysis {
        val mergedTranscript = chunkResults.joinToString("\n") { it.transcript }
        val finalAnalysis = gemmaEngine.analyzeMeetingSummary(mergedTranscript, chunkResults)
        meetingDao.saveMeetingAnalysis(meetingId, finalAnalysis)
        return finalAnalysis
    }
}
```

### 5.3 Bulk Import

```
USER PASTES TEXT FROM CHATGPT/OTHER APP
         │
         ▼
┌─────────────────────────────────────────┐
│  IMPORT SCREEN                           │
│  1. Show pasted text preview             │
│  2. "Process" button                     │
│  3. Send to Gemma 4 (prompt 4.7)        │
│  4. Show results: "Found 8 notes"       │
│  5. User reviews each note briefly       │
│  6. "Import All" or select/deselect      │
│  7. Each imported note gets full pipeline│
└─────────────────────────────────────────┘
```

---

## 6. Model Management

### 6.1 Model Inventory (Updated for Gemma 4)

| Model | File | Size (Q4) | Purpose | Required |
|-------|------|-----------|---------|----------|
| Gemma 4 E2B | gemma-4-e2b-it.task | ~1.6GB | Unified analysis: native **audio ≤30s**, else **text**; reports, chat | Yes |
| Gemma 4 E4B | gemma-4-e4b-it.task | ~3.2GB | Enhanced quality (flagship phones) | Optional |
| **Whisper.cpp** (base **Q8_0**) | e.g. `ggml-base-q8_0.bin` (JNI) | **~78MB** download; **~190MB** RAM at inference | **Mandatory STT** for audio **>30s** (≤10 min), **meeting** 5-min chunks, **live** partials (30s / 5s stream); 99 languages; offline | **Yes** (with Gemma; download in same first-run / WiFi flow) |
| EmbeddingGemma | embedding-gemma.bin | ~600MB | Semantic search vectors | Optional (after 1st search) |
| MiniLM | minilm-l6-v2.onnx | ~80MB | Fallback embeddings (lighter) | Optional |
| ML Kit OCR | (system download) | ~10MB | Photo text extraction | Optional (after 1st photo) |

### 6.2 Download Strategy

```
Day 1 (First launch):
├── Check device RAM → select E2B or E4B
├── Start download: **Gemma 4 E2B (~1.6GB) + Whisper.cpp base Q8_0 (~78MB) ≈ ~1.7GB core** on WiFi (same installer flow; **sequential** load at runtime—not concurrent inference)
├── App functional during download (basic capture + raw text)
├── Show download progress with "Almost ready..." UX
└── When done: full AI enabled (Gemma + Whisper for long / meeting STT)

After first search:
├── Download EmbeddingGemma (~600MB) or MiniLM (~80MB)
└── Semantic search enabled

Optional (user choice):
└── Gemma 4 E4B (~3.2GB) for "Quality+" mode on flagship phones
```

### 6.3 Download UX — "Downloading the Brain"

This is a CRITICAL first impression moment. We turn a **~1.7GB+** on-device **Gemma + Whisper** download into a positive, privacy-affirming experience (total footprint grows with optional E4B/embeddings; see SOURCE-OF-TRUTH.md).

**First Launch Flow:**

```
┌──────────────────────────────────────────┐
│                                          │
│        🧠                                │
│     Memory AI                            │
│                                          │
│   Downloading your AI brain...           │
│   ████████████░░░░░░░░  62%              │
│                                          │
│   We're installing AI directly on        │
│   YOUR phone. Once downloaded:           │
│                                          │
│   ✓ Everything processes on your device  │
│   ✓ No data ever leaves your phone       │
│   ✓ Works completely offline             │
│   ✓ Your memories are 100% private       │
│                                          │
│   This is a one-time download.           │
│   WiFi recommended (~1.7 GB+ Gemma+Whisper)         │
│                                          │
│   ┌──────────────────────────────────┐  │
│   │  Start using now (basic mode)    │  │
│   │  AI features unlock when ready   │  │
│   └──────────────────────────────────┘  │
│                                          │
└──────────────────────────────────────────┘
```

**Privacy messaging is KEY:** The user must understand that this download is GOOD for them. We're putting AI ON their phone so their data NEVER needs to go to a server.

**During download:**
- App is fully functional for basic capture (voice + text → raw text saved)
- Memories are saved with `processing_status = "pending_ai"`
- Feed shows memories with subtle "AI pending" badge
- User can use the app normally

**When download completes:**
```
┌──────────────────────────────────────────┐
│                                          │
│   🧠 ✓  AI brain ready!                 │
│                                          │
│   Your phone now has its own AI.         │
│   Processing your pending memories...    │
│                                          │
│   ████████████████████  5/5 done ✓       │
│                                          │
│   All your memories have been analyzed   │
│   with full AI intelligence.             │
│                                          │
│   ┌──────────────────────────────────┐  │
│   │        See your memories →        │  │
│   └──────────────────────────────────┘  │
│                                          │
└──────────────────────────────────────────┘
```

**Pending queue processing:**
When the AI model finishes downloading, a `PendingMemoriesWorker` runs automatically:
1. Query all memories where `processing_status = "pending_ai"`
2. Process each one through the full Gemma 4 pipeline
3. Update cards in the feed as each one completes
4. Push notification when all pending memories are processed

```kotlin
class PendingMemoriesWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val pendingMemories = memoryDao.getByProcessingStatus("pending_ai")
        for ((index, memory) in pendingMemories.withIndex()) {
            setProgress(workDataOf("progress" to index, "total" to pendingMemories.size))
            processingPipeline.enqueue(memory.id)
        }
        return Result.success()
    }
}
```

### 6.4 Storage

```
/data/data/com.memoryai/no_backup/models/
├── gemma-4-e2b-it.task       (1.6GB, downloaded on first use)
├── ggml-base-q8_0.bin        (~78MB, Whisper.cpp STT; long audio + meetings)
├── gemma-4-e4b-it.task       (3.2GB, optional for flagship)
├── embedding-gemma.bin        (600MB, after first search)
└── minilm-l6-v2.onnx         (80MB, fallback embeddings)
```

---

## 7. Processing Notifications Strategy

### 7.1 When to Notify

| Event | Notification | Priority |
|-------|-------------|----------|
| Memory analyzed successfully | "Memory ready: [category] — [summary]" | Default |
| Memory has actions detected | "Found tasks: [action1], [action2]. Open?" | Default |
| Memory has upcoming date | "Reminder set for [date]: [text]" | Default |
| Memory chain discovered | "Connection found: [brief insight]" | Low (batch every 6h) |
| Conflict detected | "Update detected: [old] → [new]. Review?" | High |
| Meeting summary ready | "Meeting summary ready — [N] action items" | High |
| Import processing complete | "Imported [N] notes. Review?" | Default |
| Weekly digest ready | "Your week in review is ready" | Default |
| AI model downloaded | "AI brain ready! Full features unlocked" | One-time |

### 7.2 Notification Actions

Every notification has 2-3 actionable buttons:

```
[Memory analyzed]
├── "Open" → go to memory detail
├── "Mark Done ✓" → (if has action) mark first action as complete
└── (optional) "Later" → dismiss

[Chain discovered]
├── "See connections" → go to chain view
└── "Dismiss"

[Conflict detected]
├── "Review" → go to conflict view
├── "Accept update" → mark old as superseded
└── "Keep both"

[Meeting summary]
├── "Open summary" → go to meeting detail
├── "Share" → share meeting notes
└── "Dismiss"
```

---

## 8. Quality Mode vs Fast Mode (Updated)

### Quality Mode (Default — uses Gemma 4)
- Audio: **≤30s:** native Gemma 4 audio → transcription + analysis in one pass. **>30s (up to 10 min):** **Whisper.cpp** → **text** → Gemma 4 analysis (two-pass: STT then LLM)
- Text: Gemma 4 function calling → full structured analysis
- Meeting: Chunks + streaming partials via **Whisper.cpp**; Gemma 4 E4B on **text** for speaker structure, summary, actions (not raw 5-min audio to Gemma)
- Reports: LLM-generated with insights and patterns
- Processing: 5-20 seconds per memory (background)
- Best: accurate, multilingual, context-aware

### Fast Mode (Optional)
- Audio: **Whisper.cpp** → basic transcript text only (no Gemma 4 enrichment)
- Text: Gemma 4 with lighter prompt (category + basic entities only)
- Meeting: Not available in fast mode (meetings require Quality)
- Reports: SQL-based (counts + lists from database queries, no AI summary)
- Processing: 2-5 seconds per memory (background)
- Good: quick, lighter battery, less accurate, no deep meaning analysis

### Setting
```kotlin
enum class ProcessingMode {
    QUALITY,  // Gemma 4 full analysis (default)
    FAST      // Light processing, no LLM
}
```

---

## 9. Fallback Chain (Resilience)

```
Audio transcription / path to Gemma:
  Short (≤30s): Gemma 4 native audio → (if fails) **Whisper.cpp** → text → Gemma on text
  Long (>30s): **Whisper.cpp** → text → Gemma (never raw long audio to Gemma)
  Ultimate fallback: Save audio only (retry later)

Text understanding:
  Gemma 4 E4B → Gemma 4 E2B → Cloud API (if online) → Basic save (no enrichment)

Function calling failure:
  Retry with same prompt (1x) → Retry with simpler prompt → Parse as free text → Basic save

Meeting mode:
  STT per chunk → Gemma 4 E4B on transcript → Gemma 4 E2B on transcript (lighter diarization) → Save as long voice note + text

Embeddings:
  EmbeddingGemma → MiniLM → Skip (no semantic search for this memory)

GOLDEN RULE: The memory is ALWAYS saved. AI enrichment may fail, but the raw text/audio NEVER gets lost.
```

---

## 10. Processing Time Budget

| Task | Quality Mode (Gemma 4) | Fast Mode |
|------|----------------------|-----------|
| Instant save + preview | < 1s | < 1s |
| Unified analysis (30s audio, E2B) | ~8-15s | N/A |
| Unified analysis (30s audio, E4B) | ~15-25s | N/A |
| Text-only analysis (E2B) | ~3-8s | ~2-3s (ML Kit) |
| Embedding generation | ~1-2s | ~0.5s |
| Chain detection | ~2-5s | ~1s |
| Meeting (30 min, E4B) | ~60-120s | N/A |
| Report generation (50 memories) | ~10-20s | ~2s (template) |
| Bulk import (10 notes) | ~15-30s | ~5s |
| **Typical memory total** | **~15-25s** | **~5-8s** |

User waits for ZERO seconds. Everything runs in background.

---

## 11. Location Tagging

### How It Works

Every memory capture automatically records the GPS location (if permission granted).

```kotlin
// At capture time:
val location = fusedLocationClient.lastLocation.await()
memory.latitude = location?.latitude
memory.longitude = location?.longitude
memory.locationAccuracy = location?.accuracy

// Later, for display:
val geocoder = Geocoder(context, Locale.getDefault())
val address = geocoder.getFromLocation(lat, lng, 1)?.firstOrNull()
memory.locationName = address?.thoroughfare ?: address?.locality ?: "Unknown location"
```

### In the AI Prompt Context

Location is provided to the AI as additional context:
```
Context — current date: {date}
Location where this was captured: {location_name_or_coordinates}
```

This enables queries like:
- "Where was I when I talked about that wine?" → "At Rua Augusta, São Paulo"
- "What did I save at the office this week?" → filters by office location
- "Show me memories from that restaurant" → geo-filtered search

### Privacy

- Location is ONLY stored locally on device
- User can disable location tracking in Settings
- Location data included in exports (user's choice)
- Pro cloud sync: location encrypted at rest

---

## 12. Answers to All Remaining Questions

### Q: Can Gemma 4 E2B really replace Whisper for transcription?
**A:** **Partially.** Gemma 4 native audio **only accepts up to ~30 seconds per prompt** (25 tokens/sec, 750 audio tokens). For **typical quick voice captures (≤30s)**, Gemma can transcribe + analyze in one call—**Whisper.cpp** is not required on that path. For **longer recordings and meeting chunks**, **Whisper.cpp (base Q8_0)** is the **mandatory** on-device **transcription** engine; Gemma then analyzes **text** for meaning. Whisper is not a replacement for Gemma’s **understanding** layer.

### Q: Is function calling really more reliable than prompting for JSON?
**A:** Yes. Function calling provides a schema contract. The model outputs data that conforms to the defined schema instead of generating free-form text that might be invalid JSON. Google's blog explicitly mentions "structured JSON output" as a native capability. Edge cases still exist, so we keep a validation + retry layer.

### Q: What about speaker diarization quality on E2B?
**A:** Meeting analysis runs on **transcript text** (after STT), not on raw long audio. E4B produces richer speaker structure and summaries than E2B; E2B may simplify or merge speakers. If E4B is not available, meetings are still processed as transcript + summary, with weaker per-speaker separation.

### Q: Can we handle a 1-hour meeting audio on-device?
**A:** **Not as one native-audio Gemma prompt** — chunks exceed 30s. Strategy: **chunk audio** (e.g. 5 minutes), **transcribe each chunk** with **Whisper.cpp**, pass **text** to Gemma for each chunk + a final **summary pass** over the merged transcript. **128K context** applies to **text** (merged transcript), not to shipping hour-long audio as a single Gemma audio input.

### Q: How does bulk import work with ChatGPT exports?
**A:** User copies text from ChatGPT (or any app), pastes into the Import screen. Gemma 4 separates the text into individual notes using prompt 4.7. Each note is then processed through the standard pipeline. The AI detects the source format automatically.

### Q: What if the user doesn't want processing notifications?
**A:** All notification types are individually toggleable in Settings. Defaults: memory analysis = ON, chains = ON (batched), conflicts = ON, weekly digest = ON. User can disable any or all.

### Q: ~1.7GB+ (Gemma + Whisper) model download — isn't that too big for first launch?
**A:** It's a one-time download bundle (**~2.7GB** total is realistic once optional pieces are counted—see SOURCE-OF-TRUTH.md). We show a friendly progress screen and the app works WITHOUT the models (basic capture + raw text). Models download on WiFi in the background. After download, the user gets full AI forever without internet. Most modern apps (games, social media) download more data than this. The value proposition ("full AI on your phone, offline, forever") justifies the download.

---

*This is the definitive AI reference for Memory AI. Every prompt, every input, every output, every scenario is defined here. When implementing, reference this document for the exact prompts and schemas to use.*
