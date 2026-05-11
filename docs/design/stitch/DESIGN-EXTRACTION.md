# Memory AI — Design Extraction (from Stitch HTML/CSS)

**Source:** 23 HTML wireframes in `docs/design/stitch/html/`
**Extracted:** 2026-04-26
**Authority:** This file + the HTML/PNG files are the visual source of truth.

---

## 1. Color Palette

### 1.1 Core MD3 Palette (from Tailwind config, identical across all 23 files)

| Token | Hex | Usage |
|-------|-----|-------|
| `primary` | `#24389C` | Buttons, active states, accent |
| `on-primary` | `#FFFFFF` | Text on primary buttons |
| `primary-container` | `#3F51B5` | Brand indigo, mic button, active nav, card accents |
| `on-primary-container` | `#CACFFF` | Text on primary-container |
| `inverse-primary` | `#BAC3FF` | Light indigo for dark surfaces |
| `surface` | `#FBF8FF` | Page background (cool off-white) |
| `surface-container-lowest` | `#FFFFFF` | Card backgrounds (translucent) |
| `surface-container-low` | `#F4F2FC` | Recessed inputs, light fills |
| `surface-container` | `#EFEDF6` | Secondary surfaces |
| `surface-container-high` | `#E9E7F0` | Heavier surface fills |
| `surface-container-highest` | `#E3E1EA` | Strongest surface |
| `surface-variant` | `#E3E1EA` | Dividers, subtle backgrounds |
| `on-surface` | `#1A1B22` | Primary text (near-black) |
| `on-surface-variant` | `#454652` | Secondary text |
| `outline` | `#757684` | Muted text, placeholders |
| `outline-variant` | `#C5C5D4` | Borders, dividers |
| `secondary` | `#4A626D` | Secondary accent (blue-gray) |
| `secondary-container` | `#CDE6F4` | Personal/document category bar |
| `tertiary` | `#6C3400` | Tertiary accent (deep orange) |
| `tertiary-container` | `#8F4700` | Shopping/work category bar |
| `error` | `#BA1A1A` | Error states, overdue indicators |
| `error-container` | `#FFDAD6` | Error backgrounds |
| `inverse-surface` | `#2F3037` | Dark buttons, assistant bar |
| `inverse-on-surface` | `#F2EFF9` | Text on dark buttons |
| `primary-fixed` | `#DEE0FF` | Ambient glow orbs, light fills |
| `secondary-fixed` | `#CDE6F4` | Ambient glow orbs |
| `tertiary-fixed` | `#FFDCC6` | Warm accent fills |
| `surface-tint` | `#4355B9` | Tinted overlays |

### 1.2 Category Colors (extracted from card left bars and chips)

| Category | Bar Color | Chip BG (10% opacity) | Chip Text | Source |
|----------|-----------|----------------------|-----------|--------|
| **Idea** | `#F97316` (orange-500) | `rgba(249,115,22,0.1)` | `#F97316` | 02-feed |
| **Person** | `#14B8A6` (teal-500) | `rgba(20,184,166,0.1)` | `#14B8A6` | 02-feed |
| **Shopping** | `#3B82F6` (blue-500) | `rgba(59,130,246,0.1)` | `#3B82F6` | 06-splitting |
| **Task** | `#F59E0B` (amber-500) | `rgba(245,158,11,0.1)` | `#F59E0B` | 06-splitting |
| **Event** | `#EC4899` (pink-500) | `rgba(236,72,153,0.1)` | `#EC4899` | 06-splitting |
| **Work** | `#8F4700` (tertiary-container) | `rgba(143,71,0,0.1)` | `#8F4700` | 02-feed, 04-processing |
| **Personal** | `#CDE6F4` (secondary-container) | `rgba(205,230,244,0.3)` | `#506873` | 04-processing |
| **Document** | `#4A626D` (secondary) | — | `#4A626D` | 07-detail |
| **Health** | `#14B8A6` (teal) | — | — | 15-reports |
| **Home** | `#008080` (teal-dark) | — | — | 10-calendar |

### 1.3 Non-Token Arbitrary Colors

