# Cursor UI Fidelity Implementation - Stitch Is The Approved Product UI

Use this document when asking Cursor to align the implemented Android UI with the
approved Stitch HTML/PNG screens.

This is different from a normal "make it look better" task. The goal is visual
fidelity to the approved Stitch design while preserving the functional changes
that were added during implementation.

---

## Core Instruction

The Stitch HTML and PNG files are the approved product UI.

The task is not to create a new UI, not to make an inspired version, and not to
apply the same colors to a different layout. The task is to port the approved
visual design into native Jetpack Compose as faithfully as Android allows.

If a feature added during implementation requires an extra button, row, menu,
state, warning, or action that does not exist in the original Stitch screen, add
it as a functional extension of the same design system. Do not use that addition
as permission to change the visual language.

In short:

```text
Stitch is the visual target.
The current app is the functional reality.
Compose is the native implementation medium.
Functional deltas may be added, but the Stitch visual language must remain intact.
```

---

## Non-Negotiable Visual Contract

The implementation must preserve the Stitch design as closely as possible:

- screen composition;
- hierarchy;
- colors;
- typography;
- spacing;
- glass/translucent surfaces;
- shadows;
- border radius;
- gradients;
- depth;
- card construction;
- chips and badges;
- icons;
- top bars;
- bottom navigation;
- floating microphone button;
- voice/waveform visuals;
- processing/analyzing states;
- bottom sheets;
- settings rows;
- list density;
- empty, loading, failed, and success states.

Do not replace these with a generic Android/Material interpretation.

Material/Compose APIs may be used internally, but the final rendered UI must look
like Stitch, not like a default Material app.

Do not use WebView as the production UI.

---

## Functional Delta Rule

Some screens now need controls or states that were not in the original Stitch
HTML. Examples include:

- model download buttons and progress;
- missing-model states for Gemma and Whisper;
- language preference in Settings;
- retry states for failed AI processing;
- background processing status;
- share intent audio handling;
- extra save/cancel/add-note actions;
- permissions explanations;
- future semantic search / widget / diarization / bulk import controls.

These are allowed, but they must be integrated as Stitch-native extensions.

When adding a functional delta:

1. Keep the original Stitch layout as the base.
2. Reuse existing Stitch component patterns from the closest matching screen.
3. Use extracted tokens from `DESIGN-EXTRACTION.md`.
4. Prefer adding a row, chip, button, or secondary action in the least disruptive
   location.
5. Do not invent a new color, card style, radius, shadow, or navigation pattern.
6. If a new component is truly needed, derive it from an existing Stitch
   component and document the derivation.
7. Document every functional delta in the final report.

Functional additions should feel like Stitch would have designed them if the
feature had existed when the wireframes were generated.

---

## Design Consistency And Outlier Rule

The Stitch HTML/PNG files are the visual authority, but the agent must apply
design-system judgment when an isolated screen contains a visual inconsistency
that clearly conflicts with the dominant Memory AI pattern.

Examples of possible outliers:

- one screen uses a different bottom-bar color while the rest use the approved
  indigo/glass treatment;
- one button has a different shape, radius, or fill style without a functional
  reason;
- one card drops the glass/shadow language while the equivalent component uses
  it everywhere else;
- one icon treatment, chip style, or spacing value looks accidental compared to
  the surrounding screen set.

Outlier handling:

1. Prefer the pattern repeated across multiple Stitch screens.
2. Prefer `DESIGN-EXTRACTION.md` tokens when they conflict with a one-off value.
3. Prefer `02-main-feed.html` for global shell/bottom-navigation behavior.
4. Preserve intentional differences when the screen context clearly requires
   them, such as meeting mode, warning/error states, recording states, or
   specialized modal/bottom-sheet states.
5. Do not invent a new correction from taste. Correct only toward the dominant
   Stitch pattern.
6. Document every outlier decision in the final report with:
   - the source file;
   - the inconsistent element;
   - the dominant pattern used instead;
   - the reason.

This rule does not weaken fidelity. It defines intelligent fidelity: follow the
approved Stitch design system, not accidental one-off drift.

---

## Canonical Home And Bottom Navigation

The most important visual reference is:

```text
docs/design/stitch/html/02-main-feed.html
docs/design/stitch/png/02-main-feed.png
docs/design/stitch/html/02-main-feed-expanded-capture.html
docs/design/stitch/png/02-main-feed-expanded-capture.png
```

This screen contains the approved main-feed layout and the most current bottom
navigation design language. Preserve its visual drawing exactly: shape, height,
glass/translucency, blur approximation, shadows, depth, icon placement, spacing,
central floating action treatment, bottom safe area, and relationship to the feed
content.

The expanded-capture variant contains the approved visual reference for the
opened `+` menu. Use it for the camera / microphone / keyboard capture cluster.

If another Stitch screen or current Compose implementation has an older bottom
bar variant, the `02-main-feed` bottom navigation wins.

### Default Bottom Navigation State

The default navigation bar should have five positions:

```text
Home / Explore / + / Calendar / AI Assistant
```

Behavior and layout:

