# Master Implementation Guide

## Memory AI — Hybrid AI Processing (Local + Multi-Provider Cloud)

**Date:** 2026-04-27
**Status:** DEFINITIVE IMPLEMENTATION GUIDE — Follow this file, not the source reports.
**Target project:** `d:\Projects\MemoryA`

### Source Reports (Context Only — Do NOT follow if they conflict with this file)

| # | File | What it covers |
|---|------|---------------|
| 1 | `docs/EXTERNAL-PROCESSING-INTEGRATION-REPORT.md` | Groq cloud integration via groupResume pattern |
| 2 | `docs/CLOUD-AI-ROUTER-MULTI-PROVIDER-REPORT.md` | Multi-provider backend proxy with 7 providers |
| 3 | `docs/HYBRID-AI-EXECUTION-POLICY-REPORT.md` | Context-aware routing between local and cloud |

This file **supersedes** all three. Where the reports disagree, the decision below is final.

---

## Table of Contents

1. [Reconciliation Decisions](#1-reconciliation-decisions)
2. [Architecture Overview](#2-architecture-overview)
3. [Current Codebase State (Pre-Implementation Snapshot)](#3-current-codebase-state)
4. [Complete File Manifest (All Changes)](#4-complete-file-manifest)
5. [PHASE 1 — Android Dependencies](#5-phase-1-android-dependencies)
6. [PHASE 2 — New Kotlin Types and Enums](#6-phase-2-new-kotlin-types-and-enums)
7. [PHASE 3 — Network Layer (Retrofit + OkHttp)](#7-phase-3-network-layer)
8. [PHASE 4 — Cloud Analysis Engine](#8-phase-4-cloud-analysis-engine)
9. [PHASE 5 — System State Monitor](#9-phase-5-system-state-monitor)
10. [PHASE 6 — Execution Policy and Runner](#10-phase-6-execution-policy-and-runner)
11. [PHASE 7 — Database Migration](#11-phase-7-database-migration)
12. [PHASE 8 — Integration Into Existing Files](#12-phase-8-integration-into-existing-files)
13. [PHASE 9 — Settings UI](#13-phase-9-settings-ui)
14. [PHASE 10 — Backend (Vercel TypeScript)](#14-phase-10-backend-vercel)
15. [PHASE 11 — Validation Checklist](#15-phase-11-validation-checklist)

---

## 1. Reconciliation Decisions

The three source reports have naming and architectural conflicts. These are the **final binding decisions**:

| Conflict | Report 1 | Report 2 | Report 3 | **FINAL DECISION** |
|----------|----------|----------|----------|---------------------|
| Cloud engine class | `GroqAiAnalysisEngine` | `CloudAiAnalysisEngine` | `CloudAiAnalysisEngine` | **`CloudAiAnalysisEngine`** |
| API service interface | `GroqApiService` | `MemoryAiApiService` | (not specified) | **`MemoryAiApiService`** |
| API DTOs file | `GroqApiModels.kt` | `MemoryAiApiModels.kt` | (not specified) | **`MemoryAiApiModels.kt`** |
| Connectivity class | `ConnectivityManager` | `AppConnectivityManager` | `AppStateMonitor` | **`AppStateMonitor`** (unifies network + battery + lifecycle) |
| Processing mode enum | `ProcessingMode` (4: cloud/on_device/hybrid/auto) | `ProcessingMode` (3: local_only/local_first/cloud_only) | `AiProcessingMode` (4: balanced/local_only/cloud_first/ask_sensitive) | **`AiProcessingMode`** from Report 3 |
| Orchestrator | `DelegatingAiAnalysisEngine` with modes | `DelegatingAiAnalysisEngine` with modes | `AiExecutionRunner` replaces delegator | **`AiExecutionRunner`** replaces `DelegatingAiAnalysisEngine` |
| Cloud exception | `GroqApiException` | `CloudApiException` | (not specified) | **`CloudApiException`** |
| Backend project | extend groupResume | new `memoryai-backend/` | (references Report 2) | **New `memoryai-backend/`** project |
| DB migration | none | none | version X→Y | **version 2→3** |

**Key architectural principle:** The Android app NEVER talks to AI providers directly. It talks to our Vercel backend proxy, which routes to the best available provider. API keys are NEVER in the APK.

```
Android App → AiExecutionRunner → CloudAiAnalysisEngine → MemoryAiApiService (Retrofit)
                                                              ↓ HTTPS
                                                     Vercel Backend Proxy
                                                              ↓
                                          CloudAiRouter → Provider 1 → Provider 2 → ... → Provider N
```

---

## 2. Architecture Overview

### 2.1 Full System Diagram

```
┌───────────────────────────────────────────────────────────────────┐
│                     ANDROID APP (Memory AI)                        │
│                                                                   │
│  User captures memory (voice/text/photo)                          │
│       ↓                                                           │
│  Save to Room DB immediately (status = SAVED)                     │
│       ↓                                                           │
│  PipelineOrchestrator.enqueueUnifiedAnalysis(memoryId)            │
│       ↓                                                           │
│  ┌─────────────────────────────────────────────────────────┐     │
│  │              UnifiedAnalysisWorker                       │     │
│  │                                                         │     │
│  │  1. Load memory from DB                                 │     │
│  │  2. Transcribe if voice (Whisper local or cloud)        │     │
│  │  3. OCR if photo (ML Kit, always local)                 │     │
│  │  4. Build AiExecutionContext                             │     │
│  │  5. AiExecutionRunner.execute(input, context)           │     │
│  │  6. Persist result to DB                                │     │
│  │  7. Log decision to ai_processing_log                   │     │
│  └─────────────────────────────────────────────────────────┘     │
│       ↓                                                           │
│  ┌─────────────────────────────────────────────────────────┐     │
│  │              AiExecutionRunner                           │     │
│  │                                                         │     │
│  │  AiExecutionPolicy.decide(context) →                    │     │
│  │    LOCAL → GemmaAiAnalysisEngine                        │     │
│  │    CLOUD → CloudAiAnalysisEngine → MemoryAiApiService   │     │
│  │    LOCAL_WITH_CLOUD_FALLBACK → try Gemma, then cloud    │     │
│  │    CLOUD_WITH_LOCAL_FALLBACK → try cloud, then Gemma    │     │
│  │    DEFER → Result.retry()                               │     │
│  │    ASK_USER → status = PENDING_CLOUD_CONSENT            │     │
│  └─────────────────────────────────────────────────────────┘     │
└────────────────────────────────┬──────────────────────────────────┘
                                 │ HTTPS (Retrofit/OkHttp)
                                 ↓
┌───────────────────────────────────────────────────────────────────┐
│                   VERCEL BACKEND (memoryai-backend/)               │
│                                                                   │
│  POST /api/analyze-memory                                        │
│       ↓                                                           │
│  CloudAiRouter.analyzeMemory(text, language, date, taskType)     │
│       ↓                                                           │
│  Try providers by priority:                                      │
│    1. Gemini 2.5 Flash-Lite (1,000 RPD free)                    │
│    2. Groq llama-4-scout (1,000 RPD free)                       │
│    3. Cerebras gpt-oss-120b (14,400 RPD free)                   │
│    4. Mistral Large 2411 (generous free pool)                    │
│    5. Cloudflare Workers AI (~877 RPD free)                      │
│    6. OpenRouter free models (200 RPD)                           │
│    7. xAI Grok (paid, optional)                                  │
│       ↓                                                           │
│  Return JSON response + _meta { provider, latencyMs }            │
└───────────────────────────────────────────────────────────────────┘
```

### 2.2 Core Principle

**Save first. Process later. Never lose data.**

```
Memory lifecycle:  SAVED → PENDING_AI → PROCESSING_LOCAL/CLOUD → DONE
                                    ↘ PENDING_RETRY (if all fail)
                                    ↘ PENDING_CLOUD_CONSENT (if ASK_SENSITIVE mode)
                                    ↘ FAILED (after max retries)
```

### 2.3 The Four User Modes

| Mode | Default? | Behavior |
|------|----------|----------|
| **BALANCED** | Yes (recommended) | Smart routing: local for foreground+short, cloud for background+heavy+interactive |
| **LOCAL_ONLY** | No | Everything on device. Defers if model not ready. |
| **CLOUD_FIRST** | No | Always cloud when online. Local only if offline. |
| **ASK_SENSITIVE** | No | Like Balanced, but shows consent dialog for health/financial/personal content. |

---

## 3. Current Codebase State

This is the EXACT state of files before implementation. The implementing AI must verify these match before making changes.

### 3.1 `AiModule.kt` (current)

```kotlin
// File: app/src/main/java/com/memoryai/di/AiModule.kt
// Lines: 50 total
// DelegatingAiAnalysisEngine takes 3 params: modelManager, gemmaEngine, mockEngine
// No cloud engine, no AppStateMonitor, no AiExecutionRunner
```

### 3.2 `UserPreferences.kt` (current)

```kotlin
// File: app/src/main/java/com/memoryai/core/datastore/UserPreferences.kt
// UserSettings has: processingMode: String = "quality" (NOT an enum)
// Keys object has: PROCESSING_MODE (string), AI_MODEL_PREFERENCE, NOTIFICATIONS_ENABLED,
//   AUTO_BACKUP_ENABLED, LOCATION_ENABLED, ONBOARDING_COMPLETED, THEME, PREFERRED_LANGUAGE
// NO cloud-related keys exist yet
```

### 3.3 `ProcessingStatus.kt` (current — 4 values)

```kotlin
// File: app/src/main/java/com/memoryai/core/model/ProcessingStatus.kt
enum class ProcessingStatus(val jsonKey: String) {
    DONE("done"),
    PENDING_AI("pending_ai"),
    PROCESSING("processing"),
    FAILED("failed");
}
```

### 3.4 `AiProcessingLogEntity.kt` (current — 10 columns)

```kotlin
// File: app/src/main/java/com/memoryai/core/database/entity/AiProcessingLogEntity.kt
// Columns: id, memory_id, model_used, prompt_type, input_tokens, output_tokens,
//          inference_ms, success, error_message, created_at
// NO execution_target, routing_reason, provider_name, etc.
```

### 3.5 `AppDatabase.kt` (current — version 2)

```kotlin
// File: app/src/main/java/com/memoryai/core/database/AppDatabase.kt
// version = 2, exportSchema = true
// 16 entities, 14 DAOs
```

### 3.6 `libs.versions.toml` (current — no network libs)

```toml
# NO retrofit, okhttp, gson, or lifecycle-process entries exist
```

### 3.7 `app/build.gradle.kts` (current — no network deps)

```kotlin
# NO implementation(libs.retrofit.*) or implementation(libs.okhttp.*) lines exist
# NO implementation(libs.lifecycle.process) exists
```

### 3.8 `AiAnalysisEngine.kt` (interface — DO NOT MODIFY)

```kotlin
// File: app/src/main/java/com/memoryai/ai/contract/AiAnalysisEngine.kt
interface AiAnalysisEngine {
    suspend fun analyze(input: AiInput): AiAnalysisResult
    fun isAvailable(): Boolean
}
```

### 3.9 `UnifiedAnalysisWorker.kt` (current constructor — 16 params)

```kotlin
// File: app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt
// Constructor params: context, workerParams, memoryDao, actionItemDao, entityDao,
//   personDao, timelineEventDao, captureSessionDao, aiAnalysisEngine, aiProcessingLogDao,
//   whisperTranscriber, modelManager, transcriptionLanguageNormalizer, uuidGenerator,
//   notificationHelper, userPreferences
// Currently calls: aiAnalysisEngine.analyze(input) directly
```

---

## 4. Complete File Manifest

### 4.1 NEW Android Files (Create)

| # | Full Path | Package | Purpose |
|---|-----------|---------|---------|
| 1 | `app/src/main/java/com/memoryai/core/model/AiProcessingMode.kt` | `core.model` | User mode enum (4 values) |
| 2 | `app/src/main/java/com/memoryai/core/model/AiTaskType.kt` | `core.model` | Task type enum (9 values) |
| 3 | `app/src/main/java/com/memoryai/core/system/AppLifecycleState.kt` | `core.system` | Foreground/Background enum |
| 4 | `app/src/main/java/com/memoryai/core/system/NetworkState.kt` | `core.system` | Online/Offline/Metered enum |
| 5 | `app/src/main/java/com/memoryai/core/system/BatteryState.kt` | `core.system` | Normal/Low/Charging enum |
| 6 | `app/src/main/java/com/memoryai/core/system/AiExecutionContext.kt` | `core.system` | Context snapshot data class |
| 7 | `app/src/main/java/com/memoryai/core/system/AppStateMonitor.kt` | `core.system` | Collects lifecycle/network/battery |
| 8 | `app/src/main/java/com/memoryai/core/ai/policy/AiExecutionTarget.kt` | `core.ai.policy` | Target enum (6 values) |
| 9 | `app/src/main/java/com/memoryai/core/ai/policy/AiRoutingDecision.kt` | `core.ai.policy` | Decision data class |
| 10 | `app/src/main/java/com/memoryai/core/ai/policy/AiExecutionPolicy.kt` | `core.ai.policy` | 11-rule decision engine |
| 11 | `app/src/main/java/com/memoryai/core/ai/policy/AiExecutionRunner.kt` | `core.ai.policy` | Orchestrator with fallbacks |
| 12 | `app/src/main/java/com/memoryai/core/ai/policy/AiExecutionResult.kt` | `core.ai.policy` | Sealed class for outcomes |
| 13 | `app/src/main/java/com/memoryai/core/network/MemoryAiApiService.kt` | `core.network` | Retrofit interface |
| 14 | `app/src/main/java/com/memoryai/core/network/MemoryAiApiModels.kt` | `core.network` | Request/Response DTOs |
| 15 | `app/src/main/java/com/memoryai/core/network/NetworkModule.kt` | `core.network` | Hilt DI for Retrofit/OkHttp |
| 16 | `app/src/main/java/com/memoryai/ai/contract/CloudAiAnalysisEngine.kt` | `ai.contract` | Cloud engine (calls backend) |
| 17 | `app/src/main/java/com/memoryai/ai/contract/CloudApiException.kt` | `ai.contract` | Custom HTTP exception |

### 4.2 MODIFIED Android Files

| # | Full Path | What Changes |
|---|-----------|-------------|
| 1 | `gradle/libs.versions.toml` | Add retrofit, okhttp, gson, lifecycleProcess versions + libraries |
| 2 | `app/build.gradle.kts` | Add 6 new implementation() lines |
| 3 | `app/src/main/java/com/memoryai/core/model/ProcessingStatus.kt` | Expand from 4 to 8 enum values |
| 4 | `app/src/main/java/com/memoryai/core/database/entity/AiProcessingLogEntity.kt` | Add 9 new nullable columns |
| 5 | `app/src/main/java/com/memoryai/core/database/AppDatabase.kt` | Bump version 2→3, add migration |
| 6 | `app/src/main/java/com/memoryai/core/datastore/UserPreferences.kt` | Add AiProcessingMode + cloud keys to UserSettings and Keys |
| 7 | `app/src/main/java/com/memoryai/di/AiModule.kt` | Replace DelegatingAiAnalysisEngine with AiExecutionRunner wiring |
| 8 | `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt` | Add AppStateMonitor + AiExecutionRunner; use policy-based execution |

### 4.3 NEW Backend Files (Create under `memoryai-backend/`)

| # | Path | Purpose |
|---|------|---------|
| 1 | `memoryai-backend/package.json` | Dependencies |
| 2 | `memoryai-backend/tsconfig.json` | TypeScript config |
| 3 | `memoryai-backend/vercel.json` | Serverless config |
| 4 | `memoryai-backend/src/router/types.ts` | Shared TypeScript types |
| 5 | `memoryai-backend/src/router/CloudAiRouter.ts` | Core routing logic |
| 6 | `memoryai-backend/src/providers/BaseProvider.ts` | Abstract base class |
| 7 | `memoryai-backend/src/providers/GeminiProvider.ts` | Google Gemini |
| 8 | `memoryai-backend/src/providers/GroqProvider.ts` | Groq LPU |
| 9 | `memoryai-backend/src/providers/CerebrasProvider.ts` | Cerebras |
| 10 | `memoryai-backend/src/providers/MistralProvider.ts` | Mistral AI |
| 11 | `memoryai-backend/src/providers/CloudflareProvider.ts` | Cloudflare Workers AI |
| 12 | `memoryai-backend/src/providers/OpenRouterProvider.ts` | OpenRouter free |
| 13 | `memoryai-backend/src/prompts/memoryAnalysis.ts` | Shared prompt template |
| 14 | `memoryai-backend/api/analyze-memory.ts` | Main endpoint |
| 15 | `memoryai-backend/api/transcribe.ts` | Audio transcription |
| 16 | `memoryai-backend/api/chat.ts` | Assistant chat |
| 17 | `memoryai-backend/api/health.ts` | Provider status |

---

## 5. PHASE 1 — Android Dependencies

### 5.1 `gradle/libs.versions.toml` — ADD these entries

**In `[versions]` section, add after `mlkitTextRecognition = "16.0.1"`:**

```toml
retrofit = "2.11.0"
okhttp = "4.12.0"
gson = "2.11.0"
lifecycleProcess = "2.9.0"
```

**In `[libraries]` section, add after `mlkit-text-recognition-latin` line:**

```toml
retrofit = { group = "com.squareup.retrofit2", name = "retrofit", version.ref = "retrofit" }
retrofit-gson = { group = "com.squareup.retrofit2", name = "converter-gson", version.ref = "retrofit" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
okhttp-logging = { group = "com.squareup.okhttp3", name = "logging-interceptor", version.ref = "okhttp" }
gson = { group = "com.google.code.gson", name = "gson", version.ref = "gson" }
lifecycle-process = { group = "androidx.lifecycle", name = "lifecycle-process", version.ref = "lifecycleProcess" }
```

### 5.2 `app/build.gradle.kts` — ADD these lines

**Add after `implementation(libs.mlkit.text.recognition)` (line 88):**

```kotlin
    implementation(libs.retrofit)
    implementation(libs.retrofit.gson)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.gson)
    implementation(libs.lifecycle.process)
```

### 5.3 Verification

After adding, run `./gradlew app:dependencies --configuration releaseRuntimeClasspath | grep -i retrofit` and confirm `com.squareup.retrofit2:retrofit:2.11.0` appears.

---

## 6. PHASE 2 — New Kotlin Types and Enums

### 6.1 `AiProcessingMode.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/model/AiProcessingMode.kt
package com.memoryai.core.model

enum class AiProcessingMode(val key: String, val displayName: String) {
    BALANCED("balanced", "Balanced (Recommended)"),
    LOCAL_ONLY("local_only", "Local Only"),
    CLOUD_FIRST("cloud_first", "Cloud First"),
    ASK_SENSITIVE("ask_sensitive", "Ask for Sensitive");

    companion object {
        fun fromKey(key: String): AiProcessingMode =
            entries.find { it.key == key } ?: BALANCED
    }
}
```

### 6.2 `AiTaskType.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/model/AiTaskType.kt
package com.memoryai.core.model

enum class AiTaskType(val key: String) {
    TRANSCRIPTION("transcription"),
    CATEGORIZATION("categorization"),
    ENTITY_EXTRACTION("entity_extraction"),
    CHAT_RESPONSE("chat_response"),
    SUMMARY("summary"),
    OCR("ocr"),
    MEETING_SUMMARY("meeting_summary"),
    WEEKLY_DIGEST("weekly_digest"),
    SEMANTIC_SEARCH("semantic_search");
}
```

### 6.3 `AppLifecycleState.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/system/AppLifecycleState.kt
package com.memoryai.core.system

enum class AppLifecycleState { FOREGROUND, BACKGROUND }
```

### 6.4 `NetworkState.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/system/NetworkState.kt
package com.memoryai.core.system

enum class NetworkState { ONLINE, OFFLINE, METERED }
```

### 6.5 `BatteryState.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/system/BatteryState.kt
package com.memoryai.core.system

enum class BatteryState { NORMAL, LOW, CHARGING }
```

### 6.6 `AiExecutionContext.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/system/AiExecutionContext.kt
package com.memoryai.core.system

import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory

data class AiExecutionContext(
    val appState: AppLifecycleState,
    val networkState: NetworkState,
    val batteryState: BatteryState,
    val isGemmaReady: Boolean,
    val isWhisperReady: Boolean,
    val isCloudEnabled: Boolean,
    val userMode: AiProcessingMode,
    val memoryCategory: MemoryCategory?,
    val taskType: AiTaskType,
    val textLength: Int,
    val isUserWaiting: Boolean,
)
```

### 6.7 `AiExecutionTarget.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/ai/policy/AiExecutionTarget.kt
package com.memoryai.core.ai.policy

enum class AiExecutionTarget {
    LOCAL,
    CLOUD,
    CLOUD_WITH_LOCAL_FALLBACK,
    LOCAL_WITH_CLOUD_FALLBACK,
    DEFER,
    ASK_USER;
}
```

### 6.8 `AiRoutingDecision.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/ai/policy/AiRoutingDecision.kt
package com.memoryai.core.ai.policy

data class AiRoutingDecision(
    val target: AiExecutionTarget,
    val reason: String,
    val provider: String? = null,
)
```

### 6.9 `ProcessingStatus.kt` — MODIFY existing file

**Replace the entire file** `app/src/main/java/com/memoryai/core/model/ProcessingStatus.kt` with:

```kotlin
package com.memoryai.core.model

enum class ProcessingStatus(val jsonKey: String) {
    SAVED("saved"),
    PENDING_AI("pending_ai"),
    PROCESSING_LOCAL("processing_local"),
    PROCESSING_CLOUD("processing_cloud"),
    PENDING_CLOUD_CONSENT("pending_cloud_consent"),
    PENDING_RETRY("pending_retry"),
    DONE("done"),
    FAILED("failed");

    companion object {
        fun fromJson(value: String): ProcessingStatus =
            entries.find { it.jsonKey == value.lowercase() } ?: DONE
    }
}
```

**IMPORTANT:** The old value `PROCESSING("processing")` is renamed to `PROCESSING_LOCAL("processing_local")`. Any existing code that references `ProcessingStatus.PROCESSING` must be updated to `ProcessingStatus.PROCESSING_LOCAL`. Search the codebase for `ProcessingStatus.PROCESSING` and update every occurrence. Common locations:
- `UnifiedAnalysisWorker.kt` (uses `ProcessingStatus.PROCESSING.jsonKey`)
- `MemoryDao.kt` queries that filter by processing status
- Any UI code that checks `ProcessingStatus.PROCESSING`

**Migration note:** Existing DB rows with `processing_status = "processing"` will no longer match `PROCESSING_LOCAL("processing_local")`. Add a Room migration query:
```sql
UPDATE memories SET processing_status = 'processing_local' WHERE processing_status = 'processing';
```
Include this in the migration in Phase 7.

---

## 7. PHASE 3 — Network Layer

### 7.1 `MemoryAiApiService.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/network/MemoryAiApiService.kt
package com.memoryai.core.network

import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part

interface MemoryAiApiService {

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

### 7.2 `MemoryAiApiModels.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/network/MemoryAiApiModels.kt
package com.memoryai.core.network

import com.google.gson.annotations.SerializedName

// ══════════════════════════════════════════════════════════════════
// REQUEST DTOs
// ══════════════════════════════════════════════════════════════════

data class AnalyzeMemoryRequest(
    val text: String,
    val language: String? = null,
    val date: String? = null,
    @SerializedName("taskType") val taskType: String = "critical"
)

data class ChatRequest(
    val transcription: String,
    val messages: List<ChatMessageDto>
)

data class ChatMessageDto(
    val role: String,
    val content: String
)

// ══════════════════════════════════════════════════════════════════
// RESPONSE DTOs
// ══════════════════════════════════════════════════════════════════

data class AnalyzeMemoryResponse(
    val transcription: String?,
    @SerializedName("is_single_topic") val isSingleTopic: Boolean,
    val summary: String,
    val segments: List<SegmentDto>,
    @SerializedName("_meta") val meta: MetaDto? = null
)

data class MetaDto(
    val provider: String?,
    @SerializedName("latencyMs") val latencyMs: Int?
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

### 7.3 `NetworkModule.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/network/NetworkModule.kt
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

    // IMPORTANT: Replace this with your actual Vercel deployment URL
    // Format: "https://<project-name>.vercel.app/"
    // The trailing slash is required for Retrofit base URL.
    private const val BASE_URL = "https://memoryai-backend.vercel.app/"

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BODY
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(logging)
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
    fun provideMemoryAiApiService(retrofit: Retrofit): MemoryAiApiService {
        return retrofit.create(MemoryAiApiService::class.java)
    }
}
```

---

## 8. PHASE 4 — Cloud Analysis Engine

### 8.1 `CloudApiException.kt`

```kotlin
// File: app/src/main/java/com/memoryai/ai/contract/CloudApiException.kt
package com.memoryai.ai.contract

class CloudApiException(val httpCode: Int, message: String) : Exception(message)
```

### 8.2 `CloudAiAnalysisEngine.kt`

```kotlin
// File: app/src/main/java/com/memoryai/ai/contract/CloudAiAnalysisEngine.kt
package com.memoryai.ai.contract

import android.util.Log
import com.memoryai.core.model.ActionStatus
import com.memoryai.core.model.EntityType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.model.MemoryIntent
import com.memoryai.core.model.Sentiment
import com.memoryai.core.model.Urgency
import com.memoryai.core.network.AnalyzeMemoryRequest
import com.memoryai.core.network.AnalyzeMemoryResponse
import com.memoryai.core.network.EntitiesDto
import com.memoryai.core.network.MemoryAiApiService
import com.memoryai.core.network.SegmentDto
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CloudAiAnalysisEngine @Inject constructor(
    private val apiService: MemoryAiApiService
) : AiAnalysisEngine {

    override fun isAvailable(): Boolean = true

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val memory = input as AiInput.Memory
        val text = memory.text?.trim().orEmpty()
        if (text.isBlank()) return buildEmptyResult()

        val request = AnalyzeMemoryRequest(
            text = text,
            language = memory.preferredLanguage,
            date = memory.currentDateIso.take(10),
            taskType = "critical"
        )

        val response = apiService.analyzeMemory(request)

        if (!response.isSuccessful) {
            val code = response.code()
            val body = response.errorBody()?.string()
            Log.e(TAG, "Cloud API error $code: $body")
            throw CloudApiException(code, body ?: "Unknown error")
        }

        val dto = response.body() ?: throw CloudApiException(0, "Empty response body")
        Log.i(TAG, "Cloud analysis OK: provider=${dto.meta?.provider}, latency=${dto.meta?.latencyMs}ms")
        return mapToResult(dto, text)
    }

    private fun mapToResult(dto: AnalyzeMemoryResponse, fallback: String): AiAnalysisResult {
        return AiAnalysisResult(
            transcription = dto.transcription,
            segments = dto.segments.map { mapSegment(it, fallback) },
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
            actions = dto.actions?.map { a ->
                ExtractedAction(
                    text = a.text,
                    verb = a.verb ?: "",
                    status = ActionStatus.fromJson(a.status ?: "pending"),
                    assignee = a.assignedTo,
                    dueDate = a.dueDate
                )
            } ?: emptyList(),
            entities = mapEntities(dto.entities),
            dates = dto.dates?.map { d ->
                ResolvedDate(
                    originalText = d.originalText,
                    resolvedDate = d.resolvedDate,
                    resolvedTime = d.resolvedTime,
                    isAllDay = d.isAllDay,
                    reminderSuggested = d.reminderSuggested
                )
            } ?: emptyList(),
            followUpSuggestions = dto.followUpSuggestions ?: emptyList()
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

    private fun buildEmptyResult() = AiAnalysisResult(
        transcription = null,
        segments = listOf(
            AnalyzedSegment(
                text = "", category = MemoryCategory.GENERAL, categoryConfidence = 0f,
                secondaryCategory = null, intent = MemoryIntent.REMEMBER_INFO.jsonKey,
                urgency = Urgency.NONE, sentiment = Sentiment.NEUTRAL,
                actions = emptyList(), entities = emptyList(),
                dates = emptyList(), followUpSuggestions = emptyList()
            )
        ),
        isSingleTopic = true, summary = ""
    )

    companion object {
        private const val TAG = "CloudEngine"
    }
}
```

---

## 9. PHASE 5 — System State Monitor

### 9.1 `AppStateMonitor.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/system/AppStateMonitor.kt
package com.memoryai.core.system

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppStateMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val appLifecycleState: AppLifecycleState
        get() {
            return try {
                val lifecycle = ProcessLifecycleOwner.get().lifecycle
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                    AppLifecycleState.FOREGROUND
                else
                    AppLifecycleState.BACKGROUND
            } catch (_: Exception) {
                AppLifecycleState.BACKGROUND
            }
        }

    val networkState: NetworkState
        get() {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE)
                as ConnectivityManager
            val network = cm.activeNetwork ?: return NetworkState.OFFLINE
            val caps = cm.getNetworkCapabilities(network) ?: return NetworkState.OFFLINE
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET))
                return NetworkState.OFFLINE
            return if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED))
                NetworkState.ONLINE
            else
                NetworkState.METERED
        }

    val batteryState: BatteryState
        get() {
            val intent = context.registerReceiver(
                null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            ) ?: return BatteryState.NORMAL
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
                || status == BatteryManager.BATTERY_STATUS_FULL
            if (isCharging) return BatteryState.CHARGING
            val pct = if (scale > 0) (level * 100 / scale) else 50
            return if (pct <= 15) BatteryState.LOW else BatteryState.NORMAL
        }

    fun buildContext(
        userMode: AiProcessingMode,
        isGemmaReady: Boolean,
        isWhisperReady: Boolean,
        isCloudEnabled: Boolean,
        memoryCategory: MemoryCategory?,
        taskType: AiTaskType,
        textLength: Int,
        isUserWaiting: Boolean
    ): AiExecutionContext {
        return AiExecutionContext(
            appState = appLifecycleState,
            networkState = networkState,
            batteryState = batteryState,
            isGemmaReady = isGemmaReady,
            isWhisperReady = isWhisperReady,
            isCloudEnabled = isCloudEnabled,
            userMode = userMode,
            memoryCategory = memoryCategory,
            taskType = taskType,
            textLength = textLength,
            isUserWaiting = isUserWaiting,
        )
    }
}
```

---

## 10. PHASE 6 — Execution Policy and Runner

### 10.1 `AiExecutionResult.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/ai/policy/AiExecutionResult.kt
package com.memoryai.core.ai.policy

import com.memoryai.ai.contract.AiAnalysisResult

sealed class AiExecutionResult {
    data class Success(
        val result: AiAnalysisResult,
        val provider: String,
        val target: String,
        val reason: String,
        val latencyMs: Int,
        val fallbackCount: Int,
    ) : AiExecutionResult()

    data class Failed(
        val reason: String,
        val error: String
    ) : AiExecutionResult()

    data class Deferred(val reason: String) : AiExecutionResult()

    data class NeedsConsent(val reason: String) : AiExecutionResult()
}
```

### 10.2 `AiExecutionPolicy.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/ai/policy/AiExecutionPolicy.kt
package com.memoryai.core.ai.policy

import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.system.AiExecutionContext
import com.memoryai.core.system.AppLifecycleState
import com.memoryai.core.system.BatteryState
import com.memoryai.core.system.NetworkState
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiExecutionPolicy @Inject constructor() {

    fun decide(ctx: AiExecutionContext): AiRoutingDecision {
        return when (ctx.userMode) {
            AiProcessingMode.LOCAL_ONLY -> decideLocalOnly(ctx)
            AiProcessingMode.CLOUD_FIRST -> decideCloudFirst(ctx)
            AiProcessingMode.ASK_SENSITIVE -> decideAskSensitive(ctx)
            AiProcessingMode.BALANCED -> decideBalanced(ctx)
        }
    }

    private fun decideLocalOnly(ctx: AiExecutionContext): AiRoutingDecision {
        if (canRunLocally(ctx)) {
            return AiRoutingDecision(AiExecutionTarget.LOCAL, "user_chose_local_only")
        }
        return AiRoutingDecision(AiExecutionTarget.DEFER, "local_only_but_model_not_ready")
    }

    private fun decideCloudFirst(ctx: AiExecutionContext): AiRoutingDecision {
        if (ctx.networkState == NetworkState.OFFLINE) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "cloud_first_but_offline")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "cloud_first_offline_no_local")
        }
        return AiRoutingDecision(
            AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
            "user_chose_cloud_first"
        )
    }

    private fun decideAskSensitive(ctx: AiExecutionContext): AiRoutingDecision {
        val balanced = decideBalanced(ctx)
        val isCloudTarget = balanced.target in listOf(
            AiExecutionTarget.CLOUD,
            AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK
        )
        if (isCloudTarget && isSensitiveCategory(ctx.memoryCategory)) {
            return AiRoutingDecision(AiExecutionTarget.ASK_USER, "sensitive_memory_needs_consent")
        }
        return balanced
    }

    private fun decideBalanced(ctx: AiExecutionContext): AiRoutingDecision {
        // Rule 1: No network -> local or defer
        if (ctx.networkState == NetworkState.OFFLINE) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "offline")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "offline_no_local_model")
        }

        // Rule 2: Cloud not enabled -> local
        if (!ctx.isCloudEnabled) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "cloud_disabled_by_user")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "cloud_disabled_no_local_model")
        }

        // Rule 3: OCR -> always local (ML Kit is fast and free)
        if (ctx.taskType == AiTaskType.OCR) {
            return AiRoutingDecision(AiExecutionTarget.LOCAL, "ocr_always_local")
        }

        // Rule 4: Chat/interactive -> cloud first (user is waiting)
        if (ctx.taskType == AiTaskType.CHAT_RESPONSE && ctx.isUserWaiting) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "chat_user_waiting"
            )
        }

        // Rule 5: Battery low -> prefer cloud to save CPU
        if (ctx.batteryState == BatteryState.LOW) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "battery_low_offload_to_cloud"
            )
        }

        // Rule 6: Background + heavy task -> cloud (more reliable)
        if (ctx.appState == AppLifecycleState.BACKGROUND && isHeavyTask(ctx.taskType)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "background_heavy_task"
            )
        }

        // Rule 7: Background + any task -> try local first, cloud fallback
        if (ctx.appState == AppLifecycleState.BACKGROUND) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(
                    AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
                    "background_local_first"
                )
            else
                AiRoutingDecision(
                    AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                    "background_no_local_model"
                )
        }

        // Rule 8: Foreground + local model ready + short text -> local
        if (ctx.appState == AppLifecycleState.FOREGROUND
            && canRunLocally(ctx)
            && ctx.textLength < LONG_TEXT_THRESHOLD
            && !isHeavyTask(ctx.taskType)
        ) {
            return AiRoutingDecision(
                AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
                "foreground_short_text_local"
            )
        }

        // Rule 9: Foreground + heavy task -> cloud
        if (ctx.appState == AppLifecycleState.FOREGROUND && isHeavyTask(ctx.taskType)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "foreground_heavy_task"
            )
        }

        // Rule 10: Foreground + no local model -> cloud
        if (!canRunLocally(ctx)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "no_local_model_available"
            )
        }

        // Rule 11: Default balanced -> local first, cloud fallback
        return AiRoutingDecision(
            AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
            "balanced_default"
        )
    }

    private fun canRunLocally(ctx: AiExecutionContext): Boolean {
        return when (ctx.taskType) {
            AiTaskType.TRANSCRIPTION -> ctx.isWhisperReady
            AiTaskType.OCR -> true
            AiTaskType.SEMANTIC_SEARCH -> true
            else -> ctx.isGemmaReady
        }
    }

    private fun isSensitiveCategory(category: MemoryCategory?): Boolean {
        return category in SENSITIVE_CATEGORIES
    }

    private fun isHeavyTask(taskType: AiTaskType): Boolean {
        return taskType in HEAVY_TASKS
    }

    companion object {
        private const val LONG_TEXT_THRESHOLD = 800

        private val SENSITIVE_CATEGORIES = setOf(
            MemoryCategory.HEALTH,
            MemoryCategory.FINANCIAL,
            MemoryCategory.PERSON,
        )

        private val HEAVY_TASKS = setOf(
            AiTaskType.MEETING_SUMMARY,
            AiTaskType.WEEKLY_DIGEST,
            AiTaskType.SUMMARY,
        )
    }
}
```

### 10.3 `AiExecutionRunner.kt`

```kotlin
// File: app/src/main/java/com/memoryai/core/ai/policy/AiExecutionRunner.kt
package com.memoryai.core.ai.policy

