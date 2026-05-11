# Memory AI — Use Cases
**Version:** 1.0
**Date:** 2026-04-25
**Total Use Cases:** 138 (UC-01..UC-132 for features F01..F24, plus 6 system use cases)

This document lists implementation-ready use cases. States reference a normalized memory lifecycle: `DRAFT` → `QUEUED` → `PROCESSING` → `PROCESSED` (or `FAILED` / `PENDING_REVIEW`). `visibility` may be `LOCAL_ONLY` or `PRO_CLOUD_SYNC` when applicable.

**Category taxonomy (F04):** `Task`, `Idea`, `Person`, `Event`, `Health`, `Financial`, `Shopping`, `Location`, `Learning`, `General`.

---

## F01 — One-Tap Voice Capture

### UC-01: In-App One-Tap Voice Capture from Primary FAB
**Feature:** F01  
**Actor:** User  
**Preconditions:** App installed; user on home/memory canvas; microphone permission not permanently denied, or app can show rationale and request.  
**Main Flow:**
1. User taps the primary capture FAB.
2. App transitions to `CaptureActivity` in `STATE_RECORDING` with foreground service (if required by API level) and `AudioRecord` / `MediaRecorder` starts immediately.
3. Real-time partial transcript (**Whisper.cpp** streaming, 30s / 5s, when long/meeting) updates the preview text; waveform animates.
4. `silenceTimer` resets on each non-silent frame; if silence exceeds configured threshold (default 2000ms, range 1500–3000ms in settings), auto-stop is triggered.
5. On auto-stop, recording ends; `memory.state` becomes `QUEUED` with `audioPath` and `transcriptSnapshot`.
6. App shows brief `Processing` overlay, enqueues `WorkManager` chain (see UC-SYS-02), shows toast "Memory saved" with haptic, returns to previous surface within target `< 1s` after DB commit of row `id`.
**Alternative Flows:**
- A1: User taps **Done** before silence threshold — same as step 5–6 without waiting for timer.
- A2: User opens capture from a deep link (widget/shortcut) — `CaptureActivity` receives `source=intent` flag; on save, `provenance` includes `WIDGET` or `SHORTCUT`.
- A3: User is in `Quality Mode` (UC-SYS-05) — audio + Gemma path runs with higher `processingTier`; UI shows slightly longer "Processing" cap (configurable string, no blocking overlay > 2s for short clips).
**Postconditions:** A `Memory` row exists with `type=VOICE`, `state` in `{QUEUED, PROCESSING}`; audio file on disk; `createdAt` set; return stack restores prior task unless `FINISH_ON_SAVE` is set for one-shot shortcut.  
**Error Flows:**
- E1: Mic permission missing — show `Rationale` → system dialog; if denied, `state=BLOCKED` on capture and snackbar; record `permissionDeniedCount` for deferred tips.
- E2: Disk full — `save` fails; show error, keep recording buffer until user discards, do not claim saved.
- E3: Foreground service start blocked — fall back to in-app only capture with user-visible error (no background recording without consent).

### UC-02: One-Tap Capture from App Shortcut (No Interstitial)
**Feature:** F01  
**Actor:** User / System (launcher)  
**Preconditions:** App shortcut installed; `CaptureActivity` exported with `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TOP`.  
**Main Flow:**
1. Launcher starts `CaptureActivity` with `ACTION_CAPTURE_QUICK` and `noSplash=true`.
2. First frame renders recording UI; cold start should reach `STATE_RECORDING` within **500ms** p95.
3. Same recording/stop/save as UC-01. Activity finishes with `finish()` after success toast.  
**Alternative Flows:**  
- A1: First launch after install — if model not ready, still allow record (basic pipeline or queue-only); see UC-SYS-01.  
**Postconditions:** Same memory row as UC-01; previous task in recents is unchanged.  
**Error Flows:**  
- E1: If cold start > SLA, show minimal spinner **only** if recording cannot start; never block at splash.

### UC-03: Real-Time Transcript Preview While Recording
**Feature:** F01  
**Actor:** System / User  
**Preconditions:** `STATE_RECORDING`.  
**Main Flow:**
1. Partial hypotheses append to `previewTranscript` buffer; UI throttles at ~100–200ms to avoid jank.
2. On `stop`, final `previewTranscript` is committed as `sttPreliminary` before Gemma pass overwrites in pipeline.
3. If preview empty but audio length ≥ min (`≥ 0.5s` before discard rules), set `sttStatus=PENDING` and run audio-first transcription in worker.  
**Alternative Flows:**  
- A1: On-device only — network ASR is **not** used; preview uses Android APIs or on-device model per build.  
**Postconditions:** `Memory` stores both `sttPreliminary` and `bodyText` after pipeline completion.  
**Error Flows:**  
- E1: Preview service disconnects — show "Transcription pending" chip; set `sttStatus=RETRY_SCHEDULED`.

### UC-04: Configurable Silence Auto-Stop
**Feature:** F01  
**Actor:** System / User  
**Preconditions:** User adjusted silence in Settings (`silenceMs` in `[1500,3000]`).  
**Main Flow:**
1. Load `UserPrefs.silenceMs`.
2. VAD or amplitude threshold resets timer on sound above floor.
3. When timer fires, `stopRecording(SOURCE_AUTO_SILENCE)`.
4. `analytics: capture_auto_stop` with duration + silence value.  
**Postconditions:** Same as save path; `stopReason=SILENCE`.  
**Error Flows:**  
- E1: Very noisy environment — user may get premature stop; user can change threshold in Settings; offer one-tap "Longer pauses" preset.

### UC-05: Manual Stop and Immediate Save
**Feature:** F01  
**Actor:** User  
**Preconditions:** `STATE_RECORDING`.  
**Main Flow:**
1. User taps **Done** (or hardware equivalent if mapped).
2. `stopRecording(SOURCE_USER_DONE)`.
3. If duration `< minDuration` (0.5s) — go to E1. Else enqueue pipeline.  
**Postconditions:** `stopReason=USER`.  
**Error Flows:**  
- E1: Too short — no DB row; toast "Too short to save"; return to `STATE_IDLE` without queue.

### UC-06: Post-Record Processing and Success Feedback
**Feature:** F01  
**Actor:** System  
**Preconditions:** Audio saved; `Memory.state=QUEUED`.  
**Main Flow:**
1. Show non-blocking "Saving…" for ≤ 1s for short audio; WorkManager is authoritative.
2. On DB insert success, fire haptic `LIGHT`, toast "Memory saved ✓", optional subtle sound (respect DND — no sound if DND `no media`).
3. If `autoCloseOnSave=true` (shortcuts), `finish()`.  
**Postconditions:** User sees success even if `WORKER` still running extended analysis.  
**Error Flows:**  
- E1: DB write fails — show error; keep temp file path in `RecoveryStore` for retry.

### UC-07: Microphone Permission — First Ask, Denial, and Re-Denial
**Feature:** F01  
**Actor:** User / System  
**Preconditions:** No `RECORD_AUDIO` grant.  
**Main Flow:**
1. Show in-app card explaining on-device use; primary action **Allow**.
2. System permission dialog; on **Allow**, go to `STATE_RECORDING`.  
**Alternative Flows:**  
- A1: "Deny once" — show snackbar; capture stays disabled.  
- A2: "Don't ask again" — deep link to App Info; set `micLocked=true` in prefs; show dedicated empty state on FAB tap.  
**Postconditions:** `PermissionState` persisted.  
**Error Flows:**  
- E1: Revoked while recording — catch `SecurityException`, stop service safely, set memory `ABORTED`, prompt to re-grant.

### UC-08: Handle Very Long Continuous Recording
**Feature:** F01  
**Actor:** System / User  
**Preconditions:** User speaks past `softMaxDuration` (e.g. 5 minutes).  
**Main Flow:**
1. At `softMaxDuration`, show non-blocking banner: "Still going? For meetings, use Meeting Mode (F21)."
2. At `hardMaxDuration` (policy, e.g. 60m), must stop; save with `flags=TRUNCATED`.  
**Alternative Flows:**  
- A1: User taps "Switch to Meeting Mode" in banner — pre-fill `MeetingModeActivity` with current audio (if handoff supported) or start new session.  
**Postconditions:** Memory saved with `durationMs` and `stopReason=MAX_DURATION` if hard stop.  
**Error Flows:**  
- E1: Storage low mid-record — show warning; if critical, auto-stop and save partial with `INCOMPLETE` flag.

### UC-09: Foreground Service and Notification During Voice Capture
**Feature:** F01  
**Actor:** System  
**Preconditions:** Android version requires FGS for mic in background.  
**Main Flow:**
1. On record start, start `CaptureForegroundService` with type `microphone` (API 34+) or legacy equivalent.
2. Ongoing notification: "Listening…" with **Stop** action → `stopRecording(USER)`.
3. On stop, service tears down within 1s.  
**Postconditions:** No orphaned service; notification removed.  
**Error Flows:**  
- E1: FGS not permitted — do not start recording off-screen; pin user to `CaptureActivity` topmost.

### UC-10: STT or Pipeline Failure with Audio-Only Recovery
**Feature:** F01  
**Actor:** System / User  
**Preconditions:** `Memory` saved with `bodyText` empty and `audioPath` present.  
**Main Flow:**
1. Surface chip `Transcription pending` on card.
2. User taps **Retry** — enqueue `TranscribeOnlyWorker` with `audioPath` (respect offline — UC-SYS-06).
3. On success, replace text; re-run tail of pipeline.  
**Alternative Flows:**  
- A1: User **Play** audio — in-app `ExoPlayer` with scrubber, no share by default.  
**Postconditions:** `sttStatus=COMPLETE` and downstream workers receive text.  
**Error Flows:**  
- E1: Retry fails 3x — set `sttStatus=FAILED`, offer export of raw m4a for support.

