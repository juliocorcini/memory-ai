# Memory AI — Product Specification v5

> Capture everything. Organize nothing. Find anything.

**Version:** 5.0 (Gemma 4 + New Features)
**Date:** 2026-04-25

---

## 1. Product Overview

Memory AI is a voice-first personal memory app for Android. Users capture thoughts by speaking, and the AI organizes, enriches, and retrieves memories intelligently. The app understands the **meaning** behind each memory — not just the text, but the intent, the people involved, the dates, the actions required, and the next steps.

### 1.1 Core Promise

One tap → speak freely → AI handles the rest. The user never organizes, categorizes, or files anything. When they need to find something, they search naturally and the app delivers.

### 1.2 Core Principles

1. **Speed above all.** Capture must complete in under 3 seconds for a short thought.
2. **Zero friction.** No setup, no folders, no categories to choose. Speak and go.
3. **Intelligence, not complexity.** The AI works silently in the background. The user sees results, not process.
4. **Meaning, not just text.** Every memory is analyzed for intent, actions, people, dates, and next steps.
5. **Offline-first.** 100% functional without internet. Cloud enhances but never gates.
6. **Privacy by architecture.** Data stays on device by default. User controls what (if anything) goes to cloud.
7. **Low cost by design.** On-device AI for everything possible. Cloud only when quality requires it.

### 1.3 Target Platforms

- **Phase 1:** Native Android (Kotlin + Jetpack Compose)
- **Phase 2:** PWA (web) for desktop access
- **Deferred:** iOS (if traction warrants)

---

## 2. Feature Catalog — 24 Features

### Legend

- **Priority:** P0 = must ship in MVP, P1 = ship within 2 months of MVP, P2 = ship within 6 months
- **Cost:** Per-user monthly infrastructure cost at the Free and Pro tiers
- **AI Dependency:** What AI processing this feature needs

---

### F01: One-Tap Voice Capture

**Priority:** P0
**Cost:** $0 (100% on-device)

**What it does:**
User taps a home screen shortcut or widget → phone immediately starts listening → user speaks → audio is transcribed → memory is saved → screen auto-closes. Total time for a short thought: 2-3 seconds.

**User story:**
"As a user, I want to save a thought by tapping once and speaking, so that I never lose an idea because the app was too slow."

**Detailed behavior:**

1. User taps the home screen shortcut (Android App Shortcut or widget)
2. App launches directly into recording mode — no splash screen, no home screen
3. Large animated waveform shows the app is listening
4. Recording starts immediately (no "tap to start" button)
5. For recordings that need live partial text (**>30s** or meeting): **Whisper.cpp** streaming (**30s** window, **5s** stride) updates the preview; short **≤30s** captures may show waveform until Gemma processes (see AI-PIPELINE.md)
6. When user pauses for 2 seconds (configurable: 1.5s–3s), recording auto-stops
7. Or user taps the "Done" button to stop immediately
8. Brief "Processing..." indicator (< 1 second)
9. Toast notification: "Memory saved ✓" with subtle haptic feedback
10. Screen auto-closes, returning to whatever the user was doing before

**Technical approach:**
- Android App Shortcut pointing to `CaptureActivity` (launched with `FLAG_ACTIVITY_NEW_TASK`)
- `MediaRecorder` or `AudioRecord` for audio capture (save as .m4a for size efficiency)
- **Whisper.cpp** (base **Q8_0**) via JNI for all **>30s** and **meeting** transcription (including **live** partials via **sliding window**)
- After recording stops: queue a `WorkManager` job for Gemma 4 analysis in background
- **Three-tier audio (Gemma 4 limit: 30s max native audio per prompt, 25 tokens/sec, 750 audio tokens):**
  - **Short recordings (≤30s — most captures):** Gemma 4 **native audio** → single-pass transcription + understanding (see AI-PIPELINE.md)
  - **Longer recordings (30s–10min product cap):** **Whisper.cpp** **transcribes to text first** → Gemma 4 analyzes **text** for meaning (no raw long audio to Gemma)
  - **Meeting mode (5-min chunks):** **Whisper.cpp** per chunk + streaming partials → Gemma 4 on **text** (see F21, AI-PIPELINE §5.2)
- Result saved to Room database
- Subsequent AI processing (categorization, entity extraction, meaning analysis) runs as chained WorkManager jobs

**Edge cases:**
- No microphone permission → show permission dialog with explanation, remember denial count
- Very short recording (< 0.5s) → discard with "Too short" message
- Very long recording (> 10 minutes) → auto-stop with "Memory saved" (suggest Meeting Mode for longer recordings)
- On-device **STT** (Whisper.cpp) fails → save audio anyway, mark for retry, show "Transcription pending"
- Phone is on Do Not Disturb → capture should still work (no audio output needed)

**Acceptance criteria:**
- [ ] Home screen shortcut launches recording in < 500ms
- [ ] Real-time transcription visible while speaking
- [ ] Auto-stop after configurable silence (default 2s)
- [ ] Memory saved to DB with text + audio file path
- [ ] WorkManager job queued for Gemma 4 background analysis (native audio if ≤30s, else text after STT)
- [ ] Auto-close after save (< 1s)
- [ ] Works in airplane mode
- [ ] Haptic confirmation on save

---

### F02: Text Input

**Priority:** P0
**Cost:** $0 (100% on-device)

**What it does:**
Quick text entry for situations where voice is not possible (library, meeting, late night). Same AI processing pipeline as voice capture.

**User story:**
"As a user, I want to type a memory when I can't speak, so that I can capture thoughts in any context."

**Detailed behavior:**

1. From the app's home screen, user taps the text input bar at the bottom
2. Keyboard opens immediately, cursor in text field
3. User types their thought
4. Taps "Save" button (or Enter on keyboard)
5. Memory saved with same AI processing as voice

**Technical approach:**
- Simple `TextField` composable at bottom of MemoryCanvas
- On save: insert into Room, queue same AI processing pipeline (skip transcription step)
- Support multi-line input (auto-expand)

**Edge cases:**
- Empty text → disable Save button
- Very long text (> 5000 chars) → accept but warn "This is a long memory. Consider splitting."

**Acceptance criteria:**
- [ ] Text field accessible from home screen with one tap
- [ ] Keyboard opens immediately
- [ ] Save triggers full AI processing pipeline (categorization, entities, meaning)
- [ ] Memory appears in feed immediately

---

### F03: Intelligent Stream Splitting

**Priority:** P0 — THIS IS THE PRIMARY DIFFERENTIATOR
**Cost:** $0 on-device (Gemma 4 E2B), ~$0.001/split cloud

**What it does:**
When a user speaks a stream of consciousness containing multiple topics, the AI automatically splits it into separate, independently useful memories, each correctly categorized and enriched.

**User story:**
"As a user, I want to ramble about multiple things in one recording and have the app organize each topic separately, so I don't have to make multiple recordings."

