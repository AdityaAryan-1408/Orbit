---
name: Routina
colors:
  surface: '#fdf9f5'
  surface-dim: '#ddd9d6'
  surface-bright: '#fdf9f5'
  surface-container-lowest: '#ffffff'
  surface-container-low: '#f7f3ef'
  surface-container: '#f1ede9'
  surface-container-high: '#ebe7e4'
  surface-container-highest: '#e5e2de'
  on-surface: '#1c1c19'
  on-surface-variant: '#56423e'
  inverse-surface: '#31302e'
  inverse-on-surface: '#f4f0ec'
  outline: '#89726d'
  outline-variant: '#dcc0ba'
  surface-tint: '#9f412d'
  primary: '#9f412d'
  on-primary: '#ffffff'
  primary-container: '#ff8a71'
  on-primary-container: '#752212'
  inverse-primary: '#ffb4a4'
  secondary: '#565f6b'
  on-secondary: '#ffffff'
  secondary-container: '#dae3f1'
  on-secondary-container: '#5c6571'
  tertiary: '#006b59'
  on-tertiary: '#ffffff'
  tertiary-container: '#1ec0a2'
  on-tertiary-container: '#00483b'
  error: '#ba1a1a'
  on-error: '#ffffff'
  error-container: '#ffdad6'
  on-error-container: '#93000a'
  primary-fixed: '#ffdad3'
  primary-fixed-dim: '#ffb4a4'
  on-primary-fixed: '#3e0500'
  on-primary-fixed-variant: '#7f2a18'
  secondary-fixed: '#dae3f1'
  secondary-fixed-dim: '#bec7d5'
  on-secondary-fixed: '#131c26'
  on-secondary-fixed-variant: '#3f4853'
  tertiary-fixed: '#6df9d9'
  tertiary-fixed-dim: '#4cddbd'
  on-tertiary-fixed: '#002019'
  on-tertiary-fixed-variant: '#005143'
  background: '#fdf9f5'
  on-background: '#1c1c19'
  surface-variant: '#e5e2de'
typography:
  display-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 44px
    fontWeight: '700'
    lineHeight: 52px
    letterSpacing: -0.02em
  display-lg-mobile:
    fontFamily: Plus Jakarta Sans
    fontSize: 32px
    fontWeight: '700'
    lineHeight: 40px
    letterSpacing: -0.02em
  headline-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 32px
    fontWeight: '600'
    lineHeight: 40px
    letterSpacing: -0.015em
  headline-lg-mobile:
    fontFamily: Plus Jakarta Sans
    fontSize: 26px
    fontWeight: '600'
    lineHeight: 34px
    letterSpacing: -0.015em
  headline-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.01em
  headline-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
  title-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 18px
    fontWeight: '600'
    lineHeight: 24px
  title-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 16px
    fontWeight: '600'
    lineHeight: 22px
  body-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 16px
    fontWeight: '400'
    lineHeight: 24px
  body-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 14px
    fontWeight: '400'
    lineHeight: 20px
  label-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 14px
    fontWeight: '600'
    lineHeight: 20px
    letterSpacing: 0.01em
  label-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 12px
    fontWeight: '500'
    lineHeight: 16px
    letterSpacing: 0.02em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1rem
  margin: 1.25rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2rem
---

## Brand & Style

This design system supports a native Android personal productivity and daily utility application built for calm, effortless daily organization. Its personality is warm, approachable, and quietly encouraging—replacing the sterile urgency of traditional task managers with a sense of clarity and gentle momentum. The target audience consists of mobile-first individuals managing daily routines, habits, and personal schedules who value both aesthetic warmth and one-handed ergonomic efficiency.

The visual direction synthesizes three complementary movements:
- **Corporate / Modern (Samsung One UI & Material Design 3):** Large, comfortable headings, generous vertical breathing room, thumb-friendly one-handed layouts, expressive pill-shaped interactive controls, and smooth, approachable iconography.
- **Selective Glassmorphism (Liquid Glass):** Frosted translucent surfaces with subtle backdrop blur and soft edge highlights, reserved for floating navigation bars, quick-action overlays, and transient utility sheets to create depth without visual clutter.

## Colors

The color palette balances warm, tactile comfort with crisp legibility across both light and dark environments.

### Light Theme (Default)
- **Surfaces:** Warm cream and off-white (`#FFFBF7`) form the primary canvas, paired with slightly elevated pure-warm white cards (`#FFFFFF`) and soft pastel background washes.
- **Primary (`#FF8A71`):** Warm peach/coral drives primary actions, active states, progress indicators, and key interactive highlights.
- **Secondary (`#E8F1FF`):** Subtle cool blue provides calm contrast for secondary containers, informational chips, and background accents.
- **Text & Ink:** Deep warm charcoal (`#1C1917`) for primary text and muted slate (`#6B6661`) for secondary metadata, ensuring accessible contrast against warm cream surfaces.

