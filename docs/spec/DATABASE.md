# Memory AI — Database Schema

**Version:** 6.0 (Memory Titles + Daily Insights)
**Date:** 2026-04-29
**Engine:** SQLite via Room (Android)

---

## 1. Entity-Relationship Overview

```
memories ←──────── entities
    │                  │
    ├── memory_people ─┼── people
    │                  │
    ├── memory_tags ───┼── tags
    │                  │
    ├── memory_chains ─┘
    │
    ├── timeline_events
    │
    ├── action_items
    │
    ├── capture_sessions
    │     │
    │     └── memories (parent_session_id FK)
    └── meeting_chunks (F21)

Standalone:
  weekly_digests
  reports (F19)
  daily_insights
  ai_processing_log
  user_settings
  sync_queue
  memory_fts (FTS5 virtual table)
```

---

## 2. Table Definitions

### 2.1 memories

The core table. Every captured thought is a row here.

```sql
CREATE TABLE memories (
    id                TEXT PRIMARY KEY NOT NULL,  -- UUID v4
    parent_session_id TEXT REFERENCES capture_sessions(id),

    -- Content
    raw_text          TEXT NOT NULL,              -- Original transcription
    processed_text    TEXT,                       -- Cleaned/enhanced text
    title             TEXT NOT NULL DEFAULT '',   -- Short deterministic/user-visible title
    
    -- Classification
    category          TEXT NOT NULL DEFAULT 'general',
    category_confidence REAL DEFAULT 0.0,        -- 0.0 to 1.0
    secondary_category TEXT,                      -- If memory fits two categories
    
    -- Source
    source            TEXT NOT NULL DEFAULT 'voice', -- voice, text, share, photo
    source_app        TEXT,                       -- If shared from another app
    source_url        TEXT,                       -- If shared URL
    
    -- Status
    status            TEXT NOT NULL DEFAULT 'active', -- active, archived, superseded
    superseded_by     TEXT REFERENCES memories(id),
    
    -- Meaning Engine output
    intent            TEXT,                       -- DO_SOMETHING, REMEMBER_INFO, etc.
    urgency           TEXT DEFAULT 'none',        -- high, medium, low, none
    sentiment         TEXT,                       -- positive, negative, neutral, anxious, excited
    has_actions       INTEGER NOT NULL DEFAULT 0, -- boolean: 1 if actions detected
    
    -- Media
    audio_path        TEXT,                       -- Path to audio file
    audio_duration_ms INTEGER,                    -- Duration in milliseconds
    photo_path        TEXT,                       -- Path to photo file
    ocr_text          TEXT,                       -- OCR-extracted text from photo
    
    -- Search
    embedding         BLOB,                      -- Float[384-768] vector (EmbeddingGemma or MiniLM)
    
    -- Location (F24)
    latitude          REAL,                       -- GPS latitude at capture time
    longitude         REAL,                       -- GPS longitude at capture time
    location_accuracy REAL,                       -- GPS accuracy in meters
    location_name     TEXT,                       -- Reverse geocoded name ("Rua Augusta, SP")
    
    -- Meeting (F21)
    memory_type       TEXT NOT NULL DEFAULT 'standard', -- standard, meeting, import
    meeting_summary   TEXT,                       -- LLM-generated meeting summary
    meeting_speakers  TEXT,                       -- JSON array of speaker objects
    meeting_duration_min INTEGER,                 -- Meeting duration in minutes
    
    -- Processing
    processing_mode   TEXT DEFAULT 'quality',     -- quality, fast
    ai_model_used     TEXT,                       -- e.g. "gemma-4-e2b", "gemma-4-e4b"
    
    -- Sync (Pro)
    sync_status       TEXT DEFAULT 'local',       -- local, pending, synced
    cloud_id          TEXT,                       -- Server-side ID
    
    -- Timestamps
    created_at        INTEGER NOT NULL,           -- Unix epoch milliseconds
    updated_at        INTEGER NOT NULL,           -- Unix epoch milliseconds
    processed_at      INTEGER,                    -- When AI processing completed
    
    -- Soft delete
    deleted_at        INTEGER,                     -- NULL = not deleted
    
    -- AI Processing Status (for download flow)
    processing_status TEXT NOT NULL DEFAULT 'done'  -- done, pending_ai, processing, failed
);

-- Indexes
CREATE INDEX idx_memories_category ON memories(category);
CREATE INDEX idx_memories_status ON memories(status);
CREATE INDEX idx_memories_created ON memories(created_at DESC);
CREATE INDEX idx_memories_urgency ON memories(urgency);
CREATE INDEX idx_memories_has_actions ON memories(has_actions);
CREATE INDEX idx_memories_sync ON memories(sync_status);
CREATE INDEX idx_memories_parent ON memories(parent_session_id);
CREATE INDEX idx_memories_type ON memories(memory_type);
CREATE INDEX idx_memories_location ON memories(latitude, longitude);
CREATE INDEX idx_memories_processing ON memories(processing_status);
```