import android.util.Log
import com.memoryai.ai.contract.AiAnalysisEngine
import com.memoryai.ai.contract.AiInput
import com.memoryai.ai.contract.CloudAiAnalysisEngine
import com.memoryai.ai.contract.GemmaAiAnalysisEngine
import com.memoryai.ai.contract.MockAiAnalysisEngine
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.system.AiExecutionContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AiExecutionRunner @Inject constructor(
    private val policy: AiExecutionPolicy,
    private val gemmaEngine: GemmaAiAnalysisEngine,
    private val cloudEngine: CloudAiAnalysisEngine,
    private val mockEngine: MockAiAnalysisEngine,
    private val modelManager: ModelManager,
) {
    suspend fun execute(
        input: AiInput,
        context: AiExecutionContext
    ): AiExecutionResult {
        val decision = policy.decide(context)
        Log.i(TAG, "Decision: ${decision.target} reason=${decision.reason}")

        return when (decision.target) {
            AiExecutionTarget.LOCAL -> executeLocal(input, decision)
            AiExecutionTarget.CLOUD -> executeCloud(input, decision)
            AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK -> executeLocalThenCloud(input, decision)
            AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK -> executeCloudThenLocal(input, decision)
            AiExecutionTarget.DEFER -> AiExecutionResult.Deferred(decision.reason)
            AiExecutionTarget.ASK_USER -> AiExecutionResult.NeedsConsent(decision.reason)
        }
    }

    private suspend fun executeLocal(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        return try {
            val start = System.currentTimeMillis()
            val engineName: String
            val result = if (modelManager.isGemmaReady) {
                engineName = "gemma"
                gemmaEngine.analyze(input)
            } else {
                engineName = "mock"
                mockEngine.analyze(input)
            }
            AiExecutionResult.Success(
                result = result,
                provider = engineName,
                target = "local",
                reason = decision.reason,
                latencyMs = (System.currentTimeMillis() - start).toInt(),
                fallbackCount = 0,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Local execution failed", e)
            AiExecutionResult.Failed(decision.reason, e.message ?: "local_error")
        }
    }

    private suspend fun executeCloud(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        return try {
            val start = System.currentTimeMillis()
            val result = cloudEngine.analyze(input)
            AiExecutionResult.Success(
                result = result,
                provider = "cloud",
                target = "cloud",
                reason = decision.reason,
                latencyMs = (System.currentTimeMillis() - start).toInt(),
                fallbackCount = 0,
            )
        } catch (e: Exception) {
            Log.e(TAG, "Cloud execution failed", e)
            AiExecutionResult.Failed(decision.reason, e.message ?: "cloud_error")
        }
    }

    private suspend fun executeLocalThenCloud(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        val localResult = executeLocal(input, decision)
        if (localResult is AiExecutionResult.Success) return localResult

        Log.w(TAG, "Local failed, falling back to cloud")
        val cloudResult = executeCloud(input, decision)
        return when (cloudResult) {
            is AiExecutionResult.Success -> cloudResult.copy(
                fallbackCount = 1,
                reason = "${decision.reason}>cloud_fallback"
            )
            else -> cloudResult
        }
    }

    private suspend fun executeCloudThenLocal(
        input: AiInput,
        decision: AiRoutingDecision
    ): AiExecutionResult {
        val cloudResult = executeCloud(input, decision)
        if (cloudResult is AiExecutionResult.Success) return cloudResult

        Log.w(TAG, "Cloud failed, falling back to local")
        val localResult = executeLocal(input, decision)
        return when (localResult) {
            is AiExecutionResult.Success -> localResult.copy(
                fallbackCount = 1,
                reason = "${decision.reason}>local_fallback"
            )
            else -> localResult
        }
    }

    companion object {
        private const val TAG = "AiExecutionRunner"
    }
}
```

---

## 11. PHASE 7 — Database Migration

### 11.1 `AiProcessingLogEntity.kt` — REPLACE entire file

```kotlin
// File: app/src/main/java/com/memoryai/core/database/entity/AiProcessingLogEntity.kt
package com.memoryai.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "ai_processing_log",
    foreignKeys = [
        ForeignKey(
            entity = MemoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["memory_id"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index("model_used"),
        Index("prompt_type"),
        Index("memory_id")
    ]
)
data class AiProcessingLogEntity(
    @PrimaryKey
    val id: String,

    @ColumnInfo(name = "memory_id")
    val memoryId: String? = null,

    @ColumnInfo(name = "model_used")
    val modelUsed: String,

    @ColumnInfo(name = "prompt_type")
    val promptType: String,

    @ColumnInfo(name = "input_tokens")
    val inputTokens: Int? = null,

    @ColumnInfo(name = "output_tokens")
    val outputTokens: Int? = null,

    @ColumnInfo(name = "inference_ms")
    val inferenceMs: Int,

    val success: Boolean = true,

    @ColumnInfo(name = "error_message")
    val errorMessage: String? = null,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "execution_target")
    val executionTarget: String? = null,

    @ColumnInfo(name = "routing_reason")
    val routingReason: String? = null,

    @ColumnInfo(name = "provider_name")
    val providerName: String? = null,

    @ColumnInfo(name = "fallback_count", defaultValue = "0")
    val fallbackCount: Int = 0,

    @ColumnInfo(name = "was_background", defaultValue = "0")
    val wasBackground: Boolean = false,

    @ColumnInfo(name = "battery_state")
    val batteryState: String? = null,

    @ColumnInfo(name = "network_state")
    val networkState: String? = null,

    @ColumnInfo(name = "task_type")
    val taskType: String? = null,

    @ColumnInfo(name = "user_mode")
    val userMode: String? = null,
)
```

### 11.2 `AppDatabase.kt` — MODIFY

**Change 1:** Bump version from `2` to `3`

**Change 2:** Add migration and `addMigrations` call

The full replacement for `AppDatabase.kt`:

```kotlin
// File: app/src/main/java/com/memoryai/core/database/AppDatabase.kt
package com.memoryai.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.memoryai.core.database.converter.Converters
import com.memoryai.core.database.dao.ActionItemDao
import com.memoryai.core.database.dao.AiProcessingLogDao
import com.memoryai.core.database.dao.CaptureSessionDao
import com.memoryai.core.database.dao.EntityDao
import com.memoryai.core.database.dao.MeetingChunkDao
import com.memoryai.core.database.dao.MemoryChainDao
import com.memoryai.core.database.dao.MemoryDao
import com.memoryai.core.database.dao.PersonDao
import com.memoryai.core.database.dao.ReportDao
import com.memoryai.core.database.dao.SearchDao
import com.memoryai.core.database.dao.SyncQueueDao
import com.memoryai.core.database.dao.TagDao
import com.memoryai.core.database.dao.TimelineEventDao
import com.memoryai.core.database.dao.WeeklyDigestDao
import com.memoryai.core.database.entity.ActionItemEntity
import com.memoryai.core.database.entity.AiProcessingLogEntity
import com.memoryai.core.database.entity.CaptureSessionEntity
import com.memoryai.core.database.entity.EntityEntity
import com.memoryai.core.database.entity.MeetingChunkEntity
import com.memoryai.core.database.entity.MemoryChainEntity
import com.memoryai.core.database.entity.MemoryEntity
import com.memoryai.core.database.entity.MemoryPeopleEntity
import com.memoryai.core.database.entity.MemoryTagEntity
import com.memoryai.core.database.entity.PersonEntity
import com.memoryai.core.database.entity.ReportEntity
import com.memoryai.core.database.entity.SyncQueueEntity
import com.memoryai.core.database.entity.TagEntity
import com.memoryai.core.database.entity.TimelineEventEntity
import com.memoryai.core.database.entity.UserSettingEntity
import com.memoryai.core.database.entity.WeeklyDigestEntity

@Database(
    entities = [
        MemoryEntity::class,
        EntityEntity::class,
        PersonEntity::class,
        MemoryPeopleEntity::class,
        ActionItemEntity::class,
        TimelineEventEntity::class,
        MemoryChainEntity::class,
        TagEntity::class,
        MemoryTagEntity::class,
        CaptureSessionEntity::class,
        WeeklyDigestEntity::class,
        SyncQueueEntity::class,
        UserSettingEntity::class,
        MeetingChunkEntity::class,
        ReportEntity::class,
        AiProcessingLogEntity::class
    ],
    version = 3,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun entityDao(): EntityDao
    abstract fun personDao(): PersonDao
    abstract fun actionItemDao(): ActionItemDao
    abstract fun timelineEventDao(): TimelineEventDao
    abstract fun memoryChainDao(): MemoryChainDao
    abstract fun tagDao(): TagDao
    abstract fun captureSessionDao(): CaptureSessionDao
    abstract fun searchDao(): SearchDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun weeklyDigestDao(): WeeklyDigestDao
    abstract fun reportDao(): ReportDao
    abstract fun meetingChunkDao(): MeetingChunkDao
    abstract fun aiProcessingLogDao(): AiProcessingLogDao

    companion object {
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN execution_target TEXT")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN routing_reason TEXT")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN provider_name TEXT")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN fallback_count INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN was_background INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN battery_state TEXT")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN network_state TEXT")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN task_type TEXT")
                db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN user_mode TEXT")
                db.execSQL("UPDATE memories SET processing_status = 'processing_local' WHERE processing_status = 'processing'")
            }
        }
    }
}
```

**IMPORTANT:** The Hilt module that builds the Room database (likely in `app/src/main/java/com/memoryai/di/DatabaseModule.kt`) must register this migration:

```kotlin
Room.databaseBuilder(context, AppDatabase::class.java, "memory_ai_database")
    .addMigrations(AppDatabase.MIGRATION_2_3)
    .build()
