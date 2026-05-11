# Memory AI — Operational File Templates

**Version:** 1.0  
**Purpose:** These files and snippets must be created in the Android project **root** (and `.cursor/`) before any phase implementation begins. They align autonomous agents, IDE rules, and the Memory AI spec stack.

**Copy order:** (1) `AGENTS.md` → (2) `.cursor/rules/*.mdc` → (3) verify paths match `docs/spec/` in the repo you clone or mirror.

---

## 1. `AGENTS.md` (Project Root)

Place this file at: `{android-project}/AGENTS.md`

```markdown
# Memory AI — Agent Instructions

You are building a **voice-first personal memory app** for Android: capture via microphone or keyboard, on-device understanding with **Gemma 4 (E2B)**, durable storage in **Room (15 tables)**, and a **Jetpack Compose** UI. Product scope is **F01–F24** in `docs/spec/PRODUCT-SPEC.md`.

---

## CRITICAL: Autonomous Execution

When you are given a **phase** (or a concrete implementation task) to run:

1. **Read** all spec documents listed in [Document References](#document-references) that apply to that phase—especially `SOURCE-OF-TRUTH.md` and `PHASES.md` for scope boundaries.
2. **Plan** the full slice: modules touched, new types, tests, and migrations.
3. **Create** every file the phase requires (no partial drops).
4. **Write** unit tests, integration tests, and fakes as specified in the phase and in this file.
5. **Run** `./gradlew` builds and tests; fix failures without asking the user to diagnose compiler errors.
6. **Loop** until the phase’s exit criteria are met (build green, tests passing, no known spec violations).
7. **Do not** block on clarifying questions when the spec or architecture already implies a choice—make the best decision, note it in code comments or a short `DECISIONS.md` entry if non-obvious.
8. **If** something is truly unspecified, prefer the smallest change that matches `ARCHITECTURE.md` and `AI-CONTRACT.md`, and document the assumption in the PR or commit message.

The human’s goal: **one instruction → one shippable increment**. You are responsible for the full path to green.

---

## Architecture (Non-Negotiable Summary)

| Layer | Technology |
|-------|------------|
| UI | Jetpack Compose, Stitch design system, Navigation Compose |
| State | ViewModels, `StateFlow` / `UiState` sealed classes |
| DI | Hilt |
| Data | Room, DAOs only for DB access, explicit migrations (no `fallbackToDestructiveMigration` in release) |
| Background | `WorkManager` for AI work, large I/O, and sync |
| On-device LLM | **Gemma 4** via **LiteRT-LM**; structured output via **function calling** matching `AI-CONTRACT.md` |
| Audio | Capture pipeline respects **~30s maximum practical utterance** for standard memory capture (meeting mode may use chunked STT; see `AI-PIPELINE.md` and `PRODUCT-SPEC.md`) |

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

If `SOURCE-OF-TRUTH.md` and another doc disagree, **stop** and follow `SOURCE-OF-TRUTH.md` first, then file an update task for the stale doc.

---

## Never Break

- **Migrations:** Every Room version bump has a `Migration` or is covered by a documented dev-only path—never destroy user data in release.
- **Main thread:** No model load, no heavy Room on main, no blocking I/O in Composables.
- **Secrets:** No API keys or tokens in `SharedPreferences` without encryption; prefer Android Keystore / `EncryptedSharedPreferences` where required.
- **30s audio constraint:** Do not design single-shot capture UX that requires users to speak for minutes; chunk or use meeting mode per spec. Validate duration in capture layer.
- **Contract fidelity:** `analyze_memory` (and other functions) must validate against the JSON schema in `AI-CONTRACT.md` before persisting. Repair invalid JSON in a **deterministic** code path, not with ad-hoc string hacks.
- **Tests:** Fakes for every repository port used in ViewModels; DAO tests for complex queries; pipeline tests use fixtures from `TEST-FIXTURES.md` where applicable.

## Always Do

- Use `stringResource` / `pluralStringResource` for user-visible strings; keep keys stable for localization.
- Inject dispatchers via Hilt for testability (`AppDispatchers` pattern).
- Log structured errors in workers (no PII in release logs by default).
- When adding a new use case, cross-check `USE-CASES.md` and `CLASS-DIAGRAM.md` for consistency.

## Testing Expectations

- ViewModels: JUnit5 + `Turbine` for `StateFlow` where appropriate.
- Room: in-memory or test DB for DAO integration tests.
- JSON mappers: round-trip tests against `AI-CONTRACT.md` sample payloads and `TEST-FIXTURES.md` golden outputs.
- **Fakes, not mocks**, for domain repositories when testing UI and use cases (unless a trivial one-off is justified in code review).

## Git & Hygiene

- Commits: one logical change per commit when possible; message describes **why**, not only file names.
- No generated build outputs committed; no `.idea` user-specific files if the team standard excludes them.
```