**Room Entity (Kotlin):**

```kotlin
@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey
    val id: String,
    
    @ColumnInfo(name = "parent_session_id")
    val parentSessionId: String? = null,
    
    @ColumnInfo(name = "raw_text")
    val rawText: String,
    
    @ColumnInfo(name = "processed_text")
    val processedText: String? = null,
    
    val title: String = "",

    val category: String = "general",
    
    @ColumnInfo(name = "category_confidence")
    val categoryConfidence: Float = 0f,
    
    @ColumnInfo(name = "secondary_category")
    val secondaryCategory: String? = null,
    
    val source: String = "voice",
    
    @ColumnInfo(name = "source_app")
    val sourceApp: String? = null,
    
    @ColumnInfo(name = "source_url")
    val sourceUrl: String? = null,
    
    val status: String = "active",
    
    @ColumnInfo(name = "superseded_by")
    val supersededBy: String? = null,
    
    val intent: String? = null,
    val urgency: String = "none",
    val sentiment: String? = null,
    
    @ColumnInfo(name = "has_actions")
    val hasActions: Boolean = false,
    
    @ColumnInfo(name = "audio_path")
    val audioPath: String? = null,
    
    @ColumnInfo(name = "audio_duration_ms")
    val audioDurationMs: Int? = null,
    
    @ColumnInfo(name = "photo_path")
    val photoPath: String? = null,
    
    @ColumnInfo(name = "ocr_text")
    val ocrText: String? = null,
    
    val embedding: ByteArray? = null,
    
    @ColumnInfo(name = "sync_status")
    val syncStatus: String = "local",
    
    @ColumnInfo(name = "cloud_id")
    val cloudId: String? = null,
    
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
    
    @ColumnInfo(name = "processed_at")
    val processedAt: Long? = null,
    
    @ColumnInfo(name = "deleted_at")
    val deletedAt: Long? = null,
    
    // Location (F24)
    val latitude: Double? = null,
    val longitude: Double? = null,
    @ColumnInfo(name = "location_accuracy")
    val locationAccuracy: Float? = null,
    @ColumnInfo(name = "location_name")
    val locationName: String? = null,
    
    // Meeting (F21)
    @ColumnInfo(name = "memory_type")
    val memoryType: String = "standard",
    @ColumnInfo(name = "meeting_summary")
    val meetingSummary: String? = null,
    @ColumnInfo(name = "meeting_speakers")
    val meetingSpeakers: String? = null,
    @ColumnInfo(name = "meeting_duration_min")
    val meetingDurationMin: Int? = null,
    
    // Processing
    @ColumnInfo(name = "processing_mode")
    val processingMode: String = "quality",
    @ColumnInfo(name = "ai_model_used")
    val aiModelUsed: String? = null,
    
    // Processing status for AI download flow
    @ColumnInfo(name = "processing_status")
    val processingStatus: String = "done"
)
```

### 2.2 entities

Extracted entities (people, places, amounts, etc.) from memories.

```sql
CREATE TABLE entities (
    id          TEXT PRIMARY KEY NOT NULL,
    memory_id   TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    type        TEXT NOT NULL,        -- person, place, amount, date, product, organization, phone, email
    value       TEXT NOT NULL,        -- Raw extracted text
    normalized  TEXT,                 -- Standardized form (e.g., phone normalized to digits)
    start_pos   INTEGER,             -- Character position in raw_text (start)
    end_pos     INTEGER,             -- Character position in raw_text (end)
    confidence  REAL DEFAULT 1.0,    -- Extraction confidence
    created_at  INTEGER NOT NULL
);

CREATE INDEX idx_entities_memory ON entities(memory_id);
CREATE INDEX idx_entities_type ON entities(type);
CREATE INDEX idx_entities_value ON entities(value);
```

