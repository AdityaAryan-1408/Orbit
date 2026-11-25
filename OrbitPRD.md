# Routina --- Product & Development Foundation (v2)

**Document type:** Project definition and development plan\
**Status:** Living document --- v2 adds the design direction, a platform/policy review, and resolves several open items as *proposals pending approval*\
**Platform:** Android\
**Primary goal:** Build a reliable, polished, native Android personal utility application, initially for personal use and eventually suitable for a public Google Play release.

------------------------------------------------------------------------

## 0. What Changed in v2

| # | Change | Why |
|---|--------|-----|
| 1 | **Section 4 rewritten** with the design philosophy (glass surfaces, single-accent tonal system, user-changeable accent) | Design direction now exists via reference mockups |
| 2 | **Glass vs. "no jank" conflict resolved** with a three-tier rendering model (Section 4.4) | The original mandates zero jank *and* (now) a blur-heavy look; these need an explicit budget |
| 3 | **Widgets cannot do backdrop blur**; added a widget styling rule (Section 4.8) | Widgets run via RemoteViews/Glance, outside Compose's render pipeline |
| 4 | **Target API made concrete**: `targetSdk 36` is mandatory for new apps and updates on Google Play since 31 Aug 2026 | The original only said "review target API requirements" in Phase 8 |
| 5 | **Proposed `minSdk 31` (Android 12)** | Real blur and Material You dynamic color both arrive with Android 12; this closes the open "version range" item |
| 6 | **Alarm/permission specifics added**: exact-alarm permission choice, full-screen intent, OEM battery restrictions | These are the usual reasons reminder apps silently fail, and Play policy gates some of them |
| 7 | **Notification data treated as sensitive** (default exclusions, retention defaults, AI consent rule) | Notification content includes OTPs, banking and private messages |
| 8 | **Android developer verification** added to Phase 1/8 | Rolling out globally in 2027; affects even sideloaded personal builds |
| 9 | **Theme/accent engine moved into Phase 1**; **thin widget spike added to Phase 2** | Principle #2 says plan widgets early, but widgets originally started in Phase 4 |
| 10 | **Single module first, modularize later**; added backup/export; added a proposed MVP cut | Solo-developer build times and the missing "exact MVP" item |

------------------------------------------------------------------------

## 1. Product Definition

Routina is an Android-first personal utility and productivity application designed to help users manage their time, attention, reminders, notifications, habits, and everyday activities from one place.

Routina should grow beyond a conventional reminder or habit-tracking app. Its broader purpose is to make daily life easier to organize by combining practical utilities with useful summaries, focus tools, and intelligent assistance.

The product will be developed for personal use first, but its architecture, permission handling, data practices, reliability, and overall engineering quality should follow production standards so that it can be prepared for a public release later.

### Product principles

-   **Reliable first:** Reminders, alarms, notifications, and widgets must work consistently. These are foundational capabilities, not optional polish.
-   **Widget-centered experience:** Home-screen widgets are a core part of Routina. Users should be able to see useful information and perform common actions without repeatedly opening the app.
-   **Fast and responsive:** The app should launch quickly, respond immediately to input, and remain smooth during navigation, scrolling, transitions, and animations.
-   **No lag or jank:** Avoid unnecessary work on the main thread, inefficient recomposition, excessive background processing, and heavy UI components. Performance must be tested on real devices. *(v2: this explicitly includes the cost of blur and translucency --- see Section 4.4.)*
-   **Native Android behavior:** Use Android platform APIs directly where they provide better reliability, integration, or control.
-   **Offline-first:** Core functionality should work without an internet connection. Network access should only be required for features that genuinely need it.
-   **Extensible architecture:** New ideas and modules should be addable without repeatedly restructuring the entire application.
-   **User control:** Provide clear settings for notification access, permissions, focus behavior, data, optional AI processing, and appearance (accent color, transparency).
-   **Production-minded implementation:** Follow Android and Google Play requirements, use least-privilege permissions, and document sensitive capabilities.

------------------------------------------------------------------------

## 2. Initial Feature Vision

The following is an initial feature inventory, not a finalized scope. Features may be refined, deferred, expanded, or removed as development progresses.

### 2.1 Daily Brief

A daily overview that helps the user understand what happened and what needs attention.

Potential capabilities:

-   Summarize notifications received during a selected period, such as overnight.
-   Highlight important messages, alerts, missed calls, and reminders.
-   Show upcoming tasks, events, and scheduled activities.
-   Surface items that may need attention.
-   Allow the user to inspect the underlying notifications or source items.

The brief should be useful and concise, with clear links back to the original information. Summaries must not silently replace or discard source notifications.

### 2.2 Notification Intelligence

