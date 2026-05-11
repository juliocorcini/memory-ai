# Memory AI — AI Implementation Guide v5.1

> Single-prompt autonomous execution. AI builds AI.

**Version:** 5.1 (Sub-phase execution + Phase 0 spike + contract-driven)
**Date:** 2026-04-25

---

## 1. Core Philosophy

### How This App Gets Built

The human developer (you) gives ONE instruction per phase. The AI (Cursor + Opus 4.6 Max Thinking) executes the ENTIRE phase autonomously — creating files, writing tests, fixing errors, and continuing until everything compiles and runs.

### The Golden Rule

**ONE request = ONE complete phase.** The AI must:
1. Read all relevant spec docs
2. Create all files for the phase
3. Write tests
4. Run the build
5. If there are errors → fix them autonomously
6. Continue until the phase is complete and compiling
7. Report what was done

The human should NEVER need to intervene with "fix this error" or "you forgot to import X." The AI handles ALL of that itself.

---

## 2. Cursor Workspace Setup

### 2.1 Project Rules (`.cursor/rules/`)

These rules must be created BEFORE any coding. They tell the AI how to behave on EVERY request.

**`memory-ai-project.mdc`** (always applied):
```markdown
# Memory AI — Project Rules (ALWAYS FOLLOW)

## What This Is
A voice-first Android memory app. Kotlin + Jetpack Compose + Room + Hilt + WorkManager.
AI-first architecture: on-device LLM (Gemma 4 E2B) handles all text understanding.

## Architecture
- MVVM + Clean Architecture
- Feature modules under features/
- Domain models in core/model/
- All DB access through Room DAOs
- AI processing via WorkManager background jobs

## Code Standards
- Kotlin 2.0+ with explicit nullability
- Coroutines everywhere (never RxJava, never callbacks)
- Dispatchers injected via Hilt (AppDispatchers interface)
- Sealed classes for UiState and Events
- No GlobalScope, no runBlocking on main
- No hardcoded strings in Composables (use stringResource)

## AI Processing
- On-device LLM (Gemma 4 E2B) for ALL text understanding
- NO regex for language-dependent tasks (categorization, NER, dates, intent)
- Regex ONLY for non-language tasks (audio signal processing, JSON repair, file paths)
- AI pipeline runs in background via WorkManager (never blocks UI)
- JSON validation + repair for LLM output

## Testing
- Every ViewModel → unit test
- Every UseCase → unit test
- Every DAO → integration test
- Fake implementations for all repository interfaces
- JUnit5 + MockK + Turbine

## NEVER DO
- fallbackToDestructiveMigration in release
- Load ML models on main thread
- Store secrets in SharedPreferences
- Use regex for language understanding tasks
- Skip writing tests
- Leave TODO comments without implementation

## ALWAYS DO
- Close ML interpreters in finally blocks
- Handle permission denials gracefully
- Include error handling (try/catch or Result)
- Run the build after making changes
- Fix any compilation errors before finishing

## Key Spec Docs (read before implementing)
- docs/spec/SOURCE-OF-TRUTH.md — CANONICAL status, feature map, constraints (WINS ALL CONFLICTS)
- docs/spec/AI-CONTRACT.md — Data contracts: Kotlin ↔ JSON for all 9 AI prompts
- docs/spec/PRODUCT-SPEC.md — Feature definitions (F01-F24)
- docs/spec/DATABASE.md — Schema (15 tables, v5)
- docs/spec/ARCHITECTURE.md — System design (Gemma 4, 30s audio limit)
- docs/spec/AI-PIPELINE.md — AI processing (v5.1, all prompts + function calling)
- docs/spec/USE-CASES.md — 138 use cases (all features + system)
- docs/spec/CLASS-DIAGRAM.md — Domain models, repos, use cases, workers
- docs/spec/TEST-FIXTURES.md — 60 ground truth examples with expected output
- docs/spec/PHASES.md — Build order (Phase 0 spike + 4 build phases)

## CRITICAL CONSTRAINT
Gemma 4 native audio input: 30 seconds MAX per prompt. Audio > 30s uses **Whisper.cpp** (base Q8_0) for STT, then Gemma 4 analyzes text. Do not run Gemma and Whisper inference concurrently—serialize.
```

### 2.2 AGENTS.md (Project Root)