### 2.3 people

Known people extracted from memories. Auto-created from entity extraction, refined by user.

```sql
CREATE TABLE people (
    id           TEXT PRIMARY KEY NOT NULL,
    name         TEXT NOT NULL,
    aliases      TEXT,                -- JSON array: ["Ana", "my sister", "irmã"]
    relationship TEXT,                -- sister, colleague, doctor, friend, boss, etc.
    photo_uri    TEXT,                -- Optional contact photo
    notes        TEXT,                -- User's notes about this person
    memory_count INTEGER DEFAULT 0,  -- Denormalized count for sorting
    created_at   INTEGER NOT NULL,
    updated_at   INTEGER NOT NULL
);

CREATE INDEX idx_people_name ON people(name);
CREATE INDEX idx_people_memory_count ON people(memory_count DESC);
```

### 2.4 memory_people

Junction table linking memories to people.

```sql
CREATE TABLE memory_people (
    memory_id TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    person_id TEXT NOT NULL REFERENCES people(id) ON DELETE CASCADE,
    role      TEXT,                   -- mentioned, about, assigned_to, waiting_on
    PRIMARY KEY (memory_id, person_id)
);

CREATE INDEX idx_mp_person ON memory_people(person_id);
```

### 2.5 action_items

Actionable items extracted by the Meaning Engine. One memory can have multiple actions.

```sql
CREATE TABLE action_items (
    id          TEXT PRIMARY KEY NOT NULL,
    memory_id   TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    text        TEXT NOT NULL,        -- "Call the dentist"
    status      TEXT NOT NULL DEFAULT 'pending', -- pending, in_progress, done, cancelled, waiting
    waiting_on  TEXT,                 -- Person name if status = waiting
    due_date    INTEGER,             -- Unix epoch ms (from Time Intelligence)
    completed_at INTEGER,            -- When marked done
    created_at  INTEGER NOT NULL,
    updated_at  INTEGER NOT NULL
);

CREATE INDEX idx_actions_memory ON action_items(memory_id);
CREATE INDEX idx_actions_status ON action_items(status);
CREATE INDEX idx_actions_due ON action_items(due_date);
```

### 2.6 timeline_events

Calendar entries created by Time Intelligence.

```sql
CREATE TABLE timeline_events (
    id              TEXT PRIMARY KEY NOT NULL,
    memory_id       TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    title           TEXT NOT NULL,
    event_date      INTEGER NOT NULL,  -- Unix epoch ms
    event_end_date  INTEGER,           -- Optional end time
    is_all_day      INTEGER NOT NULL DEFAULT 1, -- boolean
    reminder_offset INTEGER,           -- Minutes before to remind (-1440 = 1 day before)
    reminder_sent   INTEGER NOT NULL DEFAULT 0, -- boolean
    status          TEXT NOT NULL DEFAULT 'upcoming', -- upcoming, today, past, done
    created_at      INTEGER NOT NULL
);

CREATE INDEX idx_timeline_date ON timeline_events(event_date);
CREATE INDEX idx_timeline_status ON timeline_events(status);
CREATE INDEX idx_timeline_reminder ON timeline_events(reminder_sent, event_date);
```

### 2.7 memory_chains

Relationships between memories (auto-detected).

```sql
CREATE TABLE memory_chains (
    id                TEXT PRIMARY KEY NOT NULL,
    memory_a_id       TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    memory_b_id       TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    relationship_type TEXT NOT NULL,    -- related, conflicts, updates, follows_up, pattern
    confidence        REAL NOT NULL,    -- 0.0 to 1.0
    description       TEXT,            -- "Both mention Ana's birthday"
    created_at        INTEGER NOT NULL
);

CREATE INDEX idx_chains_a ON memory_chains(memory_a_id);
CREATE INDEX idx_chains_b ON memory_chains(memory_b_id);
CREATE UNIQUE INDEX idx_chains_pair ON memory_chains(memory_a_id, memory_b_id);
```

### 2.8 tags

User-defined and AI-generated tags.

