# Memory AI — Project File Structure

**Version:** 5.0
**Date:** 2026-04-25

---

## Complete Codebase Layout

```
memory-ai-android/
├── .cursor/
│   └── rules/
│       ├── memory-ai-project.mdc       # Project-wide rules
│       ├── compose-patterns.mdc        # Compose-specific rules
│       ├── room-patterns.mdc           # Room/database rules
│       └── ml-patterns.mdc             # ML integration rules
│
├── AGENTS.md                           # AI agent context file
│
├── docs/                               # Specs (copied from this folder)
│   └── spec/                           # All spec docs for AI reference
│       ├── PRODUCT-SPEC.md
│       ├── ARCHITECTURE.md
│       ├── DATABASE.md
│       └── ...
│
├── gradle/
│   └── libs.versions.toml             # Version catalog
│
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/memoryai/
│       │   │   │
│       │   │   ├── MemoryAiApp.kt             # @HiltAndroidApp
│       │   │   ├── MainActivity.kt            # Single activity
│       │   │   ├── CaptureActivity.kt         # Launched from shortcut
│       │   │   │
│       │   │   ├── core/
│       │   │   │   ├── common/
│       │   │   │   │   ├── AppResult.kt       # Result<T> sealed class
│       │   │   │   │   ├── AppDispatchers.kt  # Dispatcher abstraction
│       │   │   │   │   ├── Constants.kt       # App-wide constants
│       │   │   │   │   ├── Extensions.kt      # String, Date extensions
│       │   │   │   │   └── UuidGenerator.kt   # UUID factory
│       │   │   │   │
│       │   │   │   ├── model/
│       │   │   │   │   ├── Memory.kt          # Domain model
│       │   │   │   │   ├── MemoryCategory.kt  # Enum: 10 categories
│       │   │   │   │   ├── ActionItem.kt      # Domain model
│       │   │   │   │   ├── Person.kt          # Domain model
│       │   │   │   │   ├── Entity.kt          # Domain model
│       │   │   │   │   ├── TimelineEvent.kt   # Domain model
│       │   │   │   │   ├── MemoryChain.kt     # Domain model
│       │   │   │   │   ├── CaptureSession.kt  # Domain model
│       │   │   │   │   ├── MeaningAnalysis.kt # Meaning engine output
│       │   │   │   │   ├── ActionStatus.kt    # Enum: pending, done, etc.
│       │   │   │   │   ├── Urgency.kt         # Enum: high, medium, low, none
│       │   │   │   │   └── Intent.kt          # Enum: DO_SOMETHING, etc.
│       │   │   │   │
│       │   │   │   ├── database/
│       │   │   │   │   ├── AppDatabase.kt     # Room database
│       │   │   │   │   ├── entity/
│       │   │   │   │   │   ├── MemoryEntity.kt
│       │   │   │   │   │   ├── EntityEntity.kt
│       │   │   │   │   │   ├── PersonEntity.kt
│       │   │   │   │   │   ├── ActionItemEntity.kt
│       │   │   │   │   │   ├── TimelineEventEntity.kt
│       │   │   │   │   │   ├── MemoryChainEntity.kt
│       │   │   │   │   │   ├── MemoryPeopleEntity.kt
│       │   │   │   │   │   ├── TagEntity.kt
│       │   │   │   │   │   ├── CaptureSessionEntity.kt
│       │   │   │   │   │   ├── WeeklyDigestEntity.kt
│       │   │   │   │   │   └── SyncQueueEntity.kt
│       │   │   │   │   ├── dao/
│       │   │   │   │   │   ├── MemoryDao.kt
│       │   │   │   │   │   ├── EntityDao.kt
│       │   │   │   │   │   ├── PersonDao.kt
│       │   │   │   │   │   ├── ActionItemDao.kt
│       │   │   │   │   │   ├── TimelineEventDao.kt
│       │   │   │   │   │   ├── MemoryChainDao.kt
│       │   │   │   │   │   └── TagDao.kt
│       │   │   │   │   ├── migration/
│       │   │   │   │   │   └── Migrations.kt  # All migration objects
│       │   │   │   │   ├── converter/
│       │   │   │   │   │   └── TypeConverters.kt
│       │   │   │   │   └── mapper/
│       │   │   │   │       ├── MemoryMapper.kt
│       │   │   │   │       └── PersonMapper.kt
│       │   │   │   │
│       │   │   │   ├── datastore/
│       │   │   │   │   └── UserPreferences.kt # DataStore preferences
│       │   │   │   │
│       │   │   │   ├── ml/
│       │   │   │   │   ├── GemmaEngine.kt         # Gemma 4 — LLM / understanding
│       │   │   │   │   ├── WhisperTranscriber.kt  # whisper.cpp (base Q8_0) — STT for >30s + meetings
│       │   │   │   │   ├── EmbeddingEngine.kt     # EmbeddingGemma / MiniLM
│       │   │   │   │   ├── ClassifierEngine.kt    # Category classifier
│       │   │   │   │   ├── NerEngine.kt           # Entity extraction
│       │   │   │   │   ├── ModelManager.kt        # Download + verify models
│       │   │   │   │   └── LiteRtRunner.kt        # LiteRT-LM engine setup
│       │   │   │   │
│       │   │   │   ├── network/
│       │   │   │   │   ├── ApiClient.kt           # Ktor HTTP client
│       │   │   │   │   ├── SyncService.kt         # Cloud sync API
│       │   │   │   │   └── AiService.kt           # Cloud AI API (Pro)
│       │   │   │   │
│       │   │   │   └── worker/
│       │   │   │       ├── UnifiedAnalysisWorker.kt # Transcribe → split → categorize → NER → embed (single chained worker)
│       │   │   │       ├── ReminderCheckWorker.kt   # Check pending reminders
│       │   │   │       ├── DigestWorker.kt          # Weekly digest generation
│       │   │   │       ├── BackupWorker.kt          # Auto-backup
│       │   │   │       └── SyncWorker.kt            # Cloud sync (Pro)
│       │   │   │
│       │   │   ├── features/
│       │   │   │   │
│       │   │   │   ├── capture/
│       │   │   │   │   ├── data/
│       │   │   │   │   │   ├── AudioRecorder.kt
│       │   │   │   │   │   └── CaptureRepositoryImpl.kt
│       │   │   │   │   ├── domain/
│       │   │   │   │   │   ├── CaptureRepository.kt
│       │   │   │   │   │   ├── StartCaptureUseCase.kt
│       │   │   │   │   │   └── StopCaptureUseCase.kt
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   ├── CaptureScreen.kt
│       │   │   │   │   │   ├── CaptureViewModel.kt
│       │   │   │   │   │   ├── CaptureUiState.kt
│       │   │   │   │   │   └── components/
│       │   │   │   │   │       ├── WaveformVisualizer.kt
│       │   │   │   │   │       └── TranscriptionPreview.kt
│       │   │   │   │   └── di/
│       │   │   │   │       └── CaptureModule.kt
│       │   │   │   │
│       │   │   │   ├── feed/
│       │   │   │   │   ├── data/
│       │   │   │   │   ├── domain/
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   ├── FeedScreen.kt
│       │   │   │   │   │   ├── FeedViewModel.kt
│       │   │   │   │   │   └── components/
│       │   │   │   │   │       ├── MemoryCard.kt
│       │   │   │   │   │       ├── ActionItemChip.kt
│       │   │   │   │   │       └── CategoryBadge.kt
│       │   │   │   │   └── di/
│       │   │   │   │
│       │   │   │   ├── search/
│       │   │   │   │   ├── data/
│       │   │   │   │   ├── domain/
│       │   │   │   │   │   ├── KeywordSearchUseCase.kt
│       │   │   │   │   │   └── SemanticSearchUseCase.kt
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   ├── SearchScreen.kt
│       │   │   │   │   │   └── SearchViewModel.kt
│       │   │   │   │   └── di/
│       │   │   │   │
│       │   │   │   ├── calendar/
│       │   │   │   │   ├── data/
│       │   │   │   │   ├── domain/
│       │   │   │   │   │   ├── DateParserUseCase.kt
│       │   │   │   │   │   └── ReminderScheduler.kt
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   ├── CalendarScreen.kt
│       │   │   │   │   │   ├── TodayView.kt
│       │   │   │   │   │   └── TimelineView.kt
│       │   │   │   │   └── di/
│       │   │   │   │
│       │   │   │   ├── assistant/
│       │   │   │   │   ├── data/
│       │   │   │   │   ├── domain/
│       │   │   │   │   │   ├── ChatUseCase.kt
│       │   │   │   │   │   └── RagPipeline.kt
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   ├── AssistantScreen.kt
│       │   │   │   │   │   └── MessageBubble.kt
│       │   │   │   │   └── di/
│       │   │   │   │
│       │   │   │   ├── people/
│       │   │   │   │   ├── data/
│       │   │   │   │   ├── domain/
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   ├── PeopleListScreen.kt
│       │   │   │   │   │   └── PersonDetailScreen.kt
│       │   │   │   │   └── di/
│       │   │   │   │
│       │   │   │   ├── digest/
│       │   │   │   │   ├── data/
│       │   │   │   │   ├── domain/
│       │   │   │   │   ├── ui/
│       │   │   │   │   │   └── DigestScreen.kt
│       │   │   │   │   └── di/
│       │   │   │   │
│       │   │   │   ├── share/
│       │   │   │   │   ├── ShareReceiverActivity.kt
│       │   │   │   │   └── ShareProcessor.kt
│       │   │   │   │
│       │   │   │   └── settings/
│       │   │   │       ├── data/
│       │   │   │       ├── domain/
│       │   │   │       │   └── ExportUseCase.kt
│       │   │   │       ├── ui/
│       │   │   │       │   └── SettingsScreen.kt
│       │   │   │       └── di/
│       │   │   │
│       │   │   ├── ai/                            # AI processing orchestration
│       │   │   │   ├── StreamSplitter.kt
│       │   │   │   ├── MeaningEngine.kt
│       │   │   │   ├── DateParser.kt
│       │   │   │   ├── EntityExtractor.kt
│       │   │   │   ├── MemoryClassifier.kt
│       │   │   │   ├── ChainDetector.kt
│       │   │   │   ├── ConflictDetector.kt
│       │   │   │   └── DigestGenerator.kt
│       │   │   │
│       │   │   ├── navigation/
│       │   │   │   ├── AppNavGraph.kt
│       │   │   │   └── Screen.kt                  # Route sealed class
│       │   │   │
│       │   │   └── di/
│       │   │       ├── AppModule.kt               # App-scoped bindings
│       │   │       ├── DatabaseModule.kt          # Room + DAOs
│       │   │       ├── MlModule.kt                # ML engines
│       │   │       ├── NetworkModule.kt           # Ktor client
│       │   │       └── WorkerModule.kt            # WorkManager factories
│       │   │
│       │   ├── res/
│       │   │   ├── values/
│       │   │   │   ├── strings.xml                # English
│       │   │   │   ├── colors.xml
│       │   │   │   └── themes.xml
│       │   │   ├── values-pt-rBR/
│       │   │   │   └── strings.xml                # Portuguese
│       │   │   ├── values-es/
│       │   │   │   └── strings.xml                # Spanish
│       │   │   ├── drawable/
│       │   │   ├── xml/
│       │   │   │   └── shortcuts.xml              # App shortcuts
│       │   │   └── raw/
│       │   │
│       │   └── assets/
│       │       └── classifier.onnx                # Bundled small model
│       │
│       ├── test/                                  # Unit tests
│       │   └── java/com/memoryai/
│       │       ├── ai/
│       │       │   ├── StreamSplitterTest.kt
│       │       │   ├── MeaningEngineTest.kt
│       │       │   ├── DateParserTest.kt
│       │       │   └── EntityExtractorTest.kt
│       │       ├── features/
│       │       │   ├── capture/CaptureViewModelTest.kt
│       │       │   ├── feed/FeedViewModelTest.kt
│       │       │   ├── search/SearchViewModelTest.kt
│       │       │   └── ...
│       │       └── core/
│       │           └── database/dao/
│       │               ├── MemoryDaoTest.kt
│       │               └── ...
│       │
│       └── androidTest/                           # Instrumented tests
│           └── java/com/memoryai/
│               └── core/database/
│                   └── migration/
│                       └── MigrationTest.kt
│
├── workers/                                       # Cloudflare Workers (Pro backend)
│   ├── package.json
│   ├── wrangler.toml
│   └── src/
│       ├── index.ts                               # Worker entry
│       ├── routes/
│       │   ├── auth.ts
│       │   ├── sync.ts
│       │   ├── ai.ts
│       │   └── media.ts
│       └── lib/
│           ├── db.ts                              # Turso client
│           └── storage.ts                         # R2 client
│
├── build.gradle.kts                               # Root build file
├── settings.gradle.kts                            # Module declarations
└── .gitignore
```

---

**File count estimate:** ~120-150 Kotlin files, ~15 TypeScript files, ~10 XML files.

*This structure follows Android best practices and is optimized for AI-assisted development with clear separation of concerns.*
