# Memory AI — Implementation Phases v5

**Version:** 5.0 (Gemma 4 + 24 Features)
**Date:** 2026-04-25

---

## Execution Model

Each phase = ONE prompt in Cursor. AI reads specs → builds everything → fixes errors → delivers.
See `IMPLEMENTATION-GUIDE.md` for exact prompts.

---

## Phase Overview

| Phase | Focus | Features | Duration (est.) |
|-------|-------|----------|-----------------|
| **0** | Technical Spike | Gemma 4 E2B, **Whisper.cpp** Q8_0, LiteRT-LM, audio ≤30s + **>30s** STT, function calling, RAM/latency | 1-2 weeks |
| **1** | Foundation | Project setup, DB, theme, navigation, settings, location | 1-2 weeks |
| **2** | Capture + AI Pipeline | F01, F02, F17, F23, F24, AI pipeline (mock), Feed UI | 2-3 weeks |
| **3** | Intelligence | F03-F09, F14, Calendar, Reminders, Search (Gemma 4 integration) | 3-5 weeks |
| **4** | Power Features | F10-F13, F15-F16, F19-F22, Cloud, Pro billing | 4-8 weeks |

**Total: 11-20 weeks with AI-assisted development**

*Note: Original 10-16 day estimate was unrealistic. On-device ML integration (model loading, quantization, audio constraints, function calling) requires significant debugging. See SOURCE-OF-TRUTH.md for rationale.*

---

## Phase 0: Technical Spike (MANDATORY)

**What gets validated:**
- Android project boots with LiteRT-LM dependency
- Gemma 4 E2B model downloads and loads successfully
- Audio ≤ 30s processed via native audio input → get transcription
- Text prompt → Gemma 4 → structured JSON via function calling
- Measure: RAM usage, inference latency, function call reliability
- **Whisper.cpp** → text → Gemma 4 analysis (for audio > 30s); 5-min chunk + optional streaming window smoke test
- EmbeddingGemma loads and generates vectors
- Document findings: what works, what doesn't, what needs workarounds

**Success criteria:**
- Gemma 4 E2B runs on a mid-range phone (6GB+ RAM)
- Function calling returns valid JSON > 90% of the time
- Inference latency < 15 seconds for a typical memory (50-200 words)
- Audio transcription works for ≤ 30s clips
- **Whisper.cpp** transcribes > 30s audio and meeting-length chunks with acceptable latency/RAM

**If Phase 0 fails:** Pivot to cloud-first with on-device as enhancement (reverse the current strategy).

**Duration:** 1-2 weeks

---

## Phase 1: Foundation

**What gets built:**
- Android project scaffold (Hilt, Room, Compose, Navigation, LiteRT-LM)
- ALL database tables from DATABASE.md (including location columns, meeting_type)
- Theme setup: **Stitch design tokens** applied to Compose theme (colors, typography, spacing per `docs/design/stitch/DESIGN-EXTRACTION.md`)
- Navigation: Feed, Search, Calendar, People, Settings
- Core domain models (Memory, Person, Entity, etc. + Meeting, Report)
- Settings with DataStore (quality/fast mode, location, notifications)
- Location service setup (FusedLocationProviderClient)

---

## Phase 2: Capture + AI Pipeline

**What gets built:**
- F01: Voice Capture (audio + **Whisper.cpp** live partials when >30s/meeting + auto-stop + haptic)
- F02: Text Input
- F23: Processing Notifications (notification channels, action buttons)
- F24: Location Tagging (GPS at capture time, reverse geocoding)
- F17: Share Intent (receive shared text/URLs from other apps)
- AI Pipeline with mock engine (AiAnalysisEngine interface → MockEngine)
- Feed Screen with MemoryCards (shimmer, categories, urgency)
- Full JSON schema for Gemma 4 function calls

---

## Phase 3: Intelligence (Gemma 4 Integration)

**What gets built:**
- Gemma 4 E2B/E4B integration (LiteRT-LM or AI Edge SDK)
- ModelManager (download, verify, load, device tier detection)
- F03: Stream Splitting (via Gemma 4, not regex)
- F04: Categorization (via Gemma 4)
- F07: Meaning Engine (via Gemma 4)
- F08: Time Intelligence + Calendar UI
- F09: Entity Extraction (via Gemma 4)
- F14: Smart Reminders (AlarmManager + notifications)
- F05: Full-Text Search UI
- F06: Export & Backup

---

## Phase 4: Power Features

**What gets built:**
- F10: Semantic Search (EmbeddingGemma + hybrid search)
- F11: Memory Chains (embeddings + Gemma 4 chain detection)
- F12: Conversational Assistant (on-device LLM + cloud RAG for Pro)
- F13: People Hub
- F15: Memory Conflicts (Gemma 4 conflict detection)
- F16: Weekly Digest + F19: On-Demand Reports
- F18: Photo + Voice Annotation (Gemma 4 multimodal)
- F20: Android Widgets (Quick Capture + Today + Recent Memories)
- F21: Meeting Mode (Gemma 4 E4B, speaker diarization)
- F22: Bulk Import
- Cloud sync + Pro billing

---

## Dependency Graph

```
Phase 0: Technical Spike (mandatory)
├── LiteRT-LM + Gemma 4 E2B load
├── Audio ≤30s (Gemma), Whisper.cpp >30s, function calling
└── Measure RAM, latency, reliability

Phase 1: Foundation
├── Project scaffold + DB + theme + navigation + settings
├── Location service
└── Domain models (Memory, Person, Entity, Meeting, Report)

Phase 2: Capture + Pipeline
├── F01: Voice Capture
├── F02: Text Input
├── F17: Share Intent
├── F23: Processing Notifications
├── F24: Location Tagging
├── AI Pipeline (mock) + JSON schemas
└── Feed UI

Phase 3: Intelligence (Gemma 4)
├── Gemma 4 E2B/E4B integration
├── F03-F04, F07-F09 (all via unified LLM prompt)
├── F14: Smart Reminders
├── F05: Search UI
├── F06: Export
└── Calendar UI

Phase 4: Power
├── F10-F13, F15-F16, F18-F22
├── F20: Android Widgets
├── Meeting Mode
├── Reports
├── Cloud + Pro
└── Polish
```

---

*Phase 0 must pass before feature implementation. After that, each phase is independently shippable. Phase 1+2 = viable beta. Phase 3 = "wow" AI. Phase 4 = complete product.*
