# Memory AI — Product Vision

> Your second brain. Press, speak, remember.

**Date:** 2026-04-24
**Status:** Ideation / Initial Sketch

---

## 1. The Problem

We constantly need to remember things — tasks, dates, names, preferences, ideas, conversations, locations. Our brains aren't reliable for storage. Current note-taking apps require too many steps: unlock phone, find app, open it, navigate to "new note", type or tap record, organize into folders. By the time you do all that, you've either forgotten the thought or decided it wasn't worth the effort.

**The friction kills the habit.**

---

## 2. The Vision

Memory AI is a **voice-first personal memory assistant** that eliminates all friction between having a thought and saving it forever. One long-press on your phone icon, and you're already recording. Say what you need to remember. Done. The AI handles transcription, categorization, and organization.

When you need to recall something, just ask — by voice or text — as if asking a friend: *"What color does my sister like?"*, *"What am I doing on the 25th?"*, *"Where did I park?"*

**Core promise:** Save in 2 seconds. Find in 3 seconds. Never forget anything.

---

## 3. Target Platforms

### 3.1 Android (Native — Primary)

The primary platform because of **Android App Shortcuts** — the feature where you long-press the app icon and get direct actions without opening the full app.

**Why Android-native is essential:**

- **Static Shortcuts** — Defined in `shortcuts.xml`, appear on long-press. Example: "New Voice Memory" shortcut that launches directly into the voice capture screen.
- **Dynamic Shortcuts** — Updated at runtime. Example: "Continue last memory", "Ask about today's schedule".
- **Pinned Shortcuts** — User places a dedicated shortcut widget on their home screen. Example: A single "Speak" button on the home screen that goes straight to voice capture.
- **Direct Activity Launch** — The shortcut can point to a specific Activity (e.g., `VoiceCaptureActivity`) that bypasses the main screen entirely.

**Android also provides:**
- Background speech recognition via `SpeechRecognizer` API
- Always-on voice trigger potential (future)
- Notification quick actions for memory recall
- Widgets for recent memories or quick capture

### 3.2 Web (PWA — Secondary)

A Progressive Web App that provides the full Memory AI experience in the browser.

**Web App Shortcuts** (via `manifest.json`) offer similar quick-access functionality:

```json
{
  "shortcuts": [
    {
      "name": "New Voice Memory",
      "url": "/capture?mode=voice",
      "icon": "icons/mic.png"
    },
    {
      "name": "Search Memories",
      "url": "/search",
      "icon": "icons/search.png"
    }
  ]
}
```

When installed as PWA on Android, these shortcuts appear in the same long-press menu. On desktop, they appear in the right-click context menu of the taskbar icon.

**Web Speech API** (`SpeechRecognition`) enables browser-based voice capture without native code.

---

## 4. Core Features

### 4.1 Instant Voice Capture (Priority #1)

The single most important feature. The entire UX is designed around this flow:

```
Long-press app icon
  → "New Voice Memory" shortcut
    → Voice capture screen (mic already listening)
      → User speaks
        → Real-time transcription displayed
          → Auto-save when silence detected
            → Brief confirmation ("Memory saved ✓")
              → Screen closes automatically
```

**Key requirements:**
- **Zero taps to start recording** — The screen opens with the mic already active
- **Real-time transcription** — User sees their words appearing as they speak
- **Auto-save on silence** — No "save" button needed (though manual save/cancel available)
- **Instant dismiss** — After saving, the screen closes (or user can continue adding)
- **Offline support** — Queue memories for sync when online

### 4.2 Text Capture (Secondary Input)

For situations where voice isn't possible (meetings, quiet environments):

- Quick text input on the same capture screen
- Toggle between voice and text mode
- Same instant-save behavior
- Keyboard opens immediately when text mode is selected

### 4.3 Memory Display & Organization

Memories should be displayed beautifully and be easy to browse. Multiple visualization approaches:

**Card-based timeline (default view):**
- Each memory is a card with transcribed text, timestamp, and AI-generated tags
- Cards are chronologically ordered (newest first)
- Color coding by category (automatic)
- Visual indicators for memory type (voice icon, text icon, calendar icon, location pin)