---

## 2. `.cursor/rules/memory-ai-project.mdc`

Create at: `{android-project}/.cursor/rules/memory-ai-project.mdc`  
**Recommended frontmatter (always apply):**

```yaml
---
description: Memory AI Android project — architecture, spec precedence, and global constraints
globs: "**/*.{kt,kts,xml,md}"
alwaysApply: true
---
```

**File body:**

```markdown
# Memory AI — Project Rules (ALWAYS FOLLOW)

## What This Is
Voice-first personal memory: **Kotlin** + **Jetpack Compose** + **Room** + **Hilt** + **WorkManager**, with **Gemma 4** on-device for all language understanding. Feature scope: **F01–F24** in `docs/spec/PRODUCT-SPEC.md`.

## Spec Precedence
1. `docs/spec/SOURCE-OF-TRUTH.md`
2. `docs/spec/AI-CONTRACT.md` (data shapes)
3. `docs/spec/PHASES.md` (what to build when)
4. Other `docs/spec/*` as referenced by the phase

## Module Layout
- `app/` — Application, navigation shell, Hilt.
- `core/model/` — domain types, enums, value objects.
- `core/database/` — Room, entities, DAOs, mappers, migrations.
- `core/ai/` — Gemma 4 runtime, function-calling adapters, JSON repair (see `AI-PIPELINE.md`).
- `features/*` — feature modules; depend inward only; no cycles.

## Autonomous Build Discipline
When implementing a task: read specs → implement full vertical slice (domain + data + tests) as the phase requires → run `./gradlew test` and fix failures before finishing.

## AI & Data Rules
- On-device **Gemma 4**; **no** regex for categorization, NER, intent, or date parsing in user text.
- **30s** practical cap for standard voice capture; meeting flows follow chunked design in `AI-PIPELINE.md`.
- Persist only after **schema-valid** `analyze_memory` (and related) output per `AI-CONTRACT.md`.

## Kotlin & Coroutines
- Kotlin **2.0+**, explicit nullability, prefer `sealed` hierarchies for UI and results.
- **No** `GlobalScope` or `runBlocking` on the main thread.
- Coroutines: inject `AppDispatchers` (or equivalent) for testability.

## Android Quality
- minSdk / targetSdk per `PHASES.md` / `IMPLEMENTATION-GUIDE.md` (min **26** unless spec updates).
- Permissions requested at the point of use; rationale strings for user-facing dialogs.
- ProGuard: keep rules for **LiteRT** / JNI / Gemma as required by the stack.

## NEVER
- `fallbackToDestructiveMigration` in **release** builds.
- Load ML **interpreters** or big assets on the **main** thread.
- Store secrets in plain `SharedPreferences`.
- Skip tests for new ViewModels, use cases, or DAOs introduced in a phase.
- Leave `TODO` without a linked issue ID or a completed implementation in the same PR (choose one team policy; default: **no** bare TODOs in `main`).

## ALWAYS
- Close or release model resources in `finally` (or `use` blocks).
- Map JSON **snake_case** to Kotlin **camelCase** in a single, tested module.
- Add Room **Migration** for every `version` bump that changes schema.
- After substantive edits, run the **build** and relevant **tests**.

## Key Spec Pointers
- `docs/spec/TEST-FIXTURES.md` — golden outputs for the AI pipeline.
- `docs/spec/DATABASE.md` — 15 tables; FTS5 and triggers.
- `docs/spec/USE-CASES.md` — 138 flows.
```

---

## 3. `.cursor/rules/compose-patterns.mdc`

Create at: `{android-project}/.cursor/rules/compose-patterns.mdc`  
**Recommended frontmatter:**

```yaml
---
description: Memory AI — Jetpack Compose UI patterns and state conventions
globs: "**/ui/**/*.kt,**/presentation/**/*.kt,**/*Screen*.kt,**/*ViewModel*.kt"
alwaysApply: false
---
```

**File body:**

```markdown
# Memory AI — Compose Patterns

