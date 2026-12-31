# Orbit

A privacy-first, glassmorphic Android personal companion combining smart alarms, focus timers with Android 16 Live Updates, workout tracking, a 24-hour notification inbox, and an AI-powered Daily Brief—with **no sign-in required**.

---

## Features

### Today & Smart Scheduling
- **Habits & Tasks:** Daily progress rings for habits, swipe-right-to-complete tasks with haptic feedback and **Undo** snackbar, swipe-left-to-delete, and a weekly/monthly calendar view.
- **Multi-Time Reminders:** Set reminders like *"Take medicine at 9 AM & 9 PM daily"* in one save using `+ Add Time` chips or quick `2x Daily` / `3x Daily` presets.
- **Quick-Snooze & Edit:** Tap `+5m`, `+10m`, `+30m`, or `+1h` directly on any reminder/alarm card on **Today**—even after dismissing its notification—or tap the card to edit its label, notes, date, time, and repeat rule.
- **Smart Alarms:** Continuous-ringing foreground alarm service with custom cropped audio tunes and Math/Memory snooze challenges.
- **AI Natural-Language Quick Add:** Type *"Medicine 9am & 9pm daily"* in the **AI Fill** bar to auto-populate the form (works via Groq AI when enabled, with an offline regex fallback).

### Daily Brief & Scheduled Digests
- **One-Stop Overview:** Live weather with a mini `Now / +3h / +6h / +9h` forecast & rain chance, 3-tile Bento status strip (`Habits`, `Unread`, `Focus • Run`), swipeable stacked news deck (with topic & country selection), **Day Shape** timeline, **Top 3 for Today**, **Yesterday in One Line**, overnight **Screen-Off Gap Estimate**, and a quiet **Phone Health Line**.
- **Non-Overlapping Scheduled Notifications:**
  - **8:00 AM (`Overnight • 10 PM – 8 AM`)** and **10:00 PM (`Daytime • 8 AM – 10 PM`)** stylized `InboxStyle` notifications tinted with your Orbit accent color.
  - Actions: **Open Brief** (deep-links to the dedicated **Scheduled Digest** sheet) and **Mark All Seen** (marks window notifications read without deleting them from Inbox).
- **Catch Me Up & Ranking Feedback:** 1-tap unread summary, interactive app chips, **Highlighted & Why** reasons with 👍/👎 adaptive feedback, and a **Noise Report** with 1-tap app muting.

### 24-Hour Notification Inbox
- Captures notifications locally via `NotificationListenerService` (including active status-bar notifications on connect, deduplicated).
- Automatically excludes Orbit itself and sensitive banking/OTP apps by default.
- Pins **Important / prioritized** apps at the top, followed by all others sorted by newest, and auto-prunes anything older than **24 hours**.

### Focus Mode & Android 16 Live Updates
- **Distraction-Free Timer:** Hides bottom navigation, tags, and logs while running so you stay locked in; checks `PowerManager.isInteractive` so locking your screen does **not** trigger the away/early-termination warning.
- **Android 16 Live Updates:** Promoted ongoing status-bar chip and expanded `Notification.ProgressStyle` card with distinct completed/remaining accent segments, a ringed-planet tracker icon, countdown chronometer, and **Pause / Resume / Stop** actions (with standard ongoing fallback on Android 12–15).
- **Ambient Mode:** Full-screen dark OLED countdown overlay with subtle breathing ring that keeps the screen awake while running.
- **Tag Breakdown, Notes & Linked Goals:** Circular donut chart breakdown by tag with session drill-down, tap-to-edit notes on past sessions, **Focus-Return Brief** summarizing notifications received while focusing, and auto-completion of linked tasks.

### Workouts & Activity
- **Workouts Tab:** Log Walking, Jogging, Running, Cycling, Gym, Yoga, Sports, or Other with duration, distance, calories, notes, and multi-photo attachments (stored locally with a Photo Gallery & lightbox).
- **Live Workout Tracker:** Start a live stopwatch with an Android 16 Live Update notification, Pause/Resume/Finish controls, and a floating mini-bar when switching tabs.
- **Streaks & Activity Tab:** Current/longest streak tracking with 8:30 PM at-risk reminders, a **12-week Activity Heatmap** (Focus + Workouts), **Week / Month / All Time** stats, and an on-demand **Weekly AI Review**.

### Personalization & Widgets
- **Adaptive Glass & Wallpaper Sync:** Frosted glass via Haze, **Custom Accent Hue** slider, **Sync Wallpaper Color** (`WallpaperManager.getWallpaperColors`), **Glass Wallpaper** blurred backdrop picker, and **Pure Black OLED Dark** mode.
- **Home Screen Widgets:** Glance widgets for **Daily Brief** (with workout streak pill, refresh button, and deep link) and **Upcoming Reminders**.
- **Optional Cloud AI (BYO Key):** Local rule-based summaries by default; optionally add your own **Groq API key** (encrypted with Android Keystore; OTPs stripped before sending).

---

## Tech Stack
- **Language / UI:** Kotlin, Jetpack Compose, Material 3, Haze (glassmorphism)
- **Architecture:** Single-module MVVM + Repositories, Hilt DI, Navigation Compose (type-safe routes)
- **Persistence:** Room (SQLite with explicit migrations), DataStore Preferences
- **Android Platform:** AlarmManager, NotificationListenerService, Android 16 Promoted Live Updates (`ProgressStyle`), Glance App Widgets, Open-Meteo API, Google News RSS
- **SDK:** `minSdk = 31` (Android 12) · `compileSdk = 36` · `targetSdk = 36` (Android 16)

---

## Build & Run

1. Open the project in **Android Studio** (or build via Gradle with JDK 17):
   ```powershell
   .\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
   ```
2. Install onto a connected device (preserving existing app data):
   ```powershell
   adb install -r app\build\outputs\apk\debug\app-debug.apk
   ```
3. On first launch, grant optional permissions via **Today → Reliability Check** (Notifications, Exact Alarms, Full-Screen Alarms, Unrestricted Battery, and Live Updates on Android 16+) and enable **Notification Access** in **Inbox** for notification history & Daily Brief.

---

## Roadmap
- Live GPS route tracking & saved workout maps powered by **OpenStreetMap (`osmdroid`)** — no sign-in or API key required
- Weight & height selectors with automatic MET-based calorie estimation
- Additional Daily Brief refinements tracked in [FutureUpdates.md](FutureUpdates.md)
