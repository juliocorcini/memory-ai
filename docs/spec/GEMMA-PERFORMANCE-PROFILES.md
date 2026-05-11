# Gemma Performance Profiles — Memory AI

## Overview

Gemma Task Profiles optimize inference by tailoring prompt budget, output limit, and
sampler config per task type. This prevents slow responses for simple tasks and ensures
complex tasks get enough context window.

## Profiles

| Profile | Purpose | Max Input | Max Output | Temp | TopK | TopP |
|---------|---------|-----------|------------|------|------|------|
| FAST_CLASSIFY | Category, urgency, short title | 512 | 120 | 0.3 | 10 | 0.85 |
| LANGUAGE_NORMALIZE | Fix Whisper PT/ES artifacts | 1500 | 1500 | 0.2 | 5 | 0.9 |
| FULL_ANALYZE | Complete memory analysis | 4000 | 1200 | 0.5 | 20 | 0.9 |
| STREAM_SPLIT | Split long recording into segments | 8000 | 2000 | 0.4 | 15 | 0.9 |
| ASSISTANT_RAG | Chat with memory context | 6000 | 900 | 0.7 | 30 | 0.92 |
| REPORT_DIGEST | Weekly/monthly report | 16000 | 2500 | 0.5 | 20 | 0.9 |
| MEETING_CHUNK | Meeting chunk analysis | 8000 | 2000 | 0.4 | 15 | 0.88 |
| PHOTO_ANALYZE | Photo OCR text + annotations | 2000 | 800 | 0.4 | 15 | 0.9 |
| ENTITY_EXTRACT | People, places, orgs extraction | 2000 | 600 | 0.2 | 10 | 0.85 |
| JSON_REPAIR | Fix malformed JSON | 4000 | 4000 | 0.1 | 5 | 0.8 |
| DEEP_ANALYSIS | Full 32k context window | 32000 | 4000 | 0.5 | 20 | 0.9 |

## Token Estimation

Approximate: 1 token ≈ 4 characters (English/Portuguese average).

- **FAST_CLASSIFY**: Notes up to ~400 chars → fast response in <2s
- **FULL_ANALYZE**: Notes up to ~3000 chars → detailed response in 10-30s
- **STREAM_SPLIT**: Long recordings up to ~6000 chars → split into segments
- **DEEP_ANALYSIS**: Uses full 32k context for complex multi-memory analysis

## Usage in Code

```kotlin
// Quick categorization
val response = modelManager.gemmaInfer(GemmaTaskProfile.FAST_CLASSIFY, prompt)

// Full analysis (default for UnifiedAnalysisWorker)
val response = modelManager.gemmaInfer(GemmaTaskProfile.FULL_ANALYZE, prompt)

// Assistant chat (preserves conversation)
val response = modelManager.gemmaInfer(GemmaTaskProfile.ASSISTANT_RAG, prompt)
```

## Profile Selection Logic

| Scenario | Profile |
|----------|---------|
| Text < 100 chars | FAST_CLASSIFY |
| Text 100-500 chars | FULL_ANALYZE |
| Text 500-2000 chars | STREAM_SPLIT |
| Text > 2000 chars | DEEP_ANALYSIS |
| Whisper correction | LANGUAGE_NORMALIZE |
| Photo with OCR | PHOTO_ANALYZE |
| Meeting chunk | MEETING_CHUNK |
| Weekly digest | REPORT_DIGEST |
| Assistant conversation | ASSISTANT_RAG |

## GPU Acceleration

Gemma automatically attempts GPU initialization first (`Backend.GPU()`).
If GPU fails (device incompatible), falls back to CPU (`Backend.CPU()`).
GPU typically provides 2-5x speedup on supported devices.

## Conversation Lifecycle

- Most profiles reset the conversation before each call (`resetConversation = true`)
- `ASSISTANT_RAG` preserves conversation context (`resetConversation = false`)
- `resetGemmaConversation()` can be called manually when needed
