# Memory AI — UX Flows & Screen Definitions

**Version:** 5.0 (New Screens: Meetings, Import, Reports, Widgets)
**Date:** 2026-04-25

---

## 1. App Navigation Map

```
                    ┌──────────────┐
                    │  App Launch   │
                    │  (Shortcut)   │
                    └──────┬───────┘
                           │
              ┌────────────┼────────────┐
              │            │            │
        ┌─────▼─────┐ ┌───▼──────┐ ┌──▼───────┐
        │  Capture   │ │ Main App │ │  Share    │
        │  Activity  │ │ (Tabs)   │ │ Receiver  │
        │  (F01)     │ │          │ │  (F17)    │
        └─────┬──────┘ └────┬─────┘ └──┬───────┘
              │             │           │
              │     ┌───────┼───────┐   │
              │     │       │       │   │
              │ ┌───▼──┐┌──▼──┐┌──▼──┐│
              │ │ Feed ││Search││ Cal ││
              │ │      ││     ││     ││
              │ └──┬───┘└──┬──┘└──┬──┘│
              │    │       │      │    │
              │ ┌──▼───┐┌──▼──┐┌─▼──┐│
              │ │People││Asst.││Set. ││
              │ │      ││     ││     ││
              │ └──────┘└─────┘└─────┘│
              │                       │
              └───────────────────────┘
```

### Bottom Navigation Tabs (5)

| Tab | Icon | Screen | Primary feature |
|-----|------|--------|----------------|
| Feed | 📝 (notes icon) | Home feed with memory cards | F01-F04 |
| Search | 🔍 (magnifier) | Search + results | F05, F10 |
| Calendar | 📅 (calendar) | Internal calendar + timeline | F08, F14 |
| People | 👥 (people) | People Hub | F13 |
| Settings | ⚙️ (gear) | Preferences, export, account | F06 |

### Secondary Screens (accessible from tabs/actions)

| Screen | Entry Point | Feature |
|--------|-------------|---------|
| Meeting Mode | Long-press mic OR "New Meeting" in Capture | F21 |
| Reports | Icon on Feed top bar OR assistant chat | F19 |
| Bulk Import | Settings → Import Notes | F22 |
| AI Download | First launch (auto) | System |
| Memory Detail | Tap any memory card | All |
| Conversational Assistant | Chat tab in Feed | F12 |
| Digest | Push notification OR Reports screen | F16 |
| Action Items | Filter in Feed OR dedicated section | F07, F18 |

---

## 2. Screen-by-Screen Definitions

### 2.1 Capture Screen (F01)

**Entry:** Home screen shortcut tap OR floating action button in app

```
┌─────────────────────────────────┐
│                                 │
│                                 │
│         ╭─────────────╮         │
│        │   WAVEFORM    │        │
│        │   ANIMATION   │        │
│         ╰─────────────╯         │
│                                 │
│    "I'm listening..."           │
│                                 │
│   ┌─────────────────────────┐   │
│   │  Real-time transcription │   │
│   │  appears here as you    │   │
│   │  speak...               │   │
│   └─────────────────────────┘   │
│                                 │
│         ┌──────────┐            │
│         │   DONE   │            │
│         └──────────┘            │
│                                 │
│  Auto-stops after 2s silence    │
└─────────────────────────────────┘
```

**States:**
- `Recording` — Waveform active, text appearing
- `Processing` — Brief spinner, "Processing..."
- `Saved` — Toast "Memory saved ✓", auto-close (1s)
- `Error` — "Couldn't hear you. Try again?" with retry button

### 2.2 Feed Screen (Home)

**Entry:** App launch, Feed tab

