# Memory AI — Source of Truth

**Last Updated:** 2026-04-27
**Role:** If any other document contradicts this file, this file wins.

---

## 1. Project Status

| Aspect | Status |
|--------|--------|
| **Current Phase** | Phase 4 — Power Features (in progress) |
| **Specification** | 95%+ complete — 15 documents, 10,000+ lines |
| **Implementation** | ~85% — Phase 0-3 complete, Phase 4 substantially implemented |
| **Phase 0 (Spike)** | COMPLETE — Gemma 4 E2B + Whisper.cpp validated on-device (GPU backend, ~9s load) |
| **Phase 1 (Foundation)** | COMPLETE — Hilt, Room, Compose, Navigation, DataStore, Location, Theme |
| **Phase 2 (Capture + Pipeline)** | COMPLETE — Voice, Text, Share, Notifications, Feed, AI Pipeline |
| **Phase 3 (Intelligence)** | COMPLETE — Gemma 4 integration, Stream Splitting, Calendar, Search, Export |
| **Phase 4 (Power)** | 80% — Meeting, Widgets, Assistant, Photo+OCR, People Hub, Reports, Onboarding, Performance Tiers |
| **MVP Target** | Phase 0 + Phase 1 + Phase 2 + Phase 3 = functional beta (achieved) |

---

## 2. Canonical Feature Map (F01–F24)

This is the ONLY valid mapping. USE-CASES.md, CLASS-DIAGRAM.md, and all other documents must match this exactly.

| ID | Feature Name | Priority | MVP? | Status |
|----|-------------|----------|------|--------|
| F01 | One-Tap Voice Capture | P0 | Yes | 95% — Record, save, Whisper transcription, auto-stop, haptic, cancel, model gate |
| F02 | Text Input | P0 | Yes | 95% — Quick capture, widget trigger, full flow |
| F03 | Intelligent Stream Splitting | P0 | Yes | 90% — 3-tier system: single-pass short/medium, summary-first long with rule-based splitting |
| F04 | Smart Auto-Categorization | P0 | Yes | 95% — Gemma prompt + keyword fallback + 65+ category aliases + partial JSON extraction |
| F05 | Full-Text Search | P0 | Yes | 90% — FTS5 primary with LIKE fallback, category filter |
| F06 | Export & Backup | P0 | Yes | 95% — JSON/MD/CSV export + daily auto-backup (AutoBackupWorker + BackupScheduler) |
| F07 | Meaning Engine | P0 | Yes | 90% — Gemma extracts intent, actions, urgency, sentiment, follow-ups |
| F08 | Time Intelligence & Calendar | P0 | Yes | 95% — Calendar with dots (fixed race condition), events, date extraction |
| F09 | Entity Extraction | P1 | Yes | 90% — People, places, amounts, products, organizations extracted via Gemma |
| F10 | Semantic Search | P1 | Post-MVP | 30% — Embedding field exists, no vector index yet |
| F11 | Memory Chains | P1 | Post-MVP | 80% — Chain detection, related display, follows_up, conflicts, supersedes |
| F12 | Conversational Assistant | P1 | Post-MVP | 85% — RAG with FTS + recent memories, Gemma inference |
| F13 | People Hub | P1 | Post-MVP | 80% — List + detail + person links from analysis |
| F14 | Smart Reminders | P0 | Yes | 80% — WorkManager check, notification, extracted dates |
| F15 | Memory Conflicts | P2 | Post-MVP | 60% — Superseded detection + marking in ChainDetectionWorker |
| F16 | Weekly Intelligence Digest | P2 | Post-MVP | 70% — DigestGeneratorWorker + DigestScreen + Gemma summary |
| F17 | Share Intent | P1 | Yes | 90% — Text, image, audio share via ShareReceiverActivity |
| F18 | Photo + Voice Annotation | P2 | Post-MVP | 80% — Photo capture, OCR, annotation sheet, photo in detail view |
| F19 | On-Demand Reports | P1 | Post-MVP | 70% — Daily/weekly/monthly generation with Gemma |
| F20 | Android Widgets | P1 | Post-MVP | 65% — Quick capture widget. Missing: Today/Recent widgets |
| F21 | Meeting Mode | P2 | Post-MVP | 75% — 30s chunk recording, Whisper per chunk, combined transcript |
| F22 | Bulk Import | P2 | Post-MVP | 70% — Regex split + AI analysis per chunk |
| F23 | Processing Notifications | P0 | Yes | 95% — Channels for analysis, reminders, processing, download |
| F24 | Location Tagging | P1 | Yes | 85% — FusedLocation + geocoding |

