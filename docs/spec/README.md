# Memory AI — Specification Index

> Capture everything. Organize nothing. Find anything.

**Version:** 5.1 (Consistency Pass — all conflicts resolved)
**Date:** 2026-04-25
**Status:** Pre-Implementation — specification complete, awaiting Phase 0 technical spike

---

## Document Map

| # | Document | Purpose | Version |
|---|----------|---------|---------|
| **★** | **[SOURCE-OF-TRUTH.md](./SOURCE-OF-TRUTH.md)** | **CANONICAL status, MVP scope, feature order — wins ALL conflicts** | **v1** |
| **★** | **[AI-CONTRACT.md](./AI-CONTRACT.md)** | **Data contracts: Kotlin ↔ JSON for all 9 AI prompts** | **v1** |
| 1 | [PRODUCT-SPEC.md](./PRODUCT-SPEC.md) | Master feature specification — all **24 features** fully defined | v5.1 |
| 2 | [ARCHITECTURE.md](./ARCHITECTURE.md) | Tech stack, Gemma 4 integration, data flow | v5.1 |
| 3 | [DATABASE.md](./DATABASE.md) | Complete schema — memory titles, daily insights, meeting chunks, reports, AI log | v6 |
| 4 | [AI-PIPELINE.md](./AI-PIPELINE.md) | **THE SUPER AI FILE** — every prompt, every I/O, every scenario | v5.1 |
| 5 | [IMPLEMENTATION-GUIDE.md](./IMPLEMENTATION-GUIDE.md) | Autonomous execution — one prompt = one sub-phase | v5.1 |
| 6 | [PHASES.md](./PHASES.md) | **5 phases** (Phase 0 spike + 4 build phases) with realistic timeline | v5.1 |
| 7 | [PROJECT-STRUCTURE.md](./PROJECT-STRUCTURE.md) | Codebase file/folder layout | v5 |
| 8 | [UX-FLOWS.md](./UX-FLOWS.md) | Screen definitions + new screens (meetings, reports, import, widgets) | v5 |
| 9 | [COST-ANALYSIS.md](./COST-ANALYSIS.md) | Per-feature cost breakdown (24 features @ $0 free tier) | v5 |
| 10 | [PERSONAS.md](./PERSONAS.md) | 5 detailed user personas | v3 |
| 11 | [MARKETING.md](./MARKETING.md) | Go-to-market strategy | v3 |
| 12 | [USE-CASES.md](./USE-CASES.md) | 138 use cases covering ALL 24 features + 6 system use cases | v1.1 |
| 13 | [CLASS-DIAGRAM.md](./CLASS-DIAGRAM.md) | Complete domain model — all classes, enums, repos, use cases, workers | v1.1 |
| **14** | **[TEST-FIXTURES.md](./TEST-FIXTURES.md)** | **60 ground truth examples (EN/PT) with expected AI output** | **v1** |
| **15** | **[OPERATIONAL-FILES.md](./OPERATIONAL-FILES.md)** | **Templates for AGENTS.md + .cursor/rules/ to create before coding** | **v1** |

---

## Visual Design Source

The Stitch wireframes live in [`../design/stitch/`](../design/stitch/).

When UI implementation starts, the Stitch per-screen HTML and PNG exports must
be treated as the **visual source of truth**. The implementation agent should
port the HTML/CSS/PNG design faithfully into native Jetpack Compose components,
not redesign the app or replace it with a generic Material Design interface.

Read [`../design/stitch/CURSOR-VISUAL-HANDOFF.md`](../design/stitch/CURSOR-VISUAL-HANDOFF.md)
before any UI implementation task.

---

## Key Architecture: Gemma 4 E2B/E4B

**ONE model does EVERYTHING:** transcription (audio ≤ 30s), stream splitting, categorization, NER, dates, meaning, actions, meetings, reports, chat — all via structured function calling.

| Model | RAM (Q4) | Download | Best for |
|-------|----------|----------|----------|
| **Gemma 4 E2B** | ~1.5-3 GB | ~2.6 GB | Most phones (6GB+ RAM) |
| **Gemma 4 E4B** | ~5 GB | ~3.2 GB | Flagship phones (8GB+), meetings |

**CRITICAL CONSTRAINT:** Gemma 4 native audio = **30 seconds max per prompt** (25 tokens/sec). Audio > 30s uses **Whisper.cpp** (base Q8_0) for transcription first, then Gemma 4 analyzes the text. **Meeting mode** uses Whisper with a **30s / 5s** sliding window for partials + per–5-min chunk transcription. Most voice captures are < 30s, so the vast majority of inputs use the native single-pass path.

**Function calling** = reliable structured JSON. **Apache 2.0** = free commercial use. **140+ languages** = no language-specific code.

---

## The 24 Features

| ID | Feature | AI Model | Priority |
|----|---------|----------|----------|
| F01 | One-Tap Voice Capture | Gemma 4 (native audio) | P0 |
| F02 | Text Input | — | P0 |
| F03 | Intelligent Stream Splitting | Gemma 4 | P0 |
| F04 | Smart Auto-Categorization | Gemma 4 | P0 |
| F05 | Full-Text Search | SQLite FTS5 | P0 |
| F06 | Export & Backup | — | P0 |
| F07 | Meaning Engine | Gemma 4 | P0 |
| F08 | Time Intelligence & Calendar | Gemma 4 | P0 |
| F09 | Entity Extraction | Gemma 4 | P1 |
| F10 | Semantic Search | EmbeddingGemma | P1 |
| F11 | Memory Chains | EmbeddingGemma + Gemma 4 | P1 |
| F12 | Conversational Assistant | Gemma 4 + Cloud (Pro) | P1 |
| F13 | People Hub | SQL queries | P1 |
| F14 | Smart Reminders | AlarmManager | P0 |
| F15 | Memory Conflicts | Gemma 4 | P2 |
| F16 | Weekly Digest | Gemma 4 | P2 |
| F17 | Share Intent | Android Intent | P1 |
| F18 | Photo + Voice Annotation | Gemma 4 (multimodal) | P2 |
| **F19** | **On-Demand Reports** | **Gemma 4** | **P1** |
| **F20** | **Android Widgets** | **—** | **P1** |
| **F21** | **Meeting Mode** | **Gemma 4 E4B** | **P2** |
| **F22** | **Bulk Import** | **Gemma 4** | **P2** |
| **F23** | **Processing Notifications** | **—** | **P0** |
| **F24** | **Location Tagging** | **GPS + Geocoder** | **P1** |

---

## Core Principles

1. **AI-First:** Gemma 4 on-device handles ALL intelligence. No regex for language tasks.
2. **Quality is the standard:** Deep AI analysis in background. Fast mode optional.
3. **$0 infrastructure:** ALL processing on-device. Cloud only for Pro enhancements.
4. **Privacy by architecture:** Data stays on device. AI runs locally.
5. **One prompt = one sub-phase:** AI builds the app autonomously in small, testable chunks.
6. **Phase 0 required:** Must validate Gemma 4 on Android before building features.
7. **Contract-driven:** AI-CONTRACT.md is the single source of truth for all AI I/O.

## Conflict Resolution

If any document contradicts another: **SOURCE-OF-TRUTH.md > AI-CONTRACT.md > AI-PIPELINE.md > PRODUCT-SPEC.md > all others.**