| Hex | Usage | File |
|-----|-------|------|
| `#F8F9FA` | App bar background (slightly different from `surface`) | 02, 04, 06, 08, 10-15, 18, 22 |
| `#F1F3F5` | Recessed input backgrounds (search, textarea) | 02, 08, 20 |
| `#008080` | Calendar event dots, work card stripes | 10 |
| `#4A90E2` | Person preference dot ("likes blue") | 13 |
| `#4CAF50` | Widget today row (green) | 23 |
| `#FF9800` | Widget today row (orange) | 23 |
| `#E3F2FD` / `#1976D2` | Widget idea chip | 23 |
| `#FCE4EC` / `#C2185B` | Widget favorite chip | 23 |

---

## 2. Gradients

| Name | CSS | Usage |
|------|-----|-------|
| **Ambient Primary Glow** | `bg-primary-fixed rounded-full mix-blend-multiply blur-[100px] opacity-40` | 01-download background |
| **Ambient Secondary Glow** | `bg-secondary-fixed rounded-full mix-blend-multiply blur-[120px] opacity-30` | 01-download background |
| **Voice Capture Gradient** | `bg-gradient-to-b from-surface to-surface-container-low` | 03-voice-capture body |
| **Orb Core Gradient** | `bg-gradient-to-br from-primary to-surface-tint` | 03-voice-capture mic orb |
| **Processing Shimmer** | `bg-gradient-to-tr from-primary-fixed/20 via-transparent to-primary-container/5` | 04-processing hero card |
| **Bottom Fade** | `bg-gradient-to-t from-background via-background/90 to-transparent` | 06-splitting, 09-assistant footer |
| **Image Overlay** | `from-black/20` | 21-photo-voice |
| **AI Model Card** | Subtle gradient wash | 22-settings |

---

## 3. Glass / Translucent Surfaces

### 3.1 `.glass-panel` (Level 1 — Cards)

```css
background: rgba(255, 255, 255, 0.7);
backdrop-filter: blur(20px);
-webkit-backdrop-filter: blur(20px);
box-shadow: 0 4px 20px rgba(0, 0, 0, 0.05), inset 0 0 0 1px rgba(255, 255, 255, 0.4);
```
Used in: 01-download, 09-assistant

### 3.2 `.glass-card` (Level 1 — Alternative)

```css
background: rgba(255, 255, 255, 0.6);
backdrop-filter: blur(20px);
-webkit-backdrop-filter: blur(20px);
box-shadow: 0 4px 20px rgba(0, 0, 0, 0.04);
border: 1px solid rgba(255, 255, 255, 0.4);
```
Used in: 06-splitting, 16-digest

### 3.3 Standard Memory Card (no named class, inline Tailwind)

```
bg-white/80 backdrop-blur-[20px] rounded-xl p-5
shadow-[0_4px_20px_rgba(0,0,0,0.04)]
border border-white/40
```
Used in: 02-feed cards

### 3.4 Surface-Container Card (denser)

```
bg-surface-container-lowest/60 backdrop-blur-md rounded-xl
shadow-[0_4px_20px_rgba(0,0,0,0.03)]
border border-white/50
```
Used in: 04-processing feed, 08-search results

---

## 4. Shadows

| Level | CSS Shadow | Usage |
|-------|-----------|-------|
| **Card rest** | `0 4px 20px rgba(0,0,0,0.04)` | Memory cards, glass panels |
| **Card rest (indigo)** | `0 4px 20px rgba(63,81,181,0.04)` | Event cards, calendar |
| **Card hover** | `0 8px 30px rgba(0,0,0,0.08)` | Hover state on cards |
| **Active processing** | `0 8px 32px rgba(63,81,181,0.08)` | Processing hero card |
| **Bottom nav** | `0 8px 32px rgba(63,81,181,0.12)` | Floating nav bar |
| **Mic button idle** | `0 8px 24px rgba(63,81,181,0.4)` | Central capture FAB |
| **Mic button recording** | `0 0 60px rgba(36,56,156,0.5)` | Voice capture orb core |
| **Mic glow (alt)** | `0 0 24px rgba(63,81,181,0.5)` | Processing screen mic |
| **Mic glow (photos)** | `0 12px 32px rgba(36,56,156,0.35)` | Photo+voice mic |
| **Primary CTA** | `0 8px 20px rgba(36,56,156,0.2)` | Primary buttons |
| **Error CTA** | `0 8px 24px rgba(186,26,26,0.25)` | End meeting button |
| **Recording badge** | `0 0 8px rgba(186,26,26,0.6)` | Recording indicator dot |
| **Bottom sheet** | `0 -12px 48px rgba(36,56,156,0.15)` | Text capture sheet |
| **Sticky footer** | `0 -12px 40px rgba(0,0,0,0.04)` | Bulk import CTA area |