### Dark Theme (AMOLED-Friendly)
- **Surfaces:** Deep near-black (`#0F1014`) anchors the primary canvas for AMOLED power efficiency, while deep charcoal (`#181A20`) defines elevated cards and containers.
- **Accents:** A slightly lifted, readable soft peach/coral (`#FF9A85`) replaces the light-mode primary to maintain vibrancy and contrast without harshness.
- **Translucent Layers:** Dark-mode glassmorphic surfaces use semi-transparent charcoal (`rgba(24, 26, 32, 0.72)`) with carefully controlled, low-opacity top-edge highlights (`rgba(255, 255, 255, 0.08)`).

## Typography

**Plus Jakarta Sans** serves as the unified typeface across headlines, body copy, and UI labels. Its soft, rounded geometric terminals deliver a friendly, approachable tone while maintaining crisp legibility at small mobile sizes.

- **One UI-Inspired Hierarchy:** Top-level screen headers use `display-lg-mobile` or `headline-lg-mobile` with generous top padding to establish a calm viewing area, naturally pushing interactive controls into the lower, thumb-reachable zone.
- **Weight Contrast:** Semi-bold (`600`) and bold (`700`) weights anchor titles, routine names, and primary actions, while regular (`400`) and medium (`500`) weights keep supporting descriptions and timestamps effortless to scan.

## Layout & Spacing

The layout uses a **fluid grid** tailored for native Android ergonomics, prioritizing comfortable one-handed reachability and generous breathing room between content groups.

- **Mobile (< 600dp):** 4-column fluid grid with `1.25rem` (20px) outer margins and `1rem` (16px) gutters. Primary interactive elements—floating navigation, quick-add buttons, and bottom sheets—are anchored in the lower third of the viewport.
- **Tablet & Foldables (600dp – 839dp):** 8-column fluid grid with `1.5rem` (24px) outer margins. Routine lists and detail views transition into a two-pane layout.
- **Desktop / Large Tablets (≥ 840dp):** 12-column fluid grid with `2rem` (32px) outer margins, supporting multi-column dashboard cards for daily schedules, habit streaks, and quick utilities.

## Elevation & Depth

Depth is communicated through a combination of **tonal layers**, **soft ambient shadows**, and **selective glassmorphism**:

- **Tonal Layers:** Base surfaces (`#FFFBF7` in light mode, `#0F1014` in dark mode) sit beneath elevated card containers (`#FFFFFF` in light mode, `#181A20` in dark mode) to establish clear hierarchy without heavy borders.
- **Ambient Shadows (Light Mode):** Elevated cards use extra-diffused, low-opacity warm-tinted shadows (e.g., `0 8px 24px rgba(28, 25, 23, 0.05)`) to feel light and tactile rather than harsh.
- **Selective Glassmorphism (Liquid Glass):** Floating navigation bars, quick-action overlays, and modal sheets use frosted translucent backgrounds (`rgba(255, 251, 247, 0.78)` in light mode; `rgba(24, 26, 32, 0.72)` in dark mode) paired with a `16px–20px` backdrop blur and a subtle `1px` inner highlight border to separate floating controls from scrolling content.

## Shapes

The shape language pairs generous, friendly card radii with expressive pill-shaped interactive controls:

- **Cards & Containers:** Standard cards use `1.5rem` (24px) to `1.75rem` (28px) corner radii, echoing Samsung One UI's soft, approachable geometry.
- **Pill-Shaped Controls:** Primary buttons, filter chips, and floating navigation pills use full-radius (`9999px`) corners in the spirit of Material Design 3.
- **Inputs & Nested Elements:** Text fields and nested list items use `0.75rem` (12px) to `1rem` (16px) radii so they sit harmoniously inside larger 24px–28px parent cards.

## Components

- **Buttons:** Primary actions use pill-shaped (`9999px`) containers filled with `#FF8A71` (light) or `#FF9A85` (dark) and bold `label-lg` text. Secondary actions use soft `#E8F1FF` tonal fills in light mode or translucent charcoal in dark mode.
- **Chips:** Expressive pill-shaped filter and category chips (`0.5rem` vertical, `1rem` horizontal padding). Selected states use a warm peach tint with a subtle border; unselected states use neutral surface-container tones.
- **Cards:** Routine and task cards feature `24px–28px` rounded corners, `1.25rem` internal padding, and soft ambient shadows in light mode or `#181A20` tonal elevation in dark mode.
- **Lists:** Generous `0.75rem` vertical spacing between list items, with clear leading icons/checkboxes and trailing time/streak badges.
- **Checkboxes & Radio Buttons:** Rounded-square checkboxes (`8px` radius) and circular radio buttons with smooth scale-and-fill animations in the primary peach/coral accent.
- **Input Fields:** Softly rounded (`16px` radius) filled containers with subtle focus rings in `#FF8A71` / `#FF9A85` and clear floating or top-aligned labels.
- **Floating Navigation Bar & FAB:** A frosted glassmorphic bottom navigation pill (`20px` backdrop blur, subtle top highlight) paired with a thumb-reachable Floating Action Button for instant task or routine creation.