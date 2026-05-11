# External Processing Integration Report

## Memory AI — Groq Cloud Processing via groupResume Pattern

**Date:** 2026-04-27  
**Status:** Planning / Pre-Implementation  
**Source Reference:** `\\wsl.localhost\Ubuntu\home\julio\projetos\groupResume`  
**Target:** `d:\Projects\MemoryA` (Memory AI Android App)

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [groupResume Architecture Analysis](#2-groupresume-architecture-analysis)
3. [Memory AI Current Architecture](#3-memory-ai-current-architecture)
4. [Gap Analysis: Local vs Cloud Processing](#4-gap-analysis-local-vs-cloud-processing)
5. [Integration Strategy](#5-integration-strategy)
6. [API Endpoints to Replicate](#6-api-endpoints-to-replicate)
7. [Android Implementation Plan](#7-android-implementation-plan)
8. [Data Models & Contracts](#8-data-models--contracts)
9. [Network Layer Architecture](#9-network-layer-architecture)
10. [Processing Engine Switching (Gemma ↔ Groq)](#10-processing-engine-switching-gemma--groq)
11. [Security & API Key Management](#11-security--api-key-management)
12. [Error Handling & Retry Strategy](#12-error-handling--retry-strategy)
13. [Migration Path (Phased Rollout)](#13-migration-path-phased-rollout)
14. [File-by-File Implementation Guide](#14-file-by-file-implementation-guide)
15. [Dependencies to Add](#15-dependencies-to-add)
16. [Testing Strategy](#16-testing-strategy)
17. [Cost & Performance Comparison](#17-cost--performance-comparison)
18. [Risks & Mitigations](#18-risks--mitigations)
19. [Open Questions](#19-open-questions)

---

## 1. Executive Summary

The **groupResume** project is a PWA that processes WhatsApp exports and audio through **Groq Cloud APIs** (LLaMA models + Whisper). It uses a **Vercel serverless backend** as a proxy to Groq, keeping API keys server-side.

**Memory AI** currently processes memories **100% on-device** using:
- **Gemma 4 E2B** (on-device LLM) for text analysis/categorization
- **Whisper** (on-device) for audio transcription
- **ML Kit** for OCR

This report details how to integrate **Groq cloud processing** into Memory AI as an **alternative/complement** to on-device processing, following the proven patterns from groupResume.

### Key Benefits of Integration
- **Faster processing**: Groq inference is ~1-3 seconds vs 5-15 seconds on-device
- **No model download required**: Users can start immediately without downloading 2GB+ models
- **Better quality**: `llama-3.3-70b-versatile` and `llama-4-scout-17b-16e` significantly outperform on-device Gemma
- **Audio transcription**: Groq Whisper (`whisper-large-v3-turbo`) is faster and more accurate than on-device Whisper
- **Fallback**: If on-device models fail or are not downloaded, cloud processing provides a safety net

### Architecture Decision
The recommended approach is a **hybrid architecture**: cloud processing as the **primary engine** with on-device Gemma as **offline fallback**. This mirrors groupResume's cloud-first approach while preserving Memory AI's offline capability.

---

## 2. groupResume Architecture Analysis

### 2.1 Technology Stack

| Layer | Technology |
|-------|-----------|
| Frontend | Static HTML/JS PWA |
| Backend | Vercel serverless functions (Node.js + TypeScript) |
| AI Provider | **Groq Cloud API** (`groq-sdk ^0.5.0`) |
| LLM Models | `llama-3.1-8b-instant`, `llama-3.3-70b-versatile`, `llama-4-scout-17b-16e-instruct` |
| Speech-to-Text | `whisper-large-v3-turbo` (via Groq) |
| Auth | API key server-side only (`GROQ_API_KEY` env var) |

### 2.2 API Endpoints (Complete)

| Endpoint | Method | Purpose | Input | Output |
|----------|--------|---------|-------|--------|
| `/api/upload` | POST | Parse WhatsApp .txt/.zip | `multipart/form-data` (file) | `{ messagesByDate, dates, totalMessages }` |
| `/api/summarize` | POST | Summarize messages | `{ messages[], level, privacy, model, isPartial }` | `{ summary, stats }` |
| `/api/merge` | POST | Merge partial summaries | `{ summaries[], level, privacy }` | `{ summary, stats }` |
| `/api/transcribe` | POST | Transcribe audio | `multipart/form-data` (audio) | `{ transcription, stats }` |
| `/api/summarize-audio` | POST | Summarize transcription | `{ transcription, level }` | `{ summary }` |
| `/api/audio-chat` | POST | Chat with context | `{ transcription, messages[] }` | `{ content, tokensUsed }` |
| `/api/analyze-group` | POST | Analyze group dynamics | `{ messages[], style, privacy }` | `{ analysis, vibeScore, stats }` |

### 2.3 Groq Model Selection Strategy

groupResume uses a **tiered model** approach based on task complexity:

```
FAST    → llama-3.1-8b-instant        (6K TPM, 80 msgs/chunk)   — merge, audio-chat
BALANCED→ llama-3.3-70b-versatile     (12K TPM, 120 msgs/chunk) — default summaries
POWERFUL→ llama-4-scout-17b-16e       (30K TPM, 250 msgs/chunk) — best quality, group analysis
```

### 2.4 Data Flow Patterns

**Text Processing:**
```
Client → POST /api/summarize (messages chunk) → Groq LLM → summary
         ↓ (if multiple chunks)
         POST /api/merge (partial summaries) → Groq LLM → final summary
```

**Audio Processing:**
```
Client → POST /api/transcribe (audio file) → Groq Whisper → transcription
         ↓
         POST /api/summarize-audio (transcription) → Groq LLM → summary
         ↓ (optional)
         POST /api/audio-chat (context + messages) → Groq LLM → response
```

### 2.5 Prompt Engineering Patterns

groupResume uses structured prompts with:
- **System prompt**: Role definition + formatting instructions + privacy rules
- **User prompt**: Actual content (messages or transcription)
- **Temperature**: 0.3 for summaries (consistent), 0.5 for chat, 0.8 for creative analysis
- **Max tokens**: Tiered by level (150→700 for summaries, up to 4000 for clean transcription)
- **Language**: All prompts are in Portuguese Brazilian

**Key prompt template (summarize):**
```
System: Você é um assistente que resume conversas de grupo do WhatsApp em português brasileiro.
{LEVEL_PROMPT}  // e.g., "Faça um resumo DETALHADO dos assuntos."
{PRIVACY_NOTE}  // e.g., "Mencione nomes apenas quando importante."
{PARTIAL_NOTE}  // "Este é uma PARTE da conversa. Resuma esta parte." (if chunked)
Organize por temas. Use markdown.

User: Resuma:\n\n{MESSAGES_TEXT}
```

### 2.6 Error Handling Pattern

```typescript
// Rate limit detection (429)
if (errorMessage.includes('rate') || errorMessage.includes('429')) {
    res.status(429).json({ error: errorMessage });
}
// Client-side: localStorage-based cooldown timer
if (isRateLimitActive()) { showCooldownBanner(); }
```

### 2.7 Chunking Strategy

groupResume chunks large inputs to stay within Groq's TPM (tokens per minute) limits:

| Model | Max Messages/Chunk | TPM Limit |
|-------|--------------------|-----------|
| fast (8b) | 80 | 6K |
| balanced (70b) | 120 | 12K |
| powerful (scout) | 250 | 30K |

When input exceeds chunk size:
1. Split into chunks of `MAX_MESSAGES` size
2. Summarize each chunk independently (`isPartial = true`)
3. Merge all partial summaries via `/api/merge`
4. Client handles batching/retry with timeout splits

---

## 3. Memory AI Current Architecture

### 3.1 Processing Pipeline

```
Memory Captured (text/voice/photo)
    ↓
UnifiedAnalysisWorker (WorkManager)
    ↓ (if voice)
    WhisperTranscriber (on-device) → raw text
    ↓ (if photo)  
    ML Kit OCR → raw text
    ↓
AiAnalysisEngine.analyze(AiInput.Memory)
    ↓
DelegatingAiAnalysisEngine
    ├── GemmaAiAnalysisEngine (if Gemma ready)
    └── MockAiAnalysisEngine (fallback)
    ↓
AiAnalysisResult
    ├── transcription
    ├── segments[] (category, urgency, entities, actions, dates)
    ├── isSingleTopic
    └── summary
    ↓
Persist to Room DB (MemoryEntity, ActionItemEntity, EntityEntity, TimelineEventEntity)
```

### 3.2 Key Interfaces

**`AiAnalysisEngine`** — The pluggable analysis contract:
```kotlin
// File: app/src/main/java/com/memoryai/ai/contract/AiAnalysisEngine.kt
interface AiAnalysisEngine {
    suspend fun analyze(input: AiInput): AiAnalysisResult
    fun isAvailable(): Boolean
}
```

**`AiInput.Memory`** — Input data class:
```kotlin
// File: app/src/main/java/com/memoryai/ai/contract/AiInput.kt
sealed class AiInput {
    data class Memory(
        val text: String?,
        val audioPath: String?,
        val memoryId: String,
        val currentDateIso: String,
        val knownPeople: List<String>,
        val preferredLanguage: String? = null
    ) : AiInput()
}
```

**`AiAnalysisResult`** — Rich structured output:
```kotlin
// File: app/src/main/java/com/memoryai/ai/contract/AiAnalysisResult.kt
data class AiAnalysisResult(
    val transcription: String?,
    val segments: List<AnalyzedSegment>,
    val isSingleTopic: Boolean,
    val summary: String
)

data class AnalyzedSegment(
    val text: String,
    val category: MemoryCategory,        // task, idea, person, event, health, financial, etc.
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
```

### 3.3 DI Wiring (Current)

```kotlin
// File: app/src/main/java/com/memoryai/di/AiModule.kt
@Module @InstallIn(SingletonComponent::class)
object AiModule {
    @Provides @Singleton
    fun provideAiAnalysisEngine(
        modelManager: ModelManager,
        gemmaEngine: GemmaAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine
    ): AiAnalysisEngine {
        return DelegatingAiAnalysisEngine(modelManager, gemmaEngine, mockEngine)
    }
}

class DelegatingAiAnalysisEngine(...) : AiAnalysisEngine {
    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        return if (modelManager.isGemmaReady) {
            gemmaEngine.analyze(input)
        } else {
            mockEngine.analyze(input)
        }
    }
}
```

### 3.4 What Memory AI Does NOT Have (Yet)

- No network/HTTP client library (no Retrofit, no OkHttp explicit dependency)
- No cloud API integration
- No API key management
- No online/offline toggle
- No cloud transcription option
- No server-side proxy for API keys

---

## 4. Gap Analysis: Local vs Cloud Processing

| Feature | Memory AI (Local) | groupResume (Cloud) | Gap |
|---------|-------------------|---------------------|-----|
| Text Categorization | Gemma on-device (JSON prompt) | N/A (groupResume doesn't categorize) | **Memory AI is ahead** — need to add categorization prompt for Groq |
| Text Summarization | Gemma (basic summary field) | Groq LLM (4 detail levels) | groupResume is richer — adopt multi-level summaries |
| Audio Transcription | Whisper on-device (.wav/.m4a) | Groq Whisper (`whisper-large-v3-turbo`) | Groq is faster/better — add as primary option |
| Entity Extraction | Gemma (people, amounts, dates) | N/A | **Memory AI is ahead** — need to replicate in Groq prompt |
| Action Items | Gemma (actions with status/assignee) | N/A | **Memory AI is ahead** — need to replicate in Groq prompt |
| Chat with Context | N/A (Memory AI has assistant but not context-grounded) | Groq audio-chat (context-grounded) | Adopt groupResume's grounded chat pattern |
| Chunking | Gemma splits by sentences (800 char threshold) | HTTP-level chunking (80-250 msgs) | Different paradigm — cloud uses HTTP chunking |
| Offline Support | Full offline | Requires internet | **Hybrid needed** — cloud primary, local fallback |
| Model Downloads | 2GB+ required before first use | None required | **Major UX win** for cloud-first |
| Processing Speed | 5-15s on-device | 1-3s cloud | Cloud is 5-10x faster |
| Privacy | 100% on-device | Data sent to Groq servers | Need privacy setting/opt-in |
| Cost | Free (after model download) | Groq API usage (currently free tier) | Monitor Groq pricing |

---

## 5. Integration Strategy

### 5.1 Recommended Architecture: Hybrid Cloud-First

```
┌─────────────────────────────────────────────────┐
│              DelegatingAiAnalysisEngine          │
│                                                   │
│  ┌───────────┐    ┌──────────┐    ┌──────────┐  │
│  │   Groq    │    │  Gemma   │    │  Mock    │  │
│  │  Engine   │ ←→ │  Engine  │ ←→ │  Engine  │  │
│  │ (primary) │    │(fallback)│    │(fallback)│  │
│  └───────────┘    └──────────┘    └──────────┘  │
│       ↓                ↓                          │
│  ┌───────────┐    ┌──────────┐                   │
│  │  Groq     │    │ On-device│                   │
│  │  Cloud    │    │ Gemma/   │                   │
│  │  API      │    │ Whisper  │                   │
│  └───────────┘    └──────────┘                   │
└─────────────────────────────────────────────────┘
```

### 5.2 Decision Flow

```
User captures memory
    ↓
Is network available?
    ├── YES → Is "cloud processing" enabled in settings?
    │   ├── YES → Use GroqAiAnalysisEngine
    │   │   ├── Success → Done
    │   │   └── Failure (429/500) → Fallback to GemmaAiAnalysisEngine
    │   └── NO → Use GemmaAiAnalysisEngine (user prefers privacy)
    └── NO → Use GemmaAiAnalysisEngine (offline mode)
            ├── Gemma ready → Process locally
            └── Gemma not ready → MockAiAnalysisEngine (basic categorization)
```

### 5.3 Backend Proxy Options

The Groq API key must **never** be embedded in the Android app. Options:

| Option | Pros | Cons | Recommendation |
|--------|------|------|----------------|
| **A: Vercel serverless (like groupResume)** | Proven pattern, free tier, easy deploy | Another service to maintain | **Recommended for MVP** |
| **B: Direct Groq from device (API key in app)** | No backend needed | Insecure, key extractable | **Not recommended** |
| **C: Firebase Cloud Functions** | Integrated with Android ecosystem | More setup, potential cost | Good alternative |
| **D: User provides own API key** | No backend needed, user controls cost | Poor UX, complex setup | Power-user option only |

**Recommended approach:** Start with **Option A** (Vercel, reusing groupResume's backend code) and add **Option D** as an advanced settings toggle.

---

## 6. API Endpoints to Replicate

For Memory AI, we need a **subset** of groupResume's endpoints, adapted to our data model:

### 6.1 Required Endpoints

| Endpoint | Purpose in Memory AI | Based on groupResume |
|----------|---------------------|---------------------|
| `POST /api/analyze-memory` | Categorize + extract entities + actions | NEW (combines groupResume's prompt style with Memory AI's schema) |
| `POST /api/transcribe` | Cloud Whisper for voice notes | Direct reuse from `api/transcribe.ts` |
| `POST /api/chat` | Context-grounded assistant | Adapted from `api/audio-chat.ts` |

### 6.2 New Endpoint: `POST /api/analyze-memory`

This is the **core endpoint** — it replaces on-device Gemma processing. It must return the same structured JSON that `GemmaAiAnalysisEngine` expects.

**Request:**
```json
{
  "text": "Preciso pagar a conta de luz até sexta. R$ 350.",
  "language": "pt-BR",
  "date": "2026-04-27"
}
```

**Response (must match AiAnalysisResult schema):**
```json
{
  "transcription": "Preciso pagar a conta de luz até sexta. R$ 350.",
  "is_single_topic": true,
  "summary": "Conta de luz pendente - R$ 350 até sexta",
  "segments": [
    {
      "text": "Preciso pagar a conta de luz até sexta. R$ 350.",
      "category": "financial",
      "category_confidence": 0.95,
      "secondary_category": "task",
      "intent": "track_action",
      "urgency": "medium",
      "sentiment": "neutral",
      "actions": [
        {
          "text": "Pagar conta de luz",
          "verb": "pagar",
          "status": "pending",
          "assigned_to": null,
          "due_date": "2026-05-02"
        }
      ],
      "entities": {
        "people": [],
        "places": [],
        "amounts": ["R$ 350"],
        "products": [],
        "organizations": []
      },
      "dates": [
        {
          "original_text": "até sexta",
          "resolved_date": "2026-05-02",
          "resolved_time": null,
          "is_all_day": true,
          "reminder_suggested": true
        }
      ],
      "follow_up_suggestions": ["Verificar se o pagamento foi feito"]
    }
  ]
}
```

### 6.3 Serverless Function: `api/analyze-memory.ts`

```typescript
import type { VercelRequest, VercelResponse } from '@vercel/node';
import Groq from 'groq-sdk';

const groq = new Groq({ apiKey: process.env.GROQ_API_KEY });
const MODEL = 'meta-llama/llama-4-scout-17b-16e-instruct';

interface AnalyzeMemoryRequest {
  text: string;
  language?: string;
  date?: string;
}

export default async function handler(req: VercelRequest, res: VercelResponse): Promise<void> {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

  if (req.method === 'OPTIONS') { res.status(200).end(); return; }
  if (req.method !== 'POST') { res.status(405).json({ error: 'Method not allowed' }); return; }

  try {
    const { text, language = 'pt-BR', date } = req.body as AnalyzeMemoryRequest;
    if (!text || typeof text !== 'string') {
      res.status(400).json({ error: 'Missing or invalid text' });
      return;
    }

    const today = date || new Date().toISOString().slice(0, 10);
    const lang = language || 'same language as the note';

    const systemPrompt = `Classify this note. Return ONLY valid JSON, no extra text.
Categories: task,idea,person,event,health,financial,shopping,location,learning,general
financial=money/payments/bills/investments/salary/expenses/budget
health=medical/fitness/symptoms/medication/exercise
shopping=grocery lists/items to buy/products
learning=studying/courses/books/tutorials
task=todos/errands/deadlines/assignments
event=meetings/appointments/conferences
person=about a specific person/contact
idea=creative concepts/brainstorms
location=places/travel/addresses
general=ONLY if nothing else fits
Do NOT split notes about the same topic. 1 segment per note.
Split ONLY if truly different topics exist (max 3 segments).
Language: ${lang}. Date: ${today}
{"transcription":"<text>","is_single_topic":true,"summary":"<1 line>","segments":[{"text":"...","category":"financial","category_confidence":0.9,"urgency":"medium","sentiment":"neutral","intent":"track_action","actions":[{"text":"...","verb":"...","status":"pending","assigned_to":null,"due_date":null}],"entities":{"people":[],"places":[],"amounts":["R$ 350"],"products":[],"organizations":[]},"dates":[{"original_text":"...","resolved_date":"YYYY-MM-DD","resolved_time":null,"is_all_day":true,"reminder_suggested":false}],"follow_up_suggestions":[]}]}`;

    const completion = await groq.chat.completions.create({
      model: MODEL,
      messages: [
        { role: 'system', content: systemPrompt },
        { role: 'user', content: `Note: "${text.slice(0, 4000)}"` }
      ],
      max_tokens: 800,
      temperature: 0.3,
    });

    const raw = completion.choices[0]?.message?.content || '';
    
    // Try to parse and validate JSON
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) {
      res.status(500).json({ error: 'Model did not return valid JSON' });
      return;
    }

    const parsed = JSON.parse(jsonMatch[0]);
    res.status(200).json(parsed);
  } catch (err: unknown) {
    console.error('Analyze memory error:', err);
    const errorMessage = err instanceof Error ? err.message : String(err);
    if (errorMessage.includes('rate') || errorMessage.includes('429')) {
      res.status(429).json({ error: errorMessage });
      return;
    }
    res.status(500).json({ error: 'Failed to analyze memory' });
  }
}
```

---

## 7. Android Implementation Plan

### 7.1 New Files to Create

```
app/src/main/java/com/memoryai/
├── ai/
│   └── contract/
│       └── GroqAiAnalysisEngine.kt          ← NEW: Cloud AI engine
├── core/
│   ├── network/
│   │   ├── GroqApiService.kt                ← NEW: Retrofit interface
│   │   ├── GroqApiModels.kt                 ← NEW: Request/Response DTOs
│   │   └── NetworkModule.kt                 ← NEW: Hilt DI for network
│   └── ai/
│       └── GroqWhisperTranscriber.kt        ← NEW: Cloud transcription
├── di/
│   └── AiModule.kt                          ← MODIFY: Add GroqEngine to delegation
├── features/
│   └── settings/
│       └── ui/SettingsScreen.kt             ← MODIFY: Add processing mode toggle
└── core/
    └── datastore/
        └── UserPreferences.kt               ← MODIFY: Add processing mode preference
```

### 7.2 `GroqApiService.kt` — Retrofit Interface

```kotlin
package com.memoryai.core.network

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.*

interface GroqApiService {

    @POST("api/analyze-memory")
    suspend fun analyzeMemory(
        @Body request: AnalyzeMemoryRequest
    ): Response<AnalyzeMemoryResponse>

    @Multipart
    @POST("api/transcribe")
    suspend fun transcribeAudio(
        @Part audio: MultipartBody.Part
    ): Response<TranscribeResponse>

    @POST("api/chat")
    suspend fun chat(
        @Body request: ChatRequest
    ): Response<ChatResponse>
}
```

### 7.3 `GroqApiModels.kt` — DTOs

```kotlin
package com.memoryai.core.network

import com.google.gson.annotations.SerializedName

// === Request DTOs ===

data class AnalyzeMemoryRequest(
    val text: String,
    val language: String? = null,
    val date: String? = null
)

data class ChatRequest(
    val transcription: String,
    val messages: List<ChatMessageDto>
)

data class ChatMessageDto(
    val role: String,  // "user" or "assistant"
    val content: String
)

// === Response DTOs ===

data class AnalyzeMemoryResponse(
    val transcription: String?,
    @SerializedName("is_single_topic") val isSingleTopic: Boolean,
    val summary: String,
    val segments: List<SegmentDto>
)

data class SegmentDto(
    val text: String,
    val category: String,
    @SerializedName("category_confidence") val categoryConfidence: Float,
    @SerializedName("secondary_category") val secondaryCategory: String?,
    val intent: String?,
    val urgency: String?,
    val sentiment: String?,
    val actions: List<ActionDto>?,
    val entities: EntitiesDto?,
    val dates: List<DateDto>?,
    @SerializedName("follow_up_suggestions") val followUpSuggestions: List<String>?
)

data class ActionDto(
    val text: String,
    val verb: String?,
    val status: String?,
    @SerializedName("assigned_to") val assignedTo: String?,
    @SerializedName("due_date") val dueDate: String?
)

data class EntitiesDto(
    val people: List<String>?,
    val places: List<String>?,
    val amounts: List<String>?,
    val products: List<String>?,
    val organizations: List<String>?
)

data class DateDto(
    @SerializedName("original_text") val originalText: String,
    @SerializedName("resolved_date") val resolvedDate: String,
    @SerializedName("resolved_time") val resolvedTime: String?,
    @SerializedName("is_all_day") val isAllDay: Boolean,
    @SerializedName("reminder_suggested") val reminderSuggested: Boolean
)

data class TranscribeResponse(
    val transcription: String,
    val stats: TranscribeStats?
)

data class TranscribeStats(
    val audioDuration: Int?,
    val wordCount: Int?,
    val fileSizeMB: Float?,
    val transcribeTimeMs: Int?,
    val whisperModel: String?
)

data class ChatResponse(
    val content: String,
    val tokensUsed: Int?
)
```

### 7.4 `NetworkModule.kt` — Hilt DI

```kotlin
package com.memoryai.core.network

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    private const val BASE_URL = "https://your-vercel-app.vercel.app/"

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BODY
            })
            .build()
    }

    @Provides
    @Singleton
    fun provideRetrofit(okHttpClient: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }

    @Provides
    @Singleton
    fun provideGroqApiService(retrofit: Retrofit): GroqApiService {
        return retrofit.create(GroqApiService::class.java)
    }
}
```

### 7.5 `GroqAiAnalysisEngine.kt` — Cloud Engine

```kotlin
package com.memoryai.ai.contract

import android.util.Log
import com.memoryai.core.model.*
import com.memoryai.core.network.*
import java.time.Instant
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GroqAiAnalysisEngine @Inject constructor(
    private val apiService: GroqApiService
) : AiAnalysisEngine {

    override fun isAvailable(): Boolean = true // Available when network is present

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val memory = input as AiInput.Memory
        val text = memory.text?.trim().orEmpty()

        if (text.isBlank()) {
            return buildEmptyResult()
        }

        val request = AnalyzeMemoryRequest(
            text = text,
            language = memory.preferredLanguage,
            date = memory.currentDateIso.take(10)
        )

        val response = apiService.analyzeMemory(request)

        if (!response.isSuccessful) {
            val code = response.code()
            val errorBody = response.errorBody()?.string()
            Log.e(TAG, "API error $code: $errorBody")
            throw GroqApiException(code, errorBody ?: "Unknown error")
        }

        val body = response.body() ?: throw GroqApiException(0, "Empty response body")
        return mapToAiAnalysisResult(body, text)
    }

    private fun mapToAiAnalysisResult(
        dto: AnalyzeMemoryResponse,
        originalText: String
    ): AiAnalysisResult {
        return AiAnalysisResult(
            transcription = dto.transcription,
            segments = dto.segments.map { mapSegment(it, originalText) },
            isSingleTopic = dto.isSingleTopic,
            summary = dto.summary
        )
    }

    private fun mapSegment(dto: SegmentDto, fallbackText: String): AnalyzedSegment {
        return AnalyzedSegment(
            text = dto.text.ifBlank { fallbackText },
            category = MemoryCategory.entries.find { it.jsonKey == dto.category.lowercase() }
                ?: MemoryCategory.GENERAL,
            categoryConfidence = dto.categoryConfidence.coerceIn(0f, 1f),
            secondaryCategory = dto.secondaryCategory?.let { sc ->
                MemoryCategory.entries.find { it.jsonKey == sc.lowercase() }
            },
            intent = dto.intent ?: MemoryIntent.REMEMBER_INFO.jsonKey,
            urgency = Urgency.entries.find { it.jsonKey == (dto.urgency ?: "none").lowercase() }
                ?: Urgency.NONE,
            sentiment = Sentiment.entries.find { it.jsonKey == (dto.sentiment ?: "neutral").lowercase() }
                ?: Sentiment.NEUTRAL,
            actions = dto.actions?.map { mapAction(it) } ?: emptyList(),
            entities = mapEntities(dto.entities),
            dates = dto.dates?.map { mapDate(it) } ?: emptyList(),
            followUpSuggestions = dto.followUpSuggestions ?: emptyList()
        )
    }

    private fun mapAction(dto: ActionDto): ExtractedAction {
        return ExtractedAction(
            text = dto.text,
            verb = dto.verb ?: "",
            status = ActionStatus.fromJson(dto.status ?: "pending"),
            assignee = dto.assignedTo,
            dueDate = dto.dueDate
        )
    }

    private fun mapEntities(dto: EntitiesDto?): List<EntityExtraction> {
        if (dto == null) return emptyList()
        val result = mutableListOf<EntityExtraction>()
        dto.people?.forEach { result.add(EntityExtraction(EntityType.PERSON, it, null, null, 1f)) }
        dto.places?.forEach { result.add(EntityExtraction(EntityType.PLACE, it, null, null, 1f)) }
        dto.amounts?.forEach { result.add(EntityExtraction(EntityType.AMOUNT, it, null, null, 1f)) }
        dto.products?.forEach { result.add(EntityExtraction(EntityType.PRODUCT, it, null, null, 1f)) }
        dto.organizations?.forEach { result.add(EntityExtraction(EntityType.ORGANIZATION, it, null, null, 1f)) }
        return result
    }

    private fun mapDate(dto: DateDto): ResolvedDate {
        return ResolvedDate(
            originalText = dto.originalText,
            resolvedDate = dto.resolvedDate,
            resolvedTime = dto.resolvedTime,
            isAllDay = dto.isAllDay,
            reminderSuggested = dto.reminderSuggested
        )
    }

    private fun buildEmptyResult(): AiAnalysisResult {
        return AiAnalysisResult(
            transcription = null,
            segments = listOf(
                AnalyzedSegment(
                    text = "", category = MemoryCategory.GENERAL,
                    categoryConfidence = 0f, secondaryCategory = null,
                    intent = MemoryIntent.REMEMBER_INFO.jsonKey,
                    urgency = Urgency.NONE, sentiment = Sentiment.NEUTRAL,
                    actions = emptyList(), entities = emptyList(),
                    dates = emptyList(), followUpSuggestions = emptyList()
                )
            ),
            isSingleTopic = true,
            summary = ""
        )
    }

    companion object {
        private const val TAG = "GroqEngine"
    }
}

class GroqApiException(val httpCode: Int, message: String) : Exception(message)
```

---

## 8. Data Models & Contracts

### 8.1 Contract Compatibility Matrix

The **key insight** is that `GroqAiAnalysisEngine` must produce the exact same `AiAnalysisResult` structure as `GemmaAiAnalysisEngine`. This means the Groq prompt must be engineered to return JSON in the same schema.

| Field | Gemma Output | Groq Must Output | Notes |
|-------|-------------|-------------------|-------|
| `transcription` | Original text | Original text | Pass-through |
| `is_single_topic` | Boolean | Boolean | Same |
| `summary` | 1-line summary | 1-line summary | Same |
| `segments[].category` | One of 10 categories | Same 10 categories | **Prompt must enforce** |
| `segments[].category_confidence` | 0.0–1.0 | 0.0–1.0 | Same |
| `segments[].urgency` | none/low/medium/high/critical | Same values | **Prompt must enforce** |
| `segments[].sentiment` | positive/neutral/negative/mixed | Same values | **Prompt must enforce** |
| `segments[].intent` | remember_info/track_action/etc. | Same values | **Prompt must enforce** |
| `segments[].actions[]` | text, verb, status, assignee, due_date | Same structure | Same |
| `segments[].entities` | people, places, amounts, products, orgs | Same structure | Same |
| `segments[].dates[]` | original_text, resolved_date, etc. | Same structure | Same |

### 8.2 Processing Mode Enum

```kotlin
enum class ProcessingMode(val jsonKey: String) {
    CLOUD("cloud"),           // Groq API (primary recommendation)
    ON_DEVICE("on_device"),   // Gemma + Whisper local
    HYBRID("hybrid"),         // Cloud first, local fallback
    AUTO("auto");             // Auto-detect based on conditions
}
```

---

## 9. Network Layer Architecture

### 9.1 Connectivity Detection

```kotlin
@Singleton
class ConnectivityManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val isOnline: Boolean
        get() {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) 
                as android.net.ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val capabilities = cm.getNetworkCapabilities(network) ?: return false
            return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }
}
```

### 9.2 Timeout Configuration

Based on groupResume's Vercel config:

| Endpoint | Connect | Read | Write | Reason |
|----------|---------|------|-------|--------|
| `/api/analyze-memory` | 15s | 15s | 15s | LLM inference ~2-5s |
| `/api/transcribe` | 15s | 60s | 60s | Audio upload + Whisper ~10-20s |
| `/api/chat` | 15s | 15s | 15s | Chat response ~2-3s |

---

## 10. Processing Engine Switching (Gemma ↔ Groq)

### 10.1 Updated DelegatingAiAnalysisEngine

```kotlin
class DelegatingAiAnalysisEngine(
    private val modelManager: ModelManager,
    private val groqEngine: GroqAiAnalysisEngine,
    private val gemmaEngine: GemmaAiAnalysisEngine,
    private val mockEngine: MockAiAnalysisEngine,
    private val connectivityManager: ConnectivityManager,
    private val userPreferences: UserPreferences
) : AiAnalysisEngine {

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val mode = userPreferences.processingModeFlow.first()

        return when (mode) {
            ProcessingMode.CLOUD -> analyzeCloud(input)
            ProcessingMode.ON_DEVICE -> analyzeLocal(input)
            ProcessingMode.HYBRID -> analyzeHybrid(input)
            ProcessingMode.AUTO -> analyzeAuto(input)
        }
    }

    private suspend fun analyzeCloud(input: AiInput): AiAnalysisResult {
        if (!connectivityManager.isOnline) {
            Log.w(TAG, "Cloud requested but offline, falling back to local")
            return analyzeLocal(input)
        }
        return try {
            groqEngine.analyze(input)
        } catch (e: GroqApiException) {
            Log.w(TAG, "Groq API error (${e.httpCode}), falling back to local")
            analyzeLocal(input)
        }
    }

    private suspend fun analyzeLocal(input: AiInput): AiAnalysisResult {
        return if (modelManager.isGemmaReady) {
            gemmaEngine.analyze(input)
        } else {
            mockEngine.analyze(input)
        }
    }

    private suspend fun analyzeHybrid(input: AiInput): AiAnalysisResult {
        return if (connectivityManager.isOnline) {
            try {
                groqEngine.analyze(input)
            } catch (e: Exception) {
                Log.w(TAG, "Hybrid: cloud failed, trying local", e)
                analyzeLocal(input)
            }
        } else {
            analyzeLocal(input)
        }
    }

    private suspend fun analyzeAuto(input: AiInput): AiAnalysisResult {
        // Auto: prefer cloud if online and models not downloaded
        // prefer local if models are ready (faster for small texts)
        val textLength = (input as? AiInput.Memory)?.text?.length ?: 0
        val preferCloud = connectivityManager.isOnline && 
            (!modelManager.isGemmaReady || textLength > 800)
        
        return if (preferCloud) {
            analyzeHybrid(input)
        } else {
            analyzeLocal(input)
        }
    }

    override fun isAvailable(): Boolean = 
        connectivityManager.isOnline || modelManager.isGemmaReady || mockEngine.isAvailable()

    companion object {
        private const val TAG = "DelegatingEngine"
    }
}
```

### 10.2 Updated AiModule

```kotlin
@Module @InstallIn(SingletonComponent::class)
object AiModule {
    @Provides @Singleton
    fun provideAiAnalysisEngine(
        modelManager: ModelManager,
        groqEngine: GroqAiAnalysisEngine,
        gemmaEngine: GemmaAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine,
        connectivityManager: ConnectivityManager,
        userPreferences: UserPreferences
    ): AiAnalysisEngine {
        return DelegatingAiAnalysisEngine(
            modelManager, groqEngine, gemmaEngine, 
            mockEngine, connectivityManager, userPreferences
        )
    }
}
```

---

## 11. Security & API Key Management

### 11.1 Architecture (From groupResume)

```
Android App  ──HTTP──▶  Vercel Proxy  ──HTTPS──▶  Groq API
(no API key)            (GROQ_API_KEY              (authenticated)
                         in env vars)
```

**Critical rules:**
- API key is **NEVER** stored in the Android app
- API key is **NEVER** sent to the client
- Vercel functions access `process.env.GROQ_API_KEY`
- CORS headers allow requests from the app

### 11.2 Optional: User-Provided Key

For power users who want to use their own Groq key:

```kotlin
// In UserPreferences
val customGroqApiKey: Flow<String?> = dataStore.data.map { it[CUSTOM_API_KEY] }

// In NetworkModule - dynamic base URL
@Provides @Singleton
fun provideGroqApiService(
    okHttpClient: OkHttpClient,
    userPreferences: UserPreferences
): GroqApiService {
    // If user has custom key, call Groq directly
    // Otherwise, use our Vercel proxy
    val baseUrl = runBlocking {
        val customKey = userPreferences.customGroqApiKey.first()
        if (customKey.isNullOrBlank()) VERCEL_BASE_URL else GROQ_DIRECT_BASE_URL
    }
    // ...
}
```

### 11.3 Rate Limiting

Following groupResume's pattern:
- Server returns `429` when Groq rate-limits
- Client stores cooldown timestamp in DataStore
- UI shows appropriate message during cooldown
- Automatic fallback to local processing during rate limit

---

## 12. Error Handling & Retry Strategy

### 12.1 Error Classification

| HTTP Code | Meaning | Action |
|-----------|---------|--------|
| 200 | Success | Parse response |
| 400 | Bad request | Log error, use local engine |
| 429 | Rate limited | Store cooldown, fallback to local |
| 500 | Server error | Retry once, then fallback to local |
| Network error | No connectivity | Use local engine |
| Timeout | Slow network | Retry once with longer timeout, then local |

### 12.2 Retry Logic in Worker

```kotlin
// In UnifiedAnalysisWorker - updated flow:
val result = try {
    aiAnalysisEngine.analyze(input)
} catch (e: GroqApiException) {
    when (e.httpCode) {
        429 -> {
            Log.w(TAG, "Rate limited, will retry later")
            return Result.retry() // WorkManager exponential backoff
        }
        else -> {
            Log.w(TAG, "API error, using local fallback")
            gemmaEngine.analyze(input) // Direct fallback
        }
    }
} catch (e: java.net.SocketTimeoutException) {
    Log.w(TAG, "Timeout, using local fallback")
    gemmaEngine.analyze(input)
}
```

---

## 13. Migration Path (Phased Rollout)

### Phase 1: Network Layer Foundation (1-2 days)
- Add Retrofit + OkHttp + Gson dependencies
- Create `NetworkModule`, `GroqApiService`, `GroqApiModels`
- Create `ConnectivityManager`
- Add `ProcessingMode` to `UserPreferences`

### Phase 2: Cloud Analysis Engine (2-3 days)
- Deploy `api/analyze-memory.ts` to Vercel (adapt from groupResume)
- Create `GroqAiAnalysisEngine`
- Update `DelegatingAiAnalysisEngine` with cloud/hybrid/auto modes
- Update `AiModule` DI wiring
- Test end-to-end: capture memory → cloud analysis → persisted result

### Phase 3: Cloud Transcription (1-2 days)
- Deploy `/api/transcribe` to Vercel (reuse from groupResume)
- Create `GroqWhisperTranscriber`
- Update `UnifiedAnalysisWorker` to choose cloud vs local Whisper
- Test: voice capture → cloud transcribe → cloud analyze

### Phase 4: Settings UI & Controls (1 day)
- Add processing mode toggle to `SettingsScreen`
- Add cloud status indicator (connected/offline/rate-limited)
- Add optional custom API key field (advanced settings)
- Show processing mode in memory detail (cloud vs local badge)

### Phase 5: Assistant Context Chat (1-2 days)
- Adapt `/api/audio-chat` for Memory AI's assistant
- Create `GroqChatService` for context-grounded conversations
- Update `AssistantScreen` to use grounded context
- Test: open memory → ask questions → grounded responses

### Phase 6: Polish & Monitoring (1 day)
- Add processing analytics (cloud vs local usage, latency)
- Add cost monitoring (token usage tracking)
- Error reporting and fallback metrics
- Performance benchmarking (cloud vs local quality)

---

## 14. File-by-File Implementation Guide

### New Files

| File | Purpose | Priority |
|------|---------|----------|
| `core/network/GroqApiService.kt` | Retrofit API interface | Phase 1 |
| `core/network/GroqApiModels.kt` | Request/Response DTOs | Phase 1 |
| `core/network/NetworkModule.kt` | Hilt network DI | Phase 1 |
| `core/network/ConnectivityManager.kt` | Online/offline detection | Phase 1 |
| `ai/contract/GroqAiAnalysisEngine.kt` | Cloud analysis engine | Phase 2 |
| `ai/contract/GroqApiException.kt` | Custom exception | Phase 2 |
| `core/ai/GroqWhisperTranscriber.kt` | Cloud Whisper integration | Phase 3 |
| `core/model/ProcessingMode.kt` | Enum for processing modes | Phase 1 |

### Modified Files

| File | Changes | Priority |
|------|---------|----------|
| `di/AiModule.kt` | Add GroqEngine + ConnectivityManager to DI | Phase 2 |
| `core/worker/UnifiedAnalysisWorker.kt` | Handle cloud transcription option | Phase 3 |
| `core/datastore/UserPreferences.kt` | Add `processingMode` and `customGroqApiKey` | Phase 1 |
| `features/settings/ui/SettingsScreen.kt` | Add processing mode toggle | Phase 4 |
| `features/settings/ui/SettingsViewModel.kt` | Expose processing mode state | Phase 4 |
| `features/assistant/ui/AssistantViewModel.kt` | Add grounded chat via Groq | Phase 5 |
| `app/build.gradle.kts` | Add Retrofit/OkHttp/Gson dependencies | Phase 1 |

### Vercel Backend (New Project or Extend groupResume)

| File | Purpose | Priority |
|------|---------|----------|
| `api/analyze-memory.ts` | Memory categorization endpoint | Phase 2 |
| `api/transcribe.ts` | Reuse from groupResume | Phase 3 |
| `api/chat.ts` | Adapted from audio-chat.ts | Phase 5 |

---

## 15. Dependencies to Add

### `app/build.gradle.kts` additions:

```kotlin
dependencies {
    // Network
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.okhttp3:logging-interceptor:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")
}
```

### `libs.versions.toml` additions:

```toml
[versions]
retrofit = "2.11.0"
okhttp = "4.12.0"
gson = "2.11.0"

[libraries]
retrofit = { group = "com.squareup.retrofit2", name = "retrofit", version.ref = "retrofit" }
retrofit-gson = { group = "com.squareup.retrofit2", name = "converter-gson", version.ref = "retrofit" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
okhttp-logging = { group = "com.squareup.okhttp3", name = "logging-interceptor", version.ref = "okhttp" }
gson = { group = "com.google.code.gson", name = "gson", version.ref = "gson" }
```

---

## 16. Testing Strategy

### 16.1 Unit Tests

| Test | What it verifies |
|------|-----------------|
| `GroqAiAnalysisEngineTest` | DTO → AiAnalysisResult mapping, error handling |
| `DelegatingAiAnalysisEngineTest` | Mode switching (cloud/local/hybrid/auto) |
| `ConnectivityManagerTest` | Online/offline detection |
| `GroqApiModelsTest` | JSON serialization/deserialization |

### 16.2 Integration Tests

| Test | What it verifies |
|------|-----------------|
| Cloud analysis E2E | Real API call → parsed result → DB persistence |
| Cloud transcription E2E | Audio upload → transcription → analysis |
| Fallback behavior | Kill network → verify local engine activates |
| Rate limit handling | 429 response → cooldown → retry |

### 16.3 Mock Server for Tests

```kotlin
// Use MockWebServer for API tests
val mockServer = MockWebServer()
mockServer.enqueue(MockResponse()
    .setBody("""{"transcription":"test","is_single_topic":true,"summary":"test",
        "segments":[{"text":"test","category":"task","category_confidence":0.9,
        "urgency":"medium","actions":[],"entities":{},"dates":[]}]}""")
    .addHeader("Content-Type", "application/json"))
```

---

## 17. Cost & Performance Comparison

### 17.1 Groq Pricing (As of 2026)

| Model | Input Tokens | Output Tokens | Notes |
|-------|-------------|---------------|-------|
| llama-3.1-8b-instant | Free tier available | Free tier available | Fast, good for simple tasks |
| llama-3.3-70b-versatile | ~$0.59/1M tokens | ~$0.79/1M tokens | Best quality/cost ratio |
| llama-4-scout-17b-16e | ~$0.11/1M tokens | ~$0.34/1M tokens | High throughput, good quality |
| whisper-large-v3-turbo | ~$0.04/hour | — | Audio transcription |

### 17.2 Per-Memory Cost Estimate

| Operation | Tokens (approx) | Cost (scout model) |
|-----------|-----------------|-------------------|
| Short text analysis (< 200 chars) | ~500 tokens | ~$0.00015 |
| Medium text analysis (200-800 chars) | ~1000 tokens | ~$0.0003 |
| Long text analysis (800+ chars) | ~2000 tokens | ~$0.0006 |
| Voice transcription (1 min audio) | ~$0.0007 | ~$0.0007 |
| Total per voice memory | ~2500 tokens + audio | ~$0.001 |

**Estimated monthly cost** for active user (50 memories/day): ~$1.50/month

### 17.3 Performance Comparison

| Metric | On-Device (Gemma) | Cloud (Groq) |
|--------|-------------------|--------------|
| First-use setup | 5-10 min (model download) | Instant |
| Text analysis latency | 5-15 seconds | 1-3 seconds |
| Audio transcription | 10-30 seconds | 3-8 seconds |
| Battery usage | High (GPU/CPU intensive) | Minimal (network only) |
| Storage requirement | 2GB+ models | None |
| Offline capability | Full | None (needs fallback) |
| Quality (categorization) | Good (Gemma 4 E2B) | Excellent (Scout/70B) |
| Quality (entity extraction) | Good | Excellent |
| Quality (date resolution) | Moderate | Better |

---

## 18. Risks & Mitigations

| Risk | Impact | Probability | Mitigation |
|------|--------|-------------|------------|
| Groq API down | Processing fails | Low | Automatic fallback to Gemma |
| Rate limiting (429) | Delayed processing | Medium | Exponential backoff + local fallback |
| Groq pricing changes | Cost increase | Medium | Monitor usage, set limits, local fallback |
| Network latency on slow connections | Poor UX | Medium | Timeout detection + local fallback |
| JSON schema mismatch (LLM output) | Parse errors | Medium | Robust parsing with fallback (like Gemma engine already does) |
| API key compromise (Vercel) | Security breach | Low | Rotate keys, monitor usage, rate limits |
| Privacy concerns (data sent to cloud) | User trust | Medium | Clear opt-in toggle, privacy policy, local-only option |
| Vercel cold starts | First request slow | Low | Keep-alive pings, warm functions |

---

## 19. Open Questions

1. **Vercel project**: Should we extend the existing groupResume Vercel project or create a separate one for Memory AI?
   - **Recommendation**: Separate project — different concerns, different scaling needs

2. **API key provisioning**: Should we have a single shared API key or per-user keys?
   - **Recommendation**: Single shared key for MVP, with option for user-provided key

3. **Audio file size**: Groq Whisper has a 25MB limit. Memory AI voice notes are typically short, but should we add compression?
   - **Recommendation**: Yes, compress before upload (Memory AI already converts to WAV)

4. **Offline queue**: Should we queue memories for cloud processing when offline?
   - **Recommendation**: No for MVP — just use local engine. Future enhancement.

5. **Processing indicator**: How should the UI indicate cloud vs local processing?
   - **Recommendation**: Small icon/badge in memory card (cloud icon vs device icon)

6. **Model download prompt**: Should we still prompt model download if user prefers cloud?
   - **Recommendation**: Make it optional — "Download for offline use" rather than required

7. **Data retention on server**: Should the Vercel functions log/store any data?
   - **Recommendation**: No — stateless processing only, no persistence

---

## Appendix A: groupResume Files Reference

### Complete API Files Read

| File | Lines | Purpose |
|------|-------|---------|
| `api/upload.ts` | 193 | WhatsApp .txt parser |
| `api/summarize.ts` | 141 | Multi-level text summarization |
| `api/merge.ts` | 104 | Partial summary consolidation |
| `api/transcribe.ts` | 122 | Groq Whisper audio transcription |
| `api/summarize-audio.ts` | 137 | Audio transcription summarization |
| `api/audio-chat.ts` | 115 | Context-grounded chat |
| `api/analyze-group.ts` | 182 | Group dynamics analysis |
| `src/services/groq.ts` | 167 | Groq SDK wrapper (shared lib) |
| `src/services/parser.ts` | 170 | WhatsApp message parser |
| `src/types/index.ts` | 107 | TypeScript type definitions |
| `package.json` | 29 | Dependencies and scripts |
| `vercel.json` | 16 | Serverless configuration |
| `tsconfig.json` | 24 | TypeScript configuration |
| `public/app.js` | 2161 | Frontend SPA (complete client) |

### Key Groq SDK Patterns

```typescript
// Standard initialization
const groq = new Groq({ apiKey: process.env.GROQ_API_KEY });

// Chat completion
const completion = await groq.chat.completions.create({
    model: 'meta-llama/llama-4-scout-17b-16e-instruct',
    messages: [
        { role: 'system', content: systemPrompt },
        { role: 'user', content: userPrompt }
    ],
    max_tokens: 800,
    temperature: 0.3,
});
const result = completion.choices[0]?.message?.content || '';

// Audio transcription
const transcription = await groq.audio.transcriptions.create({
    model: 'whisper-large-v3-turbo',
    file: createReadStream(audioFilePath),
    language: 'pt',
    response_format: 'verbose_json',
});
```

---

## Appendix B: Memory AI Current Architecture Reference

### Key Files Analyzed

| File | Lines | Role |
|------|-------|------|
| `ai/contract/AiAnalysisEngine.kt` | 6 | Core interface |
| `ai/contract/AiInput.kt` | 13 | Input data class |
| `ai/contract/AiAnalysisResult.kt` | 53 | Output data classes |
| `ai/contract/GemmaAiAnalysisEngine.kt` | 706 | On-device LLM engine |
| `ai/contract/MockAiAnalysisEngine.kt` | — | Keyword-based fallback |
| `core/worker/UnifiedAnalysisWorker.kt` | 531 | WorkManager orchestrator |
| `core/ai/WhisperTranscriber.kt` | 112 | On-device audio transcription |
| `core/ai/ModelManager.kt` | — | Gemma + Whisper model lifecycle |
| `di/AiModule.kt` | 49 | Hilt DI wiring |
| `app/build.gradle.kts` | 103 | Dependencies |

### Architecture Strengths for Integration

1. **`AiAnalysisEngine` interface** — Already pluggable. Adding `GroqAiAnalysisEngine` as a third implementation is clean.
2. **`DelegatingAiAnalysisEngine`** — Already handles engine selection. Just needs cloud awareness.
3. **`AiAnalysisResult`** — Rich structured output that the Groq prompt can be engineered to produce.
4. **`UnifiedAnalysisWorker`** — Already handles retry, foreground service, and staged processing. Cloud processing slots in naturally.
5. **Hilt DI** — Clean dependency injection makes adding new engines trivial.

---

*Report generated: 2026-04-27*  
*Based on: groupResume (complete codebase analysis) + Memory AI (complete AI pipeline analysis)*