**Example:**
User says: "OK so I need to buy milk... Oh and call the dentist tomorrow... My sister's birthday is next week, she likes that perfume from Natura... And remind me about the car inspection in July."

App creates 4 separate memories:
1. **Shopping**: "Buy milk" → Category: Shopping, Status: Pending
2. **Task + Date**: "Call the dentist" → Category: Task, Due: Tomorrow, Action: Call
3. **Person + Event**: "Sister's birthday next week, likes Natura perfume" → Category: Person/Event, Person: Sister, Date: [calculated], Tags: birthday, gift-idea
4. **Task + Date**: "Car inspection in July" → Category: Task, Due: July 2026, Reminder: Late June

**Detailed behavior:**

1. After transcription completes, the full text is sent to the Stream Splitter
2. The splitter analyzes the text for topic boundaries using:
   - **Discourse markers:** "oh and", "also", "by the way", "another thing", "remind me"
   - **Topic shifts:** change in subject matter (people, actions, categories)
   - **Temporal shifts:** different time references
   - **Punctuation and pauses:** longer pauses in speech indicate topic changes
3. Each segment becomes an independent memory with its own:
   - Text content
   - Category
   - Entities (people, dates, amounts)
   - Action items (if any)
   - Due dates (if any)
4. All child memories link back to the parent capture session
5. User sees a confirmation: "I created 4 memories from your recording" with a quick review card
6. User can tap to review/edit/merge any split

**Technical approach (AI-first — see AI-PIPELINE.md v5):**

Stream splitting is handled by the on-device LLM (Gemma 4 E2B) as part of the unified AI analysis. The LLM receives the full transcribed text and returns a JSON response with multiple segments if it detects multiple topics. This approach is:
- **Language-agnostic:** Works in any language without language-specific patterns
- **Context-aware:** Understands semantic topic changes, not just keyword boundaries
- **One-pass:** Splitting + categorization + entity extraction happen in a single LLM call

Additionally, pause/silence boundaries in the audio (e.g. pauses > 1.5 seconds) provide a secondary signal for topic boundaries, which the LLM can use as context.

**NO regex is used for splitting.** The LLM naturally understands discourse markers in any language.

**Quality vs Fast mode:**
- Quality (default): Gemma 4 E2B analyzes and splits with high accuracy
- Fast: Audio pause-based splitting only (no LLM), less accurate

**Edge cases:**
- Single-topic recording → don't split (keep as one memory)
- Ambiguous boundary → err on the side of NOT splitting (user can split manually)
- Very short segments (< 3 words) → merge with adjacent segment
- User explicitly says "that's all one thing" → override split

**Acceptance criteria:**
- [ ] Multi-topic recordings split into separate memories
- [ ] Each split memory has independent categorization and entities
- [ ] Parent-child relationship preserved (can see "split from session X")
- [ ] User review card shows all splits with edit/merge option
- [ ] Single-topic recordings remain as one memory
- [ ] Works on-device without internet

---

### F04: Smart Auto-Categorization

**Priority:** P0
**Cost:** $0 on-device

**What it does:**
Every memory is automatically classified into one of 10 categories. The user never chooses a category — the AI decides.

**Categories:**

| Category | Icon | Description | Examples |
|----------|------|-------------|---------|
| Task | ☐ | Something to do | "Call the dentist", "Fix the leak" |
| Idea | 💡 | Creative thought, business idea, project | "App for pet tracking", "Garden redesign" |
| Person | 👤 | Information about someone | "Ana likes blue", "João's new number" |
| Event | 📅 | Something happening at a date/time | "Meeting Friday 3pm", "Wedding in March" |
| Health | ❤️ | Medical, symptoms, medication, wellness | "Took blood pressure pill", "Headache after lunch" |
| Financial | 💰 | Money, prices, quotes, payments | "Plumber quoted R$2,500", "Pay invoice by Friday" |
| Shopping | 🛒 | Things to buy | "Need milk and eggs", "Buy gift for mom" |
| Location | 📍 | Places, addresses, directions | "Parked on level 3", "Dentist: Rua Augusta 456" |
| Learning | 📚 | Study notes, recommendations, insights | "Book: Atomic Habits", "Professor said exam covers ch.5" |
| General | 📝 | Anything that doesn't fit above | "Random thought", "Dreams" |

**Technical approach (AI-first — see AI-PIPELINE.md v5):**

Categorization is handled by the on-device LLM (Gemma 4 E2B) as part of the unified AI analysis. The LLM categorizes each memory as part of its structured JSON response. This approach is:
- **Language-agnostic:** "comprar leite" and "buy milk" both categorize as Shopping
- **Context-aware:** "I need batteries" → Shopping (not Task), because the LLM understands purchase intent
- **No keyword lists to maintain:** The LLM inherently understands category semantics

**NO regex or keyword matching is used for categorization.** The LLM handles ALL categorization.

**Fast mode fallback:** Gemma 4 E2B (lighter prompt) for when full analysis is not available.

**Edge cases:**
- Memory fits multiple categories (e.g., "Buy medicine for mom" → Shopping + Health + Person)
  → Use PRIMARY category (highest confidence) but store secondary category
- Confidence < 0.4 for all categories → default to "General"
- User corrects a category → store correction as training signal for future improvements

**Acceptance criteria:**
- [ ] Every memory gets a category automatically on save
- [ ] No user action required for categorization
- [ ] Category displayed as icon + label on memory card
- [ ] Categories are filterable in search/feed
- [ ] Accuracy > 80% on test set of 200 varied memories

---

### F05: Full-Text Search

**Priority:** P0
**Cost:** $0 (100% on-device, SQLite FTS5)

**What it does:**
Instant keyword search across all memories. Type a word, see every memory containing it — instantly.

**Detailed behavior:**

1. User taps search icon (magnifying glass) in the app bar
2. Search field opens with keyboard
3. As user types, results appear in real-time (debounced 200ms)
4. Results show memory card previews with matched terms highlighted
5. Results sorted by relevance (match quality) then by date (newest first)
6. Filters available: category, date range, person, has-action

**Technical approach:**
- SQLite FTS5 virtual table mirroring the `memories` table
- FTS5 tokenizer configured for multi-language support
- Rank by BM25 (built into FTS5)
- Highlight matched terms using FTS5 `highlight()` function

**Acceptance criteria:**
- [ ] Search results appear within 200ms of typing
- [ ] Matched terms highlighted in results
- [ ] Filters for category, date range, person
- [ ] Empty query shows recent memories
- [ ] Works with partial words (prefix matching)

---

### F06: Export & Backup

**Priority:** P0
**Cost:** $0

**What it does:**
Users can export all their data at any time in standard formats. Automatic local backups. Data ownership is absolute.

**Formats:**
- **JSON:** Complete structured export (memories + entities + relationships)
- **Markdown:** Human-readable export (one .md file per day or per category)
- **CSV:** Spreadsheet-compatible (for people who want to analyze their memories)

**Backup strategy:**
- Automatic daily backup to device storage (compressed SQLite copy)
- User can trigger manual backup to chosen location
- Backup includes: database, audio files, photos
- Backup size estimation shown before export

