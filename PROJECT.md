# CHRONOS ENGINE: COMPREHENSIVE ARCHITECTURAL CONTEXT MAP & BLUEPRINT

**Version:** 2.4 (`versionCode = 14`)  
**Platform Target:** Android 7.0+ (API Level 24–36)  
**Core Language:** Kotlin 2.2.10 (AGP 9.1.1, JVM Toolchain 11/21)  
**UI Toolkit:** Jetpack Compose (BOM 2024.09.00, Material Design 3 v1.4.0, Samsung One UI 8.5 Ergonomics)  
**Architecture Pattern:** Clean Architecture + MVVM (Unidirectional Data Flow) + Reactive StateFlow + Mutex Concurrency  
**Data Persistence:** SharedPreferences (Fast JSON serialization) + Play-Safe SAF (`OpenDocumentTree`) 3-State Dynamic Storage Backup Vault (`chronos_backup.json` with `BackupDiffSummary` & confirmation dialogs) + Private Mirror + 24h/7d Locked Date-Scoped Ratings & 90-Day `CompletedTaskOccurrence` Analytics Retention + Auto-Delete Expiry Sweep  
**Hardware & System APIs:** AlarmManager (Single-Earliest `setAlarmClock()` Promotion + `setExactAndAllowWhileIdle()` 7-day horizon), `goAsync()` BroadcastReceivers, NotificationManager (Silent Channel `chronos_automation_silent_channel`, Priority DND Filter & single-reused `AutomaticZenRule` labeling), Lazy Self-Releasing `TextToSpeech` + `RingtoneManager` (`AudioAttributes.USAGE_ALARM` / `AudioManager.STREAM_ALARM` + `MediaPlayer` fallback), Power/Volume-Key Voice Stop, PowerManager (`25s` Partial WakeLock cap), VibratorManager  
**Privacy & Network:** 100% Offline, Zero Cloud Dependencies, Zero Analytics, No Hardcoded Secrets  

---

## 1. HIGH-LEVEL SYSTEM ARCHITECTURE & DATA FLOW

```
                        +----------------------------------------+
                        |           Android OS Events            |
                        | (Boot, Package Replaced, Time Change)  |
                        +-------------------+--------------------+
                                            |
                                            v
                                  [ BootReceiver.kt ]
                                  (goAsync() Coroutine Offload)
                                            |
                                            v
                        +----------------------------------------+
                        |        [ AutomationManager.kt ]        |
                        |   - Single-earliest setAlarmClock()    |
                        |   - setExactAndAllowWhileIdle() 7-day  |
                        |   - Task-owned DND + Stale Reconcile   |
                        |   - USAGE_ALARM/STREAM_ALARM + 12 Voices|
                        +---------+--------------------+---------+
                                  |                    |
                                  v                    v
                      [ RoutineAlarmReceiver.kt ]      |
                      - goAsync() Alarm Promotion      |
                      - ACTION_START_TASK / END_TASK   |
                      - Stale-Guarded ACTION_APPLY_DND |
                                  |                    |
                                  v                    |
                 [ RoutineAutomationService.kt ]       |
                 - START_NOT_STICKY Foreground Service |
                 - Silent Notification Channel         |
                 - USAGE_ALARM Ringtone / MediaPlayer  |
                 - Lazy STREAM_ALARM TTS + 25s Wake    |
                 - Scoped Power/Volume-Key Voice Stop  |
                                  |                    |
                                  v                    |
                 +----------------+----------------+   |
                 | ActiveAutomationState StateFlow |   |
                 +----------------+----------------+   |
                                  |                    |
                                  v                    v
+------------------------------------------------------------------------+
|                          PRESENTATION LAYER                            |
|                                                                        |
|  [ MainActivity.kt ]                                                   |
|    - Single-activity container, WindowInsets edge-to-edge, adjustResize|
|    - Instant Volume Up/Down dispatchKeyEvent voice stop                |
|    - Bottom Navigation + Floating Speed-Dial (Manual / Terminal / Doc) |
|    - Canonical task resolution & drag preview/commit/discard wiring    |
|                                                                        |
|  [ RoutineViewModel.kt ]                                              |
|    - Reactive StateFlow + Dispatchers.IO off-Main-Thread mutations     |
|    - Decoupled rawScheduleResult + distinctUntilChanged active sort    |
|    - Foreground-only 15s clock ticker + midnight rollover + auto-delete|
|    - Non-destructive _pendingDraftTasks + pendingImpactDiff StateFlows |
|    - 4-state BackupSyncState + weeklyWorkloads + 2s toast + dateKey    |
|    - Reliable end-millis rating sync + Double Earned-Time analytics    |
|                                                                        |
|  Screens:                                                              |
|    ├── TimelineScreen.kt        (Direct schedule rendering, SAF folder |
|    │                             HomeOnboardingCard, Direct Swap, Hold |
|    │                             & Park Shelf, Sacred Gold Fri, 7d)    |
|    ├── AutomationCenterScreen.kt(3-state Backup Vault + diff summary + |
|    │                             confirm dialogs -> DND -> Battery)    |
|    ├── SettingsScreen.kt        (Animated Flat-Capped Icon Donut, 2x2  |
|    │                             Earned-Time Grid, Session Breakdowns, |
|    │                             3-Month Trajectory, Vector Studio,    |
|    │                             Scroll-Gated Delete Backup)           |
|    ├── ConsoleTerminalScreen.kt (540dp Studio, v2.4 Form-Aligned CLI,  |
|    │                             4 Quick-Insert Template Chips)        |
|    └── TrashBinScreen.kt        (Soft-delete bin & 30-day purge)       |
|                                                                        |
|  Sheets & Components:                                                  |
|    ├── ImeFocusHelper.kt        (bringIntoViewOnFocus IME auto-scroll) |
|    ├── TaskModalBottomSheet.kt  (Unified Studio, Sticky Save, IME Sync)|
|    ├── AnchorEditBottomSheet.kt (Circadian fine-tuner, Sticky Save,IME)|
|    ├── RatingCatchUpBottomSheet.kt (7d Catch-Up, 2-step edit flow)     |
|    ├── ChronosArchitectureGuideSheet.kt (VOL. XVII v2.4 Dispatches)    |
|    └── OneUiCards.kt            (5-type gradients, 2-step edit pills)  |
+-----------------------------------+------------------------------------+
                                    |
                                    v
+------------------------------------------------------------------------+
|                            DOMAIN ENGINE                               |
|                                                                        |
|  [ SchedulerEngine.kt ]                                                |
|    - 7 Immutable Anchors + Slot 1 Reverse Sleep + Friday Jumu'ah       |
|    - Slot 5 Elastic Buffer / 0m Point Alert (full alerts & DND delay)  |
|    - O(N log N) Interval-Merging findAvailableGaps()                   |
|    - Two-Tier Human-Level Solver & Largest-Remainder Water-Filling     |
|    - Birth-Time & Birth-Duration Auto-Return (originalDurationMinutes) |
|    - Smart Direct Swap + Fluid Twin Same-Gap Partner Exclusion         |
|                                                                        |
|  [ ConsoleParser.kt ]                                                  |
|    - Form-Aligned Smart CLI (Task/Reminder, SPLIT, ANCHOR + v2 legacy) |
|    - 12h/24h times, 1.20/1h 30m durations, Key=Value shorthands        |
|    - Lossless concise headerless v2.4 backup exporter                  |
|                                                                        |
|  [ RoutineTask.kt ]                                                    |
|    - Domain models, formatAnalyticsDuration(), birth fields &          |
|      manualPlacementOrder                                              |
+-----------------------------------+------------------------------------+
                                    |
                                    v
+------------------------------------------------------------------------+
|                             DATA LAYER                                 |
|                                                                        |
|  [ RoutineRepository.kt ]                                              |
|    - SharedPreferences (chronos_routine_prefs): fast JSON storage      |
|    - Atomic v2 SHA-256 Backup Vault (Documents/Chronos/chronos_backup) |
|    - Fresh-install auto-restore + conflict detection + legacy fallback |
|    - 0m Task Auto-Delete expiry sweep, 90-day Ratings, 30-day Trash    |
+------------------------------------------------------------------------+
```