---

## 5. Border Radii

| Token | Value | Usage |
|-------|-------|-------|
| `rounded-sm` | `0.25rem` (4px) | Small elements |
| `rounded` (DEFAULT) | `0.25rem` (4px) | Default |
| `rounded-lg` | `0.5rem` (8px) | Chips, inputs |
| `rounded-xl` | `0.75rem` (12px) | Cards, search input, buttons |
| `rounded-2xl` | `1rem` (16px) | Section panels, avatar frames |
| `rounded-3xl` | `1.5rem` (24px) | Glass panels, transcription preview |
| `rounded-full` | `9999px` | Mic button, pills, nav bar, filter chips |
| `rounded-t-[32px]` | 32px top only | Bottom sheet top corners |

---

## 6. Typography

**Font:** Manrope (Google Fonts) — all weights 400-800

| Token | Size | Weight | Line Height | Letter Spacing | Usage |
|-------|------|--------|-------------|----------------|-------|
| `display-memory` | 24px | 600 | 34px | -0.02em | Memory text, main content |
| `h1` | 20px | 700 | 28px | -0.01em | Screen titles, app name |
| `h2` | 17px | 600 | 24px | — | Section headers, card titles |
| `body-main` | 16px | 400 | 26px | — | Body text, descriptions |
| `body-secondary` | 14px | 400 | 20px | — | Secondary info, helper text |
| `label-caps` | 12px | 700 | 16px | 0.05em | Category labels (UPPERCASE) |
| `metadata` | 12px | 500 | 16px | — | Timestamps, counts, muted info |

Additional observed sizes:
- App name in header: `text-2xl font-extrabold tracking-tighter` (Manrope)
- Text capture textarea: `text-[20px] leading-[32px]`
- Percentage display: uses `display-memory` token

---

## 7. Spacing Scale

| Token | Value | Usage |
|-------|-------|-------|
| `unit` | 4px | Base unit |
| `stack-sm` | 8px | Tight vertical gaps (within cards) |
| `stack-md` | 16px | Standard vertical gaps |
| `stack-lg` | 32px | Section gaps |
| `gutter-card` | 16px | Card internal padding, grid gaps |
| `margin-page` | 24px | Page horizontal margins |

**Bottom safe zone:** 120px reserved for nav + mic button (body `pb-[120px]` or `pb-[140px]`).

---

## 8. Icon System

**Family:** Material Symbols Outlined (Google Fonts)
**Default settings:** `FILL: 0, wght: 400, GRAD: 0, opsz: 24`
**Filled variant:** `font-variation-settings: 'FILL' 1` on active nav items and accent icons

### 8.1 Icon Sizes Used

| Size | Usage |
|------|-------|
| `text-[14px]` | Metadata inline icons (schedule, event) |
| `text-[16px]` | Small feature icons, bullet icons |
| `text-[18px]` | Entity chips, action buttons |
| `text-[20px]` | Toolbar icons, secondary actions |
| `text-[24px]` (default) | Nav bar icons, main actions |
| `text-[32px]` | Mic button icon in nav FAB |
| `text-[48px]` | Mic icon in voice capture orb |
| `text-2xl` | Header action icons |

### 8.2 Complete Icon Inventory (60 unique icons across 23 screens)