A central place to review and organize notifications from other applications.

Potential capabilities:

-   Capture notifications after the user grants notification access.
-   Maintain a searchable notification history, subject to Android and application limitations.
-   Group notifications by app, conversation, or time.
-   Filter or prioritize selected apps and notification categories.
-   Support summaries and Daily Brief generation.
-   Provide controls for retention, exclusions, and sensitive app handling.

**Platform note:** Notification access is provided through Android's `NotificationListenerService`. Routina can only access notification content that Android and the originating app expose. It cannot recover notifications from before access was granted or guarantee access to redacted/hidden content. Recent Android versions also redact some sensitive content (such as one-time codes) for non-privileged listeners, so Routina must not be designed around reading it.

**Sensitive-data rules (v2):**

-   Notification content is treated as sensitive personal data from day one.
-   Banking, payments, authenticator, and OTP-style apps are **excluded by default**; the user can opt them in.
-   Retention has a conservative default (e.g. short rolling window) that the user can extend.
-   The notification database is excluded from cloud backup and device transfer by default.
-   Decide in Phase 3 whether the notification store is encrypted at rest (Keystore-backed) and record the decision.
-   Notification content never leaves the device without explicit, per-feature user consent (see Section 2.8).
-   Sideloaded builds on Android 13+ may require the user to allow "restricted settings" before notification access can be enabled; the onboarding flow must explain this.

### 2.3 Reminders and Alarms

A dependable reminder and alarm system.

Potential capabilities:

-   One-time and recurring reminders.
-   Daily, weekly, monthly, and custom recurrence rules.
-   Custom notification sounds selected from device storage, where supported.
-   Vibration and configurable notification actions.
-   Snooze and dismiss actions.
-   Optional early notifications.
-   Recovery and rescheduling after device reboot.
-   Clear handling of notification and exact-alarm permissions.

**Priority:** Alarm and reminder delivery is a critical system capability. It must be implemented and tested before the app is considered functionally complete.

**Continuous-ringing alarm refinement (backlog / post-MVP polish):** True alarms should present a full-screen lock-screen display with a continuously looping custom tune (via an alarm foreground service / `MediaPlayer`) rather than a brief 1--2 second notification chime, so Smart Snooze Challenges serve their intended wake-up purpose.

**Permission and policy specifics (v2):**

-   Distinguish **alarms** (user expects an alarm-clock experience) from **reminders** (a timely notification). Use the alarm-clock scheduling API for true alarms and exact-while-idle scheduling for reminders.
-   Exact-alarm access differs by permission: `SCHEDULE_EXACT_ALARM` is user-revocable and not granted by default on new installs for recent Android versions; `USE_EXACT_ALARM` is auto-granted but Google Play restricts it to apps whose core function is alarms or calendar-style events. Choose deliberately, document the justification, and verify against current Play policy before release.
-   Full-screen alarm presentation over the lock screen uses the full-screen-intent permission, which Play restricts for most apps on recent Android versions. Treat it as a permission that may be denied and design a graceful fallback (high-priority heads-up notification).
-   Battery optimization and manufacturer task-killers (Xiaomi, Oppo, Vivo, Samsung and others) can delay or kill alarms. Include an onboarding "reliability check" screen that detects and guides the user through the relevant settings, and record per-manufacturer findings in the test matrix.

### 2.4 Smart Snooze Challenges

Make snoozing more intentional than tapping a single button.

Potential challenge types:

-   Simple arithmetic questions.
-   Small logic or pattern puzzles.
-   Memory-sequence challenges.
-   Typing or other short interactions.

Potential settings:

-   Challenge type and difficulty.
-   Challenge frequency or number of steps.
-   Snooze duration.
-   Per-reminder configuration.
-   A way to disable challenges when appropriate.

Challenges should be quick, accessible, and reliable. They must not prevent the user from accessing essential device controls.

### 2.5 Focus Mode

A focused work or study session inspired by focus applications such as Forest.

Potential capabilities:

-   Preset and custom focus durations.
-   A distraction-free focus screen and timer.
-   Session history and statistics.
-   Completed, abandoned, and interrupted session tracking.
-   Warnings and confirmation friction when the user tries to leave or end a session.
-   Optional detection of selected distracting apps, subject to user-granted permissions.
-   Daily and weekly focus summaries.

**Platform note:** A normal Android application cannot completely prevent a user from pressing Home, opening Recents, force-stopping the app, or changing system settings. Routina should provide useful friction and distraction awareness without claiming to lock down the device.

**Policy note (v2):** App-usage detection should use the usage-access permission only. Do not use accessibility services for distraction detection; Google Play restricts that API to genuine accessibility use and it is a common rejection reason.