---

## 2. EXHAUSTIVE FILE-BY-FILE CONTEXT MAP

### Root & Build Configuration

#### `/.gitignore`
- **Purpose:** Specifies untracked files and build artifacts ignored by Git.
- **Key Specifications:** Contains `!chronos.apk` to ensure the release APK at the root directory is tracked for direct one-tap installation and raw CDN distribution.

#### `/chronos.apk`
- **Purpose:** Compiled R8-minified v2.4 release APK placed directly at the repository root (`versionCode = 14`, `versionName = "2.4"`).
- **Key Specifications:** Distributed via GitHub Releases (`https://github.com/ibrahim-khalilullah-dev/Chronos/releases/latest/download/chronos.apk`) and raw GitHub CDN (`https://raw.githubusercontent.com/ibrahim-khalilullah-dev/Chronos/main/chronos.apk`), exempted from gitignore (`!chronos.apk`), signed with APK Signature Schemes v1/v2/v3.

#### `/build.gradle.kts`
- **Purpose:** Top-level project Gradle build script.
- **Key Contents:** Declares plugins applied without execution (`apply false`): Android Application, Kotlin Compose compiler, Google DevTools KSP, Secrets Gradle Plugin, Google Services.

#### `/settings.gradle.kts`
- **Purpose:** Gradle multi-project and plugin repository settings.
- **Key Contents:** Configures repositories (`google()`, `mavenCentral()`, `gradlePluginPortal()`), Foojay toolchain resolver, assigns project name `rootProject.name = "Chronos"`, and includes the `:app` module.

#### `/gradle.properties`
- **Purpose:** JVM options and global Gradle build flags.
- **Key Contents:** Configures Kotlin code style, JVM arguments (`-Xmx2048m`), AndroidX flags (`android.useAndroidX=true`), and non-transitive R classes.

#### `/gradle/libs.versions.toml`
- **Purpose:** Centralized Version Catalog managing core Compose/Kotlin/Coroutine/Robolectric dependencies and pruned legacy definitions.
- **Key Elements:**
  - `versions`: AGP (9.1.1), Kotlin (2.2.10), Compose BOM (2024.09.00), Material3 (1.4.0), Robolectric (4.16.1).
  - `libraries`: Compose UI/Material3/Icons, Lifecycle Runtime/ViewModel Compose, Coroutines Core/Android, JUnit, Robolectric, Compose UI Test.

#### `/.env.example`
- **Purpose:** Contract placeholder file required by the Secrets Gradle Plugin.
- **Key Contents:** Contains environment variable documentation. Kept clean to avoid generating malformed Java constants in `BuildConfig.java`.

#### `/metadata.json`
- **Purpose:** AI Studio platform metadata file.
- **Key Contents:** App display name (`Chronos`), description, capability flags (`MAJOR_CAPABILITY_SERVER_SIDE_GEMINI_API`).

#### `/generate_icons.sh`
- **Purpose:** Shell script utilizing ImageMagick `convert` to produce multi-density squircle and round launcher icons (`mdpi` to `xxxhdpi`).

#### `/README.md`
- **Purpose:** Public-facing comprehensive project documentation, v2.4 feature manual, safe in-place install guide, SHA-256 verification digest, and APK download portal (`ibrahim-khalilullah-dev/Chronos`).

#### `/PROJECT.md` (This File)
- **Purpose:** Authoritative AI context map, architectural specification, and engineering blueprint.

---

### App Module Configuration