**Other views:**
- **Calendar view** — Memories plotted on a calendar when they contain dates
- **Map view** — Memories with locations shown on a map
- **Category clusters** — Grouped by AI-detected topics (family, work, health, ideas, tasks)
- **Search results** — Clean list with highlighted matches
- **Favorites/Pinned** — Starred memories always accessible

**Card design ideas:**
- Gradient backgrounds based on category
- Subtle animations on scroll
- Expandable cards (tap to see full memory + metadata)
- Related memories suggested at the bottom of each card
- Voice memories show a waveform visualization with playback option

### 4.4 AI-Powered Search (Priority #2)

Natural language search across all memories. This is NOT keyword search — it's semantic understanding.

**Examples:**
| User asks | AI understands |
|---|---|
| "What color does my sister like?" | Searches for memories mentioning sister + color/preference |
| "What am I doing on the 25th?" | Finds memories with dates near the 25th |
| "Where did I leave my keys?" | Looks for location-related memories about keys |
| "What did I say about the project deadline?" | Finds work-related memories about deadlines |
| "Remind me about that restaurant" | Finds food/restaurant-related memories |

**Search can be:**
- **Voice** — Same long-press shortcut pattern: "Ask Memory" shortcut → speak question → see results
- **Text** — Type a question in the search bar
- **Conversational** — Follow-up questions refine results ("Not that one, the other restaurant, in downtown")

### 4.5 AI Smart Categorization (Future Enhancement)

The AI analyzes each memory and automatically enriches it:

**Date detection:**
- "Doctor appointment on March 15th" → Creates a calendar event memory card
- Shows countdown ("in 3 days")
- Optional: sync with Google Calendar / device calendar

**Location detection:**
- "I parked on level 3, section B at the mall" → Tags with location type
- Future: attach GPS coordinates if available at capture time
- Map pin on the memory card

**Person detection:**
- "Mom's birthday is June 12th" → Tags with person "Mom" and date
- Builds a "People" section with all memories about each person

**Task detection:**
- "I need to buy milk and eggs" → Marks as actionable task
- Shows checkbox UI
- Can be marked as done

**Topic clustering:**
- Automatically groups: Health, Family, Work, Finance, Ideas, Shopping, Travel, etc.
- Learns custom categories over time based on user patterns

**Sentiment & importance:**
- Detects urgency ("URGENT: call the bank tomorrow")
- Highlights time-sensitive memories

---

## 5. User Experience Principles

### 5.1 Speed Above Everything

| Action | Target Time |
|---|---|
| Open voice capture (from shortcut) | < 1 second |
| Start transcription | Immediate (already listening) |
| Save a memory | 0 taps (auto-save on silence) |
| Search by voice | < 1 second to start |
| Find a memory | < 3 seconds |

### 5.2 Voice-First, Text-Second

- Every interaction can be done by voice
- Text is the fallback, never the default
- Voice UI should feel natural, not robotic

### 5.3 Beautiful but Not Distracting

- The UI should be visually appealing (modern cards, smooth animations)
- But it should never get in the way of the core actions: save and search
- Minimal chrome, maximum content

### 5.4 Smart Defaults, No Configuration

- AI handles categorization — user never has to create folders or tags
- Auto-save means no "save" button anxiety
- Works immediately after install — no onboarding walls

---

## 6. Android App Shortcuts — Technical Detail

Android App Shortcuts are the key differentiator for the mobile experience.

### 6.1 Types of Shortcuts

**Static Shortcuts (always available):**
- Defined in `res/xml/shortcuts.xml`
- Available immediately after install
- "New Voice Memory" — opens `VoiceCaptureActivity`
- "Search Memories" — opens `SearchActivity` with voice input ready

**Dynamic Shortcuts (context-aware):**
- Created/updated via `ShortcutManager` API
- "Continue: [last memory preview]" — reopens last unsaved draft
- "Today's memories" — shows today's entries
- Updated based on usage patterns

**Pinned Shortcuts (user-placed):**
- User can drag a "Quick Capture" button to home screen
- One-tap access to voice capture
- Custom icon (microphone design)