### 2.6 Planner, Tasks, and Habits

Potential capabilities:

-   Tasks, notes, events, and reminders.
-   Daily agenda and timeline.
-   Recurring tasks and habits.
-   Completion tracking, streaks, and progress statistics.
-   Links between reminders, habits, and focus sessions.

### 2.7 Widgets

Widgets are a first-class part of Routina and must be planned as product features, not added as an afterthought.

Potential widget capabilities:

-   Today's agenda and upcoming reminders.
-   Task lists with interactive checkboxes.
-   Habit progress (ring widgets matching the in-app progress rings).
-   Countdown timers and focus-session status.
-   Quick actions for creating or completing items.
-   Configurable widget sizes and information density.

Widget updates, interactions, persistence, and behavior after process death must be tested on actual launchers and devices. Widget functionality should remain useful even when the main app is not open. Widget styling rules are in Section 4.8.

### 2.8 AI Assistant

An optional intelligence layer that can connect information across Routina's modules.

Potential capabilities:

-   Summarize notifications and daily activity.
-   Help identify priorities.
-   Answer questions about locally available Routina data.
-   Suggest ways to organize tasks and schedules.

AI features should be modular and provider-independent where practical. Core reminders, alarms, widgets, and planning must never depend on an AI service or internet connection.

**Privacy rule (v2):** Prefer on-device processing where feasible. Any cloud processing of notification or personal data is **off by default**, requires explicit opt-in per feature, and shows the user what will be sent. Evaluate on-device options in Phase 7 rather than assuming a provider now.

------------------------------------------------------------------------

## 3. Proposed Technology Stack

The project will be developed as a **native Android application**.

| Area | Proposed technology | Purpose |
|------|--------------------|---------|
| Language | Kotlin | Primary application language |
| UI | Jetpack Compose | Native declarative Android UI |
| Design system | Material 3 as a base, with a **custom glass + accent theme layer** | Accessible components, tonal color generation, theming |
| Backdrop blur | Haze (Compose backdrop-blur library), evaluated in Phase 1 | Glass surfaces where real blur is needed |
| Accent / color | Material color utilities (tonal palette from a seed color) and Material You dynamic color as an option | User-changeable accent |
| IDE | Android Studio | Development, profiling, emulator and debugging |
| Build system | Gradle with Kotlin DSL and a version catalog | Build configuration and dependency management |
| Architecture | MVVM + Repository; **single module with strict package boundaries first**, extract feature modules when a boundary proves its value | Separation of UI, domain, and data responsibilities without early build-time cost |
| Local database | Room over SQLite | Persistent offline application data |
| Preferences | DataStore | App settings (including accent and transparency settings) |
| Async work | Kotlin Coroutines and Flow | Background operations and reactive data streams |
| Dependency injection | Hilt | Dependency management |
| Navigation | Navigation Compose (type-safe routes) | Screen navigation, predictive-back compatible |
| Reminder scheduling | AlarmManager | Time-based alarm and reminder scheduling |
| Deferred background work | WorkManager | Deferrable, guaranteed background tasks |
| Notification capture | NotificationListenerService | Access to notifications with explicit user authorization |
| Notifications | Native Android Notification APIs | Channels, actions, sounds, and vibration |
| Widgets | Jetpack Glance / Android App Widgets | Native home-screen widgets |
| Secure key storage | Android Keystore | Protect encryption keys and secrets where required |
| Testing | JUnit, AndroidX Test, Compose UI Test | Unit, integration, and UI testing |
| Performance | Android Studio Profiler, Macrobenchmark, Baseline Profiles | Startup, rendering, memory, and performance measurement |

**Version policy (v2):** `targetSdk 36` (required by Google Play for new apps and updates since 31 August 2026), `compileSdk` at the current stable level, proposed `minSdk 31`. Pin Compose BOM, AGP, Kotlin, and Hilt through the version catalog and verify their mutual compatibility when the project is created, since Compose releases can raise the required compileSdk and AGP.

**targetSdk 36 behaviors to build for from day one:**

-   Edge-to-edge rendering is enforced; every screen must handle system-bar insets (this suits the full-bleed gradient backdrop).
-   Predictive back is on by default; use the supported back APIs, not legacy back callbacks.
-   On large screens, orientation and resizability restrictions are not honored, so layouts must be adaptive even if phone is the primary target.

### Architecture guidelines

-   Keep UI, domain logic, and data access separate.
-   Organize the codebase into feature packages now and feature modules where this provides meaningful isolation.
-   Keep scheduling and notification logic out of UI composables.
-   Use repositories as the boundary between data sources and the rest of the application.
-   Persist important state so it can be reconstructed after process death or device restart.
-   Avoid unnecessary services, dependencies, abstractions, and background work.
-   Keep AI and network-dependent capabilities optional and isolated from core functionality.
-   Provide data **export/import (backup)** for tasks, habits, and settings, since offline-first means the device is the only copy.