`account_tree` `add_circle` `air` `alarm_add` `archive` `arrow_back` `arrow_forward` `auto_awesome` `battery_full` `bookmark` `bubble_chart` `cake` `calendar_month` `calendar_today` `call_merge` `check` `check_circle` `chevron_left` `chevron_right` `close` `cloud_done` `delete` `edit` `edit_note` `event` `favorite` `gavel` `graphic_eq` `group` `groups` `healing` `help` `history` `home` `image` `info` `insights` `ios_share` `lightbulb` `local_cafe` `local_shipping` `lock` `medical_services` `memory` `mic` `more_horiz` `notes` `notifications` `payments` `person` `pets` `play_arrow` `psychology` `public` `push_pin` `radio_button_unchecked` `receipt_long` `record_voice_over` `schedule` `search` `sell` `send` `settings` `share` `shopping_cart` `signal_cellular_4_bar` `snooze` `splitscreen` `stop_circle` `subject` `task_alt` `text_snippet` `vaccines` `warning` `wifi` `work`

---

## 9. Component Catalog

### 9.1 Memory Card

The core, most-repeated component. Structure:
```
┌──────────────────────────────────────┐
│ ▌ [3px color bar]                    │
│   ┌────────────────────────────────┐ │
│   │ [CATEGORY LABEL]      [•••]   │ │
│   │                               │ │
│   │ Memory text in display-memory │ │
│   │                               │ │
│   │ [metadata] time • [icon]      │ │
│   └────────────────────────────────┘ │
└──────────────────────────────────────┘
```
- **Background:** `bg-white/80 backdrop-blur-[20px]` or `bg-surface-container-lowest/60 backdrop-blur-md`
- **Border:** `border border-white/40` or `border border-white/50`
- **Shadow:** `shadow-[0_4px_20px_rgba(0,0,0,0.04)]`
- **Radius:** `rounded-xl` (12px)
- **Left bar:** `absolute left-0 top-0 bottom-0 w-[3px]` with category color
- **Category chip:** `bg-[categoryColor]/10 text-[categoryColor] font-label-caps text-label-caps uppercase px-2 py-1 rounded-md`
- **Hover:** `transition-transform hover:-translate-y-1 duration-200`
- **Overflow button:** Hidden by default, `opacity-0 group-hover:opacity-100`

### 9.2 Bottom Navigation Bar

```
┌───────────────────────────────────────┐
│  🏠    ◉    [🎤]    📅    ⚙️       │
│              ↑ elevated               │
└───────────────────────────────────────┘
```
- **Container:** `fixed bottom-0` + `rounded-full mx-6 mb-10 h-20`
- **Background:** `bg-white/60 backdrop-blur-2xl`
- **Border:** `border border-white/20`
- **Shadow:** `shadow-[0_8px_32px_rgba(63,81,181,0.12)]`
- **Active icon:** `text-[#3F51B5] scale-125`, FILL 1
- **Inactive icon:** `text-slate-400 opacity-60`
- **5 tabs:** home, bubble_chart (explore/search), mic (center), calendar_month, settings
- **Mic FAB:** `w-16 h-16 rounded-full bg-[#3F51B5]` elevated `-mt-12` or `-top-6` (breaks top plane)
- **Mic shadow:** `shadow-[0_8px_24px_rgba(63,81,181,0.4)]`

### 9.3 Top App Bar

- **Background:** `bg-[#F8F9FA]/80 backdrop-blur-xl`
- **Border/shadow:** none
- **Content:** Profile avatar (left) + "Memory AI" text (center/left) + action icons (right)
- **App name style:** `text-[#3F51B5] text-2xl font-extrabold tracking-tighter`
- **Sticky:** `sticky top-0 z-50`

### 9.4 Floating Mic Button (Voice Capture Orb)

Idle (in nav): 64×64px circle, `bg-[#3F51B5]`, white mic icon, indigo shadow
Recording state: Layered concentric circles creating a "glowing orb":
1. **Outer glow:** `bg-primary/10 rounded-full blur-[60px] scale-110`
2. **Secondary ripple:** `border border-primary/20 bg-primary/5 rounded-full blur-sm`
3. **Inner ripple:** `bg-primary/10 rounded-full blur-md`
4. **Core:** `bg-gradient-to-br from-primary to-surface-tint` 128×128px, `shadow-[0_0_60px_rgba(36,56,156,0.5)]`

### 9.5 Category Chip

```
inline-flex items-center px-2 py-1 rounded-md
bg-[categoryColor]/10 text-[categoryColor]
font-label-caps text-label-caps uppercase
```

### 9.6 Filter Pill (Search, Reports)