```

Search for `databaseBuilder` in the project and add `.addMigrations(AppDatabase.MIGRATION_2_3)` before `.build()`.

---

## 12. PHASE 8 — Integration Into Existing Files

### 12.1 `UserPreferences.kt` — REPLACE entire file

```kotlin
// File: app/src/main/java/com/memoryai/core/datastore/UserPreferences.kt
package com.memoryai.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.memoryai.core.language.AppLanguages
import com.memoryai.core.model.AiProcessingMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "memory_ai_preferences")

data class UserSettings(
    val processingMode: String = "quality",
    val aiModelPreference: String = "gemma-4-e2b",
    val notificationsEnabled: Boolean = true,
    val autoBackupEnabled: Boolean = false,
    val locationEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val theme: String = "system",
    val preferredLanguage: String = AppLanguages.AUTO,
    val aiProcessingMode: AiProcessingMode = AiProcessingMode.BALANCED,
    val cloudFallbackEnabled: Boolean = true,
    val enabledCloudProviders: Set<String> = setOf("gemini", "groq", "cerebras"),
)

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val PROCESSING_MODE = stringPreferencesKey("processing_mode")
        val AI_MODEL_PREFERENCE = stringPreferencesKey("ai_model_preference")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val LOCATION_ENABLED = booleanPreferencesKey("location_enabled")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val THEME = stringPreferencesKey("theme")
        val PREFERRED_LANGUAGE = stringPreferencesKey("preferred_language")
        val AI_PROCESSING_MODE = stringPreferencesKey("ai_processing_mode")
        val CLOUD_FALLBACK_ENABLED = booleanPreferencesKey("cloud_fallback_enabled")
        val CLOUD_PROVIDERS = stringPreferencesKey("cloud_providers")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            processingMode = prefs[Keys.PROCESSING_MODE] ?: "quality",
            aiModelPreference = prefs[Keys.AI_MODEL_PREFERENCE] ?: "gemma-4-e2b",
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            locationEnabled = prefs[Keys.LOCATION_ENABLED] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            theme = prefs[Keys.THEME] ?: "system",
            preferredLanguage = prefs[Keys.PREFERRED_LANGUAGE]
                ?.let(AppLanguages::normalizeTag)
                ?: AppLanguages.defaultFromDevice(),
            aiProcessingMode = AiProcessingMode.fromKey(
                prefs[Keys.AI_PROCESSING_MODE] ?: AiProcessingMode.BALANCED.key
            ),
            cloudFallbackEnabled = prefs[Keys.CLOUD_FALLBACK_ENABLED] ?: true,
            enabledCloudProviders = prefs[Keys.CLOUD_PROVIDERS]
                ?.split(",")?.filter { it.isNotBlank() }?.toSet()
                ?: setOf("gemini", "groq", "cerebras"),
        )
    }

    suspend fun updateProcessingMode(mode: String) {
        context.dataStore.edit { it[Keys.PROCESSING_MODE] = mode }
    }

    suspend fun updateNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun updateAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_BACKUP_ENABLED] = enabled }
    }

    suspend fun updateLocationEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOCATION_ENABLED] = enabled }
    }

    suspend fun updateOnboardingCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun updateTheme(theme: String) {
        context.dataStore.edit { it[Keys.THEME] = theme }
    }

    suspend fun updatePreferredLanguage(language: String) {
        context.dataStore.edit { it[Keys.PREFERRED_LANGUAGE] = AppLanguages.normalizeTag(language) }
    }

    suspend fun updateAiProcessingMode(mode: AiProcessingMode) {
        context.dataStore.edit { it[Keys.AI_PROCESSING_MODE] = mode.key }
    }

    suspend fun updateCloudFallbackEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CLOUD_FALLBACK_ENABLED] = enabled }
    }

    suspend fun updateEnabledCloudProviders(providers: Set<String>) {
        context.dataStore.edit { it[Keys.CLOUD_PROVIDERS] = providers.joinToString(",") }
    }
}
```

### 12.2 `AiModule.kt` — REPLACE entire file

```kotlin
// File: app/src/main/java/com/memoryai/di/AiModule.kt
package com.memoryai.di