```
┌─────────────────────────────────┐
│  Memory AI              🔔  👤  │
│─────────────────────────────────│
│                                 │
│  ┌─ TODAY ──────────────────┐   │
│  │ ☐ Call the dentist       │   │
│  │   Due: Tomorrow · ⚡ High │   │
│  │   [Done] [Snooze]        │   │
│  └──────────────────────────┘   │
│                                 │
│  ┌─ 💡 IDEA ───────────────┐   │
│  │ "Coffee subscription     │   │
│  │  business model"         │   │
│  │  2 hours ago · Related(2)│   │
│  └──────────────────────────┘   │
│                                 │
│  ┌─ 👤 PERSON ─────────────┐   │
│  │ Ana likes Natura perfume │   │
│  │  Birthday: Jun 12        │   │
│  │  Yesterday               │   │
│  └──────────────────────────┘   │
│                                 │
│  ┌─ 🛒 SHOPPING ───────────┐   │
│  │ ☐ Buy milk              │   │
│  │ ☐ Buy eggs              │   │
│  │  Today                   │   │
│  └──────────────────────────┘   │
│                                 │
│ ┌────────────────────────────┐  │
│ │ 💬 What are you thinking?  │  │
│ └────────────────────────────┘  │
│                                 │
│  ┌────┐                   🎤   │
│─────────────────────────────────│
│ Feed  Search  Cal  People  Set  │
└─────────────────────────────────┘
```

**Memory Card Components:**
- Category icon + label (top-left)
- Memory text (main content)
- Time-ago label
- Urgency indicator (colored dot: red/yellow/green)
- Action buttons (if actionable: Done/Snooze)
- "Related" count (if chains exist)
- Swipe left to archive
- Swipe right to mark done (if actionable)
- Tap to open detail

**Floating Action Button:** Microphone icon (🎤) — triggers capture

### 2.3 Memory Detail Screen

**Entry:** Tap any memory card

```
┌─────────────────────────────────┐
│  ← Back              ⋮ (menu)   │
│─────────────────────────────────│
│                                 │
│  💡 IDEA                        │
│  ─────────────────────          │
│  "Coffee subscription business  │
│   model — recurring delivery    │
│   of specialty beans"           │
│                                 │
│  🕐 April 24, 2026 at 3:15 PM  │
│  🎤 Voice capture (0:12)  ▶    │
│                                 │
│  ── MEANING ──────────────────  │
│  Intent: Creative thought       │
│  Urgency: None                  │
│  Actions: None detected         │
│                                 │
│  ── ENTITIES ─────────────────  │
│  📦 Product: coffee, beans      │
│  💰 Model: subscription         │
│                                 │
│  ── RELATED (2) ──────────────  │
│  ┌ "App for tracking pet       │
│  │  medications" — Mar 20       │
│  └ "Subscription model idea"   │
│    — Mar 5                      │
│                                 │
│  ── ACTIONS ──────────────────  │
│  [Edit] [Share] [Archive]       │
│                                 │
└─────────────────────────────────┘
```

### 2.4 Search Screen (F05, F10)

```
┌─────────────────────────────────┐
│  ┌──────────────────────────┐   │
│  │ 🔍 Search memories...    │   │
│  └──────────────────────────┘   │
│                                 │
│  Filters: [All▾] [This week▾]  │
│           [Any category▾]       │
│                                 │
│  ── RESULTS ──────────────────  │
│                                 │
│  ┌ "Plumber Carlos quoted      │
│  │  R$2,500 for the kitchen"   │
│  │  Mar 15 · 💰 Financial      │
│  └──────────────────────────┘  │
│                                 │
│  ┌ "Decided to go with the     │
│  │  <b>plumber</b>"            │
│  │  Mar 20 · ☐ Task            │
│  └──────────────────────────┘  │
│                                 │
│  🎤 "Ask me anything about     │
│      your memories..."          │
│                                 │
│─────────────────────────────────│
│ Feed  Search  Cal  People  Set  │
└─────────────────────────────────┘
```

### 2.5 Calendar Screen (F08, F14)

```
┌─────────────────────────────────┐
│  Calendar           [Today] ▾   │
│─────────────────────────────────│
│                                 │
│     April 2026                  │
│  Mo Tu We Th Fr Sa Su           │
│              1  2  3  4         │
│   5  6  7  8  9 10 11          │
│  12 13 14 15 16 17 18          │
│  19 20 21 22 23 24●25          │
│  26 27 28 29 30                 │
│                                 │
│  (● = today, dots = has events) │
│                                 │
│  ── TODAY (Apr 25) ───────────  │
│  ⚡ Call the dentist (overdue)  │
│  📅 Team meeting at 3pm        │
│                                 │
│  ── UPCOMING ─────────────────  │
│  Apr 28: Send report to João   │
│  May 5: Ana's birthday (gift!) │
│  Jul 1: Car inspection         │
│                                 │
│  ── OVERDUE ──────────────────  │
│  Apr 23: Pick up dry cleaning  │
│                                 │
│─────────────────────────────────│
│ Feed  Search  Cal  People  Set  │
└─────────────────────────────────┘
```

