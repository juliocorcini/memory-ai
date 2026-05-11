# Cursor Visual Handoff - Stitch to Native Compose

Use this document when asking Cursor or another implementation agent to build the
Memory AI UI from the Stitch wireframes.

## Core Instruction

The Stitch files are the visual source of truth.

Do not ask the agent to "make something similar". Ask for a faithful native port
of the existing Stitch HTML/CSS/PNG design into Jetpack Compose.

The implementation should translate the design into reusable native Android
components. It must not render the HTML through a WebView.

## Required References

Before implementing UI, the agent must read:

- `docs/design/stitch/README.md`
- `docs/design/stitch/MANIFEST.md`
- `docs/design/stitch/STITCH-DESIGN.md`
- all screen HTML files in `docs/design/stitch/html/`
- all relevant PNG screenshots in `docs/design/stitch/png/`
- `docs/spec/PRODUCT-SPEC.md`
- `docs/spec/UX-FLOWS.md`
- `docs/spec/PROJECT-STRUCTURE.md`

## Mandatory Design Extraction Step

Before writing UI code, the agent must create:

```text
docs/design/stitch/DESIGN-EXTRACTION.md
```

That file must document the actual design values extracted from the Stitch
HTML/CSS and PNGs:

- exact color palette;
- category colors;
- gradients;
- background treatments;
- glass/translucent surface styles;
- blur approximations;
- shadows;
- border radii;
- typography sizes and weights;
- spacing scale;
- icon style;
- card styles;
- chip styles;
- button styles;
- bottom navigation style;
- floating microphone button style;
- loading/analyzing states;
- list of screens found;
- list of reusable components found.

The agent must not start implementing Compose UI until this extraction file
exists.

## Visual Fidelity Rules

The agent must preserve, as closely as possible:

- layout composition;
- screen hierarchy;
- colors;
- gradients;
- spacing;
- proportions;
- card structure;
- shadows;
- radius;
- translucency;
- blur/glass effects;
- chips;
- badges;
- bottom navigation;
- microphone button;
- voice/waveform visuals;
- AI processing visuals;
- empty/loading/success states.

The agent may adapt details only when required by native Android constraints.
Every meaningful adaptation must be documented in the final report.

## Explicit Non-Goals

The agent must not:

- redesign the app from scratch;
- create a generic default-themed interface;
- simplify the visual language because it is easier;
- replace translucent/glass surfaces with plain flat cards unless there is a
  technical reason;
- change the palette;
- change the visual hierarchy;
- ignore PNG screenshots;
- use WebView as the production UI;
- start with backend, database, or AI logic before the UI handoff task asks for
  it.

## Suggested Cursor Prompt

```text
You will prepare the Memory AI UI implementation using the Stitch wireframes as
the visual source of truth.

We are not implementing backend, database, or AI logic yet. This task is design
handoff and native UI foundation only.

Read these files first:
- docs/design/stitch/README.md
- docs/design/stitch/CURSOR-VISUAL-HANDOFF.md
- docs/design/stitch/MANIFEST.md
- docs/design/stitch/STITCH-DESIGN.md
- all HTML files in docs/design/stitch/html/
- all PNG screenshots in docs/design/stitch/png/
- docs/spec/PRODUCT-SPEC.md
- docs/spec/UX-FLOWS.md
- docs/spec/PROJECT-STRUCTURE.md

Important:
- Do not redesign.
- Do not make something merely inspired by the wireframes.
- Do not use a generic Material Design look.
- Do not use WebView.
- Port the Stitch HTML/CSS/PNG design faithfully into native Jetpack Compose
  components when implementation starts.

First, create docs/design/stitch/DESIGN-EXTRACTION.md by extracting the actual
visual system from the Stitch files: colors, gradients, typography, spacing,
radius, shadows, glass effects, card styles, chips, buttons, bottom navigation,
microphone button, and reusable components.

After creating DESIGN-EXTRACTION.md, stop and report what you found. Do not
implement app screens yet unless I explicitly ask for the UI implementation
phase.
```

## Acceptance Criteria for Future UI Implementation

When UI implementation starts, the result is acceptable only if:

- the app clearly looks derived from the Stitch design;
- side-by-side comparison with the PNGs shows strong visual fidelity;
- the UI does not look like a default Android template;
- reusable Compose components reflect the extracted Stitch design system;
- all major screens from `MANIFEST.md` exist or are explicitly marked pending;
- visual differences are listed screen by screen.
