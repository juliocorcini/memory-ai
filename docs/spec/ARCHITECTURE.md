# Memory AI — Technical Architecture

**Version:** 5.0 (Gemma 4 Rewrite)
**Date:** 2026-04-25

---

## 1. Architecture Overview

Memory AI follows a **local-first, offline-capable** architecture where all core functionality works on-device. Cloud services are optional enhancements for Pro users.

```
┌──────────────────────────────────────────────────────┐
│                    ANDROID APP                        │
│                                                      │
│  ┌─────────────┐  ┌──────────────┐  ┌────────────┐ │
│  │   UI Layer   │  │ Domain Layer │  │ Data Layer │ │
│  │  (Compose)   │←→│ (Use Cases)  │←→│  (Room +   │ │
│  │              │  │              │  │  Repos)    │ │
│  └─────────────┘  └──────────────┘  └─────┬──────┘ │
│                                            │        │
│  ┌─────────────────────────────────────────┤        │
│  │          AI Processing Layer            │        │
│  │  ┌──────────┐ ┌──────────────────────┐ │        │
│  │  │ Gemma 4  │ │ Gemma 4 E2B/E4B      │ │        │
│  │  │ (native  │ │ Unified analysis:     │ │        │
│  │  │ audio    │ │ ≤30s audio OR text    │ │        │
│  │  │ ≤30s)    │ │ (Whisper.cpp if >30s)  │ │        │
│  │  └──────────┘ │ split, categorize,   │ │        │
│  │               │ NER, dates, meaning, │ │        │
│  │  ┌──────────┐ │ actions, sentiment   │ │        │
│  │  │Embedding │ └──────────────────────┘ │        │
│  │  │ Gemma    │ ┌──────────┐             │        │
│  │  │(vectors) │ │ ML Kit   │             │        │
│  │  └──────────┘ │  (OCR)   │             │        │
│  │               └──────────┘             │        │
│  └─────────────────────────────────────────┘        │
│                                                      │
│  ┌──────────────────────────────────────────┐       │
│  │         Background Processing            │       │
│  │  WorkManager (chained jobs)              │       │
│  │  TranscribeJob → ProcessJob → IndexJob   │       │
│  └──────────────────────────────────────────┘       │
│                                                      │
└───────────────────────┬──────────────────────────────┘
                        │ (Pro users only, optional)
┌───────────────────────▼──────────────────────────────┐
│                 CLOUD LAYER (Optional)                │
│                                                      │
│  ┌──────────┐  ┌──────────┐  ┌──────────────────┐  │
│  │Cloudflare│  │  Turso/  │  │ Cloudflare R2    │  │
│  │ Workers  │  │ Supabase │  │ (media backup)   │  │
│  │  (API)   │  │  (DB)    │  │                  │  │
│  └──────────┘  └──────────┘  └──────────────────┘  │
│                                                      │
│  ┌──────────┐  ┌──────────┐                         │
│  │  Groq /  │  │ Supabase │                         │
│  │  Gemini  │  │   Auth   │                         │
│  │  (LLM)   │  │          │                         │
│  └──────────┘  └──────────┘                         │
└──────────────────────────────────────────────────────┘
```

---

## 2. Tech Stack Decisions

### 2.1 Android App

| Layer | Technology | Why |
|-------|-----------|-----|
| Language | **Kotlin 2.0+** | Modern, null-safe, coroutines, AI-friendly |
| UI | **Jetpack Compose** (latest BOM) | Declarative, well-documented, AI generates it well |
| Architecture | **MVVM + Clean Architecture** | ViewModels + Use Cases + Repositories |
| DI | **Hilt** (Dagger under the hood) | Standard, well-supported, AI-trained on it |
| Navigation | **Compose Navigation** (type-safe) | Single activity, composable destinations |
| Local DB | **Room 2.6+** | SQLite wrapper with compile-time verification |
| Full-Text Search | **SQLite FTS5** | Built into Room, fast keyword search |
| Background | **WorkManager 2.9+** | Reliable background job processing |
| Networking | **Ktor 3+** or **Retrofit 2.11+** | API calls for Pro cloud features |
| Audio | **MediaRecorder** + **AudioRecord** | Voice capture, format: M4A (AAC) |
| Live partial transcript (long / meeting) | **Whisper.cpp** (streaming: 30s window, 5s stride) | Partial text while recording; same **Whisper base Q8_0** model as batch STT |
| Camera | **CameraX** | Photo capture for F18 |
| Notifications | **NotificationCompat** + **FCM** | Local + push notifications |
| Preferences | **DataStore** (Proto or Preferences) | User settings |