```sql
CREATE TABLE tags (
    id   TEXT PRIMARY KEY NOT NULL,
    name TEXT NOT NULL UNIQUE
);

CREATE TABLE memory_tags (
    memory_id TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    tag_id    TEXT NOT NULL REFERENCES tags(id) ON DELETE CASCADE,
    PRIMARY KEY (memory_id, tag_id)
);

CREATE INDEX idx_mt_tag ON memory_tags(tag_id);
```

### 2.9 capture_sessions

Groups memories that were split from a single recording.

```sql
CREATE TABLE capture_sessions (
    id           TEXT PRIMARY KEY NOT NULL,
    mode         TEXT NOT NULL,        -- quick, extended, meeting
    audio_path   TEXT,                 -- Path to original full recording
    duration_ms  INTEGER,
    memory_count INTEGER DEFAULT 0,   -- How many memories were split
    created_at   INTEGER NOT NULL
);
```

### 2.10 weekly_digests

Generated weekly summaries.

```sql
CREATE TABLE weekly_digests (
    id          TEXT PRIMARY KEY NOT NULL,
    week_start  INTEGER NOT NULL,     -- Monday 00:00 UTC
    week_end    INTEGER NOT NULL,     -- Sunday 23:59 UTC
    content     TEXT NOT NULL,        -- Markdown content
    stats_json  TEXT,                 -- JSON with counts and metrics
    created_at  INTEGER NOT NULL
);

CREATE INDEX idx_digest_week ON weekly_digests(week_start DESC);
```

### 2.11 sync_queue (Pro)

Queue of local changes to push to cloud.

```sql
CREATE TABLE sync_queue (
    id          TEXT PRIMARY KEY NOT NULL,
    entity_type TEXT NOT NULL,        -- memory, entity, person, action_item, etc.
    entity_id   TEXT NOT NULL,
    operation   TEXT NOT NULL,        -- insert, update, delete
    payload     TEXT NOT NULL,        -- JSON of the change
    status      TEXT NOT NULL DEFAULT 'pending', -- pending, syncing, synced, failed
    retry_count INTEGER DEFAULT 0,
    created_at  INTEGER NOT NULL,
    synced_at   INTEGER
);

CREATE INDEX idx_sync_status ON sync_queue(status);
```

### 2.12 user_settings

Key-value settings store (supplement to DataStore for complex settings).

```sql
CREATE TABLE user_settings (
    key   TEXT PRIMARY KEY NOT NULL,
    value TEXT NOT NULL
);
```

### 2.13 meeting_chunks (F21)

Progressive processing chunks for meeting recordings.

```sql
CREATE TABLE meeting_chunks (
    id              TEXT PRIMARY KEY NOT NULL,
    meeting_id      TEXT NOT NULL REFERENCES memories(id) ON DELETE CASCADE,
    chunk_index     INTEGER NOT NULL,            -- 0, 1, 2, ...
    audio_path      TEXT NOT NULL,                -- Path to chunk audio file
    duration_ms     INTEGER NOT NULL,
    transcript      TEXT,                         -- Transcription of this chunk
    speakers_json   TEXT,                         -- JSON: detected speakers in this chunk
    processing_status TEXT NOT NULL DEFAULT 'pending', -- pending, processing, done, failed
    processed_at    INTEGER,
    created_at      INTEGER NOT NULL
);

CREATE INDEX idx_chunks_meeting ON meeting_chunks(meeting_id, chunk_index);
CREATE INDEX idx_chunks_status ON meeting_chunks(processing_status);
```

### 2.14 reports (F19)

Generated on-demand and weekly reports.

```sql
CREATE TABLE reports (
    id              TEXT PRIMARY KEY NOT NULL,
    report_type     TEXT NOT NULL,               -- weekly, daily, monthly, custom
    period_start    INTEGER NOT NULL,            -- Unix epoch ms
    period_end      INTEGER NOT NULL,            -- Unix epoch ms
    title           TEXT NOT NULL,               -- "Week of April 21-25"
    content_json    TEXT NOT NULL,               -- Full report JSON (sections, insights)
    summary         TEXT,                        -- Executive summary text
    memory_count    INTEGER NOT NULL DEFAULT 0,  -- How many memories in this report
    created_at      INTEGER NOT NULL
);

CREATE INDEX idx_reports_type ON reports(report_type);
CREATE INDEX idx_reports_period ON reports(period_start DESC);
```

### 2.15 daily_insights