See `docs/spec/OPERATIONAL-FILES.md` for the complete AGENTS.md template and all `.cursor/rules/` templates. Copy them to the project root before coding.

---

## 3. Phase Execution Prompts

### How to Use These Prompts

Copy ONE prompt and paste it into Cursor. The AI should execute the ENTIRE sub-phase without further input from you. Each prompt is self-contained and references all necessary spec docs.

**Important:** Phases are now broken into smaller sub-phases. Execute them in order. Each sub-phase should compile and pass tests before moving to the next.

---

### PHASE 0 PROMPT: Technical Spike (MANDATORY FIRST)

```
You are running the Phase 0 Technical Spike for Memory AI. This is a VALIDATION ONLY phase.
Do NOT build any app features yet. The goal is to prove that **Gemma 4** and **Whisper.cpp** work on Android.

Read these files first:
- docs/spec/SOURCE-OF-TRUTH.md (section 3 — constraints)
- docs/spec/AI-PIPELINE.md (sections 1-2 — model specs)
- docs/spec/AI-CONTRACT.md (Contract 1 — function calling schema)
- docs/spec/TEST-FIXTURES.md (first 5 fixtures)

## What You Must Build

### 1. Minimal Android Project
- package com.memoryai.spike (NOT the real app package)
- minSdk 26, targetSdk 35
- Kotlin 2.0, Compose BOM latest
- Single Activity with a simple test UI

### 2. LiteRT-LM Integration
- Add litert-lm dependency from Google AI Edge
- ModelDownloader: download Gemma 4 E2B .litertlm file
- Progress UI showing download status
- Store model in app-specific noBackupFilesDir

### 2b. Whisper.cpp Model
- Bundle or download **Whisper base Q8_0** (~**78 MB**) **alongside** Gemma in the same first-run flow (see AI-PIPELINE §6)
- Store in app-specific noBackupFilesDir; verify checksum if hosting remotely

### 3. Text Analysis Test
- Load Gemma 4 E2B
- Send a text prompt: "Categorize this memory: Buy milk and eggs tomorrow at Walmart"
- Use the function calling schema from AI-CONTRACT.md Contract 1
- Parse the JSON response
- Display: category, entities, dates, actions
- Measure and display: load time, inference time, RAM usage

### 4. Audio Test (≤ 30 seconds)
- Record 10-15 seconds of audio
- Send raw audio to Gemma 4 E2B as native audio input
- Get transcription + analysis in one call
- Display result
- Measure: latency, accuracy

### 5. Whisper.cpp — Long & Meeting Audio
- Integrate **whisper.cpp** via JNI; bundle/download **Whisper base Q8_0** (~**78 MB**)
- **Load + transcribe** smoke test: verify model loads, inference completes, **~190 MB** RAM order-of-magnitude during STT
- **Compare quality:** same **~20s** clip — Gemma 4 **native audio** path vs **Whisper.cpp** → text (document differences; WER/qualitative)
- **Long clip:** transcribe **>30s** (e.g. 45s) then Gemma 4 on **text**; document latency
- **Meeting chunk:** transcribe a **5-minute** segment; measure time, peak RAM, rough word/accuracy
- **Optional:** **Sliding window** (30s / 5s) partial transcript updates (meeting-style)

### 6. Stress Test
- Send 5 different prompts from TEST-FIXTURES.md
- For EACH: record latency, JSON validity, field accuracy
- Generate a report with pass/fail per fixture

### 7. Write Findings
- Create docs/spec/PHASE-0-RESULTS.md with:
  - Model load time (Gemma + Whisper)
  - RAM usage during inference (Gemma vs Whisper peaks)
  - Inference latency per test
  - Function calling JSON validity rate
  - Audio ≤ 30s quality assessment
  - **Whisper.cpp** → text → Gemma quality comparison; **20s** clip Gemma vs Whisper notes
  - 5-min chunk: latency, RAM, accuracy notes
  - GO / NO-GO recommendation

## Success Criteria
- Gemma 4 E2B loads on a 6GB RAM device
- **Whisper.cpp** base Q8_0 loads and transcribes on target device; RAM ~**190MB** at STT in ballpark
- Function calling returns valid JSON > 90% of the time
- Inference latency < 15 seconds for typical memory
- Audio ≤ 30s transcription works
- **Whisper.cpp** handles **> 30s** and **5-min** test clips within acceptable time/quality bounds

## IF SPIKE FAILS
Document what failed and recommend:
a) Different model (smaller Gemma variant?)
b) Cloud-first approach (reverse current strategy)
c) Hybrid approach (specific tasks on-device, others cloud)
```

