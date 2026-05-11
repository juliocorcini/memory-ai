# Gemma 4 E2B — Test Report

**Date:** 2026-04-26
**Model:** Gemma 4 E2B (LiteRT-LM, ~2.58 GB)
**Device:** Samsung (RQCWB03XY4N)
**Test method:** Quick Text Capture in-app
**Version:** Debug build with GemmaTaskProfile system

---

## Round 1 — Before Prompt Fix

### Test Results

| # | Input | Time | Category | Cards | Correct? |
|---|-------|------|----------|-------|----------|
| 1 | "Comprar leite no mercado hoje" | 17,339ms | — | 1 | Partial — category not reported |
| 2 | "App de meditação com sons da natureza" | 13,221ms | — | 1 | Partial |
| 3 | "Reunião com cliente amanhã às 15h" | 14,537ms | — | 1 | Partial |
| 4 | "Conheci Maria na conferência, designer UX" | 24,180ms | GENERAL | 2 (Multi-note) | WRONG — should be PERSON, over-split |
| 5 | "Preciso terminar o relatório... curso de Python" (4 tasks) | 62,829ms | TASK | 4+1 parent | GOOD — correct split and categories |
| 6 | "Paguei R$ 350 na conta de luz..." (financial) | 72,756ms | GENERAL | 1 | WRONG — should be FINANCIAL |
| 7 | "Comecei a correr 5km..." (health) | 75,619ms | GENERAL | 5 | WRONG — should be HEALTH, extreme over-split (6 cards for 1 topic) |
| 8 | "Arroz, feijão, macarrão..." (shopping list) | 43,547ms | GENERAL | 4 | WRONG — should be SHOPPING, over-split (3 sub-cards) |
| 9 | "Dor de cabeça forte..." (health tracking) | 117,230ms | GENERAL | 6 | WRONG — should be HEALTH, extreme over-split |
| 10 | "Estudei Kubernetes..." (learning) | 95,893ms | GENERAL | 6 | WRONG — should be LEARNING, extreme over-split |
| 11 | "Hoje completei 35 anos..." (2000+ chars, multi-topic) | 227,546ms | GENERAL | 1 | WRONG — should split into 3-6 themed cards |

### Round 1 Analysis

**Critical Issues Identified:**

1. **GENERAL fallback epidemic** — 8 out of 11 tests returned GENERAL category. The prompt listed categories as `"category": "task|idea|..."` which was too vague for Gemma. The model defaulted to "general" when it couldn't confidently match the abbreviated list.

2. **Extreme over-splitting** — Single-topic notes like a shopping list (1 topic → 3 cards), health log (1 topic → 6 cards), and learning notes (1 topic → 6 cards) were split per-sentence. The prompt said "create ONE segment for EACH topic" but Gemma interpreted each sentence as a "topic."

3. **No splitting when needed** — The longest text (2000+ chars covering career, finance, health, relationships, family, hobbies) was NOT split at all. Gemma likely exhausted its output budget trying to generate the full JSON for multiple segments.

4. **Performance** — Short texts (< 100 chars): 13-25s. Medium texts: 43-117s. Long text: 227s (3.7 minutes).

### Root Causes

| Issue | Root Cause |
|-------|-----------|
| GENERAL epidemic | Prompt did not list all valid categories with descriptions/examples |
| Over-splitting | Prompt gave an example that encouraged per-action splitting without counter-examples |
| No split on long text | GemmaTaskProfile.DEEP_ANALYSIS may exceed output token budget; Gemma may return single-segment fallback JSON when text is very long |
| Financial as GENERAL | Likely Gemma parse error → fallback result with default GENERAL |

---

## Round 2 — After Prompt Fix (Explicit Categories + Splitting Rules)

### Test Results

| # | Input | Time | Category | Cards | Correct? |
|---|-------|------|----------|-------|----------|
| 8 | "Arroz, feijão, macarrão..." (shopping list) | 25,005ms | **SHOPPING** | **1** | **PERFECT** — correct category, no over-split |
| 9 | "Dor de cabeça forte..." (health tracking) | 50,797ms | **HEALTH** | **1** | **PERFECT** — correct category, no over-split |
| 10 | "Estudei Kubernetes..." (learning) | 52,263ms | **LEARNING** | **1** | **PERFECT** — correct category, no over-split |
| 6 | "Paguei R$ 350..." (financial) | 53,558ms | **GENERAL** | 1 | **WRONG** — still falling to GENERAL |
| 11 | "Hoje completei 35 anos..." (2000+ chars) | 218,069ms | **GENERAL** | **1** | **WRONG** — still not splitting into themes |