## State Contract
- Every screen has a `UiState` (sealed or data class) exposed as `StateFlow` / `State` from a **single** `ViewModel`.
- One-time events: `Channel` + `LaunchedEffect` or `SharedFlow` with `event` / `sideEffect` naming—**never** encode navigation as persistent `UiState` fields that survive rotation incorrectly.

## Composition
- **Stateless** composables: pass data and lambdas; keep files under **~200** lines when possible; split into `*Content` and `*Screen`.
- Theming: follow **Stitch design system** (`docs/design/stitch/DESIGN-EXTRACTION.md`); read category colors and urgency from `UX-FLOWS.md` + `PRODUCT-SPEC.md` (F04).
- Elevation: avoid stacked shadows that fight **Memory Card** spec; one surface level for cards.

## Performance
- Avoid `listState.scrollToItem` in tight loops; prefer keys and stable IDs from domain models.
- Images: `Coil` (or the stack chosen in `ARCHITECTURE.md`) with size constraints; do not load full-resolution mic thumbnails into lists.
- Heavy lists: `LazyColumn` with `key` and `contentType`; avoid `Modifier.weight` misuse in scrollables.

## Accessibility
- **Touch targets** ≥ 48dp for primary actions; content descriptions for icon-only.
- `remember` a11y services state only when it changes behavior, not to hide content from TalkBack.

## Previews
- Use `@Preview` for light and dark, and a **small** and **font-scaled** variant for critical components (`MemoryCard`, `CategoryBadge`).

## What Not to Do
- **No** business logic in composables (only mapping display models).
- **No** `runBlocking` or direct DAO calls from Composables.
- **No** hardcoded user strings—`stringResource` / `plurals` only for visible copy.
```

---

## 4. `.cursor/rules/room-patterns.mdc`

Create at: `{android-project}/.cursor/rules/room-patterns.mdc`  
**Recommended frontmatter:**

```yaml
---
description: Memory AI — Room, SQL, and migration rules
globs: "**/database/**/*.kt,**/*Dao*.kt,**/*Entity*.kt,**/*Database*.kt"
alwaysApply: false
---
```

**File body:**

```markdown
# Memory AI — Room & Database Patterns

## Authority
- **Schema of record:** `docs/spec/DATABASE.md` (15 tables, FTS5, keys).
- Every column name change must be reflected in mappers, `CLASS-DIAGRAM.md` cross-refs, and **Migration** steps.

## Entities
- Use `@Entity`, `@PrimaryKey`, `@ColumnInfo` with **explicit** names for everything that appears in raw SQL or migrations.
- **Foreign keys** where `DATABASE.md` defines relationships; `onDelete` / `onUpdate` as specified—do not invent cascade that could wipe user memories without product sign-off.
- **Indices** for every query path listed in the spec (e.g. `memory_id`, `captured_at`, `category`).

## DAOs
- **Suspend** functions for one-shot queries; `Flow` for observable data.
- Expose only the projections screens need; avoid `SELECT *` in hot paths if heavy BLOBs exist.
- Type converters: **centralized** in `AppDatabase` `@TypeConverters` (enums, lists, instant wrappers).

## Migrations
- For each version bump, add `Migration(n, n+1) {` with explicit `ALTER` / rebuild steps; test migrations on a **copy** of an in-memory database filled with sample rows.
- **Never** ship destructive migration in **release**; `fallbackToDestructiveMigration` is **debug-only** if used at all.

## FTS5
- Follow `DATABASE.md` for virtual table and sync triggers; after inserts/updates, ensure FTS is consistent (or use `@Transaction` where bulk ops require it).