#### `/app/build.gradle.kts`
- **Purpose:** Module-level build script defining SDK targets, compile options, pruned dependencies, conditional release signing, and production R8 build types.
- **Key Specifications:**
  - `namespace`: `com.example`
  - `applicationId`: `com.aistudio.chronosroutine.mzyqpa`
  - `compileSdk`: 36 (minor API level 1)
  - `minSdk`: 24 (Android 7.0)
  - `targetSdk`: 36 (Android 16 Ready)
  - `versionCode`: 14 / `versionName`: `"2.4"`
  - `buildFeatures`: `compose = true`, `buildConfig = true`
  - `signingConfigs`: Conditionally loads optional `.env` / environment release keystore (`CHRONOS_RELEASE_*` / `KEYSTORE_PATH`) when present, cleanly falling back to `debugConfig` (`${rootDir}/debug.keystore`), with `enableV1Signing = true`, `enableV2Signing = true`, and `enableV3Signing = true` explicitly enabled.
  - `buildTypes.release`: Enables `isDebuggable = false`, `isMinifyEnabled = true`, and `isShrinkResources = true`.
  - **Dependency Pruning:** Unused plugins/SDKs (`firebase-*`, `room`, `retrofit`, `moshi`, `okhttp`, `accompanist`, `camera`, `datastore`, `navigation`, `play-services-location`, `ksp`, `google-services`) are disabled/commented out so zero unnecessary `ContentProvider` instances initialize at cold start or alarm wakeups on 4GB RAM devices.

#### `/app/proguard-rules.pro`
- **Purpose:** Full ProGuard and R8 shrinking/obfuscation keep rules preserving models, data, engines, receivers, services, enums, ViewModels, `org.json`, and coroutines.

#### `/app/src/main/AndroidManifest.xml`
- **Purpose:** Core Android application manifest declaring permissions, activities, services, receivers, and hardware capabilities.
- **Key Declarations:**
  - Permissions & Queries: `POST_NOTIFICATIONS`, `ACCESS_NOTIFICATION_POLICY` (DND), `SCHEDULE_EXACT_ALARM`, `USE_EXACT_ALARM`, `WAKE_LOCK`, `VIBRATE`, `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`, `RECEIVE_BOOT_COMPLETED`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `REQUEST_DELETE_PACKAGES`, plus `<queries>` for `android.intent.action.TTS_SERVICE` enabling Android 11+ TTS engine & Bengali voice-pack discovery.
  - Application: `allowBackup="true"`, custom app icon and round icon, theme `@style/Theme.MyApplication`.
  - Activity: `MainActivity` (`android:launchMode="singleTop"`, `android:windowSoftInputMode="adjustResize"`) with standard lock-screen security (no `showWhenLocked`/`turnScreenOn`) and `LAUNCHER` intent-filter; lockscreen notifications remain visible via `RoutineAutomationService` (`VISIBILITY_PUBLIC`).
  - Service: `RoutineAutomationService` with `foregroundServiceType="mediaPlayback"`.
  - Receivers: `RoutineAlarmReceiver` (actions `ACTION_START_TASK`, `ACTION_END_TASK`, `ACTION_APPLY_DND`), `BootReceiver` (boot, update, and timezone events).

---

### Core Data Models (`app/src/main/java/com/example/model/`)

#### `RoutineTask.kt`
- **Purpose:** Immutable data classes, enums, and utility functions defining tasks, anchors, and schedule entities.
- **Key Classes & Enums:**
  - `RoutineDay`: Days of the week (`SATURDAY` through `FRIDAY`), helper functions `fromString()`, `allDays()`, and `today()` mapping from `java.util.Calendar`.
  - `TaskType`: `ANCHOR_SLEEP` (Slot 1), `ANCHOR_STANDARD` (Slots 2, 3, 4, 6, 7), `ANCHOR_ELASTIC` (Slot 5), `DYNAMIC` (user-created tasks).
  - `RoutineTask`: Complete `@Immutable` data model representing scheduled and unscheduled routine tasks.
    * Core fields: `id`, `title`, `type`, `slotNumber`, `startTimeMinute` (0..1439), `originalStartTimeMinute` (nullable birth time preserved across scheduling shifts), `durationMinutes`, `originalDurationMinutes` (nullable birth duration preserved across elastic auto-flexing), `selectedDays`, `isDeleted`, `deletedTimestamp`.
    * Telemetry & Voice: `voiceMessage`, `enableDnd`, `dndDelayMinutes` (0..25m), `enableHaptic`, `isVoiceEnabled`, `voiceVolume` (`0.0f..1.0f` per-task alarm-stream volume), `isSoundAlertEnabled`, `customRingtoneUri`, `customNotificationTitle`, `customNotificationBody`.
    * Fluid Twins: `isFluidTwin`, `fluidTwinId`, `fluidTwinPart` (1 or 2), `fluidTotalPoolMinutes`, `fluidSafetyFloorMinutes`.
    * Flexibility, Priority & Drag Scheduling: `allowSplitting`, `isHighPriority`, `customFlexibilityMinutes` (0..30m), `toleranceMinutes`, `interTaskBufferMinutes` (0..30m), `manualPlacementOrder` (`Long` monotonic tie-breaker updated on manual drag placement).
    * Friday Slot 3 Overrides: `fridayTitle`, `fridayStartTimeMinute`, `fridayDurationMinutes`, `fridayVoiceMessage`.
    * Vacation & Pause: `isPausedTodayOnly`, `pausedUntilDateMillis`, `isPausedIndefinitely`.
    * Computed properties: `endTimeMinute`, `formattedStartTime`, `formattedEndTime`, `formattedDuration`, `notificationDisplayTitle`, `notificationDisplayBody`, `daysRemainingInTrash`, `isCurrentlyPaused()`.

---

### Data & Persistence Layer (`app/src/main/java/com/example/data/`)

