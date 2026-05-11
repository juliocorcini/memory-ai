# Memory AI — Feature Completion Roadmap

**Generated:** 2026-04-27  
**Purpose:** Guia definitivo baseado em código real para levar todas as 24 features + sistema a 100%.  
**Uso:** Qualquer IA ou desenvolvedor pode usar este documento para implementar os itens faltantes.

---

## Índice

1. [Resumo Executivo](#1-resumo-executivo)
2. [F01 — Voice Capture (72%)](#f01--voice-capture-72)
3. [F02 — Text Input (35%)](#f02--text-input-35)
4. [F03 — Stream Splitting (50%)](#f03--stream-splitting-50)
5. [F04 — Auto-Categorization (55%)](#f04--auto-categorization-55)
6. [F05 — Full-Text Search (58%)](#f05--full-text-search-58)
7. [F06 — Export & Backup (42%)](#f06--export--backup-42)
8. [F07 — Meaning Engine (62%)](#f07--meaning-engine-62)
9. [F08 — Calendar (68%)](#f08--calendar-68)
10. [F09 — Entity Extraction (58%)](#f09--entity-extraction-58)
11. [F10 — Semantic Search (22%)](#f10--semantic-search-22)
12. [F11 — Memory Chains (62%)](#f11--memory-chains-62)
13. [F12 — Conversational Assistant (72%)](#f12--conversational-assistant-72)
14. [F13 — People Hub (42%)](#f13--people-hub-42)
15. [F14 — Smart Reminders (32%)](#f14--smart-reminders-32)
16. [F15 — Memory Conflicts (38%)](#f15--memory-conflicts-38)
17. [F16 — Weekly Digest (48%)](#f16--weekly-digest-48)
18. [F17 — Share Intent (65%)](#f17--share-intent-65)
19. [F18 — Photo + Voice (35%)](#f18--photo--voice-35)
20. [F19 — On-Demand Reports (55%)](#f19--on-demand-reports-55)
21. [F20 — Android Widgets (40%)](#f20--android-widgets-40)
22. [F21 — Meeting Mode (50%)](#f21--meeting-mode-50)
23. [F22 — Bulk Import (60%)](#f22--bulk-import-60)
24. [F23 — Processing Notifications (70%)](#f23--processing-notifications-70)
25. [F24 — Location Tagging (45%)](#f24--location-tagging-45)
26. [SYS — Sistema e Infraestrutura](#sys--sistema-e-infraestrutura)
27. [Backlog Priorizado](#backlog-priorizado)

---

## 1. Resumo Executivo

| Feature | % Atual | Itens Faltantes | Esforço Est. |
|---------|---------|-----------------|--------------|
| F01 Voice Capture | 72% | 4 | Médio |
| F02 Text Input | 35% | 4 | Baixo |
| F03 Stream Splitting | 50% | 3 | Alto |
| F04 Auto-Categorization | 55% | 3 | Médio |
| F05 Full-Text Search | 58% | 4 | Médio |
| F06 Export & Backup | 42% | 4 | Alto |
| F07 Meaning Engine | 62% | 2 | Médio |
| F08 Calendar | 68% | 3 | Médio |
| F09 Entity Extraction | 58% | 5 | Médio |
| F10 Semantic Search | 22% | 5 | **Muito Alto** |
| F11 Memory Chains | 62% | 4 | Médio |
| F12 Assistant | 72% | 4 | Médio |
| F13 People Hub | 42% | 4 | Alto |
| F14 Smart Reminders | 32% | 5 | Alto |
| F15 Memory Conflicts | 38% | 4 | Médio |
| F16 Weekly Digest | 48% | 4 | Médio |
| F17 Share Intent | 65% | 4 | Médio |
| F18 Photo + Voice | 35% | 5 | Alto |
| F19 Reports | 55% | 4 | Médio |
| F20 Widgets | 40% | 3 | Médio |
| F21 Meeting Mode | 50% | 5 | **Muito Alto** |
| F22 Bulk Import | 60% | 4 | Baixo |
| F23 Notifications | 70% | 3 | Baixo |
| F24 Location | 45% | 4 | Alto |
| SYS Infrastructure | ~60% | 10 | Alto |

**Total de itens faltantes: ~100 itens**  
**Média de completude: ~51%**

---

## F01 — Voice Capture (72%)

### Código existente
- `app/src/main/java/com/memoryai/features/capture/ui/CaptureViewModel.kt` — Lógica de gravação, silence detection, auto-stop
- `app/src/main/java/com/memoryai/features/capture/ui/CaptureScreen.kt` — UI com orb, waveform, timer
- `app/src/main/java/com/memoryai/features/capture/ui/CaptureActivity.kt` — Activity host com permission request
- `app/src/main/java/com/memoryai/features/capture/data/AudioRecorder.kt` — MediaRecorder AAC wrapper
- `app/src/main/java/com/memoryai/core/ai/NativeSpeechRecognizer.kt` — Live partial STT via SpeechRecognizer

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Launcher App Shortcuts** | Importante | `app/src/main/AndroidManifest.xml`, novo `res/xml/shortcuts.xml` | Criar `shortcuts.xml` com shortcut estático "Voice Capture" apontando para `CaptureActivity`. Adicionar `<meta-data android:name="android.app.shortcuts" android:resource="@xml/shortcuts"/>` no `<activity>` do `MainActivity`. Opcionalmente usar `ShortcutManager` para shortcuts dinâmicos. |
| 2 | **Permission denial UX** | Crítico | `CaptureActivity.kt` linhas 20-28 | Quando `granted == false`: mostrar dialog com rationale ("Memory AI needs microphone access...") + botão "Open Settings" via `Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)`. Usar `shouldShowRequestPermissionRationale()` para decidir entre re-request ou Settings redirect. |
| 3 | **Background recording (Foreground Service)** | Importante | Novo `CaptureService.kt`, `CaptureViewModel.kt` | Mover `AudioRecorder.start/stop` para um `ForegroundService` com notification "Recording...". `CaptureViewModel` comunica via `bound service` ou `StateFlow` shared. Registrar `<service android:foregroundServiceType="microphone">` no manifest. |
| 4 | **Silence tuning em Settings** | Nice-to-have | `UserPreferences.kt`, `SettingsScreen.kt`, `CaptureViewModel.kt` | Adicionar `silenceThresholdMs: Long` e `silenceAmplitude: Float` ao DataStore. Slider em Settings. `CaptureViewModel` lê do `UserPreferences` em vez de constantes hardcoded. |

---

## F02 — Text Input (35%)

### Código existente
- `app/src/main/java/com/memoryai/features/feed/ui/TextCaptureSheet.kt` — ModalBottomSheet com TextField
- `app/src/main/java/com/memoryai/features/feed/ui/FeedViewModel.kt` linhas 66-87 — `saveTextMemory()`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Character limit + counter** | Importante | `TextCaptureSheet.kt` | Adicionar `val maxChars = 10000` e `if (it.length <= maxChars)` no `onValueChange`. Mostrar counter "X/10000" abaixo do TextField. |
| 2 | **Draft auto-save** | Importante | `TextCaptureSheet.kt`, `UserPreferences.kt` | Usar `rememberSaveable` para sobreviver a configuration changes. Para persistência real: salvar draft no DataStore com debounce de 2s. Restaurar ao abrir sheet. Limpar após save. |
| 3 | **Rich text / Markdown** | Nice-to-have | `TextCaptureSheet.kt` | Integrar biblioteca como `compose-richtext` ou markdown editor. Toolbar com bold/italic/list. Salvar como markdown no `rawText`. |
| 4 | **Undo/Redo** | Nice-to-have | `TextCaptureSheet.kt` | Implementar `UndoManager` com stack de estados. Botões undo/redo na toolbar. Ou usar `TextFieldState` (Compose 1.7+) que tem undo nativo. |

---

## F03 — Stream Splitting (50%)

### Código existente
- `app/src/main/java/com/memoryai/ai/contract/GemmaAiAnalysisEngine.kt` — `analyzeLongText()`, `splitByRules()`
- `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt` linhas 226-298 — Persistence de segmentos multi-topic

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Review screen antes do save** | Crítico | Novo `StreamSplitReviewScreen.kt`, `StreamSplitReviewViewModel.kt`, `UnifiedAnalysisWorker.kt` | Worker salva resultado como "draft" (`ProcessingStatus.PENDING_REVIEW`). App mostra screen com lista editável de segmentos. Botões: "Confirm Split" (salva children), "Keep as One" (salva single). Adicionar rota em `AppNavGraph.kt`. Notification com deep link para review. |
| 2 | **Merge segments** | Importante | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt`, `MemoryDao.kt` | No detalhe de um segmento filho, botão "Merge with siblings". ViewModel: query todos os children do mesmo `parentSessionId`, concatenar `rawText`, deletar children, update parent. Adicionar `MemoryDao.getByParentSession(sessionId)`. |
| 3 | **Manual split** | Importante | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt` | No detalhe, botão "Split Note". UI com text e marcadores de split point (tap to insert divider). Ao confirmar: criar children com os pedaços, marcar original como parent session. |

---

## F04 — Auto-Categorization (55%)

### Código existente
- `GemmaAiAnalysisEngine.kt` — `resolveCategory()`, `CATEGORY_ALIASES` (65+ entries), `detectCategoryByKeywords()`
- `features/detail/ui/MemoryDetailScreen.kt` linha 341-348 — `CategoryBadge` + `UrgencyIndicator`
- `features/detail/ui/MemoryDetailViewModel.kt` linhas 127-137 — `saveAndReprocess()`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Manual re-categorize (sem re-análise)** | Importante | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt`, `MemoryDao.kt` | Dropdown ou chips com 10 categorias. Ao selecionar: `memoryDao.updateCategory(id, newCategory)` (nova query). Não precisa re-rodar Gemma. |
| 2 | **Category suggestions alternativas** | Importante | `GemmaAiAnalysisEngine.kt`, `AnalyzedSegment` | Adicionar campo `alternativeCategories: List<Pair<MemoryCategory, Float>>` ao `AnalyzedSegment`. No prompt, pedir "top 3 categories with confidence". No detalhe, mostrar chips clicáveis. |
| 3 | **Confidence visível na UI** | Importante | `MemoryDetailScreen.kt` | Abaixo do `CategoryBadge`, mostrar `categoryConfidence` como percentage ou star rating. Se < 0.5, mostrar "Low confidence" com ícone de warning. |

---

## F05 — Full-Text Search (58%)

### Código existente
- `features/search/ui/SearchScreen.kt` — Search bar + results + category filter chips
- `features/search/ui/SearchViewModel.kt` linhas 72-80 — FTS + LIKE fallback
- `core/database/dao/MemoryDao.kt` linhas 135-170 — `searchByFts()`, `searchByText()`, `observeByDateRange()`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Search history** | Importante | Novo `SearchHistoryDao.kt`, `SearchHistoryEntity.kt`, `SearchViewModel.kt`, `SearchScreen.kt` | Tabela `search_history(id, query, timestamp)`. Ao submeter busca, insert. Na screen, mostrar últimas 10 queries quando TextField vazio. Chip "Clear history". |
| 2 | **Date range filter** | Importante | `SearchViewModel.kt`, `SearchScreen.kt` | Adicionar `dateRange: Pair<Long, Long>?` ao state. DateRangePicker dialog. Combinar com FTS: `WHERE rowid IN (SELECT rowid FROM memory_fts WHERE ...) AND created_at BETWEEN :start AND :end`. |
| 3 | **Sort options** | Nice-to-have | `SearchViewModel.kt`, `SearchScreen.kt`, `MemoryDao.kt` | Enum `SearchSort { NEWEST, OLDEST, RELEVANCE }`. Dropdown na UI. Para relevance: usar FTS `rank` ou `bm25()`. |
| 4 | **Search suggestions / autocomplete** | Nice-to-have | `SearchViewModel.kt` | Debounced prefix query contra FTS: `SELECT DISTINCT snippet(memory_fts) FROM memory_fts WHERE memory_fts MATCH :prefix*`. Mostrar como dropdown abaixo do TextField. |

---

## F06 — Export & Backup (42%)

### Código existente
- `features/settings/data/ExportManager.kt` — JSON/MD/CSV export via FileProvider
- `core/worker/AutoBackupWorker.kt` — Daily snapshot to `filesDir/auto_backups`
- `core/worker/BackupScheduler.kt` — WorkManager periodic scheduling

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Restore from backup** | Crítico | Novo `RestoreManager.kt`, `SettingsScreen.kt`, `SettingsViewModel.kt` | File picker (SAF `ACTION_OPEN_DOCUMENT`). Parse JSON backup. Conflict resolution: skip existing IDs or overwrite. Transaction-based Room insert. Clear-and-restore option. Show progress dialog. |
| 2 | **User-chosen backup location** | Importante | `BackupScheduler.kt`, `AutoBackupWorker.kt`, `UserPreferences.kt`, `SettingsScreen.kt` | SAF `ACTION_OPEN_DOCUMENT_TREE` para escolher pasta. Salvar URI no DataStore. Worker escreve via `ContentResolver.openOutputStream()`. Persistir permissão com `takePersistableUriPermission()`. |
| 3 | **Incremental backup** | Nice-to-have | `AutoBackupWorker.kt`, `MemoryDao.kt` | Adicionar `lastBackupTimestamp` ao DataStore. Query: `WHERE updated_at > :lastBackup`. Append to existing backup file ou criar delta file. |
| 4 | **Cloud backup** | Nice-to-have | Novo `CloudSyncWorker.kt`, backend API | Upload JSON to cloud (Google Drive API ou custom backend). Auth via Google Sign-In. Encrypt before upload. Conflict merge strategy. |

---

## F07 — Meaning Engine (62%)

### Código existente
- `ai/contract/AiAnalysisResult.kt` — `AnalyzedSegment` com actions, intent, urgency, sentiment, followUps
- `core/worker/UnifiedAnalysisWorker.kt` linhas 323-356 — Persiste actions, entities, timeline events
- `features/detail/ui/MemoryDetailScreen.kt` linhas 462-476 — ActionRow com Checkbox

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Follow-up suggestions — persistência** | Crítico | `UnifiedAnalysisWorker.kt`, `MemoryEntity.kt` ou nova tabela | Opção A: Adicionar `followUpSuggestionsJson: String?` column à `MemoryEntity`. No worker, serializar `segment.followUpSuggestions` como JSON array. Opção B: tabela `follow_up_suggestions(id, memoryId, text)`. |
| 2 | **Follow-up suggestions — UI** | Crítico | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt` | Section "Suggested Next Steps" com chips ou list items. Cada sugestão é clicável: "Create as new memory" ou "Add to actions". |

---

## F08 — Calendar (68%)

### Código existente
- `features/calendar/ui/CalendarScreen.kt` — Month grid, prev/next, event rows, dots
- `features/calendar/ui/CalendarViewModel.kt` — Combine memoryEntities + timelineEvents + actionItems

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Memory previews on day tap** | Crítico | `CalendarScreen.kt` linhas 110-117 | `CalendarUiState.selectedDateMemories` já é populated no ViewModel mas **nunca é renderizado na screen**. Adicionar section abaixo de events: `LazyColumn { items(uiState.selectedDateMemories) { MemoryRow(...) } }`. Clicking navega para detalhe. |
| 2 | **Week view / agenda strip** | Importante | Novo `WeekViewComposable.kt`, `CalendarScreen.kt` | Tab toggle "Month / Week". Week view: 7 colunas com day header + scrollable event/memory list. Reuse `CalendarViewModel` data com date range filtering. |
| 3 | **Date parsing robustness** | Nice-to-have | `UnifiedAnalysisWorker.kt` — `parseDueDateMillis()` | Adicionar fallback patterns: "next Monday", "in 3 days", "25/04", "April 25". Usar `DateTimeFormatter` com múltiplos patterns. Log unparseable dates para análise. |

---

## F09 — Entity Extraction (58%)

### Código existente
- `core/database/entity/EntityEntity.kt` — Entity com type, value, normalized, confidence
- `core/database/dao/EntityDao.kt` — CRUD básico
- `GemmaAiAnalysisEngine.kt` linhas 427-457 — `parseEntities()` para people/places/amounts/products/orgs

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **User edit entities** | Crítico | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt`, `EntityDao.kt` | Tap em entity chip → edit dialog. `EntityDao.update()` e `EntityDao.deleteById()`. Add entity button com type picker. |
| 2 | **Entity linking global** | Importante | Novo `EntityLinkingService.kt`, `EntityDao.kt` | Canonical entity ID: quando "João" aparece em memória A e B, devem ter o mesmo `canonicalId`. Fuzzy matching (Levenshtein ou normalized). Merge UI na entity detail. |
| 3 | **Dates como EntityType** | Importante | `GemmaAiAnalysisEngine.kt`, `UnifiedAnalysisWorker.kt` | `parseDates()` atualmente cria `TimelineEventEntity`. Também criar `EntityEntity(type=DATE)` para cada date encontrada. |
| 4 | **Phone/email extraction** | Nice-to-have | `GemmaAiAnalysisEngine.kt` prompt, `parseEntities()` | Adicionar "phones" e "emails" ao JSON schema do prompt. Parser para novos arrays. |
| 5 | **Normalized values + span positions** | Nice-to-have | `GemmaAiAnalysisEngine.kt`, `EntityEntity.kt` | Pedir no prompt: `"normalized": "João Silva"` e `"start": 45, "end": 56`. Salvar nos campos existentes (já nullable). |

---

## F10 — Semantic Search (22%)

### Código existente
- `core/database/entity/MemoryEntity.kt` linha 85-86 — campo `embedding: String? = null` (sempre null)
- `core/database/dao/MemoryDao.kt` — FTS queries (sem vector)

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Embedding model on-device** | Crítico | Novo `EmbeddingManager.kt`, `ModelDownloader.kt` | Adicionar modelo de embedding (e.g. `all-MiniLM-L6-v2` ONNX ou `text-embedding-004` via LiteRT). Download junto com Gemma/Whisper. Load/unload lifecycle. |
| 2 | **Embedding worker** | Crítico | Novo `EmbeddingWorker.kt`, `PipelineOrchestrator.kt` | Após análise, computar embedding do `processedText`. Salvar como serialized float array no campo `embedding`. Batch processing para backfill. |
| 3 | **Vector storage + query** | Crítico | `MemoryDao.kt`, possivelmente nova lib | Opção A: Room com `@RawQuery` cosine similarity em Kotlin (OK para < 10k memories). Opção B: SQLite extension (não portável). Opção C: in-memory HNSW index (hnswlib-java). |
| 4 | **Hybrid search** | Importante | `SearchViewModel.kt` | Combinar FTS score com vector similarity via RRF (Reciprocal Rank Fusion). Parâmetro alpha para peso relativo. |
| 5 | **Assistant semantic context** | Importante | `AssistantViewModel.kt` linhas 114-138 | Substituir ou complementar `searchByFtsOneShot` com `searchByEmbedding` para contexto RAG mais relevante. |

---

## F11 — Memory Chains (62%)

### Código existente
- `core/worker/ChainDetectionWorker.kt` — Detection com entity/keyword/people overlap + supersede
- `core/database/dao/MemoryChainDao.kt` — CRUD
- `features/detail/ui/MemoryDetailScreen.kt` linhas 515-569 — Related chains section

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **User create/edit/delete chains** | Importante | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt`, `MemoryChainDao.kt` | "Link to another memory" button → search picker → create chain. Swipe-to-delete on chain row. Edit relationship type via dropdown. |
| 2 | **Label for "supersedes"** | Importante | `MemoryDetailScreen.kt` linhas 601-607 | Adicionar `"supersedes" -> "Updates"` no `chainTypeLabel()`. Atualmente cai no `else` e mostra string raw. |
| 3 | **Chains explorer screen** | Nice-to-have | Nova screen `ChainsExplorerScreen.kt` | Lista todas as chains, filtro por type, search by memory. Graph visualization (opcional). |
| 4 | **Undo supersede** | Importante | `MemoryDao.kt`, `MemoryDetailViewModel.kt` | `MemoryDao.revertSupersede(memoryId)`: set `status = 'active'`, `superseded_by = null`. Button na detail screen do memory superseded. |

---

## F12 — Conversational Assistant (72%)

### Código existente
- `features/assistant/ui/AssistantViewModel.kt` — Gemma RAG com FTS context, fallback rule-based
- `features/assistant/ui/AssistantScreen.kt` — Chat UI com bubbles e source chips

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Conversation persistence** | Importante | Nova tabela `ChatThreadEntity`, `ChatMessageEntity`, DAO, `AssistantViewModel.kt` | Salvar cada mensagem com threadId, role, content, timestamp, sourceMemoryIds. Restaurar ao reabrir. |
| 2 | **Rich citations (tap → memory)** | Importante | `AssistantScreen.kt`, `ChatMessage` data class | Armazenar `List<String>` de memoryIds em cada resposta. Source chips clicáveis com `navController.navigate(MemoryDetail.createRoute(id))`. |
| 3 | **Semantic context (depende F10)** | Importante | `AssistantViewModel.kt` | Após F10, usar embedding search para contexto mais relevante em vez de FTS-only. |
| 4 | **Token budget management** | Nice-to-have | `AssistantViewModel.kt` | Centralizar max context chars (atualmente hardcoded). Truncation strategy: keep most recent + most relevant. Log token usage. |

---

## F13 — People Hub (42%)

### Código existente
- `features/people/ui/PeopleHubScreen.kt` — Lista de pessoas com count
- `features/people/ui/PersonDetailScreen.kt` — Nome, relationship, memory count, linked memories list
- `core/database/dao/PersonDao.kt` — CRUD + `getPeopleForMemory()`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Edit person details** | Crítico | `PersonDetailScreen.kt`, `PersonDetailViewModel.kt`, `PersonDao.kt` | Form: name, relationship, notes, aliases (JSON array), photo (image picker → `filesDir`). Usar `PersonDao.update()` (já existe, unused). |
| 2 | **Manual link memory ↔ person** | Crítico | `MemoryDetailScreen.kt` ou `PersonDetailScreen.kt` | "Link Person" button → search/create person → `insertMemoryPeople()` + `incrementMemoryCount()`. "Unlink" com swipe/button. |
| 3 | **Fix PersonDetailViewModel bug** | Importante | `PersonDetailViewModel.kt` linhas 45-46 | Chamada `getPeopleForMemory(personId)` usa ID errado (person ID em vez de memory ID). Resultado não é usado. Remover ou corrigir lógica. |
| 4 | **Rich person profile UI** | Importante | `PersonDetailScreen.kt` | Mostrar: aliases, notes, photo, relationship, first/last seen dates, total memory count, timeline of interactions. |

---

## F14 — Smart Reminders (32%)

### Código existente
- `core/worker/ReminderScheduler.kt` — Periodic 15-min work
- `core/worker/ReminderCheckWorker.kt` — Query due reminders + notify
- `core/notification/NotificationHelper.kt` linhas 121-142 — `showReminder()`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Exact-time alarms** | Crítico | Novo `ReminderAlarmReceiver.kt`, `ReminderScheduler.kt`, `AndroidManifest.xml` | `AlarmManager.setExactAndAllowWhileIdle()` para cada reminder. `BroadcastReceiver` para fire. Manifest: `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM"/>`. Android 12+: `canScheduleExactAlarms()` check + redirect to settings. |
| 2 | **User-defined reminder time** | Crítico | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt`, `TimelineEventDao.kt` | Date+time picker no detalhe. Update `TimelineEventEntity.reminderOffset` ou novo campo `reminderAt: Long`. Custom reminders não dependem de `reminderSuggested`. |
| 3 | **Done/Snooze notification actions** | Importante | `NotificationHelper.kt`, novo `ReminderActionReceiver.kt` | `addAction("Done", pendingIntent)` e `addAction("Snooze 1h", pendingIntent)`. Receiver: mark done → `timelineEventDao.updateStatus(id, "done")`; snooze → reschedule alarm +1h. |
| 4 | **Reminders list screen** | Importante | Nova `RemindersScreen.kt`, `RemindersViewModel.kt` | Entry point: nav item ou settings. Query `timelineEventDao.observeUpcoming()`. Sections: Today, This Week, Later. Swipe to dismiss/done. |
| 5 | **Default reminder for null offset** | Importante | `ReminderCheckWorker.kt`, `TimelineEventDao.kt` | Alterar query: tratar `reminder_offset IS NULL` como offset=0 (fire at event_date). Ou definir default offset de 15min para todos os events. |

---

## F15 — Memory Conflicts (38%)

### Código existente
- `core/worker/ChainDetectionWorker.kt` linhas 105-116 — Supersede detection
- `core/database/entity/MemoryEntity.kt` linhas 61-64 — `supersededBy` field
- `core/database/dao/MemoryDao.kt` — `markSuperseded()`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Superseded badge no detalhe** | Crítico | `MemoryDetailScreen.kt` | Se `memory.status == "superseded"`: banner "This memory was updated by a newer note" com link para superseding memory via `supersededBy`. |
| 2 | **Access to superseded memories** | Crítico | `FeedScreen.kt`, `FeedViewModel.kt` | Filter/toggle "Show archived" no feed. Ou seção separada "Archive". Query: `WHERE status IN ('active', 'superseded')`. Visual: opacity reduzida + badge. |
| 3 | **Conflicts resolution UI** | Importante | Nova `ConflictsScreen.kt`, `ConflictsViewModel.kt` | Lista chains com `relationshipType = 'conflicts'`. Side-by-side comparison. Actions: "Keep both", "Merge", "Supersede one". |
| 4 | **Revert supersede** | Importante | `MemoryDao.kt`, `MemoryDetailViewModel.kt` | `revertSupersede(id)`: UPDATE status='active', superseded_by=NULL. Button na detail screen. Deletar chain row correspondente. |

---

## F16 — Weekly Digest (48%)

### Código existente
- `core/worker/DigestGeneratorWorker.kt` — Template-based weekly stats
- `core/worker/DigestScheduler.kt` — Weekly periodic work
- `features/digest/ui/DigestScreen.kt` — List UI com cards

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Gemma summary no scheduled worker** | Importante | `DigestGeneratorWorker.kt` | Reusar prompt builder do `DigestViewModel`. Check `modelManager.isGemmaReady` antes de usar. Fallback: template existente se modelo não disponível. |
| 2 | **Week window consistency** | Importante | `DigestGeneratorWorker.kt`, `DigestViewModel.kt` | Alinhar: Mon-Sun da semana anterior. Verificar timezone. Nomear digest como "Week of Apr 21-27". |
| 3 | **Rich rendering** | Nice-to-have | `DigestScreen.kt` | Secciones: "Summary", "Category Breakdown" (mini bar chart), "Top People", "Action Items Status", "Highlights". Usar Compose Canvas para charts simples. |
| 4 | **Actionable deep links** | Nice-to-have | `DigestScreen.kt` | Tapping category → filtered feed. Tapping person → PersonDetail. Tapping action → MemoryDetail. |

---

## F17 — Share Intent (65%)

### Código existente
- `AndroidManifest.xml` — `ACTION_SEND` filters para text/image/audio
- `features/share/ShareReceiverActivity.kt` — Routing + preview sheet
- `features/share/ShareReceiverViewModel.kt` — Save text/image/audio

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **URL preview + metadata** | Importante | `ShareReceiverViewModel.kt`, novo `UrlMetadataExtractor.kt` | Detect URL in `EXTRA_TEXT`. Fetch Open Graph tags (title, description, image) via `HttpURLConnection`. Show preview card before save. Store metadata as JSON field or in rawText. |
| 2 | **SEND_MULTIPLE support** | Importante | `AndroidManifest.xml`, `ShareReceiverActivity.kt` | Adicionar `<action android:name="android.intent.action.SEND_MULTIPLE"/>`. Handle `EXTRA_STREAM` as `ArrayList<Uri>`. Create one memory per file ou grouped. |
| 3 | **Location on shared media** | Nice-to-have | `ShareReceiverViewModel.kt` | Chamar `LocationProvider.getCurrentLocation()` em `saveSharedImage()` e `saveSharedAudio()` (já feito para texto). |
| 4 | **Image preview with thumbnail** | Nice-to-have | `ShareReceiverActivity.kt` | Mostrar `AsyncImage` do URI no preview sheet em vez de texto genérico. |

---

## F18 — Photo + Voice (35%)

### Código existente
- `features/feed/ui/FeedScreen.kt` linhas 85-106 — `TakePicture` contract
- `features/feed/ui/FeedScreen.kt` linhas 290-357 — `PhotoAnnotationSheet`
- `core/worker/UnifiedAnalysisWorker.kt` linhas 126-134 — OCR pipeline

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Voice recording on photo sheet** | Crítico | `PhotoAnnotationSheet`, novo composable `VoiceNoteRecorder.kt` | Botão "Record Voice Note" na sheet. Mini `AudioRecorder` instance (30s max). Salvar `audioPath` junto com `photoPath` no Memory. |
| 2 | **CameraX integration** | Importante | Novo `CameraScreen.kt`, `build.gradle.kts` | Dependências: `camera-core`, `camera-camera2`, `camera-lifecycle`, `camera-view`. Preview + ImageCapture. Flash, zoom, front/back toggle. Replace `TakePicture` contract. |
| 3 | **OCR text visible no detalhe** | Importante | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt` | Section expandível "Extracted Text (OCR)" mostrando `memory.ocrText`. Atualmente `ocrText` existe no model mas não é renderizado. |
| 4 | **Image crop/edit** | Importante | Dependência `ucrop` ou similar | Após captura, abrir crop screen. Crop, rotate, aspect ratio. Salvar imagem cropped. |
| 5 | **Remove placeholder text** | Crítico | `FeedScreen.kt` linha 334 | O placeholder "use voice below" existe mas **não há controle de voz** na sheet. Remover texto ou implementar voice (item 1). |

---

## F19 — On-Demand Reports (55%)

### Código existente
- `features/reports/ui/ReportsScreen.kt` — Report type tabs, card list
- `features/reports/ui/ReportsViewModel.kt` — Generate with Gemma + fallback template

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Export/share reports** | Importante | `ReportsScreen.kt`, `ReportsViewModel.kt` | "Share" button per report. Generate markdown/text. Use `Intent.ACTION_SEND` com `text/plain`. |
| 2 | **Charts/visualizations** | Importante | `ReportsScreen.kt`, novo `ChartComposables.kt` | Parse `contentJson` (category counts, action stats). Bar chart para categorias. Line chart para atividade ao longo do tempo. Usar Compose Canvas ou library como `Vico`. |
| 3 | **Report detail screen** | Nice-to-have | Nova `ReportDetailScreen.kt` | Drill-down: full markdown content, memory list for period, copy to clipboard. |
| 4 | **Trend analysis** | Nice-to-have | `ReportsViewModel.kt` | Compare current period vs previous. Show "up/down" arrows. Gemma prompt for trend insights. |

---

## F20 — Android Widgets (40%)

### Código existente
- `widget/QuickCaptureWidget.kt` — Text + Voice capture buttons
- `res/layout/widget_quick_capture.xml` — Layout
- `res/xml/widget_quick_capture_info.xml` — Widget metadata

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Today Widget** | Importante | Novo `TodayWidget.kt`, `TodayWidgetService.kt`, layout XML, info XML, manifest | `AppWidgetProvider` + `RemoteViewsService` para lista. Query `MemoryDao.observeByDateRange(todayStart, todayEnd)`. Show memory titles/categories. Tap → MemoryDetail. |
| 2 | **Recent Memories Widget** | Importante | Novo `RecentWidget.kt`, similar ao Today | Últimas 5 memórias. `RemoteViewsService` com `MemoryDao.observeRecent(5)`. |
| 3 | **Widget configuration** | Nice-to-have | Novo `WidgetConfigActivity.kt` | `android:configure` attribute. User picks: widget type, theme, max items. Save prefs per `appWidgetId`. |

---

## F21 — Meeting Mode (50%)

### Código existente
- `features/meeting/ui/MeetingViewModel.kt` — 30s chunk recording, Whisper per chunk
- `features/meeting/ui/MeetingScreen.kt` — Record/stop/processing UI
- Combined transcript → memory + unified analysis

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Speaker diarization** | Crítico | Novo `DiarizationEngine.kt`, `MeetingViewModel.kt` | Opção A: pyannote ONNX model on-device (complexo). Opção B: Heurística simples (volume/pause-based speaker turns). Opção C: Cloud API. Salvar `speakersJson` real em vez de placeholder. |
| 2 | **Meeting naming/tags** | Importante | `MeetingScreen.kt`, `MeetingViewModel.kt` | TextField para meeting title antes/durante recording. Tags (project, team). Salvar como metadata no Memory. |
| 3 | **Dedicated AI meeting summary** | Importante | `MeetingViewModel.kt` | Após transcrição completa: prompt Gemma com "Summarize this meeting: key decisions, action items, participants". Structured output. |
| 4 | **Explicit action items extraction** | Importante | `MeetingViewModel.kt` | Prompt dedicado: "List all action items with assignee and deadline". Parse e salvar como `ActionItemEntity`. |
| 5 | **Remove placeholder speakers** | Crítico | `MeetingViewModel.kt` linha 297-298 | `meetingSpeakers = """["Speaker A","Speaker B"]"""` é hardcoded fake data. Remover ou deixar null até diarization real. |

---

## F22 — Bulk Import (60%)

### Código existente
- `features/bulkimport/ui/BulkImportViewModel.kt` — Split by separator, save loop
- `features/bulkimport/ui/BulkImportScreen.kt` — Paste text, separator picker, preview

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Editable preview** | Importante | `BulkImportScreen.kt` | Cada item em LazyColumn com `TextField` editável. Delete button per item. "Add item" button. |
| 2 | **Full preview (not just 5)** | Nice-to-have | `BulkImportScreen.kt` linha 137 | Remover `take(5)`. Usar `LazyColumn` com virtualização para all items. Show count badge. |
| 3 | **Pre-import categorization** | Nice-to-have | `BulkImportViewModel.kt` | Opcionalmente rodar `GemmaAiAnalysisEngine` no primeiro item como preview. Show predicted category chip per item. |
| 4 | **More separators** | Nice-to-have | `BulkImportViewModel.kt` | CSV parser, custom regex input, tab delimiter, BOM detection. |

---

## F23 — Processing Notifications (70%)

### Código existente
- `core/notification/NotificationHelper.kt` — 4 channels, foreground, processing complete, reminder, download
- Deep link via `memoryai://memory/{id}`

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Notification grouping** | Importante | `NotificationHelper.kt` | `setGroup("analysis_group")` em cada notification. Summary notification com `setGroupSummary(true)`. Collapse: "5 memories processed". |
| 2 | **Action buttons** | Nice-to-have | `NotificationHelper.kt`, novo `NotificationActionReceiver.kt` | `addAction("Retry", retryPendingIntent)` para failures. `addAction("View", viewPendingIntent)` como alternativa ao content tap. |
| 3 | **Channel descriptions** | Nice-to-have | `NotificationHelper.kt` | Adicionar `.setDescription()` em cada `NotificationChannel` para melhor UX nas Settings do Android. |

---

## F24 — Location Tagging (45%)

### Código existente
- `core/location/LocationProvider.kt` — FusedLocation + Geocoder reverse geocode
- `features/feed/ui/FeedViewModel.kt` linhas 133-151 — Attach on text/photo capture
- `features/detail/ui/MemoryDetailScreen.kt` linhas 438-447 — Location name display

### O que falta

| # | Item | Prioridade | Arquivo(s) a Modificar | Detalhes Técnicos |
|---|------|-----------|------------------------|-------------------|
| 1 | **Manual location set/edit** | Importante | `MemoryDetailScreen.kt`, `MemoryDetailViewModel.kt`, `MemoryDao.kt` | "Edit Location" button → search field usando `Geocoder.getFromLocationName()`. Update lat/lon/name. Ou tap on map to set pin. |
| 2 | **Map view** | Importante | `MemoryDetailScreen.kt`, dependência `maps-compose` | Google Maps Compose SDK. Pin na localização da memória. "Open in Maps" intent fallback. |
| 3 | **Location-based search** | Importante | `SearchViewModel.kt`, `MemoryDao.kt` | "Near me" filter: get current location, query `WHERE ABS(latitude - :lat) < :delta AND ABS(longitude - :lon) < :delta`. Ou Haversine formula em RawQuery. |
| 4 | **Geocoder reliability** | Nice-to-have | `LocationProvider.kt` | Android 13+ async `Geocoder` API. Timeout handling. Fallback se `Geocoder.isPresent() == false`. Cache de resultados. |

---

## SYS — Sistema e Infraestrutura

### UC-SYS-01: AI Onboarding

| # | Item | Prioridade | Arquivo(s) | Detalhes |
|---|------|-----------|------------|---------|
| 1 | **Skip persistence** | P0 | `MainActivity.kt` linhas 66-86, `UserPreferences.kt` | `UserPreferences.onboardingCompleted` existe mas **nunca é lido/escrito**. Na `onSkip`: `userPreferences.updateOnboardingCompleted(true)`. No `MainActivity.hasRequiredModels()`: `return hasModels \|\| onboardingCompleted`. |
| 2 | **Wi-Fi enforcement option** | P1 | `DownloadWorkManager.kt` linha 30, `AiSetupViewModel.kt` | Opção: quando não Wi-Fi, mostrar dialog "Download using mobile data?" com confirm/deny. Ou mudar constraint para `NetworkType.UNMETERED` com fallback. |
| 3 | **Fix observeForever leak** | P1 | `AiSetupViewModel.kt` linhas 117-158 | Guardar referência ao Observer. No `onCleared()`: `liveData.removeObserver(observer)`. Ou usar `asFlow()` do LiveData-KTX. |

### UC-SYS-02: AI Pipeline

| # | Item | Prioridade | Arquivo(s) | Detalhes |
|---|------|-----------|------------|---------|
| 4 | **Embedding step** | P1 | `PipelineOrchestrator.kt`, novo `EmbeddingWorker.kt` | Adicionar terceiro worker na chain: Analysis → Chains → Embedding. |
| 5 | **UserPreferences no worker** | P1 | `UnifiedAnalysisWorker.kt` | Campo injetado mas nunca usado. Ler `processingMode` para escolher profile (quality=FULL_ANALYZE, fast=FAST_CLASSIFY sempre). |

### UC-SYS-05: Quality vs Fast

| # | Item | Prioridade | Arquivo(s) | Detalhes |
|---|------|-----------|------------|---------|
| 6 | **UI toggle** | P1 | `SettingsScreen.kt`, `SettingsViewModel.kt` | Switch "Processing Mode: Quality / Fast". Chamar `userPreferences.updateProcessingMode()`. |
| 7 | **Engine reads setting** | P1 | `GemmaAiAnalysisEngine.kt`, `GemmaTaskProfile.kt` | Injetar `UserPreferences`. Se fast: sempre `FAST_CLASSIFY`. Se quality: usar `forTextLength()` atual. |

### Error Handling & Observability

| # | Item | Prioridade | Arquivo(s) | Detalhes |
|---|------|-----------|------------|---------|
| 8 | **Crash reporting** | P1 | `build.gradle.kts`, `MemoryAiApp.kt` | Integrar Firebase Crashlytics ou Sentry. Inicializar no `onCreate()`. Privacy: não enviar texto de memórias. |
| 9 | **Worker retry limits** | P2 | `UnifiedAnalysisWorker.kt` | Outer catch: se `runAttemptCount >= 3`, `Result.failure()` em vez de eternal retry. |

### Performance

| # | Item | Prioridade | Arquivo(s) | Detalhes |
|---|------|-----------|------------|---------|
| 10 | **Chain detection O(n²)** | P1 | `ChainDetectionWorker.kt` | Pré-carregar `Map<memoryId, List<Person>>` e `Map<memoryId, List<Entity>>` em batch. Filtrar candidatos por category primeiro. Limit a últimas 100 memórias em vez de all. |

---

## Backlog Priorizado

### Crítico (deve ser feito para o app funcionar corretamente)

1. **F03** — Review screen antes de salvar split (Stream Splitting UX)
2. **F06** — Restore from backup
3. **F07** — Follow-up suggestions persistência + UI
4. **F08** — Memory previews on day tap no calendário
5. **F13** — Edit person details + manual link
6. **F14** — Exact-time alarms + user-defined reminders
7. **F15** — Superseded badge + access to archived memories
8. **F18** — Voice recording na photo sheet OU remover placeholder
9. **F21** — Remover placeholder speakers fake
10. **SYS** — Skip onboarding persistence (P0 bug)
11. **F01** — Permission denial UX

### Importante (feature significativamente incompleta)

12. **F10** — Embedding model + vector storage + search (maior esforço)
13. **F14** — Done/Snooze actions + reminders list screen
14. **F04** — Manual re-categorize + confidence UI
15. **F05** — Search history + date range filter
16. **F09** — Entity editing + linking global
17. **F11** — User create/edit chains
18. **F12** — Conversation persistence + rich citations
19. **F13** — Fix PersonDetailViewModel bug
20. **F15** — Conflicts resolution UI
21. **F16** — Gemma no scheduled digest worker
22. **F17** — URL preview + SEND_MULTIPLE
23. **F18** — CameraX + OCR visible no detalhe
24. **F19** — Export reports + charts
25. **F20** — Today + Recent widgets
26. **F21** — Meeting naming + AI summary + action extraction
27. **F24** — Manual location + map view + geo search
28. **SYS** — Quality vs Fast UI + engine integration
29. **SYS** — Chain detection performance (O(n²) fix)
30. **SYS** — Crash reporting

### Nice-to-have (polish e completude)

31. **F01** — Silence tuning em settings
32. **F02** — Rich text / markdown + undo
33. **F03** — Manual split
34. **F05** — Sort options + autocomplete
35. **F06** — Incremental + cloud backup
36. **F08** — Week view
37. **F09** — Phone/email entities + span positions
38. **F11** — Chains explorer screen
39. **F16** — Rich rendering + deep links no digest
40. **F17** — Location on shared media
41. **F19** — Trend analysis
42. **F20** — Widget configuration
43. **F22** — Pre-import categorization + more separators
44. **F23** — Notification grouping + action buttons
45. **F24** — Geocoder async fallback

---

## Estimativa de Esforço Total

| Tier | Items | Esforço Estimado |
|------|-------|-----------------|
| Crítico | 11 | ~40-60h dev |
| Importante | 19 | ~80-120h dev |
| Nice-to-have | 15 | ~40-60h dev |
| **Total** | **45** | **~160-240h dev** |

**Nota:** F10 (Semantic Search) sozinho representa ~30-40h pelo embedding model integration + vector storage. F21 (Meeting diarization) pode ser ~20-30h dependendo da abordagem (heurística vs modelo real).

---

*Este documento deve ser usado como referência canônica para qualquer implementação futura. Todos os caminhos de arquivo, números de linha, e detalhes técnicos são baseados no código em 2026-04-27.*