### 2.6 People Hub (F13)

```
┌─────────────────────────────────┐
│  People              🔍 Search  │
│─────────────────────────────────│
│                                 │
│  ┌──┐ Ana (sister)             │
│  │ A│ 23 memories · Jun 12 🎂  │
│  └──┘ "Likes Natura perfume"   │
│                                 │
│  ┌──┐ João (colleague)         │
│  │ J│ 12 memories              │
│  └──┘ "Send report link" (!)   │
│                                 │
│  ┌──┐ Dr. Silva                │
│  │ D│ 5 memories               │
│  └──┘ "Reduce sodium intake"   │
│                                 │
│  ┌──┐ Carlos (plumber)         │
│  │ C│ 3 memories               │
│  └──┘ "Quote: R$2,500"         │
│                                 │
│─────────────────────────────────│
│ Feed  Search  Cal  People  Set  │
└─────────────────────────────────┘
```

### 2.7 Conversational Assistant (F12)

```
┌─────────────────────────────────┐
│  ← Memory Assistant             │
│─────────────────────────────────│
│                                 │
│         ┌──────────────────┐    │
│         │ What did I say   │    │
│         │ about the plumber?│   │
│         └──────────────────┘    │
│                                 │
│  ┌──────────────────────────┐   │
│  │ On March 15 you saved:   │   │
│  │ "Plumber Carlos quoted   │   │
│  │  R$2,500 for the kitchen,│   │
│  │  can start next month."  │   │
│  │                          │   │
│  │ On March 20:             │   │
│  │ "Decided to go with the  │   │
│  │  plumber."               │   │
│  │                          │   │
│  │ I don't have a record of │   │
│  │ confirming. Want me to   │   │
│  │ create a reminder to     │   │
│  │ call?                    │   │
│  │                          │   │
│  │ [Yes, remind me] [No]    │   │
│  └──────────────────────────┘   │
│                                 │
│  ┌──────────────────────────┐   │
│  │ Type or 🎤 speak...      │   │
│  └──────────────────────────┘   │
└─────────────────────────────────┘
```

### 2.8 Settings Screen

```
┌─────────────────────────────────┐
│  Settings                       │
│─────────────────────────────────│
│                                 │
│  ── CAPTURE ──────────────────  │
│  Silence timeout        [2.0s]  │
│  Auto-close after save   [ON]   │
│  Default capture mode  [Quick]  │
│                                 │
│  ── INTELLIGENCE ─────────────  │
│  Auto-categorization     [ON]   │
│  Smart reminders         [ON]   │
│  Memory chains           [ON]   │
│  Weekly digest day  [Sunday ▾]  │
│  Digest time         [6:00 PM]  │
│                                 │
│  ── PRIVACY ──────────────────  │
│  App lock (biometric)    [OFF]  │
│  Cloud sync (Pro)        [OFF]  │
│                                 │
│  ── DATA ─────────────────────  │
│  Export all data            →   │
│  Backup now                 →   │
│  Storage used         142 MB    │
│  Total memories          847    │
│                                 │
│  ── ABOUT ────────────────────  │
│  Version              1.0.0     │
│  Tier                  Free     │
│  [Upgrade to Pro — $6.99/mo]    │
│                                 │
│─────────────────────────────────│
│ Feed  Search  Cal  People  Set  │
└─────────────────────────────────┘
```

---

## 3. Key User Flows

### 3.1 Quick Capture Flow (Primary)

```
Home Screen → Tap shortcut → Mic active → Speak → Silence 2s →
Auto-stop → Processing (< 1s) → "Saved ✓" → Return to home

Total time: 3-5 seconds
```

### 3.2 Stream Splitting Flow

```
Capture → Long recording (multiple topics) → Transcription →
AI splits into N segments → Review card:
"I created 4 memories from your recording"
[View all] [OK]

If user taps [View all]:
Shows 4 memory cards with individual categories, entities, actions
User can: edit, merge, delete any split
```

### 3.3 Smart Reminder Flow

