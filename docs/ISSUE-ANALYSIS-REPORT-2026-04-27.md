# Issue Analysis Report — 2026-04-27

> Comprehensive analysis of 11 issues reported during user testing.
> Each issue includes: root cause, affected files, and recommended fix.

---

## Table of Contents

1. [Bottom Nav Bar — No Glass/Blur Effect](#1-bottom-nav-bar--no-glassblur-effect)
2. [Plus Button — Visual Clipping on Expand/Collapse](#2-plus-button--visual-clipping-on-expandcollapse)
3. [AI Tab — Should Be Renamed to "Chat"](#3-ai-tab--should-be-renamed-to-chat)
4. [Voice Note — No Real-Time Transcription Text Saved](#4-voice-note--no-real-time-transcription-text-saved)
5. [Voice Note — Appears as "Voice Note" Without Text](#5-voice-note--appears-as-voice-note-without-text)
6. [Dates — Shows "Tomorrow" Instead of Resolved Date](#6-dates--shows-tomorrow-instead-of-resolved-date)
7. [Calendar — No Dot Indicators for Event Days](#7-calendar--no-dot-indicators-for-event-days)
8. [AI Status — Need Full JSON Request/Response Detail](#8-ai-status--need-full-json-requestresponse-detail)
9. [Weekly Digest — Not in Recent Processing Log](#9-weekly-digest--not-in-recent-processing-log)
10. [Recent Processing — Better UI for Large Lists](#10-recent-processing--better-ui-for-large-lists)
11. [Voice Note — Not Being Processed by Cloud AI](#11-voice-note--not-being-processed-by-cloud-ai)

---

## 1. Bottom Nav Bar — No Glass/Blur Effect

### Current State
The bottom navigation bar uses semi-transparent white fills (`cardWhite70 = #B3FFFFFF`) with a 1dp border (`borderWhite20`) and shadow. It looks translucent but has **no backdrop blur**. Content behind the bar is visible through the alpha but appears clear/sharp — no frosted glass appearance.

### Root Cause
No `Modifier.blur()` or `RenderEffect.createBlurEffect()` is applied. The "glass" effect was implemented purely with alpha transparency, which is only half of glassmorphism. True glass requires:
1. Semi-transparent fill (✅ done)
2. Background blur (❌ missing)

### Affected Files
- `app/src/main/java/com/memoryai/navigation/BottomNavBar.kt` — `DefaultNavBar` and `ExpandedCaptureBar`
- `app/src/main/java/com/memoryai/ui/theme/StitchColors.kt` — color tokens

### Recommended Fix

**Option A: Native Blur (API 31+, fallback for older)**

Use `Modifier.graphicsLayer { renderEffect = RenderEffect.createBlurEffect(25f, 25f, Shader.TileMode.CLAMP) }` on the bar background. For API < 31, fall back to higher opacity white.

**Option B: Custom blur implementation**

Create a `GlassModifier` that:
1. Captures a screenshot of content behind the bar
2. Applies a `RenderScript` blur (or `Toolkit.blur` on newer APIs)
3. Draws the blurred bitmap behind the semi-transparent fill

**Recommendation**: Option A is simpler and works on most modern devices (API 31 = Android 12, which is ~85%+ of active devices). For older devices, increase `cardWhite70` to `cardWhite85` so it's not unpleasantly transparent without blur.

```kotlin
// In DefaultNavBar Row modifier chain, BEFORE .clip():
.graphicsLayer {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        renderEffect = android.graphics.RenderEffect
            .createBlurEffect(25f, 25f, android.graphics.Shader.TileMode.CLAMP)
            .asComposeRenderEffect()
    }
}
```

**Important**: The blur must be applied to a **separate background layer** behind the bar content, not to the entire bar (which would blur the icons too). The correct pattern:

```kotlin
Box {
    // Blurred background layer
    Box(
        modifier = Modifier
            .matchParentSize()
            .clip(shape)
            .graphicsLayer { /* blur RenderEffect here */ }
            .background(colors.cardWhite70)
    )
    // Content layer (icons, text) — NOT blurred
    Row(...) { /* nav items */ }
}
```

---

## 2. Plus Button — Visual Clipping on Expand/Collapse

### Current State
When pressing "+", there's a brief visual "cut" — the default bar disappears and the expanded capture bar appears with a noticeable gap. Same on collapse. The transition feels jarring, not fluid.

### Root Cause
Two separate `AnimatedVisibility` blocks handle the states:

```kotlin
AnimatedVisibility(visible = !expanded, ...) {
    DefaultNavBar(...)  // Fades out in 150ms
}
AnimatedVisibility(visible = expanded, ...) {
    ExpandedCaptureBar(...)  // Fades in + scales from 0.9x in 200ms
}
```

**Problems:**
1. The **exit** of `DefaultNavBar` (150ms) finishes BEFORE the **enter** of `ExpandedCaptureBar` starts visually appearing, creating a frame gap where NOTHING is visible.
2. The two bars have **different sizes** — default bar is full-width with 90dp height; expanded bar has 24dp horizontal padding and 80dp height. The size change is not animated.
3. `scaleIn(0.9f)` causes the expanded bar to "pop" from a slightly smaller size, which combined with the other bar disappearing, creates a jarring effect.

### Affected Files
- `app/src/main/java/com/memoryai/navigation/BottomNavBar.kt` — `BottomNavBar` composable

### Recommended Fix

**Replace two `AnimatedVisibility` blocks with `Crossfade` or a single animated content:**

```kotlin
// Instead of two AnimatedVisibility blocks:
Crossfade(
    targetState = expanded,
    animationSpec = tween(250),
    label = "navBarCrossfade"
) { isExpanded ->
    if (isExpanded) {
        ExpandedCaptureBar(onAction = { action ->
            expanded = false
            onCaptureAction(action)
        })
    } else {
        DefaultNavBar(
            currentRoute = currentRoute,
            onItemSelected = onItemSelected,
            onCenterClick = { expanded = true }
        )
    }
}
```

`Crossfade` guarantees **overlap** during the transition — both states are rendered simultaneously during the fade, preventing the "empty frame" gap.

**Additional**: Remove `scaleIn`/`scaleOut` — the scale animation on the expanded bar makes the transition feel less smooth. A simple crossfade is cleaner and faster.

---

## 3. AI Tab — Should Be Renamed to "Chat"

### Current State
The bottom navigation tab for the AI Assistant shows label `"AI"` with `Icons.Filled.AutoAwesome`.

### Root Cause
Hardcoded label in `BottomNavItem` enum:

```kotlin
AI_CHAT(Screen.Assistant, "AI", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome);
```

### Affected Files
- `app/src/main/java/com/memoryai/navigation/Screen.kt` — `BottomNavItem.AI_CHAT`

### Recommended Fix
Change label to `"Chat"` or `"AI Chat"`:

```kotlin
AI_CHAT(Screen.Assistant, "Chat", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubble);
```

Consider using `Icons.Filled.ChatBubble` or `Icons.Filled.Forum` which better represent a chat interaction vs the generic `AutoAwesome` sparkle.

---

## 4. Voice Note — No Real-Time Transcription Text Saved

### Current State
The `NativeSpeechRecognizer` (Android's `SpeechRecognizer` API) performs real-time speech-to-text and accumulates text in `liveText: StateFlow<String>`. This text IS shown on screen during recording (line 108-128 of `CaptureScreen.kt`).

**However**, when the recording stops, the `CaptureViewModel` saves the memory with:

```kotlin
rawText = voicePlaceholder  // "Voice note"
```

The `liveText` value is **completely discarded** — never saved to the memory entity.

### Root Cause
`CaptureViewModel.stopRecordingInternal()` at line 242:

```kotlin
val memory = Memory(
    id = id,
    rawText = voicePlaceholder,  // ← ALWAYS "Voice note"
    audioPath = file.absolutePath,
    ...
)
```

The `nativeStt.liveText.value` is available but is never read at save time.

### Affected Files
- `app/src/main/java/com/memoryai/features/capture/ui/CaptureViewModel.kt` — `stopRecordingInternal()`

### Recommended Fix
Save the live transcription as `rawText` if available:

```kotlin
val nativeTranscript = nativeStt.liveText.value.trim()
val memory = Memory(
    id = id,
    rawText = nativeTranscript.ifBlank { voicePlaceholder },
    audioPath = file.absolutePath,
    ...
)
```

**Benefits:**
1. The feed immediately shows the real transcribed text (not "Voice note")
2. The `UnifiedAnalysisWorker` has actual text to send to cloud AI even before Whisper processes it
3. Whisper can later replace/refine this text with a more accurate transcription via `memoryDao.updateRawText()`

---

## 5. Voice Note — Appears as "Voice Note" Without Text

### Current State
After saving, voice memories appear in the feed with the text "Voice note" because:
1. `rawText` is set to the placeholder (issue #4 above)
2. Whisper transcription may not run (not downloaded, or cloud mode skips it)
3. If Whisper is skipped and cloud mode is active, the worker sends "Voice note" as `textForAi`, which the cloud AI receives as input — not useful

### Root Cause (chain of failures)
1. `rawText = "Voice note"` (placeholder saved instead of live transcript)
2. Whisper not downloaded → skipped in worker
3. Cloud AI receives "Voice note" as text → analyzes that literally
4. No transcription service on the cloud backend for audio files

### Affected Files
- `app/src/main/java/com/memoryai/features/capture/ui/CaptureViewModel.kt`
- `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt`

### Recommended Fix
**Immediate fix**: Save native STT text as rawText (issue #4 fix).

**Medium-term fix**: Add cloud audio transcription capability. The Vercel backend could accept audio files (multipart upload) and use an API like Groq Whisper or Google Cloud Speech-to-Text. The worker would:
1. Check if rawText is placeholder AND Whisper not available AND cloud enabled
2. Upload audio file to `/api/transcribe` endpoint
3. Use the returned transcription as `textForAi`

**Current endpoint exists** (`api/transcribe` in `MemoryAiApiService`) but the Vercel function file was never created. Groq offers Whisper API which could be used.

---

## 6. Dates — Shows "Tomorrow" Instead of Resolved Date + Wrong Time

### Current State
In the memory detail screen's "Dates" section:
- **Title line**: Shows `originalText` (e.g., "tomorrow afternoon") — this is the raw phrase from the user
- **Resolved line**: Shows formatted `eventDate` milliseconds (e.g., "April 28, 2026, 0:00 AM")

**Problems:**
1. The title shows the **natural language phrase** instead of the **resolved date**
2. The resolved time is **always midnight** because `resolvedTime` is ignored during parsing

### Root Cause

**Title issue**: `insertTimelineEvent()` in the worker builds the title as:
```kotlin
val title = buildString {
    append(date.originalText)        // "tomorrow afternoon"
    append(" — ")
    append(segment.text.take(60))    // original note text
}
```

**Midnight issue**: `parseDueDateMillis()` only parses dates, not times:
```kotlin
// Tries Instant.parse first (ISO instant with time)
// Then falls back to LocalDate.parse (date only → midnight)
```

The AI returns `resolved_date: "2026-04-28"` and `resolved_time: "15:00"` as **separate fields**. The worker uses ONLY `resolved_date`, ignoring `resolved_time`. Since `"2026-04-28"` is a date-only string, it parses to **midnight**.

### Affected Files
- `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt` — `insertTimelineEvent()` and `parseDueDateMillis()`
- `app/src/main/java/com/memoryai/features/detail/ui/MemoryDetailScreen.kt` — `TimelineEventBlock`

### Recommended Fix

**Fix 1: Combine date + time in worker**
```kotlin
private suspend fun insertTimelineEvent(
    targetMemoryId: String,
    segment: AnalyzedSegment,
    date: ResolvedDate,
    now: Long
) {
    val eventMillis = parseDateTimeMillis(date.resolvedDate, date.resolvedTime) ?: return
    val isAllDay = date.isAllDay || date.resolvedTime.isNullOrBlank()
    
    val displayDate = try {
        val instant = Instant.ofEpochMilli(eventMillis)
        val zoned = instant.atZone(ZoneId.systemDefault())
        if (isAllDay) {
            zoned.toLocalDate().format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
        } else {
            zoned.format(DateTimeFormatter.ofPattern("MMM d, yyyy 'at' HH:mm"))
        }
    } catch (_: Exception) { date.originalText }
    
    val title = buildString {
        append(displayDate)
        append(" — ")
        append(segment.text.take(60))
    }
    // ...
}

private fun parseDateTimeMillis(dateStr: String?, timeStr: String?): Long? {
    if (dateStr.isNullOrBlank()) return null
    return try {
        Instant.parse(dateStr).toEpochMilli()
    } catch (_: DateTimeParseException) {
        try {
            val localDate = LocalDate.parse(dateStr, DateTimeFormatter.ISO_LOCAL_DATE)
            val localTime = if (!timeStr.isNullOrBlank()) {
                try { LocalTime.parse(timeStr) } catch (_: Exception) { LocalTime.MIDNIGHT }
            } else LocalTime.MIDNIGHT
            localDate.atTime(localTime)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: DateTimeParseException) { null }
    }
}
```

**Fix 2: Detail screen title should show resolved date**
The `TimelineEventBlock` already shows the resolved date on the second line. With Fix 1, the title would show "Apr 28, 2026 at 15:00 — tenho que ir no mercado..." which is much more informative.

---

## 7. Calendar — No Dot Indicators for Event Days

### Current State
The code DOES have dot indicators implemented in `DayCell`. A 4dp circle appears under dates where `hasEvent = true`, colored with `primaryContainer`.

### Root Cause
The dots work, but `datesWithEvents` depends on `TimelineEventEntity` rows existing. If:
1. The AI returns dates that don't parse (see issue #6), no `TimelineEventEntity` is created
2. The worker skips date insertion if `parseDueDateMillis()` returns null
3. Therefore: **no dots appear because no timeline events exist for those dates**

This is a **cascade failure** from issue #6. If the date parsing is fixed, calendar dots will automatically appear.

### Additional Issue
The `datesWithEvents` also includes `memoryDates` (dates when memories were created). So at minimum, dates when the user created memories should show dots. If they're not showing, the issue might be that `memoryDao.getByDateRange()` returns memories but the mapping to `LocalDate` fails silently.

### Affected Files
- `app/src/main/java/com/memoryai/features/calendar/ui/CalendarViewModel.kt`
- `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt`

### Recommended Fix
1. Fix date parsing (issue #6) to ensure `TimelineEventEntity` rows are created
2. Verify that `memoryDates` mapping works correctly (should show dots for memory creation dates regardless of AI analysis)

---

## 8. AI Status — Need Full JSON Request/Response Detail

### Current State
Each log entry shows:
- Provider name, CLOUD/LOCAL badge, latency, timestamp
- Expandable section with: mode, network, battery, background, fallbacks, error
- Input/output text (truncated to 500 chars, 6 lines) — only when logging is enabled

**Missing:**
- Full JSON request sent to AI
- Full JSON response received from AI
- No "view all" button for complete data
- Input/output truncated to 500 chars in UI and 2000 chars in DB

### Root Cause
The `AiProcessingLogEntity` stores `inputText` and `outputText` as plain strings, truncated at insert time. There is no field for raw JSON request/response. The UI truncates further to 500 chars.

### Affected Files
- `app/src/main/java/com/memoryai/core/database/entity/AiProcessingLogEntity.kt`
- `app/src/main/java/com/memoryai/features/aistatus/ui/AiStatusScreen.kt`
- `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt`

### Recommended Fix

**Database changes:**
1. Add `requestJson: String?` and `responseJson: String?` columns to `AiProcessingLogEntity`
2. In the worker, serialize the full request/response DTO to JSON strings and save them
3. Remove the 2000-char truncation on `inputText`/`outputText` (or increase to 10000)

**UI changes:**
1. Add a "View Details" button on each log entry
2. Clicking opens a **full-screen detail view** or **bottom sheet** showing:
   - All metadata (provider, target, reason, fallbacks, etc.)
   - Full input text (scrollable)
   - Full output text (scrollable)
   - Raw request JSON (scrollable, formatted)
   - Raw response JSON (scrollable, formatted)
3. Consider adding copy-to-clipboard buttons for debugging

**Worker changes:**
```kotlin
val requestJsonStr = if (loggingEnabled) {
    gson.toJson(AnalyzeMemoryRequest(
        text = textForAi?.take(5000) ?: "",
        language = settings.preferredLanguage,
        date = isoNow.take(10),
        taskType = "critical"
    ))
} else null

val responseJsonStr = if (loggingEnabled) {
    gson.toJson(result)  // Full AiAnalysisResult
} else null
```

---

## 9. Weekly Digest — Not in Recent Processing Log

### Current State
The `DigestViewModel.generateCurrentWeekDigest()` generates a weekly digest using Gemma local or cloud AI, but it **never writes to `AiProcessingLogDao`**. Therefore, digest generation does not appear in the "Recent Processing" section of AI Status.

### Root Cause
`DigestViewModel` does not inject or call `AiProcessingLogDao`. Only `UnifiedAnalysisWorker` writes processing logs.

### Affected Files
- `app/src/main/java/com/memoryai/features/digest/ui/DigestViewModel.kt`

### Recommended Fix
Inject `AiProcessingLogDao` and `UuidGenerator` into `DigestViewModel`. After generating the digest (whether via Gemma or cloud), insert a log entry:

```kotlin
aiProcessingLogDao.insert(
    AiProcessingLogEntity(
        id = uuidGenerator.generate(),
        memoryId = null,  // Digest is not tied to a single memory
        modelUsed = provider,  // "gemma" or "cloud_chat"
        promptType = "weekly_digest",
        inferenceMs = elapsedMs,
        success = true,
        createdAt = System.currentTimeMillis(),
        executionTarget = target,  // "local" or "cloud"
        routingReason = "weekly_digest_generation",
        providerName = provider,
        inputText = if (loggingEnabled) digestPrompt.take(5000) else null,
        outputText = if (loggingEnabled) content.take(5000) else null,
    )
)
```

Also log failures:
```kotlin
} catch (e: Exception) {
    aiProcessingLogDao.insert(
        AiProcessingLogEntity(
            id = uuidGenerator.generate(),
            modelUsed = "unknown",
            promptType = "weekly_digest",
            inferenceMs = 0,
            success = false,
            errorMessage = e.message?.take(500),
            createdAt = System.currentTimeMillis(),
        )
    )
}
```

---

## 10. Recent Processing — Better UI for Large Lists

### Current State
- Only shows **10 most recent** entries (`observeRecent(10)`)
- Uses `Column + verticalScroll` with a `for` loop — NOT `LazyColumn`
- No pagination, no "Load More" button, no search/filter
- Sits in the middle of the AI Status screen (not its own dedicated section)

### Root Cause
`AiStatusViewModel`:
```kotlin
val lastLogEntries = aiProcessingLogDao.observeRecent(10)
```

And in the screen, logs are rendered inside a non-lazy `Column`.

### Affected Files
- `app/src/main/java/com/memoryai/features/aistatus/ui/AiStatusScreen.kt`
- `app/src/main/java/com/memoryai/features/aistatus/ui/AiStatusViewModel.kt`
- `app/src/main/java/com/memoryai/core/database/dao/AiProcessingLogDao.kt`

### Recommended Fix

**Architecture:**
1. Add Paging 3 support to `AiProcessingLogDao`:
   ```kotlin
   @Query("SELECT * FROM ai_processing_log ORDER BY created_at DESC")
   fun pagingSource(): PagingSource<Int, AiProcessingLogEntity>
   ```
2. In the ViewModel, create a `Pager` with page size 20
3. In the UI, use `LazyColumn` with `collectAsLazyPagingItems()`

**UI improvements:**
1. Move "Recent Processing" to its own **dedicated screen** accessible via a "View All" button
2. The AI Status screen shows the last 5 entries + a "View All → " link
3. The dedicated screen has:
   - `LazyColumn` with paging
   - Filter chips: "All", "Cloud", "Local", "Failed"
   - Sort: newest first (default) or oldest first
   - Pull-to-refresh
   - Each entry has a "Details >" button (see issue #8)
4. Consider grouping by date (headers like "Today", "Yesterday", "Apr 25")

---

## 11. Voice Note — Not Being Processed by Cloud AI

### Current State
When Whisper is not available and cloud is enabled, the worker logs:
> "Skipping Whisper transcription, will rely on cloud AI for voice note analysis"

Then `textForAi` falls through to `memoryEntity.rawText` which is `"Voice note"`. The cloud AI receives "Voice note" as input and generates a meaningless analysis of the literal string.

### Root Cause
The `textForAi` resolution chain at line 200-203:
```kotlin
val textForAi = transcribedText           // null (Whisper skipped)
    ?: ocrText?.takeIf { ... }            // null (not a photo)
    ?: memoryEntity.rawText?.takeIf { ... } // "Voice note" (placeholder)
    ?: memoryEntity.processedText?.takeIf { ... }
```

The worker does NOT check if `rawText` is a placeholder before using it as AI input. "Voice note" passes the `isNotBlank()` check and gets sent to the cloud AI.

### Affected Files
- `app/src/main/java/com/memoryai/core/worker/UnifiedAnalysisWorker.kt`

### Recommended Fix

**Fix 1 (immediate, combined with issue #4):**
If the native STT transcript is saved as `rawText`, the worker will have real text even without Whisper.

**Fix 2 (worker-side safety):**
```kotlin
val textForAi = transcribedText
    ?: ocrText?.takeIf { it.isNotBlank() }
    ?: memoryEntity.rawText?.takeIf { raw ->
        raw.isNotBlank() && !VOICE_PLACEHOLDERS.any { raw.equals(it, ignoreCase = true) }
          && !PHOTO_PLACEHOLDERS.any { raw.equals(it, ignoreCase = true) }
    }
    ?: memoryEntity.processedText?.takeIf { it.isNotBlank() }
```

If `textForAi` is null after all fallbacks and the memory is a voice note with audio, the worker should either:
- Skip AI analysis and set status to `PENDING_RETRY` (waiting for transcription capability)
- Or attempt cloud transcription via the backend API

---

## Priority Matrix

| Priority | Issue | Impact | Effort |
|----------|-------|--------|--------|
| **P0** | #4 + #5 + #11: Voice note text not saved/processed | Core feature broken | Low |
| **P0** | #6 + #7: Date parsing ignores time, no calendar dots | Core feature broken | Low |
| **P1** | #1: Glass/blur effect on nav bar | Visual quality | Medium |
| **P1** | #2: Plus button clipping | UX quality | Low |
| **P1** | #8 + #9: Full debug detail + digest in logs | Debug capability | Medium |
| **P2** | #3: AI tab rename | Minor UX | Trivial |
| **P2** | #10: Processing list pagination | Scalability | Medium |

---

## Implementation Order

1. **Phase 1 — Critical Fixes** (issues #4, #5, #6, #7, #11)
   - Save native STT text as rawText in CaptureViewModel
   - Fix date+time parsing in UnifiedAnalysisWorker
   - Add placeholder check in textForAi resolution
   - All calendar dots will work after date fix

2. **Phase 2 — UX Polish** (issues #1, #2, #3)
   - Add blur RenderEffect to bottom nav bar
   - Replace dual AnimatedVisibility with Crossfade
   - Rename AI tab to "Chat"

3. **Phase 3 — Debug & Observability** (issues #8, #9, #10)
   - Add requestJson/responseJson to AiProcessingLogEntity (DB migration 4→5)
   - Add digest logging
   - Create dedicated processing log screen with paging
   - Add full detail view with JSON viewer