## Testing
- `androidTest` or JVM with Room **in-memory** for DAOs; use representative data (including Unicode and long bodies) to catch collation issues.

## What Not to Do
- **No** raw `SQLiteDatabase` in feature code; only through Room or a thin test helper.
- **No** ad-hoc string concatenation for user-provided text in raw queries—**always** bind args.
```

---

## 5. `.cursor/rules/ml-patterns.mdc`

Create at: `{android-project}/.cursor/rules/ml-patterns.mdc`  
**Recommended frontmatter:**

```yaml
---
description: Memory AI — on-device LLM, audio capture limits, and inference safety
globs: "**/ai/**/*.kt,**/ml/**/*.kt,**/*Gemma*.kt,**/*Llm*.kt,**/*Interpreter*.kt,**/work/**/*.kt"
alwaysApply: false
---
```

**File body:**

```markdown
# Memory AI — ML & On-Device AI Patterns

## Stack
- **Gemma 4 (E2B)** via **LiteRT-LM** (or the exact artifact pinned in `ARCHITECTURE.md` / `gradle` catalog). All structured outputs use **function calling** with schemas in `docs/spec/AI-CONTRACT.md` and `AI-PIPELINE.md`.
- **Whisper.cpp** (base **Q8_0**, JNI) for **>30s** and **meeting** transcription; **~78MB** on disk, **~190MB** RAM during STT; **not** concurrent with Gemma in the same process—**serialize** jobs.

## Threading
- **Never** run `Interpreter` / session inference on the **main** thread.
- Use **WorkManager** or a dedicated `CoroutineScope` with `Default` / custom pool for CPU-bound work; `withContext` into inference boundaries.

## Audio & Chunks
- **Standard capture:** design UX and buffer limits for **~30 seconds** max per “single shot” memory utterance. Enforce in the recorder: stop, warn, or auto-finalize as defined in `PRODUCT-SPEC` / `F01`.
- **Long audio (>30s, up to 10 min):** **Whisper.cpp** batch STT → pass **text** to Gemma. No raw long audio to Gemma 4.
- **Long meetings:** **Whisper.cpp** in **5-min chunks** + **sliding window** (30s / 5s) for live partials; `analyze_meeting` per `AI-CONTRACT.md`—chunks are text-first for long sessions.

## JSON & Contracts
- Validate LLM output with a **strict** parse → map to domain; if invalid, run the **documented** repair path (e.g. bracket balance, schema key checks)—**not** open-ended regex “fix everything.”
- Golden tests: compare normalized outputs to `docs/spec/TEST-FIXTURES.md` with tolerances (e.g. `category_confidence` within δ) as the test suite defines.

## Memory & Battery
- Load model **once** per process / worker run where possible; release in `finally`.
- Batch embeddings if the spec adds batch APIs; avoid N× load for N short strings on cold start.

## Privacy
- **No** logging of full memory text in **release**; debug logs guard with `BuildConfig.DEBUG`.
- Optional cloud features (if any future phase) are **opt-in** and not assumed here.

## What Not to Do
- **No** sending raw audio to a cloud LLM for core Memory AI V1 (unless an explicit, separate feature flag and spec exist).
- **No** silent truncation of user audio without UI feedback.
- **No** heuristics that duplicate language understanding the model is responsible for (see project rule: no regex for NLP).

## Failure
- If inference fails: persist raw capture, mark `ProcessingStatus` failed, and surface a **non-destructive** retry in UI (`USE-CASES.md` / error flows).
```

---

## Checklist Before Phase 0 / Phase 1

- [ ] `AGENTS.md` in repo root, paths match the Android tree.
- [ ] All **five** files above present under `.cursor/rules/` (adjust `globs` if your source layout differs, but keep intent).
- [ ] `docs/spec/` in the same repo (or submodule) and **in sync** with the commit referenced by `PHASES.md` / `SOURCE-OF-TRUTH.md`.
- [ ] `TEST-FIXTURES.md` available for pipeline regression tests in CI.
- [ ] Version catalog and min/target SDK match `IMPLEMENTATION-GUIDE.md` / `PHASES.md` for the active branch.

**End of operational templates.**
