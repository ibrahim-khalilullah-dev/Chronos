<div align="center">

# ⚡ Chronos: Smart Dynamic Routine & Device Automation Engine

**Circadian Anchors • Auto-Balancing Fluid Twins • Hardware DND & Lock-Screen TTS • Samsung One UI 8.5 Ergonomics**

<div align="center">
  <br/>
  <a href="https://raw.githubusercontent.com/ibrahim-khalilullah-dev/Chronos/main/chronos.apk" download="chronos.apk">
    <img src="https://img.shields.io/badge/Download_APK-10B981?style=for-the-badge&logo=android&logoColor=white" height="54" alt="Download Chronos v2.6 APK" style="border-radius: 20px; box-shadow: 0 4px 14px rgba(16, 185, 129, 0.4);" />
  </a>
  <p><sub>v2.6 (<code>versionCode = 16</code>) • Android 7.0 to 16 • 100% Offline</sub></p>
  <br/>
</div>

*Engineered specifically for low-overhead, zero-polling execution on memory-constrained devices (Samsung Galaxy A24 / MediaTek Helio G99, 4GB RAM) with complete immunity against aggressive OEM battery killer heuristics.*

</div>

---

## 🛡️ 3-Step Safe Install Guide (Upgrades Over v1.9 – v2.5 In-Place)

Chronos is a 100% offline, self-signed APK distributed outside the Google Play Store. Because it is signed directly by its developer, Android may show a standard Play Protect notice (`"Play Protect hasn't seen an app from this developer before"`). **Upgrading from `v1.9`, `v2.1`, `v2.2`, `v2.3`, `v2.4`, or `v2.5` installs directly in-place** without uninstalling or losing local routines.