- **Active:** `px-4 py-2 rounded-full bg-primary text-on-primary`
- **Inactive:** `px-4 py-2 rounded-full bg-surface-container text-on-surface-variant border border-outline-variant/30`

### 9.7 Entity Chip (Memory Detail)

```
inline-flex items-center gap-2 px-3 py-1.5 rounded-lg
bg-surface-variant/50 text-on-surface
border border-outline-variant/30
```
Contains: Material icon (18px) + text

### 9.8 AI Processing Badge

```
inline-flex items-center gap-1.5
bg-primary-fixed/40 text-on-primary-fixed
px-2.5 py-1 rounded-full
border border-primary-container/10 shadow-sm
```
Contains: `auto_awesome` icon + "AI processing" text

### 9.9 Three-Dot Activity Indicator

Three circles in a row with increasing opacity:
```
w-1.5 h-1.5 rounded-full bg-primary-container/40
w-1.5 h-1.5 rounded-full bg-primary-container/70
w-1.5 h-1.5 rounded-full bg-primary-container
```

### 9.10 Search Input (Recessed)

```
bg-[#F1F3F5] border-none rounded-[12px] px-4 py-3
```
Contains: search icon (left) + input + clear button (right)

### 9.11 Text Capture Bottom Sheet

- **Overlay:** `bg-on-background/10 backdrop-blur-[12px]`
- **Sheet:** `bg-surface rounded-t-[32px] shadow-[0_-12px_48px_rgba(36,56,156,0.15)]`
- **Drag handle:** `w-12 h-1.5 bg-surface-variant rounded-full`
- **Textarea:** borderless, `bg-transparent`, `text-[20px] leading-[32px]`
- **Action bar:** `bg-surface/80 backdrop-blur-md border-t border-surface-variant/40`

### 9.12 Primary Button

```
bg-primary text-on-primary rounded-xl py-4 px-6
shadow-[0_8px_20px_rgba(36,56,156,0.2)]
hover:shadow-[0_4px_12px_rgba(36,56,156,0.3)]
active:scale-[0.98]
font-h2 text-h2
```

### 9.13 Circular Progress (AI Download)

SVG-based, 128×128px viewport:
- Track: `stroke-surface-container-high`, stroke-width 6
- Progress: `stroke-primary`, stroke-width 6, `stroke-linecap: round`, dasharray/dashoffset for percentage
- Center: percentage in `display-memory` style, `text-primary`

### 9.14 Audio Player (Memory Detail)

```
bg-surface-container-low p-3 rounded-xl border border-outline-variant/30
```
Contains: Play button (circle, `bg-primary-container`) + progress bar + time labels

### 9.15 Search Highlight

`<mark>` with `bg-tertiary-fixed text-on-tertiary-fixed px-1 rounded-sm bg-opacity-70`

---

## 10. Animations & Motion

| Animation | CSS | Usage |
|-----------|-----|-------|
| **Ping** | `animate-ping` (Tailwind built-in) | Mic hover glow ring, photo mic |
| **Pulse** | `animate-pulse` (Tailwind built-in) | Recording indicator dot, chunk progress |
| **Bounce** | `animate-bounce` with staggered delays (0, 150ms, 300ms) | Live transcript typing dots |
| **Fade-in-up** | `animate-fade-in-up` (referenced but not defined — needs `@keyframes`) | Person detail, bulk import results |
| **Card hover lift** | `transition-transform hover:-translate-y-1 duration-200` | All interactive cards |
| **Scale tap** | `active:scale-95` or `active:scale-[0.98]` | Buttons, mic FAB |
| **Scale hover** | `hover:scale-105` | Mic button, nav items |
| **Reveal on hover** | `opacity-0 group-hover:opacity-100 transition-opacity` | Card overflow menus |
| **Slide arrow** | `group-hover:translate-x-1 transition-transform` | Meeting summary CTA arrow |

---

## 11. Screen Inventory