Persisted cards generated for the Daily Insights/feed cache. `source_memory_ids_json` stores the contributing memory ids as JSON; freshness is governed by `input_signature`, `memory_count`, `latest_memory_updated_at`, `stale_after_at`, and `expires_at`.

```sql
CREATE TABLE daily_insights (
    id                       TEXT PRIMARY KEY NOT NULL,
    batch_id                 TEXT NOT NULL,
    cycle_key                TEXT NOT NULL,       -- e.g. local date or feed cycle key
    rank                     INTEGER NOT NULL,
    title                    TEXT NOT NULL,
    body                     TEXT NOT NULL,
    action_label             TEXT,
    source_memory_ids_json   TEXT NOT NULL,
    input_signature          TEXT NOT NULL,
    memory_count             INTEGER NOT NULL,
    latest_memory_updated_at INTEGER NOT NULL,
    generated_at             INTEGER NOT NULL,
    stale_after_at           INTEGER NOT NULL,
    expires_at               INTEGER NOT NULL,
    dismissed_at             INTEGER
);

CREATE INDEX index_daily_insights_batch_id ON daily_insights(batch_id);
CREATE INDEX index_daily_insights_cycle_key_rank ON daily_insights(cycle_key, rank);
CREATE INDEX index_daily_insights_generated_at ON daily_insights(generated_at DESC);
CREATE INDEX index_daily_insights_expires_at ON daily_insights(expires_at);
CREATE INDEX index_daily_insights_dismissed_at ON daily_insights(dismissed_at);
```

### 2.16 ai_processing_log

Tracks AI model usage for debugging and optimization.

```sql
CREATE TABLE ai_processing_log (
    id              TEXT PRIMARY KEY NOT NULL,
    memory_id       TEXT REFERENCES memories(id) ON DELETE SET NULL,
    model_used      TEXT NOT NULL,               -- "gemma-4-e2b", "gemma-4-e4b", "cloud-groq"
    prompt_type     TEXT NOT NULL,               -- "unified_analysis", "meeting_chunk", "report", "chat", "chain"
    input_tokens    INTEGER,                     -- Estimated input tokens
    output_tokens   INTEGER,                     -- Estimated output tokens
    inference_ms    INTEGER NOT NULL,            -- Processing time in ms
    success         INTEGER NOT NULL DEFAULT 1,  -- boolean
    error_message   TEXT,                        -- If failed
    created_at      INTEGER NOT NULL
);

CREATE INDEX idx_ai_log_model ON ai_processing_log(model_used);
CREATE INDEX idx_ai_log_type ON ai_processing_log(prompt_type);
CREATE INDEX idx_ai_log_memory ON ai_processing_log(memory_id);
```

---

## 3. FTS5 Virtual Table

Full-text search index mirroring memories.

```sql
CREATE VIRTUAL TABLE memory_fts USING fts5(
    title,
    raw_text,
    processed_text,
    ocr_text,
    content='memories',
    content_rowid='rowid',
    tokenize='unicode61 remove_diacritics 2'
);

-- Triggers to keep FTS in sync
CREATE TRIGGER memory_fts_insert AFTER INSERT ON memories BEGIN
    INSERT INTO memory_fts(rowid, title, raw_text, processed_text, ocr_text)
    VALUES (NEW.rowid, NEW.title, NEW.raw_text, NEW.processed_text, NEW.ocr_text);
END;

CREATE TRIGGER memory_fts_delete BEFORE DELETE ON memories BEGIN
    INSERT INTO memory_fts(memory_fts, rowid, title, raw_text, processed_text, ocr_text)
    VALUES ('delete', OLD.rowid, OLD.title, OLD.raw_text, OLD.processed_text, OLD.ocr_text);
END;

CREATE TRIGGER memory_fts_update AFTER UPDATE ON memories BEGIN
    INSERT INTO memory_fts(memory_fts, rowid, title, raw_text, processed_text, ocr_text)
    VALUES ('delete', OLD.rowid, OLD.title, OLD.raw_text, OLD.processed_text, OLD.ocr_text);
    INSERT INTO memory_fts(rowid, title, raw_text, processed_text, ocr_text)
    VALUES (NEW.rowid, NEW.title, NEW.raw_text, NEW.processed_text, NEW.ocr_text);
END;
```

---

## 4. Key Queries