**Acceptance criteria:**
- [ ] Export to JSON, Markdown, and CSV
- [ ] Include all memories with metadata
- [ ] Auto-backup runs daily via WorkManager
- [ ] User can choose backup location
- [ ] Backup size estimation before export

---

### F07: Meaning Engine — THE CORE DIFFERENTIATOR

**Priority:** P0
**Cost:** $0 on-device (Gemma 4 E2B), ~$0.002/memory cloud

**What it does:**
This is what makes Memory AI fundamentally different from every other note app. The Meaning Engine analyzes each memory not just for WHAT was said, but for what it MEANS — the intent, the implications, the next steps, what can be done about it.

**Philosophy:**
A note is not just text. "The plumber quoted R$2,500 for the kitchen" is not just a string of words — it means:
- There's a **financial decision** pending
- You need to **decide** whether to hire this plumber
- You might want to **compare** with other quotes
- There's a **person** (the plumber) to potentially follow up with
- There's a **place** (kitchen) where work would happen
- The natural **next step** is either "confirm" or "get more quotes"

The Meaning Engine extracts all of this automatically.

**What it extracts from each memory:**

| Dimension | What it detects | Example |
|-----------|----------------|---------|
| **Intent** | What does the user want to happen? | Save info, do something, remember for later, decide |
| **Actions** | Are there concrete next steps? | "Call", "Buy", "Send", "Decide", "Research" |
| **Action status** | What's the state of each action? | Pending, In Progress, Done, Waiting on Someone |
| **Urgency** | How time-sensitive is this? | High (today/tomorrow), Medium (this week), Low (someday), None |
| **Decision needed** | Is there a choice to make? | Yes/No + what the options seem to be |
| **People involved** | Who needs to do what? | User's action, waiting on someone, shared responsibility |
| **Sentiment** | Emotional tone of the memory | Positive, Negative, Neutral, Anxious, Excited |
| **Follow-up suggestion** | What could the app do to help? | "Set a reminder?", "Want to compare with previous quotes?", "Add to shopping list?" |

**How it works (AI-first — see AI-PIPELINE.md v5):**

The Meaning Engine is powered by the on-device LLM (Gemma 4 E2B) as part of the unified AI analysis. The LLM receives the full text and returns structured JSON including intent, actions, urgency, sentiment, and follow-up suggestions — all in one pass.

**Example:** Input: "The plumber quoted R$2,500 for the kitchen, he can start next month"

The LLM returns:
```json
{
  "intent": "decide",
  "urgency": "medium",
  "sentiment": "neutral",
  "actions": [
    {"text": "Decide on plumber quote", "verb": "decide", "status": "pending"},
    {"text": "Schedule kitchen renovation start date", "verb": "schedule", "status": "pending"}
  ],
  "entities": {
    "people": [{"name": "plumber", "relationship": "service_provider"}],
    "amounts": [{"value": "2500", "currency": "BRL"}],
    "places": ["kitchen"]
  },
  "dates": [{"original_text": "next month", "resolved_date": "2026-06-01", "is_all_day": true}],
  "follow_up_suggestions": [
    "Set a reminder to decide on the plumber?",
    "Compare with other quotes you've saved?"
  ]
}
```

**NO regex patterns or keyword matching is used for meaning analysis.** The LLM naturally understands intent, urgency, and actions in any language. "Preciso ligar pro dentista amanhã" and "I need to call the dentist tomorrow" are both understood identically.

**Why AI beats rules here:** The Meaning Engine requires understanding CONTEXT and NUANCE. "He can start next month" implies a scheduling decision — no regex pattern can reliably detect this across languages. The LLM understands naturally.

**Quality vs Fast:** In Quality mode, the LLM provides deep meaning analysis. In Fast mode, meaning analysis is skipped (memory is saved with category and basic entities only).

**Edge cases:**
- Pure information with no action ("The sky is blue") → Intent: INFO_STORAGE, no actions
- Ambiguous intent → don't over-extract, keep it simple
- Emotional content ("I'm feeling anxious") → Intent: EMOTIONAL_LOG, sensitive handling

**Acceptance criteria:**
- [ ] Every memory analyzed for intent, actions, urgency
- [ ] Detected actions appear as actionable items on the memory card
- [ ] Urgency indicator visible (color-coded: red/yellow/green/gray)
- [ ] Follow-up suggestions appear as tappable options
- [ ] On-device LLM engine works without internet
- [ ] Action items can be marked as Done

---

### F08: Time Intelligence & Internal Calendar

**Priority:** P0 — USER'S TOP REQUESTED FEATURE
**Cost:** $0 on-device

**What it does:**
Detects dates, times, and temporal references in memories. Creates entries in an internal timeline/calendar. Shows upcoming events and deadlines. The user says "meeting next Friday at 3pm" and it appears on the internal calendar for that date.

**Critical distinction:** This is NOT a connection to Google Calendar or any external calendar. It's a built-in timeline view that shows time-sensitive memories organized by date.

**Date/time patterns detected:**

| Input | Parsed as |
|-------|-----------|
| "tomorrow" / "amanhã" | Today + 1 day |
| "next Friday" / "sexta que vem" | Next occurrence of Friday |
| "in July" / "em julho" | July 1 (approximate) |
| "at 3pm" / "às 15h" | Specific time |
| "next week" / "semana que vem" | Monday of next week |
| "end of the month" | Last day of current month |
| "in 2 weeks" | Today + 14 days |
| "March 15" / "15 de março" | Specific date |
| "the 5th" / "dia 5" | Next occurrence of the 5th |
| "tonight" / "hoje à noite" | Today at 20:00 |
| "this weekend" / "neste fim de semana" | Saturday |

**Internal calendar views:**

1. **Today View** (shown on home screen):
   - "Today" section showing memories with today's date
   - "Upcoming" section showing next 7 days
   - "Overdue" section showing past-due actionable items

2. **Calendar View** (dedicated screen):
   - Month view with dots on days that have memories
   - Tap a day → see all memories for that day
   - Swipe to navigate months
   - Color-coded dots by category

3. **Timeline View**:
   - Chronological list of all time-tagged memories
   - Grouped by: Today, This Week, This Month, Later
   - Shows countdown: "in 3 days", "in 2 weeks"

**Technical approach (AI-first — see AI-PIPELINE.md v5):**

Date/time detection is handled by the on-device LLM (Gemma 4 E2B) as part of the unified AI analysis. The current date is provided in the prompt context, and the LLM resolves ALL relative dates to absolute dates in its JSON response. This approach:
- **Handles any language:** "amanhã", "tomorrow", "mañana" all resolve correctly
- **Handles informal expressions:** "end of the month", "after the holidays", "when school starts"
- **Handles ambiguity intelligently:** "Friday" → next Friday if today is Saturday
- **No regex date patterns needed**