```
User says: "Call the dentist tomorrow"
→ Memory saved → Time Intelligence: "tomorrow" = Apr 26
→ Meaning Engine: Action = "Call", Person = "dentist", Urgency = High
→ Timeline event created: Apr 26
→ Reminder scheduled: Apr 26, 9:00 AM

Next morning:
Push notification: "📅 Today: Call the dentist"
[Done ✓] [Snooze 1h] [Open]

User taps [Done]:
→ Action item marked complete
→ Memory updated with completion timestamp
```

### 3.4 Search → Find → Act Flow

```
User opens Search → Types "plumber"
→ FTS5 results: 2 memories about plumber
→ Taps first result → Memory detail
→ Sees: "Plumber Carlos, R$2,500, phone: 11 98765-4321"
→ Action available: [Call Carlos] (taps phone number)
```

### 3.5 People Hub Flow

```
User going to meet Ana → Opens People Hub → Taps "Ana"
→ Sees all memories about Ana:
  - Birthday: June 12
  - Likes blue, Natura perfume
  - School play on the 15th
  - Pending: buy birthday gift
→ Prepared for conversation with context
```

---

## 4. Design Principles

### 4.1 Visual Language
- **Clean and minimal.** No visual clutter. White space is a feature.
- **Card-based.** Every memory is a card. Cards are the universal unit.
- **Color = category.** Each category has a subtle accent color.
- **Motion = feedback.** Smooth animations for save, delete, and transition.

### 4.2 Typography
- Large, readable text (16sp body minimum)
- Bold headings for categories
- Monospace for dates/times
- Memory text in regular weight, metadata in light weight

### 4.3 Color Palette

| Category | Accent Color | Hex |
|----------|-------------|-----|
| Task | Blue | #4A90D9 |
| Idea | Amber | #F5A623 |
| Person | Teal | #2DBCB6 |
| Event | Purple | #9B59B6 |
| Health | Rose | #E74C6F |
| Financial | Green | #27AE60 |
| Shopping | Orange | #E67E22 |
| Location | Indigo | #3F51B5 |
| Learning | Cyan | #00BCD4 |
| General | Gray | #78909C |

### 4.4 Urgency Indicators
- **High:** Red dot + red left border
- **Medium:** Yellow dot
- **Low:** Green dot
- **None:** No indicator

---

---

## 5. New Screens (F19-F24)

### 5.1 Meeting Mode Screen (F21)

**Entry:** Long-press mic button OR "New Meeting" option in capture menu

```
┌─────────────────────────────────┐
│  ← Back         Meeting Mode    │
│─────────────────────────────────│
│                                 │
│          ⏱️ 00:14:32            │
│                                 │
│      🔴 Meeting in progress     │
│                                 │
│  ┌───────────────────────────┐  │
│  │ Live preview text...      │  │
│  │ "...and I think we should │  │
│  │  focus on the mobile..."  │  │
│  └───────────────────────────┘  │
│                                 │
│  Chunks: ████░░  3/6 analyzed   │
│                                 │
│  ┌───────────────────────────┐  │
│  │      🔲 End Meeting       │  │
│  └───────────────────────────┘  │
│                                 │
└─────────────────────────────────┘
```

**After meeting ends → Meeting Summary Card:**
```
┌─────────────────────────────────┐
│ 🎙️ Meeting  •  32 min  •  3 👥  │
│─────────────────────────────────│
│                                 │
│ Summary:                        │
│ Discussed Q3 roadmap. Decided   │
│ to prioritize mobile-first.     │
│ João will prepare the proposal. │
│                                 │
│ Action Items:                   │
│ ☐ João: Prepare proposal by Fri│
│ ☐ Ana: Review budget estimates  │
│ ☐ You: Set up dev environment   │
│                                 │
│ Decisions:                      │
│ ✓ Mobile-first approach         │
│ ✓ Launch target: July           │
│                                 │
│ [📄 Full transcript]            │
└─────────────────────────────────┘
```

### 5.2 Reports Screen (F19)

**Entry:** Bottom tab → Feed → Reports icon (top bar) OR assistant chat

