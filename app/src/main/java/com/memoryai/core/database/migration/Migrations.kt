package com.memoryai.core.database.migration

import android.database.Cursor
import android.util.Log
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object Migrations {

    private const val TAG = "Migrations"
    private const val MAX_MEMORY_TITLE_LENGTH = 80

    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE capture_sessions ADD COLUMN root_memory_id TEXT")
        }
    }

    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN execution_target TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN routing_reason TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN provider_name TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN fallback_count INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN was_background INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN battery_state TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN network_state TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN task_type TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN user_mode TEXT")
            db.execSQL("UPDATE memories SET processing_status = 'processing_local' WHERE processing_status = 'processing'")
            Log.i(TAG, "Migration 2->3 complete: added hybrid AI columns + renamed processing status")
        }
    }

    val MIGRATION_3_4: Migration = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN input_text TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN output_text TEXT")
            Log.i(TAG, "Migration 3->4 complete: added input_text and output_text to ai_processing_log")
        }
    }

    val MIGRATION_4_5: Migration = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN request_json TEXT")
            db.execSQL("ALTER TABLE ai_processing_log ADD COLUMN response_json TEXT")
            Log.i(TAG, "Migration 4->5 complete: added request_json and response_json to ai_processing_log")
        }
    }

    val MIGRATION_5_6: Migration = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE memories ADD COLUMN title TEXT NOT NULL DEFAULT ''")
            backfillMemoryTitles(db)

            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS daily_insights (
                    id TEXT NOT NULL,
                    batch_id TEXT NOT NULL,
                    cycle_key TEXT NOT NULL,
                    rank INTEGER NOT NULL,
                    title TEXT NOT NULL,
                    body TEXT NOT NULL,
                    action_label TEXT,
                    source_memory_ids_json TEXT NOT NULL,
                    input_signature TEXT NOT NULL,
                    memory_count INTEGER NOT NULL,
                    latest_memory_updated_at INTEGER NOT NULL,
                    generated_at INTEGER NOT NULL,
                    stale_after_at INTEGER NOT NULL,
                    expires_at INTEGER NOT NULL,
                    dismissed_at INTEGER,
                    PRIMARY KEY(id)
                )
                """.trimIndent()
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_insights_batch_id ON daily_insights(batch_id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_insights_cycle_key_rank ON daily_insights(cycle_key, rank)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_insights_generated_at ON daily_insights(generated_at DESC)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_insights_expires_at ON daily_insights(expires_at)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_daily_insights_dismissed_at ON daily_insights(dismissed_at)")

            createOrRecreateFtsTable(db, rebuild = true)
            Log.i(TAG, "Migration 5->6 complete: added memory titles, daily insights, and title FTS")
        }
    }

    val ALL: Array<Migration> = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6
    )

    /**
     * FTS5 may not be available on all devices (depends on SQLite build flags).
     * Phase 3 will bundle a custom SQLite with FTS5 guaranteed.
     * For now, search uses LIKE queries (SearchDao) as a safe fallback.
     */
    fun createFtsTable(db: SupportSQLiteDatabase) {
        createOrRecreateFtsTable(db, rebuild = false)
    }

    private fun createOrRecreateFtsTable(db: SupportSQLiteDatabase, rebuild: Boolean) {
        try {
            db.execSQL("DROP TRIGGER IF EXISTS memory_fts_insert")
            db.execSQL("DROP TRIGGER IF EXISTS memory_fts_delete")
            db.execSQL("DROP TRIGGER IF EXISTS memory_fts_update")
            db.execSQL("DROP TABLE IF EXISTS memory_fts")

            db.execSQL(
                """
                CREATE VIRTUAL TABLE IF NOT EXISTS memory_fts USING fts5(
                    title,
                    raw_text,
                    processed_text,
                    ocr_text,
                    content='memories',
                    content_rowid='rowid',
                    tokenize='unicode61 remove_diacritics 2'
                )
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS memory_fts_insert AFTER INSERT ON memories BEGIN
                    INSERT INTO memory_fts(rowid, title, raw_text, processed_text, ocr_text)
                    VALUES (NEW.rowid, NEW.title, NEW.raw_text, NEW.processed_text, NEW.ocr_text);
                END
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS memory_fts_delete BEFORE DELETE ON memories BEGIN
                    INSERT INTO memory_fts(memory_fts, rowid, title, raw_text, processed_text, ocr_text)
                    VALUES ('delete', OLD.rowid, OLD.title, OLD.raw_text, OLD.processed_text, OLD.ocr_text);
                END
                """.trimIndent()
            )

            db.execSQL(
                """
                CREATE TRIGGER IF NOT EXISTS memory_fts_update AFTER UPDATE ON memories BEGIN
                    INSERT INTO memory_fts(memory_fts, rowid, title, raw_text, processed_text, ocr_text)
                    VALUES ('delete', OLD.rowid, OLD.title, OLD.raw_text, OLD.processed_text, OLD.ocr_text);
                    INSERT INTO memory_fts(rowid, title, raw_text, processed_text, ocr_text)
                    VALUES (NEW.rowid, NEW.title, NEW.raw_text, NEW.processed_text, NEW.ocr_text);
                END
                """.trimIndent()
            )
            if (rebuild) {
                db.execSQL("INSERT INTO memory_fts(memory_fts) VALUES('rebuild')")
            }
            Log.i(TAG, "FTS5 virtual table and triggers created successfully")
        } catch (e: Exception) {
            Log.w(TAG, "FTS5 not available on this device, falling back to LIKE search", e)
        }
    }

    private fun backfillMemoryTitles(db: SupportSQLiteDatabase) {
        val cursor = db.query("SELECT id, processed_text, raw_text, source FROM memories")
        val update = db.compileStatement("UPDATE memories SET title = ? WHERE id = ?")
        cursor.use {
            while (it.moveToNext()) {
                val id = it.stringOrNull("id") ?: continue
                val title = deriveMemoryTitle(
                    processedText = it.stringOrNull("processed_text"),
                    rawText = it.stringOrNull("raw_text"),
                    source = it.stringOrNull("source")
                )
                update.clearBindings()
                update.bindString(1, title)
                update.bindString(2, id)
                update.executeUpdateDelete()
            }
        }
    }

    private fun deriveMemoryTitle(processedText: String?, rawText: String?, source: String?): String {
        val preferredText = processedText?.takeUnless { it.isBlank() } ?: rawText.orEmpty()
        val normalized = normalizeWhitespace(preferredText)
        val clipped = normalized.take(MAX_MEMORY_TITLE_LENGTH).trimEnd()
        return clipped.ifEmpty { fallbackTitle(source) }
    }

    private fun normalizeWhitespace(value: String): String {
        val builder = StringBuilder(value.length)
        var pendingSpace = false
        for (char in value) {
            if (char.isWhitespace()) {
                if (builder.isNotEmpty()) {
                    pendingSpace = true
                }
            } else {
                if (pendingSpace) {
                    builder.append(' ')
                    pendingSpace = false
                }
                builder.append(char)
            }
        }
        return builder.toString()
    }

    private fun fallbackTitle(source: String?): String = when (source?.lowercase()) {
        "voice" -> "Voice memory"
        "text" -> "Text memory"
        "photo" -> "Photo memory"
        "share" -> "Shared memory"
        "memory" -> "Memory"
        else -> "Memory"
    }

    private fun Cursor.stringOrNull(columnName: String): String? {
        val index = getColumnIndexOrThrow(columnName)
        return if (isNull(index)) null else getString(index)
    }
}