| # | Screen | Nav Tab Active | Has Bottom Nav | Layout Type |
|---|--------|---------------|----------------|-------------|
| 01 | AI Download | — | No | Full-screen centered |
| 02 | Main Feed | home | Yes | Scrolling list + bento today |
| 03 | Voice Capture | — | No | Full-screen focus, orb center |
| 04 | AI Processing | home | Yes | Hero card + feed |
| 05 | Text Capture | — | No | Bottom sheet overlay |
| 06 | Stream Splitting | — | No | Bento grid + floating CTA |
| 07 | Memory Detail | — | No | Scrolling detail |
| 08 | Search | bubble_chart | Yes | Search + results list |
| 09 | Assistant | — | Hidden | Chat UI + composer |
| 10 | Calendar | calendar_month | Yes | Month grid + agenda |
| 11 | Reminders | calendar_month | Yes | Grouped list |
| 12 | People Hub | home | Yes | Bento grid |
| 13 | Person Detail | — | No | Profile + timeline |
| 14 | Action Items | calendar_month | Yes | Tabbed list |
| 15 | Reports | bubble_chart | Yes | Period chips + bento metrics |
| 16 | Weekly Digest | — | No | Stats + insights |
| 17 | Meeting Recording | — | No | Full-screen focus |
| 18 | Meeting Summary | — | No | Bento grid |
| 19 | Bulk Import | — | No | Input + selectable list |
| 20 | Share Intent | — | No | Bottom sheet |
| 21 | Photo + Voice | — | No | Full-screen image + overlay |
| 22 | Settings | settings | Yes (+ desktop sidebar) | Grouped cards |
| 23 | Widgets | — | No | Phone frame mockup |

---

## 12. Elevation Hierarchy

| Level | Surface | Blur | Shadow | Usage |
|-------|---------|------|--------|-------|
| **L0** | `#FBF8FF` or `#F8F9FA` | — | — | Page background |
| **L1** | `rgba(255,255,255,0.6-0.8)` | `blur(20px)` | `0 4px 20px rgba(0,0,0,0.04)` | Cards, panels |
| **L2** | `bg-white/60` | `blur(40px)` / `backdrop-blur-2xl` | `0 8px 32px rgba(63,81,181,0.12)` | Bottom nav, FABs |
| **L3** | `bg-on-background/10` | `blur(12px)` | — | Modal/sheet overlays |

---

## 13. Reusable Custom CSS Classes

| Class | Definition | Used In |
|-------|-----------|---------|
| `.glass-panel` | `rgba(255,255,255,0.7)` + `blur(20px)` + card shadow + inset border | 01, 09 |
| `.glass-card` | `rgba(255,255,255,0.6)` + `blur(20px)` + card shadow + solid border | 06, 16 |
| `.icon-fill` / `.fill-icon` | `font-variation-settings: 'FILL' 1` | 15, 16, 23 |
| `.input-field-recessed` | `background: #F4F2FC` | 09 |
| `.no-scrollbar` | Hide webkit/ff scrollbars | 08 |

---

## 14. Responsive & Layout Notes

- **Max width:** `max-w-md` (01), `max-w-2xl` (04, 05, 06), `max-w-3xl` (02, 07) — content never full-width
- **Bottom padding:** `pb-[120px]` to `pb-[140px]` for nav safe zone
- **Desktop sidebar:** Only in 22-settings (`md:flex` sidebar with nav items)
- **Grid:** `grid-cols-1 md:grid-cols-2` for bento layouts (02-today, 06-split, 12-people, 18-meeting)
- **Bottom sheet height:** `h-[530px] md:h-[500px]` (05-text-capture)
- **Phone frame (widgets):** `border-8 border-gray-900 rounded-[40px]`

---

## 15. Design Language Summary

**Style:** Minimalism + Glassmorphism ("Cognitive Clarity")
**Personality:** Sophisticated, approachable, human-digital hybrid
**Surface treatment:** Translucent white panels on soft off-white, depth via blur + ambient shadows
**Color philosophy:** Restrained archival palette; category colors at low saturation for backgrounds, high saturation for indicators
**Typography:** Flat hierarchy, subtle weight shifts (Manrope 400-700)
**Shape language:** Consistently rounded (12-24px cards, full-round for pills/buttons)
**Interaction:** Subtle lifts (-translate-y-1), scale feedback (0.95-0.98), reveal-on-hover
**Navigation:** Glass-morphic floating bar with central mic breaking top plane
**Key differentiator:** The "glowing orb" voice capture experience — layered concentric circles with blur creating a living, breathing recording state
