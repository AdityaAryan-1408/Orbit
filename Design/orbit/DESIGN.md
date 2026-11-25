---
name: Orbit
colors:
  surface: '#121317'
  surface-dim: '#121317'
  surface-bright: '#38393d'
  surface-container-lowest: '#0d0e12'
  surface-container-low: '#1a1b20'
  surface-container: '#1f1f24'
  surface-container-high: '#292a2e'
  surface-container-highest: '#343439'
  on-surface: '#e3e2e7'
  on-surface-variant: '#dcc0ba'
  inverse-surface: '#e3e2e7'
  inverse-on-surface: '#2f3035'
  outline: '#a48b86'
  outline-variant: '#56423e'
  surface-tint: '#ffb4a4'
  primary: '#ffb4a4'
  on-primary: '#601305'
  primary-container: '#ff8a71'
  on-primary-container: '#752212'
  inverse-primary: '#9f412d'
  secondary: '#42deb7'
  on-secondary: '#00382b'
  secondary-container: '#03c19d'
  on-secondary-container: '#004939'
  tertiary: '#4cddbd'
  on-tertiary: '#00382d'
  tertiary-container: '#1ec0a2'
  on-tertiary-container: '#00483b'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#ffdad3'
  primary-fixed-dim: '#ffb4a4'
  on-primary-fixed: '#3e0500'
  on-primary-fixed-variant: '#7f2a18'
  secondary-fixed: '#66fbd3'
  secondary-fixed-dim: '#42deb7'
  on-secondary-fixed: '#002018'
  on-secondary-fixed-variant: '#005140'
  tertiary-fixed: '#6df9d9'
  tertiary-fixed-dim: '#4cddbd'
  on-tertiary-fixed: '#002019'
  on-tertiary-fixed-variant: '#005143'
  background: '#121317'
  on-background: '#e3e2e7'
  surface-variant: '#343439'
  surface-elevated: '#15171E'
  text-primary: '#F5F5F7'
  text-secondary: '#A1A6B3'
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

This design system supports a native Android personal productivity and daily utility application built for calm, effortless daily organization in low-light and evening environments. Its personality is warm, focused, and quietly encouraging—replacing the harsh glare of traditional dark interfaces with deep AMOLED-friendly contrast and gentle, atmospheric depth. The target audience consists of mobile-first individuals managing daily routines, habits, and personal schedules who value both nocturnal visual comfort and one-handed ergonomic efficiency.

The visual direction synthesizes three complementary movements:
- **Corporate / Modern (Samsung One UI & Material Design 3):** Large, comfortable headings, generous vertical breathing room, thumb-friendly one-handed layouts, expressive pill-shaped interactive controls, and smooth, approachable iconography.
- **Selective Glassmorphism (Liquid Glass):** Elevated dark frosted surfaces with subtle translucent borders (`rgba(255, 255, 255, 0.08)`) and backdrop blur, reserved for floating navigation bars, quick-action overlays, and transient utility sheets.
- **Atmospheric Depth:** Soft ambient coral and mint glow orbs positioned subtly behind key surface layers to prevent the dark canvas from feeling flat or sterile.

## Colors

The dark-mode palette pairs AMOLED-friendly near-black surfaces with luminous, readable accents and crisp off-white typography.

- **Surfaces & Canvas:** Deep near-black (`#0D0E12`) anchors the primary canvas for maximum contrast and AMOLED power efficiency. Elevated cards and containers step up to deep charcoal (`#15171E`), while glassmorphic overlays use semi-transparent charcoal (`rgba(21, 23, 30, 0.72)`) with subtle `1px` translucent borders (`rgba(255, 255, 255, 0.08)`).
- **Primary (`#FF8A71`):** Warm coral/peach drives primary actions, active states, progress indicators, and key interactive highlights, tuned for high legibility against dark charcoal without harshness.
- **Secondary (`#3DDAB4`):** Crisp mint provides calm, refreshing contrast for secondary actions, habit streaks, completion states, and informational badges.
- **Typography & Ink:** High-contrast off-white (`#F5F5F7`) ensures effortless legibility for primary text and headings, while cool slate (`#A1A6B3`) handles supporting metadata, timestamps, and secondary labels.

## Typography

**Plus Jakarta Sans** serves as the unified typeface across headlines, body copy, and UI labels. Its soft, rounded geometric terminals deliver a friendly, approachable tone while maintaining crisp legibility against dark `#0D0E12` and `#15171E` surfaces.