### 2.2 On-Device AI (Gemma 4 — see AI-PIPELINE.md v5)

| Component | Technology | Size (Q4) | Purpose |
|-----------|-----------|-----------|---------|
| **Unified AI** | **Gemma 4 E2B** via LiteRT-LM | ~1.6GB | Core LLM: **native audio only ≤30s**; else **text**; splitting, categorization, NER, dates, meaning, actions, meeting analysis on **transcript**, reports, chat |
| **Enhanced AI** | **Gemma 4 E4B** (optional, flagship) | ~3.2GB | Better quality + thinking mode + meeting analysis on **transcript text** (chunks are never native-audio to Gemma) |
| **Transcription (long audio & meetings)** | **Whisper.cpp** (base **Q8_0**, JNI) | **~78MB** disk; **~190MB** RAM during inference | **Audio > 30s (≤10 min):** batch STT → text → Gemma; **meeting:** 5-min chunks + **sliding window** partials; offline, 99 languages (see AI-PIPELINE.md) |
| Embeddings | **EmbeddingGemma** (308M) via LiteRT | ~600MB | Semantic search vectors |
| Embeddings (fallback) | **MiniLM-L6-v2** via LiteRT-LM | ~80MB | Lighter alternative embeddings |
| OCR | **ML Kit Text Recognition** | ~10MB (downloaded) | Photo text extraction |

**Total: ~2.2GB (E2B + EmbeddingGemma)** or ~4.8GB (E4B + EmbeddingGemma) downloaded progressively; **Whisper base Q8_0 (~78MB)** is part of the **default** on-device STT stack for long audio and meetings (see AI-PIPELINE.md). **~2.7GB** all-in is a realistic first-bundle estimate (Gemma E2B + Whisper + margin for manifests).

**Why Gemma 4 changes everything:**
- **Native audio input (≤30s per prompt)** — For typical quick captures, ONE model can do transcription + understanding in one call. **30-second audio limit** (25 tok/s, 750 audio tokens): longer recordings and meeting chunks use **Whisper.cpp (base Q8_0)** to transcribe, then Gemma analyzes **text**. Whisper is the **dedicated** on-device **transcription** engine for that path; Gemma provides **understanding**.
- **Function calling** — Reliable structured JSON output via schema contracts, not free-form text parsing.
- **128K context** — Handles long meetings, extensive reports, bulk imports.
- **Apache 2.0** — Free for commercial use, no legal ambiguity.
- **140+ languages** — No per-language code needed.
- **52 tokens/sec** on flagship GPU, ~5-15 on mid-range CPU.

**NO regex for language tasks.** ALL understanding goes through Gemma 4.

**Fallback chain:** E4B → E2B → Cloud API (Groq/Gemini) → **Whisper.cpp** (transcription only) + Basic save

### 2.3 Cloud Services (Pro, Optional)

| Service | Provider | Free Tier | Purpose |
|---------|----------|-----------|---------|
| API server | **Cloudflare Workers** | 100K req/day | API endpoints, sync, webhooks |
| Database | **Turso** (libSQL) | 5GB, 500M reads/mo | User accounts, sync metadata |
| Media storage | **Cloudflare R2** | 10GB, $0 egress | Audio/photo backup |
| Auth | **Supabase Auth** | 50K MAU | User authentication |
| LLM | **Groq** (Llama 3.x) | Rate-limited free | Conversational assistant, enhanced meaning |
| LLM alt | **Gemini Flash** | Rate-limited free | Fallback LLM |
| Push | **FCM** | Unlimited | Push notifications |

---

## 3. Module Architecture

### 3.1 Gradle Module Structure

```
memory-ai/
├── app/                          # Main application module
├── core/
│   ├── common/                   # Shared utilities, Result types, extensions
│   ├── database/                 # Room database, entities, DAOs, migrations
│   ├── datastore/                # User preferences (DataStore)
│   ├── model/                    # Domain models (shared across features)
│   ├── ml/                       # ML engine abstractions and runners
│   └── network/                  # API client, DTOs (for Pro cloud)
├── features/
│   ├── capture/                  # F01, F02, F03, F18: Voice, text, stream split, photo
│   ├── feed/                     # Home screen: memory canvas/feed
│   ├── search/                   # F05, F10: Full-text + semantic search
│   ├── calendar/                 # F08, F14: Internal calendar + smart reminders
│   ├── assistant/                # F12: Conversational assistant
│   ├── people/                   # F13: People Hub
│   ├── digest/                   # F16: Weekly intelligence digest
│   ├── settings/                 # App settings, export (F06), preferences
│   ├── share/                    # F17: Share Intent receiver
│   ├── meeting/                 # F21: Meeting mode recording + summary
│   ├── report/                  # F19: On-demand reports
│   ├── import/                  # F22: Bulk import processing
│   └── widget/                  # F20: Android home screen widgets
└── buildSrc/                     # Shared build configuration
```