import android.util.Log
import com.memoryai.ai.contract.AiAnalysisEngine
import com.memoryai.ai.contract.AiAnalysisResult
import com.memoryai.ai.contract.AiInput
import com.memoryai.ai.contract.CloudAiAnalysisEngine
import com.memoryai.ai.contract.GemmaAiAnalysisEngine
import com.memoryai.ai.contract.MockAiAnalysisEngine
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.ai.policy.AiExecutionPolicy
import com.memoryai.core.ai.policy.AiExecutionRunner
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides
    @Singleton
    fun provideAiExecutionRunner(
        policy: AiExecutionPolicy,
        gemmaEngine: GemmaAiAnalysisEngine,
        cloudEngine: CloudAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine,
        modelManager: ModelManager,
    ): AiExecutionRunner {
        return AiExecutionRunner(policy, gemmaEngine, cloudEngine, mockEngine, modelManager)
    }

    @Provides
    @Singleton
    fun provideAiAnalysisEngine(
        modelManager: ModelManager,
        gemmaEngine: GemmaAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine
    ): AiAnalysisEngine {
        return DelegatingAiAnalysisEngine(modelManager, gemmaEngine, mockEngine)
    }
}

class DelegatingAiAnalysisEngine(
    private val modelManager: ModelManager,
    private val gemmaEngine: GemmaAiAnalysisEngine,
    private val mockEngine: MockAiAnalysisEngine
) : AiAnalysisEngine {

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        return if (modelManager.isGemmaReady) {
            Log.i("AiModule", "Using GemmaEngine")
            gemmaEngine.analyze(input)
        } else {
            Log.i("AiModule", "Using MockEngine (fallback)")
            mockEngine.analyze(input)
        }
    }

    override fun isAvailable(): Boolean =
        modelManager.isGemmaReady || mockEngine.isAvailable()
}
```

**Note:** `DelegatingAiAnalysisEngine` is KEPT for backward compatibility. The new `AiExecutionRunner` is the primary orchestrator used by the worker. The `AiAnalysisEngine` binding is still used by any other code that directly calls `analyze()` without policy context.

### 12.3 `UnifiedAnalysisWorker.kt` — MODIFICATIONS

**Change the constructor** to add 2 new parameters:

Add after `private val userPreferences: UserPreferences`:
```kotlin
    private val aiExecutionRunner: AiExecutionRunner,
    private val appStateMonitor: AppStateMonitor,
