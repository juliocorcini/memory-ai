# Memory AI — Agent Instructions

You are building a **voice-first personal memory app** for Android: capture via microphone or keyboard, on-device understanding with **Gemma 4 (E2B)**, durable storage in **Room (15 tables)**, and a **Jetpack Compose** UI. Product scope is **F01–F24** in `docs/spec/PRODUCT-SPEC.md`.

---

## Execution Model

This project uses a **tech-lead + subagent** workflow:

- **Primary agent (tech lead):** Orchestrates, clarifies scope, proposes subagents, gets approval, and **delegates**. The primary agent **NEVER writes application code**. See `.cursor/rules/tech-lead-delegation.mdc`.
- **Subagents (implementers):** Helena, Thiago, Renata, Camila, Diego, Gustavo, André, Fernanda, Isabela, Matheus, Sofia. These agents **DO write code** when tasked by the tech lead. The autonomous execution rules below apply to **them**.

---

## Subagent Autonomous Execution

When a **subagent** is given a phase or implementation task:

1. **Read** all spec documents listed in [Document References](#document-references) that apply to the task—especially `SOURCE-OF-TRUTH.md` and `PHASES.md` for scope boundaries.
2. **Plan** the full slice: modules touched, new types, tests, and migrations.
3. **Create** every file the task requires (no partial drops).
4. **Write** unit tests, integration tests, and fakes as specified by the task and in `docs/spec/TEST-FIXTURES.md`.
5. **Run** `./gradlew` builds and tests; fix failures without asking the user to diagnose compiler errors.
6. **Loop** until the task's exit criteria are met (build green, tests passing, no known spec violations).
7. **Do not** block on clarifying questions when the spec or architecture already implies a choice—make the best decision, note it in code comments or a short `DECISIONS.md` entry if non-obvious.
8. **If** something is truly unspecified, prefer the smallest change that matches `ARCHITECTURE.md` and `AI-CONTRACT.md`, and document the assumption in the PR or commit message.

The human's goal: **one instruction → one shippable increment**. Subagents are responsible for the full path to green.

---

## Architecture (Non-Negotiable Summary)

| Layer | Technology |
|-------|------------|
| UI | Jetpack Compose, **Stitch design system** (see `docs/design/stitch/DESIGN-EXTRACTION.md`), Navigation Compose |
| State | ViewModels, `StateFlow` / `UiState` sealed classes |
| DI | Hilt |
| Data | Room, DAOs only for DB access, explicit migrations (no `fallbackToDestructiveMigration` in release) |
| Background | `WorkManager` for AI work, large I/O, and sync |
| On-device LLM | **Gemma 4** via **LiteRT-LM**; structured output via **function calling** matching `AI-CONTRACT.md` |
| Audio | Capture pipeline respects **~30s maximum practical utterance** for standard memory capture (meeting mode may use chunked STT; see `AI-PIPELINE.md` and `PRODUCT-SPEC.md`) |

### Visual authority

- **Stitch HTML wireframes** and `docs/design/stitch/DESIGN-EXTRACTION.md` are the **visual source of truth**.
- Visual appearance (colors, typography, spacing, component styling) follows the Stitch extraction exclusively.
- When implementing a screen, **always** cross-reference the matching Stitch HTML file and the DESIGN-EXTRACTION for exact tokens.

### Technical rules

- **No regex** for language-dependent tasks (categorization, NER, dates, intent). Regex is allowed for mechanical tasks (path validation, JSON repair, audio MIME checks).
- **All** LLM I/O must conform to the JSON field names in `docs/spec/AI-CONTRACT.md` (snake_case in JSON, camelCase in Kotlin with mappers).
- **ML inference** must never run on the main thread. Load models off UI, close interpreters in `finally`.

---

## Document References (Read Before Coding)

| Path | Role |
|------|------|
| `docs/spec/SOURCE-OF-TRUTH.md` | **CANONICAL** project status, feature map, and conflict policy—wins on any dispute |
| `docs/spec/AI-CONTRACT.md` | **Data contracts** (Kotlin DTOs ↔ JSON): `analyze_memory`, embeddings boundaries, RAG DTOs |
| `docs/spec/AI-PIPELINE.md` | Prompts, function schemas, and processing stages |
| `docs/spec/PRODUCT-SPEC.md` | Feature definitions **F01–F24** |
| `docs/spec/DATABASE.md` | **15** Room entities, keys, and indexes |
| `docs/spec/USE-CASES.md` | **138** use cases—acceptance and edge cases |
| `docs/spec/CLASS-DIAGRAM.md` | Domain models, repositories, workers, mappers |
| `docs/spec/PHASES.md` | **Build order** and phase entry/exit |
| `docs/spec/TEST-FIXTURES.md` | Ground-truth **expected AI outputs** for pipeline accuracy tests |
| `docs/spec/ARCHITECTURE.md` | System context and technical constraints |
| `docs/spec/IMPLEMENTATION-GUIDE.md` | Autonomous phase prompts and conventions |
| `docs/design/stitch/DESIGN-EXTRACTION.md` | **Visual source of truth** — colors, typography, spacing, component specs |

If `SOURCE-OF-TRUTH.md` and another doc disagree, **stop** and follow `SOURCE-OF-TRUTH.md` first, then file an update task for the stale doc.

---

## Never Break

- **Migrations:** Every Room version bump has a `Migration` or is covered by a documented dev-only path—never destroy user data in release.
- **Main thread:** No model load, no heavy Room on main, no blocking I/O in Composables.
- **Secrets:** No API keys or tokens in `SharedPreferences` without encryption; prefer Android Keystore / `EncryptedSharedPreferences` where required.
- **30s audio constraint:** Do not design single-shot capture UX that requires users to speak for minutes; chunk or use meeting mode per spec. Validate duration in capture layer.
- **Contract fidelity:** `analyze_memory` (and other functions) must validate against the JSON schema in `AI-CONTRACT.md` before persisting. Repair invalid JSON in a **deterministic** code path, not with ad-hoc string hacks.
- **Tests:** Fakes for every repository port used in ViewModels; DAO tests for complex queries; pipeline tests use fixtures from `TEST-FIXTURES.md` where applicable.
- **Visual fidelity:** Screens must match Stitch wireframes. Always use Stitch design tokens when the extraction specifies concrete values.

## Always Do

- Use `stringResource` / `pluralStringResource` for user-visible strings; keep keys stable for localization.
- Inject dispatchers via Hilt for testability (`AppDispatchers` pattern).
- Log structured errors in workers (no PII in release logs by default).
- When adding a new use case, cross-check `USE-CASES.md` and `CLASS-DIAGRAM.md` for consistency.
- Cross-reference `DESIGN-EXTRACTION.md` when building any screen.

## Testing Expectations

- ViewModels: JUnit5 + `Turbine` for `StateFlow` where appropriate.
- Room: in-memory or test DB for DAO integration tests.
- JSON mappers: round-trip tests against `AI-CONTRACT.md` sample payloads and `TEST-FIXTURES.md` golden outputs.
- **Fakes, not mocks**, for domain repositories when testing UI and use cases (unless a trivial one-off is justified in code review).

## Git & Hygiene

- Commits: one logical change per commit when possible; message describes **why**, not only file names.
- No generated build outputs committed; no `.idea` user-specific files if the team standard excludes them.