---

## F02 — Text Capture

### UC-11: Create Memory from In-App Text Composer
**Feature:** F02  
**Actor:** User  
**Preconditions:** User on home canvas; `TextField` available.  
**Main Flow:**
1. User focuses bottom composer; keyboard opens; field empty.
2. User types text (multi-line, auto-expanding, max `maxTextChars` from config, e.g. 32k with scroll).
3. User taps **Save** or IME **Done** (if `singleLine` false, Save required).
4. App validates non-empty (after trim) — if ok, create `Memory` with `type=TEXT`, `rawInput`, `state=QUEUED`, **no** `audioPath`, **no** `Transcription` worker.
5. Enqueue `UnifiedAnalysisWorker` per UC-SYS-02 order (text path; no ≤30s audio transcribe; `transcription` marked `N/A` where not applicable).  
**Postconditions:** Row inserted; `createdAt=now()`.  
**Error Flows:**  
- E1: Empty/whitespace — inline error, no save.  
- E2: DB error — show retry with preserved text in in-memory `DraftStore`.

### UC-12: Autosave Draft and Restore on Crash
**Feature:** F02  
**Actor:** System / User  
**Preconditions:** User typed non-empty in composer, not yet saved.  
**Main Flow:**
1. `debounce(500ms)` write `localDraft` to DataStore/encrypted prefs scoped by `sessionId`.
2. On process death, on next launch, restore `resumeDraft` into composer and show "Restored unsent text" (dismiss).  
**Postconditions:** `DraftStore` cleared on successful save.  
**Error Flows:**  
- E1: If restore conflicts with new empty session, ask **Keep** / **Discard**.

### UC-13: Edit a Memory in `DRAFT` or `PENDING_REVIEW` Before heavy commitments
**Feature:** F02  
**Actor:** User  
**Preconditions:** Memory still editable policy (e.g. within 15 minutes or not yet `PROCESSED`).  
**Main Flow:**
1. User opens card → **Edit** if shown.
2. `EditScreen` loads `rawInput` and optional `bodyText` with conflict rule: editing always writes `rawInput` and sets `reprocessRequested=true` on next save.
3. Save enqueues re-run of affected workers.  
**Postconditions:** `version` increments; `lastEditedAt` set.  
**Error Flows:**  
- E1: Conflicting edit on another device (Pro) — use last-write-wins with banner.

### UC-14: Text-Only — Skip Audio Workers and Set Pipeline Flags
**Feature:** F02  
**Actor:** System  
**Preconditions:** `type=TEXT`.  
**Main Flow:**
1. Pipeline plan sets `STT: SKIP`, unified analysis for text, `EMBED: ON` via subsequent `EmbeddingWorker` (see UC-SYS-02).
2. `WorkContinuation` uses `UnifiedAnalysisWorker` text path (no separate `TranscribeOnlyWorker` in the default chain for pure text).  
**Postconditions:** Timestamps show faster first token than voice path.  
**Error Flows:**  
- E1: If `rawInput` only whitespace after normalization — hard stop at queue build.

### UC-15: Block Save When Over Storage Quota (Optional Tier Policy)
**Feature:** F02  
**Actor:** System  
**Preconditions:** Free plan exceeds soft quota of memories (product-defined).  
**Main Flow:**
1. Intercept save; show paywall or cleanup assistant (not in scope of UC detail — but error path defined).
2. If user continues after cleanup, re-attempt.  
**Postconditions:** Either saved or not; no half rows.  
**Error Flows:**  
- E1: User cancels paywall — composer retains text.

---

## F03 — Intelligent Stream Splitting

### UC-16: Automatic Split Proposal After Long Voice Capture
**Feature:** F03  
**Actor:** System  
**Preconditions:** Audio duration > `splitThreshold` (e.g. 2 minutes) or model confidence `shouldSplit>τ`.  
**Main Flow:**
1. `UnifiedAnalysisWorker` runs the split step after initial transcription + windowing; produces N segments with offsets and draft titles.
2. Memory `parentId` is null; create child candidates `C1..CN` in `PENDING_REVIEW` or single memory with `splitGroupId` per schema (implementation choice but consistent in DB).  
3. User notified via non-modal banner "We split this into 3 parts — review?".  
**Postconditions:** `splitState=REVIEW` on group.  
**Error Flows:**  
- E1: Splitter timeout — keep single memory; set `flags=SPLIT_FAILED`.

### UC-17: User Accepts All Proposed Splits
**Feature:** F03  
**Actor:** User  
**Preconditions:** `splitState=REVIEW`.  
**Main Flow:**
1. User opens review screen with timeline wave + segment boundaries.
2. User taps **Accept all**.
3. System persists N memories with ordered indices; original audio retained or split files per `FILE_POLICY` (ref `PROJECT-STRUCTURE`); each child is `QUEUED` for pipeline.
4. Parent hidden or soft-deleted per product rule; default **children visible**.  
**Postconditions:** `splitState=ACCEPTED`.  
**Error Flows:**  
- E1: One child fails media copy — rollback with user dialog.

### UC-18: User Merges Adjacent Segments
**Feature:** F03  
**Actor:** User  
**Preconditions:** `splitState=REVIEW`, segments A and B adjacent.  
**Main Flow:**
1. User multi-selects A+B → **Merge**.
2. Recompute single transcript; update offsets; re-queue worker once.
3. `splitState=MERGE_EDIT`.  
**Postconditions:** N-1 memories.  
**Error Flows:**  
- E1: Non-adjacent merge attempted — show error; require contiguous selection.

### UC-19: User Adjusts Segment Boundary Timecodes
**Feature:** F03  
**Actor:** User  
**Preconditions:** `splitState=REVIEW`.  
**Main Flow:**
1. User drags handles on mini waveform for boundary between A and B.
2. Re-transcribe affected windows only in **Fast** mode or full in **Quality** (UC-SYS-05) — show progress in worker.  
3. Reconstruct segments; validate min segment length.  
**Postconditions:** `splitState=BOUNDARY_EDITED`.  
**Error Flows:**  
- E1: Boundary would create < 0.5s segment — snap or reject.

### UC-20: Single-Topic — No Split When Model Says One Topic
**Feature:** F03  
**Actor:** System  
**Preconditions:** `shouldSplit=false` with high margin.  
**Main Flow:**
1. Skip review UI; mark `splitState=NONE`.
2. Continue normal `Memory` with `state=PROCESSED` at end.  
**Postconditions:** No child rows.  
**Error Flows:**  
- E1: False negative — user can run **Re-analyze** if exposed (ties to F07).

### UC-21: Partial Split Failure
**Feature:** F03  
**Actor:** System  
**Preconditions:** 3 segments, middle segment decode fails.  
**Main Flow:**
1. System marks that segment `FAILED` with `errorCode=MEDIA_READ`.
2. Offer **Retry segment**; successful siblings are `ACCEPTED_PARTIAL`.  
**Postconditions:** User-visible partial success state.  
**Error Flows:**  
- E1: Retry fails — user can **Merge** failed into neighbor as text note.

---

## F04 — Smart Auto-Categorization

### UC-22: System Assigns Primary Category on Process Completion
**Feature:** F04  
**Actor:** System  
**Preconditions:** `Memory` text available; categorization produced by `UnifiedAnalysisWorker` and stored by `StoreResultsWorker`.  
**Main Flow:**
1. Model returns top-1 and top-2 with probabilities; if top-1 < `τ_low`, set `categoryConfidence=LOW`.
2. Map to one of 10 slugs: `Task`, `Idea`, `Person`, `Event`, `Health`, `Financial`, `Shopping`, `Location`, `Learning`, `General` (default).
3. Persist `categoryPrimary` and optional `categorySecondary` (if product allows) — v1: **only primary**; if spec allows, keep secondary in JSON but **hidden** in UI.  
**Postconditions:** `Memory.categoryPrimary` set.  
**Error Flows:**  
- E1: Classifier OOM on device — retry once; on fail, `categoryPrimary=General`, `errorFlags=CATEGORY_DEGRADED`.

### UC-23: User Overrides Category on Memory Detail
**Feature:** F04  
**Actor:** User  
**Preconditions:** `Memory` open; user has read access.  
**Main Flow:**
1. User opens category menu (10 icons + names).
2. User selects `Learning`.
3. `categoryPrimary=Learning`, `userOverride=true`, do **not** auto-change later unless user taps **Reset to AI** (if exposed).
4. If embeddings depend on label for facets, optional `reindexRequest=true` (F10).  
**Postconditions:** `auditLog` entry `CATEGORY_SET`.  
**Error Flows:**  
- E1: Concurrent edit from cloud — see conflict in UC-14.

### UC-24: Filter List by One Category
**Feature:** F04  
**Actor:** User  
**Preconditions:** List screen exists.  
**Main Flow:**
1. User selects chip `Financial`.
2. SQL/Room filter `categoryPrimary=Financial` + sort; empty state for no rows.  
**Postconditions:** Filter persisted in `viewState` until cleared.  
**Error Flows:**  
- E1: Large data set slow — paged `PagingSource`.

### UC-25: Low-Confidence Category Banner
**Feature:** F04  
**Actor:** System / User  
**Preconditions:** `categoryConfidence=LOW`.  
**Main Flow:**
1. On detail, show banner "We are unsure of the category — pick one if you like."
2. Tapping **Pick** opens same menu as UC-23.  
3. Dismiss also sets `dismissedLowConfidenceCard=true` on memory.  
**Postconditions:** Banner hidden.  
**Error Flows:**  
- E1: None; offline identical.