### Important Android implementation notes

**AlarmManager:** Use for time-sensitive reminders and alarms where exact delivery is genuinely required. Handle exact-alarm access and notification permissions correctly for supported Android versions (see Section 2.3).

**WorkManager:** Use for deferrable background work such as maintenance, cleanup, or non-time-critical processing. Do not use periodic WorkManager jobs as a substitute for precise clock-time alarms.

**BroadcastReceiver:** Use appropriate receivers to handle scheduled alarms and required system events. Reconstruct scheduled alarms from persistent data after reboot.

**NotificationListenerService:** Use for notification capture after the user explicitly enables notification access. Explain why access is needed and provide controls for exclusions and retention.

**Widgets:** Use native Android widget APIs. Treat widget state, updates, interactions, and process-independent behavior as part of the core architecture.

**Foreground services:** Use only when a feature meets Android's foreground-service requirements and genuinely needs ongoing user-visible work. Do not use them as a general workaround for background restrictions.

Android versions and device manufacturers impose different background execution, battery, permission, and exact-alarm restrictions. The implementation must account for these constraints rather than promising that an app can bypass them.

------------------------------------------------------------------------

## 4. UI, Design, and Experience Direction

The design samples are provided in the folder Design. Follow those by heart.
**Status (v2):** Design direction established from two reference mockups: a habit-tracker flow (Home, Activity, Create Habit) and a focus-timer screen. They are used as *inspiration for philosophy*, not to be copied pixel-for-pixel. Final screen structure and navigation remain subject to approval before implementation. The black "?" markers on the second mockup were treated as annotations and ignored. The focus mockup is iOS-styled; adapt it to Android conventions (edge-to-edge, system back, no Dynamic Island assumptions).

### 4.1 Design philosophy

Routina should feel **calm, soft, and light**: a daily tool that reduces pressure rather than adding it.

1.  **Glass over color.** Content sits on translucent, softly frosted surfaces floating above a luminous gradient backdrop. Depth comes from translucency, blur, and soft light, not from heavy shadows or hard dividers.
2.  **One hue, many tones.** The interface is built from a *single accent hue* expanded into a tonal ramp (the focus mockup is almost entirely peach tints). Color means "this is Routina's accent", not a rainbow of competing signals.
3.  **The user owns the accent.** The accent color is user-selectable (mirroring the swatch picker in the Create Habit screen) and recolors the entire app, widgets included, in light and dark modes.
4.  **Quiet hierarchy.** Generous whitespace, small confident type, large rounded shapes, and one primary action per screen. The focal element (progress ring, dial, current task) is large; everything else steps back.
5.  **Progress is shown as shape.** Circular rings, a clock dial, and bar charts with target markers communicate state at a glance, before any numbers are read.
6.  **Contrast through a counterweight.** A dark, solid pill (the focus-screen dock) provides a deliberate anchor against an otherwise pale surface; use dark neutral accents sparingly for primary controls and navigation.
7.  **Function before effect.** If a visual effect threatens reliability, legibility, or frame rate, the effect loses (see Sections 4.4 and 4.5).

### 4.2 Visual language (derived from the references)

| Element | Direction |
|---------|-----------|
| Backdrop | Full-bleed soft gradient made of two or three blurred color fields (e.g. cool blue to peach to warm orange in the habit screens; near-white blush in the focus screen). Derived from the accent plus a complementary cool field. Static or very slowly shifting; never busy. |
| Surfaces | Frosted white-ish cards, large corner radius (about 20--28dp), hairline light border, very soft accent-tinted shadow. Some cards carry a faint accent tint (blue, peach) to group content. |
| Shape | Pills and circles for controls and chips; rounded rectangles for cards and sheets. No sharp corners. |
| Navigation | Floating rounded pill bar with a circular accent action button (add) beside it, rather than a full-width docked bar. |
| Progress | Thin circular rings with percentage labels; a clock-face dial with tick marks, an elapsed-time wedge, and a hand for focus sessions; tonal bar charts with target cap-lines. |
| Controls | Circular tonal buttons (mute, pause, stop), pill chips (day-of-week, repeat frequency, -5 / +5), a color-swatch picker, and a simple accent toggle. |
| Typography | A rounded geometric sans for UI (open-licensed font); **tabular, light-weight numerals** for timers and statistics so digits do not jitter. Small body sizes, clear size steps. |
| Iconography | Thin outline icons, consistent stroke, tinted by accent or neutral. |
| Motion | Soft, short spring motions; ring and dial progress animate smoothly; no blur-radius animation; respect system "remove animations". |
| Mode | The mockups are light only. Dark mode is part of the system from the start (Section 4.6). |