---

### PHASE 1 PROMPT: Foundation

```
You are implementing Phase 1 of Memory AI. Read these files first:
- docs/spec/PRODUCT-SPEC.md (sections 1, 2, 5, 6)
- docs/spec/ARCHITECTURE.md (all)
- docs/spec/DATABASE.md (all)
- docs/spec/PROJECT-STRUCTURE.md (all)

## What You Must Build

### 1. Project Setup
- Android project: package com.memoryai, minSdk 26, targetSdk 35
- Kotlin 2.0, Compose BOM (latest stable)
- Hilt with @HiltAndroidApp on MemoryAiApp
- Version catalog (gradle/libs.versions.toml) with ALL dependencies from ARCHITECTURE.md
- Build variants: debug, release

### 2. Core Module
- AppResult<T> sealed class (Success, Error, Loading)
- AppDispatchers interface + real + test implementations
- UuidGenerator
- Constants object (from PRODUCT-SPEC.md section 5.4)
- All extension functions (String, Date, Long timestamps)

### 3. Domain Models (core/model/)
- Memory, MemoryCategory (enum with 10 categories + colors from PRODUCT-SPEC F04), 
  ActionItem, Person, Entity, TimelineEvent, MemoryChain, CaptureSession, MeaningAnalysis
- ActionStatus enum (pending, in_progress, done, cancelled, waiting)
- Urgency enum (high, medium, low, none)
- MemoryIntent enum (do_something, remember_info, track_status, decide, delegate, emotional, creative)
- ProcessingStatus enum (pending, analyzing, complete, failed)

### 4. Database (core/database/)
- ALL entities exactly as defined in DATABASE.md
- ALL DAOs with ALL queries from DATABASE.md section 4
- FTS5 virtual table with sync triggers
- TypeConverters (for enums, lists, byte arrays)
- AppDatabase class version 1
- Mapper functions: Entity → Domain, Domain → Entity

### 5. Theme & Design System
- Stitch design theme: deep indigo primary (#3F51B5), warm surfaces (see `docs/design/stitch/DESIGN-EXTRACTION.md`)
- Category colors from UX-FLOWS.md section 4.3
- MemoryCard composable (reusable, shows category icon + text + metadata)
- CategoryBadge composable (icon + label)
- UrgencyIndicator composable (colored dot)
- ProcessingBadge composable ("Analyzing..." shimmer)

### 6. Navigation
- Single Activity (MainActivity with @AndroidEntryPoint)
- Compose Navigation with 5 bottom tabs: Feed, Search, Calendar, People, Settings
- Screen sealed class with all routes
- Empty placeholder screens for each tab

### 7. Settings Foundation
- UserPreferences with DataStore (processing_mode, silence_timeout, reminder_enabled, etc.)
- SettingsScreen with basic toggles

### 8. Tests
- Integration tests for every DAO (test queries return correct results)
- Unit tests for TypeConverters
- Unit tests for all extension functions
- Unit test for AppDispatchers

## How To Execute
1. Create all files in the correct locations per PROJECT-STRUCTURE.md
2. Ensure all Hilt modules are properly configured
3. Run the build
4. Fix ANY compilation errors
5. Run the tests
6. Fix ANY test failures
7. Do not stop until everything compiles AND tests pass
```

---

### PHASE 2A PROMPT: Voice + Text Capture

