# UI Fidelity Final Report — Stitch Alignment Pass

**Date:** 2026-04-27
**Status:** Implementation complete, build successful, APK ready.

---

## Summary of Changes

### 1. Theme Tokens (StitchColors, StitchShapes, StitchSpacing)

| Token | Change | Source |
|-------|--------|--------|
| `StitchShapes.cardXl` | Added `RoundedCornerShape(20.dp)` for memory cards | `02-main-feed.html`: `rounded-[20px]` |
| `StitchShapes.bottomNav` | Added `RoundedCornerShape(topStart=32, topEnd=32)` | `02-main-feed.html`: `rounded-t-[32px]` |
| `StitchShapes.expandedNav` | Added `RoundedCornerShape(32.dp)` | `02-main-feed-expanded-capture.html`: `rounded-[32px]` |
| `StitchColors.navInactive` | Added `#94A3B8` (slate-400) | `02-main-feed.html`: `text-slate-400` |
| `StitchColors.navActive` | Added `#3F51B5` (indigo-600) | `02-main-feed.html`: `text-indigo-600` |
| `StitchColors.primaryFixedDim` | Added `#BAC3FF` | DESIGN-EXTRACTION.md |
| `StitchColors.cardWhite*` | Added 60/70/80/90% white transparency | Glass panel definitions |
| `StitchColors.scrimDark` | Added `0x662F3037` | Expanded capture overlay |
| `StitchColors.borderWhite*` | Added 20/40/50% white borders | Card and nav borders |

### 2. Shared Components

| Component | File | Status | Notes |
|-----------|------|--------|-------|
| **GlassCard** | `ui/components/GlassCard.kt` | NEW | `bg-white/80` + shadow + rounded-[20px] + border |
| **GlassPanelCard** | `ui/components/GlassCard.kt` | NEW | `bg-white/70` + shadow + rounded-[24px] + border |
| **StitchAppBar** | `ui/components/StitchAppBar.kt` | NEW | Avatar placeholder + "Memory AI" title + trailing icon |
| **MemoryCard** | `ui/components/MemoryCard.kt` | UPDATED | Card shape → `cardXl` (20px); border → `white/50`; added title/body split; metadata row with mic duration; category badge → pill |
| **CategoryBadge** | `ui/components/CategoryBadge.kt` | UPDATED | Shape → `rounded-full` pill; font size → 10sp with wider tracking; removed icon (Stitch uses text-only chips) |
| **ProcessingBadge** | `ui/components/ProcessingBadge.kt` | UPDATED | Shape → pill; added `auto_awesome` icon; added subtle border |
| **BottomNavBar** | `navigation/BottomNavBar.kt` | REWRITTEN | See section below |

### 3. Bottom Navigation / Expandable Capture

**Default state** (matches `02-main-feed.html`):
- Shape: `rounded-t-[32px]` (flat bottom, rounded top) — was `rounded-full`
- Items: Home / Explore / **+** / Calendar / **AI Chat** — was Home/Explore/Mic/Calendar/Settings
- Center button: `+` (add) icon — was mic icon
- Background: `bg-white/70` — was `bg-white/60` pill
- Shadow: Top-only shadow — was all-around elevation
- Active state: Scale 1.10 + filled icon + `#3F51B5` color
- Inactive state: `slate-400` color + outlined icon
- Labels: 10sp metadata below each icon
- Height: 90dp with 24dp bottom padding

**Expanded state** (matches `02-main-feed-expanded-capture.html`):
- Triggered by tapping center `+`
- Full-screen scrim overlay (`inverse-surface/40`)
- Floating pill bar with margins (`rounded-[32px]`, `mx-24dp`, `my-24dp`)
- Three actions: **Keyboard** (left) / **Mic** (center, elevated) / **Camera** (right)
- Center mic: 80dp, `bg-primary`, elevated -32dp, indigo shadow
- Smooth animation: fade + scale transition
- Dismiss: tap scrim, or choose action

**Exit behavior:**
- Tapping any capture option dismisses expanded state and triggers action
- Tapping scrim (outside) returns to default nav
- Voice → launches CaptureActivity
- Text → triggers text capture signal (opens TextCaptureSheet in FeedScreen)
- Photo → triggers photo capture signal (opens camera)

### 4. Screen-by-Screen Report

#### 01 — AI Download / Onboarding (`AiSetupScreen.kt`)
- **Reference:** `01-ai-download.html`
- **Already matches:** Ambient glow orbs, centered layout, progress indicator, benefits panel
- **Preserved functional deltas:** Wi-Fi detection, skip button, WorkManager download, model selection
- **Remaining gap:** Progress bar shimmer could be refined; benefits panel glass effect is approximate

#### 02 — Main Feed / Home (`FeedScreen.kt`)
- **Reference:** `02-main-feed.html`
- **Now matches:**
  - Top app bar with avatar placeholder + "Memory AI" + settings icon (via `StitchAppBar`)
  - Daily Insight card with auto_awesome icon + glass-panel style
  - Quick Access carousel (People Hub, Meeting Mode, Weekly Digest, Reports)
  - "Recent Flow" section header
  - Memory cards with `rounded-[20px]`, `bg-white/80`, title/body split
  - Pull-to-refresh preserved
- **Preserved functional deltas:** Text capture sheet, photo annotation sheet, camera permission, long-press menu, share action
- **Removed:** Bottom quick-capture bar (replaced by expandable + in nav)