### 4.3 Glass system specification

Each glass surface is composed of layers, back to front:

1.  **Backdrop:** the gradient field (or the scrolling content behind a floating surface).
2.  **Blur (optional by tier):** roughly 16--24dp background blur.
3.  **Tint fill:** semi-transparent white in light mode (about 55--70% opacity), a low-opacity white or accent-tinted dark in dark mode.
4.  **Edge:** 1dp hairline stroke, lighter at the top edge for a subtle specular feel.
5.  **Shadow:** very soft, large radius, tinted with the accent at low opacity.

Surface roles (tokens): `GlassCard`, `GlassSheet`, `GlassBar` (floating nav and docks), `GlassChip`, `TonalButton`, `SolidDark` (dock pill). All screens use these roles; no screen builds its own translucency.

### 4.4 Rendering tiers and performance budget

Real backdrop blur is expensive. The references' glass cards mostly sit over a **static gradient**, where there is nothing detailed to blur, so a translucent tinted fill looks nearly identical at a fraction of the cost. Real blur earns its cost only where *changing content* passes beneath a surface (scrolling lists under the floating nav, bottom sheets, dialogs).

| Tier | Rendering | Used when |
|------|-----------|-----------|
| **A: Glass** | Real backdrop blur on a small number of large surfaces (floating nav, sheets); translucent fills elsewhere | Android 12+ devices that are not low-RAM, power saver off |
| **B: Frosted-fake** | Translucent tinted fill, hairline border, soft shadow; no blur | Low-RAM or lower-end devices, battery saver, or if profiling shows jank |
| **C: Solid** | Opaque tonal surfaces following the same layout and accent | "Reduce transparency" setting, accessibility needs, or extremely constrained devices |

Rules:

-   Cap blurred layers per screen (target: at most two or three) and never blur individual list items.
-   Never animate blur radius.
-   The tier is chosen automatically by capability and can be overridden in Settings.
-   Every glass screen is profiled with Macrobenchmark on at least one mid-range physical device before it is accepted. A screen that cannot hold its frame budget in Tier A is demoted, not shipped janky.

### 4.5 Accessibility and legibility

-   Text on glass must meet at least 4.5:1 contrast against the **worst-case** backdrop, not the average one. Verify with the lightest and darkest accent choices.
-   Provide a **Reduce transparency** setting (Tier C) and honor the system animation-removal setting.
-   Never encode meaning in accent color alone (use icons, labels, and shape).
-   Touch targets at least 48dp even where the visual element is smaller.

### 4.6 Accent color system