#### `RoutineRepository.kt`
- **Purpose:** Central data repository managing active routines, persistence in `SharedPreferences`, 0m Task Auto-Delete expiry sweeps, and the Android 7–16 Uninstall-Proof SHA-256 Backup Vault.
- **Key Responsibilities:**
  - Fast Memory-Mapped Storage: Stores JSON arrays for anchors (`key_anchors_json`), dynamic tasks (`key_dynamic_tasks_json`), ratings (`key_task_rating_history_json`), 90-day completed snapshots (`key_completed_occurrences_json`, excluded from SHA-256 sync-diff & `key_has_local_user_state`, with `getCompletedOccurrences90d()` for Pro Analytics and 7d-filtered `getCompletedOccurrences7d()` for Catch-Up), rating baseline timestamp (`key_rating_system_baseline_millis`), voice persona (`key_voice_preset_id`), and preferences in private `SharedPreferences` (`chronos_routine_prefs`).
  - Play-Safe SAF v2 SHA-256 Vault (`chronos_backup.json`): Uses Android Storage Access Framework (`OpenDocumentTree`, persisted `key_backup_tree_uri`) to atomically sync versioned v2 JSON envelopes (including 90d `completedOccurrences` and SHA-256 integrity checksums) to the user-selected folder and private `<filesDir>/Chronos/chronos_backup.json`, exposing `BackupDiffSummary` (`localDynamicCount`, `localAnchorCount`, `localRatingCount`, `publicDynamicCount`, `publicAnchorCount`, `publicRatingCount`, `publicTimestamp`) on `BackupVaultStatus`.
  - Auto-Restore, Trash Purge Parity & Conflict Resolution: `checkAndAutoRestoreVault()` restores fresh installs automatically without clobbering `KEY_HAS_LOCAL_USER_STATE` (even when all dynamic tasks are purged), `purgeTaskPermanently()` / `purgeAllDeletedTasks()` immediately flush private mirror state, and `checkBackupConflict()` surfaces external backup timestamps when local data diverges.
  - Auto-Delete, Trash & 24h/7d Locked Ratings: `sweepExpiredAutoDeleteTasks()` softly moves expired 0m dynamic tasks to Trash (`PURGE_THRESHOLD_MILLIS = 30 days`); `recordTaskRating()` enforces unlimited edits within 24h, single-rate locked writes in 24h–7d (`isLocked = true`), and 90-day analytics rollover; `getOrInitRatingSystemBaselineMillis()` records exact first-launch time and `backfillCompletedOccurrences()` avoids dummy history on fresh installs while clamping occurrences against `maxOf(createdAtMillis, baselineMillis)`.
  - Manual Backup Deletion (`deleteBackupDataOnly()`): Deletes public SAF/override backup files, private mirror, and legacy vault, releases persistable SAF tree permission, sets `isHomeBackupSkipped = true` to avoid automatic re-backup, and optionally clears app cache directories, `chronos_dnd_prefs`, and local `chronos_routine_prefs`.

---

### Scheduling & Parsing Engines (`app/src/main/java/com/example/engine/`)

#### `SchedulerEngine.kt`
- **Purpose:** Pure deterministic `O(N log N)` mathematical scheduling engine (`< 1–3ms/day`) calculating gaps, placing dynamic tasks & Fluid Twins, running the Human-Level Smart Solver, computing interactive drag bounds/drops, and enforcing circadian anchor invariants.
- **Key Invariants & Helpers:**
  - `birthDurationOf(task)`, `effectiveFlexOf(task)` (`0..30m`), `minAllowedDurationOf(task)`, `minDonorDurationOf(task)`, `availableFlexSlackOf(task)`, and `distributeDeficitWaterFilling(slacks, deficit)` (Largest-Remainder Fair-Share Water-Filling).
  - `MIN_ELASTIC_BUFFER_MINUTES = 15`: Safety floor for the Slot 5 elastic buffer; `fluidSafetyFloorMinutes` supports `<45m` Fluid Twins down to 2m pools.
  - **Zero Auto-Splitting Architecture:** Tasks are never fragmented automatically into chunks; unplaceable tasks route cleanly to `overflowTasks`.