### UC-26: Bulk Re-Categorize Search Results (Optional Power Feature)
**Feature:** F04  
**Actor:** User  
**Preconditions:** Multi-select in list.  
**Main Flow:**
1. User long-press → multi select some rows.
2. Taps `Set category` → `Person`.
3. For each, same writes as UC-23, batched in transaction, worker optional if needs re-embedding.  
**Postconditions:** N rows updated.  
**Error Flows:**  
- E1: Transaction too large — chunk by 200.

### UC-27: Block Invalid Category or Migration from Legacy Label
**Feature:** F04  
**Actor:** System  
**Preconditions:** DB migration with old `category` string.  
**Main Flow:**
1. Map old labels to new taxonomy; unknown map to `General` with `migratedFrom` tag.
2. If UI receives unknown, render `General` with small bug log in debug builds.  
**Postconditions:** Invariants: only 10 slugs.  
**Error Flows:**  
- E1: If remote config toggles a category off — not allowed; categories are static in v1.

---

## F05 — Full-Text + Semantic Search

### UC-28: Global Search with Hybrid Ranking
**Feature:** F05  
**Actor:** User  
**Preconditions:** At least 0 memories; FTS and embedding index (if build includes semantic) per architecture.  
**Main Flow:**
1. User types query in search field; `debounce(200ms)`.
2. `SearchRepository` builds SQL FTS over `bodyText`, `rawInput`, and entity fields.
3. If `semanticSearchEnabled`, blend keyword score `S_k` and vector score `S_v` with `α` from settings or fixed `0.5` in v1; rerank; return top 50, page 20.  
4. List shows title snippet + highlighted spans (limit highlight CPU).  
**Postconditions:** `searchSessionId` for analytics.  
**Error Flows:**  
- E1: If embeddings missing, fallback to FTS-only with banner "Semantic search will improve after on-device index finishes" (F10).

### UC-29: Search with Date Range Filter
**Feature:** F05  
**Actor:** User  
**Preconditions:** `createdAt` indexed.  
**Main Flow:**
1. User sets `from`, `to` in sheet; applies.
2. Query intersection of text rank + time filter.  
**Postconditions:** `filters.dateRange` persisted in session.  
**Error Flows:**  
- E1: Inverted range — auto-swap; toast.

### UC-30: Search with Category + Text Query
**Feature:** F05 + F04  
**Actor:** User  
**Preconditions:** Category chip selected.  
**Main Flow:** Intersection filter `categoryPrimary` + `MATCH query`.  
**Postconditions:** Empty state "No results in this category" with action **Clear filter**.  
**Error Flows:**  
- E1: None.

### UC-31: Open Result with Hit Highlighting in Detail
**Feature:** F05  
**Actor:** User  
**Preconditions:** Result row selected.  
**Main Flow:**
1. Navigate to memory; pass `searchToken` for `ScrollTo` region.
2. `HighlightRenderer` underlines in-body hits; for audio, if timestamp map exists, jump.  
**Postconditions:** `fromSearch=true` extra cleared on exit.  
**Error Flows:**  
- E1: Memory deleted in background — `404` in-app; pop stack.

### UC-32: No Results and Query Relaxation
**Feature:** F05  
**Actor:** System / User  
**Preconditions:** Query non-empty, zero hits.  
**Main Flow:**
1. Suggest: remove date filter, clear category, try synonyms (optional small dictionary).
2. CTA: **Add as new memory** pre-filled with query text (F02 handoff).  
**Postconditions:** User either relaxes or creates.  
**Error Flows:**  
- E1: Index corrupted — `SearchDiagnosticWorker` to rebuild; show message.

### UC-33: Search History and Clear
**Feature:** F05  
**Actor:** User  
**Preconditions:** `SearchHistory` table (max 20).  
**Main Flow:** Store unique recent queries; user can clear in Privacy settings.  
**Postconditions:** `SearchHistory` empty.  
**Error Flows:**  
- E1: PII in history — treat as `LOCAL_ONLY`, never in cloud on Free.

---

## F06 — Export & Backup

### UC-34: Export All Data as JSON to User Storage
**Feature:** F06  
**Actor:** User / System(chooser)  
**Preconditions:** `SAF` permission; memories exist.  
**Main Flow:**
1. User chooses **Export JSON**; system folder picker.
2. Stream write `exportBundle` with `memories[]`, `entities`, `actions`, `settingsRedacted` (no secrets), `version`.
3. Show checksum file optional; on complete, success toast.  
**Postconditions:** `exportJobStatus=OK`.  
**Error Flows:**  
- E1: User cancels chooser — no-op.  
- E2: Out of space on volume — show bytes needed estimate.

### UC-35: Export as Plain Text Journal
**Feature:** F06  
**Actor:** User  
**Preconditions:** Same as UC-34.  
**Main Flow:** Concat with heading per day; stable sort by `createdAt`.  
**Postconditions:** `.txt` created.  
**Error Flows:**  
- E1: Character encoding — UTF-8 BOM optional for Windows; write UTF-8.

### UC-36: Pro Cloud Backup
**Feature:** F06  
**Actor:** User / System / Backend (stub)  
**Preconditions:** `Pro` entitlement; `cloudBackupEnabled=true`; user authenticated if required.  
**Main Flow:**
1. Schedule `CloudBackupWorker` (Wi-Fi only option).
2. Encrypt bundle client-side; upload with resumable parts; `backupVersion` increments.
3. On success, show last sync time.  
**Postconditions:** Remote manifest exists.  
**Error Flows:**  
- E1: Network offline — respect UC-SYS-06, queue; show pending.  
- E2: Auth expired — re-auth CTA.  
- E3: Quota on server — user-facing cap message.

### UC-37: Restore from Local JSON Backup
**Feature:** F06  
**Actor:** User  
**Preconditions:** User picks a prior export via SAF.  
**Main Flow:** Validate schema; dry-run; apply in transaction; offer **Merge** or **Replace** mode.
- **Replace** wipes `memories` after backup confirmation.
- **Merge** upsert by `clientUuid`.  
**Postconditions:** Rebuild FTS/embeddings.  
**Error Flows:**  
- E1: Schema mismatch — reject with file version line;  
- E2: Corrupt file — no partial apply.

### UC-38: Pro Restore from Cloud
**Feature:** F06  
**Actor:** User  
**Preconditions:** Pro; login valid.  
**Main Flow:** Download latest; decrypt; then same as UC-37 **Merge/Replace** path.  
**Postconditions:** `lastRestoreAt` set.  
**Error Flows:**  
- E1: ETag mismatch or partial file — re-download.  
- E2: Free user attempts — show upgrade.

### UC-39: Encrypted Local Export with Password
**Feature:** F06  
**Actor:** User  
**Preconditions:** User opts into encryption.  
**Main Flow:** KDF (Argon2id or strong PBKDF2), write `payload.enc`; store only salt with file; not app secret.  
**Postconditions:** User must re-enter on import.  
**Error Flows:**  
- E1: Wrong password on import — block; counter limit.

### UC-40: Export Selected Date Range Only
**Feature:** F06  
**Actor:** User  
**Preconditions:** `from`/`to` in sheet.  
**Main Flow:** Filter query before write; name file with range.  
**Postconditions:** Smaller file.  
**Error Flows:**  
- E1: Zero rows in range — confirm "Nothing to export".

---

## F07 — Meaning Engine

### UC-41: View Meaning Engine Output on Memory
**Feature:** F07  
**Actor:** User  
**Preconditions:** `state=PROCESSED` (or `PARTIAL` with flags).  
**Main Flow:** Display sections: `Intent`, `Suggested actions`, `Urgency` (0–1 or bucket), `Sentiment` (categorical or valence), `Follow-ups` list; all read-only by default.  
**Postconditions:** N/A.  
**Error Flows:**  
- E1: `PARTIAL` — show which fields missing with "Retry" (ties UC-46).

### UC-42: User Edits Extracted Meaning Fields
**Feature:** F07  
**Actor:** User  
**Preconditions:** `PROCESSED` (or `PARTIAL` where editable).  
**Main Flow:** Tap **Edit**; `Intent` text, list of action strings; on save, `userOverride=true` on each field, `reprocess=LIGHT` to refresh consistency (optional) or no-op if policy says trust user.  
**Postconditions:** `version++`.  
**Error Flows:**  
- E1: Validation: empty `Intent` allowed if user clears, set `fieldHidden=true` instead if policy disallows.

### UC-43: Urgency and Sentiment Recomputed After Edits
**Feature:** F07  
**Actor:** System  
**Preconditions:** User changed body text.  
**Main Flow:** If `body` changed, enqueue `MeaningRecalcWorker` in Fast; Quality path if user toggles (UC-SYS-05).  
**Postconditions:** `urgency` and `sentiment` updated.  
**Error Flows:**  
- E1: Worker OOM — mark `retry`.

### UC-44: Dismiss a Noisy Suggested Action
**Feature:** F07  
**Actor:** User  
**Main Flow:** Swipe to remove action chip; set `dismissedActionIds` JSON.  
**Postconditions:** Action removed from UI; if mirrored in F07 (action items from Meaning Engine), delete link or mark dismissed.  
**Error Flows:**  
- E1: None.

### UC-45: Engine Low Confidence — Unknown or Mixed Intent
**Feature:** F07  
**Actor:** System  
**Preconditions:** Model returns `UNSURE`.  
**Main Flow:** Show neutral copy; do not invent entities; do not auto-set calendar (F08) except explicit dates.  
**Postconditions:** `meaningConfidence=LOW`.  
**Error Flows:**  
- E1: N/A