```

**Add these imports** at the top of the file:
```kotlin
import com.memoryai.core.ai.policy.AiExecutionResult
import com.memoryai.core.ai.policy.AiExecutionRunner
import com.memoryai.core.model.AiProcessingMode
import com.memoryai.core.model.AiTaskType
import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.system.AppStateMonitor
```

**In the `doWork()` method**, find the line that calls `aiAnalysisEngine.analyze(input)` and replace the analysis section with this pattern:

```kotlin
// Build execution context
val settings = userPreferences.settings.first()
val preCat = preCategorize(textForAi)
val execContext = appStateMonitor.buildContext(
    userMode = settings.aiProcessingMode,
    isGemmaReady = modelManager.isGemmaReady,
    isWhisperReady = modelManager.isWhisperReady,
    isCloudEnabled = settings.cloudFallbackEnabled,
    memoryCategory = preCat,
    taskType = AiTaskType.CATEGORIZATION,
    textLength = textForAi?.length ?: 0,
    isUserWaiting = false,
)

val execResult = aiExecutionRunner.execute(input, execContext)

when (execResult) {
    is AiExecutionResult.Success -> {
        val result = execResult.result
        memoryDao.updateProcessingStatus(
            memoryId,
            if (execResult.target == "cloud") ProcessingStatus.PROCESSING_CLOUD.jsonKey
            else ProcessingStatus.PROCESSING_LOCAL.jsonKey
        )

        // ... existing code that persists result.segments, actions, entities, etc. ...

        aiProcessingLogDao.insert(
            AiProcessingLogEntity(
                id = uuidGenerator.generate(),
                memoryId = memoryId,
                modelUsed = execResult.provider,
                promptType = "unified_analysis",
                inferenceMs = execResult.latencyMs,
                success = true,
                createdAt = System.currentTimeMillis(),
                executionTarget = execResult.target,
                routingReason = execResult.reason,
                providerName = execResult.provider,
                fallbackCount = execResult.fallbackCount,
                wasBackground = appStateMonitor.appLifecycleState.name == "BACKGROUND",
                batteryState = appStateMonitor.batteryState.name,
                networkState = appStateMonitor.networkState.name,
                taskType = AiTaskType.CATEGORIZATION.key,
                userMode = settings.aiProcessingMode.key,
            )
        )
    }
    is AiExecutionResult.Deferred -> {
        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_RETRY.jsonKey)
        return Result.retry()
    }
    is AiExecutionResult.NeedsConsent -> {
        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_CLOUD_CONSENT.jsonKey)
        return Result.success()
    }
    is AiExecutionResult.Failed -> {
        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.FAILED.jsonKey)
        aiProcessingLogDao.insert(
            AiProcessingLogEntity(
                id = uuidGenerator.generate(),
                memoryId = memoryId,
                modelUsed = "unknown",
                promptType = "unified_analysis",
                inferenceMs = 0,
                success = false,
                errorMessage = execResult.error,
                createdAt = System.currentTimeMillis(),
                executionTarget = "none",
                routingReason = execResult.reason,
                wasBackground = appStateMonitor.appLifecycleState.name == "BACKGROUND",
                batteryState = appStateMonitor.batteryState.name,
                networkState = appStateMonitor.networkState.name,
                taskType = AiTaskType.CATEGORIZATION.key,
                userMode = settings.aiProcessingMode.key,
            )
        )
        return Result.retry()
    }
}
```

**Add `preCategorize` as a private helper** in the worker or as a companion object function:

```kotlin
private fun preCategorize(text: String?): MemoryCategory? {
    if (text == null) return null
    val lower = text.lowercase()
    val financialHints = listOf("r$", "pagar", "conta", "dinheiro", "salário", "pix", "banco",
        "pay", "bill", "money", "salary", "budget", "investment")
    val healthHints = listOf("médico", "remédio", "dor", "hospital", "sintoma", "pressão",
        "doctor", "medicine", "pain", "symptom", "health")
    val personHints = listOf("conheci", "conversei", "namorad", "esposa", "marido", "amigo",
        "met", "talked to", "girlfriend", "boyfriend", "wife", "husband", "friend")
    return when {
        financialHints.any { lower.contains(it) } -> MemoryCategory.FINANCIAL
        healthHints.any { lower.contains(it) } -> MemoryCategory.HEALTH
        personHints.any { lower.contains(it) } -> MemoryCategory.PERSON
        else -> null
    }
}
```

**Also update** any existing reference to `ProcessingStatus.PROCESSING` in this file to `ProcessingStatus.PROCESSING_LOCAL`.

---

## 13. PHASE 9 — Settings UI

Add a new section in `SettingsScreen.kt` for AI Processing configuration. The exact composable code depends on the current layout, but here is the spec:

### 13.1 Processing Mode Radio Group

```kotlin
@Composable
private fun AiProcessingSection(
    currentMode: AiProcessingMode,
    onModeSelected: (AiProcessingMode) -> Unit,
    cloudEnabled: Boolean,
    onCloudEnabledChanged: (Boolean) -> Unit,
) {
    StitchSectionLabel(text = "AI Processing")

    AiProcessingMode.entries.forEach { mode ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onModeSelected(mode) }
                .padding(vertical = 8.dp, horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = currentMode == mode,
                onClick = { onModeSelected(mode) }
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = mode.displayName,
                    style = StitchTheme.typography.bodyMedium
                )
                Text(
                    text = when (mode) {
                        AiProcessingMode.BALANCED -> "Best speed + privacy balance"
                        AiProcessingMode.LOCAL_ONLY -> "Everything on device. Slower."
                        AiProcessingMode.CLOUD_FIRST -> "Fastest. Sends content to providers."
                        AiProcessingMode.ASK_SENSITIVE -> "Asks before sending sensitive content."
                    },
                    style = StitchTheme.typography.bodySmall,
                    color = StitchTheme.colors.textSecondary
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    Text(
        text = "Cloud processing may send memory content to external AI providers (Google Gemini, Groq, Cerebras). Data is processed but not stored.",
        style = StitchTheme.typography.bodySmall,
        color = StitchTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = 16.dp)
    )
}
```

### 13.2 SettingsViewModel changes

Add to `SettingsViewModel`:
```kotlin
fun updateAiProcessingMode(mode: AiProcessingMode) {
    viewModelScope.launch { userPreferences.updateAiProcessingMode(mode) }
}
fun updateCloudFallbackEnabled(enabled: Boolean) {
    viewModelScope.launch { userPreferences.updateCloudFallbackEnabled(enabled) }
}
```

---

## 14. PHASE 10 — Backend (Vercel TypeScript)

### 14.1 Project Setup

Create a new directory `memoryai-backend/` (can be in the same repo or a separate one).

### 14.2 `package.json`

```json
{
  "name": "memoryai-backend",
  "version": "1.0.0",
  "type": "module",
  "scripts": {
    "dev": "vercel dev",
    "build": "tsc",
    "typecheck": "tsc --noEmit"
  },
  "dependencies": {
    "groq-sdk": "^0.5.0",
    "formidable": "^3.5.1"
  },
  "devDependencies": {
    "@types/node": "^20.10.0",
    "@types/formidable": "^3.4.5",
    "@vercel/node": "^3.0.0",
    "typescript": "^5.3.0",
    "vercel": "^32.0.0"
  },
  "engines": { "node": ">=18.0.0" }
}
```

### 14.3 `tsconfig.json`

```json
{
  "compilerOptions": {
    "target": "ES2022",
    "module": "ESNext",
    "moduleResolution": "bundler",
    "strict": true,
    "esModuleInterop": true,
    "skipLibCheck": true,
    "outDir": "./dist",
    "rootDir": ".",
    "declaration": true,
    "resolveJsonModule": true
  },
  "include": ["src/**/*.ts", "api/**/*.ts"],
  "exclude": ["node_modules", "dist"]
}
```

### 14.4 `vercel.json`

```json
{
  "version": 2,
  "buildCommand": "npm run build",
  "outputDirectory": "public",
  "functions": {
    "api/analyze-memory.ts": { "memory": 1024, "maxDuration": 30 },
    "api/transcribe.ts": { "memory": 1024, "maxDuration": 30 },
    "api/chat.ts": { "memory": 512, "maxDuration": 15 },
    "api/health.ts": { "memory": 128, "maxDuration": 5 }
  },
  "routes": [
    { "src": "/api/(.*)", "dest": "/api/$1" }
  ]
}
```

### 14.5 Environment Variables (set in Vercel dashboard, NEVER committed)

```
GEMINI_API_KEY=AIza...
GROQ_API_KEY=gsk_...
CEREBRAS_API_KEY=csk-...
MISTRAL_API_KEY=...
CF_API_TOKEN=...
CF_ACCOUNT_ID=...
OPENROUTER_API_KEY=sk-or-...
XAI_API_KEY=xai-...  (optional, paid only)
```

### 14.6 Backend Source Files

All backend TypeScript files (`types.ts`, `BaseProvider.ts`, `GeminiProvider.ts`, `GroqProvider.ts`, `CerebrasProvider.ts`, `MistralProvider.ts`, `CloudflareProvider.ts`, `OpenRouterProvider.ts`, `CloudAiRouter.ts`, `memoryAnalysis.ts`, `analyze-memory.ts`, `health.ts`) are specified with complete code in `docs/CLOUD-AI-ROUTER-MULTI-PROVIDER-REPORT.md` sections 7.2 through 7.15. Copy those files exactly as written.

**Summary of key backend files and their locations in the report:**

| File | Report 2 Section | Lines in Report |
|------|-----------------|-----------------|
| `src/router/types.ts` | Section 7.2 | Complete TypeScript interfaces |
| `src/providers/BaseProvider.ts` | Section 7.3 | Abstract class with daily/cooldown tracking |
| `src/providers/GeminiProvider.ts` | Section 7.4 | Google Gemini REST API |
| `src/providers/GroqProvider.ts` | Section 7.5 | Groq SDK (`groq-sdk`) |
| `src/providers/CerebrasProvider.ts` | Section 7.6 | OpenAI-compatible REST |
| `src/providers/MistralProvider.ts` | Section 7.7 | OpenAI-compatible REST |
| `src/providers/CloudflareProvider.ts` | Section 7.8 | Cloudflare account-scoped REST |
| `src/providers/OpenRouterProvider.ts` | Section 7.9 | OpenAI-compatible with headers |
| `src/router/CloudAiRouter.ts` | Section 7.10 | Core routing with critical/auxiliary queues |
| `src/prompts/memoryAnalysis.ts` | Section 7.11 | Shared prompt template |
| `api/analyze-memory.ts` | Section 7.12 | Main endpoint with `_meta` response |
| `api/health.ts` | Section 7.13 | Provider status endpoint |

### 14.7 Provider Priority (Critical Tasks)

```
1. Gemini 2.5 Flash-Lite (1,000 RPD, best structured JSON)
2. Groq llama-4-scout (1,000 RPD, ultra-fast)
3. Cerebras gpt-oss-120b (14,400 RPD, high quality)
4. Mistral Large 2411 (generous free pool)
5. Cloudflare Workers AI (~877 RPD)
6. OpenRouter free models (200 RPD)
```

### 14.8 Deploy and Test

```bash
cd memoryai-backend
npm install
vercel env pull .env.local   # if vars already set in dashboard
vercel dev                    # local testing
curl -X POST http://localhost:3000/api/analyze-memory \
  -H "Content-Type: application/json" \
  -d '{"text":"Preciso pagar a conta de luz até sexta. R$ 350.","language":"pt-BR"}'

