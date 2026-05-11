---
name: Memory AI
colors:
  surface: '#fbf8ff'
  surface-dim: '#dbd9e2'
  surface-bright: '#fbf8ff'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f4f2fc'
  surface-container: '#efedf6'
  surface-container-high: '#e9e7f0'
  surface-container-highest: '#e3e1ea'
  on-surface: '#1a1b22'
  on-surface-variant: '#454652'
  inverse-surface: '#2f3037'
  inverse-on-surface: '#f2eff9'
  outline: '#757684'
  outline-variant: '#c5c5d4'
  surface-tint: '#4355b9'
  primary: '#24389c'
  on-primary: '#ffffff'
  primary-container: '#3f51b5'
  on-primary-container: '#cacfff'
  inverse-primary: '#bac3ff'
  secondary: '#4a626d'
  on-secondary: '#ffffff'
  secondary-container: '#cde6f4'
  on-secondary-container: '#506873'
  tertiary: '#6c3400'
  on-tertiary: '#ffffff'
  tertiary-container: '#8f4700'
  on-tertiary-container: '#ffc7a2'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#dee0ff'
  primary-fixed-dim: '#bac3ff'
  on-primary-fixed: '#00105c'
  on-primary-fixed-variant: '#293ca0'
  secondary-fixed: '#cde6f4'
  secondary-fixed-dim: '#b1cad7'
  on-secondary-fixed: '#051e28'
  on-secondary-fixed-variant: '#334a55'
  tertiary-fixed: '#ffdcc6'
  tertiary-fixed-dim: '#ffb784'
  on-tertiary-fixed: '#301400'
  on-tertiary-fixed-variant: '#713700'
  background: '#fbf8ff'
  on-background: '#1a1b22'
  surface-variant: '#e3e1ea'
typography:
  display-memory:
    fontFamily: Manrope
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 34px
    letterSpacing: -0.02em
  h1:
    fontFamily: Manrope
    fontSize: 20px
    fontWeight: '700'
    lineHeight: 28px
    letterSpacing: -0.01em
  h2:
    fontFamily: Manrope
    fontSize: 17px
    fontWeight: '600'
    lineHeight: 24px
  body-main:
    fontFamily: Manrope
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 26px
  body-secondary:
    fontFamily: Manrope
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  label-caps:
    fontFamily: Manrope
    fontSize: 12px
    fontWeight: '700'
    lineHeight: 16px
    letterSpacing: 0.05em
  metadata:
    fontFamily: Manrope
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  unit: 4px
  margin-page: 24px
  gutter-card: 16px
  stack-sm: 8px
  stack-md: 16px
  stack-lg: 32px
---

## Brand & Style

The visual identity of this design system centers on the concept of "Cognitive Clarity." It is designed to feel like an extension of the user's own mind: quiet, organized, and effortlessly intelligent. The brand personality is sophisticated yet approachable, moving away from robotic aesthetics toward a "human-digital" hybrid that feels like a high-end physical journal translated into a fluid, digital medium.

The design style combines **Minimalism** with **Glassmorphism**. It utilizes a "Layered Intelligence" approach where information lives on distinct planes of depth. The interface avoids heavy decorative elements, relying instead on masterful typography, generous whitespace, and purposeful transparency to guide the user's focus toward their captured thoughts and memories.

## Colors

The color strategy uses a restrained, archival palette to ensure longevity and minimize cognitive load. 

- **Primary Identity:** Deep Indigo is reserved for high-impact brand moments, such as the active state of the voice capture button or subtle iconography in the profile section.
- **Surface Palette:** The background utilizes a soft, cool gray (#F8F9FA) to reduce eye strain. Overlays and cards use a translucent "Cloud White"—a semi-transparent white that allows the subtle background hues to bleed through, creating a sense of depth.
- **Categorization:** Nine distinct accent colors serve as functional signifiers. These are used at low saturation for backgrounds (chips/tags) and high saturation for small indicators (dots/icons) to categorize memories without overwhelming the workspace.

## Typography

**Manrope** is selected for its geometric yet warm character, offering exceptional legibility for transcribed voice notes. The hierarchy is intentionally "flat," using subtle weight shifts rather than dramatic size changes to maintain a professional tone.

- **The Memory Text:** Voice transcriptions should be displayed in the `display-memory` style, emphasizing the content as the primary artifact.
- **Metadata:** All temporal and spatial data (time, location, category) uses the `metadata` style in a muted cool gray to keep the focus on the user's intent.
- **Caps Labels:** Used sparingly for category headers to provide a structural anchor without requiring large font sizes.

## Layout & Spacing

This design system employs a **Fluid Grid** model with generous margins to create an "airy" and expensive feel. 

- **Margins:** A standard 24px horizontal margin ensures content is never cramped against the device edges.
- **Vertical Rhythm:** A base 4px unit scales into a "Stacking" system. Major sections are separated by 32px (stack-lg), while related elements within a card use 8px (stack-sm).
- **Safe Zones:** The bottom 120px of the screen is reserved for the floating navigation and the iconic microphone capture button, ensuring the most frequent action is always within the "natural thumb zone."

## Elevation & Depth

Hierarchy is established through **Backdrop Blurs** and **Ambient Shadows** rather than traditional borders.

1.  **Level 0 (Base):** The off-white background (#F8F9FA).
2.  **Level 1 (Cards):** Translucent white panels with a 20px blur radius background filter. These feature a very soft, 12% opacity shadow with a large spread (Y: 4, Blur: 20) to simulate a surface floating just above the base.
3.  **Level 2 (Active Elements):** Floating navigation and capture buttons. These use a more pronounced 18% opacity shadow and a slightly higher tint of the Primary Indigo to indicate interactability.
4.  **Level 3 (Modals/Overlays):** Full-screen blurs that desaturate the content behind, bringing the focus entirely to the current task.

## Shapes

The shape language is consistently **Rounded**, reflecting the "calm and intelligent" brand pillars. 

- **Primary Cards:** Use a 24px (rounded-xl) corner radius to create a soft, friendly container for memories.
- **Chips & Inputs:** Use a 12px (rounded-lg) radius.
- **Capture Button:** A perfect circle (pill-shaped), housing the iconic microphone, serving as the visual anchor of the entire system.
- **Interactive States:** Subtle 1px inner strokes (light border) are used on translucent elements to define edges against varied background content.

## Components

- **The Memory Card:** The core component. Features a translucent white background, a category-colored indicator (2px vertical line on the left), the memory text, and metadata at the bottom.
- **Translucent Chips:** Category tags used for filtering. They should have a 10% opacity background of their respective category color and 100% opacity text of the same color.
- **Floating Navigation:** A glass-morphic bar docked at the bottom. It should house 4 icons with the central "Capture" button breaking the top plane of the bar.
- **Iconic Microphone Button:** A 64x64px circular button. When idle, it is Primary Indigo with a white icon. When active (recording), it should have a subtle, pulsing glow effect using a semi-transparent Indigo shadow.
- **Input Fields:** Search and edit fields should be borderless, utilizing a slightly darker gray than the background (#F1F3F5) with a 12px corner radius to feel "recessed" rather than "floating."
- **Empty States:** Use fine-line illustrations and `body-secondary` text to maintain the clean, minimal aesthetic when no memories are present.