Resolved dates are stored as Unix timestamps in `timeline_events` table.
Calendar UI: `Kizitonwose/Calendar` library for month view, LazyColumn for timeline.

**Edge cases:**
- Ambiguous date: "Friday" could be this Friday or next → default to NEXT occurrence if today is after Thursday
- No year specified: "March 15" → if March 15 has passed this year, assume next year
- Multiple dates in one memory → create multiple timeline entries, all linked to same memory
- Date without specific time → show as all-day event

**Acceptance criteria:**
- [ ] Dates in English and Portuguese detected accurately
- [ ] Relative dates resolved to absolute dates
- [ ] Internal calendar view shows events by date
- [ ] Today view shows today's items + upcoming + overdue
- [ ] Timeline view with grouped events
- [ ] Tap calendar day → see associated memories
- [ ] No external calendar integration needed

---

### F09: Entity Extraction

**Priority:** P1
**Cost:** $0 on-device

**What it does:**
Automatically identifies and tags people, places, monetary amounts, products, and organizations mentioned in memories.

**Entity types:**

| Type | Examples | Storage |
|------|---------|---------|
| Person | "Ana", "my sister", "Dr. Silva", "João" | `entities` table + `people` table |
| Place | "Rua Augusta 456", "Olive Garden", "the office" | `entities` table |
| Amount | "R$2,500", "$25", "150 kg", "3 units" | `entities` table |
| Date | "tomorrow", "July 15", "next week" | `entities` table + `timeline_events` |
| Product | "Natura perfume", "iPhone 15", "Atomic Habits" | `entities` table |
| Organization | "Acme Corp", "Hospital São Paulo" | `entities` table |

**Technical approach (AI-first — see AI-PIPELINE.md v5):**

Entity extraction is handled by the on-device LLM (Gemma 4 E2B) as part of the unified AI analysis. The LLM extracts ALL entity types in its JSON response. This approach:
- **Language-agnostic:** Handles names, amounts, and addresses in any language/format
- **Context-aware:** "my sister" → Person with relationship "sister"
- **Relationship-aware:** Known people (provided in prompt context) are matched by the LLM
- **No regex for entity patterns.** The LLM naturally understands what constitutes a person name, a monetary amount, or a phone number in any locale.

**Person resolution:** Known people names are included in the LLM prompt context. The LLM matches mentions to known people and identifies new people. After LLM extraction, `StoreAnalysisResultsWorker` links person entities to the `people` table using exact name match → alias match → fuzzy match (Levenshtein). New people are auto-created.

**Fast mode:** Gemma 4 E2B with a lighter, entity-focused prompt. If LLM is completely unavailable, **ML Kit Entity Extraction** (Google) provides basic entity types (dates, phone numbers, addresses) as a last-resort fallback.

**Acceptance criteria:**
- [ ] People, places, and amounts extracted automatically
- [ ] Extracted entities visible as tags on memory cards
- [ ] Tap an entity → see all memories mentioning it
- [ ] Person entities linked to People Hub
- [ ] Works on-device without internet

---

### F10: Semantic Search

**Priority:** P1
**Cost:** $0 on-device (EmbeddingGemma or MiniLM fallback), ~$0.0001/query cloud

**What it does:**
Find memories by meaning, not just keywords. "What did I say about the dentist?" finds memories about dental appointments even if they don't contain the word "dentist."

**How it differs from Full-Text Search (F05):**
- FTS: "dentist" → finds memories containing "dentist"
- Semantic: "dental appointment" → finds memories about dentist, teeth, oral health, Dr. Silva (the dentist)

**Technical approach (on-device):**
- **EmbeddingGemma** (primary): 768-dimensional embeddings, ~600MB, best multilingual quality
- **MiniLM-L6-v2** (lighter fallback): 384-dimensional embeddings, ~80MB, good English quality
- Both run via LiteRT-LM on-device
- Inference: ~50-100ms per text on mid-range device
- Embeddings generated in background via WorkManager after memory is saved
- Stored as BLOB in Room database
- Search: compute query embedding → cosine similarity against all memory embeddings
- For < 50K memories: linear scan is fast enough (< 200ms)
- For > 50K: implement approximate nearest neighbors or batch by time window

**Hybrid search (best results):**
1. Run FTS5 keyword search → get top 50 results
2. Run semantic search → get top 50 results
3. Reciprocal Rank Fusion to merge both lists
4. Return top 20 combined results