```
You are implementing Phase 2A of Memory AI (Capture Layer). Read these files first:
- docs/spec/SOURCE-OF-TRUTH.md (sections 2, 3)
- docs/spec/PRODUCT-SPEC.md (F01, F02)
- docs/spec/USE-CASES.md (UC-01 to UC-15)
- docs/spec/ARCHITECTURE.md (section 3)

## What You Must Build

### 1. Audio Capture (F01)
- AudioRecorder class wrapping MediaRecorder (record M4A/AAC)
- **WhisperTranscriber** (whisper.cpp): streaming **30s/5s** for live partials; batch STT for **>30s** clips (serialize with Gemma)
- CaptureActivity (FLAG_ACTIVITY_NEW_TASK, no splash, immediate recording)
- CaptureScreen composable with:
  - WaveformVisualizer (animated, RMS amplitude based)
  - Real-time transcription preview text
  - "Done" button
  - Auto-stop on silence (RMS amplitude threshold, NOT regex)
- CaptureViewModel managing recording state
- Android App Shortcut (shortcuts.xml) → CaptureActivity
- Audio file saved to app-specific storage
- Memory created in Room with status = "pending"
- Haptic feedback on save + auto-close

### 2. Text Input (F02)
- TextInputBar composable at bottom of FeedScreen
- On save: create memory in Room, queue AI pipeline (skip transcription)
- Keyboard opens immediately on tap

### 3. Tests
- Unit tests for CaptureViewModel (idle → recording → saving → done)
- Unit tests for AudioRecorder (mock MediaRecorder)
- Verify: tap mic → record → stop → memory saved in Room with pending status

## How To Execute
Create all files → build → fix → test → fix → verify capture flow works end-to-end.
```

---

### PHASE 2B PROMPT: AI Processing Pipeline

```
You are implementing Phase 2B of Memory AI (AI Pipeline). Read these files first:
- docs/spec/AI-CONTRACT.md (ALL contracts)
- docs/spec/AI-PIPELINE.md (sections 1-5)
- docs/spec/CLASS-DIAGRAM.md (AiEngine, workers, AiAnalysisResult)
- docs/spec/DATABASE.md (sections 2.1, 2.9, 2.13-2.15)
- docs/spec/SOURCE-OF-TRUTH.md (section 3 — 30s audio constraint)

## What You Must Build

### 1. AI Engine Interface + Mock
- AiAnalysisEngine interface: analyze(input: AiInput) → AiAnalysisResult
  Use EXACT types from AI-CONTRACT.md
- MockAiAnalysisEngine: returns realistic mock data from TEST-FIXTURES.md
- JsonRepairUtil for fixing common LLM JSON issues

### 2. WorkManager Pipeline
- UnifiedAnalysisWorker:
  - If audio ≤ 30s: pass audio path (Gemma native input later)
  - If audio > 30s: use **Whisper.cpp** transcript from pipeline (or CaptureViewModel buffer after STT)
  - If text input: pass text directly
  - Calls AiAnalysisEngine.analyze() (wired to Mock for now)
- StoreResultsWorker: AiAnalysisResult → all DB tables
- EmbeddingWorker: placeholder
- ChainDetectionWorker: placeholder
- NotificationWorker: sends processing notification
- enqueueProcessingPipeline() chaining all workers

### 3. Tests
- Unit tests for JsonRepairUtil, StoreResultsWorker, JSON serialization
- Integration test: text → pipeline → verify all DB tables

## How To Execute
Create all → build → fix → test → verify pipeline populates DB correctly.
```

---

### PHASE 2C PROMPT: Feed + Notifications + Location