### UC-46: Re-run Engine with Quality vs Fast Mode
**Feature:** F07 + F05/quality  
**Actor:** User  
**Preconditions:** User toggles global quality (UC-SYS-05) or per-memory **Re-analyze**.  
**Main Flow:** Enqueue with `tier=QUALITY` and longer timeout.  
**Postconditions:** `processingTier=QUALITY` in audit.  
**Error Flows:**  
- E1: On battery saver — prompt or downgrade with consent.

---

## F08 — Time Intelligence

### UC-47: Detect Dates, Times, and Relative Phrases
**Feature:** F08  
**Actor:** System  
**Preconditions:** `bodyText` present.  
**Main Flow:** Parse into structured `ProposedTime[]` with `kind` in `{ABSOLUTE, RELATIVE, RANGE}`; `tz=UserDefault`.  
**Postconditions:** Candidate rows in `proposals` with `id`.  
**Error Flows:**  
- E1: Ambiguous "next Friday" — store multiple interpretations; require user disambiguation in UC-50.

### UC-48: Create Calendar Event from Proposed Time
**Feature:** F08  
**Actor:** User / System(chooser)  
**Preconditions:** `ProposedTime` with confidence ≥ `τ`.  
**Main Flow:** User taps **Add to calendar**; launch `Intent.ACTION_INSERT` with `beginTime`/`endTime` prefilled.  
**Postconditions:** `status=EXPORTED`, `externalCalendar=EXPORT_ATTEMPTED` (app cannot know success without read permission, default unknown).  
**Error Flows:**  
- E1: No handler — prompt install calendar;  
- E2: Permission denied to insert — show error; keep proposal for retry.

### UC-49: Set Reminder for Proposed Time
**Feature:** F08 + F04/Alarm  
**Actor:** User  
**Preconditions:** User accepts proposal.  
**Main Flow:** Create `AlarmModel` and schedule (UC-SYS-04); `Memory` links to `reminderId`.  
**Postconditions:** OS alarm scheduled; idempotent.  
**Error Flows:**  
- E1: Exact alarm permission not granted (Android 12+) — deep link; create in-app nudge only (non-exact) if user chooses.

### UC-50: Dismiss or Edit All Proposals
**Feature:** F08  
**Actor:** User  
**Main Flow:** Dismiss all or edit datetime fields before any export.  
**Postconditions:** `proposals=EMPTY`.  
**Error Flows:**  
- E1: None

### UC-51: Timezone and DST Edges
**Feature:** F08  
**Actor:** System  
**Preconditions:** User travels; `tz` changes.  
**Main Flow:** Store UTC instants; render in local `zoneId`. Re-run display when zone changes.  
**Postconditions:** Alarms in UTC, OS handles localization.  
**Error Flows:**  
- E1: Spring forward missing hour — OS alarm behavior; we surface warning if `LocalDateTime` invalid.

### UC-52: All-Day Event vs Timed
**Feature:** F08  
**Actor:** User  
**Preconditions:** Parser marks `allday=true`.  
**Main Flow:** `Intent` extras use `allDay` flag; for reminders, 09:00 local if policy.  
**Postconditions:** `flags=ALLDAY`.  
**Error Flows:**  
- E1: None

---

## F09 — Entity Extraction

### UC-53: View Entity Chips (People, Places, Amounts, Products, Orgs)
**Feature:** F09  
**Actor:** User  
**Preconditions:** `UnifiedAnalysisWorker` has completed and NER/entity fields are persisted (F09).  
**Main Flow:** Render typed chips: `PERSON` (avatar placeholder), `PLACE`, `MONEY` (format with locale), `PRODUCT`, `ORG` with `confidence` color.  
**Postconditions:** None.  
**Error Flows:**  
- E1: Offensive token — if detected (optional filter), not rendered.

### UC-54: Entity Tap to Filter
**Feature:** F09 + F05  
**Actor:** User  
**Preconditions:** Chip tapped.  
**Main Flow:** Apply search filter by `entityId` (structured) or text fallback.  
**Postconditions:** Search screen shown.  
**Error Flows:**  
- E1: Entity deleted in DB but chip stale — re-fetch or hide.

### UC-55: User Corrects Entity Type or Span
**Feature:** F09  
**Actor:** User  
**Preconditions:** `Edit` on chip.  
**Main Flow:** Change type, adjust character span, save; re-link `entityRecord`.  
**Postconditions:** `userOverrideEntity=true`.  
**Error Flows:**  
- E1: Overlapping spans — merge policy or reject.

### UC-56: Merge Duplicate Person Entities
**Feature:** F09 + F13  
**Actor:** User  
**Preconditions:** Two `PERSON` with similar strings.  
**Main Flow:** System suggests merge; or user from People Hub triggers merge.  
**Postconditions:** All references to `B` re-point to `A`; B tombstoned.  
**Error Flows:**  
- E1: `transaction` failure — no partial; retry.

### UC-57: PII: Mask Money in Compact Views (Optional)
**Feature:** F09  
**Actor:** System  
**Preconditions:** `Settings.privacyMode=true`.  
**Main Flow:** In list, show `•••` for amounts; in detail, reveal on long-press.  
**Postconditions:** Screenshot still shows masked where applicable.  
**Error Flows:**  
- E1: User forgot mask — one tap reveal.

---

## F10 — Semantic (Vector) Search

### UC-58: "Find Similar" to This Memory
**Feature:** F10  
**Actor:** User  
**Preconditions:** Embedding exists.  
**Main Flow:** From overflow: **Find similar**; k-NN to top K with threshold; display list.  
**Postconditions:** `sessionSourceMemoryId` logged.  
**Error Flows:**  
- E1: Embedding missing — enqueue embed worker; show pending.

### UC-59: Natural Language Vector Query Only (Semantic Mode)
**Feature:** F10 + F05  
**Actor:** User  
**Preconditions:** User toggles **Semantic** mode in search.  
**Main Flow:** Query embedded; knn; show similarity score in debug, hidden in user mode optionally.  
**Postconditions:** Mode sticky per session.  
**Error Flows:**  
- E1: All scores low — "Try different wording" and offer hybrid button.

### UC-60: Rebuild All Embeddings After Model Upgrade
**Feature:** F10  
**Actor:** User / System  
**Preconditions:** `MODEL_VERSION` bump in UC-SYS-01.  
**Main Flow:** `EmbeddingRebuildWorker` batches rows; show progress; pause on low battery.  
**Postconditions:** `embeddingModelVersion=NEW`.  
**Error Flows:**  
- E1: User force-stops app — job resumes.  
- E2: OOM in batch – shrink batch.

### UC-61: Stale or Missing Vector Index Status
**Feature:** F10  
**Actor:** System  
**Preconditions:** Some rows not embedded.  
**Main Flow:** Non-blocking banner: "Strengthening search index… 42%."  
**Postconditions:** Banner dismissed at 100%.  
**Error Flows:**  
- E1: Fails at 3x — show **Retry** in settings.

### UC-62: Vector Search Unavailable — Fallback
**Feature:** F10 + F05  
**Actor:** System  
**Preconditions:** Device below RAM threshold or `NNAPI` disabled.  
**Main Flow:** Turn off knn, show keyword-only.  
**Postconditions:** `searchMode=KEYWORD_FALLBACK`.  
**Error Flows:**  
- E1: User tries semantic toggle while unavailable — show tooltip.

---

## F11 — Memory Chains

### UC-63: Suggested Link Between Two Memories
**Feature:** F11  
**Actor:** System / User  
**Preconditions:** `LinkDetector` confidence ≥ τ; or text/time proximity heuristics.  
**Main Flow:** Create `proposedLink` in UI: "This looks related" with 2-tile preview.  
**Postconditions:** Awaiting `ACCEPT/REJECT`.  
**Error Flows:**  
- E1: If cycle — algorithm forbids, show "Cannot create circular link" in manual flow.

### UC-64: User Creates Manual Link
**Feature:** F11  
**Actor:** User  
**Preconditions:** Open memory A.  
**Main Flow:** **Link to…** search pick B; create edge `A↔B` (undirected or bidirectional as product — assume undirected in graph).  
**Postconditions:** `edgeId` stored.  
**Error Flows:**  
- E1: Select self — not allowed.  
- E2: Duplicate link — idempotent; toast "Already linked".

### UC-65: View Memory Chain
**Feature:** F11  
**Actor:** User  
**Preconditions:** At least 1 edge.  
**Main Flow:** Open **Chain view**; show nodes as cards with depth ≤ D (e.g. 2 hops). For larger, **Expand** loads more.  
**Postconditions:** N/A.  
**Error Flows:**  
- E1: If graph huge — BFS with cap, show "Showing first 20".

### UC-66: Remove Link
**Feature:** F11  
**Actor:** User  
**Main Flow:** In chain view, **Unlink** on selected edge.  
**Postconditions:** `edge` deleted.  
**Error Flows:**  
- E1: If link was auto — allow delete, set `relinkSuppressed` flag so auto doesn't immediately recreate.

### UC-67: Chains in Search and Assistant Context
**Feature:** F11 + F12  
**Actor:** System  
**Preconditions:** User asks assistant about memory.  
**Main Flow:** If answer uses memory A, surface **Related: B, C** if edges exist, clamp to 3.  
**Postconditions:** Citation to chain optional.  
**Error Flows:**  
- E1: Large chain — do not over-expand tokens.

---

## F12 — Conversational Assistant

### UC-68: Open Assistant and Ask First Question
**Feature:** F12  
**Actor:** User  
**Preconditions:** App indexed; at least 0 or more memories.  
**Main Flow:** User opens `Assistant` tab; `MODEL_READY` (UC-SYS-01); `session=NEW`.
1. `systemPrompt=memoryGroundedRAG` with `tooling=readMemory`.
2. User asks question.  
3. `Retriever` pulls top K memories + entities; model answers with `citationIds[]`.  
**Postconditions:** `turnId` stored.  
**Error Flows:**  
- E1: Model not ready — show `basicMode` copy (UC-SYS-01) with "Assistant limited until download completes".

