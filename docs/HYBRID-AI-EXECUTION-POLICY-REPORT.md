# Hybrid AI Execution Policy Report

## Memory AI — Intelligent Routing Between Local & Cloud Processing

**Date:** 2026-04-27  
**Status:** Planning / Pre-Implementation  
**Depends on:** `EXTERNAL-PROCESSING-INTEGRATION-REPORT.md`, `CLOUD-AI-ROUTER-MULTI-PROVIDER-REPORT.md`

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [The Four User Modes](#2-the-four-user-modes)
3. [Execution Context: Signals That Drive Routing](#3-execution-context)
4. [Task Types & Default Routing Table](#4-task-types)
5. [Decision Engine: AiExecutionPolicy](#5-decision-engine)
6. [Sensitive Memory Protection](#6-sensitive-memory-protection)
7. [Free Tier Budget & Realistic Capacity](#7-free-tier-budget)
8. [Foreground vs Background Strategy](#8-foreground-vs-background)
9. [Processing Status Lifecycle](#9-processing-status-lifecycle)
10. [Decision Logging & Analytics](#10-decision-logging)
11. [Full Kotlin Implementation](#11-full-implementation)
12. [Updated Worker Integration](#12-updated-worker)
13. [Updated AiModule DI](#13-updated-di)
14. [Updated UserPreferences](#14-updated-preferences)
15. [Settings UI Spec](#15-settings-ui)
16. [Database Migration](#16-database-migration)
17. [Implementation Checklist](#17-checklist)

---

## 1. Executive Summary

Memory AI's processing must not be "local or cloud" — it must be a **context-aware hybrid router** that makes the smartest choice per task, per moment.

**Core principle:** `Save first. Process later. Never lose data.`

The system evaluates **7 signals** to decide where each task runs:

1. User's chosen mode (Balanced / Local Only / Cloud First / Ask Sensitive)
2. App lifecycle state (foreground / background)
3. Network connectivity (online / offline / metered)
4. Battery level (normal / low / charging)
5. Model availability (Gemma ready / Whisper ready)
6. Memory sensitivity (health / financial / personal = sensitive)
7. Task type (transcription / categorization / chat / summary)

The default mode (**Balanced**) delivers the best experience: fast when the user is watching, reliable when they walk away, private when the content is sensitive, and offline-capable when there's no network.

---

## 2. The Four User Modes

### 2.1 Mode Definitions

```kotlin
enum class AiProcessingMode(val key: String, val displayName: String) {
    BALANCED("balanced", "Balanced (Recommended)"),
    LOCAL_ONLY("local_only", "Local Only"),
    CLOUD_FIRST("cloud_first", "Cloud First"),
    ASK_SENSITIVE("ask_sensitive", "Ask for Sensitive");
}
```

### 2.2 Mode Behavior Summary

| Mode | Description | When Local | When Cloud | Privacy |
|------|------------|-----------|-----------|---------|
| **Balanced** | Smart routing per context | Foreground + short tasks, offline, sensitive content, model ready | Background + heavy tasks, interactive/chat, battery low | Sensitive stays local by default |
| **Local Only** | Everything on device | Always | Never (saves as pending if local fails) | Maximum |
| **Cloud First** | Fastest results | Only if offline or cloud fails | Always when online | Minimum (user opted in) |
| **Ask Sensitive** | Like Balanced but prompts | Same as Balanced for non-sensitive | Same as Balanced, but shows consent dialog for health/financial/personal | High |

### 2.3 Default Mode

**Balanced** is the default after onboarding. The user can change it in Settings > AI Processing.

---

## 3. Execution Context

Every time a task needs AI processing, the system collects an `AiExecutionContext` snapshot:

```kotlin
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

enum class AppLifecycleState { FOREGROUND, BACKGROUND }

enum class NetworkState { ONLINE, OFFLINE, METERED }

enum class BatteryState { NORMAL, LOW, CHARGING }
```

### 3.1 How Each Signal Is Collected

| Signal | Source | Code |
|--------|--------|------|
| App lifecycle | `ProcessLifecycleOwner` | `lifecycle.currentState.isAtLeast(STARTED)` |
| Network | `ConnectivityManager` | `NET_CAPABILITY_INTERNET` + `NET_CAPABILITY_NOT_METERED` |
| Battery | `BatteryManager` | `EXTRA_LEVEL` / `EXTRA_SCALE`, `EXTRA_STATUS == CHARGING` |
| Gemma ready | `ModelManager.isGemmaReady` | Already exists |
| Whisper ready | `ModelManager.isWhisperReady` | Already exists |
| Cloud enabled | `UserPreferences` | New field `cloudFallbackEnabled` |
| Memory category | Pre-categorization or existing | `MemoryEntity.category` |
| Task type | Caller specifies | Enum passed by caller |
| Text length | `rawText.length` | Direct |
| User waiting | Foreground + interactive screen | Chat, capture confirmation |

### 3.2 `AppStateMonitor.kt`

```kotlin
package com.memoryai.core.system

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.lifecycle.Lifecycle
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppStateMonitor @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val appLifecycleState: AppLifecycleState
        get() {
            val lifecycle = ProcessLifecycleOwner.get().lifecycle
            return if (lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
                AppLifecycleState.FOREGROUND
            else
                AppLifecycleState.BACKGROUND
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

## 4. Task Types & Default Routing Table

### 4.1 Task Type Enum

```kotlin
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

### 4.2 Routing Table (Balanced Mode)

| Task | Foreground | Background | Offline | Battery Low | Sensitive |
|------|-----------|-----------|---------|------------|-----------|
| **Save audio/text/photo** | Local always | Local always | Local always | Local always | Local always |
| **Transcription (short <2min)** | Local Whisper | Local Whisper | Local Whisper | Cloud* | Local Whisper |
| **Transcription (long >2min)** | Cloud first | Cloud | Local Whisper | Cloud | Local Whisper |
| **Categorization** | Local if ready, else cloud | Cloud if allowed | Local | Cloud | Local |
| **Entity extraction** | Cloud (faster) | Cloud | Local | Cloud | Local |
| **Chat response** | Cloud (user waiting) | N/A | Local | Cloud | Local + disclaimer |
| **Summary** | Cloud (faster) | Cloud | Local | Cloud | Local |
| **OCR** | Local ML Kit | Local ML Kit | Local ML Kit | Local ML Kit | Local ML Kit |
| **Meeting summary** | Hybrid: STT local, summary cloud | Cloud for full pipeline | Local | Cloud | Local |
| **Weekly digest** | Cloud (heavy) | Cloud (scheduled) | Defer | Cloud | Local |
| **Semantic search** | Local if indexed | Local if indexed | Local | Local | Local |

*Cloud when battery low = offload CPU-heavy work to save battery

### 4.3 Priority Explanation

- **Save** is ALWAYS local and ALWAYS immediate. No exceptions.
- **OCR** is always local (ML Kit is fast and free).
- **Chat** is always cloud-first because the user is actively waiting.
- **Categorization** prefers local in foreground (user has the app open, model is likely warm).
- **Heavy tasks** (meeting summary, weekly digest) prefer cloud to avoid draining battery/CPU.

---

## 5. Decision Engine: AiExecutionPolicy

### 5.1 Core Interface

```kotlin
package com.memoryai.core.ai.policy

import com.memoryai.core.system.AiExecutionContext

enum class AiExecutionTarget {
    LOCAL,
    CLOUD,
    CLOUD_WITH_LOCAL_FALLBACK,
    LOCAL_WITH_CLOUD_FALLBACK,
    DEFER,
    ASK_USER;
}

data class AiRoutingDecision(
    val target: AiExecutionTarget,
    val reason: String,
    val provider: String? = null,
)
```

### 5.2 `AiExecutionPolicy.kt`

```kotlin
package com.memoryai.core.ai.policy

import com.memoryai.core.model.MemoryCategory
import com.memoryai.core.system.*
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

    // ── LOCAL ONLY ──────────────────────────────────────────────

    private fun decideLocalOnly(ctx: AiExecutionContext): AiRoutingDecision {
        if (canRunLocally(ctx)) {
            return AiRoutingDecision(AiExecutionTarget.LOCAL, "user_chose_local_only")
        }
        return AiRoutingDecision(AiExecutionTarget.DEFER, "local_only_but_model_not_ready")
    }

    // ── CLOUD FIRST ─────────────────────────────────────────────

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

    // ── ASK SENSITIVE ───────────────────────────────────────────

    private fun decideAskSensitive(ctx: AiExecutionContext): AiRoutingDecision {
        val balanced = decideBalanced(ctx)
        if (balanced.target in listOf(AiExecutionTarget.CLOUD, AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK)) {
            if (isSensitiveCategory(ctx.memoryCategory)) {
                return AiRoutingDecision(AiExecutionTarget.ASK_USER, "sensitive_memory_needs_consent")
            }
        }
        return balanced
    }

    // ── BALANCED (The Core Logic) ───────────────────────────────

    private fun decideBalanced(ctx: AiExecutionContext): AiRoutingDecision {

        // Rule 1: No network → local or defer
        if (ctx.networkState == NetworkState.OFFLINE) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "offline")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "offline_no_local_model")
        }

        // Rule 2: Cloud not enabled → local
        if (!ctx.isCloudEnabled) {
            return if (canRunLocally(ctx))
                AiRoutingDecision(AiExecutionTarget.LOCAL, "cloud_disabled_by_user")
            else
                AiRoutingDecision(AiExecutionTarget.DEFER, "cloud_disabled_no_local_model")
        }

        // Rule 3: Sensitive content → local by default
        if (isSensitiveCategory(ctx.memoryCategory) && canRunLocally(ctx)) {
            return AiRoutingDecision(
                AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
                "sensitive_prefers_local"
            )
        }

        // Rule 4: OCR → always local
        if (ctx.taskType == AiTaskType.OCR) {
            return AiRoutingDecision(AiExecutionTarget.LOCAL, "ocr_always_local")
        }

        // Rule 5: Chat/interactive → cloud first (user is waiting)
        if (ctx.taskType == AiTaskType.CHAT_RESPONSE && ctx.isUserWaiting) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "chat_user_waiting"
            )
        }

        // Rule 6: Battery low → prefer cloud to save CPU
        if (ctx.batteryState == BatteryState.LOW) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "battery_low_offload_to_cloud"
            )
        }

        // Rule 7: Background + heavy task → cloud (more reliable)
        if (ctx.appState == AppLifecycleState.BACKGROUND && isHeavyTask(ctx.taskType)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "background_heavy_task"
            )
        }

        // Rule 8: Background + any task → try local first, cloud fallback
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

        // Rule 9: Foreground + local model ready + short text → local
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

        // Rule 10: Foreground + long text or heavy task → cloud
        if (ctx.appState == AppLifecycleState.FOREGROUND && isHeavyTask(ctx.taskType)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "foreground_heavy_task"
            )
        }

        // Rule 11: Foreground + no local model → cloud
        if (!canRunLocally(ctx)) {
            return AiRoutingDecision(
                AiExecutionTarget.CLOUD_WITH_LOCAL_FALLBACK,
                "no_local_model_available"
            )
        }

        // Rule 12: Default balanced → local first, cloud fallback
        return AiRoutingDecision(
            AiExecutionTarget.LOCAL_WITH_CLOUD_FALLBACK,
            "balanced_default"
        )
    }

    // ── Helpers ─────────────────────────────────────────────────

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

### 5.3 Decision Flow Diagram

```
                    ┌──────────────────┐
                    │  AiExecutionPolicy │
                    │     .decide()     │
                    └────────┬─────────┘
                             │
                    ┌────────▼─────────┐
                    │  What mode is    │
                    │  the user in?    │
                    └────────┬─────────┘
            ┌────────────────┼────────────────┬──────────────┐
            ▼                ▼                ▼              ▼
       LOCAL_ONLY       CLOUD_FIRST     ASK_SENSITIVE    BALANCED
            │                │                │              │
       Can run local?    Online?          Is sensitive?   ┌──┤
       ├ YES → LOCAL     ├ YES → CLOUD    ├ YES → ASK    │  │
       └ NO  → DEFER     └ NO  → LOCAL    └ NO  → BALANCED  │
                                                             │
                                          ┌──────────────────┘
                                          ▼
                                    ┌─────────────┐
                                    │  BALANCED    │
                                    │  12 Rules    │
                                    └──────┬──────┘
                                           │
                     ┌─────────────────────┼─────────────────────┐
                     │                     │                     │
                  OFFLINE?            SENSITIVE?           FOREGROUND?
                     │                     │                     │
                LOCAL/DEFER          LOCAL+FALLBACK        ┌─────┴─────┐
                                                     Short text   Heavy task
                                                          │           │
                                                   LOCAL+FALLBACK  CLOUD+FALLBACK
```

---

## 6. Sensitive Memory Protection

### 6.1 Sensitive Categories

| Category | Why Sensitive | Cloud Allowed? |
|----------|-------------|---------------|
| `HEALTH` | Medical data, symptoms, medications | Only with explicit consent |
| `FINANCIAL` | Money, bills, salary, investments | Only with explicit consent |
| `PERSON` | Personal contacts, relationships | Only with explicit consent |
| `TASK` | Not sensitive | Yes |
| `IDEA` | Not sensitive | Yes |
| `EVENT` | Not sensitive | Yes |
| `SHOPPING` | Not sensitive | Yes |
| `LOCATION` | Mildly sensitive | Yes (low risk) |
| `LEARNING` | Not sensitive | Yes |
| `GENERAL` | Unknown | Yes |

### 6.2 Pre-Categorization for Sensitivity

**Problem:** We need to know the category BEFORE we send to cloud, but categorization IS the task.

**Solution:** A lightweight local keyword check (already exists in `GemmaAiAnalysisEngine.detectCategoryByKeywords()`):

```kotlin
fun preCategorize(text: String): MemoryCategory? {
    val lower = text.lowercase()
    val financialHints = listOf("r$", "pagar", "conta", "dinheiro", "salário", "pix", "banco")
    val healthHints = listOf("médico", "remédio", "dor", "hospital", "sintoma", "pressão")
    val personHints = listOf("conheci", "conversei", "namorad", "esposa", "marido", "amigo")
    
    return when {
        financialHints.any { lower.contains(it) } -> MemoryCategory.FINANCIAL
        healthHints.any { lower.contains(it) } -> MemoryCategory.HEALTH
        personHints.any { lower.contains(it) } -> MemoryCategory.PERSON
        else -> null
    }
}
```

This is a **fast, zero-inference heuristic** that runs in <1ms. It catches obvious sensitive content before any cloud call happens.

### 6.3 ASK_SENSITIVE User Dialog

When the policy returns `ASK_USER`, the UI shows:

```
┌─────────────────────────────────────────────┐
│                                             │
│  ⚠ This memory may contain sensitive        │
│    information (health/financial/personal).  │
│                                             │
│  Cloud processing sends the text to          │
│  external AI services for analysis.          │
│                                             │
│  ┌──────────────┐  ┌───────────────────┐   │
│  │ Keep Local   │  │ Allow Cloud Once  │   │
│  └──────────────┘  └───────────────────┘   │
│                                             │
│  □ Remember my choice for this category     │
│                                             │
└─────────────────────────────────────────────┘
```

---

## 7. Free Tier Budget & Realistic Capacity

### 7.1 Recommended Combo (3 Providers)

| Provider | Model | RPD | TPD | Real Analyses/Day* |
|----------|-------|-----|-----|--------------------|
| Gemini 2.5 Flash-Lite | gemini-2.5-flash-lite | 1,000 | 250K TPM | ~1,000 |
| Groq | llama-3.1-8b-instant | 14,400 | 500K | ~250 (TPM bottleneck) |
| Cerebras | gpt-oss-120b | 14,400 | 1M | ~500 |
| **Total cloud** | — | — | — | **~1,750** |

*Assuming ~2,000 tokens per analysis (prompt + schema + response)

### 7.2 With Prompt Optimization

| Token Budget | Analyses/Day |
|-------------|-------------|
| ~1,000 tokens/analysis | ~2,500 |
| ~2,000 tokens/analysis | ~1,750 |
| ~4,000 tokens/analysis | ~1,300 |

### 7.3 User Capacity (With Local Handling 80%)

If local Gemma processes 80% of memories, only 20% hit cloud:

| Users | Memories/Day | Cloud Analyses (20%) | Feasible? |
|-------|-------------|---------------------|-----------|
| 1 (personal) | 50 | 10 | Very easy |
| 20 (beta small) | 400 | 80 | Easy |
| 50 (beta medium) | 1,000 | 200 | Comfortable |
| 100 (beta large) | 2,000 | 400 | OK with 3 providers |
| 200 (public) | 4,000 | 800 | Tight but possible |
| 500+ (scale) | 10,000+ | 2,000+ | Need paid tiers |

### 7.4 The 80/20 Rule

```
┌──────────────────────────────────────────────────┐
│  Total memories: 100%                            │
│                                                  │
│  ████████████████████████████████████████  80%    │
│  ▲ LOCAL (Gemma on-device)                       │
│    - User has app open                           │
│    - Short text (<800 chars)                     │
│    - Sensitive content                           │
│    - Offline                                     │
│    - Quick categorization                        │
│                                                  │
│  ████████  20%                                   │
│  ▲ CLOUD (Gemini → Cerebras → Groq)             │
│    - Background processing                       │
│    - Long text/heavy analysis                    │
│    - Chat (user waiting)                         │
│    - Model not downloaded                        │
│    - Battery low                                 │
│    - Weekly digests/reports                       │
│                                                  │
│  1,750 cloud analyses/day ÷ 0.20 =              │
│  ~8,750 total memories/day sustainable           │
│  ~437 users × 20 memories each                   │
└──────────────────────────────────────────────────┘
```

---

## 8. Foreground vs Background Strategy

### 8.1 Foreground (User Has App Open)

```
User captures memory
  │
  ├── Save immediately (Room DB, status = SAVED)
  │
  ├── Is text short + local model ready?
  │   ├── YES → Run local analysis inline (coroutine, ~5-10s)
  │   │         Show progress indicator in UI
  │   │         Update status: SAVED → PROCESSING → DONE
  │   └── NO  → Enqueue WorkManager (expedited)
  │             Show "Analyzing..." badge
  │             Result appears when ready
  │
  └── Is user in Chat/Assistant?
      └── Cloud first (user expects fast response)
```

### 8.2 Background (App Closed)

```
WorkManager wakes UnifiedAnalysisWorker
  │
  ├── Collect AiExecutionContext
  │   (appState = BACKGROUND, check battery, network, etc.)
  │
  ├── AiExecutionPolicy.decide(context)
  │
  ├── Decision: LOCAL_WITH_CLOUD_FALLBACK?
  │   ├── Try local Gemma analysis
  │   │   ├── Success → Done
  │   │   └── Failure/Timeout (>30s) → Cloud fallback
  │   └── Cloud fallback
  │       ├── Success → Done
  │       └── Failure → Result.retry() (exponential backoff)
  │
  ├── Decision: CLOUD_WITH_LOCAL_FALLBACK?
  │   ├── Try cloud (Gemini → Cerebras → Groq)
  │   │   ├── Success → Done
  │   │   └── All providers fail → Try local
  │   └── Local fallback
  │       ├── Success → Done
  │       └── Failure → Result.retry()
  │
  └── Decision: DEFER?
      └── Return Result.retry()
          WorkManager will try again later
```

### 8.3 Why Background Prefers Cloud

Android aggressively limits background processing:

| Android Restriction | Impact on Local AI | Cloud Alternative |
|--------------------|-------------------|-------------------|
| Doze mode | CPU suspended periodically | HTTP request completes fast |
| App Standby buckets | Limited execution windows | Single quick request |
| Battery Saver | CPU throttled, GPU limited | Offload to cloud |
| OEM restrictions (Samsung, Xiaomi) | Background kills | Quick cloud call survives |
| Thermal throttling | Gemma inference slowed | Cloud unaffected |

**Conclusion:** Cloud is MORE RELIABLE in background. Local is preferred in foreground where the OS gives full resources.

---

## 9. Processing Status Lifecycle

### 9.1 Extended Status Enum

```kotlin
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

### 9.2 State Machine

```
             ┌─────────┐
             │  SAVED   │
             └────┬─────┘
                  │ enqueueAnalysis()
                  ▼
          ┌──────────────┐
          │  PENDING_AI  │
          └──────┬───────┘
                 │ Worker starts
        ┌────────┼──────────┐
        ▼                   ▼
┌───────────────┐   ┌──────────────────┐
│PROCESSING_LOCAL│   │PROCESSING_CLOUD  │
└───────┬───────┘   └────────┬─────────┘
        │                    │
   ┌────┼────┐          ┌───┼────┐
   ▼         ▼          ▼        ▼
 DONE    FAILED?    DONE     FAILED?
         │                   │
         ▼                   ▼
   ┌──────────┐        ┌──────────┐
   │ Fallback │        │ Fallback │
   │ to Cloud │        │ to Local │
   └──────────┘        └──────────┘
         │                   │
    ┌────┼────┐         ┌───┼────┐
    ▼         ▼         ▼        ▼
  DONE   PENDING_RETRY DONE  PENDING_RETRY
```

### 9.3 UI Status Badges

| Status | Badge | Color |
|--------|-------|-------|
| `SAVED` | "Saved" | Gray |
| `PENDING_AI` | "Queued" | Blue |
| `PROCESSING_LOCAL` | "Analyzing locally..." | Blue + spinner |
| `PROCESSING_CLOUD` | "Analyzing (cloud)..." | Purple + spinner |
| `PENDING_CLOUD_CONSENT` | "Needs permission" | Orange |
| `PENDING_RETRY` | "Will retry" | Yellow |
| `DONE` | (no badge) | — |
| `FAILED` | "Analysis failed" | Red |

---

## 10. Decision Logging & Analytics

### 10.1 Extended `AiProcessingLogEntity`

```kotlin
@Entity(tableName = "ai_processing_log", ...)
data class AiProcessingLogEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "memory_id") val memoryId: String? = null,
    @ColumnInfo(name = "model_used") val modelUsed: String,
    @ColumnInfo(name = "prompt_type") val promptType: String,
    @ColumnInfo(name = "input_tokens") val inputTokens: Int? = null,
    @ColumnInfo(name = "output_tokens") val outputTokens: Int? = null,
    @ColumnInfo(name = "inference_ms") val inferenceMs: Int,
    val success: Boolean = true,
    @ColumnInfo(name = "error_message") val errorMessage: String? = null,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    // ─── NEW FIELDS ───────────────────────────
    @ColumnInfo(name = "execution_target") val executionTarget: String? = null,
    @ColumnInfo(name = "routing_reason") val routingReason: String? = null,
    @ColumnInfo(name = "provider_name") val providerName: String? = null,
    @ColumnInfo(name = "fallback_count") val fallbackCount: Int = 0,
    @ColumnInfo(name = "was_background") val wasBackground: Boolean = false,
    @ColumnInfo(name = "battery_state") val batteryState: String? = null,
    @ColumnInfo(name = "network_state") val networkState: String? = null,
    @ColumnInfo(name = "task_type") val taskType: String? = null,
    @ColumnInfo(name = "user_mode") val userMode: String? = null,
)
```

### 10.2 What You Can Query

```sql
-- Why did this memory go to cloud?
SELECT routing_reason, provider_name FROM ai_processing_log WHERE memory_id = ?;

-- Which provider is failing most?
SELECT provider_name, COUNT(*) as failures 
FROM ai_processing_log WHERE success = 0 
GROUP BY provider_name ORDER BY failures DESC;

-- Average latency per provider
SELECT provider_name, AVG(inference_ms) as avg_ms
FROM ai_processing_log WHERE success = 1
GROUP BY provider_name;

-- Local vs cloud split
SELECT execution_target, COUNT(*) as count
FROM ai_processing_log GROUP BY execution_target;

-- Background processing success rate
SELECT was_background, 
       SUM(CASE WHEN success THEN 1 ELSE 0 END) * 100.0 / COUNT(*) as success_rate
FROM ai_processing_log GROUP BY was_background;
```

---

## 11. Full Kotlin Implementation

### 11.1 `AiExecutionRunner.kt` — Orchestrates the Decision

```kotlin
package com.memoryai.core.ai.policy

import android.util.Log
import com.memoryai.ai.contract.*
import com.memoryai.core.ai.ModelManager
import com.memoryai.core.system.*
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
            val result = if (modelManager.isGemmaReady) {
                gemmaEngine.analyze(input)
            } else {
                mockEngine.analyze(input)
            }
            val engineName = if (modelManager.isGemmaReady) "gemma" else "mock"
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
                reason = "${decision.reason}→cloud_fallback"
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
                reason = "${decision.reason}→local_fallback"
            )
            else -> localResult
        }
    }

    companion object {
        private const val TAG = "AiExecutionRunner"
    }
}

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

---

## 12. Updated Worker Integration

### 12.1 How `UnifiedAnalysisWorker` Uses the New System

The worker currently calls `aiAnalysisEngine.analyze(input)` directly. With the new system, it should use `AiExecutionRunner` instead:

```kotlin
// BEFORE (current code in UnifiedAnalysisWorker.doWork()):
val result = aiAnalysisEngine.analyze(input)

// AFTER (with hybrid policy):
val execContext = appStateMonitor.buildContext(
    userMode = userPreferences.settings.first().aiProcessingMode,
    isGemmaReady = modelManager.isGemmaReady,
    isWhisperReady = modelManager.isWhisperReady,
    isCloudEnabled = userPreferences.settings.first().cloudFallbackEnabled,
    memoryCategory = preCategorize(textForAi),
    taskType = AiTaskType.CATEGORIZATION,
    textLength = textForAi?.length ?: 0,
    isUserWaiting = false, // Worker = background
)

val execResult = aiExecutionRunner.execute(input, execContext)

when (execResult) {
    is AiExecutionResult.Success -> {
        val result = execResult.result
        memoryDao.updateProcessingStatus(memoryId,
            if (execResult.target == "cloud") ProcessingStatus.PROCESSING_CLOUD.jsonKey
            else ProcessingStatus.PROCESSING_LOCAL.jsonKey
        )
        // ... persist result as before ...

        aiProcessingLogDao.insert(AiProcessingLogEntity(
            id = uuidGenerator.generate(),
            memoryId = memoryId,
            modelUsed = execResult.provider,
            promptType = "unified_analysis",
            inferenceMs = execResult.latencyMs,
            success = true,
            executionTarget = execResult.target,
            routingReason = execResult.reason,
            providerName = execResult.provider,
            fallbackCount = execResult.fallbackCount,
            wasBackground = true,
            batteryState = appStateMonitor.batteryState.name,
            networkState = appStateMonitor.networkState.name,
            taskType = AiTaskType.CATEGORIZATION.key,
            userMode = userPreferences.settings.first().aiProcessingMode.key,
            createdAt = System.currentTimeMillis(),
        ))
    }
    is AiExecutionResult.Deferred -> {
        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_RETRY.jsonKey)
        return Result.retry()
    }
    is AiExecutionResult.NeedsConsent -> {
        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.PENDING_CLOUD_CONSENT.jsonKey)
        return Result.success() // Will be retried when user grants consent
    }
    is AiExecutionResult.Failed -> {
        memoryDao.updateProcessingStatus(memoryId, ProcessingStatus.FAILED.jsonKey)
        return Result.retry()
    }
}
```

---

## 13. Updated AiModule DI

```kotlin
@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides @Singleton
    fun provideAiExecutionRunner(
        policy: AiExecutionPolicy,
        gemmaEngine: GemmaAiAnalysisEngine,
        cloudEngine: CloudAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine,
        modelManager: ModelManager,
    ): AiExecutionRunner {
        return AiExecutionRunner(policy, gemmaEngine, cloudEngine, mockEngine, modelManager)
    }

    @Provides @Singleton
    fun provideAiExecutionPolicy(): AiExecutionPolicy {
        return AiExecutionPolicy()
    }

    @Provides @Singleton
    fun provideAppStateMonitor(
        @ApplicationContext context: Context
    ): AppStateMonitor {
        return AppStateMonitor(context)
    }

    // Keep existing AiAnalysisEngine for backward compat
    @Provides @Singleton
    fun provideAiAnalysisEngine(
        modelManager: ModelManager,
        gemmaEngine: GemmaAiAnalysisEngine,
        mockEngine: MockAiAnalysisEngine
    ): AiAnalysisEngine {
        return DelegatingAiAnalysisEngine(modelManager, gemmaEngine, mockEngine)
    }
}
```

---

## 14. Updated UserPreferences

### 14.1 New Keys

```kotlin
private object Keys {
    // ... existing keys ...
    val AI_PROCESSING_MODE = stringPreferencesKey("ai_processing_mode")
    val CLOUD_FALLBACK_ENABLED = booleanPreferencesKey("cloud_fallback_enabled")
    val CLOUD_PROVIDER_GEMINI = booleanPreferencesKey("cloud_provider_gemini")
    val CLOUD_PROVIDER_GROQ = booleanPreferencesKey("cloud_provider_groq")
    val CLOUD_PROVIDER_CEREBRAS = booleanPreferencesKey("cloud_provider_cerebras")
    val CLOUD_PROVIDER_CLOUDFLARE = booleanPreferencesKey("cloud_provider_cloudflare")
    val CLOUD_PROVIDER_MISTRAL = booleanPreferencesKey("cloud_provider_mistral")
    val CLOUD_PROVIDER_OPENROUTER = booleanPreferencesKey("cloud_provider_openrouter")
    val CLOUD_PROVIDER_XAI = booleanPreferencesKey("cloud_provider_xai")
    val SENSITIVE_CATEGORIES_ALLOWED_CLOUD = stringPreferencesKey("sensitive_categories_allowed_cloud")
}
```

### 14.2 Updated `UserSettings`

```kotlin
data class UserSettings(
    // ... existing fields ...
    val aiProcessingMode: AiProcessingMode = AiProcessingMode.BALANCED,
    val cloudFallbackEnabled: Boolean = true,
    val enabledCloudProviders: Set<String> = setOf("gemini", "groq", "cerebras"),
    val sensitiveCategoriesAllowedCloud: Set<String> = emptySet(),
)
```

---

## 15. Settings UI Spec

### 15.1 Settings Screen Layout

```
┌─────────────────────────────────────────────┐
│  AI Processing                              │
│                                             │
│  Processing Mode                            │
│  ┌─────────────────────────────────────────┐│
│  │ ● Balanced (Recommended)                ││
│  │   Best speed + privacy balance          ││
│  │                                         ││
│  │ ○ Local Only                            ││
│  │   Everything on device. Slower.         ││
│  │                                         ││
│  │ ○ Cloud First                           ││
│  │   Fastest. Sends content to providers.  ││
│  │                                         ││
│  │ ○ Ask for Sensitive                     ││
│  │   Like Balanced, asks before sending    ││
│  │   health/financial/personal to cloud.   ││
│  └─────────────────────────────────────────┘│
│                                             │
│  Cloud Providers                            │
│  ┌─────────────────────────────────────────┐│
│  │ [✓] Gemini (Google)                     ││
│  │ [✓] Groq                               ││
│  │ [✓] Cerebras                            ││
│  │ [ ] Cloudflare Workers AI               ││
│  │ [ ] Mistral                             ││
│  │ [ ] OpenRouter                          ││
│  │ [ ] xAI Grok (paid)                     ││
│  └─────────────────────────────────────────┘│
│                                             │
│  ⚠ Cloud processing may send selected       │
│  memory content to external AI providers.   │
│  Data is processed but not stored.          │
│  On free tiers, Gemini/OpenRouter may use   │
│  data to improve their products.            │
│                                             │
│  ─────────────────────────────────────────  │
│                                             │
│  AI Status                                  │
│  Local Models: Gemma ✓ · Whisper ✓         │
│  Cloud: Online (3 providers ready)          │
│  Today: 12 local · 3 cloud · 0 failed      │
└─────────────────────────────────────────────┘
```

---

## 16. Database Migration

### 16.1 Room Migration for `ai_processing_log`

```kotlin
val MIGRATION_X_Y = object : Migration(X, Y) {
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
    }
}
```

### 16.2 ProcessingStatus Update

Add new statuses to `ProcessingStatus` enum and update Room queries.

---

## 17. Implementation Checklist

### Phase 1: Foundation (2 days)
- [ ] Create `AiProcessingMode` enum
- [ ] Create `AiTaskType` enum
- [ ] Create `AiExecutionTarget` enum
- [ ] Create `AppLifecycleState`, `NetworkState`, `BatteryState` enums
- [ ] Create `AiExecutionContext` data class
- [ ] Create `AiRoutingDecision` data class
- [ ] Create `AppStateMonitor` singleton
- [ ] Update `UserPreferences` with new keys
- [ ] Update `UserSettings` data class

### Phase 2: Decision Engine (2 days)
- [ ] Implement `AiExecutionPolicy` with all 12 balanced rules
- [ ] Implement `preCategorize()` keyword heuristic
- [ ] Implement `AiExecutionRunner` with fallback chains
- [ ] Implement `AiExecutionResult` sealed class
- [ ] Unit test all 4 modes with various contexts

### Phase 3: Worker Integration (2 days)
- [ ] Update `UnifiedAnalysisWorker` to use `AiExecutionRunner`
- [ ] Update `ProcessingStatus` enum with new statuses
- [ ] Extend `AiProcessingLogEntity` with new columns
- [ ] Create Room migration
- [ ] Handle `NeedsConsent` and `Deferred` results

### Phase 4: Cloud Engine (parallel with Phase 3, 3 days)
- [ ] Deploy Vercel backend with `CloudAiRouter`
- [ ] Create `CloudAiAnalysisEngine` on Android
- [ ] Add Retrofit/OkHttp dependencies
- [ ] Create `NetworkModule` DI
- [ ] Test end-to-end cloud analysis

### Phase 5: Settings UI (1 day)
- [ ] Add processing mode radio group to `SettingsScreen`
- [ ] Add cloud provider toggles
- [ ] Add privacy notice
- [ ] Add AI status summary (local/cloud/today stats)
- [ ] Implement ASK_SENSITIVE consent dialog

### Phase 6: Polish (1 day)
- [ ] Add processing status badges in memory cards
- [ ] Add `PENDING_CLOUD_CONSENT` UI flow
- [ ] Test battery low / offline / background scenarios
- [ ] Test provider fallback chain
- [ ] Review analytics queries

**Total: ~11 days**

---

*Report generated: 2026-04-27*  
*Complements: `EXTERNAL-PROCESSING-INTEGRATION-REPORT.md` (single-provider detail) and `CLOUD-AI-ROUTER-MULTI-PROVIDER-REPORT.md` (multi-provider backend)*
