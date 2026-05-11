# Memory AI - Stitch Design References

This folder stores the Stitch-generated visual design references for Memory AI.

These files are part of the project planning package and must be treated as the
visual source of truth for UI implementation.

## Folder Layout

```text
docs/design/stitch/
├── README.md
├── CURSOR-VISUAL-HANDOFF.md
├── CURSOR-UI-FIDELITY-IMPLEMENTATION.md
├── MANIFEST.md
├── STITCH-DESIGN.md
├── html/
│   ├── 01-ai-download.html
│   ├── 02-main-feed.html
│   └── ...
├── png/
│   ├── 01-ai-download.png
│   ├── 02-main-feed.png
│   └── ...
└── assets/
    └── ...
```

## What Is Included

- One HTML file per screen in `html/`, plus approved variants when a screen has
  an interaction state that needs its own visual reference.
- One PNG screenshot per screen/variant in `png/`.
- Stitch's generated design notes in `STITCH-DESIGN.md`.
- `MANIFEST.md` maps each Memory AI screen to its exact HTML and PNG reference.

If new Stitch exports are added later, keep filenames numbered and descriptive,
for example `24-new-screen.html` and `24-new-screen.png`, then update
`MANIFEST.md`.

## Design Authority

The Stitch HTML and PNG files are not optional inspiration. They are the visual
contract for the app.

Implementation agents must:

- read the HTML/CSS before implementing UI;
- inspect the PNG screenshots before implementing UI;
- read `STITCH-DESIGN.md` if present;
- extract colors, gradients, shadows, spacing, radius, typography, and component
  styles from the Stitch files;
- port the design into native Android Jetpack Compose components;
- preserve the original visual identity as closely as possible.

Implementation agents must not:

- redesign screens freely;
- replace the design with a generic Material Design look;
- use the Stitch HTML inside a WebView as the app UI;
- invent a new palette, card style, button style, or navigation style unless the
  Stitch design is missing that state.

See `CURSOR-VISUAL-HANDOFF.md` for the initial design extraction handoff.

See `CURSOR-UI-FIDELITY-IMPLEMENTATION.md` when the app already has Compose UI
and the task is to align implemented screens back to the approved Stitch
HTML/PNG visuals.