### UC-69: Multi-Turn With Grounded Memory Citations
**Feature:** F12  
**Actor:** User  
**Preconditions:** Session active.  
**Main Flow:** Each turn includes prior turns + retrieval; show chips linking to `memoryId` lines.  
**Postconditions:** `contextTokens` under limit; if exceeded, summarize earlier turns.  
**Error Flows:**  
- E1: If retrieval returns empty — "I have no information about that in your memories" (UC-71).

### UC-70: Open Cited Memory from Chat
**Feature:** F12 + F01/F02 detail  
**Actor:** User  
**Preconditions:** Citation shown.  
**Main Flow:** Tap citation; navigate to `MemoryDetail` with highlight to paragraph if map exists.  
**Postconditions:** Return preserves chat back stack.  
**Error Flows:**  
- E1: Row deleted since cite — in-chat notice.

### UC-71: Refuse to Answer If Not in Corpus (Safety and Grounding)
**Feature:** F12  
**Actor:** System  
**Preconditions:** `retrievalScore<τ` for all candidates.  
**Main Flow:** Refusal template; do not invent facts.  
**Postconditions:** `answerType=REFUSAL`.  
**Error Flows:**  
- E1: If user forces **Creative** mode (not in v1) — n/a; keep disallowed in product.

### UC-72: Long Session and Context Truncation
**Feature:** F12  
**Actor:** System  
**Preconditions:** Many turns.  
**Main Flow:** Summarize with local small model; keep last N verbatim; policy flags.  
**Postconditions:** `summaryCheckpoint` in session.  
**Error Flows:**  
- E1: Summarization fails — drop oldest.

### UC-73: Clear Chat and Privacy
**Feature:** F12  
**Actor:** User  
**Main Flow:** `Clear` confirms; `AssistantSession` deleted from DB; in-memory state cleared.  
**Postconditions:** No transcript retained if policy says not logged.  
**Error Flows:**  
- E1: Export chat not in v1 — hide.

---

## F13 — People Hub

### UC-74: List People
**Feature:** F13  
**Actor:** User  
**Preconditions:** `PERSON` entities index.  
**Main Flow:** Sort by `mentionCount` desc; A–Z; search box for names.  
**Postconditions:** Paging.  
**Error Flows:**  
- E1: 0 people — empty state; explain how extraction works.

### UC-75: Person Detail
**Feature:** F13  
**Actor:** User  
**Preconditions:** `personId` valid.  
**Main Flow:** Show name aliases, `memories` timeline, `open action items` intersection with F07 (if any).  
**Postconditions:** N/A.  
**Error Flows:**  
- E1: Merged or deleted id — 404.

### UC-76: All Memories for Person
**Feature:** F13 + F05  
**Actor:** User  
**Main Flow:** Tap **See all**; pre-filter `entityId=personId`.  
**Postconditions:** Search screen.  
**Error Flows:**  
- E1: None.

### UC-77: Merge Two People
**Feature:** F13 + F09  
**Actor:** User  
**Preconditions:** Two distinct `personId` selected.  
**Main Flow:** Name confirm; reassign edges; recompute `mentionCount`.  
**Postconditions:** As UC-56.  
**Error Flows:**  
- E1: Same person twice — no-op.

### UC-78: Remove Person (Hide from People Hub, Not from Memory Text)
**Feature:** F13  
**Actor:** User  
**Preconditions:** Person exists.  
**Main Flow:** **Hide**; mark `entity.hidden=true` or remove structured link only, text unchanged per policy (specify: **hide in hub only, keep in text** or **anonymize** in advanced settings). Default: hide hub entry only.  
**Postconditions:** Person not listed.  
**Error Flows:**  
- E1: If advanced anonymize — separate destructive confirm.

---

## F14 — Smart Reminders

### UC-79: Auto-Create Reminder from Time-Detected Memory
**Feature:** F14  
**Actor:** System / User  
**Preconditions:** `Memory` processed; F08 / unified analysis detected time-sensitive content or explicit date; user has not opted out of smart reminders.  
**Main Flow:**
1. When `timeline_events` or `reminderCandidate` is created from analysis, compute default `reminderAt` (e.g. morning of day, or day-before for deadlines per product policy).
2. Persist `Reminder` row linked to `memoryId`; schedule `AlarmManager` / `WorkManager` tick as in UC-SYS-04.
3. If user disabled auto-reminders in Settings, create in-app-only row (no exact alarm) or skip per policy.  
**Postconditions:** Upcoming reminder exists or user-visible skip reason logged.  
**Error Flows:**  
- E1: Exact-alarm permission missing — non-exact schedule + in-app list (align UC-SYS-04).  
- E2: Date in past — land in Overdue / no push per F14 rules.

### UC-80: View All Upcoming Reminders
**Feature:** F14  
**Actor:** User  
**Preconditions:** At least zero reminders in DB.  
**Main Flow:** Open **Reminders** screen; list sort by `whenUtc` ascending; show memory snippet, due label, **Open memory**; empty state explains how reminders are created.  
**Postconditions:** N/A.  
**Error Flows:**  
- E1: Row orphaned after memory delete — show stale row with **Dismiss**.

### UC-81: Receive Push Notification for Reminder
**Feature:** F14 + F23  
**Actor:** System  
**Preconditions:** `POST_NOTIFICATIONS` granted; `reminderAt` reached; not in DND per UC-127 if user disabled AI during quiet hours.  
**Main Flow:** Post notification: truncated memory text + due context; **Open**, **Done**, **Snooze** actions (as implemented).  
**Postconditions:** `notifFired=1` for this reminder id.  
**Error Flows:**  
- E1: OEM rate limit — coalesce.  
- E2: User force-killed app — `BOOT_COMPLETED` reschedules from DB.

### UC-82: Snooze or Mark Done from Notification
**Feature:** F14  
**Actor:** User  
**Preconditions:** Notification visible.  
**Main Flow:** **Done** → mark linked action/timeline as done, cancel alarm, update memory flags if spec requires. **Snooze** (e.g. 1h) → new `whenUtc`, reschedule. **Open** → `MemoryDetail`.  
**Postconditions:** DB and alarms consistent.  
**Error Flows:**  
- E1: Memory deleted — cancel reminder only; toast from app if user opens from stale intent.

### UC-83: Disable or Adjust a Specific Reminder
**Feature:** F14  
**Actor:** User  
**Preconditions:** Reminder exists (from list or memory detail).  
**Main Flow:** **Turn off** — remove alarm + mark disabled. **Change time** — picker writes new `whenUtc` and reschedules. **Disable all smart reminders** — global toggle in Settings (separate from per-item).  
**Postconditions:** `reminderState=DISABLED` or new schedule.  
**Error Flows:**  
- E1: Conflict with exact-alarm policy — show rationale and link to system settings.

---

## F15 — Conflicts Detection

### UC-84: Detect Potential Contradiction Between Two Memories
**Feature:** F15  
**Actor:** System  
**Preconditions:** `ConflictWorker` on pair candidates (recent vs topic cluster).  
**Main Flow:** If `P(conflict)≥τ`, create `conflict` record with A/B, reason, suggested resolution questions.  
**Postconditions:** `state=OPEN`.  
**Error Flows:**  
- E1: Battery low — schedule later.

### UC-85: Open Conflict Resolution UI
**Feature:** F15  
**Actor:** User  
**Preconditions:** `conflict=OPEN`.  
**Main Flow:** Show both snippets side by side, highlight opposing statements; actions: `Edit A`, `Edit B`, `Not a conflict`.  
**Postconditions:** Awaiting user.  
**Error Flows:**  
- E1: A memory deleted — auto-close conflict as `STALE`.

### UC-86: Mark as Not a Contradiction
**Feature:** F15  
**Actor:** User  
**Main Flow:** `state=USER_FALSE_POSITIVE`; suppress re-suggest.  
**Postconditions:** Suppression hash stored.  
**Error Flows:**  
- E1: None

### UC-87: Fix by Editing a Memory
**Feature:** F15 + F02  
**Actor:** User  
**Main Flow:** From conflict card, go edit; on save, re-run `ConflictRecheck` for pair; if clear, `state=RESOLVED`.  
**Postconditions:** `resolvedBy=USER_EDIT`.  
**Error Flows:**  
- E1: Still conflict — return to open.

---

## F16 — Weekly Intelligence Digest

### UC-88: Opt-In, Day, and Time
**Feature:** F16  
**Actor:** User  
**Preconditions:** `POST_NOTIFICATIONS` for Android 13+.  
**Main Flow:** Settings toggle; select weekday and local hour; `WorkManager` schedules weekly job with flex window.  
**Postconditions:** `digestSchedule=ACTIVE`.  
**Error Flows:**  
- E1: Notification permission denied — cannot guarantee push; in-app only digest area still works.

### UC-89: View Weekly Digest In App
**Feature:** F16  
**Actor:** User  
**Preconditions:** `Digest` row exists.  
**Main Flow:** `DigestScreen` with sections: themes, people, follow-ups, conflicts summary (F15 optional if light).  
**Postconditions:** `read=true`.  
**Error Flows:**  
- E1: Generation failed — `FAILED` with retry; show error card.

### UC-90: Regenerate for Current Week
**Feature:** F16  
**Actor:** User  
**Main Flow:** **Refresh**; enqueue on-demand; rate limit 3 per day.  
**Postconditions:** `digestRegenCount++`.  
**Error Flows:**  
- E1: Throttled — snackbar "Try again tomorrow".