- two icons on the left: Home, Explore;
- two icons on the right: Calendar, AI Assistant;
- center action uses a `+` icon, not a microphone icon;
- keep the same center button size, depth, color, glow, and placement from
  `02-main-feed.html`;
- do not redesign the bar, do not flatten it, and do not move it into a generic
  Material NavigationBar.

Settings should not replace one of these five primary bottom-nav items. Settings
can remain accessible from profile/top-bar/settings entry points.

### Expanded Capture State

When the user taps the center `+`:

- the `+` transitions into / is replaced by a microphone icon in the same center
  button position;
- the two normal icons on the left and the two normal icons on the right
  disappear;
- a camera icon appears on the left side of the center action;
- a keyboard/text icon appears on the right side of the center action;
- the expanded state must keep the same Stitch glass bar, spacing, depth,
  radius, shadow, and visual language;
- this state is an interaction layer on top of the approved `02-main-feed`
  bottom bar, not a different component family.

Exit behavior:

- tapping outside the capture cluster returns to the default state;
- pressing Android back while expanded returns to the default state;
- after choosing microphone, keyboard, or camera, return to default when the
  capture flow completes or is dismissed;
- if a screen navigation occurs, collapse back to default.

The expanded capture controls should feel like they were part of the original
Stitch design. They are allowed functional additions, but not visual redesigns.

---

## Required References

Before coding, read:

- `docs/design/stitch/README.md`
- `docs/design/stitch/MANIFEST.md`
- `docs/design/stitch/DESIGN-EXTRACTION.md`
- all HTML files in `docs/design/stitch/html/`
- all PNG screenshots in `docs/design/stitch/png/`
- `docs/spec/SOURCE-OF-TRUTH.md`
- `docs/spec/PRODUCT-SPEC.md`
- `docs/spec/UX-FLOWS.md`
- `docs/spec/PHASES.md`
- current Compose screens under `app/src/main/java/com/memoryai/features/**/ui/`
- shared UI/theme components under `app/src/main/java/com/memoryai/ui/`
- theme tokens under `app/src/main/java/com/memoryai/ui/theme/`

The HTML files are the structural/CSS source.
The PNG files are the visual verification source.
`DESIGN-EXTRACTION.md` is the token source.
The existing Compose app is the implementation to be corrected.

---

## Required Pre-Coding Audit

Before editing UI code, create:

```text
docs/design/stitch/UI-FIDELITY-GAP-REPORT.md
```

This report must map every implemented screen to its Stitch reference:

| App area | Current Compose file(s) | Stitch HTML | Stitch PNG | Fidelity gap | Functional delta |
|----------|--------------------------|-------------|------------|--------------|------------------|

For each screen, identify:

- layout differences;
- missing Stitch visual elements;
- wrong colors/tokens;
- wrong typography;
- wrong radius/shadow/depth;
- missing glass/translucency;
- wrong card/chip/button style;
- missing states;
- functional additions that must be preserved.

Do not start broad UI edits until this gap report exists.

---

## Implementation Order

### 1. Token Lock

First align the shared design system:

- colors;
- category colors;
- typography;
- spacing;
- shapes/radius;
- shadows;
- glass/translucent surfaces;
- gradient backgrounds;
- icon sizes;
- bottom safe-zone spacing.

The theme should be derived from `DESIGN-EXTRACTION.md`, not from generic
Material defaults.

### 2. Component Parity

Then align reusable components before screens:

- `PremiumSurface` / `GlassPanel`;
- `MemoryCard`;
- `CategoryBadge`;
- `ProcessingBadge`;
- `EntityChip`;
- `ActionItemChip`;
- `ReminderRow`;
- `PersonCard`;
- `ReportSectionCard`;
- `CustomBottomNavigation`;
- `ExpandableCaptureBottomBar`;
- `FloatingCaptureButton`;
- `VoiceWaveform`;
- app bars;
- search fields;
- text inputs;
- bottom sheets;
- model status rows;
- settings rows.

Every screen should use these components instead of local one-off styling.

### 3. Screen Alignment

Align screens in this priority order:

1. AI Download / AI Status / model download flow.
2. Main Feed / Home.
3. Voice Capture.
4. Memory Saved / Processing.
5. Text Capture.
6. Share Intent / Save From Anywhere.
7. Settings.
8. Search.
9. Conversational Assistant.
10. Memory Detail.
11. Calendar.
12. Reminders.
13. People Hub and Person Detail.
14. Action Items.
15. Reports and Weekly Digest.
16. Meeting Recording and Meeting Summary.
17. Bulk Import.
18. Photo + Voice Annotation.
19. Widgets Preview.

If a screen is not fully functional yet, still align the visible shell/state to
Stitch and mark missing behavior separately.

### 4. Functional Delta Integration

For every screen where the current product has evolved beyond the Stitch HTML,
integrate the new controls without changing the approved style.

Examples:

- The bottom navigation must use `02-main-feed.html` as the canonical reference.
  Default state is `Home / Explore / + / Calendar / AI Assistant`. Tapping `+`
  expands the capture cluster: center becomes microphone, camera appears on the
  left, keyboard/text appears on the right, and the normal nav icons disappear.
