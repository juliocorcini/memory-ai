# Memory AI

> Voice-first personal memory assistant for Android, built around private capture, on-device understanding, and a durable local knowledge base.

![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-UI-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Room](https://img.shields.io/badge/Room-Database-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Hilt](https://img.shields.io/badge/Hilt-DI-34A853?style=for-the-badge&logo=android&logoColor=white)
![WorkManager](https://img.shields.io/badge/WorkManager-Background-00A67E?style=for-the-badge)
![On-device AI](https://img.shields.io/badge/Gemma%204-On--device%20AI-111827?style=for-the-badge)

Memory AI is an Android app for capturing the small, important things people usually lose: reminders, decisions, ideas, meeting notes, people, places, tasks, and context. The core interaction is fast voice capture, followed by structured AI analysis and local-first storage.

The product scope is documented as features **F01-F24** in [docs/spec/PRODUCT-SPEC.md](docs/spec/PRODUCT-SPEC.md). The current source of truth is [docs/spec/SOURCE-OF-TRUTH.md](docs/spec/SOURCE-OF-TRUTH.md).

## Product Preview

| Main feed | Voice capture | Assistant |
| --- | --- | --- |
| ![Main feed](docs/design/stitch/png/02-main-feed.png) | ![Voice capture](docs/design/stitch/png/03-voice-capture.png) | ![Assistant](docs/design/stitch/png/09-assistant.png) |

| Calendar | People hub | Reports |
| --- | --- | --- |
| ![Calendar](docs/design/stitch/png/10-calendar.png) | ![People hub](docs/design/stitch/png/12-people-hub.png) | ![Reports](docs/design/stitch/png/15-reports.png) |

## What It Does

- Captures memories through microphone, keyboard, Android share sheet, widgets, and assist entry points.
- Transcribes voice notes with the local audio pipeline, respecting the practical 30 second capture constraint.
- Analyzes notes into structured memory data: title, category, intent, urgency, sentiment, actions, entities, dates, and follow-up suggestions.
- Stores durable personal knowledge in Room with explicit schemas and migrations.
- Surfaces the memory graph through feed, search, calendar, reminders, people hub, assistant, reports, and weekly digest experiences.
- Supports local-first AI with Gemma 4 and a cloud routing layer for optional provider fallback.

## Architecture

```mermaid
flowchart LR
    Capture["Capture surfaces<br/>Voice, text, share, widgets"] --> Pipeline["AI pipeline<br/>Transcribe, repair, analyze"]
    Pipeline --> Contract["AI contract<br/>Validated JSON schemas"]
    Contract --> Domain["Domain layer<br/>Repositories and use cases"]
    Domain --> Room["Room database<br/>15-table local memory store"]
    Domain --> Workers["WorkManager<br/>Analysis, reminders, backup, digests"]
    Room --> UI["Jetpack Compose UI<br/>Stitch design system"]
    Workers --> UI
    Domain --> Backend["Optional backend<br/>Cloud AI router"]
```

## Technical Highlights

- **Local-first Android:** Kotlin, Jetpack Compose, Navigation Compose, ViewModels, StateFlow, Room, Hilt, WorkManager, DataStore.
- **AI contract fidelity:** all LLM output maps through the schemas in [docs/spec/AI-CONTRACT.md](docs/spec/AI-CONTRACT.md) before persistence.
- **On-device understanding:** Gemma 4 via LiteRT-LM, with model loading and inference kept off the main thread.
- **Audio pipeline:** standard memory capture is optimized for short utterances; meeting mode uses chunked transcription.
- **Durable data model:** 15 Room entities, exported schemas, indexed queries, and explicit migration rules.
- **Visual source of truth:** UI follows Stitch wireframes and tokens from [docs/design/stitch/DESIGN-EXTRACTION.md](docs/design/stitch/DESIGN-EXTRACTION.md).
- **Background resilience:** WorkManager handles AI work, reminders, chain detection, backup, model downloads, and digest generation.

## Project Status

According to [SOURCE-OF-TRUTH.md](docs/spec/SOURCE-OF-TRUTH.md), the MVP feature set is substantially implemented:

| Phase | Status |
| --- | --- |
| Phase 0 - ML spike | Complete |
| Phase 1 - Foundation | Complete |
| Phase 2 - Capture + pipeline | Complete |
| Phase 3 - Intelligence | Complete |
| Phase 4 - Power features | In progress |

The app is built as a serious technical prototype/beta candidate, not a small demo. The repository includes the product spec, AI contract, database spec, use cases, fixtures, design extraction, and implementation reports.

## Repository Map

| Path | Purpose |
| --- | --- |
| [app/](app/) | Android application source, Compose UI, Room database, workers, AI pipeline, tests |
| [memoryai-backend/](memoryai-backend/) | Optional TypeScript backend for cloud AI routing and transcription endpoints |
| [docs/spec/](docs/spec/) | Product, architecture, AI contract, database, use cases, phases, fixtures |
| [docs/design/stitch/](docs/design/stitch/) | Stitch HTML wireframes, screenshots, extracted visual design tokens |
| [.cursor/agents/](.cursor/agents/) | Cursor subagent profiles used by the project workflow |
| [.cursor/rules/](.cursor/rules/) | Persistent engineering, architecture, Compose, Room, ML, and testing rules |
| [AGENTS.md](AGENTS.md) | Root-level instructions for autonomous implementation agents |

## Build Locally

Prerequisites:

- Android Studio with a recent Android SDK.
- JDK 17 or Android Studio's bundled JBR.
- Node.js 20+ only if you want to run the optional backend.

Android debug build on Windows:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
.\gradlew.bat assembleDebug
```

Backend setup:

```bash
cd memoryai-backend
npm install
cp .env.example .env.local
```

Set provider keys in your local environment or hosting dashboard. Do not commit real secrets.

## Security And Privacy

Memory AI is designed around private personal data, so the repository intentionally avoids committing:

- API keys, cloud tokens, provider credentials, keystores, or signing material.
- Android `local.properties`, generated build outputs, model binaries, APK/AAB artifacts, logs, crash dumps, or local IDE state.
- Real user memory data or production analytics exports.

See [SECURITY.md](SECURITY.md) for reporting guidance and the publication checklist used for this repository.

## Development Workflow

This project uses a tech-lead plus subagent workflow:

- The primary agent scopes work, chooses the right specialist, and delegates implementation.
- Subagents own implementation slices end to end: planning, code, tests, migrations, build, and fixes.
- Specs in [docs/spec/](docs/spec/) are the authority; if docs conflict, [SOURCE-OF-TRUTH.md](docs/spec/SOURCE-OF-TRUTH.md) wins.

## License

No open-source license has been selected yet. All rights reserved unless a license is added.