```
┌─────────────────────────────────┐
│  Reports              📊        │
│─────────────────────────────────│
│                                 │
│  [Today] [This Week] [Month]   │
│  [Custom range...]              │
│                                 │
│  ┌───────────────────────────┐  │
│  │ 📊 This Week — Apr 21-25  │  │
│  │                           │  │
│  │ You saved 18 memories.    │  │
│  │                           │  │
│  │ ⏰ Time-Sensitive (3)     │  │
│  │   • Doctor Tue 2pm        │  │
│  │   • Ana birthday 11 days  │  │
│  │   • Car inspect Jul 15    │  │
│  │                           │  │
│  │ ☐ Pending Tasks (4)       │  │
│  │   • Buy milk              │  │
│  │   • Call dentist           │  │
│  │   • Send report to João   │  │
│  │   • Pick up dry cleaning   │  │
│  │                           │  │
│  │ 💡 Ideas (2)              │  │
│  │ 👥 People: Ana(5) João(3) │  │
│  │                           │  │
│  │ 🔍 Pattern: Headaches 3x  │  │
│  │   (Mon, Wed, Fri — after  │  │
│  │    lunch)                  │  │
│  │                           │  │
│  │ [Share report]             │  │
│  └───────────────────────────┘  │
└─────────────────────────────────┘
```

### 5.3 Bulk Import Screen (F22)

**Entry:** Settings → Import Notes

```
┌─────────────────────────────────┐
│  ← Back       Import Notes      │
│─────────────────────────────────│
│                                 │
│  Paste your notes below.        │
│  AI will separate and analyze   │
│  each note automatically.       │
│                                 │
│  ┌───────────────────────────┐  │
│  │                           │  │
│  │  (paste text here)        │  │
│  │                           │  │
│  │                           │  │
│  │                           │  │
│  └───────────────────────────┘  │
│                                 │
│  ┌───────────────────────────┐  │
│  │     Process with AI       │  │
│  └───────────────────────────┘  │
│                                 │
└─────────────────────────────────┘
```

**After processing:**
```
┌─────────────────────────────────┐
│  ← Back     Import — 8 notes   │
│─────────────────────────────────│
│                                 │
│  ☑ 🛒 Buy batteries            │
│  ☑ 📅 Doctor appointment Fri   │
│  ☑ 💡 App idea: pet tracker    │
│  ☑ 👤 João's new address       │
│  ☑ ☐ Send invoice to client    │
│  ☐ 📝 Random thought (skip?)   │
│  ☑ 💰 Electric bill R$180      │
│  ☑ ❤️ Take vitamins daily      │
│                                 │
│  ┌───────────────────────────┐  │
│  │    Import 7 selected      │  │
│  └───────────────────────────┘  │
│                                 │
└─────────────────────────────────┘
```

### 5.4 AI Download Screen (First Launch)

```
┌─────────────────────────────────┐
│                                 │
│           🧠                    │
│        Memory AI                │
│                                 │
│  Downloading your AI brain...   │
│  ████████████░░░░░░  62%        │
│                                 │
│  We're installing AI directly   │
│  on YOUR phone. Once done:      │
│                                 │
│  ✓ No data ever leaves your     │
│    phone                        │
│  ✓ Works completely offline     │
│  ✓ Your memories are 100%       │
│    private                      │
│                                 │
│  One-time download (1.6 GB)     │
│  WiFi recommended               │
│                                 │
│  ┌───────────────────────────┐  │
│  │  Start using now          │  │
│  │  (AI unlocks when ready)  │  │
│  └───────────────────────────┘  │
│                                 │
└─────────────────────────────────┘
```

### 5.5 Widget Layouts (F20)

**Quick Capture Widget (2x1):**
```
┌────────────────────────────┐
│  🎙️ Voice │ ✏️ Text │ 🔍  │
└────────────────────────────┘
```

**Today Widget (2x2):**
```
┌────────────────────────────┐
│ Memory AI — Today          │
│ ⏰ Call dentist (9am)      │
│ ☐ Buy milk                 │
│ ☐ Send report to João      │
│ 📊 3 tasks • 2 upcoming    │
└────────────────────────────┘
```

**Recent Memories Widget (4x2):**
```
┌────────────────────────────────────────┐
│ Memory AI — Recent                     │
│ 🛒 Buy milk                  2min ago  │
│ 📅 Call dentist tomorrow     15min ago │
│ 👤 Ana birthday next week   1 hr ago  │
│ 💡 Coffee subscription idea 3 hr ago  │
│                                        │
│ 🎙️  ✏️  🔍                             │
└────────────────────────────────────────┘
```

---

*These wireframes define the visual structure. Actual Compose implementation should follow the Stitch design system (see `docs/design/stitch/DESIGN-EXTRACTION.md`) with the color palette defined above.*