### 3.2 Package Structure (per module)

```
features/capture/
├── data/
│   ├── repository/               # CaptureRepositoryImpl
│   ├── source/                   # AudioRecorder, WhisperTranscriber (or WhisperEngine)
│   └── mapper/                   # DTO → Domain mappers
├── domain/
│   ├── model/                    # CaptureSession, RecordingState
│   ├── repository/               # CaptureRepository (interface)
│   └── usecase/                  # StartCaptureUseCase, StopCaptureUseCase
├── ui/
│   ├── CaptureScreen.kt          # Main capture composable
│   ├── CaptureViewModel.kt       # State management
│   ├── CaptureUiState.kt         # UI state sealed class
│   └── components/               # Waveform, timer, etc.
└── di/
    └── CaptureModule.kt          # Hilt bindings
```

---

## 4. Data Flow: Memory Lifecycle

### 4.1 Capture → Process → Store → Retrieve

```
┌─────────┐     ┌──────────┐     ┌───────────┐     ┌──────────┐
│ CAPTURE  │────→│TRANSCRIBE│────→│  PROCESS  │────→│   STORE  │
│          │     │          │     │           │     │          │
│ Voice/   │     │≤30s:     │     │Split →    │     │Room DB + │
│ Text/    │     │Gemma 4   │     │Categorize→│     │FTS5 +    │
│ Photo    │     │>30s:     │     │NER →      │     │Embeddings│
│          │     │STT→Gemma │     │           │     │          │
│          │     │          │     │Meaning →  │     │          │
│          │     │          │     │Time →     │     │          │
│          │     │          │     │Embed      │     │          │
└─────────┘     └──────────┘     └───────────┘     └──────────┘
```

### 4.2 WorkManager Job Chain

```kotlin
// After audio recording completes: short audio → one Gemma call; long → STT then Gemma on text
val unifiedAnalysis = OneTimeWorkRequestBuilder<UnifiedAnalysisWorker>()
    .setInputData(workDataOf("audio_path" to audioPath, "memory_id" to memoryId))
    .build()

val storeResults = OneTimeWorkRequestBuilder<StoreResultsWorker>()
    .build()

val embeddings = OneTimeWorkRequestBuilder<EmbeddingWorker>()
    .build()

val chainDetection = OneTimeWorkRequestBuilder<ChainDetectionWorker>()
    .build()

WorkManager.getInstance(context)
    .beginWith(unifiedAnalysis)     // Gemma: native audio if ≤30s, else text after STT; then split, NER, meaning
    .then(storeResults)             // Save to Room: entities, people, actions, timeline
    .then(embeddings)               // EmbeddingGemma: semantic search vector
    .then(chainDetection)           // Detect connections + conflicts
    .enqueue()
```

### 4.3 AI Processing Pipeline (Detail — see AI-PIPELINE.md v5)

```
Input: Raw text from transcription

Step 1: UNIFIED LLM ANALYSIS (Gemma 4 E2B, single inference call)
├── One structured prompt with text + current date + known people
├── LLM returns JSON with ALL of the following:
│   ├── Stream splitting (segments, if multi-topic)
│   ├── Categorization (10 categories)
│   ├── Entity extraction (people, places, amounts, products, orgs)
│   ├── Date/time resolution (any language, relative → absolute)
│   ├── Intent classification
│   ├── Action extraction + urgency
│   ├── Sentiment detection
│   └── Follow-up suggestions
├── JSON validation + repair
└── Output: AiAnalysisResult (structured data class)

Step 2: STORE RESULTS
├── Create child memories (if multi-segment split)
├── Create entities in DB
├── Create/link people in DB
├── Create timeline_events for dates
├── Create action_items
├── Schedule reminders for time-sensitive items
└── Remove "Analyzing..." badge from memory card

Step 3: EMBEDDING GENERATION (separate model)
├── EmbeddingGemma (or MiniLM fallback) inference
└── Output: Float[384-768] vector

Step 4: STORAGE
├── Insert memory + entities + timeline events
├── Update FTS5 index
├── Store embedding vector
├── Check for memory chains (similarity to recent memories)
└── Check for conflicts (entity overlap with different values)

Step 5: NOTIFICATION CHECK
├── If reminder needed → schedule via AlarmManager
├── If chain detected → queue for user notification
└── If conflict detected → queue for user review
```

---

## 5. Cloud API Design (Pro Tier)

