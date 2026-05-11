# Changelog

All notable changes to this project will be documented in this file.

## [0.1.0] - 2026-04-26

### Added
- Minimal Android Kotlin/Compose project scaffold (AGP 8.10, Kotlin 2.1.20, compileSdk 36, minSdk 26)
- Gradle version catalog (`libs.versions.toml`) with Compose BOM 2025.04.01
- `MainActivity` with Compose scaffold and Stitch-based theme
- `local.properties` pointing to Android SDK
- `AGENTS.md` with clear execution model: tech lead delegates, subagents implement
- All 15+ spec documents under `docs/spec/`
- Stitch design system: 23 HTML wireframes + 23 PNGs + `DESIGN-EXTRACTION.md`
- Tech-lead + 11 subagent workflow adapted for Android/Kotlin
- Cursor rules: `memory-ai-project.mdc`, `compose-patterns.mdc`, `room-patterns.mdc`, `ml-patterns.mdc`, `project-structure.mdc`, `database-architecture-guidelines.mdc`

### Changed (Sanitation)
- All 11 subagent profiles written for Android/Kotlin: Helena (backend), Thiago (UI), Renata (database), Sofia (planner), Diego (test executor), Camila (test creator), André (OOP), Fernanda (security), Gustavo (debug), Isabela (molecular diagrams), Matheus (class diagrams)
- `techlead.md` updated: Renata is Room/SQLite specialist, test workflow uses Gradle
- `tech-lead-delegation.mdc` updated: protected paths are `app/src/**`, `core/`, `features/`
- `AGENTS.md` clarified: "Autonomous Execution" applies to **subagents**, not the primary agent
- Stitch established as **sole visual authority** across all operational docs
- All "Material 3" references removed from documentation (kept only as Gradle library dependency)
- F17 (Share Intent, MVP) moved from Phase 4 to Phase 2 per SOURCE-OF-TRUTH.md
- F20 (Widgets, Post-MVP) moved from Phase 2 to Phase 4 per SOURCE-OF-TRUTH.md
- Worker pipeline unified: `UnifiedAnalysisWorker` is the chain start, matching ARCHITECTURE.md §4.2
- GoBrunch-specific rules disabled (`stored-procedure-baseline.mdc`, `submodules-gobrunch-modules-preferred-target.mdc`)
- GoBrunch-specific skills marked inactive (`developer-deployment`, `webflow-automation`)
- `.gitignore` and `.cursorignore` updated for Android/Kotlin artifacts