#### 03 — Voice Capture (`CaptureScreen.kt`)
- **Reference:** `03-voice-capture.html`
- **Preserved:** All voice recording logic, STT, silence detection
- **Gap:** Orb glow rings need layered refinement; transcript card styling could be closer

#### 07 — Memory Detail (`MemoryDetailScreen.kt`)
- **Reference:** `07-memory-detail.html`
- **Preserved:** Edit, delete, reprocess, photo, chains, actions, entities, timeline
- **Gap:** Main content card should use glass-card treatment; entities should use entity chip style

#### 08 — Search (`SearchScreen.kt`)
- **Reference:** `08-search.html`
- **Now matches:** Filter pills → rounded-full with primary bg when selected, border when inactive
- **Preserved:** FTS search, category filter, navigation
- **Gap:** Search input mic button; result card glass treatment

#### 09 — Assistant (`AssistantScreen.kt`)
- **Reference:** `09-assistant.html`
- **Now matches:** User bubbles → glass-white style; AI bubbles → surface-container
- **Preserved:** Gemma RAG, sources, thinking indicator
- **Gap:** Composer gradient footer; suggested actions

#### 10 — Calendar (`CalendarScreen.kt`)
- **Reference:** `10-calendar.html`
- **Preserved:** Month navigation, day selection, events, overdue actions
- **Gap:** Month grid glass-panel wrapper; colored event dots; event row left accent bars

#### 22 — Settings (`SettingsScreen.kt`)
- **Reference:** `22-settings.html`
- **Now matches:** Back button navigation (no longer in bottom nav), header with back arrow
- **Preserved:** All toggles, export, language, AI status, navigation
- **Gap:** Profile card at top; grouped glass sections; toggle styling

#### Other screens (11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 23)
- Using shared components (GlassCard, CategoryBadge, ProcessingBadge, StitchTheme tokens)
- Each benefits from the global token updates (spacing, colors, shapes)
- Screen-specific Stitch alignment would require individual passes

---

## Outlier Decisions

| Decision | Rationale |
|----------|-----------|
| Bottom nav uses `auto_awesome` for AI tab | Stitch `02-main-feed.html` uses `auto_awesome` with "AI Chat" label. Other screens vary between `smart_toy`, `auto_awesome`, `chat_bubble` — followed dominant pattern. |
| Bottom nav shape → `rounded-t-[32px]` | `02-main-feed.html` uses `rounded-t-[32px]` (flush to bottom). Expanded state uses `rounded-[32px]` (floating pill). Followed canonical reference. |
| Settings removed from bottom nav | `02-main-feed.html` has 5 items: Home/Explore/+/Calendar/AI Chat. Settings is accessible via top bar icon. |
| CategoryBadge → pill without icon | Stitch `02-main-feed.html` uses `rounded-full text-[10px]` text-only pills. Icons were Compose-only addition. |
| Memory card title extraction | Stitch cards show `h2` titles. Since Memory model has no title field, first sentence is extracted as title. This is a visual-only enhancement. |

---

## Build Status

- **Compilation:** SUCCESS (0 errors)
- **Warnings:** Pre-existing annotation/deprecation warnings only
- **APK:** `app/build/outputs/apk/debug/app-debug.apk` ready
- **Device:** Not connected at build time; run `.\gradlew installDebug` when available

---

## What Still Differs

These are known visual gaps that remain after this pass:

1. **Backdrop blur:** Compose does not have native `backdrop-filter: blur()`. The glass effect is approximated with semi-transparent white backgrounds + shadows.
2. **Voice capture orb layers:** The concentric glow rings need additional decorative Box layers with blur effects.
3. **Calendar glass month card:** The month grid should be wrapped in a glass-panel container.
4. **Settings grouped cards:** Toggle rows should be in grouped glass sections with dividers.
5. **Font:** Manrope is loaded from `res/font/manrope` but only a single weight file. Full weight range (400-800) would improve typography fidelity.
6. **Screen-specific detail screens:** Reminders, Reports, Digest, Meeting, Bulk Import, Person Detail — each needs individual passes.

---

## Files Modified

| File | Action |
|------|--------|
| `ui/theme/StitchColors.kt` | Added nav, card, border, scrim colors |
| `ui/theme/StitchShapes.kt` | Added cardXl, bottomNav, expandedNav shapes |
| `ui/components/GlassCard.kt` | NEW — Glass card components |
| `ui/components/StitchAppBar.kt` | NEW — App bar matching Stitch header |
| `ui/components/MemoryCard.kt` | Updated shape, title/body, metadata |
| `ui/components/CategoryBadge.kt` | Updated to pill shape, text-only |
| `ui/components/ProcessingBadge.kt` | Updated to pill + auto_awesome icon |
| `navigation/Screen.kt` | Replaced SETTINGS with AI_CHAT in BottomNavItem |
| `navigation/BottomNavBar.kt` | REWRITTEN — New expandable capture system |
| `MainActivity.kt` | Added StitchAppBar, capture signals, new nav integration |
| `navigation/AppNavGraph.kt` | Added onBack to Settings route |
| `features/feed/ui/FeedScreen.kt` | Added DailyInsight, QuickAccess, RecentFlow structure |
| `features/search/ui/SearchScreen.kt` | Added FilterPill component, replaced FilterChip |
| `features/assistant/ui/AssistantScreen.kt` | Glass user bubbles, surface-container AI bubbles |
| `features/settings/ui/SettingsScreen.kt` | Added back button, onBack parameter |
| `docs/design/stitch/UI-FIDELITY-GAP-REPORT.md` | NEW — Pre-implementation gap analysis |