**MVP = Phase 0 + 1 + 2 + 3** — 14 features that make the app genuinely useful.
**Post-MVP = Phase 4** — 10 power features that make the app exceptional.

---

## 3. Known Technical Constraints

| Constraint | Impact | Documented In |
|-----------|--------|---------------|
| Gemma 4 audio input: **30 seconds max** per prompt | Voice captures > 30s must use **Whisper.cpp** (transcribe to text), then pass text to Gemma 4 | AI-PIPELINE.md §1, ARCHITECTURE.md §2.2 |
| **Whisper.cpp** base **Q8_0**: **~78 MB** download, **~190 MB** RAM at inference | Must download **alongside** Gemma 4; **sequential** inference with Gemma (not concurrent) | AI-PIPELINE.md, ARCHITECTURE.md |
| Gemma 4 E2B + Whisper + typical bundle: **~2.7 GB** total (order-of-magnitude; optional E4B/embeddings add more) | First-launch requires WiFi download; app works in basic mode until ready | AI-PIPELINE.md §6.3, UX-FLOWS.md §5.4 |
| Gemma 4 RAM: **~1.5-3GB** during inference | Phones with < 4GB RAM cannot run Gemma 4; fallback to cloud or basic mode | ARCHITECTURE.md §2.2 |
| On-device LiteRT-LM context: **32K tokens** (on-device), not 128K | Long context only available via cloud API | AI-CONTRACT.md |
| Audio token cost: **25 tokens per second** | 30s audio = 750 tokens of the 32K context budget | AI-PIPELINE.md §1 |

---

## 4. Document Hierarchy (Conflict Resolution)

When documents disagree:

1. **SOURCE-OF-TRUTH.md** (this file) — feature mapping, status, constraints
2. **AI-CONTRACT.md** — data contracts (Kotlin ↔ JSON schemas)
3. **AI-PIPELINE.md** — AI prompts and processing flows
4. **PRODUCT-SPEC.md** — feature behavior and acceptance criteria
5. **DATABASE.md** — schema definitions
6. **CLASS-DIAGRAM.md** — code structure
7. All other docs

---

## 5. Implementation Approach

| Decision | Choice | Rationale |
|----------|--------|-----------|
| AI-assisted development | Cursor + Opus 4.6 Max | User's preferred tool |
| Phase execution | One prompt per sub-phase | Phases are broken into smaller units |
| Error handling | AI fixes own errors within a phase | Minimize human intervention |
| Testing | AI writes tests alongside features | Every feature has unit + integration tests |
| Phase 0 required | Yes, mandatory before any feature work | Validates Gemma 4 + Whisper.cpp on Android |

---

## 6. Realistic Timeline

| Phase | Scope | Estimated Duration |
|-------|-------|-------------------|
| **Phase 0** | Gemma 4 + **Whisper.cpp** spike: load models, test audio ≤30s, test Whisper on >30s and 5-min chunk, test text analysis, function calling, measure latency/RAM | **1-2 weeks** |
| **Phase 1** | Foundation: project scaffold, DB, theme, navigation, settings | **1-2 weeks** |
| **Phase 2** | Capture + AI Pipeline: F01, F02, F23, F24, F17 (share intent), mock AI, Feed | **2-3 weeks** |
| **Phase 3** | Intelligence: Gemma 4 integration, F03-F09, F14, F05, F06, Calendar | **3-5 weeks** |
| **Phase 4** | Power features: F10-F22, Cloud, Pro | **4-8 weeks** |
| **Total** | | **11-20 weeks** |

**Note:** These are realistic estimates for AI-assisted development with significant human review. The original 10-16 day estimate assumed near-zero errors, which is unrealistic for a project with on-device ML integration.
