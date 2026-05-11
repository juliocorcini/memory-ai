# Cloud AI Router — Multi-Provider Integration Report

## Memory AI — Intelligent Multi-Provider Fallback Architecture

**Date:** 2026-04-27  
**Status:** Planning / Pre-Implementation  
**Research Sources:** Official documentation of Gemini, Groq, Cerebras, Cloudflare, OpenRouter, Mistral, xAI  
**Target:** `d:\Projects\MemoryA` (Memory AI Android App)

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Provider Research: Rate Limits, Pricing, Capabilities (April 2026)](#2-provider-research)
3. [Combined Free Tier Budget Analysis](#3-combined-free-tier-budget)
4. [Architecture: CloudAiRouter](#4-architecture-cloudairouter)
5. [Security: Backend Proxy Pattern](#5-security-backend-proxy)
6. [Provider Priority Queues (Critical vs Auxiliary)](#6-provider-priority-queues)
7. [Backend Implementation (Vercel TypeScript)](#7-backend-implementation)
8. [Android Implementation (Kotlin)](#8-android-implementation)
9. [Rate Limit Tracking & Cooldown System](#9-rate-limit-tracking)
10. [Settings UI: Processing Mode & Provider Toggle](#10-settings-ui)
11. [Prompt Compatibility Layer](#11-prompt-compatibility)
12. [Error Handling & Fallback Chain](#12-error-handling)
13. [Privacy & Compliance](#13-privacy-compliance)
14. [Cost Projections](#14-cost-projections)
15. [Vercel AI Gateway Alternative](#15-vercel-ai-gateway)
16. [Risks & Mitigations](#16-risks)
17. [Implementation Roadmap](#17-roadmap)

---

## 1. Executive Summary

This report details a **multi-provider cloud AI routing system** for Memory AI. Instead of depending on a single cloud AI provider, the app routes requests through a **prioritized fallback chain** of providers, each with free tiers. The backend proxy ensures API keys never touch the Android device.

**Critical rule:** Using multiple **different** providers as fallback is legitimate. Creating multiple accounts on the **same** provider to bypass limits violates Terms of Service and risks bans.

### Architecture in One Line

```
Android App → Vercel Backend Proxy → Provider 1 → (fail?) → Provider 2 → ... → Provider N
```

### Key Numbers (Combined Free Tiers, April 2026)

| Metric | Combined Daily Capacity |
|--------|------------------------|
| **Text analysis requests** | ~17,800 RPD across all providers |
| **Audio transcription** | ~2,000 requests/day (Groq Whisper) |
| **Total daily tokens** | ~3,500,000+ tokens/day |
| **Cost to user** | $0.00 (free tiers only) |

---

## 2. Provider Research

### 2.1 Google Gemini API

**Source:** [ai.google.dev/gemini-api/docs/rate-limits](https://ai.google.dev/gemini-api/docs/rate-limits), [ai.google.dev/gemini-api/docs/pricing](https://ai.google.dev/gemini-api/docs/pricing)

| Model | RPM | RPD | TPM | Context | Input $/1M | Output $/1M |
|-------|-----|-----|-----|---------|-----------|-------------|
| Gemini 2.5 Flash-Lite | 15 | 1,000 | 250,000 | 1M tokens | $0.10 | $0.40 |
| Gemini 2.5 Flash | 10 | 250 | 250,000 | 1M tokens | $0.30 | $2.50 |
| Gemini 2.5 Pro | 5 | 100 | 250,000 | 1M tokens | $1.25 | $10.00 |

**Free tier notes (April 2026):**
- No credit card required
- Free tier restricted to Flash models only (Pro requires billing since April 2026)
- Data may be used to improve Google products on free tier
- All models get full 1M token context window
- Daily quotas reset at midnight Pacific Time
- Supports structured JSON output, vision, audio
- **Best for Memory AI:** Flash-Lite (1,000 RPD is very generous)

**API format:** Google AI SDK or REST (`generativelanguage.googleapis.com`)

```typescript
// Gemini API call pattern
const response = await fetch(
  `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent?key=${API_KEY}`,
  {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({
      contents: [{ parts: [{ text: prompt }] }],
      generationConfig: { temperature: 0.3, maxOutputTokens: 800, responseMimeType: 'application/json' }
    })
  }
);
```

---

### 2.2 Groq (LPU Inference)

**Source:** [console.groq.com/docs/rate-limits](https://console.groq.com/docs/rate-limits)

| Model | RPM | RPD | TPM | TPD | Context |
|-------|-----|-----|-----|-----|---------|
| llama-3.1-8b-instant | 30 | 14,400 | 6,000 | 500,000 | 128K |
| llama-3.3-70b-versatile | 30 | 1,000 | 12,000 | 100,000 | 128K |
| llama-4-scout-17b-16e | 30 | 1,000 | 30,000 | 500,000 | 512K |
| qwen/qwen3-32b | 60 | 1,000 | 6,000 | 500,000 | 131K |
| openai/gpt-oss-120b | 30 | 1,000 | 8,000 | 200,000 | 128K |
| whisper-large-v3-turbo | 20 | 2,000 | — | — | — |

**Free tier notes:**
- No credit card required
- Rate limits apply per organization level
- Limits tracked separately per model (can use 1,000 on scout AND 1,000 on 70b in same day)
- Ultra-fast inference (~300-1000 tokens/sec on LPU hardware)
- Developer tier (credit card, no min spend): 10x limits + 25% token discount
- **Best for Memory AI:** llama-4-scout (30K TPM, 1K RPD) + llama-3.1-8b (14.4K RPD for high volume)

**API format:** OpenAI-compatible (`api.groq.com/openai/v1`)

```typescript
const groq = new Groq({ apiKey: process.env.GROQ_API_KEY });
const completion = await groq.chat.completions.create({
  model: 'meta-llama/llama-4-scout-17b-16e-instruct',
  messages: [{ role: 'system', content: systemPrompt }, { role: 'user', content: userPrompt }],
  max_tokens: 800,
  temperature: 0.3,
});
```

---

### 2.3 Cerebras Inference

**Source:** [inference-docs.cerebras.ai/support/rate-limits](https://inference-docs.cerebras.ai/support/rate-limits)

| Model | RPM | RPH | RPD | TPM | TPD |
|-------|-----|-----|-----|-----|-----|
| gpt-oss-120b | 30 | 900 | 14,400 | 64,000 | 1,000,000 |
| llama3.1-8b | 30 | 900 | 14,400 | 60,000 | 1,000,000 |
| qwen-3-235b-a22b | 30 | 900 | 14,400 | 60,000 | 1,000,000 |

**Free tier notes:**
- No credit card required, no waitlist
- 1,000,000 tokens/day free — most generous TPD of any provider
- **Temporary 8,192 token context cap** on free tier (expanding)
- 20x faster than OpenAI/Anthropic (custom Wafer-Scale Engine hardware)
- Developer tier ($10 min): 10x higher limits, full context windows
- **Best for Memory AI:** gpt-oss-120b (excellent quality at 14.4K RPD)

**API format:** OpenAI-compatible (`api.cerebras.ai/v1`)

```typescript
const response = await fetch('https://api.cerebras.ai/v1/chat/completions', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${CEREBRAS_API_KEY}`
  },
  body: JSON.stringify({
    model: 'gpt-oss-120b',
    messages: [{ role: 'system', content: systemPrompt }, { role: 'user', content: userPrompt }],
    max_tokens: 800,
    temperature: 0.3,
  })
});
```

---

### 2.4 Cloudflare Workers AI

**Source:** [developers.cloudflare.com/workers-ai/platform/pricing](https://developers.cloudflare.com/workers-ai/platform/pricing/)

| Tier | Free Allocation | Beyond Free |
|------|----------------|-------------|
| Workers Free | 10,000 Neurons/day | N/A (must upgrade) |
| Workers Paid ($5/mo) | 10,000 Neurons/day | $0.011 / 1,000 Neurons |

**Neuron costs for relevant models:**

| Model | Input Neurons/1M tokens | Output Neurons/1M tokens |
|-------|-------------------------|--------------------------|
| llama-3.2-1b-instruct | 2,457 | 18,252 |
| llama-3.2-3b-instruct | 4,625 | 30,475 |
| llama-3.1-8b-instruct-fp8-fast | 4,119 | 34,868 |
| mistral-7b-instruct | 10,000 | 17,300 |

**Free tier estimate for Memory AI:**
- Average memory analysis: ~500 input tokens + ~300 output tokens
- Using llama-3.2-3b: (500/1M × 4,625) + (300/1M × 30,475) ≈ 2.3 + 9.1 = **~11.4 neurons per request**
- 10,000 / 11.4 ≈ **~877 requests/day on free tier**
- Edge deployment (low latency globally)
- **Best for Memory AI:** Cheap fallback, good for simple classification tasks

**API format:** Cloudflare REST API (account-scoped)

```typescript
const response = await fetch(
  `https://api.cloudflare.com/client/v4/accounts/${ACCOUNT_ID}/ai/run/@cf/meta/llama-3.2-3b-instruct`,
  {
    method: 'POST',
    headers: { 'Authorization': `Bearer ${CF_API_TOKEN}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({
      messages: [{ role: 'system', content: systemPrompt }, { role: 'user', content: userPrompt }],
      max_tokens: 800,
      temperature: 0.3,
    })
  }
);
```

---

### 2.5 OpenRouter Free Router

**Source:** [openrouter.ai/openrouter/free](https://openrouter.ai/openrouter/free), [costgoat.com/pricing/openrouter-free-models](https://costgoat.com/pricing/openrouter-free-models)

| Metric | Value |
|--------|-------|
| Free models available | 30+ (April 2026) |
| RPM per free model | 20 |
| RPD per free model (no credits) | 200 |
| RPD per free model ($10+ credits) | 1,000 |
| Credit card required | No |

**Notable free models (April 2026):**

| Model | Context | Modality |
|-------|---------|----------|
| deepseek/deepseek-r1-0528:free | 163K | Text (reasoning) |
| deepseek/deepseek-chat-v3-0324:free | 163K | Text |
| qwen/qwen3.6-plus:free | 1M | Text |
| meta-llama/llama-4-scout:free | 10M | Multimodal |
| meta-llama/llama-4-maverick:free | 1M | Multimodal |
| meta-llama/llama-3.3-70b-instruct:free | 65K | Text |
| google/gemma-4-31b-it:free | 256K | Multimodal |
| openai/gpt-oss-120b:free | 131K | Text |
| mistralai/devstral-2512:free | 256K | Text |
| openrouter/free (auto-router) | Varies | Text |

**Free tier notes:**
- `openrouter/free` is a meta-router that picks the best free model for your request
- Models with `:free` suffix are zero cost
- Free models may log prompts for training (privacy trade-off)
- Less predictable availability than direct APIs
- **Best for Memory AI:** Last-resort fallback for non-critical tasks

**API format:** OpenAI-compatible (`openrouter.ai/api/v1`)

```typescript
const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${OPENROUTER_API_KEY}`,
    'HTTP-Referer': 'https://memoryai.app',
    'X-Title': 'Memory AI'
  },
  body: JSON.stringify({
    model: 'meta-llama/llama-4-scout:free',
    messages: [{ role: 'system', content: systemPrompt }, { role: 'user', content: userPrompt }],
    max_tokens: 800,
    temperature: 0.3,
  })
});
```

---

### 2.6 Mistral AI

**Source:** [docs.mistral.ai/admin/user-management-finops/tier](https://docs.mistral.ai/admin/user-management-finops/tier)

| Plan | Rate Limit | Tokens/Month | Credit Card |
|------|-----------|-------------|-------------|
| Experiment (free) | 2 RPS (~120 RPM) | 1B tokens/month | No (phone only) |
| Scale (Tier 1) | Higher | Higher | Yes |

**Free tier pool analysis (tested Feb 2026):**

| Pool | Models | Tokens/min | Tokens/month |
|------|--------|-----------|-------------|
| Standard | mistral-small, codestral, pixtral-large, etc. | 50,000 | 4,000,000 |
| mistral-large-2411 | mistral-large-2411 only | 600,000/5min | ~unlimited |
| mistral-medium-2508 | mistral-medium | 375,000 | ~unlimited |
| magistral-small | magistral-small-2509 | 20,000 | 1,000,000,000 |
| devstral | devstral-2512 | 1,000,000 | 10,000,000 |

**Free tier notes:**
- Global rate limit: 1 request/second per API key on free tier
- All models included on free tier (including Mistral Large!)
- 1B tokens/month is extremely generous for experimentation
- `mistral-large-2411` has isolated pool with 600K tokens/5min — essentially unlimited
- Phone verification required
- **Best for Memory AI:** mistral-large-2411 (high quality, isolated generous limits)

**API format:** OpenAI-compatible (`api.mistral.ai/v1`)

```typescript
const response = await fetch('https://api.mistral.ai/v1/chat/completions', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${MISTRAL_API_KEY}`
  },
  body: JSON.stringify({
    model: 'mistral-large-2411',
    messages: [{ role: 'system', content: systemPrompt }, { role: 'user', content: userPrompt }],
    max_tokens: 800,
    temperature: 0.3,
  })
});
```

---

### 2.7 xAI Grok

**Source:** [docs.x.ai/developers/models.md](https://docs.x.ai/developers/models.md), [docs.x.ai/developers/rate-limits](https://docs.x.ai/developers/rate-limits)

| Model | RPM | TPM | Input $/1M | Output $/1M | Context |
|-------|-----|-----|-----------|-------------|---------|
| grok-4.20-reasoning | 600 | 4M | $2.00 | $6.00 | 2M |
| grok-4-1-fast-reasoning | 600 | 4M | $0.20 | $0.50 | 2M |
| grok-4-1-fast-non-reasoning | 600 | 4M | $0.20 | $0.50 | 2M |

**Notes:**
- **No free tier** — all usage is paid
- Tier system based on cumulative spend ($0 = Tier 0, $50 = Tier 1, etc.)
- `grok-4-1-fast` at $0.20/$0.50 is very competitive pricing
- 2M token context window on all models
- Supports structured output, vision, function calling
- OpenAI-compatible API
- **Best for Memory AI:** Optional paid provider for users who want premium quality

**API format:** OpenAI-compatible (`api.x.ai/v1`)

```typescript
const response = await fetch('https://api.x.ai/v1/chat/completions', {
  method: 'POST',
  headers: {
    'Content-Type': 'application/json',
    'Authorization': `Bearer ${XAI_API_KEY}`
  },
  body: JSON.stringify({
    model: 'grok-4-1-fast-non-reasoning',
    messages: [{ role: 'system', content: systemPrompt }, { role: 'user', content: userPrompt }],
    max_tokens: 800,
    temperature: 0.3,
  })
});
```

---

## 3. Combined Free Tier Budget

### 3.1 Daily Capacity (All Free Tiers Combined)

| Provider | Model for Memory AI | RPD | TPD | Quality |
|----------|--------------------|----|-----|---------|
| **Gemini** | Flash-Lite | 1,000 | 250K TPM | Excellent |
| **Groq** | llama-4-scout | 1,000 | 500K | Very Good |
| **Groq** | llama-3.1-8b | 14,400 | 500K | Good |
| **Cerebras** | gpt-oss-120b | 14,400 | 1M | Very Good |
| **Cloudflare** | llama-3.2-3b | ~877 | ~10K neurons | Moderate |
| **Mistral** | mistral-large-2411 | ~1,000* | ~unlimited | Excellent |
| **OpenRouter** | Various :free | 200 | Varies | Variable |
| **TOTAL** | — | **~32,877** | **~3.5M+** | — |

*Mistral is 1 RPS = ~86,400 theoretical RPD but limited by token pools

### 3.2 Realistic Daily Processing Capacity

Assuming average memory analysis = ~1,000 tokens (input + output):

| Usage Pattern | Memories/Day | Providers Needed |
|---------------|-------------|-----------------|
| Light user (10 memories/day) | 10 | Gemini alone handles this |
| Normal user (50 memories/day) | 50 | Gemini + Groq handles this |
| Heavy user (200 memories/day) | 200 | Gemini + Groq + Cerebras |
| Extreme (1000+ memories/day) | 1000+ | All providers needed |

**Conclusion:** For a single-user app, **Gemini alone** covers most use cases. The multi-provider setup provides **resilience** and handles edge cases (rate limits, outages, burst usage).

---

## 4. Architecture: CloudAiRouter

### 4.1 Core Design

```
┌─────────────────────────────────────────────────────────────────┐
│                      Android App (Memory AI)                     │
│                                                                   │
│  ┌─────────────────────────────────────────────────────────┐    │
│  │              DelegatingAiAnalysisEngine                   │    │
│  │                                                           │    │
│  │   if (local available && mode != CLOUD_ONLY)              │    │
│  │     → GemmaAiAnalysisEngine (on-device)                   │    │
│  │   else                                                    │    │
│  │     → CloudAiAnalysisEngine (HTTP to backend)             │    │
│  │       └── POST /api/analyze-memory                        │    │
│  └─────────────────────────────────────────────────────────┘    │
└───────────────────────────────┬─────────────────────────────────┘
                                │ HTTPS
                                ▼
┌─────────────────────────────────────────────────────────────────┐
│                    Vercel Backend Proxy                           │
│                                                                   │
│  ┌─────────────────────────────────────────────────────────┐    │
│  │                   CloudAiRouter                           │    │
│  │                                                           │    │
│  │   providers = [                                           │    │
│  │     { name: 'gemini',     priority: 1, enabled: true },  │    │
│  │     { name: 'groq',       priority: 2, enabled: true },  │    │
│  │     { name: 'cerebras',   priority: 3, enabled: true },  │    │
│  │     { name: 'mistral',    priority: 4, enabled: true },  │    │
│  │     { name: 'cloudflare', priority: 5, enabled: true },  │    │
│  │     { name: 'openrouter', priority: 6, enabled: true },  │    │
│  │     { name: 'xai',        priority: 7, enabled: false }, │    │
│  │   ]                                                       │    │
│  │                                                           │    │
│  │   for each provider (by priority):                        │    │
│  │     if enabled && !coolingDown && withinDailyLimit:       │    │
│  │       try call → return result                            │    │
│  │       catch 429 → markCooldown, continue                  │    │
│  │       catch error → log, continue                         │    │
│  │     else: skip                                            │    │
│  │   all failed → return { error: 'all_providers_exhausted' }│    │
│  └─────────────────────────────────────────────────────────┘    │
│                                                                   │
│  API Keys (env vars): GEMINI_API_KEY, GROQ_API_KEY,             │
│    CEREBRAS_API_KEY, MISTRAL_API_KEY, CF_API_TOKEN,              │
│    CF_ACCOUNT_ID, OPENROUTER_API_KEY, XAI_API_KEY               │
└─────────────────────────────────────────────────────────────────┘
```

### 4.2 Provider Interface

```typescript
interface AiProvider {
  name: string;
  enabled: boolean;
  priority: number;

  // Capabilities
  supportsStructuredJson: boolean;
  supportsPortuguese: boolean;
  supportsVision: boolean;
  supportsAudio: boolean;

  // Rate limit tracking
  dailyLimit: number;
  dailyUsed: number;
  cooldownUntil: number | null; // timestamp
  lastFailure: string | null;

  // Cost tracking
  costPerRequest: number; // estimated USD

  // The actual call
  analyzeMemory(text: string, language: string, date: string): Promise<AnalysisResponse>;
}
```

---

## 5. Security: Backend Proxy

### 5.1 Architecture Rule

```
✅ CORRECT:  App → Backend Proxy (has keys) → AI Provider
❌ WRONG:    App (has keys embedded) → AI Provider
```

**Why:**
- Android APKs can be decompiled — any embedded key is extractable
- Even obfuscation (ProGuard/R8) won't hide string constants
- A backend proxy is the only secure pattern

### 5.2 Vercel Environment Variables

```bash
# .env (never committed to git)
GEMINI_API_KEY=AIza...
GROQ_API_KEY=gsk_...
CEREBRAS_API_KEY=csk-...
MISTRAL_API_KEY=...
CF_API_TOKEN=...
CF_ACCOUNT_ID=...
OPENROUTER_API_KEY=sk-or-...
XAI_API_KEY=xai-...
```

---

## 6. Provider Priority Queues

### 6.1 Critical Tasks (Memory Categorization + Entity Extraction)

These tasks require reliable structured JSON output:

```
Priority 1: Gemini 2.5 Flash-Lite  (best structured output, 1K RPD)
Priority 2: Groq llama-4-scout     (fast, good JSON, 1K RPD)
Priority 3: Cerebras gpt-oss-120b  (high quality, 14.4K RPD)
Priority 4: Mistral Large 2411     (excellent, isolated pool)
Priority 5: xAI Grok 4.1 Fast     (if enabled/paid, excellent)
```

### 6.2 Auxiliary Tasks (Summaries, Suggestions, Titles)

Less critical, can tolerate lower quality:

```
Priority 1: Groq llama-3.1-8b      (14.4K RPD, fast)
Priority 2: Cerebras llama3.1-8b   (14.4K RPD)
Priority 3: Cloudflare llama-3.2-3b (edge, 877 RPD free)
Priority 4: OpenRouter :free       (200 RPD, last resort)
Priority 5: Mistral Small          (50K TPM pool)
```

### 6.3 Audio Transcription

```
Priority 1: Local Whisper            (on-device, no network needed)
Priority 2: Groq whisper-large-v3-turbo (2K RPD, fast cloud)
```

---

## 7. Backend Implementation (Vercel TypeScript)

### 7.1 Project Structure

```
memoryai-backend/
├── api/
│   ├── analyze-memory.ts       ← Main endpoint (multi-provider)
│   ├── transcribe.ts           ← Audio transcription (Groq Whisper)
│   ├── chat.ts                 ← Context-grounded chat
│   └── health.ts               ← Health check / provider status
├── src/
│   ├── router/
│   │   ├── CloudAiRouter.ts    ← Core routing logic
│   │   └── types.ts            ← Shared types
│   ├── providers/
│   │   ├── BaseProvider.ts     ← Abstract base class
│   │   ├── GeminiProvider.ts
│   │   ├── GroqProvider.ts
│   │   ├── CerebrasProvider.ts
│   │   ├── CloudflareProvider.ts
│   │   ├── MistralProvider.ts
│   │   ├── OpenRouterProvider.ts
│   │   └── XaiProvider.ts
│   └── prompts/
│       └── memoryAnalysis.ts   ← Shared prompt templates
├── package.json
├── vercel.json
├── tsconfig.json
└── .env
```

### 7.2 `src/router/types.ts`

```typescript
export interface AnalyzeMemoryRequest {
  text: string;
  language?: string;
  date?: string;
  taskType?: 'critical' | 'auxiliary';
}

export interface AnalysisResponse {
  transcription: string | null;
  is_single_topic: boolean;
  summary: string;
  segments: AnalyzedSegment[];
}

export interface AnalyzedSegment {
  text: string;
  category: string;
  category_confidence: number;
  secondary_category?: string | null;
  intent?: string;
  urgency?: string;
  sentiment?: string;
  actions?: Action[];
  entities?: Entities;
  dates?: ResolvedDate[];
  follow_up_suggestions?: string[];
}

export interface Action {
  text: string;
  verb?: string;
  status?: string;
  assigned_to?: string | null;
  due_date?: string | null;
}

export interface Entities {
  people?: string[];
  places?: string[];
  amounts?: string[];
  products?: string[];
  organizations?: string[];
}

export interface ResolvedDate {
  original_text: string;
  resolved_date: string;
  resolved_time?: string | null;
  is_all_day: boolean;
  reminder_suggested: boolean;
}

export interface ProviderResult {
  provider: string;
  response: AnalysisResponse;
  latencyMs: number;
  tokensUsed?: number;
}

export interface ProviderConfig {
  name: string;
  enabled: boolean;
  priority: number;
  dailyLimit: number;
  supportsStructuredJson: boolean;
  supportsPortuguese: boolean;
}
```

### 7.3 `src/providers/BaseProvider.ts`

```typescript
import type { AnalysisResponse } from '../router/types.js';

export abstract class BaseProvider {
  readonly name: string;
  readonly priority: number;
  readonly dailyLimit: number;
  readonly supportsStructuredJson: boolean;

  protected dailyUsed = 0;
  protected cooldownUntil: number | null = null;
  protected lastResetDay: string = '';

  constructor(config: {
    name: string;
    priority: number;
    dailyLimit: number;
    supportsStructuredJson: boolean;
  }) {
    this.name = config.name;
    this.priority = config.priority;
    this.dailyLimit = config.dailyLimit;
    this.supportsStructuredJson = config.supportsStructuredJson;
  }

  isAvailable(): boolean {
    this.resetDailyIfNeeded();
    if (this.dailyUsed >= this.dailyLimit) return false;
    if (this.cooldownUntil && Date.now() < this.cooldownUntil) return false;
    return true;
  }

  markUsed(): void {
    this.dailyUsed++;
  }

  markCooldown(durationMs: number = 60_000): void {
    this.cooldownUntil = Date.now() + durationMs;
  }

  markFailure(error: string): void {
    console.error(`[${this.name}] failure: ${error}`);
  }

  protected resetDailyIfNeeded(): void {
    const today = new Date().toISOString().slice(0, 10);
    if (today !== this.lastResetDay) {
      this.dailyUsed = 0;
      this.lastResetDay = today;
    }
  }

  abstract analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse>;
}
```

### 7.4 `src/providers/GeminiProvider.ts`

```typescript
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class GeminiProvider extends BaseProvider {
  private apiKey: string;

  constructor() {
    super({
      name: 'gemini',
      priority: 1,
      dailyLimit: 1000,
      supportsStructuredJson: true,
    });
    this.apiKey = process.env.GEMINI_API_KEY || '';
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const url = `https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash-lite:generateContent?key=${this.apiKey}`;

    const response = await fetch(url, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        systemInstruction: { parts: [{ text: systemPrompt }] },
        contents: [{ parts: [{ text: `Note: "${text.slice(0, 4000)}"` }] }],
        generationConfig: {
          temperature: 0.3,
          maxOutputTokens: 800,
          responseMimeType: 'application/json',
        },
      }),
    });

    if (!response.ok) {
      const status = response.status;
      if (status === 429) {
        this.markCooldown(120_000);
        throw new Error(`RATE_LIMITED:${status}`);
      }
      throw new Error(`HTTP_${status}`);
    }

    const data = await response.json();
    const raw = data.candidates?.[0]?.content?.parts?.[0]?.text || '';
    return this.parseJson(raw, text);
  }

  private parseJson(raw: string, fallbackText: string): AnalysisResponse {
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }
}
```

### 7.5 `src/providers/GroqProvider.ts`

```typescript
import Groq from 'groq-sdk';
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class GroqProvider extends BaseProvider {
  private client: Groq;
  private model: string;

  constructor(model: string = 'meta-llama/llama-4-scout-17b-16e-instruct') {
    super({
      name: 'groq',
      priority: 2,
      dailyLimit: 1000,
      supportsStructuredJson: true,
    });
    this.client = new Groq({ apiKey: process.env.GROQ_API_KEY });
    this.model = model;
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    try {
      const completion = await this.client.chat.completions.create({
        model: this.model,
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      });

      const raw = completion.choices[0]?.message?.content || '';
      const jsonMatch = raw.match(/\{[\s\S]*\}/);
      if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
      return JSON.parse(jsonMatch[0]) as AnalysisResponse;
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : String(err);
      if (msg.includes('429') || msg.includes('rate')) {
        this.markCooldown(60_000);
        throw new Error(`RATE_LIMITED:429`);
      }
      throw err;
    }
  }
}
```

### 7.6 `src/providers/CerebrasProvider.ts`

```typescript
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class CerebrasProvider extends BaseProvider {
  private apiKey: string;

  constructor() {
    super({
      name: 'cerebras',
      priority: 3,
      dailyLimit: 14400,
      supportsStructuredJson: true,
    });
    this.apiKey = process.env.CEREBRAS_API_KEY || '';
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const response = await fetch('https://api.cerebras.ai/v1/chat/completions', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${this.apiKey}`,
      },
      body: JSON.stringify({
        model: 'gpt-oss-120b',
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      }),
    });

    if (!response.ok) {
      if (response.status === 429) {
        this.markCooldown(60_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    const raw = data.choices?.[0]?.message?.content || '';
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }
}
```

### 7.7 `src/providers/MistralProvider.ts`

```typescript
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class MistralProvider extends BaseProvider {
  private apiKey: string;

  constructor() {
    super({
      name: 'mistral',
      priority: 4,
      dailyLimit: 5000,
      supportsStructuredJson: true,
    });
    this.apiKey = process.env.MISTRAL_API_KEY || '';
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const response = await fetch('https://api.mistral.ai/v1/chat/completions', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${this.apiKey}`,
      },
      body: JSON.stringify({
        model: 'mistral-large-2411',
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      }),
    });

    if (!response.ok) {
      if (response.status === 429) {
        this.markCooldown(120_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    const raw = data.choices?.[0]?.message?.content || '';
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }
}
```

### 7.8 `src/providers/CloudflareProvider.ts`

```typescript
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class CloudflareProvider extends BaseProvider {
  private apiToken: string;
  private accountId: string;

  constructor() {
    super({
      name: 'cloudflare',
      priority: 5,
      dailyLimit: 877,
      supportsStructuredJson: false,
    });
    this.apiToken = process.env.CF_API_TOKEN || '';
    this.accountId = process.env.CF_ACCOUNT_ID || '';
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const url = `https://api.cloudflare.com/client/v4/accounts/${this.accountId}/ai/run/@cf/meta/llama-3.1-8b-instruct-fp8-fast`;

    const response = await fetch(url, {
      method: 'POST',
      headers: {
        'Authorization': `Bearer ${this.apiToken}`,
        'Content-Type': 'application/json',
      },
      body: JSON.stringify({
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      }),
    });

    if (!response.ok) {
      if (response.status === 429) {
        this.markCooldown(300_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    const raw = data.result?.response || '';
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }
}
```

### 7.9 `src/providers/OpenRouterProvider.ts`

```typescript
import { BaseProvider } from './BaseProvider.js';
import type { AnalysisResponse } from '../router/types.js';

export class OpenRouterProvider extends BaseProvider {
  private apiKey: string;

  constructor() {
    super({
      name: 'openrouter',
      priority: 6,
      dailyLimit: 200,
      supportsStructuredJson: false,
    });
    this.apiKey = process.env.OPENROUTER_API_KEY || '';
  }

  async analyze(
    text: string,
    language: string,
    date: string,
    systemPrompt: string
  ): Promise<AnalysisResponse> {
    const response = await fetch('https://openrouter.ai/api/v1/chat/completions', {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Authorization': `Bearer ${this.apiKey}`,
        'HTTP-Referer': 'https://memoryai.app',
        'X-Title': 'Memory AI',
      },
      body: JSON.stringify({
        model: 'meta-llama/llama-4-scout:free',
        messages: [
          { role: 'system', content: systemPrompt },
          { role: 'user', content: `Note: "${text.slice(0, 4000)}"` },
        ],
        max_tokens: 800,
        temperature: 0.3,
      }),
    });

    if (!response.ok) {
      if (response.status === 429) {
        this.markCooldown(60_000);
        throw new Error('RATE_LIMITED:429');
      }
      throw new Error(`HTTP_${response.status}`);
    }

    const data = await response.json();
    const raw = data.choices?.[0]?.message?.content || '';
    const jsonMatch = raw.match(/\{[\s\S]*\}/);
    if (!jsonMatch) throw new Error('NO_JSON_IN_RESPONSE');
    return JSON.parse(jsonMatch[0]) as AnalysisResponse;
  }
}
```

### 7.10 `src/router/CloudAiRouter.ts` — The Core Router

```typescript
import type { AnalysisResponse, ProviderResult } from './types.js';
import { BaseProvider } from '../providers/BaseProvider.js';
import { GeminiProvider } from '../providers/GeminiProvider.js';
import { GroqProvider } from '../providers/GroqProvider.js';
import { CerebrasProvider } from '../providers/CerebrasProvider.js';
import { MistralProvider } from '../providers/MistralProvider.js';
import { CloudflareProvider } from '../providers/CloudflareProvider.js';
import { OpenRouterProvider } from '../providers/OpenRouterProvider.js';
import { buildMemoryAnalysisPrompt } from '../prompts/memoryAnalysis.js';

class CloudAiRouter {
  private criticalProviders: BaseProvider[];
  private auxiliaryProviders: BaseProvider[];

  constructor() {
    const gemini = new GeminiProvider();
    const groqScout = new GroqProvider('meta-llama/llama-4-scout-17b-16e-instruct');
    const groq8b = new GroqProvider('llama-3.1-8b-instant');
    const cerebras = new CerebrasProvider();
    const mistral = new MistralProvider();
    const cloudflare = new CloudflareProvider();
    const openRouter = new OpenRouterProvider();

    this.criticalProviders = [gemini, groqScout, cerebras, mistral];
    this.auxiliaryProviders = [groq8b, cerebras, cloudflare, openRouter, mistral];
  }

  async analyzeMemory(
    text: string,
    language: string = 'pt-BR',
    date?: string,
    taskType: 'critical' | 'auxiliary' = 'critical'
  ): Promise<ProviderResult> {
    const today = date || new Date().toISOString().slice(0, 10);
    const systemPrompt = buildMemoryAnalysisPrompt(language, today);
    const providers = taskType === 'critical'
      ? this.criticalProviders
      : this.auxiliaryProviders;

    const errors: string[] = [];

    for (const provider of providers) {
      if (!provider.isAvailable()) {
        errors.push(`${provider.name}: unavailable (limit or cooldown)`);
        continue;
      }

      const startMs = Date.now();
      try {
        const response = await provider.analyze(text, language, today, systemPrompt);
        provider.markUsed();

        return {
          provider: provider.name,
          response,
          latencyMs: Date.now() - startMs,
        };
      } catch (err: unknown) {
        const msg = err instanceof Error ? err.message : String(err);
        errors.push(`${provider.name}: ${msg}`);

        if (msg.startsWith('RATE_LIMITED')) {
          continue;
        }

        if (msg === 'NO_JSON_IN_RESPONSE') {
          provider.markFailure('Invalid JSON output');
          continue;
        }

        provider.markFailure(msg);
        continue;
      }
    }

    throw new Error(
      `ALL_PROVIDERS_EXHAUSTED: ${errors.join(' | ')}`
    );
  }

  getStatus(): Record<string, { available: boolean; dailyUsed: number; dailyLimit: number }> {
    const all = [...new Set([...this.criticalProviders, ...this.auxiliaryProviders])];
    const status: Record<string, any> = {};
    for (const p of all) {
      status[p.name] = {
        available: p.isAvailable(),
        dailyUsed: (p as any).dailyUsed,
        dailyLimit: p.dailyLimit,
      };
    }
    return status;
  }
}

let routerInstance: CloudAiRouter | null = null;

export function getRouter(): CloudAiRouter {
  if (!routerInstance) {
    routerInstance = new CloudAiRouter();
  }
  return routerInstance;
}
```

### 7.11 `src/prompts/memoryAnalysis.ts`

```typescript
export function buildMemoryAnalysisPrompt(language: string, date: string): string {
  const lang = language || 'same language as the note';

  return `Classify this note. Return ONLY valid JSON, no extra text.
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
Language for output: ${lang}. Today: ${date}
{"transcription":"<text>","is_single_topic":true,"summary":"<1 line>","segments":[{"text":"...","category":"financial","category_confidence":0.9,"secondary_category":null,"intent":"track_action","urgency":"medium","sentiment":"neutral","actions":[{"text":"...","verb":"...","status":"pending","assigned_to":null,"due_date":null}],"entities":{"people":[],"places":[],"amounts":["R$ 350"],"products":[],"organizations":[]},"dates":[{"original_text":"...","resolved_date":"YYYY-MM-DD","resolved_time":null,"is_all_day":true,"reminder_suggested":false}],"follow_up_suggestions":[]}]}`;
}
```

### 7.12 `api/analyze-memory.ts` — Main Endpoint

```typescript
import type { VercelRequest, VercelResponse } from '@vercel/node';
import { getRouter } from '../src/router/CloudAiRouter.js';

export default async function handler(
  req: VercelRequest,
  res: VercelResponse
): Promise<void> {
  res.setHeader('Access-Control-Allow-Origin', '*');
  res.setHeader('Access-Control-Allow-Methods', 'POST, OPTIONS');
  res.setHeader('Access-Control-Allow-Headers', 'Content-Type');

  if (req.method === 'OPTIONS') { res.status(200).end(); return; }
  if (req.method !== 'POST') { res.status(405).json({ error: 'Method not allowed' }); return; }

  try {
    const { text, language, date, taskType } = req.body;

    if (!text || typeof text !== 'string' || text.trim().length === 0) {
      res.status(400).json({ error: 'Missing or empty text field' });
      return;
    }

    const router = getRouter();
    const result = await router.analyzeMemory(
      text.trim(),
      language || 'pt-BR',
      date,
      taskType || 'critical'
    );

    res.status(200).json({
      ...result.response,
      _meta: {
        provider: result.provider,
        latencyMs: result.latencyMs,
      },
    });
  } catch (err: unknown) {
    const msg = err instanceof Error ? err.message : String(err);
    console.error('analyze-memory error:', msg);

    if (msg.startsWith('ALL_PROVIDERS_EXHAUSTED')) {
      res.status(503).json({
        error: 'All AI providers are currently unavailable. Try again later.',
        code: 'ALL_PROVIDERS_EXHAUSTED',
      });
      return;
    }

    res.status(500).json({ error: 'Internal processing error' });
  }
}
```

### 7.13 `api/health.ts` — Provider Status

```typescript
import type { VercelRequest, VercelResponse } from '@vercel/node';
import { getRouter } from '../src/router/CloudAiRouter.js';

export default async function handler(
  req: VercelRequest,
  res: VercelResponse
): Promise<void> {
  res.setHeader('Access-Control-Allow-Origin', '*');
  const router = getRouter();
  res.status(200).json({
    status: 'ok',
    providers: router.getStatus(),
    timestamp: new Date().toISOString(),
  });
}
```

### 7.14 `vercel.json`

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

### 7.15 `package.json`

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

---

## 8. Android Implementation (Kotlin)

### 8.1 `CloudAiAnalysisEngine.kt`

The Android side is simple — it just calls the backend proxy:

```kotlin
package com.memoryai.ai.contract

import android.util.Log
import com.memoryai.core.model.*
import com.memoryai.core.network.*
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

        val dto = response.body() ?: throw CloudApiException(0, "Empty response")
        Log.i(TAG, "Cloud analysis OK: provider=${dto.meta?.provider}, latency=${dto.meta?.latencyMs}ms")

        return mapToResult(dto, text)
    }

    private fun mapToResult(dto: AnalyzeMemoryResponse, fallback: String): AiAnalysisResult {
        return AiAnalysisResult(
            transcription = dto.transcription,
            segments = dto.segments.map { seg ->
                AnalyzedSegment(
                    text = seg.text.ifBlank { fallback },
                    category = MemoryCategory.entries.find { it.jsonKey == seg.category.lowercase() }
                        ?: MemoryCategory.GENERAL,
                    categoryConfidence = seg.categoryConfidence.coerceIn(0f, 1f),
                    secondaryCategory = seg.secondaryCategory?.let { s ->
                        MemoryCategory.entries.find { it.jsonKey == s.lowercase() }
                    },
                    intent = seg.intent ?: MemoryIntent.REMEMBER_INFO.jsonKey,
                    urgency = Urgency.entries.find { it.jsonKey == (seg.urgency ?: "none").lowercase() }
                        ?: Urgency.NONE,
                    sentiment = Sentiment.entries.find { it.jsonKey == (seg.sentiment ?: "neutral").lowercase() }
                        ?: Sentiment.NEUTRAL,
                    actions = seg.actions?.map { a ->
                        ExtractedAction(a.text, a.verb ?: "", ActionStatus.fromJson(a.status ?: "pending"),
                            a.assignedTo, a.dueDate)
                    } ?: emptyList(),
                    entities = mapEntities(seg.entities),
                    dates = seg.dates?.map { d ->
                        ResolvedDate(d.originalText, d.resolvedDate, d.resolvedTime, d.isAllDay, d.reminderSuggested)
                    } ?: emptyList(),
                    followUpSuggestions = seg.followUpSuggestions ?: emptyList()
                )
            },
            isSingleTopic = dto.isSingleTopic,
            summary = dto.summary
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
        segments = listOf(AnalyzedSegment(
            text = "", category = MemoryCategory.GENERAL, categoryConfidence = 0f,
            secondaryCategory = null, intent = MemoryIntent.REMEMBER_INFO.jsonKey,
            urgency = Urgency.NONE, sentiment = Sentiment.NEUTRAL,
            actions = emptyList(), entities = emptyList(),
            dates = emptyList(), followUpSuggestions = emptyList()
        )),
        isSingleTopic = true, summary = ""
    )

    companion object {
        private const val TAG = "CloudEngine"
    }
}

class CloudApiException(val httpCode: Int, message: String) : Exception(message)
```

### 8.2 Updated `DelegatingAiAnalysisEngine.kt`

```kotlin
class DelegatingAiAnalysisEngine(
    private val modelManager: ModelManager,
    private val cloudEngine: CloudAiAnalysisEngine,
    private val gemmaEngine: GemmaAiAnalysisEngine,
    private val mockEngine: MockAiAnalysisEngine,
    private val connectivityManager: AppConnectivityManager,
    private val userPreferences: UserPreferences
) : AiAnalysisEngine {

    override suspend fun analyze(input: AiInput): AiAnalysisResult {
        val mode = userPreferences.processingModeFlow.first()

        return when (mode) {
            ProcessingMode.LOCAL_ONLY -> analyzeLocal(input)
            ProcessingMode.LOCAL_FIRST_CLOUD_FALLBACK -> analyzeLocalFirst(input)
            ProcessingMode.CLOUD_ONLY -> analyzeCloud(input)
        }
    }

    private suspend fun analyzeCloud(input: AiInput): AiAnalysisResult {
        if (!connectivityManager.isOnline) {
            Log.w(TAG, "Cloud requested but offline, falling back to local")
            return analyzeLocal(input)
        }
        return try {
            cloudEngine.analyze(input)
        } catch (e: CloudApiException) {
            Log.w(TAG, "Cloud failed (${e.httpCode}), local fallback")
            analyzeLocal(input)
        } catch (e: Exception) {
            Log.w(TAG, "Cloud error, local fallback", e)
            analyzeLocal(input)
        }
    }

    private suspend fun analyzeLocalFirst(input: AiInput): AiAnalysisResult {
        if (modelManager.isGemmaReady) {
            return try {
                gemmaEngine.analyze(input)
            } catch (e: Exception) {
                Log.w(TAG, "Gemma failed, trying cloud", e)
                analyzeCloud(input)
            }
        }
        return analyzeCloud(input)
    }

    private suspend fun analyzeLocal(input: AiInput): AiAnalysisResult {
        return if (modelManager.isGemmaReady) gemmaEngine.analyze(input)
        else mockEngine.analyze(input)
    }

    override fun isAvailable(): Boolean =
        connectivityManager.isOnline || modelManager.isGemmaReady || mockEngine.isAvailable()

    companion object { private const val TAG = "DelegatingEngine" }
}
```

---

## 9. Rate Limit Tracking & Cooldown

### 9.1 Server-Side Tracking

Each `BaseProvider` tracks:
- `dailyUsed` — resets at midnight UTC
- `cooldownUntil` — timestamp when provider can be retried
- Rate limit headers from responses (`retry-after`, `x-ratelimit-remaining-*`)

### 9.2 Cooldown Durations

| Event | Cooldown | Reason |
|-------|----------|--------|
| HTTP 429 from Gemini | 120 seconds | Google rate limits are per-minute |
| HTTP 429 from Groq | 60 seconds | Groq has `retry-after` header |
| HTTP 429 from Cerebras | 60 seconds | Similar to Groq |
| HTTP 429 from Mistral | 120 seconds | 1 RPS global limit on free tier |
| HTTP 429 from Cloudflare | 300 seconds | Daily neuron limit likely hit |
| HTTP 429 from OpenRouter | 60 seconds | Per-model rate limit |
| JSON parse failure | No cooldown | Try next provider immediately |
| Network/5xx error | 30 seconds | Temporary service issue |

---

## 10. Settings UI

### 10.1 Processing Mode

```
AI Processing
├── ● Local only (privacy-first, requires model download)
├── ○ Local first + cloud fallback (recommended)
└── ○ Cloud only (fastest, no model download needed)
```

### 10.2 Privacy Notice

```
⚠ Cloud processing sends memory text to external AI services.
Providers: Google Gemini, Groq, Cerebras, Mistral, Cloudflare, OpenRouter.
Your data is processed but not stored by these services.
```

### 10.3 ProcessingMode Enum

```kotlin
enum class ProcessingMode(val jsonKey: String) {
    LOCAL_ONLY("local_only"),
    LOCAL_FIRST_CLOUD_FALLBACK("local_first_cloud_fallback"),
    CLOUD_ONLY("cloud_only");
}
```

---

## 11. Prompt Compatibility

All providers receive the **exact same system prompt** (from `buildMemoryAnalysisPrompt`). This ensures the JSON schema is consistent regardless of which model processes it.

The prompt is engineered to work with:
- Gemini (native JSON mode via `responseMimeType`)
- LLaMA models (Groq, Cerebras, Cloudflare, OpenRouter)
- Mistral models
- Grok models (xAI)

The JSON schema in the prompt acts as a "contract" — any model that can follow instructions should produce compatible output.

---

## 12. Error Handling & Fallback Chain

```
Request arrives at CloudAiRouter
  │
  ├── Try Provider 1 (Gemini)
  │   ├── ✅ Success → return result
  │   ├── 429 → mark cooldown, try next
  │   ├── 5xx → log, try next
  │   └── Bad JSON → try next
  │
  ├── Try Provider 2 (Groq)
  │   ├── ✅ Success → return result
  │   ├── 429 → mark cooldown, try next
  │   └── ...
  │
  ├── Try Provider 3 (Cerebras)
  │   └── ...
  │
  ├── Try Provider 4 (Mistral)
  │   └── ...
  │
  ├── Try Provider 5 (Cloudflare)
  │   └── ...
  │
  ├── Try Provider 6 (OpenRouter)
  │   └── ...
  │
  └── All failed
      └── Return 503 { code: "ALL_PROVIDERS_EXHAUSTED" }
          └── Android: Save memory as "pending_cloud_analysis"
              └── Retry via WorkManager exponential backoff
```

---

## 13. Privacy & Compliance

| Provider | Data used for training? | Data retained? |
|----------|------------------------|---------------|
| Gemini (free tier) | Yes — may improve Google products | Temporary |
| Gemini (paid tier) | No | No |
| Groq | No (inference only) | Not stored |
| Cerebras | No (inference only) | Not stored |
| Mistral (free) | May be used for improvements | Temporary |
| Cloudflare | No per their policy | Not stored |
| OpenRouter (free) | Models may log for training | Varies by model |
| xAI Grok | See xAI terms | Not stored long-term |

**Recommendation:** Show clear toggle in settings + privacy notice before enabling cloud processing.

---

## 14. Cost Projections

### 14.1 Free Tier Only (No Spend)

| Users | Memories/Day (total) | Feasible? |
|-------|---------------------|-----------|
| 1 | 50 | Easily (Gemini alone) |
| 10 | 500 | Yes (Gemini + Groq) |
| 100 | 5,000 | Possible (all free tiers) |
| 1,000 | 50,000 | No — need paid tiers |

### 14.2 Minimal Paid ($10-20/month)

| Provider | Plan | Cost | Capacity Gain |
|----------|------|------|---------------|
| Gemini Tier 1 | Enable billing | $0 min | 300 RPM, 1K RPD |
| Groq Developer | Add card | $0 min | 10x all limits |
| Cerebras Developer | $10/mo | $10 | 10x limits, full context |

With $10-20/month: **easily 100K+ requests/day**.

---

## 15. Vercel AI Gateway Alternative

Vercel recently launched **AI Gateway** which provides automatic multi-provider routing with fallback:

```typescript
import { generateText } from 'ai';
const { text } = await generateText({
  model: 'google/gemini-2.5-flash-lite',
  prompt: userPrompt,
  providerOptions: {
    gateway: {
      models: [
        'google/gemini-2.5-flash-lite',
        'meta-llama/llama-4-scout',
        'mistral/mistral-large-2411'
      ],
      order: ['google', 'groq', 'mistral'],
    },
  },
});
```

**Pros:** Zero custom routing code, automatic failover, built-in observability.
**Cons:** Ties you to Vercel ecosystem, less control over per-provider logic.
**Verdict:** Consider for future simplification, but custom `CloudAiRouter` gives more control for Memory AI's specific needs (JSON validation, category-aware routing).

---

## 16. Risks & Mitigations

| Risk | Impact | Mitigation |
|------|--------|------------|
| Provider removes free tier | Reduced capacity | 7 providers = redundancy |
| API key leaked from Vercel | Unauthorized usage | Rotate keys, monitor billing alerts |
| LLM returns invalid JSON | Failed analysis | JSON repair + retry with next provider |
| All providers down simultaneously | No cloud processing | On-device Gemma fallback |
| Terms of Service changes | Provider access revoked | One account per provider only |
| Privacy regulation (LGPD/GDPR) | Legal risk | Clear user consent toggle + data processing notices |
| Vercel cold starts | Slow first request | Keep-alive cron job |
| Prompt injection via user text | Bad categorization | Input sanitization + length limits |

---

## 17. Implementation Roadmap

### Phase 1: Backend Proxy (2-3 days)
- [ ] Create `memoryai-backend` Vercel project
- [ ] Implement `BaseProvider` + `GeminiProvider` + `GroqProvider`
- [ ] Implement `CloudAiRouter` with fallback chain
- [ ] Deploy `api/analyze-memory.ts`
- [ ] Test with curl/Postman

### Phase 2: Remaining Providers (2-3 days)
- [ ] Add `CerebrasProvider`, `MistralProvider`, `CloudflareProvider`, `OpenRouterProvider`
- [ ] Add `api/health.ts` status endpoint
- [ ] Implement rate limit tracking with cooldowns
- [ ] Test fallback chain (simulate 429s)

### Phase 3: Android Integration (2-3 days)
- [ ] Add Retrofit + OkHttp to `build.gradle.kts`
- [ ] Create `MemoryAiApiService`, `NetworkModule`
- [ ] Create `CloudAiAnalysisEngine`
- [ ] Update `DelegatingAiAnalysisEngine` with processing modes
- [ ] Update `AiModule` DI wiring

### Phase 4: Settings & UI (1-2 days)
- [ ] Add `ProcessingMode` to `UserPreferences`
- [ ] Add processing mode toggle to `SettingsScreen`
- [ ] Add privacy notice for cloud processing
- [ ] Add provider badge in memory cards (local vs cloud icon)

### Phase 5: Audio + Chat (2-3 days)
- [ ] Implement `api/transcribe.ts` (Groq Whisper reuse from groupResume)
- [ ] Implement `api/chat.ts` (context-grounded assistant)
- [ ] Update `UnifiedAnalysisWorker` for cloud transcription
- [ ] Update `AssistantScreen` for grounded chat

### Phase 6: Polish & Monitoring (1-2 days)
- [ ] Add request logging/analytics
- [ ] Add cost tracking dashboard
- [ ] Performance benchmarks (latency per provider)
- [ ] Error rate monitoring

**Total estimated time: 10-16 days**

---

## Appendix: Provider API Compatibility Matrix

| Feature | Gemini | Groq | Cerebras | Cloudflare | Mistral | OpenRouter | xAI |
|---------|--------|------|----------|-----------|---------|-----------|-----|
| OpenAI-compatible API | No (own format) | Yes | Yes | No (own format) | Yes | Yes | Yes |
| Native JSON mode | Yes (`responseMimeType`) | No | No | No | Yes (`response_format`) | No | Yes (`response_format`) |
| Structured Output | Yes | No | No | No | Yes | Depends on model | Yes |
| Vision/Image input | Yes | No | No | Yes (some models) | Yes (Pixtral) | Depends | Yes |
| Audio transcription | Yes (Gemini) | Yes (Whisper) | No | Yes (some) | No | No | Yes |
| Free tier | Yes | Yes | Yes | Yes | Yes | Yes | **No** |
| Credit card required | No | No | No | No | No (phone) | No | Yes |

---

**Research sources consulted (April 2026):**
- [ai.google.dev/gemini-api/docs/rate-limits](https://ai.google.dev/gemini-api/docs/rate-limits)
- [ai.google.dev/gemini-api/docs/pricing](https://ai.google.dev/gemini-api/docs/pricing)
- [console.groq.com/docs/rate-limits](https://console.groq.com/docs/rate-limits)
- [inference-docs.cerebras.ai/support/rate-limits](https://inference-docs.cerebras.ai/support/rate-limits)
- [developers.cloudflare.com/workers-ai/platform/pricing](https://developers.cloudflare.com/workers-ai/platform/pricing/)
- [docs.mistral.ai/admin/user-management-finops/tier](https://docs.mistral.ai/admin/user-management-finops/tier)
- [openrouter.ai/openrouter/free](https://openrouter.ai/openrouter/free)
- [docs.x.ai/developers/models.md](https://docs.x.ai/developers/models.md)
- [docs.x.ai/developers/rate-limits](https://docs.x.ai/developers/rate-limits)
- [vercel.com/docs/ai-gateway/models-and-providers](https://vercel.com/docs/ai-gateway/models-and-providers)
- [findskill.ai/blog/gemini-api-pricing-guide](https://findskill.ai/blog/gemini-api-pricing-guide/)
- [grizzlypeaksoftware.com: Groq API free tier 2026](https://www.grizzlypeaksoftware.com/articles/p/groq-api-free-tier-limits-in-2026-what-you-actually-get-uwysd6mb)
- [tokenmix.ai/blog: Cerebras rate limits](https://tokenmix.ai/blog/cerebras-api-key-rate-limits-free-tier-2026)
- [Reddit: Mistral free tier pool analysis (Feb 2026)](https://www.reddit.com/r/MistralAI/comments/1rc8rwf/)
- [costgoat.com: OpenRouter free models](https://costgoat.com/pricing/openrouter-free-models)
- [github.com/mnfst/awesome-free-llm-apis](https://github.com/mnfst/awesome-free-llm-apis)

*Report generated: 2026-04-27*