### UC-91: Disable Digest
**Feature:** F16  
**Actor:** User  
**Main Flow:** Toggle off; cancel `WorkRequest`; keep historical digests.  
**Postconditions:** `digestSchedule=INACTIVE`.  
**Error Flows:**  
- E1: If cancel fails, log and keep trying on boot receiver.

### UC-92: Empty Week — No Notable Data
**Feature:** F16  
**Actor:** System  
**Preconditions:** User captured little.  
**Main Flow:** Nice empty copy; do not show error; optional prompt to capture.  
**Postconditions:** `digest=EMPTY_BUT_OK`.  
**Error Flows:**  
- E1: If model output invalid JSON — `FAILED` and retry 1x.

---

## F17 — Share-to-Memory

### UC-93: Receive Text Share Intent
**Feature:** F17  
**Actor:** User / External App  
**Preconditions:** `Intent.ACTION_SEND` with `text/plain`.  
**Main Flow:** `ShareInboxActivity` shows preview; `Save` — create `Memory` with `provenance=SHARE` and `sourceApp` from `EXTRA_STREAM` metadata if any.  
**Postconditions:** As F02.  
**Error Flows:**  
- E1: `EXTRA_TEXT` null — do nothing with toast.  
- E2: If huge text, route to F22 flow after confirm.

### UC-94: Receive URL Share
**Feature:** F17  
**Actor:** User  
**Preconditions:** `text/uri` or http in text.  
**Main Flow:** Fetch metadata optional (if online and user allowed) — else save URL as body line; if offline, save raw URL.  
**Postconditions:** `PROCESSED` with title from OG if any.  
**Error Flows:**  
- E1: Fetch fail — mark `metadataPending`.

### UC-95: Save as New Memory (Default)
**Feature:** F17  
**Actor:** User  
**Main Flow:** Single tap `Save` creates new row.  
**Postconditions:** New id.  
**Error Flows:**  
- E1: Duplicate of last N minutes (same text) — suggest **Merge**; see UC-96.

### UC-96: Append to Latest or Specific Memory
**Feature:** F17 (optional)  
**Actor:** User  
**Preconditions:** Feature flag `SHARE_APPEND=true`.  
**Main Flow:** User selects **Add to** → pick memory; `append` with newline separator; re-queue partial pipeline.  
**Postconditions:** `version++` on target.  
**Error Flows:**  
- E1: Target `READ_ONLY` — block.

### UC-97: Truncate and Warn on Very Large Share Payload
**Feature:** F17 + F22  
**Actor:** System  
**Preconditions:** `len>1_000_000` chars.  
**Main Flow:** Pre-dialog "Large text will be split using Bulk Import" — on confirm, route to F22 chunking.  
**Postconditions:** F22 session id.  
**Error Flows:**  
- E1: User cancels — no memory.

---

## F18 — Photo + Voice Annotation

### UC-98: Take Photo and Add Voice Annotation
**Feature:** F18  
**Actor:** User  
**Preconditions:** `CAMERA` and `RECORD_AUDIO` as needed; storage available.  
**Main Flow:** User opens Photo + Voice capture; take still (JPEG/HEIC per policy) → `imagePath` on memory → record voice note describing the photo; on save, enqueue pipeline (UC-SYS-02). Voice transcription and OCR text (UC-99) are merged into searchable `bodyText` / structured fields.  
**Postconditions:** `type` multimodal with `flags=HAS_IMAGE`; `state=QUEUED` or better.  
**Error Flows:**  
- E1: Permission denied — rationale + settings link.  
- E2: Disk full — same as F01.

### UC-99: View Photo with OCR-Extracted Text
**Feature:** F18  
**Actor:** User  
**Preconditions:** Memory has `imagePath`; `UnifiedAnalysisWorker` or ML Kit has produced `ocrText`.  
**Main Flow:** `MemoryDetail` shows image; section **Text from image** with OCR (editable if policy allows). Optional highlight of regions if UI supports.  
**Postconditions:** N/A.  
**Error Flows:**  
- E1: OCR failed — show image only + **Retry OCR**.  
- E2: Vision OOM — degraded path already ran; show message.

### UC-100: Search OCR Text in Memories
**Feature:** F18 + F05  
**Actor:** User  
**Preconditions:** OCR indexed in FTS with `bodyText` or dedicated `ocrText` field per schema.  
**Main Flow:** User runs global search; matches include memories where query hits OCR-derived text, not only voice transcript; snippets show label **From image** when hit is OCR-only.  
**Postconditions:** `searchSessionId` logged.  
**Error Flows:**  
- E1: Embeddings not ready — FTS still finds OCR text.

### UC-101: Photo-Only Capture (No Voice)
**Feature:** F18  
**Actor:** User  
**Preconditions:** User skips or omits voice after photo.  
**Main Flow:** **Skip voice** or minimum length waived in settings; save with `bodyText` from OCR or placeholder per product; still run `UnifiedAnalysisWorker` on OCR + empty/minimal audio path.  
**Postconditions:** `state=QUEUED`.  
**Error Flows:**  
- E1: No OCR and no voice — allow save with user-entered title or "Photo capture" default.

### UC-102: OCR Extracts Business Card → Auto-Create Person
**Feature:** F18 + F09 + F13  
**Actor:** System / User  
**Preconditions:** OCR finds patterns (name, phone, email) with sufficient confidence.  
**Main Flow:** Parser or LLM in unified output proposes `PERSON` from card layout; create or merge `Person` in `people` (UC-56/merge rules); link memory to `personId`; user can **Edit** on chip if wrong.  
**Postconditions:** `Person` row exists or merged; `memory_people` linked.  
**Error Flows:**  
- E1: Ambiguous — create draft Person with **Confirm** in UI.  
- E2: Duplicate — merge flow F13.

---

## F19 — On-Demand Reports

### UC-103: Open On-Demand Report Builder
**Feature:** F19  
**Actor:** User  
**Preconditions:** `Reports` in nav.  
**Main Flow:** Stepper: `period` (preset and custom) → `sections` (summary, tasks, people, financial highlights if any) → **Generate** (work on background if large).  
**Postconditions:** `reportId` in `PENDING` then `READY`.  
**Error Flows:**  
- E1: Too large period — require confirmation; maybe sample.

### UC-104: Select Any Time Period
**Feature:** F19  
**Actor:** User  
**Preconditions:** `from<=to` in zoned time.  
**Main Flow:** Validate; adjust if exclusive/inclusive; store `inclusive` flag in generator.  
**Postconditions:** Filter query built.  
**Error Flows:**  
- E1: Future-only range — allow but likely empty; message.

### UC-105: Choose Report Sections
**Feature:** F19  
**Actor:** User  
**Preconditions:** Checkboxes for `Summary`, `Tasks`, `People`, `Timeline`, `Conflicts` (F15) optional, `Mood` if sentiment available.  
**Main Flow:** Save prefs per user.  
**Postconditions:** `sectionMask` in request.  
**Error Flows:**  
- E1: All off — require at least 1.

### UC-106: Share or Export Result
**Feature:** F19 + F06  
**Actor:** User  
**Preconditions:** `report=READY` as `HTML` or `Markdown`.  
**Main Flow:** `Send` intent; save to `Downloads`.  
**Postconditions:** `exportCount++`.  
**Error Flows:**  
- E1: Share target not found.

### UC-107: Pro PDF Styling
**Feature:** F19 (Pro)  
**Actor:** User / System  
**Preconditions:** `Pro` feature flag.  
**Main Flow:** Render PDF with branded header; if not Pro, CTA.  
**Postconditions:** File written.  
**Error Flows:**  
- E1: PDF engine OOM — offer split by month.

---

## F20 — Android Widgets

### UC-108: Add Quick Capture Widget to Home
**Feature:** F20 + F01  
**Actor:** User (launcher) / System  
**Preconditions:** Widget available in picker.  
**Main Flow:** User places widget; configure theme if any; `PendingIntent` to `CaptureActivity` with `NEW_TASK`.  
**Postconditions:** One-tap to UC-02.  
**Error Flows:**  
- E1: `CaptureActivity` disabled — show config error; rare.

### UC-109: "Today" Summary Widget
**Feature:** F20 + F14/F07  
**Actor:** System / User  
**Preconditions:** `AppWidget` refresh policy.  
**Main Flow:** `RemoteViews` with count of today's captures, next action item from Meaning Engine, optional next smart reminder; refresh on `Broadcast` and periodic `work`.  
**Postconditions:** `lastWidgetUpdate` timestamp.  
**Error Flows:**  
- E1: `RemoteViews` size too small on some launchers — adaptive layout.  
- E2: No data — empty copy.

### UC-110: Recent Memories List Widget
**Feature:** F20 + F05  
**Actor:** User / System  
**Preconditions:** `ListView` in widget OR `items` in `CollectionWidget`.  
**Main Flow:** Show last 3 titles; item click → `MemoryDetail` deep link with `id`.  
**Postconditions:** `widgetClick` analytics.  
**Error Flows:**  
- E1: Titles may contain PII; if privacy mask is on, use neutral or dated labels.

### UC-111: Deep Link to Assistant or Search from Widget
**Feature:** F20 + F12/F05  
**Actor:** User  
**Preconditions:** Configurable small button on large widget.  
**Main Flow:** `PendingIntent` to `MainActivity` with `openTab=ASSIST` or `SEARCH`.  
**Postconditions:** Tab opened.  
**Error Flows:**  
- E1: Model not ready for assistant — show banner in destination.