### 6.2 Shortcut Flow

```
[Home Screen] → Long-press Memory AI icon
  ├── 🎤 New Voice Memory    → VoiceCaptureActivity (mic active)
  ├── 🔍 Search Memories     → SearchActivity (voice input ready)
  └── 📋 Recent Memories     → MainActivity (recent tab)
```

### 6.3 Pinned Widget Alternative

A home screen widget that shows:
- A large microphone button (tap to capture)
- Last 2-3 memories as a scrollable mini-list
- Search bar

---

## 7. Technology Considerations

### 7.1 Android App

| Layer | Options to Evaluate |
|---|---|
| Language | Kotlin |
| Architecture | MVVM + Clean Architecture |
| Speech-to-Text | Android SpeechRecognizer / Google Cloud Speech / Whisper API |
| AI/LLM | OpenAI API / local model for categorization |
| Storage | Room (local SQLite) + cloud sync |
| UI | Jetpack Compose (modern declarative UI) |

### 7.2 Web App (PWA)

| Layer | Options to Evaluate |
|---|---|
| Framework | React / Next.js or similar |
| Speech-to-Text | Web Speech API / Whisper API |
| AI/LLM | OpenAI API for search and categorization |
| Storage | IndexedDB (local) + cloud sync |
| PWA | Service Workers, Web App Manifest with shortcuts |

### 7.3 Backend (Shared)

| Layer | Options to Evaluate |
|---|---|
| API | Node.js + Express or similar |
| Database | PostgreSQL (structured) + Vector DB (semantic search) |
| AI | OpenAI embeddings for semantic search, GPT for natural language queries |
| Auth | OAuth2 / passkeys |
| Sync | Real-time sync between devices |

### 7.4 AI Architecture

**Memory ingestion pipeline:**
```
Voice/Text input
  → Transcription (if voice)
    → AI analysis:
        - Extract entities (people, dates, locations, tasks)
        - Generate embedding vector (for semantic search)
        - Auto-categorize (topic, sentiment, urgency)
        - Detect actionable items
    → Store: text + metadata + embedding
```

**Search pipeline:**
```
Voice/Text query
  → Transcription (if voice)
    → Generate query embedding
      → Vector similarity search (semantic match)
      → LLM-powered answer generation (conversational response)
        → Display results with context
```

---

## 8. Monetization Ideas (Future)

- **Free tier:** X memories/month, basic search
- **Pro tier:** Unlimited memories, AI categorization, calendar sync, advanced search
- **Could integrate** with existing GoBrunch/Febracorp infrastructure

---

## 9. Name Exploration

Primary candidate: **Memory AI**

Other ideas to consider:
- **Memora** (memory + AI feel)
- **MindKeep**
- **Recall AI**
- **Brainbox**
- **Noted AI**
- **Remember** (simple, direct)

---

## 10. Success Metrics

| Metric | Target |
|---|---|
| Time from intent to saved memory | < 5 seconds |
| Daily active usage | User saves 3+ memories/day |
| Search accuracy | 90%+ relevant first result |
| Retention | 60%+ weekly retention |

---

## 11. Phase Roadmap (Rough)

### Phase 1 — Core (MVP)
- Android app with App Shortcuts
- Voice capture with real-time transcription
- Text capture fallback
- Basic card-based memory display (timeline)
- Simple text search
- Local storage

### Phase 2 — Intelligence
- AI-powered semantic search (ask questions naturally)
- Auto-categorization (topics, people, dates, locations)
- Cloud sync between devices
- PWA web app with same core features

### Phase 3 — Smart Features
- Calendar event creation from date memories
- Location tagging and map view
- Task detection with checkbox UI
- Person profiles (all memories about each person)
- Conversational follow-up search

### Phase 4 — Ecosystem
- Widget for Android home screen
- Notification reminders for time-sensitive memories
- Export/share memories
- Integration with calendars, maps, contacts
- Multi-language support

---

*This document captures the initial vision as described on 2026-04-24. It will evolve as decisions are made and development begins.*