- **Key Functions & Types:**
  - `createDefaultAnchors(sleepDurationMinutes)` / `calculateAnchors()` / `adjustAnchor()`: Manages all 7 circadian anchors (`11:00 PM` Sleep, `05:00 AM` Fajr 35m/8m, `01:15 PM` Dhuhr 35m/8m + Fri Jumu'ah `12:30 PM` 120m, `04:30 PM` Asr 25m/10m, `04:55 PM` Break 65m, `06:00 PM` Maghrib 30m/5m, `08:00 PM` Isha 35m/10m).
  - `findAvailableGaps(committedTasks, interTaskBufferMinutes)`: Sorted `O(N log N)` interval-merging gap finder with zero `1440`-element per-minute array allocation.
  - `scheduleDay(...)`: Two-Tier Human-Level Solver:
    1. **Pass 1 (Baseline Fit):** Places anchors, Friday overrides, Fluid Twins, and dynamic tasks at full birth duration sorted by `isHighPriority DESC`, `manualPlacementOrder DESC`, `originalStartTimeMinute ASC`.
    2. **Pass 2 (Bounded 4-Strategy Elastic Rescue — `trySolveStandardPendingTask`):**
       - `tryCrossAnchorMigration()`: Relocates smaller non-priority tasks into open alternate inter-anchor windows (honoring Fluid Twin Same-Gap Partner Exclusion).
       - `tryMicroDeficitBorrowing()`: Covers `1–5m` deficits from 1–2 flexible donors inside the window.
       - `tryCollectiveFairShareCompression()`: Pools window donors via Largest-Remainder Water-Filling (non-priority Tier-1 exhausted before High Priority Tier-2 donors).
       - `tryFlexToShrinkAndRelocate()`: Self-shrinks flexible tasks or shrinks-and-relocates movable neighbors within flex limits.
  - `compactAndRescueSchedule()`: Non-destructive timeline compaction + overflow rescue helper powering 1-tap `Compact` and `Auto-Fit` impact previews.
  - `canDirectSwapTasks()`, `applyDirectSwapReposition()`, `VerticalDropTarget.SwapWithTask`: Smart Direct Swap exchanging two timed tasks cleanly (including High Priority cross-anchor swaps when capacity permits, while enforcing Twin Same-Gap Partner Exclusion).
  - `computeNetFreeGapMinutes(task, nextTask)`, `findEnclosingAnchorBounds()`, `computeHorizontalScrubBounds()`, `applyDragReposition()`, `applyVerticalDropReposition()`, `previewVerticalDrop()`, `computeScheduleImpactDiff()` (`ScheduleImpactItem` with Hold/Park Shelf and Swap labeling).

#### `ConsoleParser.kt`
- **Purpose:** Form-Aligned Smart CLI interpreter converting concise monospace pipe scripts into strongly typed `RoutineTask` collections while maintaining full v2 backward compatibility.
- **Directives & Parsing Supported:**
  - **Flexible Time & Duration:** `parseFlexibleTime()` supports 12h AM/PM (`9 AM`, `9:30 AM`, `12 AM`/`PM`) and 24h (`14:15`, `09:05`). `parseFlexibleDuration()` supports integer minutes (`45`), `Nm`/`XhYm`/`Xh` (`45m`, `1h 30m`, `2h`), `auto`/`-`, and strict 2-digit dot hours (`1.20` = 80m, `0.45` = 45m) while explicitly emitting `ConsoleLineDiagnostic` errors for ambiguous decimals (`1.5`, `1.200`, `1.75`, `0.90`, `1.`). Resolves all 14 exact `RoutineDomainPalette` domain IDs and aliases via `resolveCategoryAlias()`.
  - **Dynamic / 0m Reminder:** `Title | [Priority] | Category | Start | [Dur] | [Voice] | [EndVoice] | [Days] | [Tags...]` (also legacy `DYNAMIC`). `0m` durations cleanly become Reminders with DND/Flex/Rest/EndVoice disabled.
  - **`SPLIT` (Form-Aligned Twin) & Legacy `TWIN`:** `SPLIT | [Pool] | P1Title | P1Start | [P1Dur|auto] | [P1Voice] | P2Title | P2Start | [P2Dur|auto] | [P2Voice] | Category | Days | [Tags...]` with automatic pool/remainder balancing, auto-enabled voice when custom voice text is given, and legacy `TWIN` compatibility.
  - **`ANCHOR`:** `ANCHOR | Slot(1-7) | Title | Start | [Dur(0=Alert)] | [Voice] | [EndVoice] | [Days(or NONE)] | [FriTitle=... | FriStart=... | FriDur=... | FriVoice=... | FriEndVoice=... | Tags...]` alongside legacy v2 positional Anchor lines.
  - **Optional Shorthands:** Supports `DND=5|Y|N`, `Flex=`, `Rest=`/`Buffer=`, `Alert=`/`Sound=`, `Del=`/`AutoDelete=`, `End=`/`EndTime=`, `EndVoice=`/`EndMessage=`, `Vol=`, `Haptic=`, `Pause=`, `Days=`, `NotifTitle=`, `NotifBody=`, `RingtoneTitle=`, `RingtoneUri=`, and standalone weekday tokens (`Sat,Sun`, `WEEKDAYS`, `WEEKENDS`, `ALL`, `FRI`).
- **Lossless Concise Export (`generateRoutineScript()`):** Outputs live form-aligned `ANCHOR`, `SPLIT`, and Dynamic/Reminder lines using each task's `originalStartTimeMinute` and `originalDurationMinutes` (zero `#` or blank lines) with non-default shorthand tags (`DND=`, `Flex=`, `EndVoice=`, etc.).
- **Diagnostics:** Emits `ConsoleLineDiagnostic` with line numbers and syntax validation messages.

---

### Hardware Telemetry & Services (`app/src/main/java/com/example/service/` & `receiver/`)

#### `AutomationManager.kt`
- **Purpose:** System-level automation coordinator for alarms, DND policy, `USAGE_ALARM`/`STREAM_ALARM` audio telemetry, active preview coordination, and power management.
- **Key Capabilities:**
  - **Single-Earliest `setAlarmClock()` Promotion + Exact Horizon:** Evaluates active tasks across `dayOffset in -1..6` inside `rescheduleAllAlarmsAt()`, collects all `PlannedAlarmItem` entries, and promotes **only the single earliest upcoming alarm** (`earliestAlarmClockMillis` across Start, bounded Delayed DND, and DND-End) to `AlarmManager.setAlarmClock()`, registering all remaining horizon alarms via `setExactAndAllowWhileIdle()`.
  - **Strict Alarm-Stream Voice Helpers:** `configureAlarmTtsAttributes()` (`USAGE_ALARM` + `CONTENT_TYPE_SPEECH`), `createTtsVolumeParams(voiceVolume)` (`STREAM_ALARM` + clamped `0f..1f`), `requestTransientAlarmAudioFocus()`, and `abandonTransientAlarmAudioFocus()`. Always dispatches per-task `task.voiceVolume` cleanly (`EXTRA_VOICE_VOLUME`).
  - **Active Preview Stop Coordinator:** Thread-safe `registerActivePreviewStop()`, `clearActivePreviewStop()`, and `stopActivePreviewVoiceIfPlaying()` invoked immediately when Volume Up/Down is pressed inside `MainActivity` or open modal sheets.
  - **Slot 3 Friday Lockscreen Fidelity:** `buildTaskAlarmsForOccurrence()` applies Friday title, `fridayDurationMinutes`, `fridayVoiceMessage`, and accurate Friday end time while honoring `dndDelayMinutes` (`0–25m`).
  - **Task-Owned DND & Voice Personas:** `setDndMode()`, `reconcileStaleDndState()`, `releaseDndIfHeldByTask()`, `hasZeroDelayFollowUpDndTask()`, plus 12 natural-cadence offline BN/EN `VOICE_PRESETS` (`pitch` `0.88f–1.12f`, `speechRate` `0.86f–1.05f`, `voiceSlotIndex`), quality-sorted `selectOfflineQualityVoice()` matching, and `"com.google.android.tts"` discovery.

#### `RoutineAutomationService.kt`
- **Purpose:** `START_NOT_STICKY` foreground service (`mediaPlayback`) providing silent-channel lockscreen notifications, `USAGE_ALARM` ringtones, haptic pulses, lazy `STREAM_ALARM` self-releasing TTS, instant hardware-button voice stop, and task-owned DND transitions.
- **Key Implementations:**
  - **Strict `STREAM_ALARM` TTS Playback & Lazy Release:** Does NOT allocate `TextToSpeech` in `onCreate()`. Instantiates `TextToSpeech(applicationContext, this)` strictly when `isVoiceEnabled == true`, binds `USAGE_ALARM` + `STREAM_ALARM` with per-task `voiceVolume` (`0.0f..1.0f`) and `AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK`, then immediately calls `releaseTtsEngine()` inside `UtteranceProgressListener.onDone` / `onError` or a `20_000L` (`TTS_SAFETY_TIMEOUT_MS`) watchdog. WakeLocks are capped at `25_000L`.
  - **Zero-Overhead Scoped Hardware-Button Voice Stop:** Registers `ACTION_SCREEN_OFF`, `ACTION_SCREEN_ON`, `VOLUME_CHANGED_ACTION` (`BroadcastReceiver`), and `Settings.System` `ContentObserver` **strictly while active voice playback (`isSpeaking == true`) runs**, unregistering immediately when speech stops or completes (`stopVoicePlaybackOnly()` / `releaseTtsEngine()`). Includes a `200ms` screen-off debounce guard (`HARDWARE_STOP_DEBOUNCE_MS`) and volume-value change check so unrelated broadcasts never misfire; silences **ONLY** active voice (and companion chime) while keeping `isRunning`, active DND (`onDndApplied`), notifications, and future alarms completely untouched. Exposes `ACTION_STOP_VOICE_ONLY` and `isHardwareStopRegisteredForTesting()`.
  - **Silent Channel & `USAGE_ALARM` Ringtone Playback:** Creates `chronos_automation_silent_channel` (`setSound(null, null)`, `enableVibration(false)`, `VISIBILITY_PUBLIC`), playing custom user ringtones on `AudioAttributes.USAGE_ALARM` with `MediaPlayer` fallback.

#### `RoutineAlarmReceiver.kt`
- **Purpose:** `BroadcastReceiver` invoked by `AlarmManager` for `ACTION_START_TASK`, `ACTION_END_TASK`, and `ACTION_APPLY_DND`.
- **Action:** Starts `RoutineAutomationService` on task start and offloads `AutomationManager.rescheduleAllAlarms()`, `handleApplyDnd()`, and `handleEndTask()` onto `CoroutineScope(Dispatchers.Default)` inside `goAsync()`, rejecting stale `ACTION_APPLY_DND` triggers when `EXTRA_TASK_END_MILLIS` has expired.

#### `BootReceiver.kt`
- **Purpose:** System event receiver ensuring schedule persistence across `BOOT_COMPLETED`, `MY_PACKAGE_REPLACED`, `QUICKBOOT_POWERON`, `TIME_SET`, and `TIMEZONE_CHANGED` via `goAsync()` + `CoroutineScope(Dispatchers.Default)`.

---

### UI Layer (`app/src/main/java/com/example/ui/`)

#### `MainActivity.kt`
- **Purpose:** Root `ComponentActivity` configuring edge-to-edge window insets, runtime notification permissions, SAF `OpenDocumentTree` backup folder picker + Backup Conflict AlertDialog, dynamic launcher shortcut `force_delete_uninstall` (`ACTION_FORCE_DELETE_SHORTCUT` -> 5s `ForceDeleteShortcutDialog` -> `Intent.ACTION_DELETE`), One UI bottom navigation (`TIMELINE`, `CONSOLE`, `AUTOMATION`, `SETTINGS`, `TRASH`), Floating Speed-Dial menu, canonical task resolution, Hold/Park Shelf & Engine pending controls wiring, and hardware Volume Up/Down voice stop.

#### `RoutineViewModel.kt`
- **Purpose:** Core ViewModel orchestrating UI state, off-Main-Thread mutex mutations (`Dispatchers.IO` + `Dispatchers.Default`), distinct-sorted `rawScheduleResult` / `scheduleResult`, foreground-only 15s clock ticking, midnight rollover, non-destructive drag & Hold/Park Shelf state (`_parkedTaskIds`, `parkedTasks`, `_pendingDraftTasks`, `pendingImpactDiff`), reliable `recordTaskRating()` / `recordOccurrenceRating()` (reusing stored `taskEndMillis`, clamping end millis when missing, syncing `taskRatingCache` on write rejection, and upserting missing `CompletedTaskOccurrence` snapshots), off-main-thread Earned-Time `analyticsSummaries` (`AnalyticsSessionEntry`, `earnedMinutesExact: Double`, `scheduledMinutes: Int`, `.roundToInt()` display rounding), `navigateToTimeline` control on backup/restore actions, `deleteBackupData()` vault wipe wiring, in-place Engine edits & immediate Trash commits, hardened `purgePermanently`/`emptyTrash`, and full Slot 5 `0m Point Alert` persistence.

#### `OneUiCards.kt` (`ui/components/`)
- **Purpose:** Samsung One UI 8.5 AMOLED timeline cards (`AnchorTaskCard`, `DynamicTaskCard`, `OverflowPoolContainer`, `OverflowTaskRow`) and `TaskCompletionRatingBar`.
- **Key Features:** Displays live `⚡ ${birthDur}m→${durationMinutes}m` auto-flex badges and `↪ ${birthStart}` relocation markers, solid saturated `CircleShape` vector domain pills (`dynamic_task_category_badge_*`), unified 2-step focus rating & re-rating flow (`"Update Focus Rating:"`, `pendingPct` preview -> `"Save ✓"` commit + safe `×` cancel), Source Ghost shadow styling (`alpha = 0.28f` + dashed `CyanAccent` border), midnight `24:00` (`end < 1440`) wrap-aware completion evaluation, and glitch-free drag animations.

#### `ImeFocusHelper.kt`, `TaskModalBottomSheet.kt` & `AnchorEditBottomSheet.kt` (`ui/components/`)
- **Purpose:** Unified Obsidian Studio sheets for creating and editing Single Dynamic Tasks, Fluid Twin pairs, and all 7 Circadian Anchors (including Slot 3 Friday Jumu'ah Dual Mode), paired with `Modifier.bringIntoViewOnFocus()` in `ImeFocusHelper.kt`.
- **Key Features:** Single IME-padded container (`contentWindowInsets = { WindowInsets(0,0,0,0) }`, `imePadding().navigationBarsPadding()`), sticky bottom Save footer outside `verticalScroll`, automatic keyboard-aware bring-into-view scrolling across every `OutlinedTextField` / `BasicTextField`, always-on `0%–100%` per-task voice volume sliders whenever `isVoiceEnabled == true`, strict `USAGE_ALARM`/`STREAM_ALARM` TTS previews via `applicationContext`, solid saturated `CircleShape` vector domain selector & `"Select Routine Domain"` 2-column grid, `"⚡ Auto-flexed to Xm today (Birth duration: Ym preserved)"` hint, `"Born: <time>"` marker, and `0–25m` Auto DND Delay across every mode.

#### `ChronosArchitectureGuideSheet.kt` (`ui/components/`)
- **Purpose:** `"THE CHRONOS GAZETTE"` VOL. XVII (`v2.4`) in-app newspaper broadsheet displaying live anchor status and architectural dispatches I–XIV.

#### `RatingCatchUpBottomSheet.kt` (`ui/components/`)
- **Purpose:** One UI 8.5 Obsidian `ModalBottomSheet` (`rating_catch_up_sheet`) presenting rolling 7-day completed task occurrences grouped by date with solid saturated `CircleShape` vector domain badges, `All`/`Unrated` filter chips, and embedded `TaskCompletionRatingBar` inheriting the unified 2-step edit flow.

#### `TimelineScreen.kt` (`ui/screens/`)
- **Purpose:** Primary circadian timeline screen featuring the pinned top-right frosted obsidian glass countdown capsule above a subtle `48.dp` vertical fade scrim (`OneUiHeader`), Sacred Warm Gold `Fri` day pill highlight, Play-safe SAF `"Select Backup Folder"` `HomeOnboardingCard`, `⭐ 7d Ratings` catch-up pill, 3-button staged confirmation bar with automatic baseline auto-dismiss, Direct Swap center 40% card hover target, Top Drag-to-Hold drop zone + Holding Tray + Parked Commit Guard dialog, corner stopwatch net free-gap pills, and outer-container `PointerEventPass.Initial` drag scheduling.

#### `SettingsScreen.kt` (`ui/screens/`)
- **Features:** Real-time Day `taskRatingHistory` sync; smooth animated Flat-Capped (`StrokeCap.Butt`) Category Donut Dial (`750ms` sweep animation) & animated Category Progress bars (`650ms` track animation) powered by exact Double **Earned Time** (`ScheduledMinutes × RatingPct / 100.0`) and strict `formatAnalyticsDuration()` (`Xh Ym`) across Day, Week, Month, and 3-Month horizons; expandable `CategoryHistoryBreakdown` session lists + `inspected_category_card` earned/scheduled breakdown; 2×2 Pro Metrics Grid (`FOCUS SCORE`, `EARNED TIME`, `RATED SESSIONS`, `CONSISTENCY`); `3-MONTH TRAJECTORY` strip; Category Highlights pill; `⭐ 7d Ratings` catch-up pill; redesigned emoji-free **Voice Persona Studio** with vector icon wells & `"Install Natural Voices"` pill; **3-Mode Task Pause & Vacation Engine**; scroll-gated bottom `"Delete Backup"` protection (`overviewNestedScrollConnection` + `pageNestedScrollConnection` + `delete_backup_locked_hint` + 5s confirm dialog); and in-place floating `pending_edits_header_controls`.

#### `ConsoleTerminalScreen.kt`, `AutomationCenterScreen.kt`, `TrashBinScreen.kt` (`ui/screens/`)
- **Features:** Power-user 540dp Obsidian CLI console with metrics, collapsible error accordion, streamlined **4-chip Quick-Insert Template Row** (`quick_insert_task`, `quick_insert_reminder`, `quick_insert_split`, `quick_insert_anchor`), `v2.4` Form-Aligned Smart CLI grammar guide, ghost autocomplete & lossless concise backup; 3-state Storage Backup Vault in Automation Center (`Restore from Storage`, `Backup to Storage`, `Update Storage`, `Restore & Replace`, `BackupDiffSummary` card, confirmation dialogs staying on Automation tab); 30-day soft-delete Trash Bin.

#### `Color.kt`, `Theme.kt`, `Type.kt` (`ui/theme/`)
- **Purpose:** Centralized Material Design 3 and Samsung One UI 8.5 theme definition with AMOLED Obsidian palette (`#0B0E14`) and `RoutineDomainPalette` (`14` fixed solid saturated `CircleShape` domain styles + `2` anchor styles powered by crisp white `ImageVector` glyphs including custom `StudyingGlassesIcon`).

---

## 3. CORE MATHEMATICAL FORMULAS & INVARIANTS

### 1. Reverse Sleep Math (Slot 1)
$$\text{Bedtime Minute} = \left(\left(\text{Slot 2 Wake Minute} - \text{Sleep Duration Minutes} + 1440\right) \pmod{1440}\right)$$

### 2. Slot 5 Elastic Rubber Buffer
$$\text{Slot 5 Start} = \text{Slot 4 Start} + \text{Slot 4 Duration}$$
$$\text{Slot 5 Duration} = \max\left(\text{Slot 6 Start} - \text{Slot 5 Start}, 15\right)$$

### 3. Communicating Vessels Fluid Twin Balancing & Absorption
For linked twin sessions $S_1$ and $S_2$ with total pool $P$ and per-session safety floors $F_1, F_2 \ge 0$:
$$D_1 + D_2 = P, \quad D_1 \ge \max(1, F_1), \quad D_2 \ge \max(1, F_2)$$
When deleting one twin part via absorption:
$$D_{\text{surviving}} = P, \quad \text{isFluidTwin} = \text{false}, \quad \text{fluidTwinId} = \text{null}, \quad \text{fluidSafetyFloorMinutes} = 0$$

### 4. Collective Fair-Share Compression (Water-Filling) & Birth-Duration Auto-Return
For any task $T$ with birth duration $D_{\text{birth}}(T) = \text{originalDurationMinutes} \text{ or } \text{durationMinutes}$ and flexibility $\phi(T) = \max(\text{toleranceMinutes}, \text{customFlexibilityMinutes}) \in [0, 30]$:
$$D_{\min}(T) = \begin{cases} \operatorname{clamp}(F_T, 1, D_{\text{birth}}(T)) & \text{if } T.\text{isFluidTwin} \\ \operatorname{clamp}\left(D_{\text{birth}}(T) - \phi(T), \; \mathbb{I}[D_{\text{birth}}(T) \ge 15] \cdot 14 + 1, \; D_{\text{birth}}(T)\right) & \text{otherwise} \end{cases}$$
$$\text{Slack}(T) = \max\left(0, \; D_{\text{curr}}(T) - D_{\min}(T)\right)$$
To resolve a deficit $\Delta > 0$ inside an anchor window without starving any single task, `distributeDeficitWaterFilling()` assigns integer reductions proportional to remaining slack:
$$c_i = \left\lfloor \frac{\Delta_{\text{rem}} \cdot s_i}{\sum_j s_j} \right\rfloor$$
distributing remaining 1-minute units by largest fractional remainder (non-priority Tier-1 donors exhausted before High Priority Tier-2 donors). On subsequent unblocked evaluations, $T$ starts from $D_{\text{birth}}(T)$ cleanly (Birth-Duration Auto-Return) so repeated solver passes never double-flex tasks.

### 5. High Priority Anchor Wall & Fluid Twin Same-Gap Exclusion
For any non-twin task where `isHighPriority = true`, its scheduled interval $[t_{\text{start}}, t_{\text{end}}]$ must stay strictly inside the inter-anchor gap enclosing its requested start time:
$$A_{k,\text{end}} + B \le t_{\text{start}} < t_{\text{end}} \le A_{k+1,\text{start}} - B$$
For Fluid Twins, partner sessions $P_1, P_2$ must satisfy $\text{WinKey}(P_1) \neq \text{WinKey}(P_2)$ across scheduling, compaction, and interactive cross-anchor drags.

### 6. Net Free-Time Gap Telemetry (Buffer-Excluded)
For consecutive scheduled tasks $T_i$ and $T_{i+1}$ in `EARLIEST_START` order:
$$B_i = \begin{cases} \operatorname{clamp}(T_i.\text{interTaskBufferMinutes}, 0, 30) & \text{if } T_i.\text{type} = \text{DYNAMIC} \\ 0 & \text{otherwise} \end{cases}$$
$$\text{NetGap}(T_i, T_{i+1}) = \max\left(0, \; T_{i+1}.\text{startTimeMinute} - \left(T_i.\text{startTimeMinute} + T_i.\text{durationMinutes} + B_i\right)\right)$$
Gap pills render exclusively when $\text{NetGap} > 0$.

### 7. Horizontal Scrub Bounds & Drag Priority Invariant
$$\text{ScrubMin} = \max(G_{\text{start}}, A_{\text{start}}), \quad \text{ScrubMax} = \max\left(\text{ScrubMin}, \; \min(G_{\text{end}}, A_{\text{end}}) - (\text{dur}_T + B_T)\right)$$
Manual drag confirmation updates `startTimeMinute` and `originalStartTimeMinute` to the confirmed target time and assigns a monotonic `manualPlacementOrder`.

### 8. Earned Focus Time & Double Summation Invariant
For every completed/logged session $s$ with scheduled duration $D_s \ge 0$ and optional focus rating $r_s \in \{0, 25, 50, 75, 100\}$:
$$\text{EarnedExact}(s) = \begin{cases} D_s \cdot \dfrac{r_s}{100.0} & \text{if } r_s \neq \text{null} \\ 0.0 & \text{if } r_s = \text{null (Unrated)} \end{cases}$$
Exact values sum in IEEE-754 `Double` across sessions, categories, and monthly buckets before calling `.roundToInt()` solely for UI display, formatted strictly via `formatAnalyticsDuration()` as `Xh Ym` (when $\ge 60\text{m}$) or `Ym`. Unrated sessions never contribute to `avgFocusRating`, whereas `0%` sessions contribute `0.0` earned minutes and count as `0` in averages.

---

## 4. PERSISTENCE & OFFLINE VAULT PROTOCOL

1. **Active Storage:** Android `SharedPreferences` (`chronos_routine_prefs`) stores serialized JSON arrays (`originalStartTimeMinute`, `originalDurationMinutes`, `isAutoDeleteEnabled`, `autoDeleteDays`, `autoDeleteExpiresAtMillis`).
2. **Play-Safe SAF SHA-256 Backup Vault:** Mutations sync cleanly to private `<filesDir>/Chronos/chronos_backup.json` and, upon user folder selection via `OpenDocumentTree` (`key_backup_tree_uri`), atomically update `chronos_backup.json` in the chosen folder using v2 SHA-256 verified envelopes.
3. **Zero-Click Reinstallation Recovery & Conflict Check:** `checkAndAutoRestoreVault()` restores fresh installs automatically, while `checkBackupConflict()` detects newer external backups when local state already exists.
4. **Data Retention Policies:** 0m reminders with Task Auto-Delete softly move to Trash upon expiry; Trash items auto-purge after 30 days; rating history rolls over at 90 days.

---

## 5. SUMMARY OF DEPENDENCY & ENVIRONMENT CONSTRAINTS

- **No Remote Backend Required:** Operates 100% locally on device with zero analytics or unused Firebase/Room/Retrofit runtime overhead.
- **Alarm-Stream Audio & Voice:** Uses Android `AudioManager` (`USAGE_ALARM` / `STREAM_ALARM`), `RingtoneManager` / `MediaPlayer`, and lazy self-releasing `TextToSpeech` with zero-overhead hardware-key interruption.
- **Alarms & DND Automation:** Single-earliest `AlarmManager.setAlarmClock()` + `setExactAndAllowWhileIdle()` (`SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM`) and Notification Policy Access (`ACCESS_NOTIFICATION_POLICY`).
- **Secrets:** Managed via Secrets Gradle Plugin through `.env.example`. No API keys are required for core operations.