```
You are implementing Phase 2C of Memory AI (UI Layer). Read these files first:
- docs/spec/PRODUCT-SPEC.md (F01, F02, F17, F23, F24)
- docs/spec/AI-PIPELINE.md (all — v5 Gemma 4 AI-first approach)
- docs/spec/ARCHITECTURE.md (sections 3, 4)
- docs/spec/DATABASE.md (sections 2.1, 2.9, 2.13-2.15)
- docs/spec/USE-CASES.md (UC-01 to UC-15, UC-108 to UC-112, UC-124 to UC-132)
- docs/spec/CLASS-DIAGRAM.md (all domain models, AiEngine interface)

## What You Must Build

### 1. Audio Capture (F01)
- AudioRecorder class wrapping MediaRecorder (record M4A/AAC)
- **WhisperTranscriber** for long/meeting live partials + batch >30s
- CaptureActivity (FLAG_ACTIVITY_NEW_TASK, no splash, immediate recording)
- CaptureScreen composable with:
  - WaveformVisualizer (animated)
  - Real-time transcription preview text
  - "Done" button
  - Auto-stop on silence (silence detection via RMS amplitude, NOT regex)
- CaptureViewModel managing recording state
- Android App Shortcut (shortcuts.xml) pointing to CaptureActivity
- Audio file saved to app-specific storage
- Memory created in Room with status = "pending"
- Haptic feedback on save
- Auto-close after save

### 2. Text Input (F02)
- TextInputBar composable at bottom of FeedScreen
- On save: create memory in Room, queue AI pipeline (skip transcription)
- Keyboard opens immediately on tap

### 3. AI Processing Pipeline (AI-PIPELINE.md v5)
- UnifiedAnalysisWorker handles the full pipeline: transcription via **Whisper.cpp** for **>30s** (or **Gemma** native path for ≤30s), then analysis:
- UnifiedAiAnalysisWorker (analysis phase): 
  - For now: use a structured prompt interface that will connect to Gemma 4 E2B later
  - Create the AiAnalysisEngine interface with analyze(text, context) → AiAnalysisResult
  - Create MockAiAnalysisEngine that returns realistic mock data for testing
  - Create the full JSON schema (AiAnalysisResult, AnalyzedSegment, etc. from AI-PIPELINE.md section 3.3)
  - Create JsonRepairUtil for fixing common LLM JSON issues
- StoreAnalysisResultsWorker: takes AiAnalysisResult, creates/updates all DB records
  - Split segments into child memories if multi-topic
  - Create entities in entities table
  - Create/link people in people table
  - Create timeline_events for detected dates
  - Create action_items for detected actions
  - Schedule reminders for time-sensitive items
- EmbeddingWorker: placeholder (will connect to EmbeddingGemma later)
- ChainDetectionWorker: placeholder (compares embeddings when available)
- Pipeline orchestration: enqueueProcessingPipeline() function chaining all workers

### 4. Feed Screen (Home)
- FeedScreen showing all memories in LazyColumn
- MemoryCard composable showing:
  - Category icon + label
  - Memory text (raw_text or processed_text)
  - Time ago label
  - Urgency indicator (colored dot)
  - "Analyzing..." shimmer when processing_status = pending/analyzing
  - Action item chips (if has_actions = true)
  - "Related (N)" indicator (if chains exist)
- Pull-to-refresh
- Floating Action Button (microphone icon) → launch CaptureActivity
- Empty state: "Tap the mic to capture your first memory"

### 5. Processing Notifications (F23)
- NotificationHelper class: channels per type (analysis, chains, conflicts, meetings, digest)
- Action buttons: Open, Mark Done, Dismiss, Snooze
- Notification triggers: after UnifiedAnalysisWorker, after ChainDetectionWorker
- Max 5 notifications per day (avoid fatigue)
- All types individually toggleable in Settings

### 6. Location Tagging (F24)
- LocationProvider class wrapping FusedLocationProviderClient
- Get lastLocation at capture time (no continuous tracking)
- Reverse geocoding via Geocoder (online; cache result in location_name)
- Location stored in memory: latitude, longitude, location_accuracy, location_name
- Location shown on memory card ("📍 Rua Augusta, SP")
- Permission request with explanation on first capture
- Toggle in Settings to enable/disable

### 7. Share Intent Receiver (F17)
- ShareReceiverActivity handling ACTION_SEND (text/plain, image/*, audio/*)
- Bottom sheet UI for previewing shared content before saving
- Create memory from shared text, image, or audio
- Queue AI pipeline after saving

### 8. Tests
- Unit tests for CaptureViewModel (state transitions: idle → recording → saving → done)
- Unit tests for JsonRepairUtil (common JSON issues)
- Unit tests for StoreAnalysisResultsWorker logic
- Unit tests for AiAnalysisResult JSON parsing
- Unit tests for NotificationHelper (channel creation, action buttons)
- Unit tests for LocationProvider (mock FusedLocationProviderClient)
- Integration test for full pipeline (mock AI → store → verify DB)

## How To Execute
Create all → build → fix → test → verify complete capture-to-display flow.
```

---

### PHASE 3A PROMPT: Real Gemma 4 Integration