**Acceptance criteria:**
- [ ] "What about the dentist?" finds memories mentioning dental/teeth/Dr. Silva
- [ ] Results ranked by relevance
- [ ] Hybrid search combines keyword + semantic
- [ ] Embedding generation happens in background (doesn't block UI)
- [ ] Works offline

---

### F11: Memory Chains

**Priority:** P1
**Cost:** $0 on-device

**What it does:**
The AI automatically discovers connections between memories over time. "Sister likes blue" + "Sister's birthday next week" → linked chain with insight: "Ana's birthday is coming up and she likes blue."

**How connections are found:**

1. **Entity overlap:** Two memories mentioning the same person/place/topic
2. **Embedding similarity:** Memories with cosine similarity > 0.75
3. **Temporal proximity:** Memories about the same topic saved within a time window
4. **Action-topic match:** A task memory matches an information memory (e.g., "buy gift" + "Ana likes perfume")

**Behavior:**
- Chain detection runs as a periodic background job (WorkManager, every 6 hours)
- New memory triggers a targeted check against recent memories
- Detected chains stored in `memory_chains` table
- On the memory card: "Related (3)" indicator
- Tap → see the chain of related memories
- AI can generate an insight: "You've mentioned headaches 3 times this week, all after lunch"

**Acceptance criteria:**
- [ ] Related memories automatically linked
- [ ] "Related" indicator on memory cards
- [ ] Chain view shows connected memories
- [ ] Pattern detection for recurring themes
- [ ] Background processing, doesn't impact UX

---

### F12: Conversational Assistant

**Priority:** P1
**Cost:** $0 on-device (basic), ~$0.01-0.05/conversation cloud

**What it does:**
Chat with your memories. Ask questions in natural language and get synthesized answers based on what you've saved.

**Example conversations:**

```
User: "What did I say about the plumber?"
AI: "On March 15 you saved: 'Plumber Carlos quoted R$2,500 for the kitchen,
     can start next month.' On March 20: 'Decided to go with the plumber.'
     I don't have a record of you confirming. Want me to create a reminder to call?"

User: "What do I need to buy?"
AI: "You have 3 pending shopping items: milk, eggs, and a birthday gift for Ana."

User: "Summarize this week"
AI: "You saved 12 memories this week. 3 pending tasks (call dentist, buy milk,
     send João the report). 2 upcoming events (meeting Friday, Ana's birthday
     in 10 days). You mentioned headaches twice — both after lunch."
```

**Technical approach (on-device, Gemma 4 powered):**
- User query → generate embedding → retrieve top 10 relevant memories
- Send query + memories to Gemma 4 on-device (prompt 4.4 from AI-PIPELINE.md)
- Gemma 4 generates natural language response grounded in actual memories
- Response includes links to source memories
- On-device RAG: same quality approach as cloud, just on local data

**Technical approach (cloud, Pro):**
- RAG pipeline:
  1. User query → generate embedding
  2. Retrieve top 10 relevant memories (semantic + keyword)
  3. Send to Groq/Gemini: "Based on these memories, answer: [query]"
  4. Model generates natural language response
  5. Display response with links to source memories

**Acceptance criteria:**
- [ ] Chat interface accessible from main screen
- [ ] On-device Gemma 4 answers queries about memories (shopping list, upcoming events, person info)
- [ ] Pro: natural language Q&A with memory-grounded answers
- [ ] Source memories linked in responses
- [ ] Follow-up suggestions after each response

---

### F13: People Hub

**Priority:** P1
**Cost:** $0

**What it does:**
A dedicated view organizing all memories by person. Before meeting someone, you can see everything you know about them — preferences, pending items, recent interactions.

**View structure:**
```
People Hub
├── Ana (sister) — 23 memories
│   ├── Preferences: likes blue, Natura perfume
│   ├── Events: birthday June 12
│   ├── Pending: buy birthday gift
│   └── Recent: "Ana's school play on the 15th"
├── João (colleague) — 12 memories
│   ├── Recent: "Send João the report"
│   ├── Pending: send report link
│   └── Context: Project X, marketing team
└── Dr. Silva — 5 memories
    ├── Specialty: cardiology
    ├── Recent: "Reduce sodium intake"
    └── Next: appointment March 20
```

**Technical approach:**
- `people` table with name, aliases, relationship, notes
- `memory_people` junction table linking memories to people
- Sort people by: most memories, most recent, alphabetical
- Person detail screen aggregates all linked memories
- Auto-create person entries from entity extraction (F09)
- User can merge duplicate people, add relationships, add photo

**Acceptance criteria:**
- [ ] List of all people mentioned in memories
- [ ] Person detail shows all related memories
- [ ] Sorted by most recent activity
- [ ] User can add relationship labels
- [ ] Merge duplicate people

---

### F14: Smart Reminders

**Priority:** P0 — USER'S TOP REQUESTED FEATURE
**Cost:** $0 (on-device AlarmManager/WorkManager)

**What it does:**
The AI detects when a memory is time-sensitive and automatically creates a reminder. "Call the dentist tomorrow" → notification tomorrow morning. "Car inspection in July" → notification in late June. The user says "I'll do something next Friday" and gets a reminder on Thursday.

**Reminder logic:**

| Detection | Reminder timing |
|-----------|----------------|
| "tomorrow" / specific date | Morning of that day (9:00 AM default) |
| "next week" | Monday morning of next week |
| "by Friday" / deadline | Day before (Thursday) |
| "in July" / month only | First day of that month |
| "in 2 weeks" | Day before the target date |
| No time detected but is a Task | No auto-reminder (stays in task list) |

**Behavior:**
- Reminders appear as push notifications
- Notification shows: memory text (truncated) + due info
- Actions on notification: "Done ✓" / "Snooze 1h" / "Open"
- "Done" marks the memory's action as completed
- Inside the app: Reminders screen shows all upcoming reminders
- User can adjust/delete reminders from the memory detail screen

**Technical approach:**
- Time Intelligence (F08) extracts dates → creates `timeline_events` with `reminder_offset`
- Default reminder_offset: -1 day (notify the day before)
- `WorkManager` periodic job checks for upcoming reminders every hour
- `AlarmManager` for precise notification delivery
- Notification channel: "Memory AI Reminders" (user can configure)

**Edge cases:**
- Date in the past → don't create reminder, but show in "Overdue" section
- Very far future (> 1 year) → create reminder but with monthly "still relevant?" check
- User disables notifications → reminders still appear in-app, just no push

**Acceptance criteria:**
- [ ] Time-sensitive memories automatically get reminders
- [ ] Push notification on reminder day
- [ ] "Done" and "Snooze" actions on notification
- [ ] Reminders screen in app
- [ ] Day-before default for deadline-type memories
- [ ] Morning-of default for day-specific memories

---

### F15: Memory Conflicts & Updates

**Priority:** P2
**Cost:** $0 on-device

**What it does:**
When a new memory contradicts an old one, the AI detects the conflict and marks the old memory as superseded.

**Examples:**
- Old: "Meeting at 3pm Thursday" → New: "Meeting moved to 4pm" → AI: "Updated: meeting time changed from 3pm to 4pm"
- Old: "João's phone: 99999-1234" → New: "João's new number is 99999-5678" → AI: "Updated João's phone number"

**Behavior:**
- Conflict detection runs after entity extraction
- When conflict detected: old memory gets `superseded_by` reference to new memory
- Old memory shown with strikethrough visual and "Updated" badge
- Both versions preserved (never delete)
- Conflict history viewable on memory detail

**Technical approach:**
- Entity-match based: same person + same entity type (phone, address, time) + different value
- Simple rule: if new memory mentions same person + same category + different details → flag as potential update
- Show user: "This seems to update a previous memory. Link them?" (opt-in for v1)

**Acceptance criteria:**
- [ ] Contradicting memories detected and linked
- [ ] Old memory marked as superseded (visual indicator)
- [ ] Both versions preserved
- [ ] Update history viewable

---

### F16: Weekly Intelligence Digest

**Priority:** P2
**Cost:** $0 on-device (Gemma 4), ~$0.01 cloud (LLM)

**What it does:**
Every Sunday evening (configurable), generates a personalized summary of your week's memories.

**Digest structure:**
```
Your Week in Memory — April 14-20

📊 You saved 18 memories this week

⏰ Time-Sensitive (3):
  - Doctor appointment Tuesday 2pm
  - Car inspection expires July 15
  - Ana's birthday in 11 days

☐ Pending Tasks (4):
  - Buy milk
  - Call the dentist
  - Send link to João
  - Pick up dry cleaning

💡 Ideas Captured (2):
  - Coffee subscription business
  - Pet medication tracker app

🔍 Pattern Detected:
  - You mentioned headaches 3 times (Mon, Wed, Fri — all after lunch)

👥 People Mentioned: Ana (5), João (3), Dr. Silva (2)
```

**Technical approach (on-device, Gemma 4):**
- WorkManager job runs on configurable day/time (default: Sunday 6pm)
- Query memories from last 7 days
- Send memory summaries to Gemma 4 (prompt 4.3 from AI-PIPELINE.md v5)
- LLM generates rich digest: summary, patterns, insights, pending tasks
- Structured output via function calling → consistent format
- Push notification with summary preview
- Full digest viewable in app

**Acceptance criteria:**
- [ ] Weekly digest generated automatically
- [ ] Push notification with preview
- [ ] Shows time-sensitive items, pending tasks, ideas, patterns
- [ ] Configurable day/time for delivery
- [ ] On-device Gemma 4 generates digest (no cloud required for free tier)

---

### F17: Share Intent (Save from Anywhere)

**Priority:** P1
**Cost:** $0

**What it does:**
From any app on the phone (WhatsApp, Chrome, Instagram, etc.), the user can Share → Memory AI to save content as a memory.

**Supported content types:**

| Source | What's saved | Extra processing |
|--------|-------------|-----------------|
| Text (WhatsApp message, etc.) | Text content | Full AI pipeline |
| URL (Chrome, social media) | URL + page title + user annotation | Metadata extraction |
| Image (Instagram, Gallery) | Image + user voice annotation | OCR if text detected |
| Contact info | Name + phone/email | Auto-create Person entry |

**Behavior:**
1. User selects "Share" in any app → chooses "Memory AI"
2. Memory AI opens a mini capture sheet (overlay, not full app)
3. Shows the shared content preview
4. User can optionally add a voice annotation ("This is a gift idea for mom")
5. Tap "Save" → memory created with source attribution
6. Sheet closes, user returns to original app

**Technical approach:**
- Android Intent Filter for `ACTION_SEND` and `ACTION_SEND_MULTIPLE`
- Support `text/plain`, `text/*`, `image/*` MIME types
- `ShareReceiverActivity` with a bottom-sheet UI
- Source app name stored in `source_app` field
- URLs stored in `source_url` field

**Acceptance criteria:**
- [ ] Appears in Android share menu for text, URLs, and images
- [ ] Mini capture sheet (not full app launch)
- [ ] Optional voice annotation on shared content
- [ ] Source app attribution stored
- [ ] Full AI processing on saved content

---

### F18: Photo + Voice Annotation

**Priority:** P2
**Cost:** $0 on-device (ML Kit OCR)

**What it does:**
Take a photo and add a voice description. The photo is processed with OCR to extract any text. Combined with the voice note, it becomes a rich, searchable memory.

**Use cases:**
- Wine label: Photo + "This was amazing, about R$80"
- Whiteboard: Photo + "Action items from today's meeting"
- Receipt: Photo + "Plumber payment"
- Business card: Photo → OCR extracts name, phone, email → auto-creates Person
- Prescription: Photo → OCR extracts medication names

**Technical approach:**
- Camera intent or in-app camera (CameraX)
- Photo saved to app-specific storage
- ML Kit Text Recognition (on-device, free) for OCR
- Voice annotation recorded alongside
- Both OCR text and voice transcription indexed for search
- Entities extracted from OCR text (phone numbers, emails, amounts)

**Acceptance criteria:**
- [ ] Take photo from within the app
- [ ] OCR extracts text from photo automatically
- [ ] Voice annotation option after photo
- [ ] OCR text searchable
- [ ] Entities extracted from OCR results

---

## 3. The Meaning Engine — Deep Dive

The Meaning Engine (F07) is the philosophical core of Memory AI. This section defines its behavior in comprehensive detail.

### 3.1 The Hierarchy of Understanding

Every memory passes through 5 levels of understanding:

```
Level 1: TEXT          — What was said (raw transcription)
Level 2: STRUCTURE     — What type of information this is (category, entities)
Level 3: INTENT        — What the user wants to happen (action, decision, info storage)
Level 4: IMPLICATIONS  — What this means in context (urgency, relationships, patterns)
Level 5: ASSISTANCE    — What the app can do to help (reminders, connections, suggestions)
```

Most note apps stop at Level 1. Good note apps reach Level 2. Memory AI aims for Level 4-5 on every memory.

### 3.2 Intent Categories

The on-device LLM (Gemma 4 E2B) classifies intent as part of the unified analysis. No keyword patterns are used — the LLM understands intent from context in any language.

| Intent | Description | What the LLM detects | App response |
|--------|------------|---------------------|--------------|
| DO_SOMETHING | User needs to perform an action | Obligation, necessity, tasks to complete | Create actionable item, assess urgency |
| REMEMBER_INFO | User wants to store information for later | Factual statements, preferences, facts | Store with rich entities, make searchable |
| TRACK_STATUS | User is logging a status or progress | Completion, progress reports, status updates | Update status, detect patterns |
| DECIDE | User needs to make a decision | Uncertainty, comparison, weighing options | Flag as decision pending, track options |
| DELEGATE | Someone else needs to do something | Third-party commitments, promises, assignments | Track as waiting-on-someone |
| EMOTIONAL_LOG | User expressing feelings | Emotional language, sentiment, feelings | Handle sensitively, track patterns |
| CREATIVE_THOUGHT | Idea, inspiration, brainstorm | Hypothetical thinking, imagination, innovation | Tag as idea, link to related ideas |

### 3.3 Follow-up Suggestion Rules

| Condition | Suggestion |
|-----------|-----------|
| Action detected + no date | "When do you want to do this?" |
| Date detected + action | "I'll remind you on [date-1]" |
| Person + action | "Want me to track this as 'waiting on [person]'?" |
| Financial amount + person | "Want to save this as a quote from [person]?" |
| Health symptom + 3rd occurrence | "I've noticed this [symptom] [N] times. Track pattern?" |
| Idea + similar idea exists | "This relates to your idea from [date]. Link them?" |

### 3.4 Action Lifecycle

Every actionable item has a status:

```
PENDING → IN_PROGRESS → DONE
                     ↘ CANCELLED
       ↘ WAITING (on someone)
```

Status transitions:
- PENDING → DONE: user marks complete (swipe or button)
- PENDING → WAITING: user says "[person] will do this"
- WAITING → PENDING: user says "I need to follow up on [thing]"
- Any → CANCELLED: user explicitly dismisses

---

## 4. Pricing Model

### 4.1 Two Tiers (Simple)

| | Free | Pro ($6.99/mo or $59.99/yr) |
|---|---|---|
| Voice captures | 50/month | Unlimited |
| Text captures | Unlimited | Unlimited |
| Stream splitting | On-device LLM (good) | Cloud LLM-enhanced (excellent) |
| Categorization | On-device LLM | Cloud LLM-enhanced |
| Meaning Engine | On-device LLM (Gemma 4) | Cloud LLM-enhanced (higher quality) |
| Search | Keyword + basic semantic | Full semantic + conversational |
| Conversational assistant | On-device LLM (basic) | Cloud LLM-powered (full RAG) |
| Internal calendar | Yes | Yes |
| Smart reminders | Yes | Yes |
| People Hub | Yes | Yes |
| Memory chains | On-device LLM (entity + embedding) | Cloud LLM (deep connections + insights) |
| Weekly digest | On-device Gemma 4 (rich digest) | Cloud LLM-generated with deeper insights |
| Export | Always | Always |
| Cloud sync | No (local only) | Yes |
| Priority processing | No | Yes |

### 4.2 Why This Works

- **Free tier is genuinely useful.** 50 voice memories/month, full search, calendar, reminders — this is better than most paid note apps.
- **Pro upgrade is obvious.** Unlimited captures + conversational AI + better intelligence = clear value for $6.99/mo.
- **No feature hostage-taking.** Core features (calendar, reminders, export) are free. Pro enhances quality, not access.

---

## 5. Business Rules

### 5.1 Data Rules
- All data stored on device by default
- Cloud sync only for Pro users who opt in
- Export always available regardless of tier
- No user data ever used for model training
- Memories never deleted automatically (except user-initiated)
- Archived memories excluded from search unless filter activated

### 5.2 AI Processing Rules
- AI processing must not block the capture flow (always async via WorkManager)
- If AI processing fails, memory is still saved (with raw text)
- Retries: 3 attempts with exponential backoff
- User can manually trigger re-processing
- On-device processing has priority over cloud (runs first, cloud improves later if Pro)

### 5.3 Notification Rules
- Smart reminders: max 5 per day (avoid notification fatigue)
- Weekly digest: 1 per week at configured time
- No promotional or engagement notifications
- All notifications can be individually disabled
- Notifications must have actionable buttons (Done, Snooze, Open)

### 5.4 Capture Rules
- Maximum single recording: 10 minutes (anything longer → suggest Meeting Mode F21)
- Minimum recording: 0.5 seconds
- Maximum text input: 10,000 characters
- Photos: stored as compressed JPEG (max 1MB per photo)
- Audio: stored as .m4a (AAC codec, ~100KB per 30 seconds)

---

## 6. Non-Functional Requirements

### 6.1 Performance
- App cold start: < 2 seconds
- Capture shortcut to recording: < 500ms
- Search results: < 200ms for keyword, < 500ms for semantic
- AI processing per memory: < 5 seconds on-device
- Memory card rendering: 60fps smooth scrolling

### 6.2 Storage
- App APK size: < 30MB (without AI models)
- AI models (downloaded after install): ~2.2GB (Gemma 4 E2B + EmbeddingGemma)
- Total on-device: ~2.5GB including app + models
- Per memory storage: ~5KB text + ~100KB audio + optional photo
- 1,000 memories ≈ 100MB local storage
- Periodic cleanup of old audio files (configurable retention)

### 6.3 Battery
- Background processing limited to WorkManager constraints (respect battery optimization)
- No persistent background services except during active recording
- ML inference batched when device is charging (configurable)

### 6.4 Accessibility
- All text meets WCAG AA contrast
- Voice-only mode (capture + search + read-back without looking at screen)
- Configurable text sizes
- Screen reader compatible (TalkBack)
- Reduced motion option

### 6.5 Supported Languages (v1)
- English
- Portuguese (Brazilian)
- Spanish
(Gemma 4 supports 140+ languages natively; UI strings for these 3)

---

## 7. Additional Features (F19-F24)

### F19: On-Demand Reports

**Priority:** P1
**Cost:** $0 on-device

**What it does:**
Users can request a report for any time period: today, this week, this month, or a custom range. This extends the Weekly Digest (F16) into a general-purpose reporting feature. The user says "I want to see my report" and gets a comprehensive analysis of their memories for that period.

**Detailed behavior:**
1. User navigates to Reports screen (or says "show my report" to assistant)
2. Chooses period: Today / This Week / This Month / Custom range
3. AI generates a report including:
   - Executive summary (3-5 sentences)
   - Time-sensitive items (deadlines, overdue tasks)
   - Pending tasks
   - Completed tasks
   - Ideas captured
   - People mentioned (with context)
   - Patterns detected (recurring themes, habits)
   - Financial summary (if amounts mentioned)
   - Health notes (if health memories exist)
   - Non-obvious insights
4. Report displayed as a rich, scrollable card
5. User can share report as text/PDF

**Technical approach (AI-first — see AI-PIPELINE.md v5, prompt 4.3):**
- Query memories for the selected period from Room DB
- Send memory list to Gemma 4 via `generate_report` function call
- On-device processing, no cloud needed
- Report cached for quick re-access

**Acceptance criteria:**
- [ ] Reports for today, week, month, and custom range
- [ ] AI-generated insights and pattern detection
- [ ] Report shareable as text
- [ ] Works on-device without internet
- [ ] Loading indicator while generating

---

### F20: Android Widgets

**Priority:** P1
**Cost:** $0

**What it does:**
Home screen widgets for instant access without opening the app. Multiple widget types for different use cases.

**Widget types:**

**1. Quick Capture Widget (2×1, small)**
```
┌──────────────────────────┐
│  🎙️ Voice  │  ✏️ Text  │  🔍  │
└──────────────────────────┘
```
- Microphone button → launches CaptureActivity in voice mode
- Pencil button → launches CaptureActivity in text mode
- Search button → opens search screen

**2. Today Widget (2×2, medium)**
```
┌──────────────────────────┐
│  Memory AI — Today        │
│  ⏰ Call dentist (9am)    │
│  ☐ Buy milk              │
│  ☐ Send report to João   │
│  📊 3 tasks • 2 upcoming  │
└──────────────────────────┘
```
- Shows today's tasks and upcoming events
- Tap any item → open that memory
- Updates every 30 minutes via WorkManager

**3. Recent Memories Widget (4×2, large)**
```
┌──────────────────────────────────────────┐
│  Memory AI — Recent                       │
│  🛒 Buy milk                    2 min ago │
│  📅 Call dentist tomorrow       15 min ago│
│  👤 Ana's birthday next week    1 hr ago  │
│  💡 Coffee subscription idea    3 hr ago  │
│                                           │
│  🎙️  ✏️  🔍                               │
└──────────────────────────────────────────┘
```
- Shows latest memories with category icons
- Bottom bar with quick capture + search buttons
- Tap any memory → open detail

**Technical approach:**
- `AppWidgetProvider` for each widget type
- `RemoteViews` for layout
- `WorkManager` periodic updates (30 min default)
- `PendingIntent` for capture/search launch
- Widget configuration activity for size/style preferences

**Acceptance criteria:**
- [ ] Quick Capture widget with voice, text, and search buttons
- [ ] Today widget showing tasks and upcoming events
- [ ] Recent Memories widget showing latest memories
- [ ] All widgets update periodically
- [ ] Tap actions open correct screens
- [ ] Widgets work offline

---

### F21: Meeting Mode

**Priority:** P2
**Cost:** $0 on-device (Gemma 4 E4B recommended)

**What it does:**
Record an entire meeting with multiple speakers. The AI transcribes the meeting, identifies different speakers, generates a summary, extracts action items, and saves it as a special "Meeting" note.

**User story:**
"As a user, I want to record a meeting and get a summary with action items, so that I don't have to take notes during the meeting."

**Detailed behavior:**
1. User taps "New Meeting" from the capture screen (or long-press the mic)
2. Meeting recording screen shows:
   - Large timer (00:00 counting up)
   - "Meeting in progress" badge
   - Live / partial text preview (**Whisper.cpp** streaming where applicable)
   - "End Meeting" button
3. User places phone on the table, meeting happens naturally
4. When meeting ends (user taps "End" or max duration reached):
   - "Processing meeting..." indicator
   - **5-minute chunks exceed Gemma’s 30s native-audio limit:** each chunk is **transcribed** with **Whisper.cpp** → Gemma 4 E4B analyzes **transcript text** (prompt 4.2 from AI-PIPELINE), not raw long audio in one shot
5. Meeting memory created with:
   - Meeting summary (2-5 sentences)
   - Speaker breakdown (Speaker 1, 2, 3... with estimated names if mentioned)
   - Full transcript organized by speaker
   - Action items with assignees
   - Key decisions made
   - Topics discussed
6. Special "Meeting" card in feed with distinct visual treatment
7. Push notification: "Meeting summary ready — 3 action items found"

**Limitations:**
- Speaker diarization quality depends on audio conditions, STT quality, and device microphone
- Progressive processing: each **5-min chunk** is **transcribed first** with **Whisper.cpp**, then Gemma processes **text** WHILE recording continues (see AI-PIPELINE.md v5, section 5.2). In-meeting **partial** text uses the same model (**30s** / **5s** sliding window). Chunks **cannot** use native Gemma audio (5 min > 30s). Only last chunk + summary pass needed when meeting ends.
- Best quality on Gemma 4 E4B (flagship phones) on **transcript analysis**; E2B provides basic summary without per-speaker breakdown
- Not a replacement for dedicated meeting transcription apps

**Technical approach (AI-first — see AI-PIPELINE.md v5, prompt 4.2):**
- Extended `AudioRecord` for long recording (chunked to 5-min files)
- Meeting memory type: `memory_type = "meeting"` in database
- **Transcription:** **Whisper.cpp** (base Q8_0) per chunk **and** streaming partials → **Gemma 4 E4B** for speaker structure, summary, and action items on **text**
- Audio stored as M4A segments, total linked to meeting memory

**Acceptance criteria:**
- [ ] Meeting recording mode with timer and live preview
- [ ] Speaker diarization (at least 2-3 speakers distinguished)
- [ ] Meeting summary generated automatically
- [ ] Action items extracted with assignees
- [ ] Special meeting card in feed
- [ ] Push notification when processing complete
- [ ] Graceful degradation on E2B (summary without speakers)

---

### F22: Bulk Import

**Priority:** P2
**Cost:** $0

**What it does:**
Import notes from other apps by copy-paste. The AI separates individual notes from a text block and processes each one through the full pipeline.

**Use cases:**
- Export memories from ChatGPT ("Chat, bring me everything I asked you to remember")
- Copy notes from Apple Notes, Google Keep, or any text app
- Paste a list of to-dos from an email
- Import from a text file

**Detailed behavior:**
1. User navigates to Settings → Import Notes
2. Large text area: "Paste your notes here"
3. User pastes text block (can be multiple paragraphs, bullet lists, etc.)
4. Taps "Process"
5. AI separates text into individual notes (prompt 4.7)
6. Preview screen: "Found 8 notes" with list
7. User can review, edit, deselect any note
8. "Import All" button
9. Each imported note goes through full AI pipeline
10. Progress indicator: "Processing 3 of 8..."
11. All notes appear in feed when done

**Technical approach (AI-first — see AI-PIPELINE.md v5, prompt 4.7):**
- Gemma 4 separates and analyzes the pasted text
- Each separated note is then enqueued as a standard memory in the pipeline
- Source tracked: `source = "import"` in memory metadata

**Acceptance criteria:**
- [ ] Paste text area accessible from Settings or dedicated Import screen
- [ ] AI separates multiple notes from a text block
- [ ] Preview shows separated notes before import
- [ ] User can edit/deselect individual notes
- [ ] Each imported note gets full AI analysis
- [ ] Progress indicator during processing
- [ ] Works offline (on-device LLM)

---

### F23: Processing Notifications

**Priority:** P0
**Cost:** $0

**What it does:**
Push notifications inform the user when AI processing completes, when memory chains are discovered, when conflicts are detected, and more. This ensures the user knows the AI has done work and comes back to see the results.

**Notification types (see AI-PIPELINE.md v5, section 7):**

| Trigger | Notification text | Actions |
|---------|------------------|---------|
| Memory analyzed | "[Category]: [summary]" | Open, Mark Done |
| Actions detected | "Found tasks: [list]" | Open, Later |
| Date detected | "Reminder set for [date]" | Open, Dismiss |
| Chain discovered | "Connection found: [insight]" | See connections, Dismiss |
| Conflict detected | "[old] → [new]. Review?" | Review, Accept update |
| Meeting summary | "Meeting ready — [N] items" | Open summary, Share |
| Import complete | "Imported [N] notes" | Review, Dismiss |
| Weekly digest | "Your week in review" | Open digest |

**Technical approach:**
- `NotificationCompat` with action buttons
- Notification channel: "Memory AI" with sub-channels per type
- Each notification type individually toggleable in Settings
- Memory chains batched: notify max every 6 hours
- Max 5 notifications per day (avoid fatigue)

**Acceptance criteria:**
- [ ] Push notification when memory analysis completes
- [ ] Notification shows category + summary
- [ ] Actionable buttons (Open, Mark Done, Dismiss)
- [ ] Notification when chains/connections discovered
- [ ] Notification when conflicts detected
- [ ] All notification types individually configurable
- [ ] Daily limit prevents notification fatigue

---

### F24: Location Tagging

**Priority:** P1
**Cost:** $0

**What it does:**
Automatically saves the GPS location where each memory was captured. Enables location-based queries like "Where was I when I saved that wine note?" or "Show me everything I saved at the office."

**Detailed behavior:**
1. When a memory is captured, the app saves the current GPS coordinates
2. Location is reverse-geocoded to a readable name (street, neighborhood, city)
3. Memory card shows location as a subtle text (e.g., "📍 Rua Augusta, São Paulo")
4. Memory detail screen shows mini map
5. Search can filter by location
6. Conversational assistant can answer: "Where was I when I talked about [topic]?"

**Technical approach:**
- `FusedLocationProviderClient.lastLocation` at capture time
- Coordinates stored in memory record: `latitude`, `longitude`, `location_accuracy`
- `Geocoder` for reverse geocoding (when online; cached result stored)
- Location provided as context in the Gemma 4 prompt
- Location permission requested on first voice capture (with explanation)

**Privacy:**
- Location only stored on device (local DB)
- User can disable in Settings → "Save location with memories"
- Location data included in exports only if user chooses
- No location data sent to cloud (even Pro tier) unless user explicitly opts in

**Acceptance criteria:**
- [ ] GPS coordinates saved with each memory (if permission granted)
- [ ] Location shown on memory card and detail
- [ ] Location-based search filter
- [ ] "Where was I when..." queries work in assistant
- [ ] Permission explanation UX
- [ ] Toggle in Settings to enable/disable
- [ ] Works when offline (cached location, geocoding deferred)

---

*This document is the single source of truth for Memory AI features. Every implementation decision should reference a feature ID (F01-F24) from this spec.*
