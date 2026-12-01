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
              text = "VOL. XVIII • CHRONOS USER GUIDE (v2.6)",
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
        // 2. FRONT PAGE HEADLINE & LEAD SUMMARY
        // ==============================================================
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF3B82F6).copy(alpha = 0.15f))
            .border(BorderStroke(1.dp, Color(0xFF3B82F6).copy(alpha = 0.4f)), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = "QUICK START GUIDE",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace,
            color = Color(0xFF60A5FA)
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = "YOUR DAILY SCHEDULE AT A GLANCE",
          fontSize = 20.sp,
          fontWeight = FontWeight.Bold,
          fontFamily = FontFamily.Serif,
          lineHeight = 26.sp,
          color = Color(0xFFF1F5F9)
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
          text = "A concise guide to setting fixed daily anchors, fitting flexible tasks around them, managing alerts and focus ratings, and editing routines in bulk.",
          fontSize = 12.sp,
          fontStyle = FontStyle.Italic,
          color = Color(0xFF94A3B8),
          lineHeight = 17.sp
        )

        Spacer(modifier = Modifier.height(18.dp))
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 3. SECTION 1: THE 7 DAILY ANCHORS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 01",
          title = "The 7 Daily Anchors",
          lead = "Fixed daily checkpoints that organize your day",
          icon = Icons.Default.Lock,
          accentColor = AnchorGradientStart
        ) {
          Text(
            text = "• All 7 slots share the unified Anchor category and never get pushed aside by regular tasks.\n" +
              "• Slot 1 (Sleep) calculates your bedtime backwards from Slot 2's wake-up time.\n" +
              "• Slot 3 includes a separate Friday Jumu'ah schedule without changing Saturday–Thursday.\n" +
              "• Slot 5 (Break) always auto-spans the gap between Slot 4's end and Slot 6's start (at least 15m).",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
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
              role = "Sleep target • Bedtime adjusts automatically from Slot 2's start time.",
              accent = SleepGradientStart
            )
            NewspaperAnchorRow(
              slot = 2,
              task = anchor2,
              defaultTitle = "Fajr",
              role = "Morning anchor • Sets your wake-up baseline for Slot 1.",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 3,
              task = anchor3,
              defaultTitle = "Dhuhr",
              role = "Midday anchor • Includes an independent Friday Jumu'ah schedule.",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 4,
              task = anchor4,
              defaultTitle = "Asr",
              role = "Afternoon anchor • Marks the start boundary for Slot 5.",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 5,
              task = anchor5,
              defaultTitle = "Break",
              role = "Auto-span break • Automatically fills the space between Slot 4 and Slot 6.",
              accent = ElasticGradientStart
            )
            NewspaperAnchorRow(
              slot = 6,
              task = anchor6,
              defaultTitle = "Maghrib",
              role = "Evening anchor • Marks the end boundary for Slot 5.",
              accent = AnchorGradientStart
            )
            NewspaperAnchorRow(
              slot = 7,
              task = anchor7,
              defaultTitle = "Isha",
              role = "Night anchor • Prepares your evening wind-down before sleep.",
              accent = AnchorGradientStart
            )
          }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 4. SECTION 2: TASKS, REMINDERS & SPLIT SESSIONS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 02",
          title = "Tasks, 0m Reminders & Fluid Splits",
          lead = "Flexible scheduling for work, habits, and quick alerts",
          icon = Icons.AutoMirrored.Filled.CallSplit,
          accentColor = Color(0xFF8B5CF6)
        ) {
          Text(
            text = "• Timed Tasks & Priority: Normal tasks adapt smoothly into open gaps. Priority tasks stay strictly inside their chosen anchor window and show in Overflow if that window is full.\n" +
              "• Flexibility & Rest Buffer: Add 0–30m flexibility so tight tasks can shorten slightly to fit, plus an optional 0–30m rest gap afterward.\n" +
              "• 0m Reminders: Zero-duration tasks trigger a quick alert at their exact time without blocking the timeline, and can optionally auto-delete after 1–365 days.\n" +
              "• Fluid Split Twins: Link two sessions under one shared time pool so expanding one session trims the other while respecting each part's safety floor.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 5. SECTION 3: DRAG SCHEDULING & PAUSE CONTROLS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 03",
          title = "Timeline Gestures & Routine Controls",
          lead = "Move, swap, park, or pause tasks effortlessly",
          icon = Icons.Default.SwapVert,
          accentColor = Color(0xFF38BDF8)
        ) {
          Text(
            text = "• Sideways Time Scrub: Drag a task card left or right to slide its start time minute-by-minute while live gap pills show remaining free time.\n" +
              "• Drag to Reorder or Swap: Drag vertically to move a task, or hover over the center of another timed card to swap both slots.\n" +
              "• Hold / Park Shelf: Drop any task into the top Hold tray to set it aside temporarily, then auto-place or restore it later.\n" +
              "• Preview & 3-Mode Pause: Schedule changes enter a preview bar before saving. In Engine, pause any task for Today, N Days, or Indefinitely without deleting it.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 6. SECTION 4: ALERTS, DND & FOCUS ANALYTICS
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 04",
          title = "Voice Alerts, Auto DND & Focus Analytics",
          lead = "Reliable reminders and progress tracking",
          icon = Icons.Default.Star,
          accentColor = Color(0xFFF59E0B)
        ) {
          Text(
            text = "• Start & End Voice Prompts: Tasks and anchors can speak custom start and ending voice messages on the alarm channel even if media volume is muted.\n" +
              "• Instant Hardware Mute: Press the Power button or Volume keys anytime to silence active voice playback immediately.\n" +
              "• Auto Do Not Disturb: Timed tasks and anchors can enable DND automatically on start (or after a 0–25m delay) and release it when the session ends.\n" +
              "• Focus Ratings & 90-Day Analytics: Rate completed sessions from 0% to 100% (editable for 24h, catch-up for 7 days) to track earned hours and category trends in Settings.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(18.dp))

        // ==============================================================
        // 7. SECTION 5: BULK TERMINAL & STORAGE BACKUP
        // ==============================================================
        EditorialArticleCard(
          dispatchNumber = "SECTION 05",
          title = "Bulk Terminal & Storage Backup",
          lead = "Tag-free pipe editing and safe folder backups",
          icon = Icons.Default.Code,
          accentColor = Color(0xFF06B6D4)
        ) {
          Text(
            text = "• Form-Order Pipe Syntax (v2.6): Write clean positional lines matching the manual form ([Priority] | [Category] | Title | Start Time | ...), with 4 field-label quick-insert templates and 0m/Timed/Split/Anchor directives.\n" +
              "• Live Backup Export & Smart Compact: Tap Backup in the Bulk Terminal header to export editable lines, or use Compact on the Timeline whenever gaps or overflow can be optimized.\n" +
              "• Folder Backup & Restore: Pick any storage folder in Automation Center to back up and restore your anchors, tasks, and rating history across devices or reinstalls.",
            color = TextSecondary,
            fontSize = 12.sp,
            lineHeight = 18.sp
          )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // ==============================================================
        // 8. EDITORIAL COLOPHON (Footer)
        // ==============================================================
        HorizontalDivider(thickness = 1.dp, color = Color(0xFF1E293B))
        Spacer(modifier = Modifier.height(8.dp))
        Text(
          text = "CHRONOS ROUTINE SYSTEM v2.6 • 100% OFFLINE & PRIVATE",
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