1. **Tap Download / `"Download anyway"`:** Download [`chronos.apk`](https://raw.githubusercontent.com/ibrahim-khalilullah-dev/Chronos/main/chronos.apk).
2. **Allow `"Install unknown apps"`:** If Android prompts for permission, enable **Allow from this source** for Chrome or your Files app.
3. **Tap `Install anyway` on Play Protect:** When Play Protect shows `"Play Protect hasn't seen an app from this developer before"`, tap **`Install anyway`** directly above the blue `Got it` button (**do NOT tap `Got it`**, as `Got it` cancels the installation).

### Optional SHA-256 Integrity Verification
```bash
sha256sum chronos.apk
```
Verify that the printed digest matches the `v2.6` SHA-256 checksum below before installing:
```text
93da7b2ebc48571078cb65202b1db911b92d52174e72ee179c37a7deb926e324
```

---

## 📖 Executive Summary

**Chronos** is a high-precision, offline-first mathematical routine scheduler and hardware telemetry automation platform built natively in Kotlin and Jetpack Compose. Unlike conventional todo lists or calendar apps that permit unrealistic task overlapping and schedule drift, Chronos structures daily life around **biological circadian boundaries**, **zero-encroachment mathematical anchors**, **hydraulic communicating duration pools**, and **deep Android hardware integrations** (Do Not Disturb suppression, system alarm clock scheduling, audio-ducking Text-to-Speech announcements, and dynamic foreground services).

The user interface adheres strictly to **Samsung One UI 8.5 ergonomics**: a pure **AMOLED Obsidian Dark Palette (`#0B0E14`)**, 20dp smooth squircles, subtle hairline borders (`0x1AFFFFFF`), and a thumb-friendly 60/40 reach ratio designed for effortless one-handed operation.

---

## 🏛️ Core Architectural Invariants & Features

### 1. The 7 Immutable Anchors & Unified Anchor Category
Chronos anchors human circadian rhythms across 7 immovable daily boundaries unified under a single immutable **Anchor** category (`"anchor"` across theme pills, scheduler, notifications, backup migration, and Settings analytics). Dynamic tasks wrap around these slots and will **never** overwrite, compress, or push them:

| Slot | Anchor Name | Default Time | Duration | Hardware Automations & Circadian Function |
| :---: | :--- | :---: | :---: | :--- |
| **Slot 1** | **Sleep** | 11:00 PM | 360m (6h) | **Reverse Sleep Tracker:** Automatically calculated backwards from Slot 2 wake time (`0m–12h` quota; `0m` acts as a Sleep Point Alert). DND active (0m delay; customizable 0–25m). Voice: *"ঘুমানোর সময় হয়েছে।"* |
| **Slot 2** | **Fajr** | 05:00 AM | 35m | Circadian metabolic baseline & morning wakefulness anchor (supports `0m` Alert-Only mode). 8m DND delay timer. Voice: *"ফজরের সময় হয়েছে।"* |
| **Slot 3** | **Dhuhr** | 01:15 PM | 35m | Midday cognitive peak boundary (supports `0m` Alert-Only mode). 8m DND delay timer. Features **Friday Jumu'ah Dual Mode**. Voice: *"যোহরের সময় হয়েছে।"* |
| **Slot 4** | **Asr** | 04:30 PM | 25m | Afternoon restoration anchor defining the upper bound of Slot 5 (supports `0m` Alert-Only mode). 10m DND delay timer. Voice: *"আসরের সময় হয়েছে।"* |
| **Slot 5** | **Break** | 04:55 PM → 06:00 PM | 65m | **Strict Auto-Span Buffer:** Always spans Slot 4 End → Slot 6 Start (15m protected safety floor), with full Start/End Voice, hardware alerts/ringtones, 0–25m DND delay, and 7-day recurrence (`NONE` supported). |
| **Slot 6** | **Maghrib** | 06:00 PM | 30m | Evening cognitive decompression threshold (supports `0m` Alert-Only mode). 5m DND delay timer. Voice: *"মাগরিবের সময় হয়েছে।"* |
| **Slot 7** | **Isha** | 08:00 PM | 35m | Melatonin onset preparation and pre-sleep sanctuary (supports `0m` Alert-Only mode). 10m DND delay timer. Voice: *"এশার সময় হয়েছে।"* |

*Slots 1–4 and 6–7 support non-blocking `0m` Alert-Only mode, while Slot 5 always operates in strict Auto-Span mode between Slot 4 and Slot 6 with `0–25m` Auto DND Delay.*

---

### 2. Slot 3 Friday Jumu'ah Dual Mode 🕌
On Fridays, Slot 3 autonomously transforms into dedicated Jumu'ah mode without disrupting Saturday–Thursday configurations:
- **Autonomous Timing & Lockscreen Accuracy:** Custom start time (default `12:30 PM` / 750m), expanded duration (default `2h` = 120m), and accurate Friday duration & end-time rendering on lock-screen notifications (`Ends at 02:30 PM`).
- **Dedicated Voice Annunciation & Honored DND Delay:** Audio-ducked Bengali voice briefing (*"জুমার সময় হয়েছে।"*) while strictly honoring the user's configured DND delay (`0–25m`).
- **Dynamic Re-alignment:** Friday dynamic tasks automatically conform around the expanded Jumu'ah window with zero schedule collision.

---

### 3. Slot 5 Strict Auto-Span Buffer & Weekly Recurrence
Slot 5 functions strictly as an elastic mathematical shock absorber spanning Slot 4 End to Slot 6 Start:
- **Strict Auto-Span Mode:** Whenever Slot 4 or Slot 6 moves (or on legacy upgrade migration), Slot 5 automatically stretches or contracts between Slot 4 End and Slot 6 Start while maintaining its **15-minute protected safety floor**, nudging Slot 6 past `Slot 4 End + 15m` if needed.
- **Full Hardware Alert Persistence & Weekly Recurrence:** Persists custom ringtones, Start & End Voice toggles and messages, sound alert toggle, voice volume, haptic pulse, `0–25m` Auto DND Delay, and 7-day recurrence (`NONE` supported to disable across all days).

---

### 4. High Priority Anchor Wall Fence & Custom Flexibility 🛡️
- **High Priority Anchor Wall Fence (`isHighPriority = true`):** Confines critical tasks strictly inside the inter-anchor gap enclosing their requested start time. If space is insufficient, Chronos diverts them safely into the **Overflow Pool** rather than permitting jarring timetable jumps across anchor walls ("timetable leaping").
- **Birth/Original Time Auto-Return (`originalStartTimeMinute`):** Every dynamic and Fluid Twin task remembers its original birth start time across schedule displacements and non-time edits, automatically snapping back to its preferred slot as soon as blocking tasks are removed, paused, or deleted.
- **Custom Schedule Flexibility (0 to 30m):** User-configurable compression allowance enabling tasks to cleanly fit into tight circadian windows without overflowing.
- **Inter-Task Rest Buffer (0 to 30m):** Autonomous per-task rest buffer (default 0m; `0..5m` in 1m steps, `5..30m` in 5m steps) with zero global floor override.

---

### 5. Fluid Twin Tasks & Absorption Engine 💧
Link two distinct routine sessions under a shared total duration pool (2m up to 12h, supporting `<45m` short sprints):
- **Hydraulic Communicating Vessels:** Extending Session A proportionally contracts Session B in real time without manual re-calculation (`P = D1 + D2`). Both twins respect immovable anchor boundaries, per-part rest buffers, and optional per-session custom safety floors (`fluidSafetyFloorMinutes`, `0` = unconstrained down to `1m`).
- **Fluid Twin Absorption Engine:** When deleting a twin part, users are provided two safe paths:
  1. **Delete Both Parts:** Completely purges both linked sessions into the Trash Bin.
  2. **Absorb Duration:** Absorbs the allocated pool into the surviving partner, decoupling it from the fluid link and cleanly converting it into an unconstrained standard dynamic task with the full consolidated duration.
- **Shared Controls & Autonomous Voice:** Twin pairs share Category, Flexibility, Buffer Time, Task Alerts (with Ringtone Preview), Auto DND, and Recurrence while each session maintains independent voice toggles, speech messages, and volume sliders.

---

### 6. Single-Earliest `setAlarmClock()` Promotion & Task-Owned DND (`ACTION_APPLY_DND`) 🌙
- **Zero Broadcast Storm Hardware Wakeups:** Instead of registering dozens of simultaneous `setAlarmClock()` SystemUI triggers, `AutomationManager.rescheduleAllAlarms()` promotes **only the single earliest upcoming alarm** across Start, bounded Delayed DND (`dndDelayMinutes` strictly before `endMillis`), and DND-End to `AlarmManager.setAlarmClock()`, while registering all remaining alarms across `dayOffset in -1..6` via `setExactAndAllowWhileIdle()`.
- **Async Receiver Execution (`goAsync()`):** `RoutineAlarmReceiver` and `BootReceiver` offload alarm promotion and rescheduling onto coroutine workers under `goAsync()`, preventing main-thread broadcast stalls or ANRs on low-memory devices.
- **Task-Owned DND, Stale Trigger Rejection & Reconciliation:** Persists the active DND owner task ID synchronously (`commit()`), rejects stale `ACTION_APPLY_DND` triggers when `EXTRA_TASK_END_MILLIS` has already elapsed or the task is deleted/paused, reconciles stale DND locks across `dayOffset = -1..0`, restores previous interruption filter cleanly on task end, and skips teardown when a zero-delay follow-up DND task starts immediately at boundary.

---

### 7. Sticky Top-Right Obsidian Glass Capsule & Auto-Day Transition ⏱️
- **Pinned Top-Right Countdown Pill & Scroll Scrim:** Opposite the `"Chronos"` header title (and pinned inside a sleek frosted obsidian glass capsule above a subtle `48.dp` vertical fade scrim while scrolling), a compact countdown pill ticks down to the next scheduled task or anchor—wrapping smoothly past midnight to tomorrow's earliest slot late at night (`+1440 - currentMinute`).
- **Sticky 3-Button Confirmation Bar & Auto-Dismiss:** Whenever timeline drag or compaction edits are staged, the pinned glass capsule cleanly transforms into the 3-button confirmation bar (`History`, `Apply`, `Discard`) and automatically dismisses itself if edits return the schedule to baseline. During active dragging, it auto-hides so the top live time pill owns full horizontal width.
- **Zero-Click Midnight Day-Shift:** Foreground-resumed lifecycle clock automatically shifts the inspected day at 00:00 and resets `isPausedTodayOnly` flags cleanly.

---

### 8. Alarm-Stream TTS, Per-Task Voice Sliders & Instant Hardware Voice Stop 🔔
- **Silent Notification Channel (`chronos_automation_silent_channel`):** Foreground service notifications explicitly configure `setSound(null, null)` and `enableVibration(false)` so the OS notification channel never double-chimes alongside task audio, while displaying lock-screen timing (`VISIBILITY_PUBLIC`, e.g., `Ends at 10:45 AM`) and respecting device PIN/biometric locks.
- **Strict `USAGE_ALARM` / `STREAM_ALARM` TTS Speech Routing:** ALL live Voice Announcements (`RoutineAutomationService`) and in-app TTS previews (Voice Persona Studio, Single Tasks, Fluid Twins, and all 7 Anchors) explicitly bind `AudioAttributes.USAGE_ALARM` + `CONTENT_TYPE_SPEECH`, pass `AudioManager.STREAM_ALARM`, and request transient ducking audio focus (`AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`), remaining clearly audible even when Media volume is `0%` or muted.
- **Always-On Per-Task `0%–100%` Voice Volume Sliders:** Every voice-enabled routine—Dynamic Tasks, Fluid Twin Session 1 & Session 2, and all 7 Circadian Anchors (including Slot 3 Regular & Friday Jumu'ah mode)—exposes a dedicated `0%–100%` alarm-stream voice volume slider directly inside its editor modal (`test_voice_button_volume_slider`), scaled directly against Android's Alarm channel with clean upgrade migration from legacy settings.
- **Zero-Overhead Hardware-Button Voice Stop (`Power`, `Volume Up`, `Volume Down`):** Pressing Power (`ACTION_SCREEN_OFF` / `ACTION_SCREEN_ON` with 200ms guard) or Volume Up/Down (both in-app via Activity/Dialog `dispatchKeyEvent` and on lockscreen/screen-off via scoped `VOLUME_CHANGED_ACTION` receiver & `Settings.System` observer) immediately silences ONLY active Voice Announcement playback (and companion chime), preserving active automation state, Task-Owned DND, notifications, and future alarms—with listeners registered **strictly** while voice playback is active and zero idle overhead otherwise.
- **`USAGE_ALARM` Custom Ringtone & `MediaPlayer` Fallback:** User-selected phone ringtones play directly on `AudioAttributes.USAGE_ALARM` via `RingtoneManager`, falling back seamlessly to `MediaPlayer` if a vendor URI refuses direct Ringtone playback.
- **Lazy Self-Releasing TTS & 25s WakeLock Cap:** `RoutineAutomationService` initializes `TextToSpeech(applicationContext)` strictly when `isVoiceEnabled == true`, immediately executes `stop()` and `shutdown()` inside `UtteranceProgressListener.onDone` / `onError` or a 20-second safety timeout so Google TTS (~150MB RAM) unbinds immediately, caps WakeLocks at `25_000L` (25 seconds), and runs with `START_NOT_STICKY` lifecycle safety.
- **Zero-Leak 12-Persona Bilingual TTS & Studio Previews:** Choose from 12 offline BN/EN voice profiles in Settings (`Female (5)`, `Youth 10–15y (3)`, `Male & Studio (4)`), with custom BN/EN test text, `bn-BD`/`en-US` auto-detection, Google TTS (`com.google.android.tts`) fallback, and safe `applicationContext` previews in Task Studio and Settings.

---

### 9. 3-Mode Task Pause, Engine Overview & 0m Task Auto-Delete 🌴
Manage temporary routine suspensions, all-day inspection, and expiring reminders cleanly:
- **Engine Tab (`All Days` Default & Single Filter Bar):** Defaults to `"All Days"` (showing Friday Slot 3 badges when active) with one streamlined filter row (`All`, `Anchors`, `Dynamic`, `Reminders`, plus conditional `Twins` and `Paused` chips) and 2-line Samsung One UI 8.5 rows. Editing tasks from the Engine tab safely routes to the Timeline when staging pending schedule diffs.
- **Pause Modes (`Today Only` / `N Days` / `Indefinitely`):** Suspends any task without deleting birth schedules and opens 100% of its interval as an available gap.
- **0m Task Auto-Delete (`1–365` days):** 0m Fixed Reminders replace Flexibility/Buffer/Auto DND with a dedicated `TASK ALERTS` + `TASK AUTO DELETE` card row that automatically moves expired reminders to the Trash Bin on startup or foreground resume.

---

### 10. Deep-Sleep 7-Day Perpetual Alarm Engine 🛡️
- **Overnight & Non-Overflow Scheduling:** `AutomationManager.rescheduleAllAlarms()` reconciles stale DND state and evaluates each active task across `dayOffset in -1..6` (`endMillis > now` for yesterday/today so overnight tasks like `23:00 → 05:00` retain their morning `ACTION_END_TASK` across midnight rollover), registering its earliest upcoming non-overflow occurrence in `AlarmManager`.
- **Single-Earliest System Alarm + Exact Horizon:** Promotes the earliest upcoming occurrence to `setAlarmClock()` for Doze piercing while keeping all subsequent horizon alarms on `setExactAndAllowWhileIdle()`, preventing alarm broadcast storms on 4GB RAM Samsung One UI devices.
- **Universal Clock & Boot Resynchronization:** Resynchronizes alarms asynchronously via `goAsync()` immediately upon reboot (`BOOT_COMPLETED`), application update (`MY_PACKAGE_REPLACED`), time change (`ACTION_TIME_SET`), and timezone change (`ACTION_TIMEZONE_CHANGED`).

---

### 11. 60/120 FPS Fluid Engine & 4GB RAM Performance Architecture ⚡
- **Zero Unused Background SDKs & Lifecycle-Aware Ticker:** Unused networking/cloud libraries are pruned so zero stray `ContentProvider`s spin up on cold boot or alarm wakeup, the 15-second UI clock ticker runs strictly while foregrounded (`ON_START`/`ON_STOP`), `TextToSpeech` binds lazily only upon explicit preview taps using `applicationContext`, and `activeRingtone` self-releases via a bounded 10s timeout.
- **Minimal Recomposition & Single-Canvas Cycle Map:** Rating persistence runs on `Dispatchers.IO`, the 24-Hour Cycle Map renders in a single `Canvas` pass, non-active cards skip 15s tick recompositions, and sorted interval-merging in `SchedulerEngine.findAvailableGaps()` eliminates `1440`-element per-minute allocations.
- **Off-Main-Thread Mutations & 4-State Smart-Diff SHA-256 Backup Vault:** `RoutineViewModel` executes repository saves and serialized alarm rescheduling inside `scheduleMutex` on `Dispatchers.IO`, keeping local mutations synced strictly to the private mirror while comparing SHA-256 hashes against `Documents/Chronos/chronos_backup.json` (`IDENTICAL`, `NO_LOCAL_DATA_BACKUP_EXISTS`, `LOCAL_DATA_NO_BACKUP`, `DIFF_DETECTED`) with manual Backup/Restore controls and zero intrusive startup dialogs.

---

### 12. Human-Level Smart Solver, Fair-Share Water-Filling & Birth-Duration Auto-Return 🧠
- **Two-Tier Constraint Solver (`SchedulerEngine.scheduleDay`):**
  - **Pass 1 (Baseline Fit):** Places High Priority, Fluid Twin, and Normal dynamic tasks at full birth duration without premature flexing or overflow.
  - **Pass 2 (4-Strategy Elastic Rescue):** Resolves blocked tasks deterministically in `< 1–3ms` (`O(N log N)`):
    1. **Cross-Anchor Smart Task Migration:** Moves smaller non-priority tasks out of blocked windows into open space in other anchor windows at full duration (respecting Fluid Twin Same-Gap Partner Exclusion).
    2. **Micro-Deficit Neighbor Borrowing (`1–5m`):** Covers small deficits from 1–2 flexible donors inside the window without shrinking the incoming task.
    3. **Collective Fair-Share Elastic Compression:** Pools available flexibility inside the window using **Largest-Remainder Water-Filling** (exhausting non-priority Tier-1 flex before touching High Priority Tier-2 tasks).
    4. **Flex-to-Shrink & Relocate:** Self-shrinks flexible tasks or shrinks-and-relocates movable neighbors within their flex margins to unlock tight slots.
- **Birth-Duration Auto-Return (`originalDurationMinutes`) & Anti-Double-Flexing:** Canonical birth durations persist across JSON vault, Console CLI, Task Studio edits, and drag previews (`⚡ Auto-flexed to Xm today`), automatically snapping tasks back to full duration when blocking tasks move or pause.
- **Transparent Telemetry Badges & 1-Tap `Compact` / `Auto-Fit`:** Timeline cards surface live `⚡ 60m→45m` flex pills and `↪ 09:00 AM` relocation markers alongside non-destructive `Compact` and `Auto-Fit` impact diff previews.

---

### 13. Corner Stopwatch Net Free-Time Gap Telemetry ⏱️
- **Right-Aligned Obsidian Pill (`EARLIEST_START`):** Between consecutive cards with open breathing room, a sleek compact capsule (`#161E2E`, `1.dp` `#334155` border) with a crisp stopwatch icon displays exact open free time (e.g., `3m`, `1h 10m`).
- **Buffer-Excluded Precision Math:** Powered by `SchedulerEngine.computeNetFreeGapMinutes()`, reserved `interTaskBufferMinutes` on dynamic tasks are cleanly subtracted from raw chronological spacing and the pill automatically hides whenever `netGapMinutes <= 0`.
- **Real-Time Live Scrub Recalculation:** During horizontal scrubbing, adjacent corner gap pills recalculate live frame-by-frame (`3m` → `2m` → `1m` → hidden at `0m`) while the surrounding list order remains locked with zero layout jumping.

---

### 14. Interactive Launcher-Grade Drag Scheduling & Schedule Impact Diff 🎯
- **Outer-Container Gesture Architecture (`PointerEventPass.Initial`):** Long-press any dynamic task card (safe tap margin preserves the top-right Edit pencil and native scrolling) to enter dual-axis drag mode:
  - **Horizontal Scrubbing:** Speed-sensitive fine scrubbing gliders move the card minute-by-minute within computed free bounds (`computeHorizontalScrubBounds`), strictly locking horizontal motion if surrounding gap is `0m`.
  - **Two-Phase Silky-Smooth Vertical Settling:** Drag vertically across the timeline with an elevated floating overlay card, `withFrameNanos`-driven velocity-scaled edge auto-scroll, dimmed dashed **Source Shadow** (`alpha = 0.28`) at origin, animated full-card-height **Destination Drop Shadow** protected by `±8dp` anti-ping-pong hysteresis, neighbor card gliding via `Modifier.animateItem`, and a two-phase settling handoff that glides the floating overlay directly onto the card's settled bounds while smoothly tapering scale (`1.025x → 1.0x`) and shadow elevation.
- **High Priority Anchor Wall vs. Fluid Twin Cross-Anchor Exclusion:** Strictly non-twin High Priority tasks clamp at enclosing **Anchor Walls** (`Anchor Wall`), whereas Fluid Twin sessions can jump freely across anchors into unoccupied windows—enforcing **Same-Gap Partner Exclusion** (`"Twin parts must stay in separate anchor gaps"`) whenever an active twin partner already occupies the destination inter-anchor gap.
- **Non-Destructive Preview & Impact Diff Modal:** Staged drag or compaction changes show the pinned 3-button review bar (`[History]` diff modal listing exact task shifts & overflows, `[Check]` Apply & reschedule alarms, `[Close]` Discard cleanly).

---

### 15. Tag-Free Form-Order Positional Bulk Terminal Engine (v2.6) 💻
A developer-first, high-throughput monospace Obsidian terminal console with real-time debounced syntax parsing (250ms), active metrics diagnostic card, collapsible error accordion, and clickable inline context-aware ghost auto-prediction:
- **0m Reminder (Format A):** `[Priority] | [Category] | Title | Start Time | [Start Voice] | [Notification (Y/N)] | [Auto Delete Days (Y/N or 1..365)] | [Days]` (0m Notification defaults to `N` when omitted).
- **Timed Task (Format B):** `[Priority] | [Category] | Title | Start Time | Duration | [Start Voice] | [End Voice] | [Flexibility] | [Buffer] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]`
- **Fluid Split (`s`..`split`):** `[Priority] | Split | [Category] | Total Duration | S1 Title | S1 Start Time | S1 Duration | [S1 Safety] | [S1 Start Voice] | [S1 End Voice] | S2 Title | S2 Start Time | [S2 Safety] | [S2 Start Voice] | [S2 End Voice] | [Flexibility] | [Buffer] | [Notification (Y/N)] | [Auto DND (Y/N or mins)] | [Days]` (`1..12` = hours; `"p"` = Personal Goals only inside `Split`).
- **Anchor (`a`..`anchor`):** Form-specific positional layouts for Sleep (`Anchor | 1 | Title | Target Sleep | ...`), Break Auto-Span (`Anchor | 5 | Title | [Start Voice] | [End Voice] | [Notification (Y/N)] | [Auto DND] | [Days]`), standard pillars (`Anchor | Slot | Title | Start Time | Duration | ...`), and Friday Jumu'ah (`Anchor | 3 | Friday | Title | Start Time | Duration | ...`) with partial Slot 3 merge on Append and no `Days` required or exported on Slots `1, 2, 3, 4, 6, 7`.
- **Clean Formats, Field-Label Quick-Insert & Obsidian Anchor Menu:** Supports prefix shorthands (`a`..`anchor`, `s`..`split`, `f`/`fri`/`friday`), `Y`/`N` notifications, `D`/`NONE`/weekday lists, silent trailing modifiers (`Vol=`, `P1Vol=`, `P2Vol=`, `Pause=`, `Haptic=`, `Ringtone*=`, `Notif*=`) emitted only when customized, and 4 zero-dummy-data field-label quick-insert buttons (`0m Reminder`, `Timed Task`, `Split`, and a One UI 8.5 Obsidian `Anchor` dropdown with `Regular Anchor`, dual-line `Slot 3 (Sat–Thu & Fri)`, `Break Auto-Span`, and `Sleep Recovery`).
- **One UI Active Metrics Row, Error Accordion & Dual Actions:** Real-time diagnostic cards (`Total Tasks`, `Anchors`, `Priority`, `Syntax Status`), collapsible chip error list, Gradient Cyan-to-Indigo `[ Append Tasks ]`, and Gradient Amber-to-Red `[ Replace All ]`.

---

### 16. Unified Obsidian Task Studio & Dual-Session Voice Architecture 🎙️
- **Unified Luxury Parity Across All Modes:** Normal Tasks, Fluid Twin Split sessions, and all 7 Circadian Anchors share one cohesive Samsung One UI 8.5 Obsidian Studio aesthetic (`#101727` → `#0A0E18` glass gradient cards, `#070B13` recessed time/duration wells, glowing Material 3 custom `16.dp` circular slider thumbs, `36.dp` stepper badges, and streamlined Slot 1 / Slot 5 editors free of redundant description clutter).
- **Header Quick-Pill Ergonomics & Mutual Exclusivity:** Direct header-integrated `Priority` and `Split` interactive toggle pills use `AnimatedVisibility` mutual exclusivity during task creation—enabling `Priority` smoothly hides `Split`, and engaging `Split` cleanly hides `Priority`—while editing an existing single task hides `Split` and keeps `Priority` editable.
- **Compact 3-Box Matrix, `00` Defaults & Anti-Clipping Stepper Wells:** Uniform `START TIME`, `HOURS`, `MINS`, and `SAFETY` wells use `widthIn`-constrained `BasicTextField` inputs (`00` placeholders) with external `h`/`m`/`±` unit suffixes so symbols never clip, `"Born: <time>"` markers when displaced, a `"ENDING TIME"` (or `"TARGET SLEEP QUOTA"` for Slot 1) summary row, and a clean single-checkmark Save CTA.
- **Unified Hardware Grid, `0–25m` DND Delay & Ringtone Preview:** `Category` selector, `FLEXIBLE` & `BUFFER TIME` row, `TASK ALERTS` (with Play/Stop ringtone preview), `AUTO DND` (with `0–25m` Delay stepper across Single Dynamic Tasks, Split Twins, and all 7 Anchors), and `RECURRENCE SCHEDULE` render uniformly across all modes.
- **Full Dual-Session Voice Studio & Split Typing Safety:** Both Session 1 and Session 2 inside Split mode feature independent voice ON/OFF switches, custom per-session Safety Floors, collapsible speech message inputs, interactive Play/Stop TTS preview toggles synced to the active Settings Voice Persona, and 0%–100% volume sliders, while preserving manual empty/zero editing without jarring `pool / 2` auto-fills or mid-keystroke snap-backs.
- **Zero Auto-Splitting Architecture:** Tasks fit intact within available circadian gaps or cleanly route to the Overflow Pool without unexpected fragmentation.

---

### 17. v1.9 Sacred Friday Highlight, Backup-First Setup & 24h/7d Locked Focus Ratings ⭐
- **Sacred Warm Gold Friday (`Fri`) Pill:** The Timeline day selector distinguishes `Fri` with Sacred Warm Gold / Champagne styling (`#D4A843` border, `#FDE68A` text) across selected, today, and inactive states without colliding with emerald Today, crimson Inspected, or workload indicators.
- **Backup-First Onboarding & Automation Order:** Both the Timeline sequential setup card (`Backup → DND → Battery`) and the Automation Center (`Backup Vault → DND Policy → Deep Sleep Whitelist → Exact Alarm`) prioritize Backup & Restore before system permissions.
- **24h Editable & 7-Day Single-Rate Locked Focus Ratings:** Ratings made within 24 hours of task completion remain freely editable with non-destructive 1-tap re-rating (plus Cancel); unrated tasks aged 24 hours to 7 days allow one final rating that locks permanently (`🔒 Locked`). A dedicated **7-Day Focus Catch-Up** sheet (`⭐ 7d Ratings`) in both Timeline and Settings surfaces frozen 7-day completed snapshots grouped by date (`All` / `Unrated` filters) and is cleanly excluded from SHA-256 backup sync diffs.

---

### 18. v2.2 Vector Domain Pills, Flat-Capped Icon Donut & Expanded Engine Viewports 🎨
- **14 Solid Saturated Vector-Icon Domain Pills:** All 14 fixed Chronos categories (`General`, `Break`, `Commuting`, `Eating`, `Home & Family`, `Internet`, `Personal Goals`, `Reading`, `Relationship`, `Sleep`, `Studying` with custom eyeglasses `ImageVector`, `Training`, `TV`, `Work`) plus Anchor styles render as full-capsule (`CircleShape`) saturated pills with crisp white `ImageVector` glyphs and pure white typography across the `"Select Routine Domain"` 2-column picker, Timeline `DynamicTaskCard` badges, Engine lists, and 7-day Catch-Up sheets—without emoji prefixes in newly created default titles while preserving user-saved custom titles.
- **Flat-Capped Vector-Icon Analytics Donut Chart:** The Engine 24-Hour & Historical Category Donut (`276.dp` `Canvas` in a `290.dp` container) renders thick `42.dp` `StrokeCap.Butt` slices separated by clean radial dividers, `2.dp` white inner/outer selection arcs, and centered `19.dp` white category vector icons directly inside each slice (`drawSweep >= 18°`).
- **Expanded Engine Overview & Category Progress Viewports:** Increased `Routine Tasks Overview` (`420.dp` → `600.dp`) and `Category Progress` (`310.dp` → `460.dp`) bounded `NestedScrollListBox` heights while retaining `14.dp` fade scrims.
- **Full-Capsule `CircleShape` Focus Rating & Category Badges:** Updated `TaskCompletionRatingBar` (`0%`–`100%`) and `DynamicTaskCard` domain badges to smooth `CircleShape` pills with single-line non-wrapping labels.

---

### 19. v2.3 Voice Persona Studio Redesign, Zero-Dummy Analytics & Force Delete Shortcut ✨
- **Redesigned Samsung One UI 8.5 `Voice Persona Studio` (`AutomationManager.kt`, `SettingsScreen.kt`):** Eliminated category filter chips and preset emojis in favor of crisp Material vector icons inside `36.dp` `CircleShape` accent wells, `16.dp` row corners, and a bounded `310.dp` `NestedScrollListBox`. Added an **`"Install Natural Voices"`** pill (`ACTION_INSTALL_TTS_DATA` / `TTS_SETTINGS`), tuned all 12 BN/EN offline personas strictly within natural human pitch (`0.88f–1.12f`) and cadence (`0.86f–1.05f`), and added quality-sorted `selectOfflineQualityVoice()` selection across expanded vendor voice tokens.
- **Refined Bounded Scroll Containers (`SettingsScreen.kt`):** Removed all `Expand All` / `Collapse` buttons (`toggle_category_box_expand`, `toggle_overview_box_expand`) and dark scrollbar tracks, tightening `NestedScrollListBox` indicators to sleek `2.dp` muted gray pills (`0xFF94A3B8` @ `26%` alpha) with `6.dp` end padding.
- **Zero-Dummy Fresh-Install Analytics History (`RoutineRepository.kt`):** Initialized the rating baseline (`KEY_RATING_SYSTEM_BASELINE_MILLIS`) to the exact install timestamp (no midnight backfill), skipped automatic occurrence backfilling when no local user state or meaningful routine data exists, and clamped occurrence timestamps against `maxOf(createdAtMillis, baselineMillis)`.
- **Home-Screen Long-Press `"Force Delete"` App Shortcut (`AndroidManifest.xml`, `MainActivity.kt`):** Registered dynamic launcher shortcut `force_delete_uninstall` (`ACTION_FORCE_DELETE_SHORTCUT`), opening `ForceDeleteShortcutDialog` with a 5-second `"Uninstall"` countdown and `"Force Delete (Clear Cache & Backup)"` checkbox prior to triggering `Intent.ACTION_DELETE` (`REQUEST_DELETE_PACKAGES`).

---

### 20. v2.4 Earned-Time Focus Analytics, 2-Step Rating Edit Sync, Smart Terminal v2.4 & IME Studio Ergonomics 🚀
- **Unified 2-Step Focus Rating Edit Flow & Real-Time Chart Sync (`OneUiCards.kt`, `RatingCatchUpBottomSheet.kt`, `RoutineViewModel.kt`, `SettingsScreen.kt`):** Replaced instant 1-tap score replacement with the exact deliberate 2-step `pendingPct` confirmation flow (`"Update Focus Rating:"` -> preview `[Save ✓]` or switch pills -> commit on second tap, with safe `×` cancel). Rating writes reuse stored completion `taskEndMillis` cleanly, resync caches immediately on guard rejections, upsert missing completion occurrences, and keep Day analytics synced live with `taskRatingHistory`.
- **Rating-Based Earned Time & Per-Session Breakdowns (`RoutineTask.kt`, `RoutineViewModel.kt`, `SettingsScreen.kt`):** Switched Analytics charts and Pro KPIs from raw scheduled durations to exact Double-precision **Earned Focus Time** (`ScheduledMinutes × RatingPct / 100.0`, with unrated sessions counting `0m earned` and excluded from averages), rounded strictly at display time via `.roundToInt()` and formatted via `formatAnalyticsDuration()` (`Xh Ym`). Interactive Donut inspection cards and expandable Category Progress bars display exact earned vs. scheduled durations and clickable/expandable session histories.
- **Smooth 60/120 FPS Analytics Chart Animations (`SettingsScreen.kt`):** Added `tween` animations across range transitions (`Day`, `Week`, `Month`, `3M`) for both the Donut slice sweeps (`750ms`) and Category Progress tracks (`650ms`).
- **Scroll-Gated `"Delete Backup"` Vault Guard (`SettingsScreen.kt`):** Kept `"Delete Backup"` locked behind a subtle bottom hint until the user scrolls to the bottom and pulls down deliberately past the edge (`overviewNestedScrollConnection` / `pageNestedScrollConnection`), re-locking cleanly when scrolling back up while preserving the 5-second confirmation countdown.
- **Form-Aligned Smart Terminal v2.4 (`ConsoleParser.kt`, `ConsoleTerminalScreen.kt`):** Added intuitive 12h/24h times, `1.20` / `1h 30m` / `auto` durations with malformed dot-decimal validation, `SPLIT` auto-balancing, form-order task/reminder/anchor parsing with shorthand tags (`DND=`, `Flex=`, `Rest=`, `EndVoice=`, `Del=`), concise lossless Backup export, and a clean 4-chip quick-insert bar.
- **Smart IME Keyboard Handling & Sticky Bottom Save Bars (`AndroidManifest.xml`, `ImeFocusHelper.kt`, `TaskModalBottomSheet.kt`, `AnchorEditBottomSheet.kt`):** Enabled `adjustResize`, wired `bringIntoViewOnFocus()` across every text and numeric field with generous IME clearance, and pinned primary Save CTAs cleanly in sticky bottom footers above the keyboard.

---

### 21. v2.5 Tag-Free Positional Terminal, Unified Anchor Category, Strict Slot 5 Auto-Span & Concise User Guide ⚡
- **Tag-Free Positional Bulk Terminal (`ConsoleParser.kt`, `ConsoleTerminalScreen.kt`, `RoutineViewModel.kt`):** Overhauled the parser, `getSyntaxPrediction()`, `CLI GRAMMAR GUIDE (v2.5)`, and live `generateRoutineScript()` Backup export to a clean positional pipe syntax aligned field-for-field with the manual forms (retaining silent trailing modifiers only for lossless round-trip export), added 4 field-label quick-insert buttons (`0m Reminder`, `Timed Task`, `Split`, and an `Anchor` 4-option dropdown), and added partial Slot 3 (Regular vs Friday) Append merge.
- **Unified Immutable `"Anchor"` Category (`Color.kt`, `SchedulerEngine.kt`, `RoutineRepository.kt`, `AutomationManager.kt`, `SettingsScreen.kt`):** Consolidated all 7 Anchors under one immutable `"anchor"` category across UI badges, notifications, analytics, and legacy v2.4 rating/occurrence migration.
- **Strict Slot 5 Auto-Span (`SchedulerEngine.kt`, `AnchorEditBottomSheet.kt`, `TaskModalBottomSheet.kt`, `OneUiCards.kt`, `RoutineViewModel.kt`):** Removed Slot 5 `"BUFFER MODE"` / `"0m Point Alert"` everywhere so Slot 5 always auto-spans Slot 4 End → Slot 6 Start with End Voice and Auto DND enabled.
- **Streamlined User Guide (`ChronosArchitectureGuideSheet.kt`):** Refocused the in-app guide into 5 concise, plain-language bulleted sections covering Anchors, Tasks/Splits, Gestures/Controls, Alerts/Analytics, and Bulk Terminal/Backups.

---

### 22. v2.6 Smart Compact Auto-Hide & Confirmation, Session-Once Auto-Scroll, Zero-False-Positive Anchor Dismiss & Form-Order Terminal UX 🛡️
- **Smart `Compact` Visibility & Single-Step Confirmation (`RoutineViewModel.kt`, `TimelineScreen.kt`, `MainActivity.kt`):** The `Compact` chip in the 24-Hour Cycle Map header now appears **strictly** when `compactProposal` detects fragmented gaps or rescuable overflows (`hasCompactCandidate == true`), opens a `"Compact & Optimize Schedule?"` confirmation modal (`compact_confirm_dialog`), commits changes immediately on confirmation without needing a second confirmation bar, reschedules alarms, and automatically hides until new schedule gaps appear.
- **One-Time Initial Active-Task Auto-Scroll (`RoutineViewModel.kt`, `TimelineScreen.kt`, `MainActivity.kt`):** Hoists `LazyListState` into `MainScreen` above tab switching and gates initial active-task scrolling via `hasPerformedInitialAutoScroll` so Timeline auto-scrolls to the running task **once per session** on initial launch and preserves your scroll position across bottom-tab switches and day inspections (while keeping the floating `Jump to Active` pill responsive).
- **Zero-False-Positive Anchor Dismiss Guard (`TaskModalBottomSheet.kt`, `AnchorEditBottomSheet.kt`):** Guarded Anchor category dirty-checks (`!isAnchor`) and aligned initial snapshots/defaults (`initialRegularDuration`, `customRingtoneTitle`, Slot 3 Friday defaults, and `remember(anchor)` state keys) so opening and immediately backing out of any Anchor or untouched Dynamic task closes cleanly without false `"Discard Unsaved Changes?"` prompts.
- **v2.6 Form-Order Terminal Syntax & Obsidian Anchor Menu (`ConsoleParser.kt`, `ConsoleTerminalScreen.kt`):** Aligned Dynamic (`[Priority] | [Category] | Title | Start Time`), Split (Safety before Voices), prefix aliases (`a`..`anchor`, `s`..`split`, `f`/`fri`/`friday`), `Y`/`N` notifications (0m defaulting to `N`), Anchor export omitting `Days` on Slots `1, 2, 3, 4, 6, 7`, strict zero-dummy field-label quick-insert placeholders, and a polished One UI 8.5 Obsidian `Anchor` dropdown with dual-line Slot 3 (`Sat–Thu & Fri`) insertion.

---

## 🛠️ Technology Stack

| Layer | Technology | Rationale & Responsibility |
| :--- | :--- | :--- |
| **Language** | Kotlin 2.2.10 | Modern type-safe language with coroutines and immutable data structures |
| **Build System** | AGP 9.1.1 (Gradle Kotlin DSL) | Android 16 (API 36) compilation toolchain with Compose & KSP |
| **UI Framework** | Jetpack Compose (BOM 2024.09.00 / M3 1.4.0) | Declarative UI following Samsung One UI 8.5 ergonomics and AMOLED palette |
| **Concurrency** | Coroutines & Mutex | Thread-safe async dispatch (`Dispatchers.IO`/`Default`) and serialized `scheduleMutex` execution |
| **Reactive State** | StateFlow & collectAsState | Unidirectional Data Flow (UDF) delivering instantaneous screen updates |
| **Local Storage** | SharedPreferences & SHA-256 Vault | Memory-mapped JSON storage backed by atomic v2 `Documents/Chronos/chronos_backup.json` + private mirror |
| **Background Work** | Foreground Service (`START_NOT_STICKY`) | Uninterrupted execution with 25s WakeLock cap and self-releasing TTS |
| **Alarm Precision** | `setAlarmClock()` + `setExactAndAllowWhileIdle()` | Single-earliest Doze-piercing wakeups + 7-day horizon without broadcast storms |
| **Audio Telemetry** | Lazy `TextToSpeech` & `RingtoneManager` | Strict `USAGE_ALARM` / `STREAM_ALARM` speech routing, per-task `0%–100%` voice volume sliders, hardware-key stop, 12 BN/EN personas |
| **Testing** | Robolectric 4.16.1 & JUnit | Fast JVM-level Compose UI, drag/drop math, and CUJ integration testing |

---

## 🚀 Building & Testing from Source

### Prerequisites
- JDK 17 or JDK 21 (Temurin recommended)
- Android SDK 36 (Build Tools 36.0.0)
- Gradle 8.9+ / Gradle 9.x

### Build & Release Synchronization Commands

```bash
# Clone the repository
git clone https://github.com/ibrahim-khalilullah-dev/Chronos.git
cd Chronos

# Run comprehensive Robolectric unit tests
gradle :app:testDebugUnitTest

# Assemble R8-minified production release APK and synchronize root APK
gradle :app:assembleRelease && cp app/build/outputs/apk/release/app-release.apk chronos.apk
git add chronos.apk README.md && git commit -m "release: v2.6 chronos.apk and documentation" && git push
```

The compiled release APK will be generated and synchronized at:
```text
chronos.apk
app/build/outputs/apk/release/app-release.apk
```

---

## 📱 System & Device Specifications

- **App Release Version:** v2.6 (`versionCode = 16`, R8 minified & resource-shrunk)
- **Minimum SDK:** Android 7.0 (API Level 24)
- **Target / Tested SDK:** Android 15 / 16 (API Level 35 & 36 Ready)
- **Runtime Memory Footprint:** < 65MB RAM (lazy self-releasing TTS, single-earliest `setAlarmClock()`, zero background leaks)
- **Primary Reference Hardware:** Samsung Galaxy A24 (SM-A245N), MediaTek Helio G99, 4GB RAM, One UI 6.x / 7.x / 8.5

---

## 📄 License

Licensed under the Apache License, Version 2.0. Copyright 2026 Ibrahim Khalilullah.
See [LICENSE](LICENSE) for full details.