- Settings may include default app language, background processing, model status,
  and retry behavior; these should use the same row/chip/surface language from
  `22-settings.html`.
- Share Intent may now support audio; keep `20-share-intent.html` as the visual
  base and add audio preview / add note / voice annotation actions in that same
  bottom-sheet language.
- AI Status may need Gemma/Whisper online download; use `01-ai-download.html`
  and `22-settings.html` as visual bases, not a new dashboard style.
- Processing may need queued, processing, failed, retry, and background states;
  derive these from `04-processing.html`.

---

## Visual Verification

After implementation, perform a screen-by-screen visual review against the PNGs.

For each screen, report:

- reference HTML;
- reference PNG;
- Compose file(s);
- what now matches;
- what was intentionally adapted;
- what still differs;
- why any difference remains.

If possible, capture device screenshots after installing the app and compare them
against `docs/design/stitch/png/`. If automated screenshot comparison is not
available, do a manual side-by-side review and document it.

---

## Acceptance Criteria

This task is complete only when:

- every major implemented screen visually reads as the Stitch design;
- the app no longer looks like a generic Material app;
- shared components use Stitch tokens consistently;
- functional additions are integrated without visual drift;
- all visible strings remain localized via resources where applicable;
- the app builds successfully;
- the final report lists every changed screen and every functional delta;
- there are no broad visual redesigns not traceable to the Stitch HTML/PNG.

---

## Prompt To Give Cursor

```text
You are going to perform a UI fidelity alignment pass for Memory AI.

This is not a redesign task.
This is not "make it look similar".
This is not "use the same colors".

The Stitch HTML/PNG screens are the approved product UI. I want the Android
Compose app to visually match those screens as closely as native Android allows:
same layout, colors, typography, spacing, glass/translucency, shadows, radius,
depth, card style, chips, buttons, bottom navigation, microphone button, and
screen hierarchy.

Critical home/bottom-nav requirement:
docs/design/stitch/html/02-main-feed.html is the canonical bottom navigation
reference, and docs/design/stitch/html/02-main-feed-expanded-capture.html is the
canonical expanded-state reference. Preserve both drawings exactly. The default
nav items must be: Home / Explore / + / Calendar / AI Assistant. The center
action is a + icon, not a microphone. When the user taps +, the + becomes a
microphone, the normal left and right nav icons disappear, and a camera icon
appears on the left while a keyboard/text icon appears on the right. Collapsing
returns to the default bar. This is an interaction extension of the Stitch bar,
not a redesign.

Important nuance:
The product has evolved since the Stitch files were generated. Some screens now
need extra controls, states, buttons, warnings, model download actions,
background processing states, language settings, retry actions, audio share
handling, etc. Preserve those functional changes, but integrate them as
Stitch-native extensions. Do not use functional additions as permission to
redesign the visual language.

Read these first:
- docs/design/stitch/CURSOR-UI-FIDELITY-IMPLEMENTATION.md
- docs/design/stitch/README.md
- docs/design/stitch/MANIFEST.md
- docs/design/stitch/DESIGN-EXTRACTION.md
- all files in docs/design/stitch/html/
- all files in docs/design/stitch/png/
- docs/spec/SOURCE-OF-TRUTH.md
- docs/spec/PRODUCT-SPEC.md
- docs/spec/UX-FLOWS.md
- docs/spec/PHASES.md

Before editing UI code, create:
docs/design/stitch/UI-FIDELITY-GAP-REPORT.md

In that report, map each current Compose screen/component to the matching Stitch
HTML and PNG. For every screen, list:
- current Compose file(s)
- Stitch reference HTML
- Stitch reference PNG
- visual gaps
- functional deltas that must be preserved
- planned changes

Then implement the alignment in this order:

1. Align design tokens/theme to DESIGN-EXTRACTION.md.
2. Align reusable components: glass panels, cards, chips, badges, buttons,
   inputs, bottom sheets, the expandable bottom navigation/capture bar, waveform,
   processing loaders, settings rows, model status rows.
3. Align screens one by one against their Stitch HTML/PNG references.
4. Add functional deltas only inside the Stitch visual language.
5. Run the build/tests needed to prove the app still compiles.
6. Produce a final screen-by-screen fidelity report.

Rules:
- Do not use WebView.
- Do not create a new visual system.
- Do not simplify Stitch into flat Material cards.
- Do not change colors/radius/shadows/spacing unless DESIGN-EXTRACTION.md or the
  source HTML supports it.
- If one HTML/PNG has an isolated visual drift that conflicts with the repeated
  Stitch pattern, treat it as an outlier and follow the dominant pattern from the
  rest of the Stitch set. Document the decision.
- Do not remove functional behavior just to match a static mockup.
- Do not leave local one-off styling when a shared Stitch component should exist.
- If a new UI element is required, derive it from the closest Stitch pattern and
  document the decision.
- If exact CSS behavior such as blur cannot be perfectly reproduced in Compose,
  implement the closest native approximation and document the difference.

Definition of done:
The app should look like the approved Stitch prototype when compared side by
side with the PNGs, while still supporting the current product behavior.
```
