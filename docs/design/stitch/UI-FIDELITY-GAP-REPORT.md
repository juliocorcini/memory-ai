# UI Fidelity Gap Report — Stitch vs Current Compose

**Generated:** 2026-04-27
**Purpose:** Map every Compose screen to its Stitch reference and identify visual gaps.

---

## Global Gaps (affect all screens)

### Bottom Navigation
| Property | Current | Stitch (02-main-feed) | Action |
|----------|---------|-----------------------|--------|
| Shape | `rounded-full` pill | `rounded-t-[32px]` flat bottom | Change shape |
| Background | `Color.White.copy(alpha=0.60f)` solid | `bg-white/70 backdrop-blur-2xl` | Add blur approx |
| Shadow | `elevation=16.dp` generic | `shadow-[0_-8px_30px_rgb(0,0,0,0.04)]` top shadow | Replace |
| Border | `Color.White.copy(alpha=0.20f)` | `border-t border-white/20` top only | Top border only |
| Items | HOME/EXPLORE/**MIC**/CALENDAR/**SETTINGS** | HOME/EXPLORE/**+**/CALENDAR/**AI ASSISTANT** | Replace items |
| Center icon | Mic (always) | **+** icon → expands to mic/camera/keyboard | New expandable |
| Active style | `primaryContainer` color | `text-indigo-600 scale-110` + FILL 1 | Match |
| Inactive style | `outline.copy(alpha=0.6f)` | `text-slate-400 opacity-60` | Match |
| Labels | Present | Present (`text-[10px]`) | Keep |
| Expanded state | None | Overlay + 3-button capture cluster | **Implement** |

### Top App Bar
| Property | Current | Stitch | Action |
|----------|---------|-----------------------|--------|
| Component | None (app name in feed body) | Sticky header: avatar + "Memory AI" + settings | **Create component** |
| Background | N/A | `bg-[#F8F9FA]/80 backdrop-blur-xl` | Glass effect |
| Title style | `appName` in body | `text-indigo-600 font-bold text-xl tracking-tight` | Move to bar |

### Cards
| Property | Current MemoryCard | Stitch | Action |
|----------|---------|-----------------------|--------|
| Radius | `rounded-xl` (12px) | `rounded-[20px]` | Increase radius |
| Background | `Color.White.copy(alpha=0.8f)` | `bg-surface-container-lowest/80 backdrop-blur-xl` | Align |
| Shadow | `elevation=4.dp` generic | `shadow-[0_4px_20px_rgb(0,0,0,0.03)]` | Use custom shadow |
| Border | `Color.White.copy(alpha=0.4f)` | `border border-white/50` | Align |
| Left bar | Inside row, 3dp wide | `absolute left-0 top-6 bottom-6 w-[3px]` with rounded-r | Match position |
| Category chip | `RoundedCornerShape(8px)` with icon | `rounded-full text-[10px] tracking-wider` | Pill shape, smaller |
| Title | Not shown | `font-h2 text-h2` separate line | Add title field |
| Processing card | ProcessingBadge inline | Shimmer skeleton + spin icon | Match pattern |

---

## Screen-by-Screen Gap Analysis

### 01 — AI Download / Onboarding
| | |
|---|---|
| **Compose** | `features/onboarding/ui/AiSetupScreen.kt` |
| **Stitch HTML** | `01-ai-download.html` |
| **Stitch PNG** | `01-ai-download.png` |
| **Gaps** | Missing ambient glow orbs; progress bar style differs (current=LinearProgress, Stitch=thin bar with shimmer); benefits panel missing glass effect; CTA button missing indigo shadow; no bottom nav (correct) |
| **Functional deltas** | Wi-Fi detection, skip button, WorkManager integration — preserve all |
| **Plan** | Add glow orbs as decorative Box with blur; style progress bar with indigo shimmer; glass panel for benefits; style CTA with shadow |

### 02 — Main Feed / Home
| | |
|---|---|
| **Compose** | `features/feed/ui/FeedScreen.kt` |
| **Stitch HTML** | `02-main-feed.html` |
| **Stitch PNG** | `02-main-feed.png` |
| **Gaps** | Missing top app bar (avatar + title + settings); missing Daily Insight card; missing Quick Access carousel (People Hub, Meeting Mode, Weekly Digest, Reports); Recent Flow section lacks "View All" header; no processing card skeleton variant; quick capture bar at bottom doesn't match Stitch style; card radius wrong (12 vs 20); cards miss title line |
| **Functional deltas** | Pull-to-refresh, text capture sheet, photo annotation sheet, camera permission flow, long-press menu — preserve all |
| **Plan** | Add StitchAppBar; add DailyInsightCard composable; add QuickAccessCarousel; restructure feed list; update MemoryCard radius/style; remove bottom quick-capture bar (replaced by expandable nav +) |

### 02b — Expanded Capture
| | |
|---|---|
| **Compose** | Not implemented |
| **Stitch HTML** | `02-main-feed-expanded-capture.html` |
| **Stitch PNG** | `02-main-feed-expanded-capture.png` |
| **Gaps** | Entire feature missing |
| **Plan** | Implement in BottomNavBar: + tap → overlay scrim + floating pill with keyboard/mic/camera |

### 03 — Voice Capture
| | |
|---|---|
| **Compose** | `features/capture/ui/CaptureScreen.kt` |
| **Stitch HTML** | `03-voice-capture.html` |
| **Gaps** | Missing layered orb glow rings; timer style differs; missing transcription card; bottom controls (close/done) don't match Stitch style; no gradient fade at bottom |
| **Functional deltas** | AudioRecorder, silence detection, STT, permission flow — preserve |
| **Plan** | Add concentric glow rings around mic orb; style timer; add transcript card; gradient bottom controls |

### 05 — Text Capture
| | |
|---|---|
| **Compose** | `features/feed/ui/TextCaptureSheet.kt` |
| **Stitch HTML** | `05-text-capture.html` |
| **Gaps** | Bottom sheet missing rounded-t-[32px]; missing drag handle; overlay missing blur; textarea missing large font style; action bar missing glass effect; missing mic tool button; save button style differs |
| **Functional deltas** | Save text memory flow — preserve |
| **Plan** | Restyle sheet per Stitch; add drag handle; larger textarea font; glass action bar |

### 07 — Memory Detail
| | |
|---|---|
| **Compose** | `features/detail/ui/MemoryDetailScreen.kt` |
| **Stitch HTML** | `07-memory-detail.html` |
| **Gaps** | Missing glass card for main content; entities not in chip style; meaning section missing bento layout; related memories missing hover effect; action items missing dividers and checkbox styling |
| **Functional deltas** | Edit mode, delete, reprocess, photo display, chains — preserve |
| **Plan** | Glass card wrapper; entity chips per 9.7; action items with Stitch checkbox style; bento meaning section |

### 08 — Search
| | |
|---|---|
| **Compose** | `features/search/ui/SearchScreen.kt` |
| **Stitch HTML** | `08-search.html` |
| **Gaps** | Search input missing recessed style with mic icon; filter chips missing Stitch pill style (rounded-full); results missing glass panel treatment; missing search highlight spans |
| **Functional deltas** | FTS search, category filter — preserve |
| **Plan** | Restyle search input; pill filter chips; glass result cards |

### 09 — Assistant
| | |
|---|---|
| **Compose** | `features/assistant/ui/AssistantScreen.kt` |
| **Stitch HTML** | `09-assistant.html` |
| **Gaps** | User bubbles missing glass-panel style; AI bubbles should use surface-container; source chips missing proper styling; composer missing gradient background; send button style differs; no suggested actions |
| **Functional deltas** | Gemma RAG, FTS context, fallback — preserve |
| **Plan** | Glass user bubbles; styled composer; gradient footer |

### 10 — Calendar
| | |
|---|---|
| **Compose** | `features/calendar/ui/CalendarScreen.kt` |
| **Stitch HTML** | `10-calendar.html` |
| **Gaps** | Month grid missing glass-panel wrapper; day cells missing proper active/dot styling; event rows missing left color bars; missing glass card treatment |
| **Functional deltas** | Date selection, event/memory display, overdue actions — preserve |
| **Plan** | Glass month card; styled day cells with colored dots; event rows with left accent |

### 12 — People Hub
| | |
|---|---|
| **Compose** | `features/people/ui/PeopleHubScreen.kt` |
| **Stitch HTML** | `12-people-hub.html` |
| **Gaps** | Missing search field; cards missing glass/blur treatment; missing "Close Circle" / "Familiar Faces" sections; missing relation chips |
| **Functional deltas** | Person list, navigation to detail — preserve |
| **Plan** | Add search; section headers; glass person cards with relation chips |

### 22 — Settings
| | |
|---|---|
| **Compose** | `features/settings/ui/SettingsScreen.kt` |
| **Stitch HTML** | `22-settings.html` |
| **Gaps** | Missing profile card at top; groups missing glass/blur backdrop; toggle styles don't match Stitch; missing dividers between rows |
| **Functional deltas** | All settings toggles, export, language, AI status — preserve |
| **Plan** | Profile card; grouped glass sections; Stitch toggle styling |

### Other screens (11, 13, 14, 15, 16, 17, 18, 19, 20, 21, 23)
Each has gaps in glass effects, card styling, and typography that will be addressed by the shared component updates. Screen-specific adjustments will be made after the core components are aligned.

---

## Outlier Decisions

| Screen | Element | Issue | Decision |
|--------|---------|-------|----------|
| 19-bulk-import | Bottom nav center | Uses filled `add` with scale-110 (inconsistent with other screens) | Follow 02-main-feed pattern: `+` default, expand on tap |
| 07-memory-detail | Bottom nav | Uses `search` as active tab (doesn't match detail context) | Detail screen has no bottom nav (back navigation only) |
| Various | 5th nav icon | Alternates between `smart_toy`, `auto_awesome`, `chat_bubble` | Follow 02-main-feed: `auto_awesome` with label "AI Chat" |
| Various | Nav bar shape | Some screens use pill, some rounded-t-[32px] | Follow 02-main-feed: `rounded-t-[32px]` for default state |

---

## Implementation Priority

1. **Theme tokens** — StitchColors (add shadows), StitchShapes (add card-xl 20px), StitchSpacing
2. **Shared components** — GlassCard, StitchAppBar, ExpandableBottomNav, FilterPill, EntityChip
3. **Bottom navigation** — New 5-tab + expandable capture
4. **Main Feed** — Top bar + Daily Insight + Quick Access + Recent Flow
5. **Other screens** — One by one per gap analysis above