### UC-112: Pinning and Update Frequency Cap to Save Battery
**Feature:** F20 + power  
**Actor:** System  
**Preconditions:** `JobScheduler` min intervals.  
**Main Flow:** Widget update not faster than 15-30m unless user event triggers; document in widget config.  
**Postconditions:** `batteryPolicy=CONSERVATIVE`.  
**Error Flows:**  
- E1: Doze — batch updates; may show stale; tap opens app for fresh.

---

## F21 — Meeting Mode

### UC-113: Start Meeting Mode Session
**Feature:** F21 + F01  
**Actor:** User  
**Preconditions:** User selects from overflow **Meeting Mode**.  
**Main Flow:** `MeetingActivity` with long-run `maxDuration` (e.g. 4h) with warnings; FGS; chunk timer every e.g. 5:00.  
**Postconditions:** `meetingId` with `state=RUNNING`.  
**Error Flows:**  
- E1: Low storage < threshold — block start with error.

### UC-114: Long Recording with Progressive Chunks
**Feature:** F21 + F03  
**Actor:** System  
**Preconditions:** `RUNNING`.  
**Main Flow:** Every chunk boundary, `POST` partial m4a to `chunkQueue` (on disk), `TranscribeChunkWorker` runs while meeting continues, UI shows "Processing chunk 2/…".  
**Postconditions:** `PARTIALS` in UI list.  
**Error Flows:**  
- E1: A chunk fails — mark failed but continue capture; add retry icon.

### UC-115: Speaker Diarization and Labels
**Feature:** F21  
**Actor:** System / User  
**Preconditions:** Model supports `SPEAKER0..N`.  
**Main Flow:** On completion, `speakers` map to colors; user can rename "Speaker 1" → "Alice" — persisted as alias map, not in raw audio.  
**Postconditions:** `diarizationVersion` stored.  
**Error Flows:**  
- E1: Diarization fails — fallback to single speaker text.

### UC-116: Stop Meeting and Assemble
**Feature:** F21 + F22/F03  
**Actor:** User  
**Main Flow:** **Stop**; optional **Generate summary**; combine chunks; final memory or multiple via F03.  
**Postconditions:** `meeting.state=COMPLETED` with one parent `Memory` or group.  
**Error Flows:**  
- E1: Stop during active chunk write — await flush.

### UC-117: Interruption: Phone Call or System Stop
**Feature:** F21 + Android audio focus  
**Actor:** System / User  
**Preconditions:** `RUNNING`.  
**Main Flow:** On `AUDIOFOCUS_LOSS` transient — pause; permanent — auto-stop and save.  
**Postconditions:** `stopReason=FOCUS_LOSS` if any.  
**Error Flows:**  
- E1: Foreground app killed by OEM — `Recovery` on next launch to resume assembly if `orphaned session`.

### UC-118: Network or Cloud During Meeting
**Feature:** F21 + F06/UC-SYS-06  
**Actor:** System  
**Preconditions:** All local; `cloud=off` by default.  
**Main Flow:** If cloud upload in Pro, **after** local assembly only.  
**Postconditions:** No network needed during capture.  
**Error Flows:**  
- E1: User toggles cloud mid-flight — not applied until end.

---

## F22 — Bulk Import

### UC-119: Paste Large Text for Bulk Import
**Feature:** F22  
**Actor:** User  
**Preconditions:** `len>10k` or user opened **Bulk** flow.  
**Main Flow:** Text area; **Analyze** enqueues `BulkSplitWorker` to propose N memories.  
**Postconditions:** `splitPreview` UI.  
**Error Flows:**  
- E1: OOM in UI — use file-backed `EditText` alternative or file picker.

### UC-120: AI Splits into Individual Memory Candidates
**Feature:** F22 + F03  
**Actor:** System  
**Preconditions:** `BulkSplitWorker` done.  
**Main Flow:** Show list with checkboxes, ordering; allow edit titles; **Commit** to insert N rows `QUEUED`.  
**Postconditions:** `BULK_ID` in audit.  
**Error Flows:**  
- E1: If N=0 — error "Could not find segments" with `Try with headings` tips.

### UC-121: Edit before Commit
**Feature:** F22 + F02  
**Actor:** User  
**Preconditions:** In preview.  
**Main Flow:** Per-row edit, merge, delete; must keep ≥1 row to commit.  
**Postconditions:** `previewRevision++`.  
**Error Flows:**  
- E1: Commit mid-edit — require save dialog.

### UC-122: Import Failure and Partial Commit
**Feature:** F22  
**Actor:** System  
**Preconditions:** DB transaction on insert of many rows.  
**Main Flow:** If row 7 fails, **all or nothing**; show error, keep preview.  
**Postconditions:** No partial in default mode.  
**Alternative:** Optional `BATCH` mode 10 rows at a time.  
**Error Flows:**  
- E1: `SQLITE_FULL` before start — as earlier.

### UC-123: Very Large File Import via Picker, Not TextArea
**Feature:** F22 + F17  
**Actor:** User / System  
**Preconditions:** User picks `txt` from SAF.  
**Main Flow:** Stream read with size cap; if > `mem`, chunk by bytes with overlap for AI windows.  
**Postconditions:** Same preview as UC-120.  
**Error Flows:**  
- E1: Not UTF-8 — detect; ask user to convert.

---

## F23 — Processing Notifications

### UC-124: User Enables Processing Completion Notifications
**Feature:** F23 + Android settings  
**Actor:** User  
**Preconditions:** `POST_NOTIFICATIONS` granted.  
**Main Flow:** Settings toggle; register default channel `AI_DONE` with `IMPORTANCE_DEFAULT`.  
**Postconditions:** `notif=ENABLED`.  
**Error Flows:**  
- E1: Denied — show in-app only banner when done (optional).

### UC-125: Notify on Successful Processing
**Feature:** F23 + UC-SYS-02  
**Actor:** System  
**Preconditions:** `Memory` transitions to `PROCESSED`.  
**Main Flow:** If user enabled and not in foreground, post notification: title memory snippet, `OPEN` to detail; includes `id`.  
**Postconditions:** `notifFired=1`.  
**Error Flows:**  
- E1: Notification rate limit on OEM — coalesce to summary notif.  
- E2: If `batch` of 50 completes — 1 group summary (optional).

### UC-126: Notify on Failure
**Feature:** F23 + UC-SYS-02  
**Actor:** System  
**Preconditions:** `state=FAILED` with user-visible `errorClass`.  
**Main Flow:** Action **Retry** in notification.  
**Postconditions:** Tapping enqueues re-run.  
**Error Flows:**  
- E1: `Retry` on deleted memory — cancel notif; log.

### UC-127: Respect Do Not Disturb and User Quiet Hours
**Feature:** F23 + policy  
**Actor:** System / User  
**Preconditions:** DND; user quiet in app settings.  
**Main Flow:** If `interruptionFilter` blocks heads-up, use silent; if user set `aiNotificationsDuringQuiet=off` — no channel sound and maybe delay until window opens.  
**Postconditions:** No sound during DND.  
**Error Flows:**  
- E1: If Android version differences — `NotificationManager` behavior documented.

---

## F24 — Location Tagging

### UC-128: Auto GPS Capture on New Memory
**Feature:** F24 + F01/F02  
**Actor:** System / User  
**Preconditions:** `ACCESS_FINE_LOCATION` (or `COARSE` per product) not permanently denied; `Settings.saveLocationByDefault=true`.  
**Main Flow:**
1. On memory commit (voice/text/photo), if permission granted, read last known location or one-shot `FusedLocationProvider` request with `timeout=5s` and `maxAcceptableAccuracy=100m` (tunable).  
2. If fix obtained, set `locationLat`, `locationLng`, `locationAccuracyM`, `locationCapturedAt=now`, `locationSource=GPS`.  
3. Enqueue `GeocodeWorker` to resolve to `placeLabel` and `placeCountry` (UC-129).  
4. If permission not granted, set `locationStatus=UNAVAILABLE` without blocking save.  
**Postconditions:** Memory saved regardless; location fields may be `NULL`.  
**Error Flows:**  
- E1: Timeout or no fix — set `locationStatus=STALE` or `FAILED`; do not block UI.  
- E2: User revokes permission mid-capture (race) — catch `SecurityException`, continue without location.  
- E3: Airplane mode with cached location — set `source=CACHED` if age `< maxAge` (e.g. 1h) else `UNAVAILABLE` (align with UC-SYS-06).

### UC-129: Reverse Geocode to Human Label
**Feature:** F24 + offline policy  
**Actor:** System  
**Preconditions:** `locationLat`/`Lng` set; `GeocodeWorker` runs.  
**Main Flow:**
1. If online, call platform `Geocoder` or bundled offline DB if shipped; set `placeLabel` (e.g. neighborhood + city) and `placeCountry` ISO code.  
2. If multiple results, pick highest `score`; allow tie-break by `locale=UserDefault`.  
**Postconditions:** `geocodeStatus=OK` or `PENDING` if deferred.  
**Error Flows:**  
- E1: `Geocoder` returns empty — set `geocodeStatus=NO_RESULT`; keep lat/lng for map.  
- E2: Offline — per UC-SYS-06, queue with `deferred=true`; or skip if no offline DB.  
- E3: Throttling (Google Play Services) — exponential backoff, max 3 attempts.

### UC-130: Search and Filter by Location
**Feature:** F24 + F05  
**Actor:** User  
**Preconditions:** Some memories with location.  
**Main Flow:**
1. Search screen: filter "Near me" (radius r km) using Haversine on stored coords, order by distance then recency.  
2. City/country text filter: `placeCountry=BR` OR `placeLabel CONTAINS`.  
3. If no location permission for "Near me", prompt once; on deny, show filter disabled with explanation.  
**Postconditions:** Result list obeys privacy — list view can hide exact coords, show only label.  
**Error Flows:**  
- E1: No memories with location — empty state.  
- E2: All coords at `0,0` due to error — `LocationSanityCheck` should flag; exclude from "Near me".