- **One UI-Inspired Hierarchy:** Top-level screen headers use `display-lg-mobile` or `headline-lg-mobile` with generous top padding to establish a calm viewing area, naturally pushing interactive controls into the lower, thumb-reachable zone.
- **Weight & Contrast:** Semi-bold (`600`) and bold (`700`) weights in `#F5F5F7` anchor titles, routine names, and primary actions, while regular (`400`) and medium (`500`) weights in `#A1A6B3` keep supporting descriptions and timestamps effortless to scan without visual halation.

## Layout & Spacing

The layout uses a **fluid grid** tailored for native Android ergonomics, prioritizing comfortable one-handed reachability and generous breathing room between content groups.

- **Mobile (< 600dp):** 4-column fluid grid with `1.25rem` (20px) outer margins and `1rem` (16px) gutters. Primary interactive elements—floating navigation, quick-add buttons, and bottom sheets—are anchored in the lower third of the viewport.
- **Tablet & Foldables (600dp – 839dp):** 8-column fluid grid with `1.5rem` (24px) outer margins. Routine lists and detail views transition into a two-pane layout.
- **Desktop / Large Tablets (≥ 840dp):** 12-column fluid grid with `2rem` (32px) outer margins, supporting multi-column dashboard cards for daily schedules, habit streaks, and quick utilities.

## Elevation & Depth

Depth in dark mode is communicated through **tonal layers**, **selective glassmorphism**, and **ambient glow orbs**:

- **Tonal Layers:** The AMOLED near-black base (`#0D0E12`) sits beneath elevated charcoal card containers (`#15171E`), establishing clear hierarchy without heavy drop shadows.
- **Translucent Borders:** Elevated cards and glassmorphic surfaces use a crisp `1px` inner border (`rgba(255, 255, 255, 0.08)`) to define edges cleanly against the dark canvas.
- **Selective Glassmorphism (Liquid Glass):** Floating navigation bars, quick-action overlays, and modal sheets use frosted dark translucent backgrounds (`rgba(21, 23, 30, 0.72)`) paired with a `16px–20px` backdrop blur.
- **Ambient Glow Orbs:** Soft, heavily diffused radial gradients in coral (`#FF8A71`) and mint (`#3DDAB4`) at low opacity (`0.08–0.14`) sit behind key hero cards and active focus areas, adding warmth and atmospheric depth.

## Shapes

The shape language pairs generous, friendly card radii with expressive pill-shaped interactive controls, preserving One UI and Material You geometry:

- **Cards & Containers:** Standard cards use `1.5rem` (24px) to `1.75rem` (28px) corner radii for a soft, approachable silhouette.
- **Pill-Shaped Controls:** Primary buttons, filter chips, and floating navigation pills use full-radius (`9999px`) corners.
- **Inputs & Nested Elements:** Text fields and nested list items use `0.75rem` (12px) to `1rem` (16px) radii so they sit harmoniously inside larger 24px–28px parent cards.

## Components

- **Buttons:** Primary actions use pill-shaped (`9999px`) containers filled with `#FF8A71` and high-contrast dark ink (`#0D0E12`) in bold `label-lg` text. Secondary actions use translucent charcoal fills (`rgba(255, 255, 255, 0.06)`) with `1px` `rgba(255, 255, 255, 0.08)` borders and `#F5F5F7` text.
- **Chips:** Expressive pill-shaped filter and category chips (`0.5rem` vertical, `1rem` horizontal padding). Selected states use a subtle coral (`rgba(255, 138, 113, 0.16)`) or mint (`rgba(61, 218, 180, 0.16)`) tint with a matching low-opacity border; unselected states use `#15171E` with `rgba(255, 255, 255, 0.08)` borders.
- **Cards:** Routine and task cards feature `24px–28px` rounded corners, `1.25rem` internal padding, `#15171E` tonal elevation, and `1px` `rgba(255, 255, 255, 0.08)` borders.
- **Lists:** Generous `0.75rem` vertical spacing between list items, with clear leading icons/checkboxes and trailing time or mint (`#3DDAB4`) streak badges.
- **Checkboxes & Radio Buttons:** Rounded-square checkboxes (`8px` radius) and circular radio buttons with smooth scale-and-fill animations in `#FF8A71` or `#3DDAB4` for completed habits.
- **Input Fields:** Softly rounded (`16px` radius) `#15171E` containers with `1px` `rgba(255, 255, 255, 0.08)` borders, `#FF8A71` focus rings, and clear `#A1A6B3` labels.
- **Floating Navigation Bar & FAB:** A frosted dark glassmorphic bottom navigation pill (`20px` backdrop blur, `rgba(255, 255, 255, 0.08)` border) paired with a thumb-reachable `#FF8A71` Floating Action Button for instant task or routine creation.