```
You are implementing Phase 3A of Memory AI (Real AI Engine). Read these files first:
- docs/spec/AI-CONTRACT.md (ALL contracts)
- docs/spec/AI-PIPELINE.md (sections 1-6)
- docs/spec/SOURCE-OF-TRUTH.md (section 3 — constraints)
- docs/spec/CLASS-DIAGRAM.md (AiEngine, GemmaEngine)
- docs/spec/TEST-FIXTURES.md (use 10 fixtures as golden tests)

## What You Must Build

### 1. GemmaEngine (replaces MockAiAnalysisEngine)
- Implements AiAnalysisEngine interface
- Uses LiteRT-LM (Google AI Edge) to load Gemma 4 E2B
- Three-tier audio processing:
  a) Audio ≤ 30s: native audio input to Gemma 4
  b) Audio > 30s (≤10 min): **Whisper.cpp** → text → Gemma 4 text analysis
  c) Meeting: **Whisper.cpp** (chunks + 30s/5s stream) → Gemma 4 on text
- Function calling with JSON schema from AI-CONTRACT.md
- JsonRepairUtil for fixing LLM output issues
- Fallback chain: Gemma → Cloud API → MockEngine

### 2. ModelManager
- Download Gemma 4 E2B .litertlm file **and** **Whisper base Q8_0** (~78MB) in the managed bundle
- Progressive download with progress callbacks
- SHA-256 checksum verification
- Storage in noBackupFilesDir
- RAM check before loading; **do not** load Gemma + Whisper for inference **simultaneously**
- Model Download UX: "Downloading the Brain" screen

### 3. Tests
- Unit tests for GemmaEngine (mock inference, test JSON parsing)
- Unit tests for ModelManager (mock downloads)
- Golden tests: run 10 fixtures from TEST-FIXTURES.md, compare output
- Verify: MockEngine → GemmaEngine swap works seamlessly

## How To Execute
Create all → build → fix → run golden tests → verify AI output quality.
```

---

### PHASE 3B PROMPT: Calendar + Reminders + Search

```
You are implementing Phase 3B of Memory AI (Intelligence UI). Read these files first:
- docs/spec/PRODUCT-SPEC.md (F05, F08, F14)
- docs/spec/USE-CASES.md (UC-16 to UC-57, UC-79 to UC-97)

## What You Must Build

### 1. Internal Calendar (F08)
- CalendarScreen with month view (Kizitonwose Calendar library)
- Dots on days with timeline events, color by category
- Today section: today's events + upcoming 7 days + overdue
- Tap day → show memories for that day

### 2. Smart Reminders (F14)
- ReminderScheduler: AlarmManager alarms from timeline_events
- ReminderCheckWorker: hourly WorkManager job
- ReminderReceiver: notification with Done/Snooze/Open actions
- Done marks action_item as completed

### 3. Full-Text Search (F05)
- SearchScreen composable
- Debounced query with FTS5 highlighting
- Filters: category, date range, person

### 4. Export & Backup (F06)
- Export all memories as JSON
- Share via Android share sheet

### 5. Tests
- Unit tests for ReminderScheduler, CalendarViewModel, SearchViewModel

## How To Execute
Create all → build → fix → test → verify calendar shows dates, reminders fire, search finds memories.
```

---

### PHASE 4A PROMPT: Intelligence Features

```
You are implementing Phase 4A of Memory AI (Intelligence Layer). Read these files first:
- docs/spec/PRODUCT-SPEC.md (F10, F11, F12, F13, F15)
- docs/spec/AI-CONTRACT.md (Contracts 5, 6)
- docs/spec/USE-CASES.md (UC-58 to UC-78)
- docs/spec/CLASS-DIAGRAM.md (all repositories, workers)

## What You Must Build

1. Semantic Search (F10): EmbeddingEngine + hybrid FTS5 + cosine similarity
2. Memory Chains (F11): ChainDetectionWorker using embeddings + entity overlap
3. Conversational Assistant (F12): Chat UI + Gemma 4 on-device RAG
4. People Hub (F13): PeopleListScreen + PersonDetailScreen
5. Memory Conflicts (F15): ConflictDetector in pipeline

For EACH: create domain/data/UI/DI layers + tests.

## How To Execute
Create all → build → fix → test → verify each feature works.
```

---

### PHASE 4B PROMPT: Content Features

```
You are implementing Phase 4B of Memory AI (Content Layer). Read these files first:
- docs/spec/PRODUCT-SPEC.md (F16, F18, F19)
- docs/spec/AI-CONTRACT.md (Contracts 3, 8)
- docs/spec/USE-CASES.md (UC-88 to UC-107)
- docs/spec/UX-FLOWS.md (sections 5.1-5.3)

## What You Must Build

1. Weekly Digest (F16): DigestWorker + DigestScreen (Gemma 4 generated)
2. Photo + Voice (F18): Camera + ML Kit OCR + voice annotation
3. On-Demand Reports (F19): ReportScreen + Gemma 4 generation, cached + shareable

For EACH: create domain/data/UI/DI layers + tests.

## How To Execute
Create all → build → fix → test → verify each feature works.
```