# Deploy to production
vercel --prod
```

After deployment, update `NetworkModule.kt` with the actual URL.

---

## 15. PHASE 11 — Validation Checklist

### 15.1 Build Verification

- [ ] `./gradlew assembleDebug` compiles without errors
- [ ] No unresolved references to old `ProcessingStatus.PROCESSING`
- [ ] Room schema export generates correctly (check `app/schemas/`)
- [ ] All new Hilt providers are resolvable (no missing `@Inject` constructors)

### 15.2 Functional Tests

- [ ] **Offline mode:** Turn off WiFi. Capture memory. Verify it processes locally (Gemma or Mock).
- [ ] **Cloud mode:** Set CLOUD_FIRST in settings. Capture memory. Verify `_meta.provider` appears in logs.
- [ ] **Balanced mode:** Default. Capture short text in foreground. Verify local processing.
- [ ] **Balanced mode:** Capture long text. Verify cloud processing.
- [ ] **Battery low:** Simulate low battery. Verify cloud is preferred.
- [ ] **Rate limit:** Backend returns 503. Verify local fallback activates.
- [ ] **Sensitive content:** Type "preciso pagar conta" in ASK_SENSITIVE mode. Verify consent dialog.
- [ ] **Background:** Capture memory and immediately press home. Verify worker completes.
- [ ] **DB migration:** Install old APK (version 2), capture memories, then install new APK (version 3). Verify no data loss.

### 15.3 Analytics Verification

Run these SQL queries on the device database after several test captures:

```sql
-- Verify logs are being written with new fields
SELECT id, execution_target, routing_reason, provider_name, fallback_count, 
       was_background, battery_state, network_state, task_type, user_mode