-   The user picks an accent from a curated swatch set (as in the Create Habit screen) or a custom color picker. A "Material You / wallpaper" option may be offered as one choice.
-   From the seed color, generate a **tonal palette** (using perceptual color tooling such as HCT) and map it to semantic tokens: `accent`, `onAccent`, `accentContainer` (low-opacity tint for tiles and chips), `ringTrack`, `glassTint`, `glassStroke`, `glowShadow`, plus the backdrop gradient stops.
-   Light and dark variants are generated from the same seed. Dark mode uses deep, slightly accent-tinted neutrals with the accent as a restrained glow.
-   **Guardrails:** accents that fail contrast are automatically adjusted in tone (not hue) for text and icons; the pale-yellow and very-light swatches get darker on-accent colors.
-   The accent is stored in DataStore and exposed as a single theme source. Changing it recolors the whole app immediately and **pushes an update to all widgets** (Section 4.8).
-   **Per-item colors are separate from the app accent.** A habit or category may have its own color (as in the mockup's swatches); these are data, stored with the item, and harmonized with the accent when rendered.

### 4.7 Component inventory (from the references)

Build these as reusable components before building screens:

| Component | Notes |
|-----------|-------|
| `GlassCard`, `GlassSheet`, `GlassBar` | Tier-aware surfaces (Section 4.3--4.4) |
| `FloatingPillNav` + `AccentFab` | Floating navigation with circular add button |
| `ProgressRing` | Animated, accent- or item-colored; reused by widgets |
| `WeekdayChipRow` | Single-select date strip and multi-select repeat days |
| `SegmentedChips` | Daily / Weekly / Monthly style choices |
| `SwatchPicker` | Accent and per-item color selection |
| `TonalCircleButton` | Mute, pause, stop style controls |
| `DialTimer` | Canvas-drawn clock face, tick marks, elapsed wedge, hand; tabular time readout; -5/+5 chips |
| `StatBarChart` | Tonal bars with target cap-lines and a summary insight card |
| `AccentToggle`, `AccentTextField` | Form controls on glass |

### 4.8 Widgets and glass

Home-screen widgets are rendered outside the app's Compose pipeline and **cannot do real backdrop blur**. Widget rules:

-   Use a translucent rounded rectangle with a subtle accent-tinted gradient and hairline border to *suggest* glass; fall back to opaque tonal fills where the launcher or Android version renders alpha poorly.
-   Widgets follow the app accent. On accent change, update widget state and refresh all widget instances.
-   Reuse the ring and chip visuals as simple shapes; avoid heavy bitmap work in the widget update path.
-   Widgets remain legible over any wallpaper; verify on real launchers.

### 4.9 Navigation and screens (proposal, pending approval)

The reference habit app has three tabs (Home, Activity, Settings) plus an add button, but Routina has more modules. Proposed starting point:

| Destination | Contents |
|-------------|----------|
| **Today** | Greeting, date strip, today's habits/tasks/reminders, Daily Brief card |
| **Inbox** | Notification history, grouping, filters (Phase 3) |
| **Focus** | Dial timer, session setup, history |
| **Activity** | Weekly averages, streaks, focus stats |
| **Add (FAB)** | Create habit / task / reminder / start focus |
| Settings | Opened from the header; accent, transparency tier, permissions, data |

This is a proposal only. Keep navigation implementation flexible until it is approved.

### Experience quality requirements

Smoothness, responsiveness, and performance are mandatory product requirements.

-   Navigation and common actions should feel immediate.
-   Scrolling and animations should remain smooth.
-   Avoid dropped frames, visible stutters, frozen interactions, and unnecessary loading states.
-   Keep expensive operations off the main thread.
-   Use efficient Compose state management and avoid unnecessary recomposition.
-   Load large datasets and notification histories efficiently.
-   Keep memory usage and battery consumption under control.
-   Test performance on physical Android devices, not only emulators.
-   Prefer simple, efficient animations over effects that compromise responsiveness.

A visually polished interface is not sufficient if the application feels slow or unreliable.

------------------------------------------------------------------------

## 5. Development Phases

Development should proceed in small, verifiable phases. Each phase should have explicit acceptance criteria and be tested before dependent work begins.

### Phase 0 --- Product Discovery and Planning

**Goal:** Establish the product foundation before implementation.

Work:

-   Maintain this document as the product definition.
-   Collect and categorize new feature ideas.
-   Identify MVP requirements and future possibilities (proposal in Section 8).
-   Define core user flows and module boundaries.
-   Record Android platform constraints and permission requirements.
-   Approve the design direction in Section 4 and the proposed navigation.

**Exit criteria:** Product direction, initial scope, technical direction, design direction, and development priorities are documented. No assumption is made that the current feature inventory is final.

### Phase 1 --- Native Project Foundation and Theme Engine

**Goal:** Establish a stable, maintainable Android project with the design foundation in place.

Work:

-   Create the native Kotlin Android project (`targetSdk 36`, proposed `minSdk 31`).
-   Configure Jetpack Compose, Gradle version catalog, Hilt, Room, and DataStore.
-   Establish package structure and architecture conventions.
-   Set up navigation (predictive-back and edge-to-edge correct) and a temporary screen scaffold.
-   **Build the theme engine:** accent seed to tonal palette to tokens, light/dark, DataStore-backed, with a settings preview.
-   **Build the glass primitives and the three rendering tiers**, including auto-detection and the Reduce transparency override.
-   Prototype Haze (or the chosen blur approach) and measure frame cost on a physical device.
-   Configure logging, error handling, and testing.
-   Check Android developer verification status for sideloaded builds (see Phase 8).
-   Verify installation and execution on a physical Android device.

**Exit criteria:** The app builds reliably, launches correctly, changes accent live across a demo screen in all three tiers, holds frame budget on a physical device, and has a foundation suitable for incremental feature development.

### Phase 2 --- Notification and Alarm Reliability

**Goal:** Prove that Routina's most important system-level capabilities work.

Work:

-   Implement notification permission and notification channels.
-   Implement reminder persistence in Room.
-   Implement AlarmManager scheduling and cancellation, with the alarm vs reminder distinction and the chosen exact-alarm permission (Section 2.3).
-   Handle one-time reminders and basic recurrence.
-   Implement alarm delivery through the appropriate receiver.
-   Implement notification actions, sound, and vibration.
-   Handle reboot recovery and rescheduling.
-   Handle permission denial, revocation, and relevant Android-version differences.
-   Build the onboarding reliability check for battery optimization and manufacturer restrictions.
-   **Widget spike:** one minimal "next reminders" widget reading from Room, to validate the widget data model, update path, and accent propagation early.

Testing:

-   App open, backgrounded, and process terminated.
-   Screen locked and device idle.
-   Device rebooted.
-   Permissions granted, denied, and revoked.
-   Different reminder times and recurrence patterns.
-   Multiple physical-device and Android-version combinations where available, recorded per manufacturer.

**Exit criteria:** Core reminders and alarms behave reliably under documented test conditions. Known Android and manufacturer limitations are recorded. The widget spike updates correctly after process death. This phase must not be skipped.

### Phase 3 --- Data Foundation and Notification Intelligence

**Goal:** Build the persistent information layer.

Work:

-   Finalize core database entities and migrations.
-   Implement NotificationListenerService.
-   Store and organize accessible notification data under the sensitive-data rules (Section 2.2).
-   Add grouping, filtering, and history.
-   Add retention and exclusion settings with safe defaults.
-   Decide and record the at-rest encryption approach.
-   Build the data interfaces needed by Daily Brief.
-   Implement backup/export for non-notification data.

**Exit criteria:** Notification data can be captured, persisted, queried, and displayed reliably within Android's access limitations, with safe defaults and no sensitive data included in backups.

### Phase 4 --- Widgets and Daily Brief

**Goal:** Make Routina useful without requiring the user to open it constantly.

Work:

-   Build the first essential home-screen widgets in the glass-suggestive style (Section 4.8).
-   Implement widget configuration and interactions.
-   Ensure widget state remains consistent with the database and the current accent.
-   Build the Daily Brief using notification and Routina data.
-   Add a configurable briefing period and summary categories.
-   Add links from brief items to their original information.

**Exit criteria:** Widgets remain useful across app process death and normal device lifecycle events. Daily Brief presents accurate, traceable information.

### Phase 5 --- Planner, Reminders, and Smart Snooze

**Goal:** Build the daily organization experience.

Work:

-   Expand reminder recurrence and scheduling.
-   Add tasks, notes, events, and habits (habit creation, ring progress, weekday chips, per-habit colors).
-   Add configurable snooze behavior.
-   Implement math, puzzle, and other challenge types.
-   Add agenda and progress (Activity) views.
-   Integrate relevant information into widgets and Daily Brief.

**Exit criteria:** Users can manage recurring activities and complete reminder challenges without compromising the reliability of alarm delivery.

### Phase 6 --- Focus Mode

**Goal:** Add structured focus sessions and distraction awareness.

Work:

-   Implement focus timers and session state, with the dial timer UI.
-   Record completed, interrupted, and abandoned sessions.
-   Add exit warnings and confirmation friction.
-   Evaluate optional app-usage detection using usage access only.
-   Add history, statistics, and progress summaries.
-   Ensure sessions recover sensibly after process death or device restart.

**Exit criteria:** Focus sessions are accurately recorded and the feature behaves honestly within Android's restrictions.

### Phase 7 --- AI Assistant and Advanced Intelligence

**Goal:** Connect Routina's information into useful assistance.

Work:

-   Evaluate on-device and optional cloud AI approaches.
-   Add notification and Daily Brief summarization.
-   Add prioritization and natural-language queries where useful.
-   Keep AI provider integrations replaceable.
-   Add clear controls and opt-in consent for what data may be processed.
-   Ensure core app functionality remains independent of AI availability.

**Exit criteria:** AI capabilities provide useful results, have clear failure handling, respect the privacy rule in Section 2.8, and do not compromise core offline functionality.

### Phase 8 --- Polish, Optimization, and Release Preparation

**Goal:** Prepare Routina for sustained personal use and eventual public release.

Work:

-   Complete UI polish against the approved design.
-   Review accessibility (contrast on glass, reduce transparency, touch targets), screen sizes, and light/dark themes.
-   Profile startup time, memory, battery usage, and rendering in all three rendering tiers.
-   Fix performance issues, jank, and crashes.
-   Test database migrations and lifecycle edge cases.
-   Review permission disclosures, privacy practices, and data handling (notification access, exact alarms, full-screen intent need prominent disclosure and Data safety form accuracy).
-   Re-review current Google Play policies and target API requirements at release time.
-   **Android developer verification:** register as a verified developer (or use the hobbyist/limited-distribution path) before the requirement reaches your region; it began enforcement in four countries on 30 September 2026 and is planned to expand globally in 2027, including for sideloaded installs on certified devices.
-   **Name and trademark check:** confirm "Routina" is available and not confusingly similar to existing Play Store apps (not yet checked).
-   Prepare release builds, store assets, documentation, and testing tracks.

**Exit criteria:** Routina meets its defined reliability, usability, performance, privacy, and release-readiness requirements.

------------------------------------------------------------------------

## 6. Non-Negotiable Engineering Priorities

The following priorities apply throughout development:

1.  **Notifications and alarms must work.** Treat scheduling, delivery, permissions, reboot recovery, and edge cases as core engineering work.
2.  **Widgets are essential.** Plan their data and interaction model early (see the Phase 2 widget spike); do not leave them until the end.
3.  **Performance is a requirement.** Smoothness, responsiveness, and no noticeable lag must be considered in every feature, *including every glass effect*.
4.  **Persist important state.** Do not rely on an Activity, service, or process remaining alive.
5.  **Test on real hardware.** Emulators are useful but cannot represent every manufacturer's background restrictions, launcher behavior, or blur performance.
6.  **Build incrementally.** Complete and test a feature before layering more functionality on top.
7.  **Keep the product extensible.** New ideas should fit into a clear module or be evaluated deliberately.
8.  **Do not over-engineer.** Use native APIs and established libraries, but avoid complexity without a concrete need.
9.  **Keep core functionality offline.** AI and online integrations must not become dependencies for reminders, alarms, widgets, or local planning.
10. **Document limitations.** Never claim reliability or platform capabilities that have not been tested.
11. **Appearance never overrides function.** Glass, blur, and accent theming degrade gracefully (Tier A to B to C) before reliability, legibility, or frame rate is compromised.
12. **Treat user data as sensitive by default.** Especially notification content; collect less, retain less, and never transmit without consent.

------------------------------------------------------------------------

## 7. Scope Management and Future Ideas

Routina is an evolving personal project. New ideas will be added throughout development.

When a new idea is proposed:

1.  Record it in the feature backlog.
2.  Identify which module it belongs to.
3.  Assess feasibility and Android platform restrictions.
4.  Identify dependencies and permission requirements.
5.  Decide whether it belongs in the current phase or a future release.
6.  Update the PRD, architecture, and roadmap when the decision affects them.

A new idea should not automatically interrupt the current implementation phase. Preserve a clear distinction between the committed phase scope and the future backlog.

------------------------------------------------------------------------

## 8. Current Decisions and Open Items

### Decisions made

-   Routina is an Android-first, native application.
-   Kotlin and Jetpack Compose are the foundation.
-   The application is initially for personal use but should be engineered with eventual public release in mind.
-   The product extends beyond habit tracking into daily utilities, notification intelligence, focus, planning, and assistance.
-   Widgets are a core product capability.
-   Reliable notifications and alarms are critical.
-   Smoothness, responsiveness, and absence of noticeable lag are mandatory.
-   Core functionality should be offline-first.
-   The feature inventory and roadmap are expected to evolve as new ideas are added.
-   **(v2)** Design direction: glass surfaces over a gradient backdrop, a single-hue tonal system, and a user-changeable accent that also themes widgets.
-   **(v2)** Glass is delivered through three rendering tiers with a performance budget; widgets use glass-suggestive styling because real blur is not available to them.
-   **(v2)** `targetSdk 36` as required by Google Play.

### Proposals awaiting approval

| Item | Proposal |
|------|----------|
| Minimum Android version | `minSdk 31` (Android 12), giving real blur and dynamic color support; lower versions would force Tier B/C permanently |
| Navigation | Today / Inbox / Focus / Activity + add button, settings in header (Section 4.9) |
| Module structure | Single module with strict package boundaries; extract modules later |
| **MVP cut** | Phases 1--2 (foundation, theme engine, reliable reminders and alarms) + basic habits/tasks + one reminders widget + backup/export. Notification Intelligence, Daily Brief, Focus, and AI follow after the MVP is dependable. |

### Open items

-   Final screen designs for modules beyond the two reference mockups (Inbox, Daily Brief, challenges, settings).
-   Font choice and final accent swatch set.
-   Detailed database schema and module boundaries.
-   Daily Brief generation approach and AI provider strategy.
-   Widget layouts and supported interactions.
-   Focus Mode's exact distraction-prevention behavior.
-   Notification store encryption decision.
-   Exact-alarm permission choice and justification.
-   Release scope, app name availability, and Google Play publication requirements.

------------------------------------------------------------------------

## 9. Guiding Principle

**Build Routina as a reliable native Android utility first, then make it intelligent, extensible, and beautifully designed.**

Do not sacrifice alarm reliability, widget usefulness, responsiveness, or maintainability to add features quickly. A smaller set of dependable capabilities is more valuable than a large collection of features that work inconsistently. The glass aesthetic is a layer on top of that foundation: it should look effortless precisely because it never costs the user a missed alarm or a dropped frame.

This document is the starting point for product planning and implementation. It should be updated as decisions are made and new requirements are introduced.