---

### PHASE 4C PROMPT: Meeting Mode + Bulk Import + Widgets

```
You are implementing Phase 4C of Memory AI (Power Features). Read these files first:
- docs/spec/PRODUCT-SPEC.md (F20, F21, F22)
- docs/spec/AI-CONTRACT.md (Contracts 2, 7, 9)
- docs/spec/AI-PIPELINE.md (section 5.2 — meeting flow)
- docs/spec/UX-FLOWS.md (sections 5.4-5.5)

## What You Must Build

1. Meeting Mode (F21): Extended recording + 5-min chunk **Whisper.cpp** STT + Gemma analysis + final merge
   IMPORTANT: Chunks > 30s — **Whisper.cpp** for transcription, then Gemma for analysis; sliding window for live partials
2. Bulk Import (F22): Paste text → AI splits → preview → import each note through full pipeline
3. Today Widget + Recent Widget (F20): extend Quick Capture widget with TodayWidgetProvider + RecentMemoriesWidgetProvider

For EACH: create domain/data/UI/DI layers + tests.

## How To Execute
Create all → build → fix → test → verify meetings record/process, bulk import works, widgets update.
```

---

### PHASE 4D PROMPT: Cloud + Pro (Post-MVP)

```
You are implementing Phase 4D of Memory AI (Cloud Layer). Read these files first:
- docs/spec/PRODUCT-SPEC.md (cloud/pro sections)
- docs/spec/ARCHITECTURE.md (cloud architecture)

## What You Must Build

1. Supabase Auth integration
2. Cloud sync (Cloudflare Workers + Turso + R2)
3. Pro billing (Google Play Billing)
4. Cloud AI fallback for Pro users

For EACH: create domain/data/UI/DI layers + tests.

## How To Execute
Create all → build → fix → test → verify cloud sync and pro features work.
```

---

## 4. When The AI Gets Stuck

If the AI encounters an issue it cannot resolve:
1. It should document what happened in a comment: `// STUCK: [description]`
2. Continue with the REST of the sub-phase
3. At the end, report all STUCK items
4. The human resolves STUCK items and asks the AI to retry just those

This should be RARE with good specs. The goal is < 5% human intervention.

---

## 5. Post-Phase Verification

After each sub-phase, the human runs this checklist:

- [ ] App compiles without errors
- [ ] All tests pass
- [ ] App launches on emulator/device
- [ ] New features are accessible from the UI
- [ ] No crashes on basic usage path
- [ ] No `GlobalScope`, `runBlocking` in code
- [ ] No regex for language tasks (only non-language uses)
- [ ] All new files follow PROJECT-STRUCTURE.md naming
- [ ] Data contracts match AI-CONTRACT.md exactly

---

## 6. Sub-Phase Summary

| Sub-Phase | Scope | Depends On | Est. Duration |
|-----------|-------|------------|---------------|
| **Phase 0** | Gemma 4 spike (MANDATORY) | Nothing | 1-2 weeks |
| **Phase 1** | Project scaffold, DB, theme, nav | Phase 0 pass | 1-2 weeks |
| **Phase 2A** | Voice + text capture | Phase 1 | 3-5 days |
| **Phase 2B** | AI pipeline (mock engine) | Phase 2A | 3-5 days |
| **Phase 2C** | Feed + notifications + location + share intent | Phase 2B | 3-5 days |
| **Phase 3A** | Real Gemma 4 engine | Phase 2B | 1-2 weeks |
| **Phase 3B** | Calendar + reminders + search | Phase 2C | 1 week |
| **Phase 4A** | Intelligence (semantic, chains, chat, people, conflicts) | Phase 3A | 2-3 weeks |
| **Phase 4B** | Content (digest, photo, reports) | Phase 3A | 2 weeks |
| **Phase 4C** | Power (meetings, import, widgets) | Phase 3A | 2 weeks |
| **Phase 4D** | Cloud + Pro | Phase 4A | 2-3 weeks |

**Total: 11-20 weeks** (realistic, includes debugging and AI pipeline tuning)

---

*This guide is designed for MAXIMUM autonomy. One prompt = one complete sub-phase. The AI reads the specs, builds everything, fixes its own errors, and delivers a working sub-phase. Contract-driven: AI-CONTRACT.md is the single source of truth for all AI I/O.*
