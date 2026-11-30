package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.RoutineTask
import com.example.ui.theme.AnchorGradientStart
import com.example.ui.theme.ElasticGradientStart
import com.example.ui.theme.SleepGradientStart
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

/**
 * Editorial Newspaper Architectural Guide Sheet:
 * Broad-sheet journalistic aesthetic featuring traditional masthead, double-hairline rules,
 * authoritative editorial dispatches, real-time anchor slot tables, and typewriter codex.
 * Reflects the precise, 100% factual mathematical and telemetry architecture of Chronos.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChronosArchitectureGuideSheet(
  anchors: List<RoutineTask> = emptyList(),
  onDismiss: () -> Unit,
  modifier: Modifier = Modifier
) {
  val sheetState = rememberModalBottomSheetState(
    skipPartiallyExpanded = true
  )

  // Consume all nested scroll dispatch so vertical scrolling inside the guide never collapses or dismisses the sheet
  val consumeNestedScrollConnection = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset = Offset.Zero
      override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset = available
      override suspend fun onPreFling(available: Velocity): Velocity = Velocity.Zero
      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    sheetGesturesEnabled = false, // CRITICAL: Disables accidental swipe-to-dismiss during vertical text reading
    dragHandle = null,             // Eliminates the gesture-consuming default drag handle
    containerColor = Color(0xFF080A0F), // True AMOLED Obsidian Black
    contentColor = TextPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    @OptIn(ExperimentalFoundationApi::class)
    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
      Column(
        modifier = modifier
          .fillMaxWidth()
          .nestedScroll(consumeNestedScrollConnection)
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 6.dp)
          .padding(bottom = 44.dp)
          .testTag("chronos_architecture_guide_sheet")
      ) {
        // Plain, static, non-draggable visual indicator pill
        Box(
          modifier = Modifier
            .padding(vertical = 12.dp)
            .size(width = 44.dp, height = 4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color.White.copy(alpha = 0.25f))
            .align(Alignment.CenterHorizontally)
        )

        // ==============================================================
        // 1. THE EDITORIAL MASTHEAD (Newspaper Banner Header)
        // ==============================================================
        HorizontalDivider(thickness = 2.dp, color = Color(0xFF3B82F6)) // Cobalt Blue Rule
        Spacer(modifier = Modifier.height(3.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1F2637)) // Hairline Inner Rule
        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(38.dp).testTag("dismiss_guide_button")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = TextPrimary
            )
          }
          Spacer(modifier = Modifier.width(8.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "THE CHRONOS GAZETTE",
              fontSize = 22.sp,
              fontWeight = FontWeight.Black,
              fontFamily = FontFamily.Serif,
              letterSpacing = 1.5.sp,
              color = Color(0xFFF8FAFC)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "VOL. XVII • OFFICIAL ARCHITECTURAL SPECIFICATION (v2.4)",
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold,
              fontFamily = FontFamily.Monospace,
              letterSpacing = 0.5.sp,
              color = Color(0xFF94A3B8)
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1F2637))
        Spacer(modifier = Modifier.height(3.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1F2637))

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 2. FRONT PAGE HEADLINE & LEAD EDITORIAL
        // ==============================================================
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
            .border(BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.4f)), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = "SYSTEM BLUEPRINT: DETERMINISTIC ENGINE",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF60A5FA)
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = "THE SEVEN IMMUTABLE PILLARS OF CIRCADIAN EQUILIBRIUM",
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = FontFamily.Serif,
          lineHeight = 26.sp,
          color = Color(0xFFF1F5F9)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "An authoritative engineering specification on zero-encroachment anchors, 0m point-alert reminders, reverse sleep math, elastic buffers, hydraulic Fluid Twins, Human-Level water-filling compression, Direct Swap & Hold/Park Shelf drag choreography, AutomaticZenRule system DND labeling, Alarm-stream TTS with hardware-button stop, Play-safe SAF 3-state Storage Backup Vault confirmation UX, Terminal Key=Value tag parity, and 90-day Pro Analytics.",
          fontSize = 12.sp,
          fontStyle = FontStyle.Italic,
          color = Color(0xFF94A3B8),
          lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 3. EDITORIAL DISPATCH I: THE 7 IMMUTABLE ANCHORS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH I",
          title = "The 7 Immutable Anchors",
          lead = "Zero-Encroachment Daily Circadian Foundations",
          icon = Icons.Default.Lock,
          accentColor = AnchorGradientStart
        ) {
          Text(
            text = "Chronos is structured upon seven immutable pillars that govern human circadian biology. Dynamic routine tasks will never overwrite, compress, or shift these hard boundaries under any scheduling operation.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )

          Spacer(modifier = Modifier.height(12.dp))

          val anchor1 = anchors.find { it.slotNumber == 1 }
          val anchor2 = anchors.find { it.slotNumber == 2 }
          val anchor3 = anchors.find { it.slotNumber == 3 }
          val anchor4 = anchors.find { it.slotNumber == 4 }
          val anchor5 = anchors.find { it.slotNumber == 5 }
          val anchor6 = anchors.find { it.slotNumber == 6 }
          val anchor7 = anchors.find { it.slotNumber == 7 }

          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NewspaperAnchorRow(
              slot = 1,
              task = anchor1,
              defaultTitle = "Sleep",
              role = "11:00 PM (360m / 6h) • Reverse modulo math ((Slot 2 - Sleep + 1440) % 1440) derived backwards from Slot 2 wake time. DND active (0m delay).",
              accent = SleepGradientStart
            )
            NewspaperAnchorRow(
              slot = 2,
              task = anchor2,
              defaultTitle = "Fajr",
              role = "05:00 AM (35m) • Morning metabolic baseline & wakefulness anchor. 8m delayed DND timer. Voice: 'ফজরের সময় হয়েছে।'",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 3,
              task = anchor3,
              defaultTitle = "Dhuhr",
              role = "01:15 PM (35m) • Midday focus boundary (8m DND delay). Features Friday Jumu'ah Dual Mode (12:30 PM, 120m, honoring your 0–25m DND delay).",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 4,
              task = anchor4,
              defaultTitle = "Asr",
              role = "04:30 PM (25m) • Afternoon reset anchor defining the upper boundary of Slot 5 (10m DND delay). Voice: 'আসরের সময় হয়েছে।'",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 5,
              task = anchor5,
              defaultTitle = "Break",
              role = "04:55 PM → 06:00 PM (65m) • Accordion rubber buffer spanning Slot 4 End to Slot 6 Start with a strict 15m safety floor, 7-day recurrence selector, and customizable 0–25m DND delay.",
              accent = ElasticGradientStart
            )
            NewspaperAnchorRow(
              slot = 6,
              task = anchor6,
              defaultTitle = "Maghrib",
              role = "06:00 PM (30m) • Evening decompression threshold marking transition to family time (5m DND delay). Voice: 'মাগরিবের সময় হয়েছে।'",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 7,
              task = anchor7,
              defaultTitle = "Isha",
              role = "08:00 PM (35m) • Melatonin onset preparation and pre-sleep sanctuary (10m DND delay). Voice: 'এশার সময় হয়েছে।'",
              accent = AnchorGradientStart
            )
          }

          Spacer(modifier = Modifier.height(10.dp))

          Text(
            text = "All 7 Anchors—including Slot 1 (Sleep 0m–12h) and Slot 5 (Auto-Span or 0m Point Alert)—support 0m Alert-Only mode as well as configurable 0–25m Auto DND Delay timers for timed blocks.",
            color = TextTertiary,
            fontSize = 11.sp,
            lineHeight = 15.sp
          )

          Spacer(modifier = Modifier.height(12.dp))

          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .border(BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.4f)), RoundedCornerShape(10.dp)),
            color = Color(0xFF10B981).copy(alpha = 0.08f)
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                text = "🕌 Slot 3 Friday Jumu'ah Dual Mode",
                color = Color(0xFF34D399),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                fontFamily = FontFamily.Serif
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "On Fridays, the Timeline selector highlights Fri in Sacred Warm Gold (#D4A843 / #FDE68A) and Slot 3 seamlessly switches into dedicated Jumu'ah mode without altering Saturday–Thursday schedules:\n" +
                  "• Dedicated Time Window: Starts at 12:30 PM with an expanded duration of 2 hours (120m) and renders the accurate Friday duration on lock-screen notifications.\n" +
                  "• Autonomous Start & End Voice Annunciation: Decoupled Friday start ('জুমার সময় হয়েছে।') and optional Friday end-of-task voice prompt with audio ducking, while strictly honoring the user's configured DND delay (0–25m).\n" +
                  "• Dynamic Non-Encroachment: Friday dynamic tasks automatically conform around the extended Jumu'ah window with zero manual rescheduling.",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp,
                lineHeight = 15.sp
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 4. EDITORIAL DISPATCH II: SLOT 5 ACCORDION BUFFER
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH II",
          title = "Slot 5: Accordion Elastic Buffer",
          lead = "Self-Balancing Mathematical Shock Absorber, Ringtone & Day Recurrence",
          icon = Icons.Default.Shield,
          accentColor = ElasticGradientStart
        ) {
          Text(
            text = "Slot 5 operates either as an elastic accordion buffer bridging Slot 4 (Asr End) to Slot 6 (Maghrib Start) or as a non-blocking 0m Point Alert reminder:\n\n" +
              "• Auto-Span Elastic Mode: When Slot 4 or Slot 6 shifts, Slot 5 automatically stretches or contracts while maintaining its 15m protected safety floor.\n" +
              "• 0m Point Alert Mode: Fires a transient voice/sound/haptic cue at Slot 4 End while leaving the entire Slot 4 → Slot 6 gap 100% open for dynamic tasks and disengaging Auto DND & End Voice.\n" +
              "• Full Hardware Alert Persistence & Weekly Recurrence: Slot 5 persists custom ringtones, sound alert & voice toggles, voice volume, haptic pulse, and 0–25m Auto DND Delay alongside its granular 7-day recurrence selector (Saturday–Friday, including NONE).",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 5. EDITORIAL DISPATCH III: FLUID TWINS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH III",
          title = "Fluid Twins: Communicating Vessels",
          lead = "Hydraulic Two-Session Duration Pooling",
          icon = Icons.AutoMirrored.Filled.CallSplit,
          accentColor = Color(0xFF8B5CF6)
        ) {
          Text(
            text = "Fluid Twins link two separate routine sessions (such as Morning Architecture and Afternoon Review) under a unified total duration pool:\n\n" +
              "• Communicating Vessels: Adding time to Session A proportionally contracts Session B while maintaining total pool integrity (P = D1 + D2), supporting pools from 2m up to 12h (including <45m short sprints).\n" +
              "• Per-Session Safety Floors: Each twin part supports an optional custom safety floor (fluidSafetyFloorMinutes, 0 = unconstrained down to 1m) while strictly respecting immovable anchor walls and per-part rest buffers.\n" +
              "• Surplus Flow & Absorption: If one session is compressed by an anchor boundary, surplus minutes flow to its twin partner; deleting one part lets you Delete Both or Absorb its pool cleanly into a standalone task.\n" +
              "• Autonomous Telemetry: Each twin session maintains independent voice toggles, speech messages, and always-on 0%–100% per-session volume sliders alongside shared alerts, category, flexibility, buffer, and DND rules.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 6. EDITORIAL DISPATCH IV: HIGH PRIORITY FENCE & FLEXIBILITY
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH IV",
          title = "High Priority Fence & Custom Flexibility",
          lead = "Anti-Jumping Anchor Wall Bounds & Rest Buffers",
          icon = Icons.Default.Security,
          accentColor = Color(0xFFEC4899)
        ) {
          Text(
            text = "Chronos introduces rigid compartmentalization rules to prevent timetable drift:\n\n" +
              "• High Priority Anchor Wall Fence: When marked High Priority (isHighPriority = true), a task is strictly confined to the inter-anchor gap enclosing its preferred start time. If space is insufficient, it moves to the Overflow Pool rather than jumping across anchor walls into unrelated time zones.\n" +
              "• Birth-Time Auto-Return: Displaced dynamic and Fluid Twin tasks preserve their original birth start time and automatically snap back to their preferred slot once blocking tasks are removed or paused.\n" +
              "• Custom Flexibility (0 to 30m): User-defined tolerance margin allows tasks to gently compress their duration to fit into tight circadian gaps without overflowing.\n" +
              "• Inter-Task Rest Buffer (0 to 30m, default 0m): Enforces an optional per-task cognitive cool-down buffer after scheduled tasks.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 7. EDITORIAL DISPATCH V: TASK PAUSE & VACATION ENGINE
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH V",
          title = "3-Mode Task Pause & Vacation Engine",
          lead = "Temporary Routine Suspension without Data Loss",
          icon = Icons.Default.PauseCircle,
          accentColor = Color(0xFFF59E0B)
        ) {
          Text(
            text = "In the Engine tab (Routine Tasks Overview), Chronos defaults to All Days inside a bounded nested-scroll card (420dp max height with fade scrims, cyan scrollbar, and Expand All toggle) alongside a streamlined filter bar (All, Anchors, Dynamic, Reminders, plus conditional Twins and Paused chips), uniform 32.dp Edit/Pause controls, and in-place pending confirmation controls (keeping you in Engine during edits and committing deletions straight to Trash):\n\n" +
              "• Pause for Today Only / N Days / Indefinitely: Suspend any Anchor, Dynamic Task, or 0m Reminder without losing birth schedules; pausing liberates 100% of the scheduled interval.\n" +
              "• 0m Task Auto-Delete: 0m Fixed Reminders support an opt-in Auto-Delete countdown (1–365 days, default 7) that softly moves expired reminders into the Trash Bin on startup or foreground resume.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 8. EDITORIAL DISPATCH VI: HARDWARE TELEMETRY & UNINSTALL-PROOF VAULT
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH VI",
          title = "Hardware Telemetry & Uninstall-Proof Backup Vault",
          lead = "AlarmClock Engine, SHA-256 Documents/Chronos Vault & Auto-Recovery",
          icon = Icons.Default.Security,
          accentColor = Color(0xFF10B981)
        ) {
          Text(
            text = "Engineered specifically for zero-lag 4GB RAM reliability, aggressive OEM sleep immunity, and seamless Android 7–16 reinstall survival:\n\n" +
              "• Single-Earliest setAlarmClock() Promotion + 7-Day Horizon: Only the single earliest upcoming alarm across Start, bounded Delayed DND (delay < duration), and DND-End uses AlarmManager.setAlarmClock() to pierce Deep Doze; remaining alarms across dayOffset -1..6 register cleanly via setExactAndAllowWhileIdle().\n" +
              "• Silent Notification Channel & USAGE_ALARM Playback: Foreground banners run on chronos_automation_silent_channel (setSound(null, null), enableVibration(false)) to eliminate double chimes, while custom user ringtones play via AudioAttributes.USAGE_ALARM with MediaPlayer fallback.\n" +
              "• Lazy Self-Releasing TTS & 25s WakeLock Cap: TextToSpeech(applicationContext) initializes strictly when isVoiceEnabled == true and stops/shuts down immediately on completion or 20s safety timeout.\n" +
              "• Play-Safe SAF 3-State Backup Vault: Uses Android Storage Access Framework (OpenDocumentTree via 'Select Backup Folder') with persisted read/write URI permissions to atomically sync a versioned SHA-256 verified chronos_backup.json envelope alongside a private mirror (including 90-day completion history), dynamically switching between Restore from Storage, Backup to Storage, and Update Storage / Restore & Replace with diff-summary confirmation dialogs while keeping you in Automation Center.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 9. EDITORIAL DISPATCH VII: THE BULK TERMINAL CODEX
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH VII",
          title = "The Monospace Pipe Syntax Codex",
          lead = "Power-User Command Line Grammar & Ghost Prediction",
          icon = Icons.Default.Code,
          accentColor = Color(0xFF06B6D4)
        ) {
          Text(
            text = "The Bulk Terminal Console accepts clean, pipe-separated directives for rapid bulk scheduling without repetitive UI clicks:",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )

          Spacer(modifier = Modifier.height(8.dp))

          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp)),
            color = Color(0xFF121620)
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                text = "1. TASK: Title | [Priority] | Category | Start(9 AM / 09:00) | [Dur(45 / 1.20 / 1h 30m / 0m)] | [Voice] | [EndVoice] | [Days] | [Tags...]",
                color = Color(0xFF34D399),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "2. SPLIT | [Pool] | P1Title | P1Start | [P1Dur|auto] | [P1Voice] | P2Title | P2Start | [P2Dur|auto] | [P2Voice] | Category | Days | [Tags...]",
                color = Color(0xFF38BDF8),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
              Text(
                text = "3. ANCHOR | Slot(1-7) | Title | Start | [Dur(0=Alert)] | [Voice] | [EndVoice] | [Days(or NONE)] | [FriTitle=... | FriStart=... | FriDur=... | Tags...]",
                color = Color(0xFF06B6D4),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
              )
              Spacer(modifier = Modifier.height(8.dp))
              Text(
                text = "Example:\nDeep Work | Priority | work | 9:30 AM | 1.30 | Focus starting now | Mon,Wed,Fri | DND=5 | Flex=15 | Haptic=Y\nDrink Water | general | 8 AM | 0m | Hydrate now | AutoDelete=7\nSPLIT | 120 | Study A | 7 AM | auto | Go A | Study B | 3 PM | auto | Go B | studying | ALL | DND=5",
                color = Color(0xFFE2E8F0),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.sp
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          Text(
            text = "Smart Terminal v2.4 Parity: Accepts 12h/24h times, flexible durations (45, 45m, 1h 30m, strict 2-digit 1.20), optional shorthand tags (DND=5, Flex=15, Rest=5, Alert=Y, Vol=90, EndVoice=..., End=..., Del=14, Haptic=N, Pause=), standalone weekdays, lossless concise Backup export, and full backward compatibility with legacy TWIN/DYNAMIC scripts.",
            color = TextTertiary,
            fontSize = 11.sp,
            lineHeight = 15.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 10. EDITORIAL DISPATCH VIII: QUANTIFIED SELF & VISUAL ANALYTICS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH VIII",
          title = "Quantified Self & Visual Analytics",
          lead = "Deterministic Focus Metrics & Circadian Dial",
          icon = Icons.Default.Star,
          accentColor = Color(0xFFF59E0B)
        ) {
          Text(
            text = "Chronos incorporates a high-fidelity quantitative tracking engine to audit daily productivity, cognitive energy, and execution fidelity:",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )

          Spacer(modifier = Modifier.height(10.dp))

          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp)),
            color = Color(0xFF0F141E)
          ) {
            Column(modifier = Modifier.padding(12.dp)) {
              Text(
                text = "⭐ 24h Editable + 7-Day Single-Rate Locked Focus Ratings & Catch-Up",
                color = Color(0xFFFBBF24),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Upon task completion, Chronos records an immutable completion snapshot and offers a unified 2-step focus rating from [0%] to [100%] in 25% increments. Within 24 hours of completion, editing an existing score uses the same deliberate 2-step confirmation flow (first tap previews [Save ✓], switching pills updates selection, second tap commits and syncs charts immediately, with safe [×] cancel). Between 24 hours and 7 days, missed sessions remain available in the 7-Day Focus Catch-Up Sheet for one final save that permanently locks with a 🔒 badge.",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp,
                lineHeight = 15.sp
              )

              Spacer(modifier = Modifier.height(10.dp))

              Text(
                text = "🍩 24-Hour Circular Donut Dial & Smooth Transitions",
                color = Color(0xFF60A5FA),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "In Settings Analytics, the Circular Donut Chart renders smoothly animated flat-capped vector slices across Day (circadian + earned breakdown) and Week/Month/3-Month modes with touch-to-inspect cards showing exact earned vs. scheduled hours and per-session focus breakdowns.",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp,
                lineHeight = 15.sp
              )

              Spacer(modifier = Modifier.height(10.dp))

              Text(
                text = "📈 Earned-Time Analytics & 90-Day Pro History",
                color = Color(0xFFA78BFA),
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
              )
              Spacer(modifier = Modifier.height(4.dp))
              Text(
                text = "Earned Focus Time computes exact Double precision across sessions (ScheduledMinutes × RatingPct / 100.0) with unrated tasks counting 0m earned until scored, rounded only at display time and formatted as Xh Ym. Surfaces a 2×2 Pro Metrics Grid (Focus Score + delta, Earned Time, Rated Sessions, Consistency), animated Category Progress bars, and expandable per-session history lists.",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp,
                lineHeight = 15.sp
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 11. EDITORIAL DISPATCH IX: LAUNCHER-GRADE DRAG SCHEDULING
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH IX",
          title = "Launcher-Grade Drag Scheduling & Impact Diff",
          lead = "Outer-Container Gesture Tracking, Dual Shadows & Non-Destructive Preview",
          icon = Icons.Default.SwapVert,
          accentColor = Color(0xFF38BDF8)
        ) {
          Text(
            text = "Dynamic tasks and Anchors support unified non-destructive previews while timeline items scrub at 60/120 FPS:\n\n" +
              "• Horizontal Speed-Sensitive Scrubbing & 0m Fixed Reminders: Drag left/right to glide start times minute-by-minute within open surrounding bounds; 0m Fixed Reminders float inside open gaps without blocking time blocks or inventing fake free gaps, and scrub cleanly across the 24-Hour Cycle Map.\n" +
              "• Vertical Reordering & Auto-Scroll: Outer-container PointerEventPass.Initial tracking drives an elevated overlay card and frame-rate-independent withFrameNanos edge auto-scroll, gliding neighbors cleanly via Modifier.animateItem with zero LazyColumn flicker.\n" +
              "• Dual Shadow Choreography, Direct Swap & Hold/Park Shelf: Leaves a dimmed dashed Source Shadow (alpha = 0.28) at origin while opening a Destination Drop Shadow with ±8dp anti-ping-pong hysteresis. Hovering the center 40% of another timed card triggers Smart Direct Swap (exchanging both positions, including High Priority cross-anchor swaps when capacity permits, while enforcing Twin Same-Gap Partner Exclusion). Dragging up to the top 'Drop here to Hold / Park' zone parks a task temporarily in the Holding Tray (Auto-Place, Pick Time, or Restore Original Position) with a Commit Guard before saving.\n" +
              "• Anchor Fencing & Same-Gap Partner Exclusion: Non-twin High Priority tasks clamp safely at enclosing Anchor Walls for gap-insertion drags; Fluid Twin sessions can drag freely across anchors into unoccupied windows while enforcing Same-Gap Partner Exclusion if their active twin partner already occupies that gap; Normal tasks swap, cross anchors, or cascade smoothly via manualPlacementOrder.\n" +
              "• Unified Anchor & Dynamic Confirmation Bar: Anchor modal edits, Anchor quick adjustments, Compact, Auto-Fit, Smart Auto-Place, and drag edits all enter a single preview pipeline surfaced in the sticky top-right bar ([History] diffing both Anchors and Dynamic tasks, [Check] Apply, [Close] Discard).",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 12. EDITORIAL DISPATCH X: COUNTDOWN & GAP TELEMETRY
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH X",
          title = "Sticky Glass Countdown & Net Gap Telemetry",
          lead = "Pinned Top-Right Awareness & Buffer-Excluded Gap Pills",
          icon = Icons.Outlined.Timer,
          accentColor = Color(0xFF818CF8)
        ) {
          Text(
            text = "Real-time free space and upcoming boundary telemetry stay scannable without extra cards:\n\n" +
              "• Sticky Top-Right Obsidian Glass Capsule: Opposite the Chronos masthead and pinned above a 48.dp vertical fade scrim while scrolling, a frosted capsule ticks down to the next scheduled task or anchor—wrapping smoothly past midnight to tomorrow's earliest slot.\n" +
              "• Corner Stopwatch Gap Pills: Under Earliest Start sorting, sleek right-aligned dark obsidian capsules display exact net open intervals between tasks (excluding reserved interTaskBufferMinutes via computeNetFreeGapMinutes), hiding automatically whenever net gap ≤ 0m.\n" +
              "• Live Scrub Telemetry: While scrubbing a task horizontally, neighboring corner gap pills recalculate live frame-by-frame (3m → 2m → 1m → hidden at 0m) so tight fits are visible before you lift your finger.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 13. EDITORIAL DISPATCH XI: HUMAN-LEVEL SMART SOLVER
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH XI",
          title = "Human-Level Smart Solver & Birth Auto-Return",
          lead = "O(N log N) Two-Tier Elastic Rescue & Largest-Remainder Water-Filling",
          icon = Icons.Default.Star,
          accentColor = Color(0xFF22D3EE)
        ) {
          Text(
            text = "Bounded for instant < 3–5ms deterministic scheduling on 4GB RAM hardware:\n\n" +
              "• Multi-Pass Deep Rescue Engine: Pass 1 places tasks at full birth duration (originalDurationMinutes). When blocked, Pass 2/3/4 execute Cross-Anchor Migration, 1–5m Micro-Deficit Borrowing, Collective Fair-Share Water-Filling, Fluid Twin Pool Re-Balancing (P = D1 + D2), Intra-Window Fenced High Priority Shifts, and Bounded 2-Hop Cascading Migrations (≤ 3 hops).\n" +
              "• Birth-Duration Auto-Return & Smart Auto-Place: Canonical originalDurationMinutes persists across JSON vault, Console CLI, Task Studio modals, and previews—snapping flexed tasks back automatically once blockers clear—while overflowing tasks surface a 1-tap Smart Auto-Place preview into verified open gaps.\n" +
              "• Live Telemetry Badges & Duration Formatting: Timeline and Overview cards render compact 'Xh Ym' durations ≥ 60m, ⚡ flex badges, ↪ relocation markers, and 0m Fixed Reminder alert badges.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 14. EDITORIAL DISPATCH XII: ALARM-STREAM VOICE & HARDWARE STOP
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH XII",
          title = "Alarm-Stream Voice & Hardware-Button Stop",
          lead = "Start/End Spoken Prompts, Queued Synthesis & Instant Mute",
          icon = Icons.Default.Security,
          accentColor = Color(0xFF10B981)
        ) {
          Text(
            text = "Spoken announcements bypass muted Media channels, support sequential end-task prompts, and silence on instinct:\n\n" +
              "• Strict USAGE_ALARM / STREAM_ALARM Routing: Live RoutineAutomationService TTS and all previews bind AudioAttributes.USAGE_ALARM + CONTENT_TYPE_SPEECH with AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK, speaking non-blank start and optional end-of-task prompts (with Friday Slot 3 end prompts isolated from Sat–Thu).\n" +
              "• Queued Sequential Speech & Transient 0m Reminders: Back-to-back task transitions queue end-of-task prompts cleanly alongside incoming start announcements without clipping, while 0m Fixed Reminders fire a transient alert and voice cue without hijacking active task banners or DND.\n" +
              "• Instant Power & Volume-Key Stop: Pressing Power (ACTION_SCREEN_ON/OFF with 200ms guard) or Volume Up/Down silences and clears active/queued voice playback while keeping Task-Owned DND, notifications, and future alarms intact with zero idle overhead.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 15. EDITORIAL DISPATCH XIII: EARNED-TIME & SCROLL-GATED ENGINE
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH XIII",
          title = "Earned-Time Telemetry & Scroll-Gated Vault Guard",
          lead = "Exact Double Summation, Animated Charts & Accidental-Delete Protection",
          icon = Icons.Default.Star,
          accentColor = Color(0xFFF59E0B)
        ) {
          Text(
            text = "v2.4 unifies focus scoring with real-time earned productivity telemetry and protects destructive backup erasure behind intentional gesture physics:\n\n" +
              "• Real-Time 2-Step Rating Sync: Re-rating any completed task reuses exact completion window timestamps cleanly and updates Timeline, Catch-Up, Donut slices, Category Bars, and Pro KPIs instantaneously.\n" +
              "• Smooth 60/120 FPS Chart Transitions: Both Category Donut sweeps (750ms ease-out) and Category Progress tracks (650ms ease-out) animate smoothly across Day, Week, Month, and 3-Month range switches.\n" +
              "• Scroll-Gated Delete Backup Card: Hidden by default behind a subtle pull-down hint; requires scrolling to the bottom and pulling down deliberately past the edge to reveal the 5-second Delete Backup confirmation card, re-locking automatically when scrolling upward.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 16. EDITORIAL DISPATCH XIV: SMART IME & FOCUS-AWARE MODALS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "DISPATCH XIV",
          title = "Smart IME Keyboard Handling & Sticky Studio Actions",
          lead = "WindowInsets.ime Clearance, Auto-Scroll Focus & Pinned Save CTA",
          icon = Icons.Default.Tune,
          accentColor = Color(0xFFA78BFA)
        ) {
          Text(
            text = "Task Studio, Split Twin cards, and Circadian Anchor sheets stay effortless to edit even on compact screens:\n\n" +
              "• Automatic Focus Bring-Into-View: Every OutlinedTextField and numeric input observes live IME keyboard elevation and scrolls smoothly into view with generous bottom clearance so the cursor is never covered.\n" +
              "• Sticky Bottom Save Footer: Primary Save actions remain pinned in a crisp Obsidian footer bar above the keyboard while the form body scrolls smoothly inside a single IME-padded container.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 17.sp
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ==============================================================
        // 17. EDITORIAL COLOPHON (Footer)
        // ==============================================================
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "PRINTED & COMPILED OFFLINE FOR SAMSUNG GALAXY A24 (SM-A245N) • HELIO G99 ENGINE\nCHRONOS DETERMINISTIC TIME SYSTEM v2.4 • 100% PRIVATE • ZERO ANALYTICS",
          fontSize = 9.sp,
          fontFamily = FontFamily.Monospace,
          color = Color(0xFF64748B),
          textAlign = TextAlign.Center,
          lineHeight = 13.sp,
          modifier = Modifier.fillMaxWidth()
        )
      }
    }
  }
}

@Composable
private fun EditorialArticleCard(
  dispatchNumber: String,
  title: String,
  lead: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accentColor: Color,
  content: @Composable () -> Unit
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(16.dp)),
    color = Color(0xFF121620)
  ) {
    Column(
      modifier = Modifier
        .animateContentSize()
        .padding(16.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = dispatchNumber,
          fontSize = 10.sp,
          fontWeight = FontWeight.Black,
          fontFamily = FontFamily.Monospace,
          letterSpacing = 1.sp,
          color = accentColor
        )

        Box(
          modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = 0.15f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(15.dp)
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))

      Text(
        text = title,
        color = Color(0xFFF1F5F9),
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = FontFamily.Serif
      )

      Text(
        text = lead,
        color = Color(0xFF94A3B8),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
      )

      Spacer(modifier = Modifier.height(10.dp))
      HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
      Spacer(modifier = Modifier.height(10.dp))

      content()
    }
  }
}

@Composable
private fun NewspaperAnchorRow(
  slot: Int,
  task: RoutineTask?,
  defaultTitle: String,
  role: String,
  accent: Color
) {
  val title = task?.title ?: defaultTitle
  val timeInfo = task?.let { "${it.formattedStartTime} → ${it.formattedEndTime} (${it.formattedDuration})" } ?: ""

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(10.dp))
      .border(BorderStroke(1.dp, Color(0xFF1E293B)), RoundedCornerShape(10.dp)),
    color = Color(0xFF0F141E)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      Box(
        modifier = Modifier
          .size(26.dp)
          .clip(CircleShape)
          .background(accent),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = if (slot == 1) "🌙" else if (slot == 5) "🛡️" else "$slot",
          color = Color.White,
          fontSize = 10.sp,
          fontWeight = FontWeight.Bold
        )
      }

      Spacer(modifier = Modifier.width(10.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Slot $slot: $title",
            color = Color(0xFFF8FAFC),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
          )
          if (timeInfo.isNotBlank()) {
            Text(
              text = timeInfo,
              color = Color(0xFFA5B4FC),
              fontFamily = FontFamily.Monospace,
              fontSize = 9.sp,
              fontWeight = FontWeight.Bold
            )
          }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = role,
          color = Color(0xFF94A3B8),
          fontSize = 10.sp,
          lineHeight = 14.sp
        )
      }
    }
  }
}