FROM ai_processing_log ORDER BY created_at DESC LIMIT 10;

-- Check local vs cloud split
SELECT execution_target, COUNT(*) as count
FROM ai_processing_log GROUP BY execution_target;

-- Provider failure rate
SELECT provider_name, 
       SUM(CASE WHEN success THEN 1 ELSE 0 END) as successes,
       SUM(CASE WHEN NOT success THEN 1 ELSE 0 END) as failures
FROM ai_processing_log 
WHERE provider_name IS NOT NULL
GROUP BY provider_name;
```

### 15.4 Edge Cases

- [ ] Empty text input → `CloudAiAnalysisEngine.buildEmptyResult()` returns valid result
- [ ] Backend completely down → All providers exhausted → 503 → Android local fallback
- [ ] Gemma model not downloaded + offline → `AiExecutionResult.Deferred` → `Result.retry()`
- [ ] User toggles mode mid-processing → Next worker run uses new mode (no race condition)
- [ ] Very long text (>4000 chars) → Backend truncates to 4000 in prompt → Still works

---

## Appendix A: Common Mistakes to Avoid

1. **DO NOT** put API keys in `BuildConfig`, `strings.xml`, or any Android-side file.
2. **DO NOT** call AI providers directly from Android. Always go through the Vercel proxy.
3. **DO NOT** use `ProcessingStatus.PROCESSING` — it no longer exists. Use `PROCESSING_LOCAL` or `PROCESSING_CLOUD`.
4. **DO NOT** forget to register `MIGRATION_2_3` in the database builder. Missing migrations cause crashes.
5. **DO NOT** use `runBlocking` in the network module or anywhere on the main thread.
6. **DO NOT** forget the trailing slash in the Retrofit `BASE_URL`.
7. **DO NOT** add `@Inject constructor` to `AiExecutionPolicy` and `AppStateMonitor` — they already have it. Hilt will auto-provide them.
8. **DO NOT** modify `AiAnalysisEngine.kt` interface — it is the stable contract. Add new implementations, don't change the interface.

## Appendix B: File Dependency Order

Create/modify files in this exact order to avoid compilation errors:

```
1. gradle/libs.versions.toml          (add versions + libraries)
2. app/build.gradle.kts               (add implementation lines, sync gradle)
3. AiProcessingMode.kt                (new enum, no dependencies)
4. AiTaskType.kt                      (new enum, no dependencies)
5. AppLifecycleState.kt               (new enum, no dependencies)
6. NetworkState.kt                    (new enum, no dependencies)
7. BatteryState.kt                    (new enum, no dependencies)
8. AiExecutionContext.kt              (depends on enums above)
9. AiExecutionTarget.kt              (new enum, no dependencies)
10. AiRoutingDecision.kt             (depends on AiExecutionTarget)
11. AiExecutionResult.kt             (depends on AiAnalysisResult)
12. ProcessingStatus.kt              (MODIFY existing, update all references)
13. MemoryAiApiModels.kt             (new DTOs, depends on Gson)
14. MemoryAiApiService.kt            (depends on DTOs above)
15. NetworkModule.kt                 (depends on MemoryAiApiService)
16. CloudApiException.kt             (simple exception class)
17. CloudAiAnalysisEngine.kt         (depends on MemoryAiApiService, DTOs, models)
18. AppStateMonitor.kt               (depends on system enums, ProcessLifecycleOwner)
19. AiExecutionPolicy.kt             (depends on context, enums, target)
20. AiExecutionRunner.kt             (depends on policy, engines, ModelManager)
21. AiProcessingLogEntity.kt         (MODIFY existing, add columns)
22. AppDatabase.kt                   (MODIFY existing, bump version, add migration)
23. UserPreferences.kt               (MODIFY existing, add AiProcessingMode fields)
24. AiModule.kt                      (MODIFY existing, add AiExecutionRunner provider)
25. UnifiedAnalysisWorker.kt         (MODIFY existing, use AiExecutionRunner)
26. DatabaseModule.kt                (MODIFY existing, add migration registration)
```

---

*This document is the single source of truth for implementing hybrid AI processing in Memory AI. Follow it exactly.*

*Generated: 2026-04-27*
*Source reports: EXTERNAL-PROCESSING-INTEGRATION-REPORT.md, CLOUD-AI-ROUTER-MULTI-PROVIDER-REPORT.md, HYBRID-AI-EXECUTION-POLICY-REPORT.md*