### UC-131: Open Memory on Map
**Feature:** F24 + external (optional)  
**Actor:** User  
**Preconditions:** Valid `lat`, `lng`.  
**Main Flow:** User taps **Map**; `Intent` to `geo:` or embedded map in-app if `Maps SDK` used; if external, one-way handoff.  
**Postconditions:** N/A.  
**Error Flows:**  
- E1: No map app — catch `ActivityNotFoundException`; show copy coords.

### UC-132: User Revokes Location and Bulk Strip Historical Data
**Feature:** F24 + privacy  
**Actor:** User / System  
**Preconditions:** User opens Privacy settings.  
**Main Flow:**
1. **Disable location** — set `Settings.saveLocationByDefault=false`; do not read GPS on new memories; existing rows unchanged unless user selects **Delete all location data** (destructive).  
2. `Delete all location` — SQL `UPDATE memories SET locationLat=NULL, locationLng=NULL, placeLabel=NULL, ...` in background job with progress; re-run if FTS had location text (optional reindex F05).  
**Postconditions:** `locationPurgeAt` set; audit log.  
**Error Flows:**  
- E1: Job interrupted — `resumePurge` on next launch.  
- E2: User cancels — no partial in transaction: either full batch per chunk with progress.

---

## System Use Cases

### UC-SYS-01: First Launch and AI Model Download (≈1.6GB) with Basic Mode
**Feature:** System / Model bootstrap  
**Actor:** System / User  
**Preconditions:** Fresh install; no `MODEL_READY` in prefs.  
**Main Flow:**  
1. `SplashOrMain` shows **Privacy-first** copy: on-device, optional Pro cloud, 1.6GB download, Wi-Fi only default (`downloadOnlyOnWifi=true`).  
2. User taps **Download**; `DownloadManager` or `okhttp` to app-private storage; show progress, ETA, pause/resume, cancel.  
3. State machine: `MODEL_STATE` ∈ `{IDLE, DOWNLOADING, VERIFYING, EXTRACTING, READY, FAILED, CANCELLED}`.  
4. While `not READY`, app runs in **`basicMode`**: STT/limited NLP may use smaller shipped components if any; or queue-only meaning with text from Android STT for voice; **Conversational Assistant** shows limited banner (F12).  
5. `pendingQueue` — all memories with `aiTier=PENDING_CORE_MODEL` are processed automatically when `READY` in order `FIFO` (with fairness cap per batch).  
6. On `READY`, fire `EventBus: MODEL_READY`; kick `WorkManager` to drain queue; set `UserPrefs.modelVersion=PACK_VERSION`.  
**Postconditions:** Model files verified (checksums); `READY` gate opens full pipeline.  
**Alternative Flows:**  
- A1: User skips download (if allowed) — app stays in `basicMode` with persistent CTA.  
- A2: Resuming after failure — if partial file, delete + restart from offset if server supports range, else from zero.  
**Error Flows:**  
- E1: Disk full — show exact bytes; pause; offer free space tips.  
- E2: Checksum fail — re-download.  
- E3: User on cellular with Wi-Fi only — show **Download on cellular** one-time with warning.

### UC-SYS-02: AI Processing Pipeline (WorkManager Chain per Memory)
**Feature:** System  
**Actor:** System  
**Preconditions:** `Memory` row in `QUEUED` or re-run requested.  
**Main Flow (Gemma 4 unified analysis — typical `VOICE` path):** build `WorkContinuation` with constraints (`requiresBatteryNotLow` optional, `network` only if a worker needs it — default **off** for on-device).  
1. `UnifiedAnalysisWorker` — Gemma 4 performs transcription (≤30s audio) *or* text analysis, plus categorization, NER, meaning (F07), and time intel (F08) in **one** on-device call; output merged structured result.  
2. `StoreResultsWorker` — persists all analysis fields to Room (categories, entities, meaning, time proposals, etc.).  
3. `EmbeddingWorker` — generates semantic search vector (F10).  
4. `ChainDetectionWorker` — checks for related-memory links (F11); may no-op if thresholds not met.  
5. `NotificationWorker` — sends processing-complete notification if user enabled (F23).  
Deferred or follow-up jobs (e.g. `GeocodeWorker` for F24 when GPS attached, `ConflictScanWorker` for F15 candidate pairs) enqueue **after** successful store per product/architecture, not as separate "split" model passes.  
Final `state=PROCESSED` with transaction; `FINISHED_AT`.  
**Postconditions:** Chained jobs are idempotent per `memoryId` and `runGeneration`.  
**Alternative Flows:**  
- A1: `type=TEXT` — `UnifiedAnalysisWorker` uses text branch (no audio transcribe sub-step).  
- A2: `FAILED` on step k — set `state=FAILED`, `failedStep=k`, `retryPolicy=EXPONENTIAL` max N; `NotificationWorker` or error path (F23) on terminal fail.  
**Error Flows:**  
- E1: Worker killed mid chain — on next `BOOT_COMPLETED` or app open, `ResumeChainWorker` reconciles from last persisted `step`.  
- E2: Inconsistent `PROCESSED` with missing embed — `HealWorker` in maintenance.

### UC-SYS-03: Background Chain Detection (After Five or More Memories)
**Feature:** F11 (system policy)  
**Actor:** System  
**Preconditions:** `memoryCount >= 5` and `newMemorySinceLastChainRun=true`.  
**Main Flow:**  
1. `ChainDetectionWorker` runs **after** a memory reaches `PROCESSED` and debounce window (e.g. 10 minutes idle or nightly) — same worker class as in UC-SYS-02 step 4, here under looser policy for batch proposals.  
2. Build candidate graph within rolling window (e.g. 14 days) or top-K similar by vector + time proximity.  
3. Create `proposedLink` records for user review, not auto-link without `AUTO_LINK_HIGH_CONF` policy (default: **review required**).  
4. `lastChainRunAt=now` per device.  
**Postconditions:** User sees in-app “Possible connections” card; optional digest mention in weekly copy (F16).  
**Error Flows:**  
- E1: O(N²) too heavy — downsample, cap to `maxProposals=20`.  
- E2: If embeddings missing — use lexical overlap only, lower `τ`.

### UC-SYS-04: Reminder Scheduling (AlarmManager and Exact-Alarm Policy)
**Feature:** F08 + F14 + F23 (optional)  
**Actor:** System / User  
**Preconditions:** User requested reminder with `whenUtc`.  
**Main Flow:**  
1. `ReminderRepository` stores `id`, `memoryId?`, `actionItemId?`, `whenUtc`, `repeatingRule` (v1: mostly one-shot).  
2. Schedule with `AlarmManager` — prefer `setAlarmClock` for user-visible; else inexact on Android 12+ without `SCHEDULE_EXACT_ALARM` permission, with explanation in UI.  
3. `BroadcastReceiver` fires; posts notification with `OPEN` to memory/action; on tap, clear alarm row if one-shot.  
4. `BOOT_COMPLETED` reschedules all future alarms from DB.  
**Postconditions:** Alarms and DB in sync.  
**Error Flows:**  
- E1: User revoked exact-alarm special permission — show **Enable exact** deep link.  
- E2: Time in past — immediate notification or drop with log.  
- E3: `Memory` deleted — `cancelAlarm` and GC row.

### UC-SYS-05: Quality Mode vs Fast Mode (Global Preference)
**Feature:** System + F01/F03/F07/F10/F21  
**Actor:** User / System  
**Preconditions:** `UserPrefs.qualityMode` boolean.  
**Main Flow:**  
1. `Fast` — lower `maxTokens`, smaller `chunkOverlap`, fewer passes, `timeout` shorter; prioritize latency; Good for battery.  
2. `Quality` — more passes, larger context windows, optional second-pass re-rank; longer CPU/GPU time; if thermal high, `ThermalGuard` can throttle with user-visible “Optimizing in background” (non-blocking).  
3. Toggle in Settings; applies to new jobs; optional **Re-run with current mode** on a memory.  
4. In Meeting Mode, `perSessionOverride` if user long-presses start (defaults follow global).  
**Postconditions:** `jobMetadata.qualityMode` on each worker run for analytics.  
**Error Flows:**  
- E1: Quality OOM — auto-fail to Fast with toast once per session.  
- E2: User on battery saver — suggest Fast or defer heavy jobs to charging.

### UC-SYS-06: Offline Processing (No Internet)
**Feature:** System / product promise  
**Actor:** System / User  
**Preconditions:** `ConnectivityManager` reports `VALIDATED=false` for internet or `BLOCKED` by VPN policy.  
**Main Flow:**  
1. `capture` — F01, F02, F18 (photo + voice), F17, F20 shortcuts: **all local**; STT and Gemma on device when model `READY` (or basic STT in `basicMode`).  
2. `geocode` — skip network call; set `PENDING` or use offline Nominatim DB if bundled (optional).  
3. `cloud backup` (F06 Pro) — queue `CloudBackupJob` with `NetworkType.CONNECTED` constraint.  
4. `assistant` — works if RAG and LLM on device; if cloud model required, show offline banner.  
5. `widget updates` — local data only.  
6. `Search` — FTS + on-disk vectors; `sync` to remote not attempted.  
**Postconditions:** No feature hard-crashes on missing network; `offlineBadge` in settings optional.  
**Error Flows:**  
- E1: User turns on network mid-job — `ProcessOutboxWorker` flushes.  
- E2: Deceptive **connected** to captive portal without DNS — set `stale` on cloud ops with user retry.

---