### 4.1 Feed (Home Screen)

```sql
-- Recent memories, active only, newest first
SELECT * FROM memories
WHERE status = 'active' AND deleted_at IS NULL
ORDER BY created_at DESC
LIMIT 50 OFFSET :offset;
```

### 4.2 Full-Text Search

```sql
-- Keyword search with ranking
SELECT m.*,
       highlight(memory_fts, 0, '<b>', '</b>') AS highlighted_title,
       highlight(memory_fts, 1, '<b>', '</b>') AS highlighted_text
FROM memory_fts
JOIN memories m ON memory_fts.rowid = m.rowid
WHERE memory_fts MATCH :query
  AND m.status = 'active' AND m.deleted_at IS NULL
ORDER BY rank
LIMIT 30;
```

### 4.3 Today's Events

```sql
SELECT te.*, m.raw_text, m.category
FROM timeline_events te
JOIN memories m ON te.memory_id = m.id
WHERE te.event_date BETWEEN :startOfDay AND :endOfDay
  AND te.status != 'done'
ORDER BY te.event_date ASC;
```

### 4.4 Pending Actions

```sql
SELECT ai.*, m.raw_text, m.category
FROM action_items ai
JOIN memories m ON ai.memory_id = m.id
WHERE ai.status IN ('pending', 'in_progress', 'waiting')
ORDER BY
  CASE ai.status WHEN 'waiting' THEN 2 ELSE 1 END,
  ai.due_date ASC NULLS LAST,
  ai.created_at DESC;
```

### 4.5 Person's Memories

```sql
SELECT m.* FROM memories m
JOIN memory_people mp ON m.id = mp.memory_id
WHERE mp.person_id = :personId
  AND m.status = 'active' AND m.deleted_at IS NULL
ORDER BY m.created_at DESC;
```

### 4.6 Upcoming Reminders

```sql
SELECT te.*, m.raw_text
FROM timeline_events te
JOIN memories m ON te.memory_id = m.id
WHERE te.reminder_sent = 0
  AND te.status = 'upcoming'
  AND (te.event_date + te.reminder_offset * 60000) <= :now
ORDER BY te.event_date ASC;
```

### 4.7 Memory Chains

```sql
SELECT mc.*, 
  ma.raw_text AS text_a, ma.category AS cat_a,
  mb.raw_text AS text_b, mb.category AS cat_b
FROM memory_chains mc
JOIN memories ma ON mc.memory_a_id = ma.id
JOIN memories mb ON mc.memory_b_id = mb.id
WHERE mc.memory_a_id = :memoryId OR mc.memory_b_id = :memoryId
ORDER BY mc.confidence DESC;
```

---

## 5. Migration Strategy

### Rules

1. **Every schema change gets an explicit Migration** (never destructive in release)
2. Migration tests are mandatory (verify data preservation)
3. Version numbering is sequential (v1 → v2 → v3...)
4. Rollback plan: export data before migration via F06

### Migration Template

```kotlin
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE memories ADD COLUMN secondary_category TEXT")
    }
}
```

### Current Version (v6)

- v1: Foundation schema.
- v2: Added `capture_sessions.root_memory_id`.
- v3: Added hybrid AI routing columns and normalized local processing status.
- v4: Added `ai_processing_log.input_text` and `output_text`.
- v5: Added `ai_processing_log.request_json` and `response_json`.
- v6: Added `memories.title`, deterministic title backfill, `daily_insights`, and `title` in `memory_fts`.

---

## 6. Storage Estimates

| Scale | Memories | DB Size | Audio | Photos | Total |
|-------|----------|---------|-------|--------|-------|
| 100 memories | 100 | ~2 MB | ~10 MB | ~5 MB | ~17 MB |
| 1,000 memories | 1,000 | ~15 MB | ~100 MB | ~50 MB | ~165 MB |
| 10,000 memories | 10,000 | ~150 MB | ~1 GB | ~500 MB | ~1.65 GB |
| 50,000 memories | 50,000 | ~750 MB | ~5 GB | ~2.5 GB | ~8.25 GB |

**Note:** Embeddings are ~1.5KB per memory (384 floats × 4 bytes). At 50K memories, embeddings alone ≈ 75MB within the DB.

---

*This schema supports all 24 features defined in PRODUCT-SPEC.md. Every table maps to specific feature requirements.*