### 5.1 Endpoints (Cloudflare Workers)

```
POST   /api/auth/register          # Create account
POST   /api/auth/login             # Login (returns JWT)
POST   /api/auth/refresh           # Refresh token

POST   /api/sync/push              # Push local changes to cloud
GET    /api/sync/pull?since=<ts>   # Pull changes since timestamp
POST   /api/sync/conflict          # Report sync conflict

POST   /api/ai/enhance             # Cloud-enhanced AI processing
POST   /api/ai/chat                # Conversational assistant
POST   /api/ai/digest              # Generate weekly digest

POST   /api/media/upload           # Upload audio/photo to R2
GET    /api/media/:id              # Download media from R2
```

### 5.2 Sync Strategy

- **Conflict resolution:** Last-write-wins with conflict log
- **Sync unit:** Individual memory (not bulk)
- **Sync trigger:** On memory save (if online) + periodic background sync
- **Offline queue:** Local changes queued in `sync_queue` table, processed when online
- **Bandwidth optimization:** Only sync metadata + text; media optional (user choice)

---

## 6. Security Architecture

### 6.1 On-Device Security

| Feature | Implementation |
|---------|---------------|
| App lock | BiometricPrompt API (fingerprint/face) |
| Data encryption | SQLCipher for Room database (AES-256) |
| File encryption | Android Keystore + AES for audio/photo files |
| Memory protection | `FLAG_SECURE` on sensitive screens |
| Backup exclusion | `android:allowBackup="false"` for sensitive data |

### 6.2 Cloud Security (Pro)

| Feature | Implementation |
|---------|---------------|
| Auth | Supabase Auth with JWT |
| Transport | HTTPS/TLS 1.3 only |
| API auth | Bearer token in Authorization header |
| Data at rest | Turso/Supabase encryption at rest |
| Media | R2 with signed URLs (time-limited access) |

### 6.3 Privacy Defaults

- Cloud sync: OFF by default (user must opt-in)
- Analytics: NONE (no tracking, no telemetry)
- Crash reporting: Optional, anonymized
- Data sharing: NEVER

---

## 7. Testing Strategy

### 7.1 Testing Pyramid

```
           ┌──────────┐
          │ UI Tests  │  (5%) — Critical flows only
         ┌┴──────────┴┐
        │ Integration  │  (20%) — DB + Repository + UseCase
       ┌┴──────────────┴┐
      │   Unit Tests     │  (75%) — ViewModels, UseCases, ML, Parsers
     └──────────────────┘
```

### 7.2 Testing Approach

| Layer | Test type | Framework | What to test |
|-------|-----------|-----------|-------------|
| ViewModel | Unit | JUnit5 + MockK + Turbine | State transitions, event handling |
| UseCase | Unit | JUnit5 + MockK | Business logic, edge cases |
| Repository | Integration | JUnit5 + Room in-memory DB | DB operations, queries |
| AI Pipeline | Unit | JUnit5 | Prompt validation, JSON schema conformance |
| Gemma 4 Integration | Integration | JUnit5 + LiteRT-LM | Model loading, inference, function call output |
| Meaning Engine | Integration | JUnit5 + MockAiEngine | Intent + action extraction via mock AI |
| Compose UI | UI | Compose Test | Critical user flows |
| Room Migrations | Instrumented | AndroidX Test | Every migration path |

---

## 8. Build & CI Configuration

### 8.1 Gradle Setup

```kotlin
// libs.versions.toml — version catalog
[versions]
kotlin = "2.0.21"
compose-bom = "2025.05.00"
room = "2.6.1"
hilt = "2.51.1"
ktor = "3.0.3"
work = "2.9.1"
litert = "1.0.0"

[libraries]
# Compose
compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "compose-bom" }
# Room
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
# Hilt
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-compiler", version.ref = "hilt" }
# WorkManager
work-runtime = { group = "androidx.work", name = "work-runtime-ktx", version.ref = "work" }
# ML
litert-lm = { group = "com.google.ai.edge", name = "litert-lm", version.ref = "litert" }
mlkit-text = { group = "com.google.mlkit", name = "text-recognition", version = "16.0.1" }
```

### 8.2 Build Variants

| Variant | Features | AI Backend | Cloud |
|---------|----------|-----------|-------|
| `debug` | All features | On-device + mock cloud | Mock API |
| `release` | All features | On-device + real cloud | Production |
| `freeRelease` | Free tier only | On-device only | None |

---

*This architecture is designed for a solo developer using AI-assisted development (Cursor + Opus). Every decision prioritizes: (1) on-device first, (2) low cost, (3) AI-friendly code structure, (4) progressive enhancement.*