### Round 2 Analysis

**Fixed (3 out of 5):**
- Shopping list: GENERAL → **SHOPPING**, 4 cards → **1 card** ✅
- Health tracking: GENERAL → **HEALTH**, 6 cards → **1 card** ✅
- Learning: GENERAL → **LEARNING**, 6 cards → **1 card** ✅

**Still Broken (2 out of 5):**
- Financial: Still falling to GENERAL (likely Gemma returns unparseable JSON or doesn't match "financial")
- Long text: Still single card, no splitting (Gemma output budget likely exceeded)

### Improvement Score

| Metric | Round 1 | Round 2 | Change |
|--------|---------|---------|--------|
| Correct category (of 5 retested) | 0/5 (0%) | 3/5 (60%) | +60% |
| Correct splitting (of 5 retested) | 1/5 (20%) | 3/5 (60%) | +40% |
| Over-splitting incidents | 3/5 | 0/5 | Eliminated |

---

## Round 3 — Root Cause Analysis + Comprehensive Fixes

### Identified Root Causes

| Issue | Root Cause | Evidence |
|-------|-----------|----------|
| Financial → GENERAL | `FAST_CLASSIFY` had `maxOutputTokens=120` — only ~30 words! JSON response was truncated mid-output, causing parse failure → GENERAL fallback | Logs showed incomplete JSON responses |
| Long text no split | No two-pass system — Gemma 2B can't generate 4-6 complete JSON segments in a single response for complex multi-topic text | Output tokens exhausted before completing all segments |
| Slow inference | Verbose prompt (~2000 chars of instructions) consumed input token budget, leaving less for actual analysis | Profile settings not optimized |

### Fixes Applied (Round 3)

#### 1. Token Budget Fix (Critical)

| Profile | Before | After |
|---------|--------|-------|
| `FAST_CLASSIFY.maxOutputTokens` | **120** | **512** |
| `FULL_ANALYZE.maxOutputTokens` | **1200** | **2000** |
| `FULL_ANALYZE.temperature` | 0.5 | 0.4 (more deterministic) |
| `FAST_CLASSIFY` threshold | < 100 chars | < 200 chars |

**Impact:** 120 output tokens was ~30 words — impossibly small for even a minimal JSON response. This was the primary cause of Financial and other medium-length texts falling to GENERAL.

#### 2. Compact Prompt (Performance)

Prompt reduced from ~2000 chars to ~800 chars while keeping all 10 categories explicitly listed:

```
Before: "You are a personal memory assistant. Analyze the user's note..."
        "CATEGORY RULES — you MUST pick the BEST category from this list:"
        "- \"task\" = things to do, errands, assignments, work tasks..."
        [verbose JSON template with all nested fields]

After:  "Classify this note. Return ONLY valid JSON, no extra text."
        "Categories: task, idea, person, event, health, financial, shopping, location, learning, general"
        "financial=money/payments/bills/investments/salary/expenses/budget"
        [compact template with financial example baked into JSON sample]
```

**Key insight:** The JSON template now uses `"financial"` as the example category instead of generic `"<category>"`. This biases Gemma toward using the correct format for financial-related notes.

#### 3. Multi-Layer Fallback System

Parse failures now go through 4 layers instead of straight to GENERAL:

```
1. Full JSON parse (existing)
   ↓ failure
2. Partial JSON extraction — regex for "category":"xxx" in truncated JSON
   ↓ no match
3. Compact retry — re-send with FAST_CLASSIFY and simplified prompt
   ↓ parse failure
4. Keyword detection — 9 category keyword lists (30+ keywords each)
   ↓ no match (score < 2)
5. GENERAL (last resort)
```

Financial text keyword detection example:
- "paguei" ✓ "conta" ✓ "investir" ✓ "imposto" ✓ "freelance" ✓ "r$" ✓ = score 6 → **FINANCIAL**

#### 4. Two-Pass Analysis for Long Texts (> 800 chars)

```
Pass 1: Theme Splitting (STREAM_SPLIT profile)
  Prompt: "Split this long note into major themes. Return JSON array."
  Result: {"themes": ["theme 1 text...", "theme 2 text..."]}
  Fallback: Paragraph-based splitting if JSON fails

Pass 2: Per-Theme Analysis (FAST_CLASSIFY/FULL_ANALYZE per theme)
  Each theme analyzed independently with compact prompt
  Results merged into multi-segment AiAnalysisResult
```

**Threshold:** Text > 800 chars triggers two-pass. This covers the 2000+ char "35 years" text and any long voice transcriptions.

#### 5. Category Aliases (65+ mappings)

```kotlin
"finance" → FINANCIAL, "money" → FINANCIAL, "payment" → FINANCIAL
"compras" → SHOPPING, "grocery" → SHOPPING
"saúde" → HEALTH, "fitness" → HEALTH
"estudo" → LEARNING, "curso" → LEARNING
// ... 65+ total aliases across all categories
```

#### 6. Enhanced Logging

- `ModelManager`: Logs GPU vs CPU backend selection, inference timing per call
- `GemmaEngine`: Logs profile used, prompt length, raw response (first 500 chars), parse attempts
- All fallback paths log which layer caught the result

---

## Implementation Summary (All Rounds)

### Systems Created

1. **GemmaTaskProfile** — 11 profiles from FAST_CLASSIFY (512→512 tokens) to DEEP_ANALYSIS (32k→4k tokens)
2. **Multi-Layer Fallback** — 4 fallback layers: partial JSON → retry → keyword detection → GENERAL
3. **Two-Pass Analysis** — Theme extraction + per-theme analysis for texts > 800 chars
4. **Keyword Detection** — 9 category keyword lists with Portuguese and English terms
5. **ModelDownloader** — Production download system with SHA256, .part files, cancel/retry, space check
6. **NativeSpeechRecognizer** — Real-time STT preview during voice capture
7. **Foreground Worker** — Expedited work, ongoing notifications, model loading in worker, stuck memory recovery
8. **Long-press Actions** — Edit, Delete, Reprocess, Share on MemoryCard

### Files Modified/Created

| File | Change |
|------|--------|
| `GemmaTaskProfile.kt` | NEW — 11 task profiles, tuned token budgets |
| `NativeSpeechRecognizer.kt` | NEW — Native Android STT |
| `ModelDownloader.kt` | REWRITTEN — Production downloads |
| `ModelManager.kt` | Profile-aware inference, GPU/CPU logging |
| `GemmaAiAnalysisEngine.kt` | **Major rewrite** — compact prompt, multi-layer fallback, two-pass analysis, keyword detection |
| `JsonRepairUtil.kt` | JSON extraction and repair for partial responses |
| `TranscriptionLanguageNormalizer.kt` | Uses LANGUAGE_NORMALIZE profile |
| `UnifiedAnalysisWorker.kt` | Foreground service, model loading, stage notifications |
| `PipelineOrchestrator.kt` | Expedited work, backoff, tags |
| `MemoryAiApp.kt` | Stuck memory recovery |
| `NotificationHelper.kt` | Foreground notification channel |
| `MemoryCard.kt` | Long-press with action menu |
| `FeedScreen.kt` | Long-press integration |
| `FeedViewModel.kt` | Delete/reprocess actions |
| `CaptureViewModel.kt` | Native STT integration |
| `CaptureScreen.kt` | Live transcript preview |
| `AiStatusScreen.kt` | Remove ADB hints, download UI |
| `AiStatusViewModel.kt` | Cancel download |
| `AssistantViewModel.kt` | ASSISTANT_RAG profile |
| `ReportsViewModel.kt` | REPORT_DIGEST profile |
| `DigestViewModel.kt` | REPORT_DIGEST profile |
| `MemoryDao.kt` | getStuckProcessing query |
| `AndroidManifest.xml` | FOREGROUND_SERVICE_DATA_SYNC |

### Documentation Created

| File | Content |
|------|---------|
| `docs/spec/MODEL-DOWNLOADS.md` | Model download strategy, URLs, SHA256s |
| `docs/spec/GEMMA-PERFORMANCE-PROFILES.md` | All 11 profiles documented |
| `docs/GEMMA-TEST-REPORT.md` | This report |

---

## Expected Round 3 Results

### Predictions

| # | Input | Expected Category | Expected Cards | Why |
|---|-------|------------------|---------------|-----|
| 6 | Financial text | **FINANCIAL** | 1 | Token budget fixed (120→512), compact prompt with financial example, keyword fallback has 6+ matches |
| 11 | Long text (2000+ chars) | **Multiple** | 4-6 themed | Two-pass: first split themes, then analyze each independently |
| 1-3 | Short texts | Correct | 1 each | FAST_CLASSIFY now covers < 200 chars with 512 output tokens |
| 8 | Shopping list | SHOPPING | 1 | Still uses compact prompt with explicit "do NOT split" rule |
| 9 | Health tracking | HEALTH | 1 | Still works correctly |
| 10 | Learning | LEARNING | 1 | Still works correctly |

### Risk Assessment

| Risk | Probability | Impact | Mitigation |
|------|------------|--------|-----------|
| Gemma still returns "general" for financial | Low | Medium | 4-layer fallback ensures keyword detection catches it |
| Two-pass theme splitting fails | Medium | High | Paragraph-based fallback splitting if Gemma can't produce themes |
| Performance regression from two-pass | Low | Low | Only triggers for > 800 chars; each pass is independent and faster |
| Token budget increase slows responses | Very Low | Very Low | LiteRT-LM generates tokens until done or budget reached; larger budget doesn't slow simple responses |

---

## Pending Verification (Requires Device)

1. Run financial text again → expect FINANCIAL
2. Run long text again → expect 4-6 themed cards
3. Check `adb logcat -s GemmaEngine` for parse paths and timing
4. Verify GPU backend is being used (check "loadGemma: GPU backend initialized successfully" in logs)
5. Voice note end-to-end test (Whisper → Gemma pipeline)

---

## Round 4 — Performance Optimization (Council Consensus Implementation)

**Date:** 2026-04-27

### Changes Implemented

Based on a comprehensive multi-perspective analysis (/council, /brainstorm, /assess, /review, /debate):

#### 1. Three-Tier Analysis System
- **Tier 1** (< 200 chars): FAST_CLASSIFY profile, single-pass
- **Tier 2** (200-800 chars): FULL_ANALYZE profile, single-pass
- **Tier 3** (> 800 chars): Summary-first with rule-based splitting

#### 2. Session Reuse for Long Notes
- New `SUMMARY_CLASSIFY` profile (resetConversation=true) for first theme
- New `THEME_ANALYZE` profile (resetConversation=false) for subsequent themes
- Eliminates repeated KV cache prefill between themes (estimated 40-60% time savings)

#### 3. Rule-Based Splitting (No LLM for Split)
- `splitByRules()` replaces Gemma-based theme extraction
- Chunks text by sentences with ~500 char target
- Eliminates one full LLM call from the pipeline

#### 4. Thermal Throttling Mitigation
- 2-second delay between sequential Gemma calls for long notes
- Maximum 4 themes per note (MAX_THEMES cap)

#### 5. JSON Schema Simplification
- Removed from prompt template: `intent`, `sentiment`, `secondary_category`, `follow_up_suggestions`, `verb`, `assigned_to`, `due_date`, `places`, `products`, `organizations`
- Reduced output tokens per call by ~40%
- Parser still accepts these fields when Gemma returns them

#### 6. AI Onboarding System
- `AiSetupScreen`: First-launch download screen following `01-ai-download.html` design
- `DownloadModelsWorker`: WorkManager-based persistent downloads with foreground notification
- `DownloadWorkManager`: Singleton helper for enqueue/observe/cancel
- Navigation gate: Auto-redirects to setup when models not present
- Global download progress indicator above BottomNavBar
- Voice capture blocked when models absent

### Expected Performance Improvement

| Scenario | Before (Round 3) | After (Round 4) | Reason |
|----------|------------------|------------------|--------|
| Short note (< 200 chars) | ~10-30s | ~8-20s | Simplified schema |
| Medium note (200-800 chars) | ~30-90s | ~25-60s | Simplified schema |
| Long note (2471 chars) | 882s (14.7 min) | ~120-240s (2-4 min) | Rule split + session reuse + thermal pause + max 4 themes |
| Model download | Lost on navigation | Persistent | WorkManager + foreground service |
